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
    final ImageTransfer reader;
    private final File library,archive;
    private final Status status;
    public HarmonyInstaller(File library,Status status){
        this.library=library;this.status=status;
        archive=new File(library,PART);
        reader=new ImageTransfer(OpenHarmony.URL,BYTES,archive,status);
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
            if(local==null)reader.download();
            else{
                boolean ok=false;
                try{
                    reader.transfer(local,0,BYTES,"Копирование архива");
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
