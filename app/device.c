#ifndef _GNU_SOURCE
#define _GNU_SOURCE
#endif
#include "device.h"
#include <sched.h>
#include <ctype.h>
#include <dirent.h>
#include <errno.h>
#include <fcntl.h>
#include <limits.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/mount.h>
#include <sys/stat.h>
#include <sys/sysmacros.h>
#include <unistd.h>
#ifdef __ANDROID__
#include <sys/system_properties.h>
#endif

static int fail(int e) { errno=e; return -1; }

static void prop(const char *key, char value[128]) {
    value[0]=0;
#ifdef __ANDROID__
    __system_property_get(key,value);
#else
    (void)key;
#endif
}

/* The four bootloader_message fields are C strings. Ignore stale bytes
 * following a NUL and reserved bytes, including A/B metadata beyond 2 KiB.
 * On erased flash only accept a leading ff if the entire field is blank. */
static int idle_bcb(const unsigned char *b, size_t n) {
    static const size_t edges[]={0,32,64,832,864};
    if (n!=2048) return 0;
    for (size_t i=0; i<4; ++i) {
        if (!b[edges[i]]) continue;
        for (size_t j=edges[i]; j<edges[i+1]; ++j)
            if (b[j] && b[j]!=255) return 0;
    }
    return 1;
}

static int automation(const char *v) {
    static const char *const deny[]={
        "fastboot","update","ota","sideload","wipe","rescue","factory",
        "panic","watchdog","wdog","crash","verity","corrupt","quiescent",
        "rollback","unattended","shutdown,thermal","reboot,recovery",
        "bootloader","charger","boot-failure","userspace","boot_failed",
        "bootloop","hard_reset","kernel_panic","fota"
    };
    for (size_t i=0;i<sizeof(deny)/sizeof(*deny);i++)
        if (strcasestr(v,deny[i])) return 1;
    return 0;
}

static int manual_mode(const char *v) {
    return !v[0] || !strcmp(v,"recovery") || !strcmp(v,"normal") || !strcmp(v,"unknown");
}

int device_manual(int argc) {
    if (argc!=1) return 0;
#ifndef __ANDROID__
    return 0;
#endif
    char v[128];
    const char *const modes[]={"ro.bootmode","ro.boot.mode"};
    for (size_t i=0;i<2;++i) {
        prop(modes[i],v);
        if (!manual_mode(v)) return 0;
    }
    const char *const flags[]={"ro.boot.quiescent","ro.boot.fastboot","ro.boot.force_normal_boot",
        "ro.boot.fastbootd","sys.boot_completed","ro.boot.rescue"};
    for (size_t i=0;i<sizeof(flags)/sizeof(*flags);++i) {
        prop(flags[i],v);
        if (*v && strcmp(v,"0") && strcmp(v,"false")) return 0;
    }
    prop("sys.powerctl",v); if (*v) return 0;
    prop("ro.boot.bootreason",v); if (automation(v)) return 0;
    prop("sys.boot.reason",v); if (automation(v)) return 0;
    struct stat s;
    if (lstat("/cache/recovery/command",&s)==0 || errno!=ENOENT) return 0;
    /* rosemary/maltose recovery.fstab has misc and no cache partition.
     * BCB unavailable, truncated or nonempty => immediately hand off. */
    int fd=-1;
    for (int i=0;i<10;++i) {
        fd=open("/dev/block/by-name/misc",O_RDONLY|O_CLOEXEC);
        if (fd>=0 || errno!=ENOENT) break;
        usleep(100000);
    }
    if (fd<0) return 0;
    unsigned char b[2048];
    int ok=!fstat(fd,&s) && S_ISBLK(s.st_mode) &&
        pread(fd,b,sizeof(b),0)==(ssize_t)sizeof(b) && idle_bcb(b,sizeof(b));
    close(fd);
    return ok;
}

int device_exec_stock(int argc, char **argv) {
    if (argc<1 || !argv) return fail(EINVAL);
#ifdef __ANDROID__
    /* Keep argv[1..], environment and init's inherited recovery socket. */
    static char path[]="/system/bin/recovery";
    char *old=argv[0];
    argv[0]=path;
    execv(path,argv);
    argv[0]=old;
    return -1;
#else
    return fail(ENOSYS);
#endif
}

