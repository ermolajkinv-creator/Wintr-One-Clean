#ifndef _GNU_SOURCE
#define _GNU_SOURCE
#endif
#ifndef _FILE_OFFSET_BITS
#define _FILE_OFFSET_BITS 64
#endif

#include "storage.h"

#include <dirent.h>
#include <errno.h>
#include <fcntl.h>
#include <inttypes.h>
#include <limits.h>
#include <linux/fs.h>
#include <stdarg.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/ioctl.h>
#include <sys/stat.h>
#include <sys/statvfs.h>
#include <time.h>
#include <unistd.h>

#if defined(__ANDROID__) && defined(TS_HOST_TEST)
#error "Regular file fixtures must not be used for device builds"
#endif

/* BoringSSL and host OpenSSL expose the SHA256_* C ABI. No private fields
 * are inspected. Allocate enough aligned storage for either context. */
typedef union { max_align_t align; unsigned char bytes[256]; } TsDigest;
extern int SHA256_Init(void *ctx);
extern int SHA256_Update(void *ctx,const void *data,size_t len);
extern int SHA256_Final(unsigned char *out,void *ctx);

#define DIR_FLAGS (O_DIRECTORY | O_RDONLY | O_CLOEXEC | O_NOFOLLOW)
#define SOURCE_FLAGS (O_RDONLY | O_CLOEXEC | O_NOFOLLOW | O_NONBLOCK)
#define SINK_FLAGS (O_WRONLY | O_CLOEXEC | O_NOFOLLOW | O_EXCL | O_CREAT)
#define CHUNK 65536U
#define STEP (4U * 1024U * 1024U)
#define MAX_ENTRIES 16384U
#define MANIFEST "Manifest.txt"

static void (*report)(const char *,uint64_t,uint64_t);
void ts_progress(void (*callback)(const char *,uint64_t,uint64_t)) { report=callback; }

static int fail(char *err,const char *format,...) {
    va_list ap;
    va_start(ap,format);
    vsnprintf(err,TS_ERR,format,ap);
    va_end(ap);
    return -1;
}

static int ioerr(char *err,const char *action) {
    int code=errno;
    return fail(err,"%s: %s",action,strerror(code));
}

/* Names become plain, single-line checksum records without shell escaping. */
static int component(const char *p) {
    if (!p || !*p || !strcmp(p,".") || !strcmp(p,"..") || strlen(p)>255) return 0;
    for (const unsigned char *q=(const unsigned char *)p; *q; ++q)
        if (*q<' ' || *q==127 || *q=='/' || *q=='\\') return 0;
    return 1;
}

static int path_ok(const char *path) {
    return path && strnlen(path,PATH_MAX)<PATH_MAX;
}

/* Consume and replace the owned directory fd for each path component.
 * Even parents are opened with O_NOFOLLOW. No chdir or string-prefix ACLs. */
static int walk(int fd,const char *rel,char *err) {
    if (!path_ok(rel) || *rel=='/') {
        close(fd);
        return fail(err,"Недопустимый путь");
    }
    const char *p=rel;
    while (*p) {
        const char *end=strchr(p,'/');
        size_t n=end?(size_t)(end-p):strlen(p);
        if (!n || n>255 || (end && !end[1])) {
            close(fd);
            return fail(err,"Недопустимое имя каталога");
        }
        char name[256];
        memcpy(name,p,n);
        name[n]=0;
        if (!component(name)) {
            close(fd);
            return fail(err,"Недопустимое имя каталога");
        }
        int next=openat(fd,name,DIR_FLAGS);
        if (next<0) ioerr(err,"Не удалось открыть каталог");
        close(fd);
        if (next<0) return -1;
        fd=next;
        p+=n+(end?1U:0U);
    }
    return fd;
}

static int top(const char *root,char *err) {
    err[0]=0;
    if (!path_ok(root) || root[0]!='/' || !root[1]) return fail(err,"Укажите точку монтирования");
    int fd=open("/",DIR_FLAGS);
    if (fd<0) return ioerr(err,"Нет доступа к корню");
    size_t len=strlen(root+1);
    char path[PATH_MAX];
    memcpy(path,root+1,len+1);
    if (path[len-1]=='/') path[len-1]=0;
    if (!*path) {close(fd);return fail(err,"Недопустимый корень");}
    return walk(fd,path,err);
}

static int subdir(const char *root,const char *rel,char *err) {
    int fd=top(root,err);
    return fd<0?-1:walk(fd,rel,err);
}

static int parent(const char *root,const char *rel,char name[256],char *err) {
    if (!path_ok(rel) || rel[0]=='/') return fail(err,"Неверный путь к файлу");
    const char *slash=strrchr(rel,'/');
    const char *base=slash?slash+1:rel;
    if (!component(base)) return fail(err,"Неверное имя файла");
    memcpy(name,base,strlen(base)+1);
    char dir[PATH_MAX];
    size_t len=slash?(size_t)(slash-rel):0;
    memcpy(dir,rel,len);
    dir[len]=0;
    return subdir(root,dir,err);
}

