package dev.wintr.suite;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.content.res.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.text.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.*;
import java.io.*;

public final class Home extends Activity {
    static final int LIGHT=0xfff4f3fc,SOFT=0xffaaaabf,BG=0xff101117,INK=0xff1a1730,
        LILAC=0xffc1b6ff,LEMON=0xffcdffa0,PEACH=0xffffb38c,CARD=0xff1d1e29;
    static final int APPS=0,GAMES=1,FAV=2;
    static final String[] TABS={"Приложения","Игры","Избранное"};
    static final int GRID=0, PAD=1, STAR=2, SEARCH=3, BACK=4, UP=5;
    static class Item {
        final String title,desc,key;final int icon,section;
        Item(int section,String title,String desc,int icon,String key){
            this.title=title;this.desc=desc;this.icon=icon;this.key=key;this.section=section;
        }
        boolean isGame(){return section==1||section==4||section==5;}
    }
    static final Item[] catalog={
        new Item(0,"LocalMind","Чат с ИИ на устройстве",R.drawable.ic_localmind,"com.localmind.chat.MainActivity"),
        new Item(0,"WinterExplore","Мир от первого лица · 3D",R.drawable.one_explore,"dev.wintr.explore.Explore"),
        new Item(0,"Wintr Wave","Музыка и звуки для фона",R.drawable.one_wave,"dev.wintr.suite.Wave"),
        new Item(0,"Gemma 4 E4B","Frost · Rust и LocalMind",0,"dev.wintr.suite.Frost"),
        new Item(0,"Блокнот","Заметки из приложений и игр",R.drawable.one_note,"dev.wintr.suite.Notebook"),
        new Item(0,"iWinter","Запуск iOS и macOS",R.drawable.winter,"dev.iwinter.panel.MainActivity"),
        new Item(0,"Winter Browser","Браузер на GeckoView",R.drawable.winter_mark,"gmd.wintersnow.browser.BrowserActivity"),
        new Item(0,"Winter Tube","Видео и плейлисты",R.drawable.winter_tube,"gmd.wintersnow.tube.TubeActivity"),
        new Item(0,"WinterT · Инструменты","Ссылки, шаблоны и таймер",0,"tools"),
        new Item(0,"Winter Installer","Каталог приложений и модов",R.drawable.winter_icon,"gmd.wintersnow.installer.LibraryActivity"),
        new Item(0,"I AM WINTER","Локальный MCP-сервер",R.drawable.ic_launcher,"dev.iamwinter.MainActivity"),
        new Item(0,"Android Modules","Каталог модулей Android",0,"Android-Modules-Catalog.html"),
        new Item(2,"Winter Island","Уведомления поверх экрана",R.drawable.island_icon,"gmd.wintersnow.island.SettingsActivity"),
        new Item(2,"Wintru","Просмотр тем MTZ",0,"Wintru.html"),
        new Item(2,"Winter Launcher","Домашний экран Winter",R.drawable.winter_menu,"gmd.wintersnow.launcher.HomeActivity"),
        new Item(2,"Liquid Launcher","Стеклянный рабочий стол",0,"com.example.liquidlauncher.MainActivity"),
        new Item(2,"Windows Launcher","Рабочий стол с плитками",0,"com.windowslauncher.home.MainActivity"),
        new Item(1,"Rustfish","Боты · Разбор с LocalMind",R.drawable.logo,"dev.rustfish.chess.MainActivity"),
        new Item(1,"Север","Зимний мир · Избранные места",R.drawable.sever,"dev.sever.polarnight.Game"),
        new Item(1,"Котики","50 питомцев · Ферма 2D и 3D",R.drawable.kuzya,"com.nachofarm.game.FarmActivity"),
        new Item(1,"Говорящий Юлик","Кот и музыкальная память",R.drawable.yulik,"com.yulik.game.MainActivity"),
        new Item(1,"Сигнал","Коллекция · Сравнение моделей",0,"games.signal.collection.MainActivity"),
        new Item(1,"Phone Case Simulator","Кейсы · Обмен повторов",0,"com.phonesimulator.game.MainActivity"),
        new Item(5,"Steam","Библиотека и Steam Link",0,"dev.wintr.suite.SteamDesk"),
        new Item(4,"Wintr Studio","Экспорт мода Geode · 6.3.0",0,"wintr.studio-6.3.0.geode"),
        new Item(4,"Wintr Minimal","Экспорт уровня · GMD",0,"Wintr-Minimal-16.gmd"),
        new Item(3,"WinterT","Отдельное приложение",0,"@wintert"),
        new Item(3,"Winter MAX","Отдельное приложение",0,"@gmd.wintersnow.wintermax"),
        new Item(3,"Комет","Отдельное приложение",0,"@ru.komet.app"),
        new Item(3,"Winter Loader","Отдельное приложение · Geode",0,"@winterloader")
    };
    /** Optional host for the separately installed desktop companion. */
    public interface ModuleHost {
        boolean visible(Item item);
        boolean delegate(Home home,Item item);
        void banner(Home home,LinearLayout list);
    }
    ModuleHost host;
    boolean visible(Item item){return host==null||host.visible(item);}
    final String[] groups={"Приложения","Игры","Оформление","Отдельные приложения","Для Geometry Dash","Игры с ПК"};
    int tab;boolean wide,searching;
    Wave.Strip now;
    LinearLayout root,header,list,nav;EditText query;ScrollView scroll;
    SharedPreferences prefs;String pending;Item firstMatch;
    int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
    LinearLayout line(boolean vertical){
        LinearLayout l=new LinearLayout(this);l.setOrientation(vertical?1:0);l.setGravity(Gravity.CENTER_VERTICAL);return l;
    }
    GradientDrawable shape(int color,float radius){
        GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));return g;
    }
    void clickable(View v,int base,int radius,Runnable run){
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x35beb6ff),shape(base,radius),shape(-1,radius)));
        v.setOnClickListener(o->run.run());
    }
    TextView label(String name,float size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(name);t.setTextSize(size);t.setTextColor(color);t.setSingleLine();
        t.setEllipsize(TextUtils.TruncateAt.END);t.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",0));t.setGravity(Gravity.CENTER_VERTICAL);
        return t;
    }
    void flex(LinearLayout l,View child){l.addView(child,new LinearLayout.LayoutParams(0,-2,1));}
    void gap(LinearLayout l,int n){l.addView(new Space(this),dp(n),dp(n));}
    void pad(View v,int h,int y){v.setPadding(dp(h),dp(y),dp(h),dp(y));}
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        if(getApplication() instanceof ModuleHost)host=(ModuleHost)getApplication();
        prefs=getSharedPreferences("one.home",0);
        if(prefs.getBoolean("resumeTab",true))tab=prefs.getInt("tab",APPS);
        if(b!=null){tab=b.getInt("tab");pending=b.getString("pending");}
        wide=getResources().getConfiguration().screenWidthDp>=670;
        getWindow().getDecorView().setSystemUiVisibility(1792);
        root=line(true);root.setBackgroundColor(BG);
        root.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
        header=line(false);root.addView(header,-1,dp(72));
        now=new Wave.Strip(this,false,()->{
            for(Item i:catalog)if(Wave.KEY.equals(i.key)){open(i);break;}
        });
        LinearLayout.LayoutParams strip=new LinearLayout.LayoutParams(-1,-2);
        strip.setMargins(dp(18),0,dp(18),dp(6));root.addView(now,strip);
        scroll=new ScrollView(this);scroll.setVerticalScrollBarEnabled(false);
        list=line(true);scroll.addView(list,-1,-2);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        View rule=new View(this);rule.setBackgroundColor(0xff282934);root.addView(rule,-1,1);
        nav=line(false);nav.setBackgroundColor(0xff15161f);root.addView(nav,-1,dp(75));
        setContentView(root);root.requestApplyInsets();top(false);tabs();refresh();
        if(b==null)route(getIntent());
        else if(b.containsKey("query")){
            top(true);query.setText(b.getString("query",""));query.setSelection(query.length());
        }
    }
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);route(intent);}
    void route(Intent intent){
        if(WintrDock.RETURN.equals(intent.getAction())){
            String target=intent.getStringExtra(WintrDock.EXTRA);
            if("favorites".equals(target)){change(FAV);return;}
            if("search".equals(target)){top(true);return;}
            if(target==null||target.isEmpty()){refresh();return;}
        }
        if("dev.wintr.suite.OPEN".equals(intent.getAction())||WintrDock.RETURN.equals(intent.getAction())){
            String id=intent.getStringExtra(WintrDock.RETURN.equals(intent.getAction())?WintrDock.EXTRA:"module");
            for(Item item:catalog)if(item.key.equals(id)&&visible(item)&&item.section!=3&&item.section!=4){
                change(item.isGame()?GAMES:APPS);root.post(()->open(item));break;
            }
        }
    }
    protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putInt("tab",tab);b.putString("pending",pending);
        if(searching)b.putString("query",query.getText().toString());
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e){
        if(e.getAction()==KeyEvent.ACTION_DOWN && e.getRepeatCount()==0){
            int code=e.getKeyCode();
            if(e.hasModifiers(KeyEvent.META_CTRL_ON)){
                if(code==KeyEvent.KEYCODE_K || code==KeyEvent.KEYCODE_F){
                    if(!searching)top(true);
                    query.requestFocus();query.selectAll();return true;
                }
                if(code>=KeyEvent.KEYCODE_1 && code<=KeyEvent.KEYCODE_3){
                    change(code-KeyEvent.KEYCODE_1);return true;
                }
                if(code==KeyEvent.KEYCODE_N){Notebook.edit(this,"",null,()->{});return true;}
                if(code==KeyEvent.KEYCODE_H){recent();return true;}
            }
            if(e.hasNoModifiers() && code==KeyEvent.KEYCODE_ESCAPE && searching){change(tab);return true;}
        }
        return super.dispatchKeyEvent(e);
    }
    @Override protected void onResume(){super.onResume();now.update();WinterTools.resumed(this);if(host!=null)refresh();}
    @Override protected void onPause(){WinterTools.paused(this);super.onPause();}
    public void onConfigurationChanged(Configuration c){
        super.onConfigurationChanged(c);wide=c.screenWidthDp>=670;refresh();
    }
    public void onBackPressed(){if(searching)change(tab);else if(tab!=0)change(0);else super.onBackPressed();}
    void change(int i){
        tab=i;if(prefs.getBoolean("resumeTab",true))prefs.edit().putInt("tab",tab).apply();if(searching)getSystemService(InputMethodManager.class).hideSoftInputFromWindow(root.getWindowToken(),0);
        top(false);tabs();refresh();scroll.scrollTo(0,0);
    }
    void top(boolean search){
        searching=search;header.removeAllViews();header.setPadding(dp(18),0,dp(15),0);
        if(search){
            Glyph back=new Glyph(BACK,LIGHT);back.setContentDescription("Закрыть поиск");clickable(back,0,26,()->change(tab));header.addView(back,dp(44),dp(44));
            query=new EditText(this);query.setHint("Поиск по всей коллекции");query.setHintTextColor(SOFT);query.setTextColor(LIGHT);
            query.setSingleLine();query.setTextSize(17);query.setBackground(null);pad(query,10,5);flex(header,query);
            query.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
            query.setOnEditorActionListener((v,a,e)->{
                if(firstMatch!=null&&v.getText().toString().trim().length()>0)open(firstMatch);
                return true;
            });
            TextView clear=label("×",24,LILAC,true);clear.setGravity(17);clear.setContentDescription("Очистить запрос");
            clickable(clear,CARD,23,()->query.setText(""));header.addView(clear,dp(43),dp(43));
            query.addTextChangedListener(new TextWatcher(){
                public void beforeTextChanged(CharSequence s,int a,int b,int c){}
                public void onTextChanged(CharSequence s,int a,int b,int c){refresh();scroll.scrollTo(0,0);}
                public void afterTextChanged(Editable s){}
            });
            EditText active=query;
            active.requestFocus();active.post(()->{if(searching&&active==query)getSystemService(InputMethodManager.class).showSoftInput(active,0);});
            refresh();scroll.scrollTo(0,0);return;
        }
        ImageView mark=new ImageView(this);mark.setImageResource(R.drawable.wintr_one);header.addView(mark,dp(38),dp(38));gap(header,11);
        TextView word=label("Wintr One",getResources().getConfiguration().screenWidthDp<360?17:21,LIGHT,true);word.setLetterSpacing(-.04f);flex(header,word);
        TextView settings=label("⋯",24,LILAC,true);settings.setGravity(17);settings.setContentDescription("Настройки Wintr One");
        clickable(settings,CARD,25,()->new WintrDock.Panel(this,null,this::refresh).open());
        header.addView(settings,dp(43),dp(43));gap(header,7);
        TextView recent=label("↺",26,LILAC,true);recent.setGravity(17);recent.setContentDescription("Недавние");
        clickable(recent,CARD,25,this::recent);header.addView(recent,dp(43),dp(43));gap(header,9);
        Glyph btn=new Glyph(SEARCH,LIGHT);btn.setContentDescription("Поиск");clickable(btn,CARD,25,()->top(true));header.addView(btn,dp(43),dp(43));
    }
    void tabs(){
        nav.removeAllViews();pad(nav,5,4);
        for(int i=0;i<3;i++){
            int pos=i;boolean on=tab==i;LinearLayout cell=line(true);cell.setGravity(17);
            Glyph icon=new Glyph(i,on?INK:SOFT);if(on)icon.setBackground(shape(LILAC,20));
            cell.addView(icon,dp(62),dp(32));gap(cell,4);
            TextView caption=label(TABS[i],12,on?LILAC:SOFT,true);caption.setGravity(Gravity.CENTER);cell.addView(caption,-1,-2);cell.setSelected(on);
            clickable(cell,0,22,()->change(pos));flex(nav,cell);
        }
    }
    boolean saved(Item item){return prefs.getBoolean("pin/"+item.key,false);}
    void toggle(Item item,Glyph v){
        prefs.edit().putBoolean("pin/"+item.key,!saved(item)).apply();mark(v,item);
        if(tab==2&&!searching)refresh();
    }
    void mark(Glyph g,Item item){
        g.filled=saved(item);g.setContentDescription((g.filled?"Убрать из избранного · ":"В избранное · ")+item.title);g.invalidate();
    }
    View star(Item item,int color){
        Glyph fav=new Glyph(STAR,color);mark(fav,item);clickable(fav,0,28,()->toggle(item,fav));return fav;
    }
    View row(Item item){
        LinearLayout r=line(false);r.setPadding(dp(2),dp(8),0,dp(8));
        if(item.icon!=0){
            ImageView image=new ImageView(this);image.setScaleType(ImageView.ScaleType.CENTER_CROP);image.setImageResource(item.icon);
            image.setBackground(shape(CARD,14));image.setClipToOutline(true);
            r.addView(image,dp(50),dp(50));
        }else{
            int[] paints={LILAC,LEMON,PEACH,0xff93d2fa,0xfffcabc1};
            String name=item.title;String initials=name.equals("Phone Case Simulator")?"PC":name.replace("Winter ","").substring(0,1);
            TextView letter=label(initials,20,INK,true);letter.setGravity(17);letter.setBackground(shape(paints[Math.floorMod(name.hashCode(),5)],15));r.addView(letter,dp(50),dp(50));
        }
        gap(r,14);LinearLayout text=line(true);
        text.addView(label(item.title,16,LIGHT,true));gap(text,3);text.addView(label(item.desc,13,SOFT,false));flex(r,text);
        r.addView(star(item,SOFT),dp(46),dp(50));clickable(r,0,16,()->open(item));options(r,item);return r;
    }
    void refresh(){
        list.removeAllViews();pad(list,18,6);
        String q=searching?norm(query.getText().toString()):"";
        firstMatch=null;
        int columns=getResources().getConfiguration().screenWidthDp>=1080?3:wide?2:1;
        if(host!=null&&!searching&&tab==APPS)host.banner(this,list);
        Item main=null;
        if(!searching&&tab!=FAV)for(Item i:catalog)if(i.section==tab&&visible(i)){main=i;break;}
        if(main!=null)list.addView(hero(main),-1,dp(wide?188:174));
        if(main!=null&&!prefs.getBoolean("dock.help.seen",false)){
            gap(list,12);
            LinearLayout tip=line(false);tip.setBackground(shape(0xff242333,18));pad(tip,11,8);
            ImageView mark=new ImageView(this);mark.setImageResource(R.drawable.wintr_one);
            tip.addView(mark,dp(34),dp(34));gap(tip,9);
            TextView detail=label("Внутри приложения нажми W, чтобы вернуться. Удерживай для меню или перетащи к краю.",14,LIGHT,false);
            detail.setSingleLine(false);flex(tip,detail);
            TextView done=label("×",23,LILAC,true);done.setGravity(17);done.setContentDescription("Скрыть подсказку");
            clickable(done,0,20,()->{prefs.edit().putBoolean("dock.help.seen",true).apply();refresh();});
            tip.addView(done,dp(40),dp(44));list.addView(tip,-1,-2);
        }
        int count=0;
        for(int group:new int[]{0,1,5,2,4,3}){
            ArrayList<Item> items=new ArrayList<>();
            for(Item item:catalog)if(item.section==group&&item!=main&&visible(item)){
                if(group==3&&!prefs.getBoolean("external",true))continue;
                if(searching?!Search.matches(query.getText().toString(),item.title,item.desc,item.key,groups[group]):tab==FAV?!saved(item):item.isGame()!=(tab==GAMES))continue;
                items.add(item);
            }
            if(items.isEmpty())continue;
            if(prefs.getBoolean("alpha",false))items.sort((a,b)->a.title.compareToIgnoreCase(b.title));
            if(searching){
                String alt=norm(Search.swap(query.getText().toString()));
                items.sort(Comparator.comparing(i->{
                    String name=norm(i.title);
                    return !name.startsWith(q)&&(alt.isEmpty()||!name.startsWith(alt));
                }));
            }
            if(firstMatch==null)firstMatch=items.get(0);
            gap(list,count==0&&main==null?4:20);
            LinearLayout labelRow=line(false);flex(labelRow,label(groups[group],20,LIGHT,true));
            TextView total=label(String.valueOf(items.size()+(main!=null&&main.section==group?1:0)),13,LILAC,true);
            total.setBackground(shape(0xff292739,14));pad(total,10,3);labelRow.addView(total);list.addView(labelRow,-1,dp(34));gap(list,6);
            LinearLayout pair=null;
            for(int j=0;j<items.size();j++){
                Item item=items.get(j);
                if(columns==1)list.addView(row(item),-1,-2);
                else{
                    int cell=j%columns;
                    if(cell==0){pair=line(false);list.addView(pair,-1,-2);}
                    else gap(pair,22);
                    flex(pair,row(item));
                    if(j+1==items.size())for(int k=cell+1;k<columns;k++){
                        gap(pair,22);flex(pair,new Space(this));
                    }
                }
            }
            count+=items.size();
        }
        if(count==0&&main==null){
            gap(list,68);Glyph g=new Glyph(searching?SEARCH:STAR,LILAC);list.addView(g,-1,dp(55));
            TextView t=label(searching?"Совпадений нет":"Здесь пока пусто",20,LIGHT,true);t.setGravity(17);list.addView(t,-1,dp(44));
            t=label(searching?"Попробуй другое название":"Нажми на звезду рядом с игрой или приложением",14,SOFT,false);t.setSingleLine(false);t.setGravity(17);list.addView(t,-1,-2);
        }
        gap(list,24);
    }
    String norm(String x){return x.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]","");}


    View hero(Item item){
        boolean game=item.isGame();FrameLayout box=new FrameLayout(this);
        clickable(box,game?PEACH:LILAC,25,()->open(item));box.setClipToOutline(true);options(box,item);
        box.addView(new Art(game),-1,-1);
        LinearLayout caption=line(true);caption.setGravity(Gravity.CENTER_VERTICAL);pad(caption,19,0);
        TextView tag=label(item.title,29,INK,true);tag.setLetterSpacing(-.04f);caption.addView(tag);gap(caption,2);
        caption.addView(label(item.desc,13,0xff3d3451,false));gap(caption,20);
        LinearLayout action=line(false);action.setBackground(shape(INK,24));action.setGravity(17);action.addView(label(game?"Играть":"Открыть",14,LIGHT,true));gap(action,7);
        action.addView(new Glyph(UP,LIGHT),dp(19),dp(19));caption.addView(action,dp(120),dp(42));
        box.addView(caption,-1,-1);View star=star(item,INK);star.setBackground(shape(0x66ffffff,26));
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(dp(39),dp(39),Gravity.TOP|Gravity.RIGHT);lp.setMargins(0,dp(11),dp(11),0);
        box.addView(star,lp);return box;
    }
    class Art extends View{
        boolean game;Paint p=new Paint(3);Drawable knight;
        Art(boolean game){super(Home.this);this.game=game;if(game)knight=getDrawable(R.drawable.wn);}
        void spark(Canvas c,float x,float y,float s){
            Path f=new Path();f.moveTo(x,y-s);f.quadTo(x,y,x+s,y);f.quadTo(x,y,x,y+s);
            f.quadTo(x,y,x-s,y);f.quadTo(x,y,x,y-s);p.setColor(game?0xfffcf4ca:LEMON);p.setStyle(Paint.Style.FILL);c.drawPath(f,p);
        }
        protected void onDraw(Canvas c){
            float w=getWidth(),h=getHeight();p.setStyle(Paint.Style.FILL);
            p.setShader(new LinearGradient(0,0,w,h,game?0xffffc79b:0xffe6dcff,game?0xffed895d:0xff9886f9,Shader.TileMode.CLAMP));
            c.drawRect(0,0,w,h,p);p.setShader(null);
            c.translate(w-Math.min(.25f*w,h*.75f),h*.55f);float u=Math.min((w-dp(137))/185,h/170);c.scale(u,u);
            if(game){
                c.save();c.rotate(-24);
                for(int i=-3;i<=6;i++)for(int j=-5;j<6;j++)if((i+j)%2==0){
                    p.setColor(0x36fef2c1);c.drawRect(32*i,32*j,32*i+32,32*j+32,p);
                }
                c.restore();c.save();c.rotate(11);knight.setBounds(-84,-84,84,84);knight.draw(c);c.restore();
                spark(c,-60,-56,12);spark(c,56,40,9);
            }else{
                c.save();c.rotate(-25);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1);
                p.setColor(0x77ffffff);c.drawOval(-112,-53,112,53,p);c.drawOval(-125,-68,125,68,p);c.restore();
                p.setStyle(Paint.Style.FILL);
                p.setShader(new LinearGradient(-39,-38,56,35,new int[]{0xff3e2ca4,0xff7264fd,0xfff2ecff,0xff6952d1,0xff363285},null,Shader.TileMode.CLAMP));
                for(int i=0;i<34;i++){
                    c.save();c.rotate(i*360f/34);c.translate(36,0);c.rotate(40);
                    c.drawOval(-44,-16,44,16,p);c.restore();
                }
                p.setShader(null);spark(c,-72,-40,12);spark(c,65,41,14);spark(c,-45,60,6);
            }
        }
    }
    class Glyph extends View{
        int type,col;boolean filled;
        Glyph(int t,int color){super(Home.this);type=t;col=color;}
        protected void onDraw(Canvas c){
            c.translate(getWidth()/2f,getHeight()/2f);float s=dp(type==UP?18:23)/24f;c.scale(s,s);
            Paint p=new Paint(1);p.setColor(filled&&col==SOFT?LEMON:col);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.85f);
            Path k=new Path();
            switch(type){
              case GRID:
                for(int i:new int[]{-9,2})for(int j:new int[]{-9,2})c.drawRoundRect(i,j,i+7,j+7,2,2,p);break;
              case PAD:
                k.moveTo(-5,3);k.lineTo(-8,6);k.cubicTo(-13,10,-10,-4,-8,-6);k.quadTo(-6,-8,-3,-7);
                k.lineTo(3,-7);k.quadTo(6,-8,8,-6);k.cubicTo(10,-4,13,10,8,6);k.lineTo(5,3);k.close();c.drawPath(k,p);
                c.drawLine(-6,-1,-2,-1,p);c.drawLine(-4,-3,-4,1,p);c.drawPoint(3,0,p);c.drawPoint(6,-3,p);break;
              case STAR:
                for(int i=0;i<10;i++){
                    double a=Math.PI*(i*.2-.5);float r=i%2==0?10:5.35f;
                    float x=r*(float)Math.cos(a),y=r*(float)Math.sin(a);if(i==0)k.moveTo(x,y);else k.lineTo(x,y);
                }
                k.close();if(filled)p.setStyle(Paint.Style.FILL_AND_STROKE);c.drawPath(k,p);break;
              case SEARCH:c.drawCircle(-2,-2,7,p);c.drawLine(3.2f,3.2f,9,9,p);break;
              case BACK:c.drawLine(-8,0,9,0,p);k.moveTo(-1,-7);k.lineTo(-8,0);k.lineTo(-1,7);c.drawPath(k,p);break;
              case UP:c.drawLine(-7,7,6,-6,p);k.moveTo(-4,-6);k.lineTo(6,-6);k.lineTo(6,4);c.drawPath(k,p);break;
            }
        }
    }
    void say(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    void recent(){
        ArrayList<Item> order=new ArrayList<>();
        for(Item i:catalog)if(visible(i)&&prefs.contains("last/"+i.key))order.add(i);
        order.sort((a,b)->Long.compare(prefs.getLong("last/"+b.key,0),prefs.getLong("last/"+a.key,0)));
        AlertDialog.Builder history=new AlertDialog.Builder(this).setTitle("Недавние").setNegativeButton("Закрыть",null);
        if(order.isEmpty())history.setMessage("Здесь появятся приложения и игры. Удерживай их карточки, чтобы создать ярлык.");
        else{
            String[] labels=new String[order.size()];
            for(int j=0;j<labels.length;j++)labels[j]=order.get(j).title;
            history.setItems(labels,(d,j)->open(order.get(j))).setNeutralButton("Очистить список",(d,j)->{
                SharedPreferences.Editor e=prefs.edit();for(Item x:order)e.remove("last/"+x.key);e.apply();
            });
        }
        history.show();
    }
    void options(View v,Item i){
        if(i.section==3||i.section==4)return;
        v.setOnLongClickListener(x->{
            android.content.pm.ShortcutManager m=getSystemService(android.content.pm.ShortcutManager.class);
            AlertDialog.Builder dialog=new AlertDialog.Builder(this).setTitle(i.title).setMessage(i.desc+"\nОткрытий из меню · "+prefs.getInt("runs/"+i.key,0)+"\nНа экране · "+WintrDock.duration(prefs.getLong("spent/"+i.key,0))).setNegativeButton("Закрыть",null).setPositiveButton("Открыть",(d,w)->open(i));
            if(m!=null&&m.isRequestPinShortcutSupported())dialog.setNeutralButton("Ярлык",(d,w)->{
                try{
                    Intent go=new Intent(this,Home.class).setAction("dev.wintr.suite.OPEN").putExtra("module",i.key);
                    ShortcutInfo info=new ShortcutInfo.Builder(this,"one/"+i.key).setShortLabel(i.title)
                        .setIcon(Icon.createWithResource(this,i.icon==0?R.drawable.wintr_one:i.icon)).setIntent(go).build();
                    m.requestPinShortcut(info,null);
                }catch(RuntimeException err){say("Лаунчер не принял ярлык");}
            });
            dialog.show();return true;
        });
    }
    void remember(Item i){
        if(!prefs.getBoolean("history",true))return;
        prefs.edit().putLong("last/"+i.key,System.currentTimeMillis()).putInt("runs/"+i.key,1+prefs.getInt("runs/"+i.key,0)).apply();
    }
    void open(Item i){
        if(searching)getSystemService(InputMethodManager.class).hideSoftInputFromWindow(root.getWindowToken(),0);
        String k=i.key;
        try{
            if(host!=null&&host.delegate(this,i)){remember(i);return;}
            if(k.equals("tools")){WinterTools.open(this);remember(i);return;}
            if(k.startsWith("@")){launchOther(i);return;}
            if(k.endsWith(".html")){startActivity(new Intent(this,Document.class).putExtra("file",k).putExtra("label",i.title));remember(i);return;}
            if(i.section==4){
                pending=k;startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("application/octet-stream").putExtra(Intent.EXTRA_TITLE,k),304);return;
            }
            if((k.startsWith("dev.iwinter.")||k.contains(".browser."))&&!Arrays.asList(Build.SUPPORTED_ABIS).contains("arm64-v8a")){
                say(i.title+" требует устройство ARM64");return;
            }
            startActivity(new Intent().setClassName(this,k));remember(i);
        }catch(ActivityNotFoundException|SecurityException ex){say("Не удалось открыть «"+i.title+"»");}
    }
    void launchOther(Item item){
        String pkg=item.key.substring(1);PackageManager pm=getPackageManager();
        for(ResolveInfo info:pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)){
            String app=info.activityInfo.packageName;
            if(pkg.contains(".")?!app.equals(pkg):!norm(info.loadLabel(pm).toString()).equals(pkg))continue;
            Intent i=pm.getLaunchIntentForPackage(app);if(i!=null){startActivity(i);return;}
        }
        new AlertDialog.Builder(this).setTitle(item.title).setMessage("Это отдельное приложение. Установи его на телефон, чтобы запускать отсюда. Учётная запись и данные останутся в этом приложении.").setPositiveButton("Понятно",null).show();
    }
    protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(WinterTools.result(this,request,result,data))return;
        if(request!=304||result!=RESULT_OK||pending==null||data==null||data.getData()==null)return;
        String file=pending;pending=null;Uri uri=data.getData();
        new Thread(()->{
            try(InputStream in=getAssets().open(file);OutputStream out=getContentResolver().openOutputStream(uri,"wt")){
                if(out==null)throw new IOException();
                byte[] buf=new byte[32768];for(int n;(n=in.read(buf))!=-1;)out.write(buf,0,n);
            }catch(Exception e){runOnUiThread(()->say("Не удалось сохранить файл"));return;}
            runOnUiThread(()->say("Сохранено · "+file));
        }).start();
    }
}