static const char *slot(const char *v) {
    if (!strcmp(v,"_a") || !strcmp(v,"a")) return "a";
    if (!strcmp(v,"_b") || !strcmp(v,"b")) return "b";
    return "?";
}
const char *device_slot(void) {
    char v[128];
    prop("ro.boot.slot_suffix",v);
    if (!*v) prop("ro.boot.slot",v);
    return slot(v);
}

static int number(const char *v, int max) {
    if (!*v) return -1;
    int x=0;
    for (;*v;++v) {
        if (*v<'0'||*v>'9') return -1;
        x=x*10+(*v-'0');
        if (x>max) return -1;
    }
    return x;
}
static int attr(const char *path, char out[64]) {
    int fd=open(path,O_RDONLY|O_CLOEXEC|O_NOFOLLOW);
    if (fd<0) return -1;
    ssize_t n=read(fd,out,64);
    close(fd);
    if (n<1 || n>=64 || memchr(out,0,(size_t)n)) return -1;
    while (n && isspace((unsigned char)out[n-1])) --n;
    out[n]=0;
    return 0;
}
int device_battery(void) {
    char buf[64];
#ifndef __ANDROID__
    return -1;
#endif
    if (!attr("/sys/class/power_supply/battery/capacity",buf)) return number(buf,100);
    if (!attr("/sys/class/power_supply/Battery/capacity",buf)) return number(buf,100);
    return -1;
}

/* UFS and USB can both have names such as sda1. Names never grant access.
 * Require the physical path allowed by THIS board's recovery.fstab, plus
 * removable=1, correct bus, a matching block dev_t and the FAT header. */
static int parse_name(const char *name, char disk[32]) {
    const char *p=name;
    int usb=0;
    if (!strncmp(p,"mmcblk",6)) {
        p+=6;
        if (*p<'0'||*p>'9') return -1;
        while (*p>='0'&&*p<='9') ++p;
    } else if (!strncmp(p,"sd",2)) {
        p+=2; usb=1;
        if (*p<'a'||*p>'z') return -1;
        while (*p>='a'&&*p<='z') ++p;
    } else return -1;
    if (strlen(name)>=32) return -1;
    size_t n=(size_t)(p-name);
    memcpy(disk,name,n);
    disk[n]=0;
    if (*p) {
        if (!usb && *p++!='p') return -1;
        if (*p=='0'||number(p,255)<1) return -1;
    }
    return usb;
}

static int physical(const char *sys, const char *disk, const char *name,int usb) {
    static const char *const paths[]={
        "/sys/devices/platform/11230000.mmc","/sys/devices/platform/externdevice",
        "/sys/devices/platform/usb3_xhci","/sys/devices/platform/soc/11201000.usb0/11200000.xhci",
        "/sys/devices/platform/usb0/11200000.xhci","/sys/devices/platform/11201000.usb0/11200000.xhci"
    };
    char suffix[90];
    snprintf(suffix,sizeof(suffix),"/block/%s%s%s",disk,strcmp(name,disk)?"/":"",strcmp(name,disk)?name:"");
    const char *end=strstr(sys,"/block/");
    if (!end || strcmp(end,suffix)) return 0;
    if (usb) {
        const char *u=sys;
        while ((u=strstr(u,"/usb"))!=NULL) {
            u+=4;
            if (*u<'1' || *u>'9') continue;
            while (*u>='0' && *u<='9') ++u;
            if (*u=='/') break;
        }
        if (!u || u>end || !strstr(u,"/host")) return 0;
    } else if (!strstr(sys,"/mmc_host/mmc")) return 0;
    for (size_t i=usb?2:0;i<(usb?sizeof(paths)/sizeof(*paths):2);++i)
        if (!strncmp(sys,paths[i],strlen(paths[i]))) return 1;
    return 0;
}
static unsigned le16(const unsigned char *p) {return p[0]|((unsigned)p[1]<<8);}
static unsigned le32(const unsigned char *p) {return le16(p)|(le16(p+2)<<16);}

