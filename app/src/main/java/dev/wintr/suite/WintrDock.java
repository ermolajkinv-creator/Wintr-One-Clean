package dev.wintr.suite;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.util.ArrayList;
import static dev.wintr.suite.Home.*;

/** Part of the current window. No overlay service, accessibility service or special permission. */
public final class WintrDock implements Application.ActivityLifecycleCallbacks {
    public static final String RETURN="dev.wintr.suite.CATALOG";
    static final String EXTRA="target";
    private static final java.util.WeakHashMap<Activity,Long> active=new java.util.WeakHashMap<>();
    static String duration(long millis){
        long seconds=millis/1000;
        if(seconds<60)return seconds+" сек";
        if(seconds<3600)return seconds/60+" мин";
        return seconds/3600+" ч "+(seconds/60)%60+" мин";
    }
    private static long elapsed(Activity a){
        Long t=active.get(a);
        return t==null?0:Math.max(0,android.os.SystemClock.elapsedRealtime()-t);
    }
    static SharedPreferences settings(Context c){return c.getSharedPreferences("one.home",0);}
    private static String key(Activity a){
        if(a instanceof Home)return null;
        if(a instanceof Document)return a.getIntent().getStringExtra("file");
        String name=a.getClass().getName();
        if(name.startsWith("dev.iwinter.panel."))return "dev.iwinter.panel.MainActivity";
        for(Item i:catalog)if(i.key.equals(name))return name;
        return null;
    }
    static String title(String key){
        for(Item i:catalog)if(i.key.equals(key))return i.title;
        return "TerraOne";
    }
    private static boolean alive(Activity a){return !a.isFinishing()&&!a.isDestroyed();}
    @Override public void onActivityResumed(Activity a){
        String key=key(a);
        if(key==null || a.getIntent().hasCategory(Intent.CATEGORY_HOME))return;
        if(settings(a).getBoolean("history",true))active.put(a,android.os.SystemClock.elapsedRealtime());
        View root=a.getWindow().getDecorView();
        if(!(root instanceof FrameLayout))return;
        FrameLayout host=(FrameLayout)root;
        host.post(()->{
            if(!alive(a)||!host.isAttachedToWindow())return;
            for(int i=0;i<host.getChildCount();i++){
                if(host.getChildAt(i) instanceof Handle){
                    Handle h=(Handle)host.getChildAt(i);
                    h.bringToFront();h.place();return;
                }
            }
            View shade=new View(a);
            shade.setBackgroundColor(0x58090819);
            shade.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            shade.setVisibility(View.GONE);
            host.addView(shade,new FrameLayout.LayoutParams(-1,-1));
            Handle h=new Handle(a,key,host,shade);
            int size=h.px(48);
            host.addView(h,new FrameLayout.LayoutParams(size,size,Gravity.LEFT|Gravity.TOP));
            // Yulik is a bundled module. Offer the story challenge once per visit,
            // leaving the cat itself playable and the normal launch path unchanged.
            if("com.yulik.game.MainActivity".equals(key) && a.getIntent().getBooleanExtra("sudo.desk",false)
                    && !a.getIntent().getBooleanExtra("sudo.tape.played",false)){
                a.getIntent().putExtra("sudo.tape.played",true);
                new CatMelody(a).show();
            }
        });
    }
    public void onActivityCreated(Activity a,Bundle b){}
    public void onActivityStarted(Activity a){}
    public void onActivityPaused(Activity a){
        String k=key(a);long ms=elapsed(a);active.remove(a);
        if(k!=null&&ms>0&&settings(a).getBoolean("history",true)){
            SharedPreferences p=settings(a);
            p.edit().putLong("spent/"+k,p.getLong("spent/"+k,0)+ms).apply();
        }
    }
    public void onActivityStopped(Activity a){}
    public void onActivitySaveInstanceState(Activity a,Bundle b){}
    public void onActivityDestroyed(Activity a){}

