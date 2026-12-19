package dev.wintr.suite;

import android.content.SharedPreferences;
import android.util.JsonReader;
import android.util.JsonToken;
import android.util.JsonWriter;
import java.io.*;
import java.util.*;
import java.text.SimpleDateFormat;

/** Single-device snapshots. Import is additive and never trusts record IDs from a file. */
final class NotebookBackup {
    static final int LIMIT=5000, MAX_TEXT=12000, MAX_BYTES=16*1024*1024;
    static final class Entry {
        String body="", origin="";
        long time;
        boolean pinned;
        String signature(){return origin+"\n"+body;}
    }
    static List<Entry> snapshot(Map<String,?> p){
        List<Entry> entries=new ArrayList<>();
        for(String key:p.keySet()){
            if(!key.startsWith("text/"))continue;
            String id=key.substring(5);
            Entry item=new Entry();
            item.body=(String)p.get(key);
            Object source=p.get("origin/"+id), time=p.get("time/"+id);
            if(source!=null)item.origin=(String)source;
            if(time!=null)item.time=(Long)time;
            item.pinned=Boolean.TRUE.equals(p.get("star/"+id));
            entries.add(item);
        }
        entries.sort(Comparator.comparing((Entry e)->!e.pinned).thenComparing(e->-e.time));
        return entries;
    }
    static void export(List<Entry> notes,Writer out,boolean markdown)throws IOException{
        if(markdown){
            SimpleDateFormat fmt=new SimpleDateFormat("dd.MM.yyyy HH:mm",Locale.ROOT);
            out.write("# Wintr One · Блокнот\n\n");
            for(Entry item:notes){
                out.write("## "+(item.pinned?"★ ":"")+Notebook.source(item.origin)+" · "+fmt.format(new Date(item.time))+"\n\n");
                out.write(item.body+"\n\n");
            }
        }else{
            if(notes.size()>LIMIT)throw new IOException("Too many notes");
            JsonWriter json=new JsonWriter(out);
            json.beginObject().name("wintrNotes").value(1).name("entries").beginArray();
            for(Entry item:notes){
                json.beginObject().name("text").value(item.body).name("source").value(item.origin)
                    .name("pinned").value(item.pinned).name("time").value(item.time).endObject();
            }
            json.endArray().endObject();json.flush();
        }
    }
    static List<Entry> read(InputStream input)throws IOException{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        byte[] buffer=new byte[8192];
        for(int n;(n=input.read(buffer))!=-1;){
            if(bytes.size()+n>MAX_BYTES)throw new IOException("Too large");
            bytes.write(buffer,0,n);
        }
        List<Entry> entries=new ArrayList<>();
        try(JsonReader json=new JsonReader(new StringReader(bytes.toString("UTF-8")))){
            json.beginObject();
            if(!json.nextName().equals("wintrNotes")||json.nextInt()!=1||!json.nextName().equals("entries"))
                throw new IOException("Unsupported file");
            json.beginArray();
            while(json.hasNext()){
                if(entries.size()>=LIMIT)throw new IOException("Too many notes");
                json.beginObject();Entry item=new Entry();
                while(json.hasNext()){
                    switch(json.nextName()){
                        case "text":item.body=json.nextString().trim();break;
                        case "source":item.origin=json.nextString();break;
                        case "time":item.time=json.nextLong();break;
                        case "pinned":item.pinned=json.nextBoolean();break;
                        default:throw new IOException("Invalid field");
                    }
                }
                json.endObject();
                if(item.body.isEmpty()||item.body.length()>MAX_TEXT||item.origin.length()>300||
                    item.origin.contains("\n")||item.time<0||item.time>253402300799999L)
                    throw new IOException("Invalid entry");
                entries.add(item);
            }
            json.endArray();json.endObject();
            if(json.peek()!=JsonToken.END_DOCUMENT)throw new IOException("Extra content");
        }
        return entries;
    }
    static int merge(SharedPreferences dest,List<Entry> items){
        Set<String> seen=new HashSet<>();
        for(Entry existing:snapshot(dest.getAll()))seen.add(existing.signature());
        SharedPreferences.Editor changes=dest.edit();int count=0;
        for(Entry item:items){
            if(!seen.add(item.signature()))continue;
            String id=UUID.randomUUID().toString();
            changes.putString("text/"+id,item.body).putString("origin/"+id,item.origin)
                .putBoolean("star/"+id,item.pinned).putLong("time/"+id,item.time);
            count++;
        }
        if(count>0)changes.apply();
        return count;
    }
}
