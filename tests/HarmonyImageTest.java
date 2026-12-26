package dev.terra.emu;
import java.io.*;
/** Optional integration check. Local input or a resumable network installation into a test directory. */
public class HarmonyImageTest {
    public static void main(String[] args)throws Exception{
        if(args.length!=2)throw new IOException("HarmonyImageTest <archive.tar.gz | --download> <test-directory>");
        File library=new File(args[1]);
        if(!library.isDirectory()&&!library.mkdirs())throw new IOException("Test directory unavailable");
        if(new File(library,HarmonyInstaller.DIR).exists())throw new IOException("Use a fresh test directory");
        String[] last={""};
        HarmonyInstaller i=new HarmonyInstaller(library,(phase,done,total)->{
            String text=phase+" "+(done*10/total)*10+"%";
            if(!text.equals(last[0])){System.out.println(text);last[0]=text;}
        });
        Machine phone;
        try(InputStream local=args[0].equals("--download")?null:new FileInputStream(args[0])){
            phone=i.install(local,8*Machine.GIB,4*Machine.GIB,8);
        }
        OpenHarmony.checkFiles(phone.root);
        if(HarmonyInstaller.cached(library)!=0||phone.kind!=Machine.Kind.OH64)throw new AssertionError();
        phone.name="Saved name";
        phone.save();
        Machine existing=i.install(null,0,0,0);
        if(!phone.name.equals(existing.name))throw new AssertionError("Existing phone was replaced");
        System.out.println("OK "+phone.root);
    }
}