static int entry_cmp(const void *pa,const void *pb) {
    const TsEntry *a=pa,*b=pb;
    if (a->dir!=b->dir) return b->dir-a->dir;
    return strcmp(a->name,b->name);
}

int ts_list(const char *root,const char *rel,TsEntry **out,size_t *count,char err[TS_ERR]) {
    *out=NULL;
    *count=0;
    int fd=subdir(root,rel,err);
    if (fd<0) return -1;
    DIR *dir=fdopendir(fd);
    if (!dir) {ioerr(err,"Каталог недоступен");close(fd);return -1;}
    size_t used=0,cap=0;
    TsEntry *items=NULL;
    for (;;) {
        errno=0;
        struct dirent *entry=readdir(dir);
        if (!entry) {
            if (errno) {ioerr(err,"Чтение каталога");goto bad;}
            break;
        }
        if (!component(entry->d_name)) continue;
        struct stat st;
        if (fstatat(fd,entry->d_name,&st,AT_SYMLINK_NOFOLLOW)!=0) {
            if (errno==ENOENT) continue;
            ioerr(err,"Сведения о файле");goto bad;
        }
        if (!S_ISREG(st.st_mode) && !S_ISDIR(st.st_mode)) continue;
        if (used==MAX_ENTRIES) {fail(err,"Слишком много файлов в каталоге");goto bad;}
        if (used==cap) {
            cap=cap?cap*2:32;
            TsEntry *next=realloc(items,cap*sizeof(*items));
            if (!next) {fail(err,"Недостаточно памяти");goto bad;}
            items=next;
        }
        TsEntry *item=&items[used++];
        memcpy(item->name,entry->d_name,strlen(entry->d_name)+1);
        item->dir=S_ISDIR(st.st_mode);
        item->size=item->dir?0:(uint64_t)st.st_size;
    }
    closedir(dir);
    if (used>1) qsort(items,used,sizeof(*items),entry_cmp);
    *out=items; *count=used;
    return 0;
bad:
    closedir(dir);
    free(items);
    return -1;
}

/* Refuse a device, pipe or symlink before opening. Recheck the inode after open. */
static int regular(int dir,const char *name,uint64_t *size,char *err) {
    struct stat a,b;
    if (!component(name)) return fail(err,"Неверное имя");
    if (fstatat(dir,name,&a,AT_SYMLINK_NOFOLLOW)<0) return ioerr(err,"Нет файла");
    if (!S_ISREG(a.st_mode)) return fail(err,"Требуется обычный файл");
    int fd=openat(dir,name,SOURCE_FLAGS);
    if (fd<0) return ioerr(err,"Нет доступа к файлу");
    if (fstat(fd,&b)<0 || !S_ISREG(b.st_mode) || a.st_dev!=b.st_dev || a.st_ino!=b.st_ino || b.st_size<0) {
        close(fd);
        return fail(err,"Файл изменился");
    }
    *size=(uint64_t)b.st_size;
    return fd;
}

static ssize_t take(int fd,void *buf,size_t len) {
    ssize_t n;
    do { n=read(fd,buf,len); } while (n<0 && errno==EINTR);
    return n;
}

static int send_all(int fd,const void *buf,size_t len,char *err) {
    const unsigned char *p=buf;
    while (len) {
        ssize_t n=write(fd,p,len);
        if (n<0 && errno==EINTR) continue;
        if (n<0) return ioerr(err,"Запись");
        if (!n) return fail(err,"Запись прервана");
        p+=n;len-=(size_t)n;
    }
    return 0;
}

static int transfer(int src,int dst,uint64_t expected,const char *name,char hex[65],char *err) {
    unsigned char *buf=malloc(CHUNK),digest[32];
    TsDigest ctx;
    int rc=-1;
    uint64_t done=0,next=STEP;
    if (!buf) return fail(err,"Недостаточно памяти");
    if (!SHA256_Init(&ctx)) {fail(err,"SHA-256 init"); goto out;}
    if (report) report(name,0,expected);
    while (done<expected) {
        size_t limit=expected-done>CHUNK?CHUNK:(size_t)(expected-done);
        ssize_t n=take(src,buf,limit);
        if (n<0) {ioerr(err,"Чтение");goto out;}
        if (!n) {fail(err,"Файл короче ожидаемого");goto out;}
        if (!SHA256_Update(&ctx,buf,(size_t)n)) {fail(err,"SHA-256 update");goto out;}
        if (dst>=0 && send_all(dst,buf,(size_t)n,err)<0) goto out;
        done+=(uint64_t)n;
        if (report && done>=next && done<expected) {
            report(name,done,expected);
            next+=STEP;
        }
    }
    ssize_t extra=take(src,buf,1);
    if (extra<0) {ioerr(err,"Конец файла");goto out;}
    if (extra) {fail(err,"Файл длиннее ожидаемого");goto out;}
    if (!SHA256_Final(digest,&ctx)) {fail(err,"SHA-256 final");goto out;}
    static const char digits[]="0123456789abcdef";
    for (unsigned i=0;i<32;i++) {
        hex[2*i]=digits[digest[i]>>4];hex[2*i+1]=digits[digest[i]&15];
    }
    hex[64]=0;
    if (report) report(name,expected,expected);
    rc=0;
out:
    free(buf);
    return rc;
}

