#ifndef _GNU_SOURCE
#define _GNU_SOURCE
#endif
#include "host.h"
#include "fox_protocol.h"
#include "terra_fox.h"
#include <errno.h>
#include <fcntl.h>
#include <linux/memfd.h>
#include <linux/types.h>
#include <minuitwrp/minui.h>
#include <poll.h>
#include <signal.h>
#include <spawn.h>
#include <stdint.h>
#include <sys/mman.h>
#include <sys/socket.h>
#include <sys/stat.h>
#include <sys/wait.h>
#include <time.h>
#include <unistd.h>

namespace {
static_assert(TF_SOCKET==3 && TF_FRAME==4,"spawn descriptor layout");
static_assert(sizeof(uint32_t)*TF_WIDTH*TF_HEIGHT==TF_BYTES,"frame size");

/* Never accept a path, executable search order or environment from IPC. */
static pid_t start_child(const char *path,int socket_fd,int frame_fd) {
    // The originals might themselves occupy 0..4. Duplicate both above
    // this range before any spawn action touches the target descriptors.
    int ipc=fcntl(socket_fd,F_DUPFD_CLOEXEC,TF_FRAME+1);
    if (ipc<0) return -1;
    int frame=fcntl(frame_fd,F_DUPFD_CLOEXEC,TF_FRAME+1);
    if (frame<0) {close(ipc);return -1;}
    posix_spawn_file_actions_t actions;
    posix_spawnattr_t attrs;
    pid_t pid=-1;
    if (posix_spawn_file_actions_init(&actions)==0) {
        if (posix_spawnattr_init(&attrs)==0) {
            int ok=!posix_spawn_file_actions_addopen(&actions,0,"/dev/null",O_RDWR,0) &&
                   !posix_spawn_file_actions_adddup2(&actions,0,1) &&
                   !posix_spawn_file_actions_adddup2(&actions,0,2) &&
                   !posix_spawn_file_actions_adddup2(&actions,ipc,TF_SOCKET) &&
                   !posix_spawn_file_actions_adddup2(&actions,frame,TF_FRAME);
            // The supervisor must be able to reap an orphaned installer,
            // and its worker uses SIGTERM for parent-death notification.
            sigset_t defaults,mask;
            sigemptyset(&defaults);
            sigaddset(&defaults,SIGCHLD);
            sigaddset(&defaults,SIGTERM);
            sigemptyset(&mask);
            short flags=POSIX_SPAWN_SETSIGDEF|POSIX_SPAWN_SETSIGMASK;
#ifdef POSIX_SPAWN_CLOEXEC_DEFAULT
            // Bionic marks inherited descriptors close-on-exec before dup2.
            flags|=POSIX_SPAWN_CLOEXEC_DEFAULT;
#elif defined(__GLIBC__)
            // Linux host tests only.
            ok=ok && !posix_spawn_file_actions_addclosefrom_np(&actions,TF_FRAME+1);
#else
            ok=0;
#endif
            ok=ok && !posix_spawnattr_setsigdefault(&attrs,&defaults) &&
                    !posix_spawnattr_setsigmask(&attrs,&mask) &&
                    !posix_spawnattr_setflags(&attrs,flags);
            char mode[]=TF_ARG;
            char env_path[]="PATH=/system/bin:/sbin";
            char env_root[]="ANDROID_ROOT=/system";
            char env_data[]="ANDROID_DATA=/data";
            char env_temp[]="TMPDIR=/tmp";
            char *argv[]={const_cast<char *>(path),mode,nullptr};
            char *env[]={env_path,env_root,env_data,env_temp,nullptr};
            if (!ok || posix_spawn(&pid,path,&actions,&attrs,argv,env)!=0) pid=-1;
            posix_spawnattr_destroy(&attrs);
        }
        posix_spawn_file_actions_destroy(&actions);
    }
    close(frame);
    close(ipc);
    return pid;
}

static int64_t monotonic_ms() {
    timespec t={};
    if (clock_gettime(CLOCK_MONOTONIC,&t)) return -1;
    return int64_t(t.tv_sec)*1000+t.tv_nsec/1000000;
}

// A two-byte buffer rejects oversize records. No received file descriptors,
// strings or ancillary information are accepted on this private channel.
static int receive_byte(int fd,int64_t deadline) {
    for (;;) {
        int timeout=-1;
        if (deadline>=0) {
            int64_t now=monotonic_ms();
            if (now<0 || now>=deadline) return -1;
            timeout=static_cast<int>(deadline-now);
        }
        pollfd p={fd,POLLIN,0};
        int rc=poll(&p,1,timeout);
        if (rc<0 && errno==EINTR) continue;
        if (rc<=0 || !(p.revents&POLLIN)) return -1;
        unsigned char record[2]={};
        iovec vec={record,sizeof(record)};
        msghdr msg={};
        msg.msg_iov=&vec;
        msg.msg_iovlen=1;
        ssize_t n=recvmsg(fd,&msg,MSG_DONTWAIT);
        if (n<0 && (errno==EINTR || errno==EAGAIN)) continue;
        if (n!=1 || (msg.msg_flags&(MSG_TRUNC|MSG_CTRUNC))) return -1;
        return record[0];
    }
}
static bool reply(int fd,unsigned char value) {
    ssize_t n;
    do {n=send(fd,&value,1,MSG_NOSIGNAL|MSG_DONTWAIT);} while(n<0 && errno==EINTR);
    return n==1;
}

// OrangeFox coordinates are (x,y,width,height), unlike AOSP's endpoint API.
static void draw(const uint32_t *frame,int w,int h) {
    gr_noclip();
    uint32_t previous=0xffffffffu;
    for (int row=0;row<TF_HEIGHT;row++) {
        int y=row*h/TF_HEIGHT, end_y=(row+1)*h/TF_HEIGHT;
        if (end_y==y) continue;
        const uint32_t *line=frame+row*TF_WIDTH;
        for (int col=0;col<TF_WIDTH;) {
            int x=col*w/TF_WIDTH;
            uint32_t c=line[col]&0xffffffu;
            do {++col;} while(col<TF_WIDTH && (line[col]&0xffffffu)==c);
            int end_x=col*w/TF_WIDTH;
            if (end_x==x) continue;
            if (previous!=c) {
                gr_color((c>>16)&255,(c>>8)&255,c&255,255);
                previous=c;
            }
            gr_fill(x,y,end_x-x,end_y-y);
        }
    }
    gr_flip();
}
static void blank(int w,int h) {
    gr_noclip();
    gr_color(0,0,0,255);
    gr_fill(0,0,w,h);
    gr_flip();
}
static int native_owner(int w,int h) {
    // minuitwrp's gui_init opened evdev once. Those handles were closed
    // before spawn. Open fresh ones only while the native page owns input.
    blank(w,h);
    if (ev_init()!=0) {ev_exit();return TF_MISSING;}
    int result=terra_fox_request_owner_unlock();
    ev_exit();
    blank(w,h);
    if (result==TERRA_FOX_UNLOCKED && terra_fox_owner_state()==TERRA_FOX_UNLOCKED)
        return TF_OPEN;
    return result==TERRA_FOX_LOCKED?TF_LOCKED:TF_MISSING;
}

static int consume(int fd,pid_t pid,const uint32_t *frame,int w,int h,int startup_ms) {
    bool first=true,requested=false;
    const int64_t start=monotonic_ms();
    while (start>=0) {
        int msg=receive_byte(fd,first?start+startup_ms:-1);
        if (msg==TF_DONE) {first=false;break;}
        if (msg==TF_DRAW) {
            first=false;
            draw(frame,w,h);
            if (!reply(fd,TF_ACK)) break;
        } else if (msg==TF_UNLOCK && !first) {
            requested=true;
            int result=native_owner(w,h);
            if (!reply(fd,static_cast<unsigned char>(result))) break;
        } else break;
    }
    shutdown(fd,SHUT_RDWR);
    close(fd);
    // There is no operation timeout after the first frame. The dedicated UI
    // supervisor stays alive until its updater and all descendants finish.
    int status=0;
    pid_t got;
    do {got=waitpid(pid,&status,WNOHANG);} while (got<0 && errno==EINTR);
    if (got==0) {
        if (first) kill(pid,SIGKILL);
        do {got=waitpid(pid,&status,0);} while (got<0 && errno==EINTR);
    }
    return requested?1:0;
}

static int session(const char *path,int startup_ms) {
    int w=gr_fb_width(),h=gr_fb_height();
    if (w<=0 || h<=0 || w>8192 || h>8192) return 0;
    struct stat s;
    if (lstat(path,&s) || !S_ISREG(s.st_mode) || (s.st_mode&0022) || !(s.st_mode&S_IXUSR)) return 0;
#ifdef __ANDROID__
    if (s.st_uid!=0) return 0;
#endif
    int mem=memfd_create("terra-ui",MFD_CLOEXEC|MFD_ALLOW_SEALING);
    if (mem<0) return 0;
    if (ftruncate(mem,TF_BYTES) ||
        fcntl(mem,F_ADD_SEALS,F_SEAL_SHRINK|F_SEAL_GROW|F_SEAL_SEAL)<0) {
        close(mem);
        return 0;
    }
    void *view=mmap(nullptr,TF_BYTES,PROT_READ,MAP_SHARED,mem,0);
    if (view==MAP_FAILED) {close(mem);return 0;}
    int pair[2],used=0;
    if (!socketpair(AF_UNIX,SOCK_SEQPACKET|SOCK_CLOEXEC,0,pair)) {
        ev_exit();
        pid_t pid=start_child(path,pair[1],mem);
        close(pair[1]);
        if (pid>0)
            used=consume(pair[0],pid,static_cast<const uint32_t *>(view),w,h,startup_ms);
        else close(pair[0]);
        ev_init();
    }
    munmap(view,TF_BYTES);
    close(mem);
    return used;
}
} // namespace

extern "C" int terra_fox_session(void) {
    return session(TF_EXEC,15000);
}
