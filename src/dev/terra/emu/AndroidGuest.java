package dev.terra.emu;

import java.io.*;
import java.util.*;
import java.util.zip.*;
import java.security.*;
import java.util.concurrent.atomic.AtomicBoolean;
import static dev.terra.emu.OpenHarmony.*;

/** Per-release pinned ARM64 images. UTM disk sets and SDK ranchu have different boot paths. */
public final class AndroidGuest {
    static final String SDK="https://dl.google.com/android/repository/sys-img/android/";
    static final String COMMUNITY="https://github.com/jqssun/android-lineage-qemu/releases/";
    static final String TERMS="https://developer.android.com/studio/terms";
    private static final long G=Machine.GIB;
    private static final AtomicBoolean INSTALLING=new AtomicBoolean();
    final int version;
    final String lineage,filename,source,url,digest;
    final long bytes,space;
    final String[] files;
    final long[] lengths;

    static final AndroidGuest[] ALL={
        new AndroidGuest(17,"24.0","v2026.12.17",
            "UTM-VM-lineage-24.0-20261217-jqssun-virtio_arm64only.zip",1123468373L,
            "0368b4352f31998647d48e1ddb6a907ac455fa4167751993f562070e669791a4",2230976512L),
        new AndroidGuest(16,"23.2","v2026.10.18",
            "UTM-VM-lineage-23.2-20261019-jqssun-virtio_arm64only.zip",1121501784L,
            "171c0d215899d68f070fd45aea05ddb25737cf4ff16a25468e7cafbc65f4d8c9",2255945728L),
        new AndroidGuest(15,"22.2","v2025.10.11",
            "UTM-VM-lineage-22.2-20251011-jqssun-virtio_arm64only.zip",959333126L,
            "2c25663c63f634f1cc2033ce41b14de87976652c59a1c2a786df9b3dac459f78",5368709120L),
        new AndroidGuest(14,"34_r04",705115396L,"1447958a4c6747c44390ac5f5f4c894be6d1dfce93868a0385a95c5f0ae4c339",12784248,1791657,1622147072L),
        new AndroidGuest(13,"33_r02",672331372L,"55ba9a20d473dd5351c77342016956342c40375f3e073b65a43dc9db13ccc5c6",21455246,4472282,4306501632L),
        new AndroidGuest(12,"31_r03",635481190L,"75e18261311189a641b6880e4427d5f90b7c4e9b0cc7c4ff38c70b6f447b39d8",20044221,4282682,4306501632L),
        new AndroidGuest(11,"30_r02",548363615L,"cb50112cf2dd234a71e2a29b0241c23dbb37dd5fc3156c68cc9c49d0f58ad304",13491772,1714173,3232759808L),
        new AndroidGuest(10,"29_r08",498049256L,"7fd1610e16a69ac2e202278e82077de134ce404fe099d872019f69f3a340acdd",6081088,790109,3232759808L)
    };
    // Separate SDK guests for devices on which the graphical system is too slow.
    static final AndroidGuest[] EXTRA={
        new AndroidGuest(17,"37.0_r06",865756849L,"ffccd67f6e26b1f4911854ba4e8510b2990ab6c71af33f71864d38bf5d80c57e",17304741,1841024,1898971136L),
        new AndroidGuest(16,"36_r02",810736863L,"c6194eb8ace128b174ea86b5fbc0c78204147123b3b5ce6d0e3d615a06ad31d1",14489771,2090397,1898971136L),
        new AndroidGuest(15,"35_r02",769099654L,"1e6ae4fca6449c07278a333311f0ef29c5101d1e3e18ba48fbe9bd2dc5006926",14474326,2080137,1622147072L)
    };
    static AndroidGuest get(int v,boolean sdk){
        if(sdk)for(AndroidGuest g:EXTRA)if(g.version==v)return g;
        return get(v);
    }
    private AndroidGuest(int v,String los,String tag,String file,long length,String hash,long boot){
        version=v;lineage=los;filename=file;bytes=length;digest=hash;
        url=COMMUNITY+"download/"+tag+"/"+file;source=COMMUNITY+"tag/"+tag;
        files=new String[]{v==15?"vda.img":"vda.qcow2","vdb.qcow2","efi_vars.fd"};
        lengths=new long[]{boot,196864,334848};
        space=bytes+3*G;
    }
    private AndroidGuest(int v,String api,long length,String hash,long kernel,long ramdisk,long system){
        version=v;lineage=null;filename="arm64-v8a-"+api+".zip";bytes=length;digest=hash;
        url=SDK+filename;source=TERMS;
        files=new String[]{"kernel-ranchu","ramdisk.img","system.img","encryptionkey.img"};
        lengths=new long[]{kernel,ramdisk,system,v==10?1048576:18874368};
        space=bytes+5*G/2;
    }
    static AndroidGuest get(int v){
        for(AndroidGuest a:ALL)if(a.version==v)return a;
        throw new IllegalArgumentException("Неизвестная версия Android");
    }
    int api(){return version==10?29:version==11?30:version==12?31:version+20;}
    String suffix(){return version>=15&&!desktop()?"-sdk":"";}
    boolean desktop(){return lineage!=null;}
    String name(){return "Android "+version;}
    String detail(){return desktop()?"LineageOS "+lineage+" · ARM64":"Android SDK · ARM64 · консоль";}
    File target(File lib){return new File(lib,"android-"+version+suffix());}
    File part(File lib){return new File(lib,".android-"+version+"-"+digest.substring(0,12)+".part");}
    File stage(File lib){return new File(lib,".install-"+version+suffix());}
    long cached(File lib){long n=part(lib).length();return n>bytes?0:n;}
    boolean discard(File lib){
        if(!INSTALLING.compareAndSet(false,true))return false;
        try{
            HarmonyInstaller.clean(stage(lib));
            return !part(lib).exists()||part(lib).delete();
        }catch(IOException ex){return false;}finally{INSTALLING.set(false);}
    }
    void tune(Machine m,long total,long available,int cpus){
        m.android=version;m.androidSdk=!desktop();
        long room=Math.min(total/2,Math.max(0,available-(640L<<20)));
        m.memory=version==10?2048:room>=3072L<<20?3072:room>=2560L<<20?2560:2048;
        m.slowClock=desktop()&&version==17;
        m.cores=cpus>=6&&!m.slowClock?4:2;
        m.light=true;
    }
    boolean verified(File raw,Status status)throws IOException{
        if(raw.length()!=bytes)return false;
        MessageDigest sha;
        try{sha=MessageDigest.getInstance("SHA-256");}catch(NoSuchAlgorithmException e){throw new IOException(e);}
        try(InputStream in=new FileInputStream(raw)){
            byte[] buf=new byte[262144];
            long done=0;
            for(int n;(n=in.read(buf))!=-1;){
                active();sha.update(buf,0,n);done+=n;
                status.update("Проверка SHA-256",done,bytes);
            }
            if(done!=bytes)return false;
        }
        byte[] sum=sha.digest();
        for(int i=0;i<sum.length;i++)if((sum[i]&255)!=Integer.parseInt(digest.substring(i*2,i*2+2),16))return false;
        return true;
    }
    private IOException invalid(){return new IOException("Нужен оригинальный ZIP для "+name()+". Проверь версию и целостность файла.");}