static int hash_file(int dir,const char *name,char hex[65],uint64_t *size,char *err) {
    int src=regular(dir,name,size,err);
    if (src<0) return -1;
    int rc=transfer(src,-1,*size,name,hex,err);
    close(src);
    return rc;
}

int ts_sha256(const char *root,const char *rel,char hex[65],char err[TS_ERR]) {
    hex[0]=0;
    char name[256];
    int dir=parent(root,rel,name,err);
    if (dir<0) return -1;
    uint64_t size;
    int rc=hash_file(dir,name,hex,&size,err);
    close(dir);
    return rc;
}

static int side_name(const char *name,char side[256],char *err) {
    size_t len=strlen(name);
    if (len>248) return fail(err,"Слишком длинное имя для .sha256");
    memcpy(side,name,len);memcpy(side+len,".sha256",8);
    return 0;
}

static int small_file(int dir,const char *name,char *buf,size_t cap,char *err) {
    uint64_t size;
    int fd=regular(dir,name,&size,err);
    if (fd<0) return -1;
    int rc=-1;
    if (!size || size>=cap) {fail(err,"Неверный размер %s",name);goto end;}
    size_t pos=0;
    while (pos<(size_t)size) {
        ssize_t n=take(fd,buf+pos,(size_t)size-pos);
        if (n<=0) {fail(err,"Не удалось прочитать %s",name);goto end;}
        pos+=(size_t)n;
    }
    if (take(fd,buf+pos,1)!=0 || memchr(buf,0,pos)) {fail(err,"Повреждён %s",name);goto end;}
    buf[pos]=0;
    rc=0;
end:
    close(fd);
    return rc;
}

/* Accept a single hex digest or sha256sum's text / binary record. The
 * optional filename must match exactly. It is never used to open a path. */
static int check_side(int dir,const char *name,const char *actual,char *err) {
    char side[256],buf[512];
    if (side_name(name,side,err)<0 || small_file(dir,side,buf,sizeof(buf),err)<0) return -1;
    size_t n=strlen(buf);
    if (n && buf[n-1]=='\n') buf[--n]=0;
    if (n && buf[n-1]=='\r') buf[--n]=0;
    if (n<64 || (n>64 && (n<67 || buf[64]!=' ' || (buf[65]!=' ' && buf[65]!='*')
                          || strcmp(name,buf+66)))) return fail(err,"Неверный формат .sha256");
    for (unsigned i=0;i<64;i++)
        if (buf[i]>='A' && buf[i]<='F') buf[i]=(char)(buf[i]+'a'-'A');
    if (memcmp(buf,actual,64)) return fail(err,"SHA-256 не совпадает");
    return 0;
}

int ts_verify(const char *root,const char *rel,char err[TS_ERR]) {
    char name[256],hex[65];
    uint64_t size;
    int dir=parent(root,rel,name,err);
    if (dir<0) return -1;
    int rc=hash_file(dir,name,hex,&size,err);
    if (!rc) rc=check_side(dir,name,hex,err);
    close(dir);
    return rc;
}

/* Preflight data extents and one block for each small sidecar, manifest or
 * new directory. Still check every write, fsync and close: space can change. */
static int space_for(int dir,const uint64_t *sizes,size_t count,uint64_t small,char *err) {
    struct statvfs fs;
    if (fstatvfs(dir,&fs)<0) return ioerr(err,"Проверка свободного места");
    uint64_t unit=fs.f_frsize?fs.f_frsize:fs.f_bsize;
    uint64_t available=fs.f_bavail;
    if (!unit) return fail(err,"Неизвестный размер блока");
    for (size_t i=0;i<count;i++) {
        uint64_t blocks=sizes[i]/unit+(sizes[i]%unit!=0);
        if (blocks>available) return fail(err,"Недостаточно места для копии");
        available-=blocks;
    }
    if (available<small) return fail(err,"Недостаточно места для контрольных сумм");
    return 0;
}

static int synced(int fd,int rc,char *err) {
    if (!rc && fsync(fd)<0) rc=ioerr(err,"Сохранение");
    if (close(fd)<0 && !rc) rc=ioerr(err,"Закрытие");
    return rc;
}

static int sync_dir(int fd,char *err) {
    if (fsync(fd)<0 && errno!=EINVAL && errno!=EOPNOTSUPP) return ioerr(err,"Сохранение каталога");
    return 0;
}

static int text_file(int dir,const char *name,const char *text,char *err) {
    int fd=openat(dir,name,SINK_FLAGS,0600);
    if (fd<0) return ioerr(err,"Создание файла");
    return synced(fd,send_all(fd,text,strlen(text),err),err);
}

static int write_side(int dir,const char *name,const char *hex,char *err) {
    char side[256],line[350];
    if (side_name(name,side,err)<0) return -1;
    snprintf(line,sizeof(line),"%s  %s\n",hex,name);
    if (text_file(dir,side,line,err)<0) return -1;
    return check_side(dir,name,hex,err);
}

