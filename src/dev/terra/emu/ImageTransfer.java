package dev.terra.emu;
import java.io.*;
import java.net.*;
import java.util.Locale;
import static dev.terra.emu.OpenHarmony.*;

/** HTTPS range reader for pinned images. Never mix a Google URL and GitHub redirects. */
final class ImageTransfer {
    private static final long BLOCK=32L<<20;
    private final String url,source;
    private final int origin;
    private final File archive;
    private final Status status;
    private final long expected;
    ImageTransfer(String url,long bytes,File archive,Status status){
        this.url=url;expected=bytes;this.archive=archive;this.status=status;
        origin=provider(URI.create(url).getHost());
        source=origin==1?"Загрузка с сервера Google":origin==2?"Загрузка с SourceForge":
            origin==3?"Загрузка с Internet Archive":"Загрузка с GitHub";
    }
    private static int provider(String host){
        host=host.toLowerCase(Locale.ROOT);
        if(host.equals("dl.google.com"))return 1;
        if(host.equals("downloads.sourceforge.net")||host.endsWith(".dl.sourceforge.net"))return 2;
        if(host.equals("archive.org")||host.endsWith(".archive.org"))return 3;
        if(host.equals("github.com")||host.equals("release-assets.githubusercontent.com")||
            host.equals("objects.githubusercontent.com")||host.equals("github-releases.githubusercontent.com"))return 4;
        return 0;
    }
    static boolean allowed(URL url){
        String host=url.getHost().toLowerCase(Locale.ROOT);
        return "https".equals(url.getProtocol())&&url.getUserInfo()==null&&
            (url.getPort()==-1||url.getPort()==443)&&
            provider(host)!=0;
    }
    private HttpURLConnection connect(long offset,long end)throws IOException{
        URL address=new URL(url);
        for(int i=0;i<5;i++){
            active();
            if(!allowed(address)||origin!=provider(address.getHost()))throw new IOException("Недопустимый адрес загрузки");
            HttpURLConnection c=(HttpURLConnection)address.openConnection();
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(15000);c.setReadTimeout(60000);
            c.setUseCaches(false);
            c.setRequestProperty("Accept-Encoding","identity");
            c.setRequestProperty("User-Agent","TerraEmu/0.5");
            c.setRequestProperty("Range","bytes="+offset+"-"+end);
            try{
                int code=c.getResponseCode();
                if(code==200||code==206)return c;
                String to=c.getHeaderField("Location");
                if(code<300||code>=400||to==null)throw new IOException("Сервер вернул HTTP "+code);
                address=new URL(address,to);
            }catch(IOException ex){c.disconnect();throw ex;}
            c.disconnect();
        }
        throw new IOException("Слишком много перенаправлений");
    }
    void validateRange(long from,long end,String header)throws IOException{
        if(!("bytes "+from+"-"+end+"/"+expected).equals(header))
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
                status.update(label,start+n,expected);
            }
            out.getFD().sync();
        }
    }
    void download()throws IOException{
        if(archive.length()>expected&&!archive.delete())throw new IOException("Не удалось очистить загрузку");
        int retries=0;
        while(archive.length()<expected){
            active();
            long start=archive.length(),end=Math.min(start+BLOCK,expected)-1;
            status.update(retries==0?source:"Повтор подключения",start,expected);
            try{
                HttpURLConnection c=connect(start,end);
                try{
                    boolean range=c.getResponseCode()==206;
                    if(range)validateRange(start,end,c.getHeaderField("Content-Range"));
                    long bytes=range?end-start+1:expected;
                    long size=c.getContentLengthLong();
                    if(size>=0&&size!=bytes)throw new IOException("Неверный размер ответа");
                    try(InputStream in=c.getInputStream()){
                        transfer(in,range?start:0,bytes,source);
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
}
