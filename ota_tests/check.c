#define _GNU_SOURCE 1
#include "../app/ota.c"
#include <assert.h>
static int battery=91,ok=1,updates=0;
int device_battery(void){return battery;}
int device_ota_ready(char err[256]){return ok?0:fail(err,"pending");}
const char *device_slot(void){return "a";}
static void prog(const char *s,uint64_t d,uint64_t total){
    assert(s && total && d<=total);
    if(total==2000)updates++;
}
int main(int argc,char **argv){
    assert(argc==3);
    const char *root=argv[1],*file=argv[2];
    char e[TS_ERR]={0};TerraOTA plan;
    assert(open_zip(root,"../bad.zip")==-1);
    battery=3;assert(ota_preview(root,file,&plan,prog,e));
    battery=55;ok=0;assert(ota_preview(root,file,&plan,prog,e));
    ok=1;
    if(ota_preview(root,file,&plan,prog,e)){fprintf(stderr,"%s\n",e);return 1;}
    assert(plan.target=='b' && plan.length>1000000000);
    printf("PASS signed full OTA: %llu bytes, offset=%u size=%u\n",(unsigned long long)plan.bytes,plan.offset,plan.length);
    int fd=open_zip(root,file);assert(fd>=0);
    ByteT tail[22+COMMENT];assert(readat(fd,tail,sizeof(tail),plan.bytes-sizeof(tail)));
    Entry entries[7];
    tail[10]++;assert(!directory(fd,tail,plan.bytes-sizeof(tail),entries));tail[10]--;
    assert(directory(fd,tail,plan.bytes-sizeof(tail),entries));
    entries[5].len--;assert(!valid_metadata(fd,entries,&plan));
    TerraOTA altered=plan;
    tail[25]^=1;assert(!signature_ok(fd,&altered,tail,NULL));tail[25]^=1;
#ifndef __ANDROID__
    tail[sizeof(tail)-20]^=1;assert(!signature_ok(fd,&altered,tail,NULL));
#endif
    close(fd);
#ifdef TERRA_MOCK_ENGINE
    altered=plan;altered.target='a';
    assert(ota_install(root,file,&altered,prog,e) && !updates);
    assert(!ota_install(root,file,&plan,prog,e) && updates==2);
    setenv("TERRA_TEST_FAILURE","1",1);
    assert(ota_install(root,file,&plan,prog,e) && strstr(e,"17"));
    puts("PASS inherited FD, mock status, exit error, changed slot, wrong signature");
#endif
    return 0;
}
