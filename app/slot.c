#ifndef _GNU_SOURCE
#define _GNU_SOURCE
#endif
#include "slot.h"
#include <stdint.h>
#include <stdio.h>
#include <string.h>
#include <zlib.h>

#ifdef __ANDROID__
#include <android/binder_ibinder.h>
#include <android/binder_parcel.h>
#include <android/binder_status.h>
#include "device.h"
#include <dlfcn.h>
#include <errno.h>
#include <poll.h>
#include <signal.h>
#include <sys/wait.h>
#include <fcntl.h>
#include <sys/stat.h>
#include <sys/system_properties.h>
#include <unistd.h>
#endif

/* Pinned rosemary boot HAL. Offset/layout per AOSP boot_control_definition.h
 * and bootloader_message.h. Validate BEFORE requesting service startup:
 * BootControl::Init otherwise repairs an invalid CRC or a missing VAB header. */
typedef struct { uint8_t control[32], vab[64]; } Metadata;
typedef struct { int32_t count,current,active,merge,bootable[2],success[2]; } HalState;
static int deny(char *err,const char *reason) {
    if (err) snprintf(err,256,"%s",reason);
    return -1;
}
static uint32_t u32(const uint8_t *p) {
    return p[0]|((uint32_t)p[1]<<8)|((uint32_t)p[2]<<16)|((uint32_t)p[3]<<24);
}
static int slot_index(const char *v) {
    if (v && !strcmp(v,"_a")) return 0;
    if (v && !strcmp(v,"_b")) return 1;
    return -1;
}
static int compatible(const char *v) {
    return !strcmp(v,"maltose") || !strcmp(v,"rosemary");
}
static int identity(const char *image,const char *product,const char *sku) {
    /* The ramdisk identifies as rosemary even on maltose.
     * Reject explicit mismatches, including other models in the common tree. */
    return compatible(image) && (!*product || compatible(product)) && (!*sku || compatible(sku));
}
static int targets(int current,const char *active,const char *target) {
    return current>=0 && current<2 && slot_index(active)==current &&
           slot_index(target)==1-current;
}
static int metadata_ok(const Metadata *m,int current,char *err) {
    const uint8_t *b=m->control, *v=m->vab;
    if (current<0 || current>1 || u32(b+4)!=0x42414342u || b[8]!=1 ||
        (b[9]&7)!=2 || u32(b+28)!=(uint32_t)crc32(0,b,28) ||
        v[0]!=2 || u32(v+1)!=0x56740ab0u)
        return deny(err,"Не удалось проверить метаданные A/B.");
    /* HAL alone maps SNAPSHOTTED to NONE on the source slot. */
    if ((b[9]&0xc0)!=0 || (b[10]&7)!=0 || v[5]!=0)
        return deny(err,"Снимок обновления ещё активен. Заверши обновление в Android.");
    int i=12+2*current, other=12+2*(1-current);
    if ((b[i]&15)==0 || (b[i]&15)<(b[other]&15) ||
        !(b[i]&0x70) || !(b[i]&0x80) || (b[i+1]&1))
        return deny(err,"Текущий слот не подтверждён. Загрузи Android и проверь обновление.");
    if ((b[other]&0x70) && !(b[other]&0x80))
        return deny(err,"Другой слот ожидает проверки. Сначала заверши обновление.");
    return 0;
}
static int gate(const Metadata *before,const Metadata *after,int current,
                const HalState *s,char *err) {
    if (metadata_ok(before,current,err)) return -1;
    if (memcmp(before,after,sizeof(*before)))
        return deny(err,"Состояние слотов изменилось. Повтори проверку.");
    if (s->count!=2 || s->current!=current || s->active!=current)
        return deny(err,"Назначен другой слот загрузки. Сначала загрузи Android.");
    if (s->merge!=0)
        return deny(err,"Не подтверждено завершение обновления A/B.");
    for (int i=0;i<2;++i) {
        unsigned b=before->control[12+2*i];
        int bootable=(b&0x70)!=0, successful=bootable && (b&0x80)!=0;
        if (s->bootable[i]!=bootable || s->success[i]!=successful)
            return deny(err,"Boot HAL и метаданные слотов не совпадают.");
    }
    return 0;
}

#ifdef __ANDROID__
static int read_metadata(Metadata *m) {
    int fd=open("/dev/block/by-name/misc",O_RDONLY|O_CLOEXEC);
    if (fd<0) return -1;
    struct stat s;
    int ok=!fstat(fd,&s) && S_ISBLK(s.st_mode) &&
        pread(fd,m->control,sizeof(m->control),2048)==(ssize_t)sizeof(m->control) &&
        pread(fd,m->vab,sizeof(m->vab),32768)==(ssize_t)sizeof(m->vab);
    close(fd);
    return ok?0:-1;
}

/* Frozen android.hardware.boot.IBootControl V1, transaction numbers
 * FIRST_CALL_TRANSACTION + declaration index. No setter or mark methods. */
