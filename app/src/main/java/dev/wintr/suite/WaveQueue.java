package dev.wintr.suite;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** The queue stores document identifiers, never local filesystem paths. */
final class WaveQueue {
    static final int ALL=0, ONE=1, MIX=2, MAX=128;
    static final String[] MODES={"По кругу","Один трек","Вперемешку"};

    static final class Track {
        final String id, title, caption;
        Track(String id,String title,String caption){
            this.id=id;this.title=title;this.caption=caption;
        }
        boolean imported(){return id.startsWith("content://");}
    }

    final List<Track> tracks=new ArrayList<>();
    WaveQueue(){
        tracks.add(new Track("polar","Полярная ночь","Эмбиент  •  Стеклянные клавиши и ветер"));
        tracks.add(new Track("rain","Дождь за окном","Атмосфера  •  Капли на стекле"));
        tracks.add(new Track("station","Последний поезд","Электроника  •  Ночная станция"));
    }
    int index(String id){
        for(int i=0;i<tracks.size();i++)if(tracks.get(i).id.equals(id))return i;
        return -1;
    }
    boolean add(String id,String title){
        if(!id.startsWith("content://")||index(id)>=0||tracks.size()>=MAX+3)return false;
        String t=title.replaceAll("[\\p{Cntrl}]"," ").trim().replaceFirst("(?i)\\.(wav|mp3|flac|ogg|m4a|opus|aac)$","");
        if(t.isEmpty())t="Аудио "+(tracks.size()-2);
        tracks.add(new Track(id,t.substring(0,Math.min(180,t.length())),"Из файлов"));
        return true;
    }
    Track get(String id){return tracks.get(Math.max(0,index(id)));}
    Track next(String id,int direction,int mode,boolean automatic,Random random){
        int i=Math.max(0,index(id)), n=tracks.size();
        if(mode==ONE&&automatic)return tracks.get(i);
        int delta=(mode==MIX && direction>0 && n>1)?1+random.nextInt(n-1):direction;
        return tracks.get(Math.floorMod(i+delta,n));
    }
    static String clock(long millis){
        long sec=Math.max(0,millis)/1000;
        return String.format(Locale.ROOT,"%d:%02d",sec/60,sec%60);
    }
}
