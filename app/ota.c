#define _GNU_SOURCE 1
#include "ota.h"
#include "ota_cert.h"
#include "slot.h"
#include "device.h"
#include <sys/stat.h>
#include <sys/statvfs.h>
#include <sys/wait.h>
#include <signal.h>
#include <fcntl.h>
#include <unistd.h>
#include <string.h>
#include <stdio.h>
#include <stdlib.h>
#include <errno.h>
#include <limits.h>
#include <zlib.h>

/* BoringSSL comes from the same recovery ramdisk. Only public EVP APIs.
 * The signature envelope for this release family is fixed, including signer,
 * certificate, digest algorithm, ASN.1 lengths and the Android footer. */
typedef struct evp_md_ctx_st EVP_MD_CTX;
typedef struct evp_pkey_st EVP_PKEY;
typedef struct evp_md_st EVP_MD;
typedef struct evp_pkey_ctx_st EVP_PKEY_CTX;
typedef struct engine_st ENGINE;
extern EVP_MD_CTX *EVP_MD_CTX_new(void);
extern void EVP_MD_CTX_free(EVP_MD_CTX *);
extern const EVP_MD *EVP_sha256(void);
extern EVP_PKEY *d2i_PUBKEY(EVP_PKEY **,const unsigned char **,long);
extern void EVP_PKEY_free(EVP_PKEY *);
extern int EVP_DigestVerifyInit(EVP_MD_CTX *,EVP_PKEY_CTX **,const EVP_MD *, ENGINE *, EVP_PKEY *);
extern int EVP_DigestVerifyUpdate(EVP_MD_CTX *,const void *,size_t);
extern int EVP_DigestVerifyFinal(EVP_MD_CTX *,const unsigned char *,size_t);

typedef unsigned char ByteT;
static int fail(char *err,const char *s){snprintf(err,TS_ERR,"%s",s);return -1;}
static uint32_t u16(const ByteT *p){return p[0]|((uint32_t)p[1]<<8);}
static uint32_t u32(const ByteT *p){return u16(p)|(u16(p+2)<<16);}
static int readat(int fd,void *dst,size_t n,off_t pos){
    while(n){
        ssize_t r=pread(fd,dst,n,pos);
        if(r<0 && errno==EINTR) continue;
        if(r<=0) return 0;
        dst=(ByteT*)dst+r;n-=r;pos+=r;
    }
    return 1;
}

static int open_zip(const char *root,const char *path){
    if(!root || root[0]!='/' || !path || strlen(path)>=PATH_MAX) return -1;
    char copy[PATH_MAX],*next=copy,*p;
    strcpy(copy,path);
    int flags=O_RDONLY|O_CLOEXEC|O_NOFOLLOW|O_NONBLOCK;
    int fd=open(root,flags|O_DIRECTORY);
    struct stat s;
    if(fd<0) return -1;
    if(fstat(fd,&s)<0){close(fd);return -1;}
    while((p=strsep(&next,"/"))!=NULL){
        if(!*p || !strcmp(p,".") || !strcmp(p,"..")){close(fd);return -1;}
        int f=openat(fd,p,flags|(next?O_DIRECTORY:0));
        close(fd);
        struct stat st;
        if(f<0) return -1;
        if(fstat(f,&st)<0 || s.st_dev!=st.st_dev || (!next && !S_ISREG(st.st_mode))){close(f);return -1;}
        fd=f;
    }
#ifndef TERRA_FIXTURE
    struct statvfs v;
    if(fstatvfs(fd,&v)<0 || !(v.f_flag&ST_RDONLY)){close(fd);return -1;}
#endif
    return fd;
}

