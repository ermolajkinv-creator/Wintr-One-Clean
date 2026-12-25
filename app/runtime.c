#ifndef _GNU_SOURCE
#define _GNU_SOURCE
#endif
#include "ui.h"
#include "device.h"
#include "storage.h"
#include <errno.h>
#include <unistd.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <fcntl.h>
#include <poll.h>
#include <time.h>
#include <signal.h>
#include <sys/wait.h>
#include <sys/ioctl.h>
#include <sys/prctl.h>
#include <dlfcn.h>
#include <linux/input.h>
#include <string.h>

#include "owner.h"
#include "fox_protocol.h"
#include <sys/stat.h>
#include <sys/mman.h>
#include <sys/socket.h>
#include <sys/resource.h>
#include <stdlib.h>

static void *shared;
static int disconnected;
static int request(unsigned char code) {
    unsigned char reply[2]={0};
    ssize_t n;
    if(disconnected)return -1;
    do n=send(TF_SOCKET,&code,1,MSG_NOSIGNAL);while(n<0 && errno==EINTR);
    if(n==1){
        do n=recv(TF_SOCKET,reply,sizeof reply,0);while(n<0 && errno==EINTR);
        if(n==1)return reply[0];
    }
    disconnected=1;
    return -1;
}
static int private_session(void){
    struct ucred peer={0};
    socklen_t len=sizeof(peer);
    int type=0;
    struct stat st;
    if(getuid()!=0 || geteuid()!=0 || getsockopt(TF_SOCKET,SOL_SOCKET,SO_PEERCRED,&peer,&len) ||
       len!=sizeof(peer) || peer.uid!=0 || peer.pid!=getppid())return 0;
    len=sizeof(type);
    return !getsockopt(TF_SOCKET,SOL_SOCKET,SO_TYPE,&type,&len) && type==SOCK_SEQPACKET &&
        !fstat(TF_FRAME,&st) && S_ISREG(st.st_mode) && st.st_size==TF_BYTES &&
        fcntl(TF_SOCKET,F_SETFD,FD_CLOEXEC)==0 && fcntl(TF_FRAME,F_SETFD,FD_CLOEXEC)==0;
}
int64_t millis(void){
    struct timespec t={0};clock_gettime(CLOCK_MONOTONIC,&t);
    return (int64_t)t.tv_sec*1000+t.tv_nsec/1000000;
}
void display(void){
    _Static_assert(sizeof pixels==TF_BYTES,"frame size");
    if(disconnected)return;
    memcpy(shared,pixels,TF_BYTES);
    if(request(TF_DRAW)!=TF_ACK)disconnected=1;
}

