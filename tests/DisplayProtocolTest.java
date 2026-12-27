import dev.terra.emu.Rfb;
import java.io.*;
import java.util.Arrays;

public class DisplayProtocolTest {
    static void rect(DataOutputStream s,int x,int y,int w,int h,int encoding)throws IOException{
        s.writeShort(x);s.writeShort(y);s.writeShort(w);s.writeShort(h);s.writeInt(encoding);
    }
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        ByteArrayOutputStream data=new ByteArrayOutputStream(),sent=new ByteArrayOutputStream();
        DataOutputStream s=new DataOutputStream(data);
        s.writeBytes("RFB 003.008\n");s.writeShort(0x101);s.writeInt(0);
        s.writeShort(2);s.writeShort(2);s.write(new byte[16]);s.writeInt(0);
        s.writeInt(1);rect(s,0,0,2,2,0);s.writeLong(0x0102030405060708L);
        s.writeInt(1);rect(s,1,1,1,1,0);s.writeShort(0x090a);
        s.writeInt(1);rect(s,1,4,99,99,-308);s.writeInt(1<<24);s.write(new byte[16]);
        s.writeInt(1);rect(s,0,0,4,4,-223);
        s.writeInt(1);rect(s,0,0,3,1,-308);s.writeInt(1<<24);s.write(new byte[16]);
        s.writeInt(1);rect(s,0,0,3,1,0);s.write(new byte[]{1,2,3,4,5,6});
        Rfb r=new Rfb(new ByteArrayInputStream(data.toByteArray()),sent);r.fps=1000;
        int[] frame={0};
        try{
            r.run((w,h,pixels)->{
                frame[0]++;
                if(frame[0]==1)check(w==2&&h==2&&pixels[7]==8);
                if(frame[0]==2)check(pixels[3]==4&&pixels[6]==9&&pixels[7]==10);
                if(frame[0]==3){
                    check(w==3&&h==1&&pixels.length==6&&pixels[5]==6);
                    try{r.resize(800,896);r.pointer(999,-9,true);r.pointer(0,0,false);}catch(IOException e){throw new UncheckedIOException(e);}
                    Thread.currentThread().interrupt();
                }
            });
        }catch(InterruptedException e){Thread.interrupted();}
        check(frame[0]==3);
        byte[] response=sent.toByteArray();
        check(Arrays.equals(Arrays.copyOfRange(response,response.length-36,response.length-12),
                new byte[]{(byte)251,0,3,32,3,(byte)128,1,0,0,0,0,0,0,0,0,0,3,32,3,(byte)128,0,0,0,0}));
        check(Arrays.equals(Arrays.copyOfRange(response,response.length-12,response.length),
                new byte[]{5,1,0,2,0,0,5,0,0,0,0,0}));
        System.out.println("RFB incremental updates, resize, pointer down, bounds and release OK");
    }
}
