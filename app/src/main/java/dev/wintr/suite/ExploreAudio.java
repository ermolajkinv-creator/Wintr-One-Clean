package dev.wintr.suite;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import org.json.JSONArray;
import java.util.Map;
import static dev.wintr.suite.WaveLibrary.*;

/** Connect the travel panel to the same media session as the catalog and player. */
public final class ExploreAudio {
    public interface Listener {
        void update(JSONArray titles,int index,boolean playing);
    }
    private final Context app;
    private final Listener listener;
    private final Runnable changed=this::state;

    public ExploreAudio(Context c,Listener listener){
        this.app=c.getApplicationContext();
        this.listener=listener;
    }
    public void start(){WaveService.changed=changed;state();}
    public void stop(){if(WaveService.changed==changed)WaveService.changed=null;}
    public void state(){
        WaveService player=WaveService.live;
        WaveQueue queue=read(app);
        WaveQueue.Track track=player!=null&&player.current!=null?player.current:selected(app,queue);
        JSONArray titles=new JSONArray();
        for(WaveQueue.Track t:queue.tracks)titles.put(t.title);
        listener.update(titles,Math.max(0,queue.index(track.id)),player!=null&&(player.playing||player.loading));
    }
    public void toggle(){WaveService.send(app,"toggle");}
    public void skip(boolean next){WaveService.send(app,next?"next":"prev");}
    public void select(int n){
        WaveQueue q=read(app);
        if(n>=0&&n<q.tracks.size())WaveService.send(app,"pick",q.tracks.get(n).id);
    }
    public int add(Map<Uri,String> files){
        WaveQueue q=read(app);
        int n=0;
        for(Map.Entry<Uri,String> item:files.entrySet()){
            Uri uri=item.getKey();
            if(q.tracks.size()>=WaveQueue.MAX+3)break;
            if(q.index(uri.toString())!=-1)continue;
            try{
                app.getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);
                if(q.add(uri.toString(),item.getValue()))n++;
            }catch(SecurityException ignored){}
        }
        if(n>0)save(app,q);
        state();
        return n;
    }
}
