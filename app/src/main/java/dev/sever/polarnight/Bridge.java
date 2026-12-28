package dev.sever.polarnight;
import android.content.*;
import android.net.Uri;
import android.app.Activity;
import android.media.MediaPlayer;
import android.webkit.JavascriptInterface;

final class Bridge {
    private final Game game;
    private final SharedPreferences prefs;
    private MediaPlayer audio;
    private boolean ready,play,background;
    private float gain=.44f;
    private volatile Peers peers;
    private volatile InternetRoom online;
    @JavascriptInterface public String sudoMode(){return game.sudoMode();}
    @JavascriptInterface public void foundInSudo(){game.runOnUiThread(game::foundInSudo);}
    @JavascriptInterface public void returnToSudo(){
        if(!game.sudoMode().isEmpty())game.runOnUiThread(game::finish);
    }
    @JavascriptInterface public String invite(){return InternetRoom.invite();}
    @JavascriptInterface public void copyInvite(String code){
        if(!InternetRoom.valid(code))return;
        game.runOnUiThread(()->game.getSystemService(ClipboardManager.class)
            .setPrimaryClip(ClipData.newPlainText("Север",code)));
    }
    Bridge(Game g){game=g;prefs=g.getSharedPreferences("music",0);}
    @JavascriptInterface public void pick(){
        if(!game.sudoMode().isEmpty())return;
        game.runOnUiThread(()->{
            try{
                Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("audio/*").addCategory(Intent.CATEGORY_OPENABLE);
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
                i.putExtra(Intent.EXTRA_LOCAL_ONLY,true);
                game.startActivityForResult(i,71);
            }catch(Exception e){game.musicEvent(false);}
        });
    }
    void selected(Uri uri){
        if(uri==null||!"content".equals(uri.getScheme()))return;
        ContentResolver resolver=game.getContentResolver();
        try{resolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}
        open(uri,true);
    }
    private void release(){if(audio!=null)audio.release();audio=null;ready=false;}
    private void open(Uri uri,boolean fresh){
        release();
        try{
            MediaPlayer m=new MediaPlayer();audio=m;
            m.setOnErrorListener((p,a,b)->{if(p==audio){release();game.musicEvent(false);}return true;});
            m.setOnPreparedListener(p->{
                if(p!=audio)return;
                ready=true;p.setLooping(true);
                if(fresh){
                    String old=prefs.getString("uri","");
                    prefs.edit().putString("uri",uri.toString()).apply();
                    if(!old.isEmpty()&&!old.equals(uri.toString()))try{
                        game.getContentResolver().releasePersistableUriPermission(Uri.parse(old),Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    }catch(Exception ignored){}
                    game.musicEvent(true);
                }
                update();
            });
            m.setDataSource(game,uri);m.prepareAsync();
        }catch(Exception e){release();game.musicEvent(false);}
    }
    private void update(){
        if(!ready||audio==null)return;
        audio.setVolume(gain,gain);
        if(play&&!background){if(!audio.isPlaying())audio.start();}
        else if(audio.isPlaying())audio.pause();
    }
    @JavascriptInterface public void music(boolean enabled,int volume){
        game.runOnUiThread(()->{
            gain=Math.min(100,Math.max(0,volume))*.01f;play=enabled;
            if(play&&audio==null){
                String s=prefs.getString("uri","");
                if(s.isEmpty()){game.musicEvent(false);return;}
                open(Uri.parse(s),false);
            }else update();
        });
    }
    void pause(boolean v){background=v;update();}
    @JavascriptInterface public synchronized void net(String address,String pin){
        if(!game.sudoMode().isEmpty())return;
        if(online!=null)online.close();
        online=null;
        if(peers!=null)peers.close();
        peers=null;
        if("create".equals(address)||"online".equals(address)){
            if(!InternetRoom.valid(pin))return;
            online=new InternetRoom(pin,"create".equals(address));
            online.start();
        }else if(!"off".equals(address)&&address!=null){
            peers=new Peers(address,pin);
            peers.start();
        }
    }
    @JavascriptInterface public long playerId(){InternetRoom r=online;if(r!=null)return r.id;Peers p=peers;return p==null?0:p.id;}
    @JavascriptInterface public String status(){InternetRoom r=online;if(r!=null)return r.status();Peers p=peers;return p==null?"":p.status;}
    @JavascriptInterface public String exchange(String message){
        InternetRoom r=online;if(r!=null)return r.exchange(message);
        Peers p=peers;if(p==null)return "";
        if(message!=null&&message.length()<301)p.local=message;
        return p.read();
    }
    void destroy(){release();net("off","");}
}