/* Never truncate or unlink a previous output. A failed operation may leave
 * a partial new file. Only a full readback earns a checksum record. */
static int copy_fd(int src,uint64_t size,int dir,const char *name,char hex[65],char *err) {
    char side[256],independent[65];
    struct stat existing;
    if (side_name(name,side,err)<0) return -1;
    if (fstatat(dir,side,&existing,AT_SYMLINK_NOFOLLOW)==0)
        return fail(err,"Файл .sha256 уже существует");
    if (errno!=ENOENT) return ioerr(err,"Проверка каталога");
    int dst=openat(dir,name,SINK_FLAGS,0600);
    if (dst<0) return ioerr(err,"Создание копии");
    int rc=transfer(src,dst,size,name,hex,err);
    if (synced(dst,rc,err)<0) return -1;
    uint64_t count;
    if (hash_file(dir,name,independent,&count,err)<0) return -1;
    if (size!=count || strcmp(hex,independent)) return fail(err,"Ошибка проверки копии");
    return write_side(dir,name,hex,err);
}

int ts_copy(const char *root,const char *rel,const char *destroot,char err[TS_ERR]) {
    return ts_copy_limited(root,rel,destroot,NULL,err);
}
int ts_copy_limited(const char *root,const char *rel,const char *destroot,uint64_t *budget,char err[TS_ERR]) {
    char name[256],hex[65];
    uint64_t size;
    int dir=parent(root,rel,name,err);
    if (dir<0) return -1;
    int src=regular(dir,name,&size,err);
    close(dir);
    if (src<0) return -1;
    // Check the opened input, never just the stale directory listing.
    if(budget && size>*budget){ close(src); return fail(err,"Лимит этой сессии 32 МиБ"); }
    int dest=top(destroot,err);
    int rc=-1;
    if (dest>=0) {
        rc=space_for(dest,&size,1,1,err);
        if (!rc && budget) *budget-=size; // also account for interrupted transfers
        if (!rc) rc=copy_fd(src,size,dest,name,hex,err);
        if (!rc) rc=sync_dir(dest,err);
        close(dest);
    }
    close(src);
    return rc;
}

enum { PARTS=5, MANIFEST_MAX=1024 };
static const char *const parts[PARTS]={"boot","dtbo","vbmeta","vbmeta_system","vbmeta_vendor"};

static int acceptable(int part,uint64_t size) {
    if (part==0) return size==67108864;
    if (part==1) return size==8388608;
    /* The OTA carries 4096-byte vbmeta images, but the physical partition
     * can be larger. Always save the entire verified device extent. */
    return size>=4096 && size<=16U*1024U*1024U && (size%512)==0;
}

static int device_fd(int part,const char *slot,uint64_t *size,char *err) {
    char name[64];
    snprintf(name,sizeof(name),"%s%s",parts[part],slot);
    int fd;
#ifdef TS_HOST_TEST
    const char *fixture=getenv("TS_DEV_FIXTURE");
    int dir=top(fixture,err);
    if (dir<0) return -1;
    fd=regular(dir,name,size,err);
    close(dir);
    if (fd<0) return -1;
#else
    /* Only these fixed, root-managed aliases may resolve symlinks. Never
     * follow a symlink on removable media or accept a caller's device path. */
    char alias[128],resolved[PATH_MAX];
    snprintf(alias,sizeof(alias),"/dev/block/by-name/%s",name);
    if (!realpath(alias,resolved)) return ioerr(err,name);
    const char *prefix="/dev/block/";
    if (strncmp(resolved,prefix,strlen(prefix)) || !component(resolved+strlen(prefix)))
        return fail(err,"Неверный путь раздела %s",name);
    struct stat before,after;
    if (lstat(resolved,&before)<0 || !S_ISBLK(before.st_mode))
        return fail(err,"Требуется блочное устройство %s",name);
    fd=open(resolved,SOURCE_FLAGS);
    if (fd<0) return ioerr(err,name);
    if (fstat(fd,&after)<0 || !S_ISBLK(after.st_mode) || before.st_rdev!=after.st_rdev
            || ioctl(fd,BLKGETSIZE64,size)<0) {
        close(fd);
        return fail(err,"Не удалось проверить размер %s",name);
    }
#endif
    if (!acceptable(part,*size)) {
        close(fd);
        return fail(err,"Неверный размер %s (%" PRIu64 ")",name,*size);
    }
    return fd;
}

/* Canonical, byte-comparable manifest. No paths or allocation sizes are
 * taken from this untrusted file. The slot marker is the only input. */
static int build_manifest(const char *slot,const uint64_t sizes[PARTS],
                          char hashes[PARTS][65],char *text,char *err) {
    int used=snprintf(text,MANIFEST_MAX,"TerraBoot/1 rosemary %s\n",slot);
    if (used<0 || used>=MANIFEST_MAX) return fail(err,"Manifest header");
    for (int i=0;i<PARTS;i++) {
        int n=snprintf(text+used,(size_t)(MANIFEST_MAX-used),"%s.img %" PRIu64 " %s\n",
                       parts[i],sizes[i],hashes[i]);
        if (n<0 || n>=MANIFEST_MAX-used) return fail(err,"Manifest size");
        used+=n;
    }
    return 0;
}

