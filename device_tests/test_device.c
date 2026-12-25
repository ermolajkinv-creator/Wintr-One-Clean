/* Host-only synthetic checks. On non-Android hosts device.c refuses to
 * touch misc, block devices, power_supply and mount/unmount syscalls. */
#ifdef __ANDROID__
#error Run these tests with host GCC, never in the recovery image.
#endif
#include "../app/device.c"
#include <assert.h>

static void boot_tests(void) {
    unsigned char b[2048]={0};
    assert(idle_bcb(b,sizeof(b)));
    assert(!idle_bcb(b,sizeof(b)-1));
    memset(b,0xff,sizeof(b));
    assert(idle_bcb(b,sizeof(b)));
    for (size_t i=0;i<4;i++) {
        const size_t offsets[]={0,32,64,832};
        const char *fields[]={"boot-recovery","updating","recovery\n--wipe_data\n","1/3"};
        memset(b,0,sizeof(b));
        strcpy((char *)b+offsets[i],fields[i]);
        assert(!idle_bcb(b,sizeof(b)));
        b[offsets[i]]=0; /* cleared C string with stale tail */
        assert(idle_bcb(b,sizeof(b)));
    }
    memset(b,0,sizeof(b));
    b[0]=255; b[1]='x';
    assert(!idle_bcb(b,sizeof(b)));
    b[1]=0; b[864]=3; b[2047]='z';
    assert(idle_bcb(b,sizeof(b)));
    assert(manual_mode("recovery") && manual_mode("normal") && manual_mode(""));
    assert(!manual_mode("fastboot") && !manual_mode("charger") && !manual_mode("meta"));
    assert(!automation("power_key") && !automation("recovery"));
    assert(automation("Fastbootd") && automation("reboot,ota") && automation("Wipe_data"));
    assert(automation("rescueparty") && automation("reboot,recovery") && automation("update_engine"));
    assert(automation("panic") && automation("sideloAd") && automation("reboot,quiescent"));
    assert(device_manual(1)==0 && device_manual(2)==0);
    char *args[]={"rescue","--wipe_data",NULL};
    assert(device_exec_stock(2,args)==-1 && errno==ENOSYS);
}
static void status_tests(void) {
    assert(!strcmp(slot("_a"),"a") && !strcmp(slot("b"),"b"));
    assert(!strcmp(slot(""),"?") && !strcmp(slot("_a/"),"?"));
    assert(number("100",100)==100 && number("0",100)==0 && number("73",100)==73);
    assert(number("99999",100)<0 && number("-1",100)<0 && number("1a",100)<0);
}
static void media_tests(void) {
    char disk[32];
    assert(parse_name("mmcblk0p1",disk)==0 && !strcmp(disk,"mmcblk0"));
    assert(parse_name("mmcblk11",disk)==0 && !strcmp(disk,"mmcblk11"));
    assert(parse_name("sdab42",disk)==1 && !strcmp(disk,"sdab"));
    assert(parse_name("sda",disk)==1 && !strcmp(disk,"sda"));
    const char *bad[]={"sda00","sda0","sd","sd/","sdfoo..","mmcblk","mmcblk0p","mmcblk0boot0",
        "mmcblk0rpmb","dm-0","userdata","sda1/../sdb","../../data","by-name/misc","loop1",
        "sda999","sdabcdefgabcdefgabcdefgabcdefgabcdefgabcdefg"};
    for (size_t i=0;i<sizeof(bad)/sizeof(*bad);i++) assert(parse_name(bad[i],disk)<0);
    assert(physical("/sys/devices/platform/11230000.mmc0/mmc_host/mmc0/mmc0:aaa1/block/mmcblk0/mmcblk0p1","mmcblk0","mmcblk0p1",0));
    assert(physical("/sys/devices/platform/usb0/11200000.xhci/usb1/1-1/1-1:1.0/host1/target1:0:0/1:0:0:0/block/sda/sda1","sda","sda1",1));
    assert(!physical("/sys/devices/platform/11270000.ufshci/host0/target0:0:0/0:0:0:0/block/sda/sda1","sda","sda1",1));
    assert(!physical("/sys/devices/platform/other/mmc_host/mmc1/mmc1:aaaa/block/mmcblk1","mmcblk1","mmcblk1",0));
    assert(!physical("/sys/devices/platform/usb3_xhci/usb1/host1/block/sda/sda1","sda","sda2",1));
    assert(!physical("/sys/devices/platform/usb3_xhci/host1/block/sda","sda","sda",1));
    assert((mount_flags(0)&MS_RDONLY)!=0 && (mount_flags(1)&MS_RDONLY)==0);
    unsigned long flags=MS_NOSUID|MS_NOEXEC|MS_NODEV;
    assert((mount_flags(1)&flags)==flags && (mount_flags(0)&flags)==flags);
    DeviceMedia m={"sda1","exfat",1};
    assert(device_root()==NULL && device_unmount()==0);
    assert(device_mount(&m,1)==-1 && errno==ENOSYS);
    assert(device_scan(&m,1)==-1 && errno==ENOSYS);
}
static void formats(void) {
    unsigned char b[512]={0};
    assert(!fat(b));
    b[0]=0xeb; b[510]=0x55; b[511]=0xaa;
    assert(!fat(b));
    memcpy(b+82,"FAT32   ",8);
    assert(!fat(b));
    b[12]=2; b[13]=8; b[14]=32; b[16]=2; b[35]=1; b[37]=32; b[44]=2;
    assert(!strcmp(fat(b),"vfat"));
    b[22]=64; assert(!fat(b));
    memset(b+1,0,509);
    memcpy(b+3,"EXFAT   ",8);
    assert(!fat(b));
    b[108]=9; b[109]=6; b[110]=1; b[85]=4; b[94]=8; b[96]=2;
    assert(!strcmp(fat(b),"exfat"));
    b[20]=1; assert(!fat(b));
    b[20]=0; b[511]=0; assert(!fat(b));
}
int main(void) {
    boot_tests(); status_tests(); media_tests(); formats();
    puts("PASS: BCB, boot reason, slot, battery, removable board paths, mount guards and FAT probes");
    return 0;
}
