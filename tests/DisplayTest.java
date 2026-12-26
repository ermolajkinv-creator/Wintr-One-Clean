import java.net.*;
import java.nio.channels.*;
import java.io.*;
import java.awt.image.*;
import javax.imageio.ImageIO;
import dev.terra.emu.Rfb;
public class DisplayTest {
 public static void main(String[] args)throws Exception{
    try(SocketChannel channel=SocketChannel.open(UnixDomainSocketAddress.of(args[0]+"/display"))){
        Rfb r=new Rfb(Channels.newInputStream(channel),Channels.newOutputStream(channel));
        r.run((w,h,bytes)->{
            BufferedImage image=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
            for(int i=0;i<bytes.length;i+=2){
                int p=(bytes[i]&255)|((bytes[i+1]&255)<<8);
                image.setRGB(i/2%w,i/2/w,((p&0xf800)<<8)|((p&0x7e0)<<5)|((p&31)<<3));
            }
            System.out.println(w+"x"+h);
            try{
                ImageIO.write(image,"png",new File(args[1]));
                if(args.length>2&&args[2].equals("enter")){r.key(0xff0d,true);Thread.sleep(90);r.key(0xff0d,false);Thread.sleep(200);}
                else if(args.length>3){int x=Integer.parseInt(args[2]),y=Integer.parseInt(args[3]);r.pointer(x,y,true);Thread.sleep(150);r.pointer(x,y,false);Thread.sleep(200);}
            }catch(IOException ex){throw new UncheckedIOException(ex);}catch(InterruptedException ex){Thread.currentThread().interrupt();}
            Thread.currentThread().interrupt();
        });
    }catch(InterruptedException ok){}
 }
}
