#ifndef _GNU_SOURCE
#define _GNU_SOURCE
#endif
#define UI_FIXTURE
#include "../app/menu.c"
#include <assert.h>
static int mounted;
int device_start_android(void){abort();}
int device_ota_ready(char err[256]){(void)err;return 0;}
static int frames;
int64_t millis(void){return 4000+frames*200;}
void display(void){frames++;}
int device_battery(void){return 84;}
const char* device_slot(void){return "a";}
int device_scan(DeviceMedia *out,int cap){
    assert(cap>=1);out[0]=(DeviceMedia){"mmcblk1p1","exfat",0};return 1;
}
int device_mount(const DeviceMedia *d,int rw){(void)d;(void)rw;mounted=1;return 0;}
int device_unmount(void){mounted=0;return 0;}
static char fixture[PATH_MAX];
static int outcome=OWNER_DENIED,authorized;
int owner_unlock(void){authorized=outcome==OWNER_OK;return outcome;}
const char* owner_media(void){return authorized?fixture:NULL;}
const char* device_root(void){return mounted?fixture:NULL;}
static void snap(const char*name){
    if(strcmp(name,"main") && strcmp(name,"owner") && strcmp(name,"owner-files") &&
       strcmp(name,"flash") && strcmp(name,"backup") && strcmp(name,"stock"))return;
    char path[128];snprintf(path,sizeof path,"screenshots/%s.ppm",name);
    FILE *p=fopen(path,"wb");assert(p);
    fprintf(p,"P6\n%d %d\n255\n",WIDTH,HEIGHT);
    for(int y=0;y<HEIGHT;y++){
        unsigned char rgb[3*WIDTH];
        for(int x=0;x<WIDTH;x++){
            Color c=pixels[y][x];rgb[x*3]=c>>16;rgb[x*3+1]=c>>8;rgb[x*3+2]=c;
        }
        assert(fwrite(rgb,1,sizeof rgb,p)==sizeof rgb);
    }
    assert(!fclose(p));
}
int main(void){
    assert(realpath("screenshots/media",fixture));
    assert(font_init());
    startup();boot_menu(8);snap("welcome");
    press(-1);assert(page==HOME);snap("main");
    tap(121,736);assert(page==OWNER);snap("owner");
    for(int k=0;k<5;k++)if(k!=OWNER_OK){
        outcome=k;tap(132,633);
        assert(page==RESULT && !ok && !internal && owner_media()==NULL);
        press(2);assert(page==OWNER);
    }
    outcome=OWNER_OK;tap(166,632);assert(page==FILES && count==5 && internal && !external);
    snap("owner-files");tap(129,392);assert(page==DETAIL && internal);
    tap(160,595);assert(page==VIEW_TEXT);press(2);authorized=0;
    tap(138,294);assert(page==RESULT && !ok && !internal && count==0 && !*clipboard && !*excerpt);
    press(2);assert(page==HOME);
    tap(248,270);assert(page==BACKUP);
    tap(174,673);assert(page==DRIVES);snap("drives");
    tap(185,202);assert(page==CONNECT);snap("mode");
    tap(165,360);assert(page==DRIVES&&mounted&&writable);snap("connected");
    tap(215,399);assert(page==BACKUP);snap("backup");
    tap(175,668);assert(page==REVIEW);snap("confirm");
    press(2);assert(page==BACKUP);press(2);assert(page==HOME);
    tap(78,267);assert(page==FILES&&count==5);snap("files");
    tap(127,392);assert(page==DETAIL);snap("detail");tap(160,595);assert(page==VIEW_TEXT&&strstr(lines[0],"Terra Recovery"));press(2);assert(page==DETAIL);
    tap(125,287);assert(page==RESULT&&ok);snap("hash");
    tap(90,681);assert(page==DETAIL);press(2);
    tap(25,84);assert(page==HOME);tap(264,533);snap("themes");
    for(int i=1;i<4;i++){tap(145,207+84*i);assert(style==i);press(2);assert(page==HOME);snap(styles[i].name);tap(263,522);}
    tap(145,215);press(2);tap(238,402);assert(page==LOG);snap("log");press(2);
    tap(84,523);assert(page==DIAG);snap("device");press(2);
    tap(139,658);assert(page==FLASH);snap("flash");
    tap(163,610);assert(page==DRIVES);
    press(2);assert(page==HOME);
    /* Confirmation fixtures, never run an updater or write partitions here. */
    external=1;writable=0;size=1334195727;strcpy(clipboard,"TerraOS-1.5-maltose.zip");
    to(DETAIL);draw();snap("zip");
    tap(141,501);assert(page==RESULT && !ok && !write_attempted);press(2);
    package.target='b';package.bytes=1334195727;todo=INSTALL;to(APPROVE);draw();
    snap("approved");tap(118,612);assert(page==FINAL);snap("install");
    tap(118,703);assert(page==FINAL && !write_attempted);
    tap(120,621);assert(page==DETAIL && todo==NONE && !write_attempted);
    strcpy(dir,"TerraBoot-a-1798120000-000");strcpy(clipboard,"Manifest.txt");draw();snap("manifest");
    tap(122,580);assert(page==RESULT && !ok && !write_attempted);press(2);
    restore.target[1]='b';restore.bytes=114479104;restore.recovery=2;
    todo=RESTORE;to(APPROVE);draw();tap(118,611);assert(page==FINAL);snap("restore");
    press(2);assert(page==DETAIL && !write_attempted && todo==NONE);
    *dir=0;to(HOME);draw();
    tap(277,658);assert(page==EXIT_MENU);snap("stock");
    tap(200,644);assert(page==HOME);press(1);press(0);assert(page==FILES);
    press(2);press(2);tap(181,564);
    assert(go_stock()&&!mounted);
    cleanup();printf("PASS %d frames. Touch, physical keys, UI navigation, checksum, confirmation cancel, exit.\n",frames);
}