static const char *fat(const unsigned char *b) {
    if (b[510]!=0x55 || b[511]!=0xaa || (b[0]!=0xeb && b[0]!=0xe9)) return NULL;
    if (!memcmp(b+3,"EXFAT   ",8)) {
        for (int i=11;i<64;i++) if (b[i]) return NULL;
        if (b[108]<9 || b[108]>12 || b[108]+b[109]>25 || (b[110]!=1 && b[110]!=2)
            || !le32(b+84) || !le32(b+92) || le32(b+96)<2) return NULL;
        return "exfat";
    }
    unsigned sector=le16(b+11), cluster=b[13];
    if (sector<512 || sector>4096 || (sector&(sector-1)) || !cluster || (cluster&(cluster-1)) ||
        !le16(b+14) || (b[16]!=1 && b[16]!=2) || le16(b+17) || le16(b+19) || le16(b+22) ||
        !le32(b+32) || !le32(b+36) || le32(b+44)<2 || memcmp(b+82,"FAT32   ",8)) return NULL;
    return "vfat";
}

static int close_fail(int fd,int e) { close(fd); return fail(e); }

static int probe(const char *name, DeviceMedia *media, dev_t *dev) {
    char disk[32],path[128],sys[PATH_MAX],buf[64],text[64];
    int usb=parse_name(name,disk);
    if (usb<0) return fail(EINVAL);
    snprintf(path,sizeof(path),"/sys/class/block/%s",name);
    if (!realpath(path,sys) || !physical(sys,disk,name,usb)) return fail(ENODEV);
    snprintf(path,sizeof(path),"/sys/class/block/%s/removable",disk);
    if (attr(path,buf) || strcmp(buf,"1")) return fail(ENODEV);
    if (!usb) {
        snprintf(path,sizeof(path),"/sys/class/block/%s/device/type",disk);
        if (attr(path,buf) || strcmp(buf,"SD")) return fail(ENODEV);
    }
    snprintf(path,sizeof(path),"/sys/class/block/%s/dev",name);
    if (attr(path,buf)) return fail(ENODEV);
    snprintf(path,sizeof(path),"/dev/block/%s",name);
    int fd=open(path,O_RDONLY|O_CLOEXEC|O_NOFOLLOW|O_NONBLOCK);
    if (fd<0) return -1;
    struct stat s;
    if (fstat(fd,&s) || !S_ISBLK(s.st_mode)) return close_fail(fd,ENODEV);
    snprintf(text,sizeof(text),"%u:%u",(unsigned)major(s.st_rdev),(unsigned)minor(s.st_rdev));
    if (strcmp(text,buf)) return close_fail(fd,ENODEV);
    /* Check again with the device open to catch card replacement. */
    snprintf(path,sizeof(path),"/sys/class/block/%s",name);
    char current[PATH_MAX];
    if (!realpath(path,current) || strcmp(current,sys)) return close_fail(fd,ENODEV);
    unsigned char b[512];
    if (pread(fd,b,sizeof(b),0)!=(ssize_t)sizeof(b)) return close_fail(fd,EIO);
    const char *fs=fat(b);
    if (!fs) return close_fail(fd,ENOTSUP);
    memset(media,0,sizeof(*media));
    memcpy(media->name,name,strlen(name)+1);
    memcpy(media->fs,fs,strlen(fs)+1);
    media->usb=usb;
    *dev=s.st_rdev;
    return fd;
}

int device_scan(DeviceMedia *out,int capacity) {
    if (!out || capacity<=0) return fail(EINVAL);
#ifndef __ANDROID__
    return fail(ENOSYS);
#endif
    DIR *d=opendir("/sys/class/block");
    if (!d) return -1;
    int count=0;
    while (count<capacity && count<DEVICE_MAX_MEDIA) {
        errno=0;
        struct dirent *entry=readdir(d);
        if (!entry) {
            int e=errno;
            closedir(d);
            return e?fail(e):count;
        }
        dev_t dev;
        int fd=probe(entry->d_name,&out[count],&dev);
        if (fd>=0) {close(fd); ++count;}
    }
    closedir(d);
    return count;
}

/* /mnt/staging is created 0700 root by init. A fresh random child per
 * mount avoids overlaying an existing recovery/vold mount. Verify both
 * device number and mount ID before releasing a mount we own. */