enum { ACTIVE=1,CURRENT=2,COUNT=3,MERGE=4,BOOTABLE=6,SUCCESS=7 };
static int query(AIBinder *service,unsigned code,int slot,int32_t *value) {
    if (code!=ACTIVE && code!=CURRENT && code!=COUNT && code!=MERGE &&
        code!=BOOTABLE && code!=SUCCESS) return -1;
    AParcel *in=NULL,*out=NULL;
    AStatus *status=NULL;
    int rc=-1;
    if (AIBinder_prepareTransaction(service,&in)!=STATUS_OK) goto done;
    if (code==BOOTABLE || code==SUCCESS) {
        if ((slot!=0 && slot!=1) || AParcel_writeInt32(in,slot)!=STATUS_OK) goto done;
    }
    if (AIBinder_transact(service,code,&in,&out,0)!=STATUS_OK || !out ||
        AParcel_readStatusHeader(out,&status)!=STATUS_OK || !status ||
        !AStatus_isOk(status)) goto done;
    /* Stable AIDL writes both boolean and int-backed enums as int32. */
    if (AParcel_readInt32(out,value)==STATUS_OK) rc=0;
done:
    if (status) AStatus_delete(status);
    if (out) AParcel_delete(out);
    if (in) AParcel_delete(in);
    return rc;
}
static void *no_create(void *args) {return args;}
static void no_destroy(void *data) {(void)data;}
static binder_status_t no_calls(AIBinder *b,transaction_code_t code,const AParcel *in,AParcel *out) {
    (void)b; (void)code; (void)in; (void)out;
    return STATUS_UNKNOWN_TRANSACTION;
}

#define BOOT_DESCRIPTOR "android.hardware.boot.IBootControl"
static AIBinder *boot_service(void) {
    typedef AIBinder *(*lookup_fn)(const char *);
    /* The recovery starts class hal, but vendor.boot-default belongs to
     * early_hal. Its shipped rc registers this AIDL instance for lazy
     * startup. Request it through servicemanager, without ctl.start. */
    lookup_fn lookup=(lookup_fn)dlsym(RTLD_DEFAULT,"AServiceManager_waitForService");
    return lookup?lookup(BOOT_DESCRIPTOR "/default"):NULL;
}

static int query_hal(HalState *s) {
    static AIBinder_Class *cls;
    if (!cls) cls=AIBinder_Class_define(BOOT_DESCRIPTOR,no_create,no_destroy,no_calls);
    if (!cls) return -1;
    AIBinder *service=boot_service();
    if (!service) return -1;
    int rc=-1;
    if (AIBinder_associateClass(service,cls) &&
        !query(service,COUNT,-1,&s->count) && s->count==2 &&
        !query(service,CURRENT,-1,&s->current) &&
        !query(service,ACTIVE,-1,&s->active) &&
        !query(service,MERGE,-1,&s->merge) &&
        !query(service,BOOTABLE,0,&s->bootable[0]) &&
        !query(service,BOOTABLE,1,&s->bootable[1]) &&
        !query(service,SUCCESS,0,&s->success[0]) &&
        !query(service,SUCCESS,1,&s->success[1])) rc=0;
    AIBinder_decStrong(service);
    return rc;
}
/* Keep all Binder state in a short-lived child. An unavailable HAL or
 * a stalled transaction must never hang the interactive recovery. */
static int read_hal(HalState *s) {
    int p[2];
    if (pipe2(p,O_CLOEXEC)!=0) return -1;
    pid_t pid=fork();
    if (pid==0) {
        close(p[0]);
        HalState result={0};
        if (query_hal(&result)) _exit(1);
        _exit(write(p[1],&result,sizeof(result))==(ssize_t)sizeof(result)?0:1);
    }
    close(p[1]);
    if (pid<0) {close(p[0]);return -1;}
    struct pollfd f={.fd=p[0],.events=POLLIN};
    int ready=poll(&f,1,4000);
    int ok=ready>0 && (f.revents&POLLIN) &&
        read(p[0],s,sizeof(*s))==(ssize_t)sizeof(*s);
    close(p[0]);
    if (ready<=0) kill(pid,SIGKILL);
    int status=0;
    pid_t done;
    do {done=waitpid(pid,&status,0);} while (done<0 && errno==EINTR);
    return ok && done==pid && WIFEXITED(status) && WEXITSTATUS(status)==0?0:-1;
}

static void property(const char *key,char v[PROP_VALUE_MAX]) {
    v[0]=0;
    __system_property_get(key,v);
}
#else
/* Host simulation never accesses block devices, properties or Binder. */
#define PROP_VALUE_MAX 96
static void property(const char *key,char *v) {(void)key; *v=0;}
static int read_metadata(Metadata *m) {(void)m;return -1;}
static int read_hal(HalState *s) {(void)s;return -1;}
#endif

static int check(int restore,const char *active,const char *target,char *err) {
    if (err) *err=0;
    char image[PROP_VALUE_MAX],product[PROP_VALUE_MAX],sku[PROP_VALUE_MAX],slot[PROP_VALUE_MAX];
    property("ro.product.bootimage.device",image);
    property("ro.product.device",product);
    property("ro.boot.product.vendor.sku",sku);
    property("ro.boot.slot_suffix",slot);
    if (!identity(image,product,sku)) return deny(err,"Требуется Redmi Note 10S (rosemary или maltose).");
    int current=slot_index(slot);
    if (current<0 || (restore && !targets(current,active,target)))
        return deny(err,"Проверка слота не пройдена. Текущий слот менять нельзя.");
#ifdef __ANDROID__
    if (!device_manual(1)) return deny(err,"Есть команда загрузчика. Вернись в штатное recovery.");
#endif
    Metadata before,after;
    if (read_metadata(&before)) return deny(err,"Не удалось прочитать состояние A/B.");
    if (metadata_ok(&before,current,err)) return -1;
    HalState s={0};
    if (read_hal(&s)) return deny(err,"Служба Boot HAL недоступна. Операция отменена.");
    if (read_metadata(&after)) return deny(err,"Повторная проверка A/B не удалась.");
#ifdef __ANDROID__
    if (!device_manual(1)) return deny(err,"Состояние загрузчика изменилось.");
#endif
    return gate(&before,&after,current,&s,err);
}
int device_restore_ready(const char *active,const char *target,char err[256]) {
    return check(1,active,target,err);
}
int device_ota_ready(char err[256]) {
    return check(0,NULL,NULL,err);
}
