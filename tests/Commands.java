import dev.terra.emu.Machine;
import java.io.*;
public class Commands {
 public static void main(String[] args)throws Exception{
    File d=new File(args[0]);Machine m=new Machine(d,Machine.Kind.valueOf(args[1]),"QA");
    if(m.kind==Machine.Kind.ANDROID)m=Machine.load(d);
    if(m.kind==Machine.Kind.ISO && args.length>4)m.live=false;
    for(String a:m.command(args[2],args[3],false))System.out.println(a);
 }
}
