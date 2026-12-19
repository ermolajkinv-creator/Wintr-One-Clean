package dev.wintr.suite;

import android.app.*;
import android.content.*;
import android.media.*;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.*;
import android.widget.Toast;
import java.io.IOException;
import java.util.Random;
import static dev.wintr.suite.WaveQueue.Track;
import static dev.wintr.suite.WaveLibrary.*;

/** Player and all callbacks run on the main looper. File preparation is asynchronous. */
public final class WaveService extends Service {
    static final String CHANNEL="wave.playback";
    static final int NOTICE=22183;
    static WaveService live;
    static Runnable changed;
    static void send(Context c,String command){send(c,command,null);}
    static void send(Context c,String command,String id){
        Intent i=new Intent(c,WaveService.class).setAction(command).putExtra("id",id);
        try{
            if(live==null)c.startForegroundService(i);
            else live.command(command,id);
        }catch(IllegalStateException|SecurityException ex){
            Toast.makeText(c,"Открой Wintr Wave и нажми воспроизведение",Toast.LENGTH_SHORT).show();
        }
    }

    private MediaPlayer player;
    private AudioManager audio;
    private AudioFocusRequest focus;
    private MediaSession session;
    private final Random random=new Random();
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final AudioAttributes attrs=new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
    private boolean ready, resumeOnGain, closing;
    boolean playing, loading;
    Track current;
    int length, savedPosition;
    long deadline;

    private final Runnable idle=this::finish;
    private final Runnable sleep=()->{deadline=0;finish();};
    private final Runnable checkpoint=new Runnable(){
        public void run(){
            if(!playing||closing)return;
            remember();
            if(deadline>0&&SystemClock.elapsedRealtime()>=deadline)finish();
            else handler.postDelayed(this,5000);
        }
    };
    private final BroadcastReceiver unplug=new BroadcastReceiver(){
        public void onReceive(Context c,Intent intent){
            if(AudioManager.ACTION_AUDIO_BECOMING_NOISY.equals(intent.getAction()))pause(false);
        }
    };

