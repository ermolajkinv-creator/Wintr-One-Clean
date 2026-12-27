package dev.terra.emu;
import java.io.*;
import java.util.Arrays;
import java.nio.charset.StandardCharsets;

/** Private UNIX socket. Raw RGB565 rectangles, back pressure, no TCP listener. */
public final class Rfb {
    public interface Display {
        void frame(int width,int height,byte[] pixels);
    }
    private final DataInputStream in;
    private final DataOutputStream out;
    private volatile int w,h;
    private volatile boolean ready;
    private byte[] pixels;
    public volatile int fps=30;
    public Rfb(InputStream rx,OutputStream tx){
        in=new DataInputStream(new BufferedInputStream(rx,65536));out=new DataOutputStream(new BufferedOutputStream(tx,1024));
    }
    private static void require(boolean ok)throws IOException{if(!ok)throw new IOException("Некорректный ответ экрана QEMU");}
    private void size(int x,int y)throws IOException{
        require(x>0&&y>0&&x<=4096&&y<=4096&&(long)x*y<=9000000L);
        w=x;h=y;pixels=new byte[w*h*2];
    }
    private void skip(int n)throws IOException{require(n>=0&&n<=1048576);while(n>0){int k=in.skipBytes(n);if(k==0){in.readByte();k=1;}n-=k;}}
    private void handshake()throws IOException{
        byte[] ver=new byte[12];in.readFully(ver);
        require(Arrays.equals(ver,"RFB 003.008\n".getBytes(StandardCharsets.US_ASCII)));out.write(ver);out.flush();
        int n=in.readUnsignedByte();boolean none=false;
        while(n-->0)if(in.readUnsignedByte()==1)none=true;
        require(none);out.writeByte(1);out.flush();require(in.readInt()==0);out.writeByte(1);out.flush();
        size(in.readUnsignedShort(),in.readUnsignedShort());skip(16);skip(in.readInt());
        out.write(new byte[]{0,0,0,0,16,16,0,1,0,31,0,63,0,31,11,5,0,0,0,0});
        out.writeInt(0x02000003);out.writeInt(0);out.writeInt(-223);out.writeInt(-308);
        ready=true;
    }
    private synchronized void request(boolean delta)throws IOException{
        out.writeShort(0x300+(delta?1:0));out.writeInt(0);out.writeShort(w);out.writeShort(h);out.flush();
    }
    // ExtendedDesktopSize. The server may just forward the request to virtio-gpu.
    // Change the frame buffer only after the actual guest mode has changed.
    public synchronized void resize(int width,int height)throws IOException{
        if(!ready||width<640||height<480||width>2560||height>2560)return;
        out.writeShort(251<<8);out.writeShort(width);out.writeShort(height);
        out.writeShort(1<<8);out.writeLong(0);out.writeShort(width);out.writeShort(height);
        out.writeInt(0);out.flush();
    }
    public synchronized void key(int keysym,boolean down)throws IOException{
        if(!ready)return;
        out.writeInt(down?0x04010000:0x04000000);out.writeInt(keysym);out.flush();
    }
    public synchronized void pointer(int x,int y,boolean press)throws IOException{
        if(!ready)return;
        out.writeShort(press?0x501:0x500);
        out.writeShort(Math.max(0,Math.min(w-1,x)));out.writeShort(Math.max(0,Math.min(h-1,y)));out.flush();
    }
    public void run(Display display)throws IOException,InterruptedException{
        handshake();request(false);long previous=0;
        while(!Thread.currentThread().isInterrupted()){
            int msg=in.readUnsignedByte();
            if(msg==2)continue;
            if(msg==3){skip(3);skip(in.readInt());continue;}
            require(msg==0);in.readByte();int count=in.readUnsignedShort();
            boolean resized=false,dirty=false;
            for(int i=0;i<count;i++){
                int x=in.readUnsignedShort(),y=in.readUnsignedShort(),a=in.readUnsignedShort(),b=in.readUnsignedShort(),enc=in.readInt();
                if(enc==-308){
                    int screens=in.readUnsignedByte();skip(3+16*screens);
                    if(y==0&&(w!=a||h!=b)){size(a,b);resized=true;dirty=false;}
                    continue;
                }
                if(enc==-223){size(a,b);resized=true;dirty=false;continue;}
                require(enc==0&&x+a<=w&&y+b<=h);
                if(a==w)in.readFully(pixels,y*w*2,a*b*2);
                else for(int j=y;j<y+b;j++)in.readFully(pixels,(j*w+x)*2,a*2);
                dirty=true;
            }
            if(!dirty&&!resized&&count>0)continue;
            if(dirty)display.frame(w,h,pixels);
            if(Thread.currentThread().isInterrupted())return;
            long now=System.nanoTime(),wait=1000000000L/Math.max(1,fps)-(now-previous);
            if(wait>1000000)Thread.sleep(wait/1000000);
            previous=System.nanoTime();request(!resized);
        }
    }
}