    static void jump(Activity a,String target){
        Runnable leave=()->{
            if(!alive(a))return;
            Intent i=new Intent(a,Home.class).setAction(RETURN).putExtra(EXTRA,target)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
            if(a.isTaskRoot())i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            a.startActivity(i);
            a.finish();
        };
        if(a instanceof dev.sever.polarnight.Game)
            ((dev.sever.polarnight.Game)a).beforeLeaving(leave);
        else leave.run();
    }

    private static final class Handle extends View implements View.OnLayoutChangeListener {
        final Activity activity;
        final FrameLayout host;
        final View shade;
        final String key;
        final SharedPreferences preferences;
        final Drawable mark;
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        final int slop;
        float startX,startY,originX,originY;
        boolean moving;
        int left,right,top,bottom;
        Handle(Activity a,String key,FrameLayout host,View shade){
            super(a);
            this.shade=shade;this.activity=a;this.key=key;this.host=host;
            preferences=settings(a);mark=a.getDrawable(R.drawable.wintr_one).mutate();
            slop=ViewConfiguration.get(a).getScaledTouchSlop();
            boolean visiting=a.getIntent().getBooleanExtra("sudo.desk",false);
            setContentDescription(visiting?"Вернуться в SUDO":"В каталог TerraOne");
            setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_NONE);
            setFocusable(true);
            setElevation(px(8));setTranslationZ(px(18));
            setOnClickListener(v->{
                if(visiting)a.finish();
                else jump(a,"");
            });
            setOnLongClickListener(v->{new Panel(a,key,this::place).open();return true;});
        }
        int px(int dp){return Math.round(dp*getResources().getDisplayMetrics().density);}
        @Override public CharSequence getAccessibilityClassName(){return Button.class.getName();}
        @Override protected void onAttachedToWindow(){
            super.onAttachedToWindow();host.addOnLayoutChangeListener(this);post(this::place);
        }
        @Override protected void onDetachedFromWindow(){
            host.removeOnLayoutChangeListener(this);super.onDetachedFromWindow();
        }
        public void onLayoutChange(View v,int l,int t,int r,int b,int ol,int ot,int or,int ob){place();}
        @Override public WindowInsets onApplyWindowInsets(WindowInsets i){post(this::place);return i;}
        void place(){
            if(!isAttachedToWindow()||moving)return;
            shade.setVisibility(preferences.getBoolean("night/"+key,false)&&!activity.isInPictureInPictureMode()?VISIBLE:GONE);
            setVisibility(activity.isInPictureInPictureMode()?INVISIBLE:VISIBLE);
            WindowInsets in=host.getRootWindowInsets();
            int l=0,r=0,t=0,b=0;
            if(in!=null){
                l=in.getSystemWindowInsetLeft();r=in.getSystemWindowInsetRight();
                t=in.getSystemWindowInsetTop();b=in.getSystemWindowInsetBottom();
                DisplayCutout cut=in.getDisplayCutout();
                if(cut!=null){
                    l=Math.max(l,cut.getSafeInsetLeft());r=Math.max(r,cut.getSafeInsetRight());
                    t=Math.max(t,cut.getSafeInsetTop());b=Math.max(b,cut.getSafeInsetBottom());
                }
            }
            left=l;right=Math.max(left,host.getWidth()-px(48)-r);
            top=t;bottom=Math.max(top,host.getHeight()-px(48)-b);
            String layout=layoutKey();
            setX(preferences.getBoolean(layout+"right",true)?right:left);
            setY(top+preferences.getFloat(layout+"y",.13f)*(bottom-top));
            setAlpha(preferences.getBoolean("dock.dim",false)?.56f:.92f);
        }
        String layoutKey(){return host.getWidth()>host.getHeight()?"land/":"port/";}
        @Override public boolean onTouchEvent(MotionEvent e){
            float dx=e.getRawX()-startX,dy=e.getRawY()-startY;
            switch(e.getActionMasked()){
                case MotionEvent.ACTION_DOWN:
                    moving=false;startX=e.getRawX();startY=e.getRawY();
                    originX=getX();originY=getY();setAlpha(1);break;
                case MotionEvent.ACTION_MOVE:
                    if(!moving&&dx*dx+dy*dy>slop*slop){
                        moving=true;
                        MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(MotionEvent.ACTION_CANCEL);
                        super.onTouchEvent(cancel);cancel.recycle();
                    }
                    if(moving){
                        setX(Math.max(left,Math.min(right,originX+dx)));
                        setY(Math.max(top,Math.min(bottom,originY+dy)));return true;
                    }
                    break;
                case MotionEvent.ACTION_UP:
                    if(moving){
                        String layout=layoutKey();
                        preferences.edit().putBoolean(layout+"right",getX()>(left+right)*.5f)
                            .putFloat(layout+"y",(getY()-top)/Math.max(1,bottom-top)).apply();
                        moving=false;place();return true;
                    }
                    place();break;
                case MotionEvent.ACTION_CANCEL:moving=false;place();break;
            }
            return super.onTouchEvent(e);
        }
        @Override protected void onDraw(Canvas c){
            float x=getWidth()*.5f,y=getHeight()*.5f;
            int radius=px(19);
            paint.setStyle(Paint.Style.FILL);paint.setColor(0xff211e34);
            c.drawCircle(x,y,radius,paint);
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(px(1));paint.setColor(0xffc7bcff);
            c.drawCircle(x,y,radius,paint);
            if(activity.getIntent().getBooleanExtra("sudo.desk",false)){
                paint.setStrokeWidth(px(2));paint.setStrokeCap(Paint.Cap.ROUND);
                c.drawLine(x-px(8),y,x+px(8),y,paint);
                c.drawLine(x-px(8),y,x-px(2),y-px(6),paint);
                c.drawLine(x-px(8),y,x-px(2),y+px(6),paint);
                return;
            }
            int s=px(13);
            mark.setBounds((int)x-s,(int)y-s,(int)x+s,(int)y+s);mark.draw(c);
        }
    }

    static final class Panel {
        final Activity a;
        final String key;
        final Runnable update;
        final SharedPreferences prefs;
        final Dialog dialog;
        final LinearLayout body;
        Panel(Activity a,String key,Runnable update){
            this.a=a;this.key=key;this.update=update;
            prefs=settings(a);
            dialog=new Dialog(a,android.R.style.Theme_Material_Dialog_NoActionBar);
            ScrollView scroll=new ScrollView(a);
            body=new LinearLayout(a);body.setOrientation(LinearLayout.VERTICAL);
            body.setPadding(d(17),d(14),d(17),d(18));
            scroll.addView(body);scroll.setBackground(round(BG,26));scroll.setClipToOutline(true);
            dialog.setContentView(scroll);
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dialog.setCanceledOnTouchOutside(true);
        }
        int d(int n){return Math.round(n*a.getResources().getDisplayMetrics().density);}
        GradientDrawable round(int color,int r){
            GradientDrawable bg=new GradientDrawable();bg.setColor(color);bg.setCornerRadius(d(r));return bg;
        }
        TextView text(String title,int size,int color){
            TextView t=new TextView(a);t.setText(title);t.setTextSize(size);t.setTextColor(color);
            t.setPadding(d(13),d(9),d(13),d(9));t.setGravity(Gravity.CENTER_VERTICAL);return t;
        }
        void section(String s){body.addView(text(s,13,SOFT));}
        void action(String name,boolean primary,Runnable work){
            TextView v=text(name,16,primary?INK:LIGHT);v.setMinHeight(d(48));
            v.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x447f7199),round(primary?LILAC:CARD,15),round(-1,15)));
            v.setOnClickListener(x->{dialog.dismiss();work.run();});
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=d(6);
            body.addView(v,p);
        }
        void toggle(String name,String pref,boolean def){
            Switch v=new Switch(a);v.setText(name);v.setTextColor(LIGHT);v.setTextSize(15);
            v.setMinHeight(d(48));v.setPadding(d(12),0,d(9),0);v.setSwitchPadding(d(8));
            v.setChecked(prefs.getBoolean(pref,def));
            v.setOnCheckedChangeListener((btn,on)->{prefs.edit().putBoolean(pref,on).apply();update.run();});
            body.addView(v,-1,-2);
        }
        void open(){
            LinearLayout row=new LinearLayout(a);row.setGravity(Gravity.CENTER_VERTICAL);
            TextView caption=text(key==null?"TerraOne":title(key),21,LIGHT);
            caption.setTypeface(Typeface.create(caption.getResources().getFont(dev.wintr.suite.R.font.terra_family),500,false));
            row.addView(caption,new LinearLayout.LayoutParams(0,-2,1));
            TextView close=text("×",24,LILAC);close.setGravity(Gravity.CENTER);close.setContentDescription("Закрыть меню");
            close.setOnClickListener(v->dialog.dismiss());row.addView(close,d(48),d(48));body.addView(row);
            if(key!=null){
                if(prefs.getBoolean("history",true)){
                    long now=elapsed(a);
                    section("Сейчас "+duration(now)+"    ·    Всего "+duration(now+prefs.getLong("spent/"+key,0)));
                }
                boolean visiting=a.getIntent().getBooleanExtra("sudo.desk",false);
                if(visiting)action("‹   К парте в SUDO",true,a::finish);
                action("‹   Вернуться в каталог",!visiting,()->jump(a,""));
                if("com.yulik.game.MainActivity".equals(key))
                    action("♫   Повтори мелодию Юлика",false,()->new CatMelody(a).show());
                if(!Wave.KEY.equals(key)){
                    LinearLayout.LayoutParams music=new LinearLayout.LayoutParams(-1,-2);music.topMargin=d(6);
                    body.addView(new Wave.Strip(a,true,()->{dialog.dismiss();jump(a,Wave.KEY);}),music);
                }
                action("＋   Быстрая заметка",false,()->Notebook.edit(a,key,null,()->{}));
                action("Открыть блокнот",false,()->jump(a,Notebook.class.getName()));
                toggle("В избранном","pin/"+key,false);
                toggle("Приглушить экран здесь","night/"+key,false);
                action("Поиск по коллекции",false,()->jump(a,"search"));
                ArrayList<Item> choices=new ArrayList<>();
                for(Item i:catalog){
                    if(i.key.equals(key)||Wave.KEY.equals(i.key)||i.section==3||i.section==4||i.key.equals(Notebook.class.getName()))continue;
                    if(prefs.getBoolean("pin/"+i.key,false)||prefs.contains("last/"+i.key))choices.add(i);
                }
                choices.sort((x,y)->Long.compare(prefs.getLong("last/"+y.key,0),prefs.getLong("last/"+x.key,0)));
                choices.sort((x,y)->Boolean.compare(prefs.getBoolean("pin/"+y.key,false),prefs.getBoolean("pin/"+x.key,false)));
                if(!choices.isEmpty())section("Избранное и недавние");
                for(Item i:choices.subList(0,Math.min(5,choices.size())))
                    action((prefs.getBoolean("pin/"+i.key,false)?"★   ":"↗   ")+i.title,false,()->jump(a,i.key));
                action("Всё избранное",false,()->jump(a,"favorites"));
            }else{
                section("Каталог");
                toggle("Сортировка по алфавиту","alpha",false);
                toggle("Показывать внешние приложения","external",true);
                toggle("Запоминать последнюю вкладку","resumeTab",true);
                toggle("История запусков","history",true);
                action("Очистить историю и счётчики",false,()->new AlertDialog.Builder(a)
                    .setTitle("Очистить историю и счётчики?").setMessage("Избранное и игровые сохранения останутся.")
                    .setNegativeButton("Отмена",null).setPositiveButton("Очистить",(d,w)->{
                        SharedPreferences.Editor e=prefs.edit();
                        for(Item i:catalog)e.remove("runs/"+i.key).remove("last/"+i.key).remove("spent/"+i.key);
                        e.apply();update.run();
                    }).show());
            }
            section("Кнопка у края · перетащи в удобное место. Нажми для выхода или удерживай для меню.");
            toggle("Полупрозрачная кнопка","dock.dim",false);
            action("Вернуть кнопку вправо",false,()->{
                prefs.edit().remove("land/right").remove("land/y").remove("port/right").remove("port/y").apply();update.run();
            });
            dialog.show();
            dialog.getWindow().setLayout(Math.min(d(408),a.getResources().getDisplayMetrics().widthPixels-d(30)),-2);
        }
    }
}
