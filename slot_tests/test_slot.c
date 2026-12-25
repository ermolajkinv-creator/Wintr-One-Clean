#ifdef __ANDROID__
#error Synthetic tests run on the host only
#endif
#include "../app/slot.c"
#include <assert.h>

static void put(uint8_t *p,uint32_t v) {
    for (int i=0;i<4;i++) p[i]=(uint8_t)(v>>(i*8));
}
static void seal(Metadata *m) {
    put(m->control+28,(uint32_t)crc32(0,m->control,28));
}
static void tests(int current) {
    Metadata m={0};
    uint8_t *b=m.control;
    put(b+4,0x42414342u);
    b[8]=1; b[9]=2;
    int a=12+2*current,t=12+2*(1-current);
    b[a]=0xff; b[t]=0xfe; seal(&m);
    m.vab[0]=2; put(m.vab+1,0x56740ab0u);
    HalState s={2,current,current,0,{1,1},{1,1}};
    char e[256];
    const char *names[]={"_a","_b"};
    assert(targets(current,names[current],names[1-current]));
    assert(!targets(current,names[current],names[current]));
    assert(!targets(current,names[1-current],names[current]));
    assert(!targets(current,NULL,"_a"));
    assert(!targets(current,names[current],"_c"));
    assert(!targets(current,names[current],NULL));
    assert(gate(&m,&m,current,&s,e)==0);
    for (int i=0;i<32;++i) {
        Metadata x=m; x.control[i]^=1;
        assert(gate(&x,&x,current,&s,e)<0);
    }
    for (int i=1;i<=5;++i) {
        Metadata x=m; x.vab[5]=(uint8_t)i;
        assert(gate(&x,&x,current,&s,e)<0);
        HalState y=s; y.merge=i;
        assert(gate(&m,&m,current,&y,e)<0);
    }
    Metadata x=m;
    x.control[9]|=0x80; seal(&x);
    assert(gate(&x,&x,current,&s,e)<0);
    x=m; x.control[10]=1; seal(&x);
    assert(gate(&x,&x,current,&s,e)<0);
    x=m; x.vab[0]=1;
    assert(gate(&x,&x,current,&s,e)<0);
    x=m; x.vab[1]=0;
    assert(gate(&x,&x,current,&s,e)<0);
    x=m; x.control[t]=0xfd; seal(&x);
    assert(gate(&m,&x,current,&s,e)<0);
    x=m; x.control[a+1]|=1; seal(&x);
    assert(gate(&x,&x,current,&s,e)<0);
    x=m; x.control[a]=0xfd; seal(&x);
    assert(gate(&x,&x,current,&s,e)<0);
    HalState h=s;
    h.active=1-current; assert(gate(&m,&m,current,&h,e)<0);
    h=s; h.current=1-current; assert(gate(&m,&m,current,&h,e)<0);
    h=s; h.count=1; assert(gate(&m,&m,current,&h,e)<0);
    h=s; h.success[current]=0; assert(gate(&m,&m,current,&h,e)<0);
    h=s; h.bootable[current]=0; assert(gate(&m,&m,current,&h,e)<0);
    h=s; h.success[1-current]=0;
    x=m; x.control[t]=0x7e; seal(&x);
    assert(gate(&x,&x,current,&h,e)<0); /* unconfirmed update */
    x=m; x.control[t]=0; seal(&x);
    h.bootable[1-current]=0;
    assert(!gate(&x,&x,current,&h,e)); /* pre-existing unused slot */
    x.control[a]=0x7f; seal(&x);
    h.success[current]=0;
    assert(gate(&x,&x,current,&h,e)<0);
}
int main(void) {
    char e[256];
    assert(identity("rosemary","maltose","maltose"));
    assert(identity("rosemary","",""));
    assert(!identity("","maltose","maltose"));
    assert(!identity("rosemary","other",""));
    assert(!identity("rosemary","rosemary","other"));
    assert(!identity("rosemaryp","rosemary",""));
    assert(!targets(-1,"_a","_b"));
    assert(device_restore_ready("_a","_b",e)<0 && e[0]);
    assert(device_ota_ready(e)<0 && e[0]);
    tests(0); tests(1);
    puts("PASS: model, slot A and B, inactive-only policy, CRC, unverified updates, merge, metadata races and HAL consistency.");
}
