package dev.terra.emu;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import java.nio.file.*;

public final class MachineTest {
    private static File temp;
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    static Machine guest(Machine.Kind kind)throws Exception{
        return new Machine(Files.createTempDirectory(temp.toPath(),"test-").toFile(),kind,"Test");
    }
    static void refused(Machine.Kind type,byte[] bytes)throws Exception{
        boolean failed=false;
        try{guest(type).importFrom(new ByteArrayInputStream(bytes),n->{});}catch(IOException ok){failed=true;}
        check(failed);
    }
    static byte[] archive(String... list)throws Exception{
        ByteArrayOutputStream data=new ByteArrayOutputStream();
        try(ZipOutputStream zip=new ZipOutputStream(data)){
            for(String s:list){
                zip.putNextEntry(new ZipEntry(s));zip.write(new byte[512]);zip.closeEntry();
            }
        }
        return data.toByteArray();
    }
    public static void main(String[] args)throws Exception{
        temp=Files.createTempDirectory("terraemu-test").toFile();
        try{
            byte[] tiny=new byte[512];
            refused(Machine.Kind.SDK64,tiny);
            refused(Machine.Kind.SDK64,archive("arm64-v8a/../escape"));
            refused(Machine.Kind.SDK64,archive("arm64-v8a/kernel-ranchu"));
            Machine android=guest(Machine.Kind.SDK64);
            List<String> cmd=android.command("lib","fw",false);
            check(cmd.contains("lib/libarmvm.so")&&cmd.contains("cortex-a57")&&cmd.contains("kernel-ranchu"));
            check(!cmd.contains("-bios")&&cmd.contains("if=none,id=sys,file=system.img,format=raw,readonly=on"));
            check(cmd.indexOf("virtio-blk-device,drive=data")<cmd.indexOf("virtio-blk-device,drive=sys"));
            check(android.command("lib","fw",true).contains("kvm"));
            android.light=false;android.accelerate=false;android.save();
            cmd=Machine.load(android.root).command("lib","fw",true);
            check(!cmd.contains("kvm")&&cmd.toString().contains("terra-large=on"));
            refused(Machine.Kind.ISO,tiny);refused(Machine.Kind.ARM,tiny);
            refused(Machine.Kind.OH,archive("../escape"));
            refused(Machine.Kind.OH,archive("system.img"));
            check(!new File(temp,"escape").exists());
            tiny[510]=85;tiny[511]=(byte)170;
            Machine arm=guest(Machine.Kind.ARM);
            arm.importFrom(new ByteArrayInputStream(tiny),n->{});
            check(arm.command("lib","fw",true).contains("kvm"));
            arm.accelerate=false;arm.save();
            check(!Machine.load(arm.root).command("lib","fw",true).contains("kvm"));
            tiny[0]='Q';tiny[1]='F';tiny[2]='I';tiny[3]=(byte)0xfb;
            refused(Machine.Kind.X86,tiny);
            Machine oh=guest(Machine.Kind.OH);
            oh.importFrom(new ByteArrayInputStream(archive(Machine.OH_FILES)),n->{});
            check(!oh.command("lib","fw",false).contains("-vnc"));
            check(oh.file("vendor.img").length()==512);
            if(args.length!=0){
                Machine iso=guest(Machine.Kind.ISO);
                File f=new File(args[0]);
                try(InputStream s=new FileInputStream(f)){iso.importFrom(s,n->{});}
                check(iso.live);
                check(iso.command("lib","fw",false).contains("-initrd"));
                List<String> argv=iso.command("lib","fw",false);
                String options=argv.get(argv.indexOf("-append")+1);
                System.out.println(options);
                if(f.length()==462422016L)check(options.contains("vga=788 ")&&options.contains("androidboot.hardware=android_x86 "));
                if(f.length()==965738496L)check(options.contains("vga=0x343 "));
                check(iso.file("disk.img").length()==8*Machine.GIB);
                System.out.printf("ISO %d, kernel %d, initrd %d bytes%n",f.length(),iso.file("kernel").length(),iso.file("initrd.img").length());
                if(args.length==3){
                    check(Files.mismatch(iso.file("kernel").toPath(),Path.of(args[1]))==-1);
                    check(Files.mismatch(iso.file("initrd.img").toPath(),Path.of(args[2]))==-1);
                }
                iso.live=false;check(!iso.command("lib","fw",false).contains("-kernel"));
                iso.diskBoot=true;iso.save();
                check(!Machine.load(iso.root).command("lib","fw",false).contains("-boot"));
            }
            System.out.println("Profiles, import and negative tests passed.");
        }finally{
            for(File dir:temp.listFiles()){
                if(dir.isDirectory())for(File f:dir.listFiles())f.delete();
                dir.delete();
            }
            temp.delete();
        }
    }
}