enum { COMMENT=sizeof(cms)+256+6, BLOCK=1024*1024 };
static int signature_ok(int fd,TerraOTA *plan,const ByteT *tail,OtaProgress cb){
    const ByteT *key=spki;
    if(u16(tail+20)!=COMMENT || memcmp(tail+22,cms,sizeof(cms)) ||
        memcmp(tail+22+COMMENT-6,"\xb8\x04\xff\xff\xca\x04",6))return 0;
    for(int i=4;i<=COMMENT+18;i++) if(!memcmp(tail+i,"PK\005\006",4)) return 0;
    memcpy(plan->signature,tail+22+sizeof(cms),256);
    EVP_PKEY *pub=d2i_PUBKEY(NULL,&key,(long)sizeof(spki));
    EVP_MD_CTX *ctx=EVP_MD_CTX_new();
    ByteT *buf=malloc(BLOCK);
    int ok=0;
    if(!pub || !ctx || !buf || key!=spki+sizeof(spki) ||
        EVP_DigestVerifyInit(ctx,NULL,EVP_sha256(),NULL,pub)!=1)goto out;
    uint64_t total=plan->bytes-COMMENT-2;
    for(uint64_t n=0;n<total;){
        size_t k=total-n>BLOCK?BLOCK:total-n;
        if(!readat(fd,buf,k,n) || EVP_DigestVerifyUpdate(ctx,buf,k)!=1)goto out;
        n+=k;
        if(cb)cb("Подпись TerraOS",n,total);
    }
    ok=EVP_DigestVerifyFinal(ctx,plan->signature,256)==1;
out:
    free(buf);
    EVP_MD_CTX_free(ctx);
    EVP_PKEY_free(pub);
    return ok;
}

typedef struct {uint32_t off,len,crc;} Entry;
static int directory(int fd,const ByteT *tail,uint64_t end,Entry files[7]){
    const char *names[]={"META-INF/com/android/otacert","apex_info.pb","payload.bin",
        "payload_properties.txt","care_map.pb","META-INF/com/android/metadata","META-INF/com/android/metadata.pb"};
    uint64_t base=u32(tail+16),pos=base,loc=0;
    if(memcmp(tail,"PK\005\006",4) || u32(tail+4) || u16(tail+8)!=7 || u16(tail+10)!=7 ||
       base+u32(tail+12)!=end)return 0;
    for(int i=0;i<7;i++){
        ByteT c[46+64],l[30+64],desc[16];
        size_t n=strlen(names[i]);
        if(pos+46+n>end || !readat(fd,c,46+n,pos) || memcmp(c,"PK\001\002",4) ||
           u16(c+8)!=8 || u16(c+10)!=(i?0:8) || u16(c+28)!=n ||
           u16(c+30) || u16(c+32) || u16(c+34) || u32(c+42)!=loc || memcmp(c+46,names[i],n)) return 0;
        pos+=46+n;
        if(loc+30+n>base || !readat(fd,l,30+n,loc) || memcmp(l,"PK\003\004",4) ||
           u16(l+6)!=8 || u16(l+8)!=u16(c+10) || u16(l+26)!=n || u16(l+28) ||
           memcmp(l+30,names[i],n))return 0;
        loc+=30+n;
        uint32_t size=u32(c+20);
        if(!size || (i && size!=u32(c+24)) || loc+size+16>base)return 0;
        files[i]=(Entry){(uint32_t)loc,size,u32(c+16)};
        loc+=size;
        if(!readat(fd,desc,16,loc) || memcmp(desc,"PK\007\010",4) || memcmp(desc+4,c+16,12))return 0;
        loc+=16;
    }
    return loc==base && pos==end;
}
static int readtext(int fd,Entry e,char *dst,size_t cap){
    if(e.len>=cap || !readat(fd,dst,e.len,e.off) || memchr(dst,0,e.len) ||
       crc32(0,(ByteT*)dst,e.len)!=e.crc)return 0;
    dst[e.len]=0;
    return 1;
}
static int valid_hash(char *s,const char *prefix){
    size_t n=strlen(prefix);
    return s && !strncmp(s,prefix,n) && strlen(s+n)==44 &&
        strspn(s+n,"ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/")==43 && s[n+43]=='=';
}
static int valid_metadata(int fd,Entry files[7],TerraOTA *plan){
    static const char meta[]="ota-type=AB\n"
       "post-build=Redmi/rosemary_global/rosemary:13/TP1A.220624.014/V14.0.11.0.TKLMIXM:user/release-keys\n"
       "post-build-incremental=a45ec9e004\npost-sdk-level=37\npost-security-patch-level=2026-12-01\n"
       "post-timestamp=1798003336\npre-device=rosemary,rosemary_p,secret,secretr,maltose\n";
    char text[4096],copy[512],want[64];
    ByteT h[24];
    if(!readtext(fd,files[5],text,sizeof(text)) || !readtext(fd,files[3],plan->headers,sizeof(plan->headers)) ||
       files[2].len<sizeof(h) || !readat(fd,h,sizeof(h),files[2].off) ||
       memcmp(h,"CrAU\0\0\0\0\0\0\0\2\0\0\0\0",16))return 0;
    char *next=text;
    const char *fields[]={"ota-property-files=","ota-required-cache=0","ota-streaming-property-files="};
    for(int i=0;i<3;i++){
        char *line=strsep(&next,"\n");
        if(!line || strncmp(line,fields[i],strlen(fields[i])) || (i==1 && strcmp(line,fields[i])))return 0;
    }
    if(!next || strcmp(next,meta))return 0;
    uint64_t msize=24+((uint64_t)h[16]<<24)+((unsigned)h[17]<<16)+(h[18]<<8)+h[19];
    if(msize>=files[2].len || msize<=24)return 0;
    strcpy(copy,plan->headers);next=copy;
    snprintf(want,sizeof(want),"FILE_SIZE=%u",files[2].len);
    if(!valid_hash(strsep(&next,"\n"),"FILE_HASH=") || !next || strcmp(strsep(&next,"\n"),want) ||
       !valid_hash(strsep(&next,"\n"),"METADATA_HASH="))return 0;
    snprintf(want,sizeof(want),"METADATA_SIZE=%llu\n",(unsigned long long)msize);
    if(!next || strcmp(next,want))return 0;
    plan->offset=files[2].off;
    plan->length=files[2].len;
    return 1;
}

