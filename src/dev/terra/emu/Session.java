package dev.terra.emu;
import android.content.Context;
import android.net.LocalSocket;
import android.net.LocalSocketAddress;
import android.system.Os;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.nio.charset.StandardCharsets;

final class Session {
    interface Listener extends Rfb.Display {
        void state(String label);
        void log(String text);
        void done(String reason);
    }
    private final Context app;
    final Machine vm;
    private final Listener cb;
    private final StringBuilder last=new StringBuilder();
    private final ExecutorService input=Executors.newSingleThreadExecutor();
    private final File fw;
    private volatile Process process;
    private volatile LocalSocket control,screen,touchSocket;
    private volatile OutputStream touchOut;
    private volatile Rfb rfb;
    private volatile boolean stopping,connected;
    private volatile boolean paused,background;
    private volatile int epoch;
    private volatile String mode;
    private int px,py;
    private boolean moveQueued;
    Session(Context context,Machine vm,Listener listener){
        app=context.getApplicationContext();this.vm=vm;cb=listener;
        fw=new File(app.getFilesDir(),"fw-1");
    }
    static boolean hasKvm(){
        File k=new File("/dev/kvm");return k.canRead()&&k.canWrite();
    }
    private void asset(String key,File dst)throws IOException{
        if(dst.isFile())return;
        File tmp=new File(dst.getParentFile(),dst.getName()+".part");
        try(InputStream s=app.getAssets().open("fw/"+key);OutputStream out=new FileOutputStream(tmp)){
            byte[] buf=new byte[131072];int n;
            while((n=s.read(buf))!=-1)out.write(buf,0,n);
        }
        if(!tmp.renameTo(dst))throw new IOException("Ошибка распаковки "+key);
    }
    private void prepare()throws IOException {
        new File(fw,"keymaps").mkdirs();
        asset("keymaps/en-us",new File(fw,"keymaps/en-us"));
        if(vm.kind==Machine.Kind.ANDROID){
            AndroidGuest guest=vm.androidGuest();
            guest.check(vm.root);
            if(guest.pc())pcFirmware();
            else if(guest.desktop())asset("edk2-aarch64-code.fd",new File(fw,"edk2-aarch64-code.fd"));
        }else if(vm.kind==Machine.Kind.OH64){
            OpenHarmony.checkFiles(vm.root);
        }else if(vm.kind==Machine.Kind.SDK64){
            if(!vm.file("cache.img").isFile()){
                try(InputStream in=app.getAssets().open("fw/cache.ext4.gz")){
                    ArmAndroid.prepareCache(vm,in);
                }
            }
        }else if(vm.kind==Machine.Kind.ARM)asset("edk2-aarch64-code.fd",new File(fw,"edk2-aarch64-code.fd"));
        else if(vm.kind!=Machine.Kind.OH)pcFirmware();
        if(vm.kind==Machine.Kind.DEMO)asset("check.img",vm.file("check.img"));
    }
    private void pcFirmware()throws IOException{
            for(String key:new String[]{"bios-256k.bin","bios.bin","vgabios-stdvga.bin","vgabios-virtio.bin","vgabios.bin","kvmvapic.bin","linuxboot.bin","linuxboot_dma.bin"})
                asset(key,new File(fw,key));
    }
    private synchronized void log(String s){
        last.append(s);
        if(last.length()>16384)last.delete(0,last.length()-16384);
        cb.log(s);
    }
    private synchronized String lastMessage(){
        String s=last.toString().trim();return s.substring(Math.max(0,s.length()-720));
    }
    private LocalSocket connect(String name,int run)throws IOException,InterruptedException{
        for(int i=0;i<300&&run==epoch&&!stopping;i++){
            LocalSocket s=new LocalSocket();
            try{
                s.connect(new LocalSocketAddress(vm.file(name).getAbsolutePath(), LocalSocketAddress.Namespace.FILESYSTEM));
                return s;
            }catch(IOException e){close(s);Thread.sleep(100);}
        }
        throw new IOException("Нет соединения с "+name);
    }
    private static void close(LocalSocket s){if(s!=null)try{s.close();}catch(IOException ignored){}}
    private void connectDisplay(int run){
        try{
            LocalSocket s=connect("display",run);
            if(run!=epoch||stopping){close(s);return;}
            screen=s;Rfb r=new Rfb(s.getInputStream(),s.getOutputStream());
            rfb=r;r.fps=vm.androidDisplay()?60:30;r.run(cb);
        }catch(Exception e){if(!stopping&&run==epoch){log("\nЭкран • "+e+"\n");cb.state("Экран отключён · см. журнал");}}
    }
    private void monitor(int run,Process p){
        try{
            LocalSocket s=connect("control",run);
            if(run!=epoch||stopping){close(s);return;}
            control=s;connected=true;applyPause();
            byte[] data=new byte[1024];
            while(run==epoch&&s.getInputStream().read(data)!=-1){ /* drain HMP replies */ }
        }catch(Exception e){if(!stopping&&run==epoch){log("\nМонитор • "+e+"\n");p.destroy();}}
    }
    private void connectTouch(int run){
        try{
            LocalSocket s=connect("touch",run);
            if(run!=epoch||stopping){close(s);return;}
            touchSocket=s;
            BufferedReader replies=new BufferedReader(new InputStreamReader(s.getInputStream(),StandardCharsets.UTF_8));
            String hello=replies.readLine();
            if(hello==null||!hello.contains("\"QMP\""))throw new IOException("Нет ответа QMP");
            OutputStream out=s.getOutputStream();
            out.write("{\"execute\":\"qmp_capabilities\"}\n".getBytes(StandardCharsets.US_ASCII));
            String reply;
            boolean enabled=false,warned=false;
            while(run==epoch&&(reply=replies.readLine())!=null){
                if(reply.contains("\"error\"")){
                    if(!enabled)throw new IOException("QMP отказал в подключении");
                    if(!warned){log("\nСенсорный ввод: "+reply+"\n");warned=true;}
                }else if(!enabled&&reply.contains("\"return\"")&&run==epoch){
                    enabled=true;touchOut=out;
                }
            }
        }catch(Exception e){if(!stopping&&run==epoch){
            log("\nСенсорный ввод: "+e+"\n");cb.state("Нет связи с сенсором · выбери USB");
        }}finally{if(run==epoch)touchOut=null;}
    }
    private int execute(boolean accel)throws Exception{
        connected=false;
        vm.file("touch").delete();vm.file("control").delete();vm.file("display").delete();
        final int run=++epoch;
        String lib=app.getApplicationInfo().nativeLibraryDir;
        List<String> args=vm.command(lib,fw.getPath(),accel);
        args.add(0,Integer.toString(android.os.Process.myPid()));args.add(0,lib+"/libguard.so");
        ProcessBuilder pb=new ProcessBuilder(args).directory(vm.root).redirectErrorStream(true);
        pb.environment().clear();pb.environment().put("HOME",vm.root.getAbsolutePath());pb.environment().put("TMPDIR",app.getCacheDir().getAbsolutePath());
        pb.environment().put("LANG","C");pb.environment().put("PATH","/system/bin");
        if(stopping)return 0;
        Process p=pb.start();process=p;
        if(stopping)p.destroy();
        mode=accel?"KVM":"TCG";
        new Thread(()->monitor(run,p),"vm-monitor").start();
        if(vm.androidDisplay()&&vm.multiTouch)new Thread(()->connectTouch(run),"vm-touch").start();
        if(!vm.isConsole())new Thread(()->connectDisplay(run),"vm-display").start();
        try(Reader pipe=new InputStreamReader(p.getInputStream(),StandardCharsets.UTF_8)){
            char[] chars=new char[4096];int n;
            while((n=pipe.read(chars))!=-1)log(new String(chars,0,n));
        } finally{
            if(p.isAlive()&&stopping)p.destroy();
        }
        int exit=p.waitFor();epoch++;
        touchOut=null;close(touchSocket);close(control);close(screen);control=screen=null;rfb=null;process=null;
        return exit;
    }
    void start(){
        new Thread(()->{
            String reason="";
            try{
                prepare();
                boolean kvm=vm.isArm64()&&vm.accelerate&&hasKvm();
                int code=execute(kvm);
                String failure=lastMessage().toLowerCase(Locale.ROOT);
                if(kvm&&!stopping&&code!=0&&!connected&&(failure.contains("kvm")||failure.contains("gic"))){
                    log("\nKVM недоступен. Переключение на TCG.\n");code=execute(false);
                }
                if(!stopping&&code!=0)reason="QEMU завершился с кодом "+code+"\n"+lastMessage();
            }catch(Exception e){if(!stopping)reason=e.getMessage()==null?e.toString():e.getMessage();}
            finally{
                stopping=true;epoch++;Process p=process;if(p!=null&&p.isAlive())p.destroyForcibly();
                touchOut=null;close(touchSocket);close(control);close(screen);input.shutdownNow();cb.done(reason);
            }
        },"vm-host").start();
    }
    private interface IO {void run()throws IOException;}
    private void submit(IO task){
        if(!input.isShutdown())try{input.execute(()->{try{task.run();}catch(IOException e){if(!stopping)log("\n"+e.getMessage());}});}catch(RejectedExecutionException ignored){}
    }
    void command(String cmd){
        submit(()->{LocalSocket c=control;if(c!=null)c.getOutputStream().write((cmd+"\n").getBytes(StandardCharsets.US_ASCII));});
    }
    private void applyPause(){
        if(control==null||stopping)return;
        boolean halt=paused||background;command(halt?"stop":"cont");
        cb.state(halt?"Пауза":mode+"  ·  "+vm.cores+" vCPU  ·  "+vm.memory+" МБ");
    }
    boolean pause(){paused=!paused;applyPause();return paused;}
    void background(boolean on){background=on;applyPause();}
    void text(String line){
        submit(()->{
            Process p=process;if(p!=null){OutputStream s=p.getOutputStream();s.write((line+"\n").getBytes(StandardCharsets.UTF_8));s.flush();}
        });
    }
    void key(int code){
        submit(()->{Rfb r=rfb;if(r!=null){r.key(code,true);r.key(code,false);}});
    }
    void resize(int w,int h){
        submit(()->{Rfb r=rfb;if(r!=null)r.resize(w,h);});
    }
    private static final class Motion { String command; }
    private Motion move;
    // Keep a single pending motion per gesture segment. Boundaries (up, down, cancel)
    // are never dropped and a later gesture cannot overwrite an earlier move.
    synchronized void contacts(String packet,boolean moving){
        if(packet==null||stopping||paused||background)return;
        OutputStream out=touchOut;if(out==null)return;
        if(moving&&move!=null){move.command=packet;return;}
        Motion m=new Motion();m.command=packet;move=moving?m:null;
        submit(()->{
            String cmd;
            synchronized(Session.this){if(move==m)move=null;cmd=m.command;}
            if(out==touchOut)out.write(cmd.getBytes(StandardCharsets.US_ASCII));
        });
    }
    synchronized void touch(int x,int y,int action){
        if(action==2){
            px=x;py=y;if(moveQueued)return;moveQueued=true;
            submit(()->{
                int a,b;
                synchronized(Session.this){moveQueued=false;a=px;b=py;}
                Rfb r=rfb;if(r!=null)r.pointer(a,b,true);
            });
        }else submit(()->{Rfb r=rfb;if(r!=null)r.pointer(x,y,action==0);});
    }
    void stop(){
        if(stopping)return;
        stopping=true;cb.state("Остановка…");command("quit");
        new Thread(()->{
            try{Thread.sleep(2200);Process p=process;if(p!=null&&p.isAlive())p.destroy();
                Thread.sleep(1000);if(p!=null&&p.isAlive())p.destroyForcibly();}
            catch(InterruptedException ignored){}
        },"vm-stop").start();
    }
}
