package dev.terra.emu;

import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.util.zip.*;

/** The only place that constructs VM arguments. All filenames and switches are local constants. */
public final class Machine {
    public enum Kind { DEMO, ISO, X86, ARM, OH, SDK64, OH64, ANDROID }
    public static final String[] OH_FILES={"zImage-dtb","ramdisk.img","updater.img","system.img","vendor.img","userdata.img"};
    public static final String ANDROID="https://sourceforge.net/projects/android-x86/files/Release%209.0/android-x86_64-9.0-r2.iso/download";
    public static final String KITKAT="https://sourceforge.net/projects/android-x86/files/Release%204.4/android-x86-4.4-r5.iso/download";
    public static final String RELEASE="https://www.android-x86.org/releases/releasenote-9-0-r2.html";
    public static final String OH_INFO="https://github.com/openharmony/device_qemu/tree/master/arm_virt/linux";
    public static final int[] RAM={512,1024,1536,2048,3072,4096};
    public static final long GIB=1L<<30;
    public final File root;
    public Kind kind;
    public String name;
    public int android;
    public boolean androidSdk,slowClock;
    public boolean multiTouch=true;
    public int form=GuestScreen.AUTO;
    int autoForm=GuestScreen.PHONE;
    int displayMode(){return form==GuestScreen.AUTO?autoForm:form;}
    boolean androidDisplay(){return kind==Kind.ANDROID&&!androidSdk;}
    public int memory=1536,cores=2;
    public boolean accelerate=true,live=true,diskBoot=false,light=true;
    public long created=System.currentTimeMillis();
    public Machine(File dir,Kind type,String title){
        root=dir; kind=type; name=title;
        if(kind==Kind.DEMO){memory=128;cores=1;}
        if(kind==Kind.OH64){memory=3072;cores=4;}
        if(kind==Kind.OH){memory=1024;cores=4;}
    }
    public File file(String key){return new File(root,key);}
    AndroidGuest androidGuest(){return AndroidGuest.get(android,androidSdk);}
    public boolean isConsole(){return kind==Kind.OH||(kind==Kind.ANDROID&&!androidGuest().desktop());}
    public boolean isArm64(){return (kind==Kind.ANDROID&&!androidGuest().pc())||kind==Kind.ARM||kind==Kind.SDK64||kind==Kind.OH64;}
    public String type(){
        switch(kind){
            case ANDROID:return androidGuest().detail();
            case DEMO:return "Тест движка";
            case ISO:return "Android-x86 · ISO";
            case X86:return "x86-64 · BIOS";
            case OH64:return "OpenHarmony · ARM64";
            case SDK64:return "Android 6.0 · ARM64";
            case ARM:return "ARM64 · UEFI";
            default:return "OpenHarmony · ARMv7";
        }
    }
    public void save() throws IOException{
        Properties p=new Properties();
        p.setProperty("multiTouch",""+multiTouch);p.setProperty("form",""+form);
        p.setProperty("slowClock",""+slowClock);
        p.setProperty("android",""+android);p.setProperty("androidSdk",""+androidSdk);
        p.setProperty("light",""+light);p.setProperty("type",kind.name());p.setProperty("name",name);
        p.setProperty("memory",""+memory);p.setProperty("cores",""+cores);
        p.setProperty("accelerate",""+accelerate);p.setProperty("live",""+live);
        p.setProperty("diskBoot",""+diskBoot);p.setProperty("created",""+created);
        try(FileOutputStream s=new FileOutputStream(file("new.properties"))){p.store(s,null);s.getFD().sync();}
        if(!file("new.properties").renameTo(file("vm.properties")))throw new IOException("Не удалось сохранить параметры");
    }
    public static Machine load(File dir) throws IOException{
        Properties p=new Properties();
        try(FileInputStream s=new FileInputStream(new File(dir,"vm.properties"))){p.load(s);}
        Machine m=new Machine(dir,Kind.valueOf(p.getProperty("type")),p.getProperty("name"));
        m.light=Boolean.parseBoolean(p.getProperty("light","true"));
        m.created=Long.parseLong(p.getProperty("created"));
        m.memory=Integer.parseInt(p.getProperty("memory"));m.cores=Integer.parseInt(p.getProperty("cores"));
        m.android=Integer.parseInt(p.getProperty("android","0"));
        m.androidSdk=m.kind==Kind.ANDROID&&Boolean.parseBoolean(p.getProperty("androidSdk",""+(m.android<15)));
        m.form=Integer.parseInt(p.getProperty("form","0"));
        if(m.form<0||m.form>=GuestScreen.LABELS.length)m.form=GuestScreen.AUTO;
        m.multiTouch=Boolean.parseBoolean(p.getProperty("multiTouch","true"));
        m.slowClock=m.kind==Kind.ANDROID&&!m.androidSdk&&Boolean.parseBoolean(p.getProperty("slowClock"));
        if(m.kind==Kind.ANDROID&&(m.android<10||m.android>17||m.memory<2048||m.memory>(m.android==10&&m.androidSdk?2048:3072)||m.cores<2))
            throw new IOException("Некорректный профиль Android");
        if(m.kind==Kind.OH64&&(m.memory<2048||m.cores<2))throw new IOException("Недостаточно ресурсов для OpenHarmony");
        if(m.kind==Kind.SDK64&&(m.memory<1024||m.memory>3072))throw new IOException("Для ARM64 SDK нужно от 1024 до 3072 МБ");
        if(m.memory<128||m.memory>4096||m.cores<1||m.cores>4)throw new IOException("Некорректный профиль");
        m.live=Boolean.parseBoolean(p.getProperty("live"));m.diskBoot=Boolean.parseBoolean(p.getProperty("diskBoot"));
        m.accelerate=Boolean.parseBoolean(p.getProperty("accelerate"));return m;
    }
    // The KitKat LiveCD needs RGB565 during boot. Later releases render into XRGB8888.
    private boolean legacyVesa(){
        try(RandomAccessFile r=new RandomAccessFile(file("kernel"),"r")){
            r.seek(0x20e);
            int offset=r.readUnsignedByte()+256*r.readUnsignedByte();
            r.seek(0x200+offset);
            byte[] version=new byte[32];r.readFully(version);
            return new String(version,StandardCharsets.US_ASCII).startsWith("4.0.9-android-x86+ ");
        }catch(IOException ignored){return false;}
    }
    private String liveOptions(){
        boolean old=legacyVesa();
        String mode=old?(light?"788":"791"):(light?"0x343":"0x344");
        return "root=/dev/ram0 "+(old?"androidboot.hardware=android_x86 ":"")+
               "console=tty0 console=ttyS0,115200n8 nomodeset xforcevesa vga="+mode+" SRC= DATA=";
    }
    public List<String> command(String lib,String bios,boolean kvm) {
        boolean arm=isArm64(),oh=kind==Kind.OH;
        boolean fast=arm&&kvm&&accelerate;
        // An Android watchdog may time out on slow hosts. Count guest instructions
        // only in the optional single-threaded TCG mode. KVM uses the real clock.
        boolean paced=kind==Kind.ANDROID&&!isConsole()&&!fast&&slowClock;
        List<String> a=new ArrayList<>();
        Collections.addAll(a,lib+((arm||oh)?"/libarmvm.so":"/libpcvm.so"),"-L",bios,
            "-nodefaults","-no-user-config","-display","none","-monitor","unix:control,server=on,wait=off",
            "-serial","stdio","-nic","none","-m",""+memory,"-smp",""+cores,
            "-accel",fast?"kvm":paced?"tcg,thread=single,tb-size=256":"tcg,thread=multi,tb-size="+(memory<=512?32:128),
            "-cpu",fast?"host":kind==Kind.ANDROID&&!arm?"max":kind==Kind.ANDROID?(android<=13?"cortex-a57":android>=15&&!androidSdk?"max,pauth-impdef=on":"max"):
            (kind==Kind.SDK64||kind==Kind.OH64)?"cortex-a57":oh?"cortex-a7":kind==Kind.DEMO?"qemu64":"max");
        if(paced)Collections.addAll(a,"-icount","shift=0,sleep=on");
        if(!isConsole())Collections.addAll(a,"-vnc","unix:display");
        if(oh){
            Collections.addAll(a,"-machine","virt","-kernel","zImage-dtb","-initrd","ramdisk.img","-append",
                "console=ttyAMA0,115200 init=/bin/init hardware=qemu.arm.linux default_boot_device=a003e00.virtio_mmio root=/dev/ram0 rw ohos.required_mount.system=/dev/block/vdb@/usr@ext4@ro,barrier=1@wait,required ohos.required_mount.vendor=/dev/block/vdc@/vendor@ext4@ro,barrier=1@wait,required sn=0023456789");
            for(int i=5;i>=2;i--){
                String id=OH_FILES[i].replace(".img","");
                Collections.addAll(a,"-drive","if=none,file="+OH_FILES[i]+",format=raw,id="+id+",index="+(i-2),
                    "-device","virtio-blk-device,drive="+id);
            }
        }else if(kind==Kind.ANDROID){
            androidGuest().args(a,bios,this,fast);
        }else if(kind==Kind.OH64){
            OpenHarmony.args(a,light);
        }else if(kind==Kind.SDK64){
            ArmAndroid.args(a,light);
        }else if(arm){
            Collections.addAll(a,"-machine","virt,gic-version="+(fast?"host":"3"),"-bios","edk2-aarch64-code.fd",
                "-device",light?"virtio-gpu-pci,xres=800,yres=600":"virtio-gpu-pci,xres=1024,yres=768","-device","qemu-xhci","-device","usb-kbd","-device","usb-tablet",
                "-drive","file=disk.img,format=raw,if=none,id=os,cache=writeback","-device","virtio-blk-pci,drive=os");
        }else{
            Collections.addAll(a,"-machine","pc,usb=on,vmport=off","-device","VGA","-device","usb-tablet","-rtc","base=utc");
            if(kind==Kind.DEMO)Collections.addAll(a,"-drive","file=check.img,format=raw,if=ide,index=0","-boot","c");
            else Collections.addAll(a,"-drive","file=disk.img,format=raw,if=ide,index=0,cache=writeback");
            if(kind==Kind.ISO&&!diskBoot){
                Collections.addAll(a,"-drive","file=system.iso,format=raw,media=cdrom,if=ide,index=2,readonly=on","-boot","d");
                if(live&&file("kernel").isFile()&&file("initrd.img").isFile()){
                    Collections.addAll(a,"-kernel","kernel","-initrd","initrd.img","-append",
                        liveOptions());
                }
            }
        }
        return a;
    }
    public interface Progress {void update(long bytes)throws IOException;}
    public static void copy(InputStream from,File to,long max,Progress progress)throws IOException{
        byte[] b=new byte[256*1024];long n=0;
        try(FileOutputStream dest=new FileOutputStream(to)){
            for(int count;(count=from.read(b))!=-1;){
                if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Импорт отменён");
                n+=count;
                if(n>max)throw new IOException("Файл больше допустимого размера");
                if((n%(8<<20))<count && to.getParentFile().getUsableSpace() < (128L<<20))
                    throw new IOException("Недостаточно места для импорта");
                dest.write(b,0,count);progress.update(n);
            }
            if(n==0)throw new IOException("Пустой образ");
        }
    }
    public void importFrom(InputStream data,Progress progress)throws IOException{
        if(kind==Kind.ANDROID)throw new IOException("Сначала выбери версию Android");
        if(kind==Kind.OH64)throw new IOException("Используй установщик OpenHarmony");
        if(kind==Kind.SDK64){
            ArmAndroid.importZip(this,data,progress);
        }else if(kind==Kind.OH){
            long total=0;Set<String> required=new HashSet<>(Arrays.asList(OH_FILES));
            try(ZipInputStream zip=new ZipInputStream(new BufferedInputStream(data))){
                for(ZipEntry e;(e=zip.getNextEntry())!=null;){
                    String path=e.getName();
                    if(e.isDirectory())continue;
                    String base=path.substring(path.lastIndexOf('/')+1);
                    if(!required.remove(base))throw new IOException("В ZIP нужны только шесть файлов из профиля OpenHarmony");
                    long before=total;File dest=file(base);
                    copy(zip,dest,16*GIB-total,n->progress.update(n+before));total+=dest.length();
                    if(base.endsWith(".img")&&!base.equals("ramdisk.img"))checkRaw(dest,false);
                }
            }
            if(!required.isEmpty())throw new IOException("Отсутствуют файлы "+required);
        }else if(kind==Kind.ISO){
            copy(data,file("system.iso"),12*GIB,progress);
            live=readIso(file("system.iso"),root);
            try(RandomAccessFile disk=new RandomAccessFile(file("disk.img"),"rw")){disk.setLength(8*GIB);}
        }else{
            copy(data,file("disk.img"),32*GIB,progress);
            checkRaw(file("disk.img"),true);
        }
        save();
    }
    static void checkRaw(File f,boolean boot)throws IOException{
        try(RandomAccessFile r=new RandomAccessFile(f,"r")){
            int sig=r.readInt();
            if(sig==0x514649fb||sig==0x504b0304||sig==0x3aff26ed||sig==0x414e4452)
                throw new IOException("Требуется raw-образ. QCOW2, Android sparse, boot.img и ZIP прошивки не подходят.");
            if(boot){r.seek(510);if(r.readUnsignedShort()!=0x55aa)throw new IOException("Нет MBR/GPT. Нужен загрузочный диск целиком.");}
        }
    }
    static long u32(byte[] b,int at){
        long n=0;for(int i=3;i>=0;i--)n=n*256+(b[at+i]&255);return n;
    }
    // ISO 9660 root records only. Unsupported layouts use SeaBIOS instead of guessing offsets.
    static boolean readIso(File f,File dir)throws IOException{
        try(RandomAccessFile r=new RandomAccessFile(f,"r")){
            byte[] block=new byte[2048];
            r.seek(16*2048);r.readFully(block);
            if(!new String(block,1,5,StandardCharsets.US_ASCII).equals("CD001"))
                throw new IOException("Нет заголовка ISO 9660. Выбери загрузочный ISO Android-x86.");
            long start=u32(block,158)*2048,size=u32(block,166);
            if(block[0]!=1||size>1024*1024||size==0||start+size>r.length())return false;
            byte[] root=new byte[(int)size];r.seek(start);r.readFully(root);
            for(int at=0;at<root.length;){
                int len=root[at]&255;
                if(len==0){at+=2048-at%2048;continue;}
                if(len<34||at+len>size)return false;
                int chars=root[at+32]&255;if(33+chars>len)return false;
                String name=new String(root,at+33,chars,StandardCharsets.US_ASCII).toLowerCase(Locale.ROOT).replaceFirst(";[0-9]+$","").replaceFirst("[.]$","");
                long offset=u32(root,at+2)*2048,count=u32(root,at+10);
                if((name.equals("kernel")||name.equals("initrd.img"))&&count>0&&count<(96<<20)&&offset+count<=r.length()){
                    File dst=new File(dir,name);
                    if(dst.exists())return false;
                    r.seek(offset);byte[] b=new byte[65536];
                    try(FileOutputStream out=new FileOutputStream(dst)){
                        while(count>0){int n=(int)Math.min(b.length,count);r.readFully(b,0,n);out.write(b,0,n);count-=n;}
                    }
                }
                at+=len;
            }
        }
        return new File(dir,"kernel").isFile()&&new File(dir,"initrd.img").isFile();
    }
}