static int verify_manifest(int dir,char *err) {
    char text[MANIFEST_MAX],expected[MANIFEST_MAX],hashes[PARTS][65],hex[65];
    uint64_t sizes[PARTS],bytes;
    if (small_file(dir,MANIFEST,text,sizeof(text),err)<0
            || hash_file(dir,MANIFEST,hex,&bytes,err)<0 || check_side(dir,MANIFEST,hex,err)<0) return -1;
    static const char header[]="TerraBoot/1 rosemary ";
    size_t off=sizeof(header)-1;
    if (bytes!=strlen(text) || bytes<off+3 || memcmp(text,header,off)
            || text[off]!='_' || (text[off+1]!='a' && text[off+1]!='b') || text[off+2]!='\n')
        return fail(err,"Неверный формат резервной копии");
    const char *slot=text[off+1]=='a'?"_a":"_b";
    for (int i=0;i<PARTS;i++) {
        char file[64];
        snprintf(file,sizeof(file),"%s.img",parts[i]);
        int src=regular(dir,file,&sizes[i],err);
        if (src<0) return -1;
        if (!acceptable(i,sizes[i])) {
            close(src);
            return fail(err,"Неверный размер %s",file);
        }
        int rc=transfer(src,-1,sizes[i],file,hashes[i],err);
        close(src);
        if (rc<0 || check_side(dir,file,hashes[i],err)<0) return -1;
    }
    if (build_manifest(slot,sizes,hashes,expected,err)<0) return -1;
    if (strcmp(text,expected)) return fail(err,"Содержимое не совпадает с манифестом");
    return 0;
}

int ts_check_backup(const char *root,const char *rel,char err[TS_ERR]) {
    int dir=subdir(root,rel,err);
    if (dir<0) return -1;
    int rc=verify_manifest(dir,err);
    close(dir);
    return rc;
}

int ts_backup(const char *destroot,const char *slot,char folder[256],char err[TS_ERR]) {
    folder[0]=0;
    if (!slot || (strcmp(slot,"_a") && strcmp(slot,"_b"))) return fail(err,"Неизвестный активный слот");
    int dest=top(destroot,err);
    if (dest<0) return -1;
    int rc=-1,dir=-1,inputs[PARTS];
    for (int i=0;i<PARTS;i++) inputs[i]=-1;
    uint64_t sizes[PARTS],bytes;
    char hashes[PARTS][65],text[MANIFEST_MAX],hex[65];
    for (int i=0;i<PARTS;i++) {
        inputs[i]=device_fd(i,slot,&sizes[i],err);
        if (inputs[i]<0) goto end;
    }
    if (space_for(dest,sizes,PARTS,PARTS+3,err)<0) goto end;
    time_t now=time(NULL);
    char path[128];
    for (unsigned suffix=0;;suffix++) {
        if (suffix==1000) {fail(err,"Слишком много копий");goto end;}
        snprintf(path,sizeof(path),"TerraBoot-%c-%lld-%03u",slot[1],(long long)now,suffix);
        if (mkdirat(dest,path,0700)==0) break;
        if (errno!=EEXIST) {ioerr(err,"Создание каталога");goto end;}
    }
    dir=openat(dest,path,DIR_FLAGS);
    if (dir<0) {ioerr(err,"Открытие каталога");goto end;}
    for (int i=0;i<PARTS;i++) {
        char file[64];
        snprintf(file,sizeof(file),"%s.img",parts[i]);
        if (copy_fd(inputs[i],sizes[i],dir,file,hashes[i],err)<0) goto end;
    }
    if (build_manifest(slot,sizes,hashes,text,err)<0 || text_file(dir,MANIFEST,text,err)<0 ||
        hash_file(dir,MANIFEST,hex,&bytes,err)<0 || write_side(dir,MANIFEST,hex,err)<0 ||
        sync_dir(dir,err)<0 || sync_dir(dest,err)<0 || verify_manifest(dir,err)<0) goto end;
    memcpy(folder,path,strlen(path)+1);
    rc=0;
end:
    for (int i=0;i<PARTS;i++) if (inputs[i]>=0) close(inputs[i]);
    if (dir>=0) close(dir);
    close(dest);
    return rc;
}

int ts_preview(const char *root,const char *rel,char data[4097],char err[TS_ERR]){
    char name[256];
    uint64_t size;
    int dir=parent(root,rel,name,err);
    if(dir<0)return -1;
    int fd=regular(dir,name,&size,err);
    close(dir);
    if(fd<0)return -1;
    size_t off=0;
    while(off<4096){
        ssize_t got=take(fd,data+off,4096-off);
        if(got<0){ioerr(err,"Чтение файла");close(fd);return -1;}
        if(!got)break;
        off+=(size_t)got;
    }
    close(fd);
    for(size_t i=0;i<off;i++){
        unsigned char c=data[i];
        if(!c)return fail(err,"В этом файле есть двоичные данные.");
        if((c<32&&c!='\n')||c==127)data[i]=' ';
    }
    data[off]=0;
    return 0;
}

