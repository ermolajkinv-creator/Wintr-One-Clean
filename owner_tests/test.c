#define _GNU_SOURCE 1
#include <stdarg.h>
#include <assert.h>
#include <stdio.h>
#include <sys/ioctl.h>
#include <sys/stat.h>
#include <sys/vfs.h>
#include <linux/fscrypt.h>
#include <linux/magic.h>
#include <unistd.h>
#include <fcntl.h>
#include <string.h>
/* No block device, secret or recovery directory is opened in this test. */
static int ok,version=2,found=1,lost,denied,other;
static int fake_open(const char *p,int flags){
    assert(!strcmp(p,"/data") && flags==(O_DIRECTORY|O_RDONLY|O_NOFOLLOW|O_CLOEXEC));
    return denied?-1:10;
}
static int fake_openat(int fd,const char *p,int flags){
    assert(fd==10 || fd==11);
    assert(!strcmp(p,fd==10?"media":"0") && (flags&O_NOFOLLOW));
    return fd+1;
}
static int fake_fstat(int fd,struct stat *s){
    memset(s,0,sizeof *s);s->st_ino=fd+(fd==12&&lost);
    s->st_dev=31+(fd==11&&other);
    return 0;
}
static int fake_fs(int fd,struct statfs *s){
    assert(fd==10);
    s->f_type=ok?F2FS_SUPER_MAGIC:TMPFS_MAGIC;
    return 0;
}
static int fake_ioctl(int fd,unsigned long op,void *arg){
    assert(fd==12);
    if(op==FS_IOC_GET_ENCRYPTION_POLICY_EX){
        struct fscrypt_get_policy_ex_arg *p=arg;
        p->policy_size=sizeof(p->policy.v2);
        p->policy.version=version;
        return 0;
    }
    assert(op==FS_IOC_GET_ENCRYPTION_KEY_STATUS);
    struct fscrypt_get_key_status_arg *q=arg;
    assert(q->key_spec.type==FSCRYPT_KEY_SPEC_TYPE_IDENTIFIER);
    q->status=found?FSCRYPT_KEY_STATUS_PRESENT:FSCRYPT_KEY_STATUS_ABSENT;
    return 0;
}
#define open fake_open
#define openat fake_openat
#define fstat fake_fstat
#define fstatfs fake_fs
#define ioctl fake_ioctl
#define close(fd) ((void)(fd))
#include "../app/owner.c"
int main(void){
    assert(!owner_media());
    assert(!owner_confirm_mount());
    ok=1;version=0;assert(!owner_confirm_mount());
    version=2;found=0;assert(!owner_confirm_mount());
    found=1;other=1;assert(!owner_confirm_mount());
    other=0;assert(owner_confirm_mount());assert(!strcmp(owner_media(),"/data/media/0"));
    lost=1;assert(!owner_media());lost=0;assert(!owner_media());
    assert(owner_confirm_mount());found=0;assert(!owner_media());found=1;assert(!owner_media());
    assert(owner_confirm_mount());denied=1;assert(!owner_media());denied=0;assert(!owner_media());
    assert(owner_confirm_mount());owner_end();assert(!owner_media());
    puts("PASS owner scope: mount, type, access revocation, F2FS and v2 policy, CE presence, identity, cleanup.");
}