    // Random access is required for 64-bit ZIP entries and data descriptors on Android 12, 13 and 15.
    void extract(File archive,File dir,Status status)throws IOException{
        long total=0,done=0;
        for(long n:lengths)total+=n;
        byte[] b=new byte[65536],zeros=new byte[b.length];
        String path=desktop()?"LineageOS_on_arm64.utm/Data/":"arm64-v8a/";
        try(ZipFile zip=new ZipFile(archive)){
            for(int i=0;i<files.length;i++){
                active();
                ZipEntry entry=zip.getEntry(path+files[i]);
                if(entry==null||entry.getSize()!=lengths[i])throw invalid();
                File out=new File(dir,files[i]);
                if(!out.createNewFile())throw invalid();
                try(DataInputStream in=new DataInputStream(new BufferedInputStream(zip.getInputStream(entry),131072));
                    RandomAccessFile dst=new RandomAccessFile(out,"rw")){
                    long last=0;
                    for(long pos=0;pos<lengths[i];){
                        active();
                        int n=(int)Math.min(b.length,lengths[i]-pos);
                        in.readFully(b,0,n);
                        if(n!=b.length||!Arrays.equals(b,zeros)){
                            if(pos!=last)dst.seek(pos);
                            dst.write(b,0,n);last=pos+n;
                        }
                        pos+=n;done+=n;
                        if(pos%(8<<20)==0||pos==lengths[i]){
                            OpenHarmony.space(dir,128L<<20);
                            status.update("Распаковка · "+files[i],done,total);
                        }
                    }
                    if(in.read()!=-1)throw invalid();
                    dst.setLength(files[i].equals("efi_vars.fd")?64L<<20:lengths[i]);
                    dst.getFD().sync();
                }
            }
        }
    }
    // Compact sparse representation of a freshly formatted 3 GiB ext4 volume.
    static void makeData(File img,InputStream template)throws IOException{
        if(!img.createNewFile())throw new IOException("Диск данных уже есть");
        try(RandomAccessFile out=new RandomAccessFile(img,"rw");
            DataInputStream in=new DataInputStream(new GZIPInputStream(template))){
            byte[] block=new byte[65536];int prev=-1;
            for(int n;(n=in.readInt())!=-1;){
                active();
                if(n<=prev||n>=49152)throw new IOException("Ошибка шаблона ext4");
                in.readFully(block);out.seek((long)n*block.length);out.write(block);prev=n;
            }
            if(in.read()!=-1||prev<0)throw new IOException("Ошибка диска данных");
            out.setLength(3*G);out.getFD().sync();
        }
    }
    void check(File dir)throws IOException{
        for(int i=0;i<files.length;i++){
            File f=new File(dir,files[i]);
            long expected=files[i].equals("efi_vars.fd")?64L<<20:lengths[i];
            if(!f.isFile())throw invalid();
            if(files[i].endsWith(".qcow2")){
                // A writable qcow2 grows. No external backing file may be opened.
                try(RandomAccessFile r=new RandomAccessFile(f,"r")){
                    if(r.length()<104||r.readInt()!=0x514649fb)throw invalid();
                    int v=r.readInt();
                    if((v!=2&&v!=3)||r.readLong()!=0||r.readInt()!=0)throw invalid();
                    if(v==3){r.seek(72);if((r.readLong()&4)!=0)throw invalid();}
                }
            }else if(f.length()!=expected)throw invalid();
        }
        if(!desktop()&&new File(dir,"data.img").length()!=3*G)throw invalid();
    }
    Machine install(File lib,InputStream local,InputStream template,long total,long available,int cores,Status status)throws IOException{
        if(!INSTALLING.compareAndSet(false,true))throw new IOException("Установка уже идёт");
        try{
            File finalDir=target(lib),dir=stage(lib),archive=part(lib);
            if(finalDir.exists()){
                Machine old=Machine.load(finalDir);
                if(old.kind!=Machine.Kind.ANDROID||old.androidGuest()!=this)throw invalid();
                check(finalDir);return old;
            }
            HarmonyInstaller.clean(dir);
            OpenHarmony.space(lib,space-(local==null?cached(lib):0));
            ImageTransfer t=new ImageTransfer(url,bytes,archive,status);
            if(local==null)t.download();
            else{
                boolean ok=false;
                try{
                    t.transfer(local,0,bytes,"Копирование ZIP");
                    if(local.read()!=-1)throw invalid();
                    ok=true;
                }finally{if(!ok)archive.delete();}
            }
            if(!verified(archive,status)){archive.delete();throw invalid();}
            active();
            if(!dir.mkdir())throw new IOException("Не удалось создать временную папку");
            try{
                extract(archive,dir,status);
                if(!desktop()){
                    if(template==null)throw new IOException("Нет шаблона диска данных");
                    makeData(new File(dir,"data.img"),template);
                }
                check(dir);
                Machine m=new Machine(dir,Machine.Kind.ANDROID,name()+(suffix().isEmpty()?"":" · SDK"));tune(m,total,available,cores);m.save();active();
                if(finalDir.exists()||!dir.renameTo(finalDir))throw new IOException("Не удалось сохранить машину");
            }finally{HarmonyInstaller.clean(dir);}
            archive.delete();
            return Machine.load(finalDir);
        }finally{INSTALLING.set(false);}
    }

