package dev.terra.emu;

import java.io.*;
import java.util.*;
import java.util.zip.GZIPInputStream;
import java.security.*;
import java.nio.charset.StandardCharsets;

/** Fixed community ARM64 phone release. Only validated raw guests reach the VM. */
public final class OpenHarmony {
    static final String VERSION="v20261213";
    public static final String RELEASE="https://github.com/harmony-contrib/ohos-qemu/releases/tag/"+VERSION;
    static final String ROOT="openharmony-qemu-arm64-arm64_virt-phone";
    static final String URL="https://github.com/harmony-contrib/ohos-qemu/releases/download/"+VERSION+"/"+ROOT+".tar.gz";
    public static final long BYTES=1137629525L;
    static final String SHA256="8845bc4b98548f85e9778890911c2295abdb3cec0ff3c51aa24d27038aeb87c6";
    static final String[] NAMES={"Image","ramdisk.img","updater.img","system.img","vendor.img","sys_prod.img","chip_prod.img","userdata.img"};
    static final long[] SIZES={46330368,2863122,22440058,2147483648L,536870912,67108864,67108864,2147483648L};
    static final long TOTAL;
    static { long n=0;for(long size:SIZES)n+=size;TOTAL=n; }
    public interface Status {void update(String step,long bytes,long total)throws IOException;}
    static void active()throws InterruptedIOException{
        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Установка приостановлена");
    }
    static void space(File dir,long bytes)throws IOException{
        if(dir.getUsableSpace()<bytes)throw new IOException("Недостаточно места. Освободи место в памяти устройства и повтори установку.");
    }
    static boolean verified(File file,Status progress)throws IOException{
        if(file.length()!=BYTES)return false;
        MessageDigest md;
        try{md=MessageDigest.getInstance("SHA-256");}
        catch(NoSuchAlgorithmException e){throw new IOException(e);}
        try(InputStream in=new FileInputStream(file)){
            byte[] buf=new byte[262144];
            long done=0;
            for(int n;(n=in.read(buf))!=-1;){
                active();
                md.update(buf,0,n);done+=n;
                progress.update("Проверка SHA-256",done,BYTES);
            }
            if(done!=BYTES)return false;
        }
        byte[] sum=md.digest();
        for(int i=0;i<sum.length;i++){
            if((sum[i]&255)!=Integer.parseInt(SHA256.substring(2*i,2*i+2),16))return false;
        }
        return true;
    }
    private static IOException invalid(){return new IOException("Нарушена структура образа OpenHarmony");}
    private static long octal(byte[] h,int pos,int len)throws IOException{
        long n=0;
        for(int i=pos;i<pos+len;i++){
            if(h[i]==0||h[i]==32)continue;
            if(h[i]<'0'||h[i]>'7')throw invalid();
            n=n*8+h[i]-'0';
        }
        return n;
    }
    // Never use a path from the archive as an output filename. Do not execute package scripts.
    static void unpack(InputStream source,File dir,Status progress)throws IOException{
        byte[] h=new byte[512],b=new byte[65536],zeros=new byte[b.length];
        long done=0,expanded=0;
        Set<String> seen=new HashSet<>();
        try(DataInputStream in=new DataInputStream(new GZIPInputStream(source,131072))){
            for(int entries=0;entries<100&&seen.size()<NAMES.length;entries++){
                active(); in.readFully(h);
                long sum=0;
                for(int i=0;i<512;i++)sum+=i>=148&&i<156?32:(h[i]&255);
                if(sum!=octal(h,148,8))throw invalid();
                int end=0;
                while(end<100&&h[end]!=0)end++;
                String name=new String(h,0,end,StandardCharsets.US_ASCII);
                long size=octal(h,124,12);
                expanded+=size;
                if(expanded>TOTAL+(32L<<20))throw invalid();
                String prefix=ROOT+"/images/";
                int index=name.startsWith(prefix)?Arrays.asList(NAMES).indexOf(name.substring(prefix.length())):-1;
                if(index>=0&&(size!=SIZES[index]||!seen.add(name)||(h[156]!='0'&&h[156]!=0)))throw invalid();
                if(index<0&&size>16L*1024*1024)throw invalid();
                File target=index<0?null:new File(dir,NAMES[index]);
                if(target!=null&&!target.createNewFile())throw invalid();
                try(RandomAccessFile out=target==null?null:new RandomAccessFile(target,"rw")){
                    long lastWrite=0;
                    for(long pos=0;pos<size;){
                        active();
                        int n=(int)Math.min(b.length,size-pos);
                        in.readFully(b,0,n);
                        if(out!=null){
                            if(n!=b.length||!Arrays.equals(b,zeros)){
                                if(lastWrite!=pos)out.seek(pos);
                                out.write(b,0,n);
                                lastWrite=pos+n;
                            }
                            done+=n;
                            if((pos%(8L<<20))==0||pos+n==size){
                                space(dir,128L<<20);
                                progress.update("Распаковка · "+NAMES[index],done,TOTAL);
                            }
                        }
                        pos+=n;
                    }
                    if(out!=null){out.setLength(size);out.getFD().sync();}
                }
                in.readFully(b,0,(int)((512-size%512)%512));
            }
        }
        if(seen.size()!=NAMES.length||done!=TOTAL)throw invalid();
    }
    static void checkFiles(File dir)throws IOException{
        for(int i=0;i<NAMES.length;i++){
            File f=new File(dir,NAMES[i]);
            if(!f.isFile()||f.length()!=SIZES[i])throw new IOException("Нужен целый файл "+NAMES[i]);
        }
    }
    static void tune(Machine m,long total,long available,int cpus){
        long budget=Math.min(total/2,Math.max(0,available-(640L<<20)));
        m.memory=budget>=(4096L<<20)?4096:budget>=(3072L<<20)?3072:2048;
        m.cores=cpus>=6&&m.memory>=3072?4:2;
        m.light=true;
    }

