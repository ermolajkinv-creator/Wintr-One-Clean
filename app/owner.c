#define _GNU_SOURCE 1
#include "owner.h"
#include <sys/ioctl.h>
#include <sys/stat.h>
#include <sys/vfs.h>
#include <linux/fscrypt.h>
#include <linux/magic.h>
#include <unistd.h>
#include <fcntl.h>
#include <string.h>

/* A metadata mount alone says nothing about owner CE. Require the registered
 * v2 policy to be present in the filesystem after native UI confirmation.
 * Both ioctls below query public policy/status only. No raw keys or key blobs. */
static struct stat confirmed;
static int authorized;
static int present(int fd) {
    struct fscrypt_get_policy_ex_arg info={0};
    info.policy_size=sizeof(info.policy);
    if(ioctl(fd,FS_IOC_GET_ENCRYPTION_POLICY_EX,&info)<0 ||
       info.policy_size!=sizeof(info.policy.v2) ||
       info.policy.version!=FSCRYPT_POLICY_V2)return 0;
    struct fscrypt_get_key_status_arg status={0};
    status.key_spec.type=FSCRYPT_KEY_SPEC_TYPE_IDENTIFIER;
    memcpy(status.key_spec.u.identifier,info.policy.v2.master_key_identifier,
           sizeof(status.key_spec.u.identifier));
    return ioctl(fd,FS_IOC_GET_ENCRYPTION_KEY_STATUS,&status)==0 &&
           status.status==FSCRYPT_KEY_STATUS_PRESENT;
}
static int inspect(struct stat *id){
    int flags=O_DIRECTORY|O_RDONLY|O_NOFOLLOW|O_CLOEXEC;
    int data=open("/data",flags);
    if(data<0)return 0;
    int media=openat(data,"media",flags);
    int owner=media<0?-1:openat(media,"0",flags);
    struct stat s,m;
    struct statfs fs;
    int ok=owner>=0 && fstatfs(data,&fs)==0 && (unsigned long)fs.f_type==F2FS_SUPER_MAGIC &&
        !fstat(data,&s) && !fstat(media,&m) && !fstat(owner,id) &&
        id->st_dev==s.st_dev && id->st_dev==m.st_dev && present(owner);
    if(owner>=0)close(owner);
    if(media>=0)close(media);
    close(data);
    return ok;
}
void owner_end(void){authorized=0;memset(&confirmed,0,sizeof confirmed);}
int owner_confirm_mount(void){
    owner_end();
    return authorized=inspect(&confirmed);
}
const char *owner_media(void){
    struct stat current;
    if(!authorized)return NULL;
    if(!inspect(&current) || current.st_dev!=confirmed.st_dev || current.st_ino!=confirmed.st_ino){
        owner_end();
        return NULL;
    }
    return "/data/media/0";
}