enum {MAX_INPUTS=32};
struct Input {
    struct input_absinfo rx,ry;
    int x,y,slot,mt,valid,down,release,started,skip;
    int64_t when;
};
static struct pollfd fds[MAX_INPUTS];
static struct Input inputs[MAX_INPUTS];
static int nfds;
static int coord(int v,const struct input_absinfo *a,int extent){
    if(v<a->minimum||v>a->maximum||a->maximum<=a->minimum)return -1;
    return (int)(((int64_t)v-a->minimum)*(extent-1)/((int64_t)a->maximum-a->minimum));
}
static int absrange(int fd,struct Input *i,int u,int v){
    return ioctl(fd,EVIOCGABS(u),&i->rx)==0&&ioctl(fd,EVIOCGABS(v),&i->ry)==0
        &&i->rx.maximum>i->rx.minimum&&i->ry.maximum>i->ry.minimum;
}
static int haskey(const unsigned char *b,int k){return b[k/8]&(1u<<(k%8));}
static void open_inputs(void){
    nfds=0;
    for(int i=0;i<MAX_INPUTS;i++){
        char name[64];
        snprintf(name,sizeof name,"/dev/input/event%d",i);
        int fd=open(name,O_RDONLY|O_NONBLOCK|O_CLOEXEC);
        if(fd<0)continue;
        unsigned char map[(KEY_MAX+8)/8]={0};
        ioctl(fd,EVIOCGBIT(EV_KEY,sizeof map),map);
        struct Input *p=inputs+nfds;
        p->mt=absrange(fd,p,ABS_MT_POSITION_X,ABS_MT_POSITION_Y);
        p->valid=p->mt||(haskey(map,BTN_TOUCH)&&absrange(fd,p,ABS_X,ABS_Y));
        if(!p->valid&&!haskey(map,KEY_VOLUMEUP)&&!haskey(map,KEY_VOLUMEDOWN)&&!haskey(map,KEY_POWER)){
            close(fd);continue;
        }
        fds[nfds++]=(struct pollfd){fd,POLLIN,0};
    }
}
static void down(struct Input *i){
    if(!i->down){
        i->when=millis();i->down=1;i->release=0;i->started=0;
        i->x=i->y=-1;
    }
}
static int handle(struct Input *i,struct input_event e){
    int c=e.code,v=e.value;
    if(e.type==EV_KEY){
        if(v==1){
            if(c==KEY_VOLUMEUP){press(-1);return 1;}
            if(c==KEY_VOLUMEDOWN){press(1);return 1;}
            if(c==KEY_ENTER||c==KEY_POWER){press(0);return 1;}
            if(c==KEY_BACK){press(2);return 1;}
        }
        if(i->valid&&c==BTN_TOUCH){
            if(v==1)down(i);
            if(!v&&i->down)i->release=1;
        }
    }
    if(!i->valid)return 0;
    if(e.type==EV_ABS){
        if(c==ABS_MT_SLOT){i->slot=v;if(v&&i->down)i->skip=1;}
        if(i->mt&&i->slot)return 0;
        if(i->mt&&c==ABS_MT_TRACKING_ID){
            if(v>=0)down(i);
            else if(i->down)i->release=1;
        }
        if(c==(i->mt?ABS_MT_POSITION_X:ABS_X))i->x=coord(v,&i->rx,360);
        if(c==(i->mt?ABS_MT_POSITION_Y:ABS_Y))i->y=coord(v,&i->ry,800);
    }
    if(e.type==EV_SYN&&c==SYN_DROPPED){i->down=0;i->skip=0;i->release=0;}
    if(e.type==EV_SYN&&c==SYN_REPORT&&i->down){
        if(i->x>=0&&i->y>=0&&!i->started)i->started=1;
        if(i->release){
            int valid=i->started&&!i->skip&&millis()-i->when<1800;
            i->skip=i->down=i->release=0;
            if(valid){tap(i->x,i->y);return 1;}
        }
    }
    return 0;
}
static void drain(void){
    struct input_event b[64];
    for(int i=0;i<nfds;i++){
        // Never replay touches queued while calculating or copying data.
        for(int j=0;j<32&&read(fds[i].fd,b,sizeof b)>0;j++){}
        inputs[i].down=inputs[i].started=inputs[i].skip=inputs[i].release=0;
    }
}
static void close_inputs(void){
    for(int i=0;i<nfds;i++)if(fds[i].fd>=0)close(fds[i].fd);
    memset(fds,0,sizeof fds);
    memset(inputs,0,sizeof inputs);
    nfds=0;
}
int owner_unlock(void){
    if(owner_media())return OWNER_OK;
    /* Terra has no input device open while OrangeFox handles the PIN. */
    close_inputs();
    int status=request(TF_UNLOCK);
    if(status<0)return OWNER_IO_ERROR;
    open_inputs();
    drain();
    if(!nfds){disconnected=1;return OWNER_IO_ERROR;}
    if(status==TF_LOCKED)return OWNER_DENIED;
    if(status==TF_MISSING)return OWNER_UNSUPPORTED;
    if(status!=TF_OPEN){disconnected=1;return OWNER_IO_ERROR;}
    return owner_confirm_mount()?OWNER_OK:OWNER_MEDIA_ERROR;
}
static void session(void){
    if(!font_init())return;
    open_inputs();
    if(!nfds)return;
    startup();
    boot_menu(8);
    drain();
    int64_t first=millis(),last=first;
    int remaining=8;
    while(!go_stock() && !disconnected){
        int64_t now=millis();
        if(!active()){
            int timeleft=8-(int)((now-first)/1000);
            if(timeleft<1)break;
            if(timeleft!=remaining)boot_menu(remaining=timeleft);
        }else if(now-last>300000)break;
        int n=poll(fds,nfds,200);
        if(n<0){if(errno==EINTR)continue;break;}
        if(!n)continue;
        int changed=0,live=0;
        for(int f=0;f<nfds&&!changed;f++){
            if(fds[f].revents&(POLLERR|POLLNVAL|POLLHUP)){
                if(fds[f].fd>=0)close(fds[f].fd);
                fds[f].fd=-1;
            }
            if(fds[f].fd<0)continue;
            live++;
            if(!(fds[f].revents&POLLIN))continue;
            struct input_event events[32];
            ssize_t len=read(fds[f].fd,events,sizeof events);
            for(ssize_t p=0;p<len/(ssize_t)sizeof *events;p++){
                if(handle(inputs+f,events[p])){changed=1;break;}
            }
        }
        if(!live)break;
        if(changed){drain();last=millis();}
    }
    cleanup();
    close_inputs();
    owner_end();
}
#ifndef TERRA_ABI_CHECK
int main(int argc,char **argv){
    if(argc!=2 || strcmp(argv[1],TF_ARG) || !private_session() ||
       !device_manual(1) || prctl(PR_SET_CHILD_SUBREAPER,1,0,0,0)<0)return 70;
    struct rlimit zero={0,0};
    if(setrlimit(RLIMIT_CORE,&zero))return 71;
    shared=mmap(NULL,TF_BYTES,PROT_READ|PROT_WRITE,MAP_SHARED,TF_FRAME,0);
    if(shared==MAP_FAILED)return 72;
    close(TF_FRAME);
    pid_t pid=fork();
    if(pid==0){
        if(prctl(PR_SET_PDEATHSIG,SIGTERM)<0 || getppid()==1)_exit(73);
        session();
        _exit(disconnected?74:0);
    }
    int result=75;
    if(pid>0){
        /* An orphaned update engine must finish before the host resumes. */
        for(;;){
            int status=0;
            pid_t w=waitpid(-1,&status,0);
            if(w<0 && errno==EINTR)continue;
            if(w<0)break;
            if(w==pid && WIFEXITED(status))result=WEXITSTATUS(status);
        }
    }
    memset(shared,0,TF_BYTES);
    munmap(shared,TF_BYTES);
    unsigned char done=TF_DONE;
    (void)send(TF_SOCKET,&done,1,MSG_NOSIGNAL);
    close(TF_SOCKET);
    return result;
}
#else
int main(void){
    if(!font_init()||device_manual(2)||owner_media()!=NULL)return 3;
    char cwd[PATH_MAX],sum[65],err[TS_ERR];
    if(!getcwd(cwd,sizeof cwd)||ts_sha256(cwd,"out/terra-rescue",sum,err))return 5;
    printf("ARM64 Bionic + TerraFont, no owner session: OK\n%s\n",sum);
    return 0;
}
#endif
