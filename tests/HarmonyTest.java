package dev.terra.emu;
import java.io.*;
import java.util.*;
import java.net.*;
import java.nio.file.*;
import java.util.zip.*;

public class HarmonyTest {
    static void check(boolean value){if(!value)throw new AssertionError();}
    interface Check {void run()throws IOException;}
    static void rejects(Check task)throws Exception{
        try{task.run();throw new AssertionError("Invalid input accepted");}
        catch(IOException expected){}
    }
    public static void main(String[] args)throws Exception{
        File dir=Files.createTempDirectory("harmony-test").toFile();
        Machine m=new Machine(dir,Machine.Kind.OH64,"Phone");
        long g=Machine.GIB;
        OpenHarmony.tune(m,4*g,g,4);check(m.memory==2048&&m.cores==2);
        OpenHarmony.tune(m,8*g,4*g,8);check(m.memory==3072&&m.cores==4);
        OpenHarmony.tune(m,12*g,8*g,8);check(m.memory==4096);
        List<String> a=m.command("lib","fw",false);
        check(a.contains("-vnc")&&a.contains("cortex-a57")&&a.contains("virtio-tablet-pci"));
        check(a.contains("virtio-gpu-pci,xres=540,yres=960")&&a.contains("none"));
        check(a.indexOf("virtio-blk-device,drive=system,serial=system")<
            a.indexOf("virtio-blk-device,drive=userdata,serial=userdata"));
        check(a.toString().contains("required_mount.data=/dev/block/vda@/data@f2fs"));
        m.light=false;m.save();
        a=Machine.load(dir).command("lib","fw",true);
        check(a.contains("kvm")&&a.contains("virtio-gpu-pci,xres=720,yres=1280"));
        rejects(()->OpenHarmony.checkFiles(dir));
        check(ImageTransfer.allowed(new URL(OpenHarmony.URL)));
        check(!ImageTransfer.allowed(new URL("http://github.com/download")));
        check(!ImageTransfer.allowed(new URL("https://github.com.example.com/download")));
        check(!ImageTransfer.allowed(new URL("https://user@github.com/download")));
        check(!ImageTransfer.allowed(new URL("https://github.com:9090/download")));
        ImageTransfer reader=new ImageTransfer(OpenHarmony.URL,OpenHarmony.BYTES,new File(dir,"test.part"),(l,n,t)->{});
        reader.validateRange(50,99,"bytes 50-99/"+OpenHarmony.BYTES);
        rejects(()->reader.validateRange(50,99,"bytes 0-49/"+OpenHarmony.BYTES));
        rejects(()->reader.validateRange(50,99,"bytes 50-99/100"));
        HarmonyInstaller installer=new HarmonyInstaller(dir,(l,n,t)->{});
        byte[] part={1,2,3},tail={4,5};
        rejects(()->installer.reader.transfer(new ByteArrayInputStream(part),0,5,"test"));
        check(HarmonyInstaller.cached(dir)==3);
        rejects(()->installer.reader.transfer(new ByteArrayInputStream(tail),1,2,"test"));
        installer.reader.transfer(new ByteArrayInputStream(tail),3,2,"test");
        File f=new File(dir,HarmonyInstaller.PART);
        check(Arrays.equals(Files.readAllBytes(f.toPath()),new byte[]{1,2,3,4,5}));
        check(!OpenHarmony.verified(f,(name,n,t)->{}));
        Thread.currentThread().interrupt();
        rejects(()->installer.reader.transfer(new ByteArrayInputStream(part),5,3,"test"));
        check(Thread.interrupted()&&f.length()==5);
        check(HarmonyInstaller.discard(dir));
        ByteArrayOutputStream buf=new ByteArrayOutputStream();
        try(GZIPOutputStream gzip=new GZIPOutputStream(buf)){gzip.write(new byte[512]);}
        rejects(()->OpenHarmony.unpack(new ByteArrayInputStream(buf.toByteArray()),dir,(l,n,t)->{}));
        check(!new File(dir,HarmonyInstaller.DIR).exists());
        HarmonyInstaller.clean(dir);
        System.out.println("OpenHarmony profiles, range validation, interruption, resume, corrupt input and cleanup OK");
    }
}
