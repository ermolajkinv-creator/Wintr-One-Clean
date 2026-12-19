package com.nachofarm.farm;

import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.opengl.GLSurfaceView;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;
import com.nachofarm.game.FarmActivity;

/** Both displays share FarmView's clock, navigation, actions, dialogs and save data. */
public final class FarmDisplay extends FrameLayout {
    static final float BASE=66, TILT=.76f;
    static float depth(float y){return (y-BASE)/TILT;}
    static float ground(float z){return BASE+TILT*z;}
    private final FarmActivity activity;
    private final FarmView game;
    private final TextView mode,book,prev,next,go,twin;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private FarmScene scene;
    private GLSurfaceView gl;
    private int focus=-1;
    private float turn, start;
    private boolean started;
    private static final int CREAM=0xfffff2cf, DARK=0xff173e3c, MINT=0xffa4efc6, GOLD=0xffffcb6a;
    private static final String[] TRAITS={
        "Узнаёт шорох конфет за три дома", "Спит в коробках от наушников",
        "Оставляет лапки на свежем снегу", "Охотится за молочной пенкой",
        "Прячет кисточки под подушкой", "Любит наблюдать за созвездиями",
        "Обходит все грядки до завтрака", "Собирает самые мягкие пледы"
    };
    public FarmDisplay(FarmActivity a,FarmView v){
        super(a);
        activity=a;game=v;v.display=this;
        addView(v);
        book=button("Коты  ▾",MINT,()->{if(focus>=0)close();else show(CatCatalog.restoreId(a.a().getInt("lastCatCard",2*CatCatalog.FIRST_NEW)));});
        mode=button("3D",GOLD,()->switchMode(!is3D()));
        mode.setContentDescription("Перейти в 3D");
        prev=button("‹",CREAM,()->step(-1));
        next=button("›",CREAM,()->step(1));
        prev.setContentDescription("Предыдущий кот");next.setContentDescription("Следующий кот");
        twin=button("",MINT,()->show((focus+CatCatalog.CATS.size())%CatCatalog.TOTAL_CATS));
        go=button("К коту",GOLD,this::visit);
        close();
        if(a.a().getBoolean("farm3D",false))switchMode(true);
    }
    private TextView button(String title,int color,Runnable click){
        TextView b=new TextView(activity);
        b.setGravity(Gravity.CENTER);b.setText(title);b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(DARK); b.setSingleLine(true);b.setIncludeFontPadding(false);
        GradientDrawable bg=new GradientDrawable();bg.setColor(color);
        b.setBackground(bg);
        b.setOnClickListener(v->click.run());
        b.setFocusable(true);
        addView(b,new LayoutParams(1,1));
        return b;
    }
    private void place(TextView b,float x,float y,float w,float h,float font){
        float scale=game.e0;
        int left=Math.round(game.f0+x*scale),top=Math.round(y*scale);
        int width=Math.round(w*scale),height=Math.round(h*scale);
        b.setTextSize(TypedValue.COMPLEX_UNIT_PX,font*scale);
        ((GradientDrawable)b.getBackground()).setCornerRadius(Math.min(17,h*.32f)*scale);
        b.measure(MeasureSpec.makeMeasureSpec(width,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(height,MeasureSpec.EXACTLY));
        b.layout(left,top,left+width,top+height);
    }
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
        super.onLayout(changed,l,t,r,b);
        place(book,36,23,121,41,20);place(mode,462,23,78,41,20);
        if(focus>=0) {
            float cy=getHeight()*.5f/game.e0;
            place(prev,63,cy+100,67,61,40);place(next,332,cy+100,67,61,40);
            place(go,140,cy+100,182,61,21);
            place(twin,63,cy+33,336,50,17);
        }
    }
    private void show(int i){
        focus=i<0?CatCatalog.FIRST_NEW:i;
        turn=-.2f;
        book.setText("‹  Ферма");
        int kind=CatCatalog.catalogIndex(focus);
        twin.setText(focus==kind?"Кот № 1    ⇄    Выбрать № 2":"Кот № 2    ⇄    Выбрать № 1");
        go.setText(focus==game.a.j?"Спутник":game.a.o[focus]>0?"В спальню":"К коту");
        for(TextView v:new TextView[]{go,prev,next,twin})v.setVisibility(VISIBLE);
        activity.a().edit().putInt("lastCatCard",CatCatalog.saveId(focus)).apply();
        requestLayout();game.invalidate();
    }
    private void step(int n){
        int count=CatCatalog.CATS.size();
        show(focus/count*count+(focus+n+count)%count);
    }
    private void close(){
        book.setText("Коты  ▾");focus=-1;
        for(TextView v:new TextView[]{go,prev,next,twin})v.setVisibility(GONE);
        game.invalidate();
    }
    public boolean back(){if(focus<0)return false;close();return true;}
    private void visit(){
        int id=focus;
        close();
        TypeUpperC spot=game.o.get(id);
        if(game.a.j==id){game.w(spot);return;}
        if(game.a.o[id]>0)spot=game.v;
        if(!game.A(new PointF(spot.b,spot.c),spot))game.u("Не удалось найти путь",SystemClock.uptimeMillis());
        else {game.l0=SystemClock.uptimeMillis()+2100;game.k0="Идём к питомцу · "+CatCatalog.NAMES.get(CatCatalog.catalogIndex(id));}
    }
    public void resumeScene(){started=true;if(gl!=null)gl.onResume();}
    public void pauseScene(){started=false;if(gl!=null)gl.onPause();}
    boolean is3D(){return gl!=null;}
    private void switchMode(boolean useGL){
        if(useGL==is3D())return;
        if(useGL){
            gl=new GLSurfaceView(activity);
            gl.setEGLContextClientVersion(2);
            gl.setEGLConfigChooser(8,8,8,0,16,0);
            scene=new FarmScene(game,()->post(()->{
                switchMode(false);
                Toast.makeText(activity,"Не удалось открыть 3D. Включён вид 2D.",Toast.LENGTH_SHORT).show();
            }));
            gl.setRenderer(scene);
            gl.setRenderMode(GLSurfaceView.RENDERMODE_WHEN_DIRTY);
            addView(gl,0,new LayoutParams(-1,-1));
            if(!started)gl.onPause();
        }else{
            if(started)gl.onPause();
            removeView(gl);gl=null;scene=null;
        }
        mode.setText(useGL?"2D":"3D");
        mode.setContentDescription(useGL?"Перейти в 2D":"Перейти в 3D");
        activity.a().edit().putBoolean("farm3D",useGL).apply();
        game.invalidate();
    }
    boolean browsing(){return focus>=0;}
    boolean gesture(MotionEvent event) {
        if(focus<0)return false;
        int action=event.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN)start=event.getX();
        if(action==MotionEvent.ACTION_MOVE&&is3D()){
            turn+=(event.getX()-start)*.011f/game.e0;
            start=event.getX();game.invalidate();
        }
        if(!is3D()&&action==MotionEvent.ACTION_UP && Math.abs(start-event.getX())>70*game.e0)
            step(event.getX()<start?1:-1);
        return true;
    }
    boolean renderScene(Canvas c,long t,long now,boolean night){
        if(!is3D()&&focus<0)return false;
        if(gl!=null){
            scene.frame=new FarmScene.Frame(game,t,now,night,focus,turn);
            gl.requestRender();
        }
        if(focus>=0)card(c);
        else{
            c.save();c.translate(game.f0,game.g0);c.scale(game.e0,game.e0);
            c.save();c.translate(-(game.o()+game.h0),0);
            for(Object item:game.F) {
                TypeUpperC target=(TypeUpperC)item;
                if(target.b<game.o()-120 || target.b>game.o()+getWidth()/game.e0+120)continue;
                String label=station(target,now);
                float y=target.d==TypeUpperD.PLOT?target.a.bottom-13:target.a.bottom-5;
                game.q(c,target.b,ground(y),target.d==TypeUpperD.PLOT?107:123,label,CREAM,14);
            }
            game.q(c,game.l,ground(game.k.bottom),"Калитка".length()*13,"Калитка",CREAM,14);
            if(game.c0){
                paint.setColor(CREAM);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(3);
                c.drawOval(game.V-11,ground(game.W)-6,game.V+11,ground(game.W)+6,paint);
                paint.setStyle(Paint.Style.FILL);
            }
            c.restore();
            paint.setColor(0xeaffefc4);c.drawRoundRect(27,485,933,540,19,19,paint);
            game.d(c,t);c.restore();
            c.save();c.translate(game.f0,0);c.scale(game.e0,game.e0);game.n(c,now,night);c.restore();
        }
        game.postInvalidateDelayed(focus>=0?(is3D()?33:260):game.c0?16:100);
        return true;
    }
    private String station(TypeUpperC spot,long now) {
        switch(spot.d){
            case PLOT:
                if(spot.e==4&&game.a.e<1 ||spot.e==5&&game.a.e<3)return spot.e==4?"Заказ ×1":"Заказ ×3";
                long end=game.a.a[spot.e];
                return end==0?"Посадить":end<=now?"Собрать":FarmView.t(end-now)+" с";
            case KITCHEN:return "Кухня";
            case DELIVERY:return "Заказы";
            case SLEEP:return "Сон-центр";
            case FISH:return "Рыбалка";
            case ORCHARD:return "Сад";
            case SALON:return "Салон";
            case PHOTO:return "Фотоуголок";
            case SHOP:return "Лавка";
            case SUMMER:return "Фонарик";
            case PICNIC:return "Пикник";
            default:return "Корзина";
        }
    }
    private void text(Canvas c,String s,float x,float y,float size,int color){
        paint.setTextSize(size);paint.setColor(color);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        c.drawText(s,x,y,paint);
    }
    private void card(Canvas c){
        if(!is3D())c.drawColor(0xff174242);
        float scale=game.e0,center=getWidth()*.687f,cy=getHeight()*.5f;
        int kind=CatCatalog.catalogIndex(focus);
        c.save();c.translate(game.f0,cy);c.scale(scale,scale);
        paint.setColor(0xff103432);c.drawRoundRect(34,-194,428,194,35,35,paint);
        text(c,(kind>=CatCatalog.FIRST_NEW?"НОВИНКА   /   ":"КОТЫ   /   ")+(kind+1)+" из "+CatCatalog.CATS.size(),64,-140,17,GOLD);
        String name=CatCatalog.NAMES.get(kind);
        text(c,name,63,-82,name.length()>14?29:42,CREAM);
        text(c,kind>=CatCatalog.FIRST_NEW?TRAITS[kind-CatCatalog.FIRST_NEW]:game.a.u[focus]?"Портрет уже в альбоме":"Сфотографируй в фотоуголке",64,-47,17,MINT);
        text(c,"Дружба    "+game.a.m[focus]+" / 20",64,1,20,CREAM);
        for(int i=0;i<20;i++){
            paint.setColor(i<game.a.m[focus]?GOLD:0xff386361);
            c.drawRoundRect(219+9*i,-10,226+9*i,2,3,3,paint);
        }
        c.restore();
        c.save();c.translate(center,cy);c.scale(scale,scale);
        if(!is3D()){
            paint.setColor(GOLD);c.drawOval(-185,117,185,173,paint);
            Bitmap sprite=(Bitmap)game.h.get(kind);
            float ratio=Math.min(340f/sprite.getHeight(),374f/sprite.getWidth());
            float w=sprite.getWidth()*ratio,h=sprite.getHeight()*ratio;
            c.drawBitmap(sprite,null,new RectF(-w*.5f,143-h,w*.5f,143),paint);
        }
        paint.setTextAlign(Paint.Align.CENTER);
        text(c,is3D()?"Проведи пальцем, чтобы повернуть":"Смахни, чтобы сменить кота",0,cy/scale-29,17,MINT);
        paint.setTextAlign(Paint.Align.LEFT);c.restore();
    }
}
