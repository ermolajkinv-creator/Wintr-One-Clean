package dev.terra.emu;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import static dev.terra.emu.OpenHarmony.*;

/** Resumable download into private storage. Installation publishes a machine only at the end. */
public final class HarmonyInstaller {
    static final String DIR="openharmony-phone";
    static final String PART=".oh-"+VERSION+".part";
    static final long RESERVE=3L<<30;
    private static final AtomicBoolean BUSY=new AtomicBoolean();
    private static final long BLOCK=32L<<20;
    private final File library,archive;
    private final Status status;
    public HarmonyInstaller(File library,Status status){
        this.library=library;this.status=status;archive=new File(library,PART);
    }
    public static long cached(File library){
        long n=new File(library,PART).length();
        return n>BYTES?0:n;
    }
    public static boolean discard(File library){
        if(!BUSY.compareAndSet(false,true))return false;
        try{
            clean(new File(library,".oh-staging"));
            File f=new File(library,PART);
            return !f.exists()||f.delete();
        }catch(IOException e){return false;}
        finally{BUSY.set(false);}
    }
    static boolean allowed(URL url){
        String host=url.getHost().toLowerCase(Locale.ROOT);
        return "https".equals(url.getProtocol())&&url.getUserInfo()==null&&
            (url.getPort()==-1||url.getPort()==443)&&
            (host.equals("github.com")||host.equals("release-assets.githubusercontent.com")||
            host.equals("objects.githubusercontent.com")||host.equals("github-releases.githubusercontent.com"));
    }
    static HttpURLConnection connect(long offset,long end)throws IOException{
        URL address=new URL(OpenHarmony.URL);
        for(int i=0;i<5;i++){
            active();
            if(!allowed(address))throw new IOException("Недопустимый адрес загрузки");
            HttpURLConnection c=(HttpURLConnection)address.openConnection();
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(15000);c.setReadTimeout(25000);
            c.setUseCaches(false);
            c.setRequestProperty("Accept-Encoding","identity");
            c.setRequestProperty("User-Agent","TerraEmu/0.3");
            c.setRequestProperty("Range","bytes="+offset+"-"+end);
            try{
                int code=c.getResponseCode();
                if(code==200||code==206)return c;
                String to=c.getHeaderField("Location");
                if(code<300||code>=400||to==null)throw new IOException("GitHub вернул HTTP "+code);
                address=new URL(address,to);
            }catch(IOException ex){c.disconnect();throw ex;}
            c.disconnect();
        }
        throw new IOException("Слишком много перенаправлений");
    }
    static void validateRange(long from,long end,String header)throws IOException{
        if(!("bytes "+from+"-"+end+"/"+BYTES).equals(header))
            throw new IOException("Сервер прислал другой фрагмент");
    }
    void transfer(InputStream in,long start,long count,String label)throws IOException{
        byte[] b=new byte[131072];
        try(RandomAccessFile out=new RandomAccessFile(archive,"rw")){
            if(start==0)out.setLength(0);
            if(out.length()!=start)throw new IOException("Изменился размер архива");
            out.seek(start);
            long n=0;
            while(n<count){
                active();
                int k=in.read(b,0,(int)Math.min(count-n,b.length));
                if(k<1)throw new EOFException("Загрузка прервалась");
                out.write(b,0,k);n+=k;
                status.update(label,start+n,BYTES);
            }
            out.getFD().sync();
        }
    }
    private void download()throws IOException{
        if(archive.length()>BYTES&&!archive.delete())throw new IOException("Не удалось очистить загрузку");
        int retries=0;
        while(archive.length()<BYTES){
            active();
            long start=archive.length(),end=Math.min(start+BLOCK,BYTES)-1;
            status.update(retries==0?"Загрузка с GitHub":"Повтор подключения",start,BYTES);
            try{
                HttpURLConnection c=connect(start,end);
                try{
                    boolean range=c.getResponseCode()==206;
                    if(range)validateRange(start,end,c.getHeaderField("Content-Range"));
                    long bytes=range?end-start+1:BYTES;
                    long size=c.getContentLengthLong();
                    if(size>=0&&size!=bytes)throw new IOException("Неверный размер ответа");
                    try(InputStream in=c.getInputStream()){
                        transfer(in,range?start:0,bytes,"Загрузка с GitHub");
                    }
                    retries=0;
                }finally{c.disconnect();}
            }catch(IOException ex){
                active();
                if(++retries>3)throw new IOException("Не удалось скачать сборку. Проверь интернет или выбери файл. Полученные данные сохранены для продолжения.",ex);
                try{Thread.sleep(1000L*retries);}
                catch(InterruptedException e){Thread.currentThread().interrupt();active();}
            }
        }
    }
    static void clean(File staging)throws IOException{
        if(!staging.exists())return;
        File[] files=staging.listFiles();
        if(files==null)throw new IOException("Не открылась временная папка");
        for(File f:files)if(!f.delete())throw new IOException("Не удалось очистить временные файлы");
        if(!staging.delete())throw new IOException("Не удалось закрыть установку");
    }
    public Machine install(InputStream local,long total,long available,int cpus)throws IOException{
        if(!BUSY.compareAndSet(false,true))throw new IOException("Установка уже идёт. Дождись её завершения.");
        try{
            active();
            File target=new File(library,DIR),staging=new File(library,".oh-staging");
            if(target.exists()){
                Machine old=Machine.load(target);
                if(old.kind!=Machine.Kind.OH64)throw new IOException("Папка занята другой машиной");
                checkFiles(target);
                return old;
            }
            clean(staging);
            space(library,RESERVE+BYTES-(local==null?cached(library):0));
            if(local==null)download();
            else{
                boolean ok=false;
                try{
                    transfer(local,0,BYTES,"Копирование архива");
                    if(local.read()!=-1)throw new IOException("Нужен оригинальный архив "+ROOT+".tar.gz");
                    ok=true;
                }finally{if(!ok)archive.delete();}
            }
            active();
            if(!verified(archive,status)){
                archive.delete();
                throw new IOException("SHA-256 не совпадает. Архив отклонён. Повтори загрузку.");
            }
            if(!staging.mkdir())throw new IOException("Не удалось подготовить папку");
            try{
                try(InputStream in=new FileInputStream(archive)){unpack(in,staging,status);}
                checkFiles(staging);
                Machine vm=new Machine(staging,Machine.Kind.OH64,"OpenHarmony Phone");
                tune(vm,total,available,cpus);vm.save();active();
                if(!staging.renameTo(target))throw new IOException("Не удалось сохранить машину");
            }finally{clean(staging);}
            archive.delete();
            return Machine.load(target);
        }finally{BUSY.set(false);}
    }
}