/* Explicit, preview-bound restore of a complete approved TerraBoot set.
 * A backup checksum detects corruption. Only release pins and, for boot
 * alone, the optional signed image policy authorize partition contents.
 * Neither the source slot nor the directory picks the target. */
#include <sys/mman.h>
#include <sys/sysmacros.h>
#if defined(TERRA_BOOT_TRUST)
#include "../avb/trust.h"
#endif
#ifdef __ANDROID__
#include "slot.h"
#endif

typedef struct {
    unsigned char *image[PARTS];
    uint64_t size[PARTS];
    TsRestorePlan plan;
} TsSnapshot;

static const char *const release_pins[PARTS]={
    "3e4cb3a2fd2d34653a2239e30bb13994367584a4436571f953ba0fe9a7a0ff45",
    "8efeeb22a92b1b8bb2552c1bb060efbce813eb73c0244f1a9715250ac13058d2",
    "42602feec0e128adfeb9b552a00c39bd684b148af4f579fda8c30aadbd009c11",
    "634e266739c3a8e5b4704dfa77eaaa9ca2e471452a78b90fbb28177ebb881728",
    "cc9bf207e972cc9b453dc0dfcc41f55de74b3ffb256c1550f7affe4920a91d1c"
};
static const char recovery_pin[]="b0e39724263415c5aaa6981bf644f7cd1033e2cd2188729c948da39da45198e2";

static int ready(const char *active,const char *target,char *err) {
#ifdef TS_HOST_TEST
    /* The test binary can only access explicit regular-file fixtures. */
    const char *allowed=getenv("TS_TEST_ACTIVE");
    if (allowed && !strcmp(allowed,active) && strcmp(target,active)) return 0;
    return fail(err,"Недоступный тестовый слот");
#elif defined(__ANDROID__)
    return device_restore_ready(active,target,err);
#else
    (void)active;(void)target;
    return fail(err,"Восстановление доступно только в Terra Recovery");
#endif
}

static int hash_bytes(const void *p,size_t n,char hex[65],char *err) {
    unsigned char digest[32];
    TsDigest ctx;
    if (!SHA256_Init(&ctx) || !SHA256_Update(&ctx,p,n) || !SHA256_Final(digest,&ctx))
        return fail(err,"Не удалось вычислить SHA-256");
    for (unsigned i=0;i<32;i++) snprintf(hex+2*i,3,"%02x",(unsigned)digest[i]);
    return 0;
}

static int snapshot_image(int dir,int i,TsSnapshot *snap,char hex[65],char *err) {
    char name[64];
    snprintf(name,sizeof(name),"%s.img",parts[i]);
    int fd=regular(dir,name,&snap->size[i],err);
    if (fd<0) return -1;
    if (!acceptable(i,snap->size[i])) {
        close(fd);
        return fail(err,"Неверный размер %s",name);
    }
    /* Maximum RAM 64+8+3*16 MiB. Never map the untrusted file itself. */
    size_t size=(size_t)snap->size[i];
    unsigned char *buf=mmap(NULL,size,PROT_READ|PROT_WRITE,MAP_PRIVATE|MAP_ANONYMOUS,-1,0);
    if (buf==MAP_FAILED) { close(fd);return fail(err,"Недостаточно памяти для проверки"); }
    snap->image[i]=buf;
    if (report) report(name,0,size);
    for (size_t pos=0;pos<size;) {
        ssize_t got=take(fd,buf+pos,size-pos>CHUNK?CHUNK:size-pos);
        if (got<=0) {close(fd);return fail(err,"Не удалось загрузить %s",name);}
        pos+=(size_t)got;
        if (report && (pos==size || pos%STEP==0)) report(name,pos,size);
    }
    unsigned char extra;
    ssize_t tail=take(fd,&extra,1);
    close(fd);
    if (tail || mprotect(buf,size,PROT_READ)) return fail(err,"Ошибка снимка %s",name);
    if (hash_bytes(buf,size,hex,err)<0 || check_side(dir,name,hex,err)<0) return -1;
    /* The release stores 4096 bytes of vbmeta. Never discard arbitrary tails. */
    const char *check=hex;
    char prefix[65];
    if (i>=2 && size>4096) {
        for (size_t j=4096;j<size;j++)
            if (buf[j]!=0) return fail(err,"Ненулевые данные после %s",name);
        if (hash_bytes(buf,4096,prefix,err)<0) return -1;
        check=prefix;
    }
    if (i==0 && !strcmp(check,recovery_pin)) snap->plan.recovery=1;
    else if (strcmp(check,release_pins[i])) {
#if defined(TERRA_BOOT_TRUST)
        /* Verify only the complete, sealed RAM snapshot. No metadata supplied
         * by the backup controls the key, expected model or partition name. */
        if (i==0 && terra_trusted_boot(buf,size)==1) snap->plan.recovery=2;
        else
#endif
            return fail(err,"Неизвестный образ %s",name);
    }
    snap->plan.bytes+=size;
    return 0;
}