static char root[96];
static dev_t owned_dev;
static unsigned owned_id;
static int mount_id(dev_t dev,const char *target,unsigned *out) {
    FILE *f=fopen("/proc/self/mountinfo","re");
    if (!f) return -1;
    unsigned id,maj,min;
    int result=0;
    char *line=NULL;
    size_t size=0;
    while (getline(&line,&size,f)>0) {
        char path[128];
        if (sscanf(line,"%u %*u %u:%u %*s %127s",&id,&maj,&min,path)!=4) {
            result=fail(EIO); break;
        }
        if (maj!=major(dev) || min!=minor(dev)) continue;
        if (!target || !strcmp(target,path)) { if (out) *out=id; result=1; break; }
    }
    if (ferror(f)) result=fail(EIO);
    int e=errno;
    free(line);
    fclose(f);
    errno=e;
    return result;
}

const char *device_root(void) { return *root?root:NULL; }

static unsigned long mount_flags(int writable) {
    return MS_NODEV|MS_NOSUID|MS_NOEXEC|MS_NOATIME|(writable==1?0:MS_RDONLY);
}

int device_mount(const DeviceMedia *media,int writable) {
#ifdef __ANDROID__
    // Keep mount and unmount events local to the optional, short-lived UI child.
    static int isolated;
    if(!isolated) {
        if(unshare(CLONE_NEWNS)!=0 || mount(NULL,"/",NULL,MS_REC|MS_PRIVATE,NULL)!=0)return -1;
        isolated=1;
    }
#endif
    if (!media || !memchr(media->name,0,sizeof(media->name)) ||
        !memchr(media->fs,0,sizeof(media->fs)) || (writable!=0 && writable!=1))
        return fail(EINVAL);
    if (*root) return fail(EBUSY);
#ifndef __ANDROID__
    return fail(ENOSYS);
#endif
    DeviceMedia now;
    dev_t dev;
    int fd=probe(media->name,&now,&dev);
    if (fd<0) return -1;
    if (now.usb!=media->usb || strcmp(now.fs,media->fs)) return close_fail(fd,ENODEV);
    int busy=mount_id(dev,NULL,NULL);
    if (busy) return close_fail(fd,busy<0?errno:EBUSY);
    struct stat s;
    if (lstat("/mnt/staging",&s) || !S_ISDIR(s.st_mode) || s.st_uid || (s.st_mode&0022))
        return close_fail(fd,EPERM);
    char tmp[]="/mnt/staging/terra-XXXXXX";
    if (!mkdtemp(tmp)) return close_fail(fd,errno);
    char pinned[48];
    snprintf(pinned,sizeof(pinned),"/proc/self/fd/%d",fd);
    /* The shipped kernel defaults VFAT to ISO-8859-1. Ask for UTF-8
     * long names explicitly so Cyrillic file names round-trip. */
    const char *options=!strcmp(now.fs,"vfat")
        ?"uid=0,gid=0,umask=077,utf8=1":"uid=0,gid=0,umask=077";
    if (mount(pinned,tmp,now.fs,mount_flags(writable),options)<0) {
        int e=errno;
        rmdir(tmp);
        return close_fail(fd,e);
    }
    close(fd);
    if (lstat(tmp,&s) || !S_ISDIR(s.st_mode) || s.st_dev!=dev ||
        mount_id(dev,tmp,&owned_id)!=1) {
        /* Only the fresh mount created by this invocation can be here. */
        if (!umount2(tmp,UMOUNT_NOFOLLOW)) rmdir(tmp);
        return fail(EIO);
    }
    owned_dev=dev;
    memcpy(root,tmp,sizeof(tmp));
    return 0;
}

int device_unmount(void) {
    if (!*root) return 0;
#ifndef __ANDROID__
    return fail(ENOSYS);
#endif
    unsigned id=0;
    struct stat s;
    if (lstat(root,&s) || !S_ISDIR(s.st_mode) || s.st_dev!=owned_dev ||
        mount_id(owned_dev,root,&id)!=1 || id!=owned_id) return fail(ESTALE);
    /* No forced or lazy unmount. The caller must close file handles first. */
    if (umount2(root,UMOUNT_NOFOLLOW)<0) return -1;
    rmdir(root);
    root[0]=0;
    owned_id=0;
    owned_dev=0;
    return 0;
}

int device_start_android(void) {
#ifdef __ANDROID__
    if (!device_manual(1) || device_root())return fail(EBUSY);
    sync();
    return __system_property_set("sys.powerctl","reboot,");
#else
    return fail(ENOSYS);
#endif
}
