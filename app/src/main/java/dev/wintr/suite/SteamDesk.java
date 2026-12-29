package dev.wintr.suite;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import org.json.*;
import static dev.wintr.suite.Home.*;

public final class SteamDesk extends Desk {
    SharedPreferences saved;
    EditText query;LinearLayout results;TextView status;
    int revision;
    static final String LINK="com.valvesoftware.steamlink",STEAM="com.valvesoftware.android.steam.community";
    protected void onCreate(Bundle b){
        super.onCreate(b);openPage("Steam  /  Игры с ПК",0xff8ad9ff);
        saved=getSharedPreferences("one.pc.library",0);
        note("Подключи Steam Link к компьютеру с запущенным Steam. Игра выполняется на ПК, управление и изображение передаются на телефон.");
        button("Открыть Steam Link  ↗",true,()->runApp(LINK));
        button("Мобильный клиент Steam  ↗",false,()->runApp(STEAM));
        space(9);query=input("Название игры или App ID",false);
        query.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        query.setOnEditorActionListener((v,a,e)->{find();return true;});
        LinearLayout row=new LinearLayout(this);
        row.addView(btn("В магазине",true,this::find),new LinearLayout.LayoutParams(0,-2,1));
        row.addView(new Space(this),d(9),1);
        row.addView(btn("Мои игры",false,this::library),new LinearLayout.LayoutParams(0,-2,1));
        page.addView(row);space(16);status=note("");results=group();page.addView(results);
        space(12);button("Импорт из appmanifest_*.acf",false,()->{
            Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE);
            i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);startActivityForResult(i,77);
        });
        note("Можно выбрать несколько файлов из папки steamapps на своём ПК. Rust считывает только номер и название игры. Список хранится на телефоне.");
        button("Случайная игра из библиотеки",false,()->{
            ArrayList<String> ids=new ArrayList<>(saved.getAll().keySet());
            if(ids.isEmpty()){toast("Сначала добавь игры");return;}
            String id=ids.get(new Random().nextInt(ids.size()));
            revision++;results.removeAllViews();status.setText("Выбор на сегодня");
            card(id,saved.getString(id,""),"App ID "+id,true);
        });
        library();
    }
    void runApp(String pkg){
        Intent i=getPackageManager().getLaunchIntentForPackage(pkg);
        if(i==null)web("https://play.google.com/store/apps/details?id="+pkg);
        else startActivity(i);
    }
    void library(){
        revision++;results.removeAllViews();ArrayList<String> ids=new ArrayList<>(saved.getAll().keySet());
        ids.sort(Comparator.comparing(id->saved.getString(id,"").toLowerCase(Locale.ROOT)));
        String q=query.getText().toString().trim().toLowerCase(Locale.ROOT);
        if(!q.isEmpty()){
            ids.removeIf(id->!id.contains(q)&&!saved.getString(id,"").toLowerCase(Locale.ROOT).contains(q));
            if(ids.isEmpty()){status.setText("В библиотеке совпадений нет. Очисти запрос или ищи в магазине.");return;}
        }
        status.setText(ids.isEmpty()?"Добавь игры из поиска или импортируй их с ПК.":"На устройстве · "+ids.size());
        for(String id:ids)card(id,saved.getString(id,""),"App ID "+id,true);
    }
    void card(String id,String title,String desc,boolean shelf){
        if(!id.matches("[1-9][0-9]{0,9}"))return;
        LinearLayout body=group();body.setBackground(bg(CARD));body.setPadding(d(14),d(12),d(14),d(8));
        TextView name=txt(title,17,LIGHT,true);body.addView(name);
        TextView caption=txt(desc,13,SOFT,false);caption.setPadding(0,d(3),0,d(4));body.addView(caption);
        LinearLayout bar=new LinearLayout(this);
        TextView store=btn("Страница  ↗",false,()->web("https://store.steampowered.com/app/"+id+"/"));store.setTextColor(accent);
        bar.addView(store,new LinearLayout.LayoutParams(0,-2,1));
        TextView save=btn(saved.contains(id)?"Убрать":"＋ В список",false,()->{});
        save.setOnClickListener(v->{
            if(saved.contains(id)){saved.edit().remove(id).apply();save.setText("＋ В список");if(shelf)library();}
            else{saved.edit().putString(id,title).apply();save.setText("Убрать");}
        });
        bar.addView(save,new LinearLayout.LayoutParams(0,-2,1));body.addView(bar);
        body.addView(btn("В блокнот",false,()->Notebook.capture(this,title+"\nhttps://store.steampowered.com/app/"+id+"/")));
        results.addView(body);results.addView(new Space(this),-1,d(8));
    }
    void find(){
        String term=query.getText().toString().trim();if(term.isEmpty()){library();return;}
        getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(query.getWindowToken(),0);
        int request=++revision;results.removeAllViews();status.setText("Поиск в Steam…");
        boolean byId=term.matches("[1-9][0-9]{0,9}");
        io.execute(()->{
            HttpURLConnection h=null;
            try{
                String part=byId?"appdetails?appids="+term+"&filters=basic&l=russian":"storesearch/?l=russian&cc=US&term="+Uri.encode(term);
                h=(HttpURLConnection)new URL("https://store.steampowered.com/api/"+part).openConnection();
                h.setConnectTimeout(7000);h.setReadTimeout(10000);h.setRequestProperty("User-Agent","WintrOne/1.1 Android");
                JSONObject obj=new JSONObject(read(h.getInputStream(),2097152));ArrayList<String[]> games=new ArrayList<>();
                if(byId){
                    JSONObject root=obj.optJSONObject(term);
                    if(root!=null&&root.optBoolean("success"))games.add(new String[]{term,root.getJSONObject("data").getString("name"),"App ID "+term});
                }else{
                    JSONArray list=obj.getJSONArray("items");
                    for(int i=0;i<list.length();i++){
                        JSONObject row=list.getJSONObject(i);
                        if(!"app".equals(row.optString("type")))continue;
                        String id=row.getString("id");JSONObject platforms=row.optJSONObject("platforms");
                        games.add(new String[]{id,row.getString("name"),"App ID "+id+(platforms!=null&&platforms.optBoolean("linux")?"    ·    Linux":"")});
                    }
                }
                runOnUiThread(()->{
                    if(isDestroyed()||request!=revision)return;status.setText(games.isEmpty()?"Игры не найдены":"Найдено · "+games.size());
                    for(String[] g:games)card(g[0],g[1],g[2],false);
                });
            }catch(Exception e){runOnUiThread(()->{if(!isDestroyed()&&request==revision){
                status.setText("Поиск сейчас недоступен. Сохранённые игры доступны без сети.");
                results.addView(btn("Открыть поиск в браузере",false,()->web("https://store.steampowered.com/search/?term="+Uri.encode(term))));
            }});}finally{if(h!=null)h.disconnect();}
        });
    }
    String read(InputStream source,int limit)throws IOException{
        if(source==null)throw new IOException();
        try(InputStream in=source;ByteArrayOutputStream data=new ByteArrayOutputStream()){
            byte[] buf=new byte[8192];for(int n;(n=in.read(buf))!=-1;){if(n+data.size()>limit)throw new IOException();data.write(buf,0,n);}
            return data.toString("UTF-8");
        }
    }
    protected void onActivityResult(int request,int result,Intent i){
        super.onActivityResult(request,result,i);
        if(request!=77||result!=RESULT_OK||i==null)return;
        List<Uri> uris=new ArrayList<>();ClipData clip=i.getClipData();
        if(clip!=null)for(int j=0;j<clip.getItemCount();j++)uris.add(clip.getItemAt(j).getUri());else if(i.getData()!=null)uris.add(i.getData());
        status.setText("Читаю список…");revision++;
        io.execute(()->{
            int ok=0;
            for(Uri u:uris){
                if(Thread.currentThread().isInterrupted())return;
                try{
                    String content=read(getContentResolver().openInputStream(u),524288);
                    String[] app=transform(this,"acf",content).split("\t",2);
                    if(app.length==2){saved.edit().putString(app[0],app[1]).apply();ok++;}
                }catch(Exception ignored){}
            }
            int count=ok;
            runOnUiThread(()->{if(!isDestroyed()){library();toast("Распознано файлов "+count+" из "+uris.size());}});
        });
    }
}