static int snapshot_manifest(int dir,TsSnapshot *snap,char *err) {
    char text[MANIFEST_MAX],expected[MANIFEST_MAX],hex[PARTS][65];
    if (small_file(dir,MANIFEST,text,sizeof(text),err)<0 ||
        hash_bytes(text,strlen(text),snap->plan.manifest,err)<0 ||
        check_side(dir,MANIFEST,snap->plan.manifest,err)<0) return -1;
    static const char header[]="TerraBoot/1 rosemary ";
    size_t n=sizeof(header)-1;
    if (strlen(text)<n+3 || memcmp(text,header,n) || text[n]!='_' ||
        (text[n+1]!='a' && text[n+1]!='b') || text[n+2]!='\n')
        return fail(err,"Манифест другого устройства");
    memcpy(snap->plan.source,text+n,2);
    for (int i=0;i<PARTS;i++) if (snapshot_image(dir,i,snap,hex[i],err)<0) return -1;
    if (build_manifest(snap->plan.source,snap->size,hex,expected,err)<0) return -1;
    if (strcmp(text,expected)) return fail(err,"Манифест изменился");
    return 0;
}

#ifndef TS_HOST_TEST
/* Only kernel-reported partitions owned by the requested GPT label.
 * by-name aliases alone must never suffice for a writable descriptor. */
static int partition_label(dev_t number,const char *name) {
    char path[128],wanted[128],line[256];
    snprintf(path,sizeof(path),"/sys/dev/block/%u:%u/uevent",
             (unsigned)major(number),(unsigned)minor(number));
    snprintf(wanted,sizeof(wanted),"PARTNAME=%s\n",name);
    FILE *f=fopen(path,"re");
    if (!f) return 0;
    int label=0,partition=0;
    while (fgets(line,sizeof(line),f)) {
        if (!strcmp(line,wanted)) label++;
        if (!strcmp(line,"DEVTYPE=partition\n")) partition++;
    }
    int valid=!ferror(f) && label==1 && partition==1;
    fclose(f);
    return valid;
}
#endif

static int same_node(const struct stat *a,const struct stat *b) {
#ifdef TS_HOST_TEST
    return a->st_dev==b->st_dev && a->st_ino==b->st_ino;
#else
    return a->st_rdev==b->st_rdev;
#endif
}

/* The writable path is always derived here from a validated inactive suffix.
 * Check identity both before and after open. Never truncate or create a node. */
static int pinned_node(int part,const char *slot,uint64_t size,
                       struct stat *identity,int writable,char *err) {
    char name[64];
    snprintf(name,sizeof(name),"%s%s",parts[part],slot);
    int fd=-1;
    struct stat now;
    uint64_t extent=0;
    if (!writable) {
        fd=device_fd(part,slot,&extent,err);
        if (fd<0) return -1;
    } else {
#ifdef TS_HOST_TEST
        int dir=top(getenv("TS_DEV_FIXTURE"),err);
        if (dir<0) return -1;
        if (!fstatat(dir,name,&now,AT_SYMLINK_NOFOLLOW) && S_ISREG(now.st_mode)
                && same_node(&now,identity))
            fd=openat(dir,name,O_RDWR|O_CLOEXEC|O_NOFOLLOW|O_NONBLOCK);
        close(dir);
#else
        char alias[128],resolved[PATH_MAX];
        const char prefix[]="/dev/block/";
        snprintf(alias,sizeof(alias),"/dev/block/by-name/%s",name);
        if (realpath(alias,resolved) && !strncmp(resolved,prefix,sizeof(prefix)-1)
                && component(resolved+sizeof(prefix)-1)
                && !lstat(resolved,&now) && S_ISBLK(now.st_mode) && same_node(&now,identity))
            fd=open(resolved,O_RDWR|O_CLOEXEC|O_NOFOLLOW|O_EXCL);
#endif
        if (fd<0) return fail(err,"Нет эксклюзивного доступа к %s",name);
    }
    int valid=!fstat(fd,&now);
#ifdef TS_HOST_TEST
    valid=valid && S_ISREG(now.st_mode) && now.st_nlink==1;
    if (valid) extent=(uint64_t)now.st_size;
#else
    int locked=1;
    valid=valid && S_ISBLK(now.st_mode) && partition_label(now.st_rdev,name)
        && !ioctl(fd,BLKGETSIZE64,&extent)
        && (!writable || (!ioctl(fd,BLKROGET,&locked) && !locked));
#endif
    if (!valid || extent!=size || (writable && !same_node(&now,identity))) {
        close(fd);
        return fail(err,"Не подтверждён раздел %s или его размер",name);
    }
    if (!writable) *identity=now;
    return fd;
}

static int compare_devices(const TsSnapshot *snap,const char *active,struct stat ids[2*PARTS],char *err) {
    for (int k=0;k<2*PARTS;k++) {
        int i=k%PARTS;
        int fd=pinned_node(i,k<PARTS?snap->plan.target:active,snap->size[i],ids+k,0,err);
        if (fd<0) return -1;
        close(fd);
        for (int j=0;j<k;j++)
            if (same_node(ids+j,ids+k)) return fail(err,"Разделы совпадают");
    }
    return 0;
}

