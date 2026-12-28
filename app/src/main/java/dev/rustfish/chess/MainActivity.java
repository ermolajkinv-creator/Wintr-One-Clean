package dev.rustfish.chess;

import android.app.Activity;
import android.content.*;
import android.graphics.Color;
import android.graphics.Bitmap;
import com.nachofarm.farm.CatArt;
import com.nachofarm.farm.CatCatalog;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import dev.wintr.explore.Mind;
import dev.wintr.suite.PickedPhoto;
import org.json.*;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

public final class MainActivity extends Activity {
    private static final String HOST="rustfish.winter.invalid";
    // Use the same allow-list for discovery and bridge validation.
    private static final List<String> ENGINES=Collections.unmodifiableList(Arrays.asList(
        "stockfish","plentychess","reckless","berserk","obsidian","viridithas","cinder","lc0",
        "koivisto","ethereal","weiss","smallbrain"));
    private WebView ui;
    private SharedPreferences prefs;
    private Mind mind;
    private BotVoice voice;
    private boolean foreground;
    private final ExecutorService queue=Executors.newSingleThreadExecutor();
    private volatile long generation;
    private volatile java.lang.Process engine;
    private boolean ready;
    private String sudoOpponent;
    private static final int CLASSIC=200;

    // WebView workers may request the same portrait at the same time.
    private final ConcurrentMap<Integer,byte[]> drawnCats=new ConcurrentHashMap<>();
    private WebResourceResponse catPortrait(int index){
        int sprite=CatCatalog.CATS.get(index).sprite;
        if(sprite!=0)return new WebResourceResponse("image/webp",null,getResources().openRawResource(sprite));
        byte[] image=drawnCats.computeIfAbsent(index,id->{
            Bitmap bitmap=CatArt.portrait(id);
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            bitmap.compress(Bitmap.CompressFormat.PNG,100,bytes);
            bitmap.recycle();
            return bytes.toByteArray();
        });
        return new WebResourceResponse("image/png",null,new ByteArrayInputStream(image));
    }

    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        String guest=getIntent().getStringExtra("sudo.opponent");
        if(Arrays.asList("mio","aki","rin","yuna","bots").contains(guest))sudoOpponent=guest;
        prefs=getSharedPreferences("rustfish-v2",0);
        mind=new Mind(this,this::emit);
        voice=new BotVoice(this,()->emit("voiceError"));
        setVolumeControlStream(android.media.AudioManager.STREAM_MUSIC);
        FrameLayout screen=new FrameLayout(this);
        int color=Color.rgb(36,37,34);
        screen.setBackgroundColor(color);
        if(Build.VERSION.SDK_INT>=30){
            getWindow().setDecorFitsSystemWindows(false);
            screen.setOnApplyWindowInsetsListener((v,i)->{
                android.graphics.Insets in=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.ime()|WindowInsets.Type.displayCutout());
                v.setPadding(in.left,in.top,in.right,in.bottom);return WindowInsets.CONSUMED;
            });
        }
        ui=new WebView(this);
        ui.setBackgroundColor(color);
        WebSettings settings=ui.getSettings();
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        ui.addJavascriptInterface(new Bridge(),"Rustfish");
        ui.setWebViewClient(new WebViewClient(){
            public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){return true;}
            public WebResourceResponse shouldInterceptRequest(WebView w,WebResourceRequest r){
                Uri u=r.getUrl();
                String file=u.getPath();
                boolean local="https".equals(u.getScheme())&&HOST.equals(u.getHost())&&file!=null;
                if(local&&sudoOpponent!=null&&("/girls.png".equals(file)||"/rin.png".equals(file)||"/yuna.png".equals(file))){
                    try{return new WebResourceResponse("image/png",null,getAssets().open("sudo/art"+file));}
                    catch(IOException ignored){}
                }
                if(local&&file.matches("/cats/[0-9]{1,2}")){
                    int index=Integer.parseInt(file.substring(6));
                    if(index<CatCatalog.CATS.size())return catPortrait(index);
                }
                if(local&&
                        file.matches("/(index[.]html|[a-z]+[.](js|css)|pieces/[wb][pnbrqk][.]svg)")){
                    String mime=file.endsWith(".js")?"application/javascript":file.endsWith(".svg")?
                        "image/svg+xml":file.endsWith(".css")?"text/css":"text/html";
                    try{return new WebResourceResponse(mime,"utf-8",getAssets().open("/terrafont.css".equals(file) ? "typography/terra.css" : "rustfish"+file));}
                    catch(IOException ignored){}
                }
                return new WebResourceResponse("text/plain","utf-8",404,"Not found",Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));
            }
        });
        screen.addView(ui,new FrameLayout.LayoutParams(-1,-1));
        setContentView(screen);
        ui.loadUrl("https://"+HOST+"/index.html");
    }
    private void emit(String event,Object... values){
        if(isDestroyed()||ui==null)return;
        try{
            JSONObject data=new JSONObject();
            for(int i=0;i<values.length;i+=2)data.put((String)values[i],values[i+1]);
            ui.evaluateJavascript("window.receive&&window.receive("+JSONObject.quote(event)+","+data+")",null);
        }catch(JSONException e){throw new IllegalArgumentException(e);}
    }
    private void restore(){
        int side=prefs.getInt("side",0);
        JSONArray bundled=new JSONArray();
        for(String name:ENGINES){
            File file=new File(getApplicationInfo().nativeLibraryDir,"lib"+name+".so");
            if(file.canExecute())bundled.put(name);
        }
        emit("init","engines",bundled,"sudoOpponent",sudoOpponent,
            "line",sudoOpponent==null?prefs.getString("line",""):"","side",side,
            "level",prefs.getInt("skill",Math.min(8,prefs.getInt("depth",3)+2)),
            "flip",prefs.getBoolean("flip",side==1),"palette",prefs.getInt("palette",0),
            "coords",prefs.getBoolean("coordinates",true));
        mind.state();
    }
    private final class Bridge {
        @JavascriptInterface public void request(String type,String body){
            if(body==null||body.length()>60000)return;
            runOnUiThread(()->{
                if(isDestroyed()||isFinishing())return;
                try{handle(type,new JSONObject(body));}
                catch(Exception e){emit("problem","text","Не удалось выполнить действие");}
            });
        }
    }
    private static String line(JSONObject d)throws JSONException {
        String line=d.getString("line");
        if(!line.isEmpty()){
            for(String m:line.split(" ",-1))if(!m.matches("[a-h][1-8][a-h][1-8][qrbn]?"))throw new JSONException("move");
        }
        return line;
    }
    private int level(JSONObject d)throws JSONException {
        return Math.max(1,Math.min(8,d.getInt("level")));
    }
    private void handle(String type,JSONObject d)throws JSONException {
        switch(type){
            case "init":ready=true;restore();break;
            case "engine":{
                String op=d.getString("op"), moves=line(d);
                String name=op.equals("snapshot")?"rustfish":d.optString("engine","rustfish");
                if(!name.equals("rustfish")&&!name.equals("torch")&&!ENGINES.contains(name))throw new JSONException("engine");
                String address=name.equals("torch")?d.optString("address",""):"";
                if(address.length()>24)throw new JSONException("endpoint");
                String cmd="position startpos moves "+moves+"\n";
                if(op.equals("review"))cmd="review "+(d.optInt("depth")==4?4:3)+" "+moves;
                else if(op.equals("snapshot"))cmd+="snapshot";
                else if(op.equals("think")){
                    cmd=name.equals("rustfish")?cmd+"go level "+level(d):"think "+level(d)+" "+moves;
                }else if(op.equals("probe")&&!name.equals("rustfish"))cmd="probe";
                else return;
                execute(d.getInt("id"),cmd,name,address);break;
            }
            case "abort":cancel();break;
            case "save":
                if(sudoOpponent!=null)break;
                prefs.edit().putString("line",line(d)).putInt("skill",level(d))
                    .putInt("side",d.getInt("side")).putBoolean("flip",d.getBoolean("flip"))
                    .putInt("palette",d.getInt("palette")).putBoolean("coordinates",d.getBoolean("coords")).apply();
                break;
            case "sudoResult":
                if(sudoOpponent!=null){
                    String outcome=d.optString("outcome");
                    if(Arrays.asList("win","loss","draw").contains(outcome))
                        setResult(RESULT_OK,new Intent().putExtra("sudo.outcome",outcome));
                    else if("started".equals(outcome))setResult(RESULT_CANCELED);
                }
                break;
            case "classic":if(sudoOpponent==null)startActivityForResult(new Intent(this,Classic.class),CLASSIC);break;
            case "photo":PickedPhoto.open(this);break;
            case "coachModes":
                try{emit("coachModes","modes",CoachModes.read(this));}
                catch(JSONException e){emit("coachModes","failed",true);}
                break;
            case "speak":if(foreground)voice.speak(d.getString("text"));break;
            case "hush":voice.stop();break;
            case "ask":mind.askCoach(d);break;
            case "stop":mind.cancel();break;
            case "model":mind.configure();break;
            case "exit":finish();break;
            case "share":startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND)
                .setType("text/plain").putExtra(Intent.EXTRA_TEXT,d.getString("text")),"Партия Rustfish"));break;
        }
    }
    private void cancel(){
        generation++;
        java.lang.Process p=engine;
        if(p!=null)p.destroy();
    }
    private void execute(int id,String cmd,String name,String address){
        cancel();
        final long token=generation;
        queue.execute(()->{
            if(token!=generation)return;
            try{
                File exe=new File(getApplicationInfo().nativeLibraryDir,"librustfish.so");
                ProcessBuilder builder=new ProcessBuilder(exe.getPath());
                if(!name.equals("rustfish"))builder.command(exe.getPath(),"--engine",name,address);
                // Viridithas maps its decompressed NNUE from a private, evictable file.
                builder.directory(getCacheDir());
                builder.environment().put("TMPDIR",getCacheDir().getAbsolutePath());
                java.lang.Process p=builder.redirectErrorStream(true).start();
                engine=p;
                if(token!=generation)return;
                try(OutputStream s=p.getOutputStream()){s.write((cmd+"\nquit\n").getBytes(StandardCharsets.UTF_8));}
                boolean done=false;
                try(BufferedReader br=new BufferedReader(new InputStreamReader(p.getInputStream(),StandardCharsets.UTF_8))){
                    for(String row;(row=br.readLine())!=null;){
                        if(token!=generation)return;
                        if(row.startsWith("info string invalid")||row.startsWith("error|"))break;
                        if(row.startsWith("info "))continue;
                        String value=row;
                        done=value.equals("engineok "+name)||value.startsWith("state|")||value.startsWith("bestmove ")||value.startsWith("done|");
                        runOnUiThread(()->{if(token==generation)emit("row","id",id,"text",value);});
                    }
                }
                if(!done||p.waitFor()!=0)throw new IOException("Incomplete report");
            }catch(Exception e){
                String reason=name.equals("torch")?"Нет ответа от Torch. Проверь адрес и наличие UCI-сервиса.":
                    name.equals("rustfish")?"Проверь позицию или перезапусти Rustfish":
                    "Движок не ответил или вернул неверный ход. Выбери другой в настройках.";
                runOnUiThread(()->{if(token==generation)emit("problem","id",id,"text",reason);});
            }finally{
                if(engine!=null)engine.destroy();
                engine=null;
            }
        });
    }
    protected void onActivityResult(int request,int result,Intent i){
        super.onActivityResult(request,result,i);
        if(request==CLASSIC){restore();return;}
        PickedPhoto.read(this,request,result,i,192,image->emit("photo","image",image));
    }
    public void onBackPressed(){if(ready&&sudoOpponent==null)emit("back");else finish();}
    protected void onResume(){super.onResume();foreground=true;ui.onResume();if(ready)mind.state();}
    protected void onPause(){foreground=false;voice.stop();ui.onPause();super.onPause();}
    protected void onDestroy(){
        cancel();queue.shutdownNow();mind.cancel();voice.close();ui.removeJavascriptInterface("Rustfish");ui.destroy();ui=null;
        super.onDestroy();
    }
}
