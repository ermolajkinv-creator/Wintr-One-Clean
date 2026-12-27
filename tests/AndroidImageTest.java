package dev.terra.emu;
import java.io.*;
/** Optional integration check for a local, original guest archive supplied by the tester. */
public class AndroidImageTest {
    public static void main(String[] args)throws Exception{
        if(args.length!=3)throw new IllegalArgumentException("VERSION IMAGE NEW_DIRECTORY");
        AndroidGuest g=AndroidGuest.get(Integer.parseInt(args[0].replace("-sdk","")),args[0].endsWith("-sdk"));
        File root=new File(args[2]);
        if(!root.mkdir())throw new IOException("Choose a new directory");
        try(InputStream image=new FileInputStream(args[1]);
            InputStream template=new FileInputStream("native/userdata.blocks.gz")){
            Machine m=g.install(root,image,template,8*Machine.GIB,3400L<<20,8,
                (step,n,total)->{if(n==total)System.out.println(step+" "+n);});
            g.check(m.root);
            if(m.android!=g.version||m.kind!=Machine.Kind.ANDROID)throw new AssertionError();
            System.out.println(m.name+" · "+m.type()+" · "+m.root);
        }
    }
}