static int inspect(int fd,TerraOTA *plan,OtaProgress cb,char *err){
    struct stat s;
    ByteT tail[22+COMMENT];
    Entry files[7];
    memset(plan,0,sizeof(*plan));
    if(fstat(fd,&s)<0 || s.st_size<(off_t)sizeof(tail) || s.st_size>UINT32_MAX ||
        !readat(fd,tail,sizeof(tail),s.st_size-sizeof(tail)))
        return fail(err,"Ошибка чтения ZIP или неверный размер.");
    plan->dev=s.st_dev;plan->ino=s.st_ino;plan->bytes=s.st_size;
    if(!signature_ok(fd,plan,tail,cb))return fail(err,"Подпись ZIP не совпала с ключом TerraOS 1.5.");
    if(!directory(fd,tail,s.st_size-sizeof(tail),files) || !valid_metadata(fd,files,plan))
        return fail(err,"Нужен полный ZIP TerraOS 1.5 для maltose без сброса данных.");
    const char *sfx=device_slot();
    if(!strcmp(sfx,"a"))plan->target='b';
    else if(!strcmp(sfx,"b"))plan->target='a';
    else return fail(err,"Слот загрузки неизвестен.");
    return 0;
}
static int ready(char *err){
    if(device_battery()<40)return fail(err,"Для установки нужен заряд от 40%.");
    return device_ota_ready(err);
}
static int run_engine(int fd,const TerraOTA *plan,OtaProgress cb,char *err){
#if defined(__ANDROID__) && !defined(TERRA_FIXTURE)
    const char *exe="/system/bin/update_engine_sideload";
#elif defined(TERRA_MOCK_ENGINE) && !defined(__ANDROID__) && defined(TERRA_FIXTURE)
    const char *exe="out/mock-engine";
#else
    (void)fd;(void)plan;(void)cb;
    return fail(err,"Установщик недоступен в режиме тестирования.");
#endif
#if (defined(__ANDROID__) && !defined(TERRA_FIXTURE)) || (defined(TERRA_MOCK_ENGINE) && !defined(__ANDROID__) && defined(TERRA_FIXTURE))
    int p[2];
    if(pipe2(p,O_CLOEXEC)<0)return fail(err,"Ошибка канала установщика.");
    char uri[96],offset[48],amount[48],headers[540],status[48];
    snprintf(uri,sizeof(uri),"--payload=file:///proc/self/fd/%d",fd);
    snprintf(offset,sizeof(offset),"--offset=%u",plan->offset);
    snprintf(amount,sizeof(amount),"--size=%u",plan->length);
    snprintf(headers,sizeof(headers),"--headers=%s",plan->headers);
    snprintf(status,sizeof(status),"--status_fd=%d",p[1]);
    char *args[]={(char *)exe,uri,offset,amount,headers,status,NULL};
    FILE *stream=fdopen(p[0],"r");
    if(!stream){close(p[0]);close(p[1]);return fail(err,"Нет канала связи с установщиком.");}
    if(cb)cb("Запуск установки",0,100);
    pid_t pid=fork();
    if(pid==0){
        close(p[0]);
        if(fcntl(fd,F_SETFD,0)<0 || fcntl(p[1],F_SETFD,0)<0)_exit(126);
        signal(SIGPIPE,SIG_IGN); /* a lost UI must not terminate the engine */
        execv(exe,args);
        _exit(127);
    }
    close(p[1]);
    if(pid<0){fclose(stream);return fail(err,"Не удалось запустить установщик.");}
    char line[512];
    int stage=0,reported_error=0,seen=0;
    while(fgets(line,sizeof(line),stream)){
        if(!strncmp(line,"ui_print Error ",15))reported_error=1;
        if(!strncmp(line,"ui_print Step 2/2",17))stage=1;
        if(!strncmp(line,"progress ",9))seen=1;
        double value;
        if(sscanf(line,"set_progress %lf",&value)==1 && value>=0 && value<=1 && cb){
            cb(stage?"Завершение установки":"Запись обновления",stage*1000+(int)(1000*value),2000);
        }
    }
    int bad=ferror(stream);
    fclose(stream);
    int status_code=0;
    pid_t w;
    do {w=waitpid(pid,&status_code,0);}while(w<0 && errno==EINTR);
    if(w!=pid || !WIFEXITED(status_code))return fail(err,"Установщик прерван. Проверь состояние слотов.");
    int code=WEXITSTATUS(status_code);
    if(code || bad || reported_error || !seen){
        snprintf(err,TS_ERR,"Установка не подтверждена. Код движка %d. Проверь слоты перед загрузкой.",code);
        return -1;
    }
    return 0;
#endif
}
int ota_preview(const char *root,const char *path,TerraOTA *plan,OtaProgress cb,char err[TS_ERR]){
    if(ready(err))return -1;
    int fd=open_zip(root,path);
    if(fd<0)return fail(err,"Подключи карту или OTG только для чтения.");
    int rc=inspect(fd,plan,cb,err);
    close(fd);
    return rc;
}
int ota_install(const char *root,const char *path,const TerraOTA *confirmed,OtaProgress cb,char err[TS_ERR]){
    if(!confirmed || !confirmed->target)return fail(err,"Сначала проверь ZIP.");
    int fd=open_zip(root,path);
    if(fd<0)return fail(err,"Источник ZIP недоступен.");
    TerraOTA live;
    int rc=inspect(fd,&live,cb,err);
    if(!rc && memcmp(confirmed,&live,sizeof(live)))rc=fail(err,"Файл или слот изменился. Открой ZIP заново.");
    if(!rc)rc=ready(err);
    if(!rc)rc=run_engine(fd,&live,cb,err);
    close(fd);
    return rc;
}
