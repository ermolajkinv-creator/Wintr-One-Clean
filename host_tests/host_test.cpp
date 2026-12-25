#ifdef __ANDROID__
#error This synthetic fixture must never be linked into recovery
#endif
#include "../fox/host.cpp"
#include <assert.h>
#include <limits.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

static int width=TF_WIDTH,height=TF_HEIGHT;
static int generation=0,ownerCalls=0,ownerReply=0,ownerState=0;
static bool input=true,stale=true;
static unsigned rgb=0;
static int frames=0,blanks=0,area=0,runs=0,highlights=0;
int gr_fb_width(){return width;}
int gr_fb_height(){return height;}
void gr_noclip(){assert(!input && area==0);}
void gr_color(unsigned char r,unsigned char g,unsigned char b,unsigned char a) {
    assert(a==255);
    rgb=unsigned(r)*65536+unsigned(g)*256+b;
}
void gr_fill(int x,int y,int w,int h) {
    assert(!input && x>=0 && y>=0 && w>0 && h>0 && x+w<=width && y+h<=height);
    if (rgb==0x1234abu) {
        assert(x==0 && y==0 && w==3 && h==1);
        ++highlights;
    } else assert(rgb==0);
    area+=w*h;
    ++runs;
}
void gr_flip() {
    assert(area==width*height);
    if (runs==1) ++blanks;
    else {
        assert(runs==TF_HEIGHT+1);
        ++frames;
    }
    area=runs=0;
}
int ev_init() {
    assert(!input && !stale);
    input=true;++generation;
    return 0;
}
void ev_exit() {
    assert(input);
    stale=false;input=false;
}
extern "C" int terra_fox_request_owner_unlock() {
    assert(input && !stale && generation==1 && blanks==1);
    ++ownerCalls;
    stale=true; // simulate unread native-page input on return
    return ownerReply;
}
extern "C" int terra_fox_owner_state(){return ownerState;}

static void send_one(char v) {
    assert(send(TF_SOCKET,&v,1,MSG_NOSIGNAL)==1);
}
static void expect(int v) {
    unsigned char response[2]={};
    assert(recv(TF_SOCKET,response,sizeof(response),0)==1 && response[0]==v);
}
static int fake_child(const char *mode) {
    assert(!getenv("TERRA_TEST_ENV"));
    sigset_t mask;
    assert(!sigprocmask(SIG_SETMASK,nullptr,&mask));
    assert(!sigismember(&mask,SIGTERM) && !sigismember(&mask,SIGCHLD));
    assert(fcntl(94,F_GETFD)<0 && errno==EBADF);
    struct ucred peer={};
    socklen_t len=sizeof(peer);
    assert(!getsockopt(TF_SOCKET,SOL_SOCKET,SO_PEERCRED,&peer,&len));
    assert(peer.pid==getppid() && peer.uid==getuid());
    int type=0;
    len=sizeof(type);
    assert(!getsockopt(TF_SOCKET,SOL_SOCKET,SO_TYPE,&type,&len) && type==SOCK_SEQPACKET);
    struct stat s;
    assert(!fstat(TF_FRAME,&s) && S_ISREG(s.st_mode) && s.st_size==TF_BYTES);
    assert(ftruncate(TF_FRAME,8)<0 && errno==EPERM);
    if (!strcmp(mode,"missing")) return 70;
    if (!strcmp(mode,"timeout")) {sleep(10);return 1;}
    if (!strcmp(mode,"early")) {send_one(TF_UNLOCK);return 0;}
    if (!strcmp(mode,"oversize")) {assert(send(3,"DUP",3,MSG_NOSIGNAL)==3);return 0;}
    if (!strcmp(mode,"end")) {send_one(TF_DONE);return 0;}
    uint32_t *view=static_cast<uint32_t *>(mmap(nullptr,TF_BYTES,PROT_WRITE|PROT_READ,MAP_SHARED,TF_FRAME,0));
    assert(view!=MAP_FAILED);
    view[0]=view[1]=view[2]=0x1234ab;
    if (!strcmp(mode,"disconnect")) {send_one(TF_DRAW);return 0;}
    send_one(TF_DRAW);expect(TF_ACK);
    if (!strcmp(mode,"slow")) usleep(220000);
    else if (strcmp(mode,"normal")) {
        send_one(TF_UNLOCK);
        expect(!strcmp(mode,"open")?TF_OPEN:!strcmp(mode,"locked")?TF_LOCKED:TF_MISSING);
    }
    send_one(TF_DRAW);expect(TF_ACK);
    send_one(TF_DONE);
    if (!strcmp(mode,"slow")) usleep(90000);
    return 0;
}
static void exercise(const char *binary,const char *mode,int expected_frames,int auth,int state) {
    char path[PATH_MAX];
    snprintf(path,sizeof(path),"%s-%s",binary,mode);
    assert(!link(binary,path));
    generation=ownerCalls=frames=blanks=highlights=0;
    stale=true;
    ownerReply=auth;ownerState=state;
    int64_t start=monotonic_ms();
    int result=session(path,(!strcmp(mode,"timeout") || !strcmp(mode,"slow"))?110:2000);
    int64_t duration=monotonic_ms()-start;
    assert(!unlink(path));
    bool requested=auth!=-2;
    assert(result==int(requested));
    assert(ownerCalls==int(requested));
    assert(input && !stale && generation==1+int(requested));
    assert(frames==expected_frames && highlights==frames && blanks==2*int(requested));
    if (!strcmp(mode,"timeout")) assert(duration<3000);
    if (!strcmp(mode,"slow")) assert(duration>=290);
    int status;
    assert(waitpid(-1,&status,WNOHANG)==-1 && errno==ECHILD);
}
int main(int argc,char **argv) {
    if (argc==2) {
        assert(!strcmp(argv[1],TF_ARG));
        return fake_child(strrchr(argv[0],'-')+1);
    }
    alarm(15);
    assert(argc==1);
    setenv("TERRA_TEST_ENV","not forwarded",1);
    sigset_t blocked;
    sigemptyset(&blocked);
    sigaddset(&blocked,SIGTERM);
    sigaddset(&blocked,SIGCHLD);
    assert(!sigprocmask(SIG_BLOCK,&blocked,nullptr));
    assert(dup2(0,94)==94);
    assert(session("/not-a-terra-file",50)==0 && input);
    width=0;
    assert(session(argv[0],50)==0 && input);
    width=TF_WIDTH;
    exercise(argv[0],"normal",2,-2,0);
    exercise(argv[0],"open",2,1,1);
    exercise(argv[0],"locked",2,0,0);
    exercise(argv[0],"unavailable",2,-1,0);
    exercise(argv[0],"recheck",2,1,0);
    exercise(argv[0],"early",0,-2,0);
    exercise(argv[0],"oversize",0,-2,0);
    exercise(argv[0],"missing",0,-2,0);
    exercise(argv[0],"end",0,-2,0);
    exercise(argv[0],"timeout",0,-2,0);
    exercise(argv[0],"slow",2,-2,0);
    exercise(argv[0],"disconnect",1,-2,0);
    close(94);
    puts("PASS: private descriptors, frame runs, fresh input, native outcomes, parser, timeout, disconnect and reaping.");
}