    void args(List<String> a,String bios,boolean light,boolean kvm){
        if(desktop()){
            Collections.addAll(a,"-machine","virt,gic-version="+(kvm?"host":"3"),
                "-drive","if=pflash,unit=0,file="+bios+"/edk2-aarch64-code.fd,format=raw,readonly=on",
                "-drive","if=pflash,unit=1,file=efi_vars.fd,format=raw",
                "-drive","file="+files[0]+",if=none,id=vda,format="+(version==15?"raw":"qcow2")+",discard=unmap,detect-zeroes=unmap",
                "-device","virtio-blk-pci,drive=vda,bootindex=0",
                "-drive","file=vdb.qcow2,if=none,id=vdb,format=qcow2,discard=unmap,detect-zeroes=unmap",
                "-device","virtio-blk-pci,drive=vdb,bootindex=1",
                "-device","virtio-rng-pci","-device","virtio-gpu-pci,"+(light?"xres=720,yres=1280":"xres=1080,yres=1920"),
                "-device","qemu-xhci,id=usb-bus","-device","usb-tablet,bus=usb-bus.0",
                "-device","usb-kbd,bus=usb-bus.0","-device","virtio-serial-pci");
        }else{
            // MMIO slots are allocated from 31 down to 29. The guest sees 29 first.
            Collections.addAll(a,"-machine",version==10?"virt,gic-version=2,highmem=off":"virt,gic-version="+(kvm?"host":"3"),
                "-kernel","kernel-ranchu","-initrd","ramdisk.img",
                "-drive","if=none,id=data,file=data.img,format=raw","-device","virtio-blk-device,drive=data",
                "-drive","if=none,id=meta,file=encryptionkey.img,format=raw","-device","virtio-blk-device,drive=meta",
                "-drive","if=none,id=sys,file=system.img,format=raw,readonly=on","-device","virtio-blk-device,drive=sys",
                "-device","virtio-rng-pci","-device","virtio-gpu-pci,xres=540,yres=960",
                "-device","virtio-tablet-pci","-device","virtio-keyboard-pci",
                "-append","console=ttyAMA0 earlycon=pl011,0x9000000 loglevel=4 loop.max_part=7 "+
                "androidboot.hardware=ranchu androidboot.qemu=1 androidboot.serialno=TERRAEMU "+
                "androidboot.boot_devices=a003a00.virtio_mmio,a003c00.virtio_mmio,a003e00.virtio_mmio "+
                "androidboot.console=console androidboot.qemu.avd_name=TerraEmu androidboot.qemu.sf.lcd_density=220 "+
                "androidboot.qemu.gles=0 androidboot.qemu.vsync=60 androidboot.debug.sf.nobootanimation=1"+
                (version==10?" qemu=1 qemu.gles=0 qemu.sf.lcd_density=220 qemu.hw.mainkeys=0":""));
        }
    }
}
