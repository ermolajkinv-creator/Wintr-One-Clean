import dev.terra.emu.*;
import java.io.*;
import java.util.*;

public class Arm64Test {
    public static void main(String[] args)throws Exception{
        File dest=new File(args[1]);
        if(!dest.mkdir())throw new IOException("Expected a new VM directory");
        Machine m=new Machine(dest,Machine.Kind.SDK64,"ARM64");
        long[] last={0};
        try(InputStream s=new FileInputStream(args[0])){
            m.importFrom(s,n->{if(n<last[0])throw new AssertionError();last[0]=n;});
        }
        if(last[0]!=ArmAndroid.EXPANDED)throw new AssertionError();
        try(InputStream s=new FileInputStream("native/cache.ext4.gz")){
            ArmAndroid.prepareCache(m,s);
        }
        m=Machine.load(dest);
        if(m.kind!=Machine.Kind.SDK64||!m.isArm64()||m.file("userdata.img").length()!=(2L<<30)
            ||m.file("cache.img").length()!=(128L<<20)||m.file("system.img").length()!=(1536L<<20)
            ||m.file("kernel-qemu").exists())throw new AssertionError();
        ArmAndroid.prepareCache(m,new ByteArrayInputStream(new byte[0]));
        try{
            m.importFrom(new ByteArrayInputStream(new byte[0]),n->{});
            throw new AssertionError();
        }catch(IOException expected){
            if(!expected.getMessage().contains("существует"))throw expected;
        }
        System.out.println("Verified SDK import, cache, storage and reload");
    }
}
