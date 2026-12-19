package dev.wintr.suite;

import android.content.Context;
import android.content.SharedPreferences;
import static dev.wintr.suite.WaveQueue.Track;

final class WaveLibrary {
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("one.wave",0);}
    static WaveQueue read(Context c){
        SharedPreferences p=prefs(c);
        WaveQueue q=new WaveQueue();
        int n=Math.min(WaveQueue.MAX,p.getInt("count",0));
        for(int i=0;i<n;i++)q.add(p.getString("uri"+i,""),p.getString("title"+i,""));
        return q;
    }
    static void save(Context c,WaveQueue q){
        SharedPreferences p=prefs(c);
        SharedPreferences.Editor e=p.edit();
        int n=0;
        for(Track t:q.tracks)if(t.imported()){
            e.putString("uri"+n,t.id).putString("title"+n,t.title);n++;
        }
        for(int i=n;i<p.getInt("count",0);i++)e.remove("uri"+i).remove("title"+i);
        e.putInt("count",n).apply();
    }
    static Track selected(Context c,WaveQueue q){return q.get(prefs(c).getString("selected","polar"));}
    static int mode(Context c){return Math.floorMod(prefs(c).getInt("mode",0),WaveQueue.MODES.length);}
}
