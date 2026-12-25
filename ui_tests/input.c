// Feed synthetic Linux input events to the very same handler, off-device.
#define _GNU_SOURCE
#define main frontend_not_invoked
#include "../app/runtime.c"
#undef main
#include <assert.h>

static int command=99,tx=-99,ty=-99,hits;
void press(int key){command=key;}
void tap(int x,int y){tx=x;ty=y;hits++;}
static struct Input panel={.rx={.minimum=0,.maximum=1079},.ry={.minimum=0,.maximum=2399},.mt=1,.valid=1};
static int send_event(int t,int c,int v){
    struct input_event e={.type=t,.code=c,.value=v};
    return handle(&panel,e);
}
int main(void){
    assert(send_event(EV_KEY,KEY_VOLUMEUP,1)==1&&command==-1);
    assert(!send_event(EV_KEY,KEY_VOLUMEUP,2)&&!send_event(EV_KEY,KEY_VOLUMEUP,0));
    assert(send_event(EV_KEY,KEY_VOLUMEDOWN,1)==1&&command==1);
    assert(send_event(EV_KEY,KEY_POWER,1)==1&&command==0);
    assert(send_event(EV_KEY,KEY_BACK,1)==1&&command==2);
    for(int i=1;i<=5;i++){
        send_event(EV_ABS,ABS_MT_SLOT,0);
        send_event(EV_ABS,ABS_MT_TRACKING_ID,i);
        send_event(EV_ABS,ABS_MT_POSITION_X,540);
        send_event(EV_ABS,ABS_MT_POSITION_Y,1420);
        send_event(EV_SYN,SYN_REPORT,0);
        if(i==2){send_event(EV_ABS,ABS_MT_SLOT,1);send_event(EV_ABS,ABS_MT_SLOT,0);}
        if(i==3)send_event(EV_SYN,SYN_DROPPED,0);
        if(i==4)panel.when-=2000;
        send_event(EV_ABS,ABS_MT_TRACKING_ID,-1);
        send_event(EV_SYN,SYN_REPORT,0);
        assert(hits==(i==5?2:1));
    }
    assert(tx==179&&ty==472);
    puts("PASS Android ARM64 event tests: volume, power, back, touch, dropped frame, long touch, multi-touch");
}