    @Override public IBinder onBind(Intent intent){return null;}
    @Override public void onCreate(){
        super.onCreate();
        live=this;
        current=selected(this,read(this));
        savedPosition=prefs(this).getInt("position",0);
        getSystemService(NotificationManager.class).createNotificationChannel(
            new NotificationChannel(CHANNEL,"Wintr Wave",NotificationManager.IMPORTANCE_LOW));
        audio=getSystemService(AudioManager.class);
        focus=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(attrs).setWillPauseWhenDucked(true)
            .setOnAudioFocusChangeListener(change->{
                if(closing)return;
                if(change==AudioManager.AUDIOFOCUS_GAIN){if(resumeOnGain)resume();}
                else pause(change!=AudioManager.AUDIOFOCUS_LOSS);
            },handler).build();
        session=new MediaSession(this,"Wintr Wave");
        session.setCallback(new MediaSession.Callback(){
            public void onPlay(){command("play",null);}
            public void onPause(){pause(false);}
            public void onSkipToPrevious(){command("prev",null);}
            public void onSkipToNext(){command("next",null);}
            public void onSeekTo(long ms){seek((int)Math.min(Integer.MAX_VALUE,ms));}
            public void onStop(){finish();}
        });
        session.setSessionActivity(openPlayer());
        session.setActive(true);
        IntentFilter filter=new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY);
        if(Build.VERSION.SDK_INT>=33)registerReceiver(unplug,filter,Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(unplug,filter);
    }
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        closing=false;
        publish();
        command(intent==null?"stop":intent.getAction(),intent==null?null:intent.getStringExtra("id"));
        return START_NOT_STICKY;
    }
    private void command(String cmd,String id){
        if(closing)return;
        switch(cmd){
            case "next":advance(1,false);break;
            case "prev":advance(-1,false);break;
            case "pick":load(read(this).get(id),0);break;
            case "play":if(!playing&&!loading)resume();break;
            case "pause":pause(false);break;
            case "toggle":if(playing||loading)pause(false);else resume();break;
            default:finish();
        }
    }
    private void advance(int direction,boolean auto){
        Track t=read(this).next(current.id,direction,mode(this),auto,random);
        load(t,0);
    }
    private void load(Track t,int pos){
        handler.removeCallbacks(idle);
        releasePlayer();
        current=t;length=0;savedPosition=pos;
        loading=true;
        remember();
        publish();
        MediaPlayer p=player=new MediaPlayer();
        p.setAudioAttributes(attrs);
        p.setWakeMode(this,PowerManager.PARTIAL_WAKE_LOCK);
        p.setOnPreparedListener(mp->{
            if(mp!=player||closing)return;
            length=Math.max(0,mp.getDuration());
            ready=true;loading=false;
            if(savedPosition>0&&savedPosition<length)mp.seekTo(savedPosition);
            resume();
        });
        p.setOnCompletionListener(mp->{
            if(mp==player&&!closing&&playing)advance(1,true);
        });
        p.setOnErrorListener((mp,what,extra)->{if(mp==player)failed();return true;});
        try{
            int raw=t.id.equals("rain")?R.raw.wave_rain:t.id.equals("station")?R.raw.wave_station:R.raw.wave_polar;
            Uri uri=t.imported()?Uri.parse(t.id):Uri.parse("android.resource://"+getPackageName()+"/"+raw);
            p.setDataSource(this,uri);
            p.prepareAsync();
        }catch(IOException|RuntimeException e){failed();}
    }
    private void failed(){
        Toast.makeText(this,"Не удалось открыть аудио. Проверь файл и доступ к нему.",Toast.LENGTH_LONG).show();
        releasePlayer();
        savedPosition=0;
        finish();
    }
    private void resume(){
        if(closing||playing||loading)return;
        if(!ready){load(current,savedPosition);return;}
        handler.removeCallbacks(idle);resumeOnGain=false;
        if(audio.requestAudioFocus(focus)!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED){
            Toast.makeText(this,"Сейчас звук занят другим приложением",Toast.LENGTH_SHORT).show();
            pause(false);return;
        }
        try{player.start();playing=true;checkpoint.run();if(!closing)publish();}
        catch(IllegalStateException e){failed();}
    }
    private void pause(boolean transientLoss){
        if(closing)return;
        if(playing){
            try{player.pause();}catch(IllegalStateException ignored){}
            playing=false;
            resumeOnGain=transientLoss;
        }
        if(loading)releasePlayer();
        if(!transientLoss){
            resumeOnGain=false;
            audio.abandonAudioFocusRequest(focus);
        }
        handler.removeCallbacks(checkpoint);
        remember();publish();
        handler.removeCallbacks(idle);
        handler.postDelayed(idle,180000);
    }
    int position(){
        if(ready)try{return Math.max(0,player.getCurrentPosition());}
        catch(IllegalStateException ignored){}
        return savedPosition;
    }
    void seek(int ms){
        if(!ready||length<=0)return;
        savedPosition=Math.max(0,Math.min(length-1,ms));
        player.seekTo(savedPosition);
        prefs(this).edit().putInt("position",savedPosition).apply();
        handler.postDelayed(()->{if(!closing&&ready)publish();},250);
    }
    void timer(int minutes){
        handler.removeCallbacks(sleep);
        deadline=0;
        if(minutes>0){
            deadline=SystemClock.elapsedRealtime()+minutes*60000L;
            handler.postDelayed(sleep,minutes*60000L);
        }
        if(changed!=null)changed.run();
    }
    private void remember(){
        savedPosition=position();
        prefs(this).edit().putString("selected",current.id).putInt("position",savedPosition).apply();
    }
    private void releasePlayer(){
        handler.removeCallbacks(checkpoint);
        if(player!=null){player.release();player=null;}
        playing=false;loading=false;ready=false;resumeOnGain=false;
    }
    private void finish(){
        if(closing)return;
        closing=true;
        remember();
        releasePlayer();
        handler.removeCallbacksAndMessages(null);
        audio.abandonAudioFocusRequest(focus);
        session.setActive(false);
        stopForeground(STOP_FOREGROUND_REMOVE);
        if(live==this)live=null;
        if(changed!=null)changed.run();
        stopSelf();
    }
    @Override public void onDestroy(){
        if(!closing){remember();releasePlayer();audio.abandonAudioFocusRequest(focus);}
        closing=true;
        handler.removeCallbacksAndMessages(null);
        unregisterReceiver(unplug);
        session.release();
        if(live==this)live=null;
        if(changed!=null)changed.run();
        super.onDestroy();
    }
    private PendingIntent openPlayer(){
        return PendingIntent.getActivity(this,0,new Intent(this,Wave.class)
            .addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT|Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
    }
    private PendingIntent control(String action){
        return PendingIntent.getService(this,0,new Intent(this,WaveService.class).setAction(action),PendingIntent.FLAG_IMMUTABLE);
    }
    private void publish(){
        if(closing)return;
        boolean active=playing||loading;
        int state=playing?PlaybackState.STATE_PLAYING:loading?PlaybackState.STATE_BUFFERING:PlaybackState.STATE_PAUSED;
        session.setMetadata(new MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE,current.title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST,"Wintr Wave")
            .putLong(MediaMetadata.METADATA_KEY_DURATION,length).build());
        session.setPlaybackState(new PlaybackState.Builder()
            .setState(state,position(),playing?1f:0f)
            .setActions(PlaybackState.ACTION_PLAY|PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_PLAY_PAUSE|
                PlaybackState.ACTION_SKIP_TO_NEXT|PlaybackState.ACTION_SKIP_TO_PREVIOUS|
                PlaybackState.ACTION_STOP|PlaybackState.ACTION_SEEK_TO).build());
        Notification n=new Notification.Builder(this,CHANNEL)
            .setSmallIcon(R.drawable.wave_mark).setContentTitle(current.title).setContentText("Wintr Wave")
            .setContentIntent(openPlayer()).setOnlyAlertOnce(true).setShowWhen(false)
            .setOngoing(active).setDeleteIntent(control("stop"))
            .setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()).setShowActionsInCompactView(0,1,2))
            .addAction(android.R.drawable.ic_media_previous,"Предыдущий",control("prev"))
            .addAction(active?android.R.drawable.ic_media_pause:android.R.drawable.ic_media_play,active?"Пауза":"Играть",control("toggle"))
            .addAction(android.R.drawable.ic_media_next,"Следующий",control("next"))
            .addAction(android.R.drawable.ic_menu_close_clear_cancel,"Стоп",control("stop")).build();
        startForeground(NOTICE,n);
        if(changed!=null)changed.run();
    }
}
