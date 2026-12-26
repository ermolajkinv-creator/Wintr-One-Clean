package dev.terra.emu;

import java.io.*;
import java.util.*;
import java.util.zip.*;
import java.security.*;

/** One verified Android SDK image for the 3.18 ranchu kernel. No arbitrary firmware. */
public final class ArmAndroid {
    public static final String ZIP="arm64-v8a-23_r07.zip";
    public static final String URL="https://dl.google.com/android/repository/sys-img/android/"+ZIP;
    private static final String SHA256="74427db25e4b56a424d4f7d874a253bcd43c0db7be2c7b0b5dbb142e860131a4";
    private static final long ARCHIVE=253807785L;
    public static final long EXPANDED=3774395843L;
    private static final long CACHE=128L<<20;
    private static final String[] FILES={"kernel-ranchu","ramdisk.img","system.img","userdata.img",
        "advancedFeatures.ini","NOTICE.txt","kernel-qemu","build.prop","source.properties",""};
    private static final long[] SIZES={7748096,1242955,1610612736L,2147483648L,121,1034012,6271872,2228,175,0};

    private static IOException invalid(){
        return new IOException("Нужен оригинальный "+ZIP+" из Android SDK. Проверь, что загрузка завершена.");
    }
    // Read exactly the allowlisted size, even for discarded entries. Keep zero runs as holes.
    private static void unpack(InputStream in,File dst,long size,Machine.Progress progress)throws IOException{
        byte[] bytes=new byte[65536],zeros=new byte[bytes.length];
        long pos=0,offset=0;
        try(RandomAccessFile out=dst==null?null:new RandomAccessFile(dst,"rw")){
            if(out!=null)out.setLength(0);
            while(pos<size){
                if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Импорт отменён");
                int chunk=(int)Math.min(bytes.length,size-pos);
                for(int at=0;at<chunk;){
                    int n=in.read(bytes,at,chunk-at);
                    if(n<=0)throw invalid();
                    at+=n;
                }
                if(out!=null&&(chunk!=bytes.length||!Arrays.equals(bytes,zeros))){
                    if(pos!=offset)out.seek(pos);
                    out.write(bytes,0,chunk);
                    offset=pos+chunk;
                }
                pos+=chunk;
                if((pos%8388608)==0||pos==size){
                    if(out!=null&&dst.getParentFile().getUsableSpace()<(128L<<20))
                        throw new IOException("Недостаточно места для импорта");
                    progress.update(pos);
                }
            }
            if(in.read()!=-1)throw invalid();
            if(out!=null){out.setLength(size);out.getFD().sync();}
        }
    }

    static void importZip(Machine vm,InputStream input,Machine.Progress progress)throws IOException{
        if(vm.file("vm.properties").exists())throw new IOException("Машина уже существует");
        MessageDigest md;
        try{md=MessageDigest.getInstance("SHA-256");}
        catch(NoSuchAlgorithmException e){throw new IOException(e);}
        class Archive extends FilterInputStream {
            long length;
            Archive(){super(input);}
            @Override public int read(byte[] b,int at,int len)throws IOException{
                int n=super.read(b,at,len);
                if(n>0){
                    length+=n;
                    if(length>ARCHIVE)throw invalid();
                    md.update(b,at,n);
                }
                return n;
            }
            @Override public int read()throws IOException{
                byte[] b=new byte[1];
                return read(b,0,1)<0?-1:b[0]&255;
            }
        }
        Archive raw=new Archive();
        Set<String> seen=new HashSet<>();
        long total=0;
        try(ZipInputStream zip=new ZipInputStream(new BufferedInputStream(raw,131072))){
            for(ZipEntry e;(e=zip.getNextEntry())!=null;){
                String path=e.getName();
                if(!path.startsWith("arm64-v8a/")||!seen.add(path))throw invalid();
                int i=Arrays.asList(FILES).indexOf(path.substring("arm64-v8a/".length()));
                if(i<0||(e.getSize()>=0&&e.getSize()!=SIZES[i]))throw invalid();
                long before=total;
                unpack(zip,i<4?vm.file(FILES[i]):null,SIZES[i],n->progress.update(before+n));
                total+=SIZES[i];
            }
            if(seen.size()!=FILES.length||total!=EXPANDED)throw invalid();
            // The inflater may have read ahead. All buffered bytes already passed through raw.
            byte[] tail=new byte[65536];
            while(raw.read(tail,0,tail.length)>0){}
            if(raw.length!=ARCHIVE)throw invalid();
            byte[] sum=md.digest();
            for(int i=0;i<sum.length;i++){
                if((sum[i]&255)!=Integer.parseInt(SHA256.substring(2*i,2*i+2),16))throw invalid();
            }
        }catch(ZipException|EOFException e){throw invalid();}
    }

    public static void prepareCache(Machine vm,InputStream source)throws IOException{
        File dst=vm.file("cache.img"),part=vm.file("cache.part");
        if(dst.isFile())return;
        try(GZIPInputStream in=new GZIPInputStream(source,65536)){
            unpack(in,part,CACHE,n->{});
        }
        if(!part.renameTo(dst))throw new IOException("Не удалось создать кэш Android");
    }
    static void args(List<String> a,boolean light){
        Collections.addAll(a,"-machine","virt,gic-version=2,highmem=off,terra-android=on"+(light?"":",terra-large=on"),
            "-global","virtio-mmio.force-legacy=on","-kernel","kernel-ranchu","-initrd","ramdisk.img",
            "-append","console=ttyAMA0 earlycon=pl011,0x9000000 androidboot.hardware=ranchu androidboot.qemu=1 "+
            "qemu=1 qemu.gles=0 qemu.hw.mainkeys=0 androidboot.serialno=TERRAEMU qemu.sf.lcd_density=160",
            // virt enumerates MMIO backwards. ranchu expects vda=system, vdb=cache, vdc=data.
            "-drive","if=none,id=data,file=userdata.img,format=raw","-device","virtio-blk-device,drive=data",
            "-drive","if=none,id=cache,file=cache.img,format=raw","-device","virtio-blk-device,drive=cache",
            "-drive","if=none,id=sys,file=system.img,format=raw,readonly=on","-device","virtio-blk-device,drive=sys",
            "-device","virtio-rng-device");
    }
}