    static void args(List<String> a,boolean light){
        Collections.addAll(a,"-machine","virt","-kernel","Image","-initrd","ramdisk.img",
            "-device","virtio-gpu-pci,"+(light?"xres=540,yres=960":"xres=720,yres=1280"),
            "-device","virtio-tablet-pci","-device","virtio-keyboard-pci","-k","en-us",
            "-rtc","base=localtime,clock=host");
        // The virt board enumerates MMIO backwards. The last drive becomes vda.
        for(int i=2;i<NAMES.length;i++){
            String id=NAMES[i].replace(".img","");
            Collections.addAll(a,"-drive","if=none,file="+NAMES[i]+",format=raw,id="+id,
                "-device","virtio-blk-device,drive="+id+",serial="+id);
        }
        Collections.addAll(a,"-append","oemmode=rd default_boot_device=a003e00.virtio_mmio sn=TERRAEMU0001 "+
            "loglevel=5 console=ttyAMA0,115200 init=/bin/init ohos.boot.hardware=virt root=/dev/ram0 rw "+
            "ohos.required_mount.system=/dev/block/vde@/usr@ext4@ro,barrier=1@wait,required "+
            "ohos.required_mount.vendor=/dev/block/vdd@/vendor@ext4@ro,barrier=1@wait,required "+
            "ohos.required_mount.sys_prod=/dev/block/vdc@/sys_prod@ext4@rw,barrier=1@wait,required "+
            "ohos.required_mount.chip_prod=/dev/block/vdb@/chip_prod@ext4@rw,barrier=1@wait,required "+
            "ohos.required_mount.data=/dev/block/vda@/data@f2fs@nosuid,nodev,noatime,usrquota,grpquota,prjquota@wait,required,reservedsize=104857600 "+
            "ohos.boot.qemu.locale=ru-RU ohos.boot.qemu.region=RU rw");
    }
}
