package dev.wintr.explore;
import android.app.*;
import dev.wintr.suite.ExploreAudio;
import android.content.*;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.*;
import android.provider.OpenableColumns;
import android.speech.*;
import android.speech.tts.TextToSpeech;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import java.util.*;
import java.io.*;
import org.json.*;

public final class Explore extends Activity {
    private static final String HOST="winter.explore.invalid";
    private WebView ui,site;
    private FrameLayout stage;
    private Mind mind;
    private ExploreAudio wave;
    private String siteLink="";
    private TextToSpeech speaker;
    private String waiting;
    volatile boolean gone;
    boolean paused;
    private boolean started;
    protected void onCreate(Bundle b){
        super.onCreate(b);
        stage=new FrameLayout(this);
        stage.setBackgroundColor(Color.rgb(16,28,40));
        if(Build.VERSION.SDK_INT>=30){
            getWindow().setDecorFitsSystemWindows(false);
            stage.setOnApplyWindowInsetsListener((v,ins)->{
                android.graphics.Insets t=ins.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.ime()|WindowInsets.Type.displayCutout());
                v.setPadding(t.left,t.top,t.right,t.bottom);return WindowInsets.CONSUMED;
            });
        }
        setContentView(stage);
        setVolumeControlStream(android.media.AudioManager.STREAM_MUSIC);
        mind=new Mind(this,this::event);wave=new ExploreAudio(this,(titles,index,playing)->{
            if(started)event("player","titles",titles,"index",index,"playing",playing);
        });
        ui=new WebView(this);configure(ui);
        ui.setBackgroundColor(Color.rgb(16,28,40));
        stage.addView(ui,new FrameLayout.LayoutParams(-1,-1));
        ui.setWebViewClient(new WebViewClient(){
            public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest req){return true;}
            public WebResourceResponse shouldInterceptRequest(WebView w,WebResourceRequest r){
                Uri u=r.getUrl();
                String host=u.getHost(),p=u.getPath();
                if("https".equals(u.getScheme())&&HOST.equals(host)&&p!=null&&!p.contains("..")){
                    String file=p.substring(1);
                    String type=file.endsWith(".wasm")?"application/wasm":file.endsWith(".png")?"image/png":file.endsWith(".hdr")?"application/octet-stream":file.endsWith(".jpg")?"image/jpeg":file.endsWith(".json")?"application/json":file.endsWith(".webp")?"image/webp":file.endsWith(".js")?"application/javascript":file.endsWith(".css")?"text/css":file.endsWith(".html")?"text/html":"application/octet-stream";
                    try{
                        InputStream stream=getAssets().open("terrafont.css".equals(file) ? "typography/terra.css" : "explore/"+file);
                        return new WebResourceResponse(type,type.startsWith("text")||type.endsWith("javascript")?"UTF-8":null,stream);
                    }catch(IOException ignored){}
                }else if(!r.isForMainFrame()&&"https".equals(u.getScheme())&&
                    (("tile.googleapis.com".equals(host)&&p!=null&&p.startsWith("/v1/3dtiles/"))
                     ||"tiles.openfreemap.org".equals(host)||"photon.komoot.io".equals(host)
                     ||("s3.amazonaws.com".equals(host)&&p!=null&&p.startsWith("/elevation-tiles-prod/terrarium/"))
                     ||"api.panoramax.xyz".equals(host)||"panoramax.ign.fr".equals(host)
                     ||"nl.panoramax.xyz".equals(host)||"panoramax.osm.tw".equals(host)
                     ||"images.panoramax.osm.be".equals(host)||"panoramax.openstreetmap.es".equals(host)
                     ||"panoramax.openstreetmap.fr".equals(host)
                     ||"panoramax-storage-public-fast.s3.gra.perf.cloud.ovh.net".equals(host)))return null;
                return new WebResourceResponse("text/plain","utf-8",404,"Not found",Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));
            }
            public void onPageFinished(WebView w,String url){started=true;state();}
        });
        ui.setWebChromeClient(new WebChromeClient(){
            public boolean onConsoleMessage(ConsoleMessage m){
                if(m.messageLevel()==ConsoleMessage.MessageLevel.ERROR)android.util.Log.w("WinterExplore",Uri.parse(m.sourceId()).getLastPathSegment()+":"+m.lineNumber()+" "+(m.sourceId().contains("cesium")?"3D renderer error":m.message().split("https?:")[0]));
                return true;
            }
        });
        ui.addJavascriptInterface(new Bridge(),"Winter");
        ui.loadUrl("https://"+HOST+"/index.html");
    }
    private void configure(WebView v){
        WebSettings s=v.getSettings();
        s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);
        s.setGeolocationEnabled(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setJavaScriptCanOpenWindowsAutomatically(false);s.setMediaPlaybackRequiresUserGesture(true);
        s.setSupportMultipleWindows(false);
        CookieManager.getInstance().setAcceptThirdPartyCookies(v,false);
    }
    private void closeSite(){
        if(site==null)return;
        stage.removeView(site);site.stopLoading();site.destroy();site=null;
    }
    private void showSite(String kind,JSONObject data)throws JSONException{
        closeSite();siteLink=kind.equals("search")?Sites.search(data.getString("query")):Sites.url(kind,data.getDouble("lat"),data.getDouble("lon"),data.getDouble("bearing"));
        site=new WebView(this);configure(site);
        site.setVisibility(View.INVISIBLE);
        site.setWebViewClient(new WebViewClient(){
            public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){
                return !"https".equals(r.getUrl().getScheme());
            }
            @Override public void doUpdateVisitedHistory(WebView w,String url,boolean reload){
                if(w!=site || !Sites.provider(url))return;
                double[] p=Sites.center(url);
                if(p==null)return;
                siteLink=url;
                event("mapCenter","lat",p[0],"lon",p[1]);
            }
            public void onReceivedError(WebView w,WebResourceRequest r,WebResourceError err){
                if(r.isForMainFrame())note("Сайт карты недоступен. Попробуй ↗ или вернись к 3D.");
            }
        });
        stage.addView(site,new FrameLayout.LayoutParams(1,1));site.loadUrl(siteLink);
    }
    private void bounds(JSONObject d)throws JSONException{
        if(site==null)return;
        int w=ui.getWidth(),h=ui.getHeight(),top=(int)Math.round(h*d.getDouble("top"));
        FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(w,Math.max(1,(int)Math.round(h*d.getDouble("h"))));
        p.topMargin=Math.max(0,top);site.setLayoutParams(p);site.setVisibility(View.VISIBLE);
    }
    private final class Bridge {
        @JavascriptInterface public void request(String task,String data){
            if(task==null||data==null||task.length()>32||data.length()>90000)return;
            runOnUiThread(()->{
                if(gone)return;
                try{handle(task,new JSONObject(data));}
                catch(Exception e){note("Действие недоступно на этом устройстве.");}
            });
        }
    }
    private void handle(String task,JSONObject d)throws Exception{
        switch(task){
            case "state":state();break;
            case "exit":finish();break;
            case "wave":startActivity(new Intent(this,dev.wintr.suite.Wave.class));break;
            case "cancel":mind.cancel();if(speaker!=null)speaker.stop();break;
            case "config":mind.configure();break;
            case "ask":mind.ask(d);break;
            case "play":wave.toggle();break;
            case "song":wave.select(d.getInt("index"));break;
            case "prev":wave.skip(false);break;
            case "next":wave.skip(true);break;
            case "wallPhoto":dev.wintr.suite.PickedPhoto.open(this);break;
            case "pickSong":pick();break;
            case "credit":
                String id=d.getString("id");
                if(id.matches("[a-f0-9-]{36}"))openLink("https://api.panoramax.xyz/#pic="+id);
                break;
            case "license":openLink("https://creativecommons.org/licenses/by-sa/4.0/");break;
            case "voice":
                try{startActivityForResult(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true).putExtra(RecognizerIntent.EXTRA_LANGUAGE,"ru-RU")
                        .putExtra(RecognizerIntent.EXTRA_PROMPT,"Вопрос для LocalMind"),3);}
                catch(ActivityNotFoundException e){note("На устройстве нет голосового ввода");}break;
            case "say":speak(d.getString("text"));break;
            case "speech":if(!d.optBoolean("enabled")){waiting=null;if(speaker!=null)speaker.stop();}break;
            case "mapsApp":
                openLink(Sites.url(d.getString("type"),d.getDouble("lat"),d.getDouble("lon"),d.getDouble("bearing")));break;
            case "tilesHelp":openLink("https://developers.google.com/maps/documentation/tile/get-api-key");break;
            case "site":showSite(d.getString("type"),d);break;
            case "leave":closeSite();break;
            case "siteRect":bounds(d);break;
            case "hideSite":if(site!=null)site.setVisibility(View.INVISIBLE);break;
            case "launch":openLink(siteLink);break;
            case "take":
                double[] p=site==null||!Sites.provider(site.getUrl())?null:Sites.center(site.getUrl());
                if(p!=null)event("point","name","Из внешней карты","lat",p[0],"lon",p[1]);
                else note("Сайт не передал координаты в адресе. Введи их в разделе «Места».");break;
            case "osm":openLink("https://www.openstreetmap.org/copyright");break;
            case "info":showNotices();break;
        }
    }
    private void speak(String text){
        if(paused)return;
        if(speaker==null){
            waiting=text;
            speaker=new TextToSpeech(this,status->runOnUiThread(()->{
                if(gone)return;
                if(status!=TextToSpeech.SUCCESS||speaker.setLanguage(new Locale("ru","RU"))<0){note("Установи русский голос в настройках Android");return;}
                if(waiting!=null)speak(waiting);waiting=null;
            }));return;
        }
        speaker.speak(text,TextToSpeech.QUEUE_FLUSH,null,"winter");
    }
    private void showNotices()throws IOException{
        StringBuilder text=new StringBuilder("OpenFreeMap • https://openfreemap.org\nOpenMapTiles • https://openmaptiles.org\nOpenStreetMap • https://openstreetmap.org/copyright\nPhoton • https://photon.komoot.io\nПариж © Cyril5C, 15.09.2024 · Panoramax · CC BY-SA 4.0\nhttps://creativecommons.org/licenses/by-sa/4.0/\n");
        for(String file:new String[]{"LICENSE.txt","notices.txt","llama.cpp.txt","font.txt"}){
            try(BufferedReader br=new BufferedReader(new InputStreamReader(getAssets().open("explore/vendor/"+file)))){
                for(String l;(l=br.readLine())!=null;)text.append(l).append('\n');
            }
        }
        new AlertDialog.Builder(this).setTitle("WinterExplore · Wintr One").setMessage(text).setPositiveButton("Закрыть",null).show();
    }
    private void openLink(String url){startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}
    private void pick(){
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("audio/*").addCategory(Intent.CATEGORY_OPENABLE);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);startActivityForResult(i,1);
    }
    String title(Uri uri){
        try(Cursor c=getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
            if(c!=null&&c.moveToFirst()&&!c.isNull(0))return c.getString(0);
        }catch(Exception ignored){}
        return "Файл с устройства";
    }
    protected void onActivityResult(int request,int result,Intent i){
        super.onActivityResult(request,result,i);
        if(dev.wintr.suite.PickedPhoto.read(this,request,result,i,1024,
                uri->event("wallPhoto","image",uri)))return;
        if(result!=RESULT_OK||i==null)return;
        if(request==1){
            Set<Uri> uris=new LinkedHashSet<>();
            if(i.getData()!=null)uris.add(i.getData());
            ClipData clip=i.getClipData();
            if(clip!=null)for(int n=0;n<Math.min(128,clip.getItemCount());n++)uris.add(clip.getItemAt(n).getUri());
            new Thread(()->{
                Map<Uri,String> files=new LinkedHashMap<>();
                for(Uri uri:uris)if(uri!=null&&"content".equals(uri.getScheme()))files.put(uri,title(uri));
                runOnUiThread(()->{
                    if(gone)return;
                    int count=wave.add(files);
                    note(count>0?"В Wintr Wave добавлено треков · "+count:"Нет новых доступных треков");
                });
            },"Explore audio files").start();
        }
        if(request==3){
            ArrayList<String> list=i.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if(list!=null&&!list.isEmpty())event("heard","text",list.get(0));
        }
    }
    void event(String type,Object... values){
        if(gone)return;
        JSONObject data=new JSONObject();
        try{for(int i=0;i<values.length;i+=2)data.put((String)values[i],values[i+1]);}catch(JSONException e){return;}
        String code="window.fromAndroid&&window.fromAndroid("+JSONObject.quote(type)+","+data+");";
        ui.evaluateJavascript(code.replace("\u2028","\\u2028").replace("\u2029","\\u2029"),null);
    }
    void note(String text){event("message","text",text);}
    private void state(){wave.state();mind.state();}
    @Override public void onBackPressed(){if(started)event("back");else finish();}
    @Override protected void onResume(){super.onResume();paused=false;wave.start();ui.onResume();if(site!=null)site.onResume();if(started)state();}
    @Override protected void onPause(){
        paused=true;wave.stop();ui.evaluateJavascript("window.stopWinter&&window.stopWinter()",null);ui.onPause();
        if(site!=null)site.onPause();if(speaker!=null)speaker.stop();super.onPause();
    }
    @Override protected void onDestroy(){
        gone=true;wave.stop();mind.cancel();if(speaker!=null)speaker.shutdown();
        closeSite();stage.removeView(ui);ui.destroy();super.onDestroy();
    }
}