static int save_partition(int fd,const unsigned char *bytes,size_t size,
                          const char *name,unsigned char *verify,char *err) {
    if (report) report(name,0,size);
    for (size_t pos=0;pos<size;) {
        size_t n=size-pos>CHUNK?CHUNK:size-pos;
        if (send_all(fd,bytes+pos,n,err)<0) return -1;
        pos+=n;
        if (report && (pos==size || pos%STEP==0)) report(name,pos,size);
    }
    if (fsync(fd)<0 || lseek(fd,0,SEEK_SET)!=0) return ioerr(err,"Синхронизация");
    if (report) report(name,0,size);
    for (size_t pos=0;pos<size;) {
        ssize_t got=take(fd,verify,size-pos>CHUNK?CHUNK:size-pos);
        if (got<=0 || memcmp(verify,bytes+pos,(size_t)got))
            return fail(err,"Не удалось сверить %s",name);
        pos+=(size_t)got;
        if (report && (pos==size || pos%STEP==0)) report(name,pos,size);
    }
    if (take(fd,verify,1)!=0) return fail(err,"Изменился размер %s",name);
    return 0;
}

static int apply_snapshot(const TsSnapshot *snap,const char *active,struct stat ids[2*PARTS],char *err) {
    int fd[PARTS],result=-1,started=0;
    unsigned char *verify=malloc(CHUNK);
    if (!verify) return fail(err,"Нет памяти для проверки записи");
    for (int i=0;i<PARTS;i++) fd[i]=-1;
    if (ready(active,snap->plan.target,err)!=0) goto end;
    for (int i=0;i<PARTS;i++) {
        fd[i]=pinned_node(i,snap->plan.target,snap->size[i],ids+i,1,err);
        if (fd[i]<0) goto end;
    }
    if (ready(active,snap->plan.target,err)!=0) goto end;
    static const int order[PARTS]={1,3,4,2,0}; /* boot last */
    for (int k=0;k<PARTS;k++) {
        int i=order[k];
        char name[64];
        snprintf(name,sizeof(name),"%s%s",parts[i],snap->plan.target);
        started=1;
        if (save_partition(fd[i],snap->image[i],(size_t)snap->size[i],name,verify,err)<0) goto end;
    }
    result=0;
end:
    for (int i=0;i<PARTS;i++) if (fd[i]>=0 && close(fd[i]) && !result)
        result=ioerr(err,"Закрытие раздела");
    free(verify);
    if (result && started) {
        char why[TS_ERR];
        snprintf(why,sizeof(why),"%s",err);
        fail(err,"Слот %s записан не полностью. Не загружайте его. %s",snap->plan.target,why);
    }
    return result;
}

static int restore_flow(const char *root,const char *rel,const char *active,TsRestorePlan *out,
                        const TsRestorePlan *confirmed,char *err) {
    if (!active || (strcmp(active,"_a") && strcmp(active,"_b")))
        return fail(err,"Неизвестный активный слот");
    /* No client-controlled suffix or path is used to select a partition. */
    active=active[1]=='a'?"_a":"_b";
    TsSnapshot snapshot={0};
    TsRestorePlan *plan=&snapshot.plan;
    memcpy(plan->target,active[1]=='a'?"_b":"_a",3);
    int rc=-1;
    struct stat ids[2*PARTS];
    if (ready(active,plan->target,err)!=0 || ts_check_backup(root,rel,err)<0) return -1;
    int dir=subdir(root,rel,err);
    if (dir<0) return -1;
    int loaded=snapshot_manifest(dir,&snapshot,err);
    close(dir);
    if (loaded<0 || compare_devices(&snapshot,active,ids,err)<0) goto done;
    if (out) {
        *out=*plan;
        rc=0;
    } else if (confirmed && !memcmp(plan->manifest,confirmed->manifest,sizeof(plan->manifest))
            && !memcmp(plan->source,confirmed->source,sizeof(plan->source))
            && !memcmp(plan->target,confirmed->target,sizeof(plan->target))
            && plan->recovery==confirmed->recovery && plan->bytes==confirmed->bytes) {
        rc=apply_snapshot(&snapshot,active,ids,err);
    } else {
        fail(err,"Копия или слот изменились. Подтвердите заново.");
    }
done:
    for (int i=0;i<PARTS;i++) if (snapshot.image[i])
        munmap(snapshot.image[i],(size_t)snapshot.size[i]);
    return rc;
}

int ts_restore_preview(const char *root,const char *rel,const char *active,
                       TsRestorePlan *out,char err[TS_ERR]) {
    if (!out) return fail(err,"Требуется план восстановления");
    memset(out,0,sizeof(*out));
    return restore_flow(root,rel,active,out,NULL,err);
}

int ts_restore(const char *root,const char *rel,const char *active,
               const TsRestorePlan *confirmed,char err[TS_ERR]) {
    if (!confirmed) return fail(err,"Восстановление не подтверждено");
    TsRestorePlan copy=*confirmed;
    return restore_flow(root,rel,active,NULL,&copy,err);
}
