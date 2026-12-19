package dev.wintr.suite;

import android.content.SharedPreferences;
import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.lang.reflect.Proxy;

/** Exercise the real Android JsonReader/Writer with an in-memory preference map. */
public final class BackupTest {
    private static int passed;
    private static void check(boolean yes) {
        if(!yes)throw new AssertionError("case "+(passed+1));
        passed++;
    }
    private static List<NotebookBackup.Entry> parse(String json)throws IOException {
        return NotebookBackup.read(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)));
    }
    private static void reject(String json){
        try{parse(json);throw new AssertionError("accepted invalid file");}
        catch(IOException|RuntimeException expected){passed++;}
    }
    public static void main(String[] args)throws Exception {
        Map<String,Object> p=new HashMap<>();
        ClassLoader loader=BackupTest.class.getClassLoader();
        SharedPreferences.Editor changes=(SharedPreferences.Editor)Proxy.newProxyInstance(loader,
            new Class[]{SharedPreferences.Editor.class},(proxy,method,values)->{
                if(method.getName().startsWith("put")){p.put((String)values[0],values[1]);return proxy;}
                if(!method.getName().equals("apply"))throw new AssertionError(method.getName());
                return null;
            });
        SharedPreferences dest=(SharedPreferences)Proxy.newProxyInstance(loader,new Class[]{SharedPreferences.class},
            (obj,method,values)->method.getName().equals("getAll")?p:changes);
        String note="Лёд и звёзды — ♟\n«Привет» \"🌒\"";
        p.put("text/old",note);
        p.put("time/old",1710501234000L);
        p.put("star/old",true);
        p.put("origin/old","chess");
        p.put("text/b","Пример");
        p.put("time/b",1710512134000L);
        List<NotebookBackup.Entry> initial=NotebookBackup.snapshot(p);
        check(initial.size()==2);
        check(initial.get(0).pinned);
        StringWriter writer=new StringWriter();
        NotebookBackup.export(initial,writer,false);
        List<NotebookBackup.Entry> data=parse(writer.toString());
        check(data.get(0).body.equals(note));
        check(data.get(0).time==1710501234000L);
        check(data.get(0).origin.equals("chess"));
        check(data.get(0).pinned);
        p.clear();
        p.put("text/survives","Это старая запись");
        check(NotebookBackup.merge(dest,data)==2);
        check(NotebookBackup.merge(dest,data)==0);
        check(NotebookBackup.snapshot(p).size()==3);
        check("Это старая запись".equals(p.get("text/survives")));
        writer=new StringWriter();
        NotebookBackup.export(data,writer,true);
        check(writer.toString().contains(note));
        check(writer.toString().contains("★"));
        reject("bad JSON");
        reject("{\"wintrNotes\":1,\"entries\":[");
        reject("{\"wintrNotes\":1,\"entries\":[{\"text\":\"  \"}]}");
        reject("{\"wintrNotes\":1,\"entries\":[{\"text\":\"x\",\"time\":-1}]}");
        reject("{\"wintrNotes\":2,\"entries\":[]}");
        check(NotebookBackup.snapshot(p).size()==3);
        System.out.println("PASS: "+passed+" Android backup checks");
    }
}
