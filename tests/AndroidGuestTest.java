package dev.terra.emu;
import java.io.*;
import java.util.*;
import java.net.*;
import java.nio.file.*;
import static dev.terra.emu.HarmonyTest.*;

public class AndroidGuestTest {
    private static final long G=Machine.GIB;
    private static final OpenHarmony.Status QUIET=(label,n,total)->{};
    public static void main(String[] args)throws Exception{
        File lib=Files.createTempDirectory("android-test").toFile();
        Set<String> names=new HashSet<>();
        check(AndroidGuest.ALL.length==8);
        for(int version=10;version<=17;version++){
            AndroidGuest g=AndroidGuest.get(version);
            check(g.version==version&&g.desktop()&&g.pc()==(version<=14));
            check(g.digest.matches("[0-9a-f]{64}")&&g.bytes>400000000L&&g.space>g.bytes);
            check(ImageTransfer.allowed(new URL(g.url))&&g.url.endsWith("/"+g.filename));
            check(names.add(g.target(lib).getName())&&names.add(g.part(lib).getName()));
            File root=g.target(lib);check(root.mkdir());
            Machine m=new Machine(root,Machine.Kind.ANDROID,g.name());
            g.tune(m,2*G,600L<<20,2);check(m.memory==2048&&m.cores==2);
            g.tune(m,8*G,5*G,8);boolean paced=version==17||version<=14;
            check(m.memory==3072&&m.cores==(paced?2:4));
            m.save();
            Machine saved=Machine.load(root);
            check(saved.android==version&&saved.isArm64()!=g.pc()&&!saved.isConsole());
            List<String> a=saved.command("/app","/fw",false);
            check(a.contains("-icount")==paced);
            check(a.contains("-blockdev")== (version==10));
            check(saved.command("lib","fw",true).contains("-icount")==(paced&&g.pc()));
            check(a.get(0).equals(g.pc()?"/app/libpcvm.so":"/app/libarmvm.so")&&a.contains("-vnc"));
            check(a.contains("-kernel")==g.pc()&&a.contains("none"));
            check(saved.command("/app","/fw",true).contains("kvm")!=g.pc());
            check(a.toString().contains(g.pc()?"DATA=sda":"edk2-aarch64-code.fd"));
            check(a.toString().contains(g.pc()?"system.iso":version==15?"vda.img":"vda.qcow2"));
            check(a.contains("-qmp")&&a.contains("virtio-multitouch-pci")&&!a.toString().contains("tcp:"));
            saved.form=GuestScreen.INNER;saved.multiTouch=false;saved.save();
            Machine tablet=Machine.load(root);
            List<String> usb=tablet.command("lib","fw",false);
            check(!usb.contains("-qmp")&&usb.toString().contains("usb-tablet")&&usb.toString().contains("xres=800,yres=896"));
            rejects(()->g.check(root));
            rejects(()->g.install(lib,null,null,8*G,5*G,8,QUIET));
            check(Machine.load(root).android==version);
            check(!g.verified(m.file("vm.properties"),QUIET));
            m.memory=128;m.save();rejects(()->Machine.load(root));
            HarmonyInstaller.clean(root);
        }
        for(AndroidGuest g:AndroidGuest.EXTRA){
            check(!g.desktop()&&g.api()==(g.version<=12?g.version+19:g.version+20));
            check(g.target(lib).getName().equals("android-"+g.version+(g.version>=15?"-sdk":"")));
            check(names.add(g.target(lib).getName())&&names.add(g.part(lib).getName()));
            File root=g.target(lib);check(root.mkdir());
            Machine m=new Machine(root,Machine.Kind.ANDROID,g.name());
            g.tune(m,6*G,3*G,8);m.save();m=Machine.load(root);
            check(m.androidGuest()==g&&m.isConsole()&&m.command("lib","fw",false).contains("-kernel"));
            check(g.digest.matches("[0-9a-f]{64}")&&ImageTransfer.allowed(new URL(g.url)));
            HarmonyInstaller.clean(root);
        }
        check(!ImageTransfer.allowed(new URL("http://archive.org/download/foo")));
        check(!ImageTransfer.allowed(new URL("https://archive.org.example.com/foo")));
        check(!ImageTransfer.allowed(new URL("https://mirror.dl.sourceforge.net.example.org/foo")));
        try{AndroidGuest.get(18);throw new AssertionError();}catch(IllegalArgumentException expected){}
        AndroidGuest g=AndroidGuest.get(17);
        try(RandomAccessFile r=new RandomAccessFile(g.part(lib),"rw")){r.setLength(1L<<20);}
        check(g.cached(lib)==1L<<20&&g.discard(lib)&&!g.part(lib).exists());
        File overlay=new File(lib,"initrd.img");
        Files.write(overlay.toPath(),new byte[]{1,2,3});
        AndroidGuest.enableAg10Display(overlay);
        byte[] initrd=Files.readAllBytes(overlay.toPath());
        String tail=new String(initrd,java.nio.charset.StandardCharsets.US_ASCII);
        check(initrd[2]==3&&initrd[3]==0&&tail.startsWith("070701",4));
        check(tail.startsWith("scripts/9-terra-display",114)&&tail.contains("ro.hardware.egl=swiftshader"));
        check(tail.contains("TRAILER!!!")&&initrd.length%4==0);
        File data=new File(lib,"data.img");
        try(InputStream template=new FileInputStream("native/userdata.blocks.gz")){
            AndroidGuest.makeData(data,template);
        }
        check(data.length()==3*G);
        try(RandomAccessFile r=new RandomAccessFile(data,"r")){
            r.seek(1024+56);check(r.readUnsignedShort()==0x53ef);
        }
        rejects(()->AndroidGuest.makeData(data,new ByteArrayInputStream(new byte[0])));
        HarmonyInstaller.clean(lib);
        System.out.println("Android 10–17 profiles, resources, incomplete images, resume and sparse ext4 OK");
    }
}
