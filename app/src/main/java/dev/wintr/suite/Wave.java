package dev.wintr.suite;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.OpenableColumns;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import java.util.*;

import static dev.wintr.suite.Home.*;
import static dev.wintr.suite.WaveQueue.Track;
import static dev.wintr.suite.WaveLibrary.*;

public final class Wave extends Desk {
    static final int MINT=0xff91f7d8;
    private static final int PICK_AUDIO=431;
    static final String KEY="dev.wintr.suite.Wave";

    /** Compact shared player. It polls only while visible, including in modal windows. */
    static final class Strip extends LinearLayout implements Runnable {
        final TextView label;
        final ImageButton play;
        final boolean always;
        int d(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
        Strip(Activity a,boolean always,Runnable open){
            super(a);this.always=always;
            setGravity(Gravity.CENTER_VERTICAL);setPadding(d(12),d(4),d(3),d(4));
            GradientDrawable bg=new GradientDrawable();bg.setColor(0xff183030);bg.setCornerRadius(d(17));setBackground(bg);
            ImageView mark=new ImageView(a);mark.setImageResource(R.drawable.wave_mark);mark.setColorFilter(MINT);
            addView(mark,d(24),d(24));
            label=new TextView(a);label.setTextColor(MINT);label.setTextSize(15);label.setSingleLine();
            label.setPadding(d(9),0,d(5),0);label.setEllipsize(TextUtils.TruncateAt.END);
            addView(label,new LayoutParams(0,-2,1));setOnClickListener(v->open.run());
            play=control(a,android.R.drawable.ic_media_play,"Воспроизвести","toggle");
            control(a,android.R.drawable.ic_media_next,"Следующий трек","next");
            update();
        }
        ImageButton control(Activity a,int icon,String desc,String action){
            ImageButton b=new ImageButton(a);b.setImageResource(icon);b.setColorFilter(MINT);b.setBackgroundColor(Color.TRANSPARENT);
            b.setContentDescription(desc);b.setOnClickListener(v->{WaveService.send(a,action);update();});
            addView(b,d(48),d(48));return b;
        }
        void update(){
            WaveService s=WaveService.live;
            int state=s==null?0:s.playing||s.loading?2:1;
            String name=state==0?"Wintr Wave":s.current.title;
            if(state==0&&!always){setVisibility(GONE);return;}
            setVisibility(VISIBLE);
            if(!name.contentEquals(label.getText()))label.setText(name);
            if(!Integer.valueOf(state).equals(play.getTag())){
                play.setImageResource(state==2?android.R.drawable.ic_media_pause:android.R.drawable.ic_media_play);
                play.setContentDescription(state==2?"Пауза":"Воспроизвести");play.setTag(state);
            }
        }
        public void run(){update();if(isAttachedToWindow()&&getWindowVisibility()==VISIBLE)postDelayed(this,800);}
        protected void onWindowVisibilityChanged(int vis){
            super.onWindowVisibilityChanged(vis);removeCallbacks(this);
            if(vis==VISIBLE)post(this);
        }
        protected void onDetachedFromWindow(){removeCallbacks(this);super.onDetachedFromWindow();}
    }
    private WaveCover art;
    private TextView title, caption, play, times, modeBtn, timerBtn, badge;
    private LinearLayout playlist;
    private SeekBar progress;
    private WaveQueue queue;
    private String shown;
    private boolean seeking,active,importing;
    private final Runnable changed=this::render;
    private final Runnable tick=new Runnable(){
        public void run(){
            syncTime();
            if(active)progress.postDelayed(this,500);
        }
    };
    private void add(LinearLayout row,View v,int weight){
        row.addView(v,new LinearLayout.LayoutParams(0,-2,weight));
    }
    private LinearLayout row(){
        LinearLayout l=new LinearLayout(this);l.setGravity(Gravity.CENTER_VERTICAL);return l;
    }
    private void gap(LinearLayout l){l.addView(new Space(this),d(8),1);}
    private TextView icon(int icon,String desc,int color,Runnable onClick){
        TextView v=btn("",false,onClick);v.setBackground(bg(color));v.setPadding(0,0,0,0);
        v.setContentDescription(desc);paintIcon(v,icon,color==MINT?INK:LIGHT);return v;
    }
    private void paintIcon(TextView v,int icon,int tint){
        android.graphics.drawable.Drawable art=getDrawable(icon).mutate();
        art.setTint(tint);art.setBounds(0,0,d(29),d(29));
        v.setCompoundDrawables(art,null,null,null);
        v.setPadding((v.getLayoutParams()!=null?v.getLayoutParams().width:d(50))/2-d(29)/2,0,0,0);
    }
    private TextView line(String text,int size,int tint,boolean strong){
        TextView t=txt(text,size,tint,strong);t.setSingleLine();t.setEllipsize(TextUtils.TruncateAt.END);return t;
    }

    @Override public void onCreate(Bundle b){
        super.onCreate(b);openPage("Wintr Wave",MINT);
        queue=read(this);
        FrameLayout frame=new FrameLayout(this);
        frame.setBackground(bg(CARD));frame.setClipToOutline(true);
        art=new WaveCover(this);frame.addView(art,-1,-1);
        View shade=new View(this);
        shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0,0x03091623,0xee0c1424}));
        frame.addView(shade,-1,-1);
        LinearLayout info=group();info.setPadding(d(17),0,d(14),d(13));
        info.setGravity(Gravity.BOTTOM);
        title=line("",23,Color.WHITE,true);caption=line("",13,0xffd0dbed,false);
        info.addView(title);info.addView(caption);frame.addView(info,-1,-1);
        badge=txt("",11,MINT,true);
        badge.setBackground(bg(0xc0121a29));badge.setPadding(d(12),d(5),d(12),d(5));
        FrameLayout.LayoutParams bp=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.START);
        bp.setMargins(d(14),d(13),0,0);frame.addView(badge,bp);
        int height=Math.max(154,Math.min(240,(getResources().getConfiguration().screenWidthDp-36)/2));
        page.addView(frame,-1,d(height));space(6);
        progress=new SeekBar(this);
        progress.setContentDescription("Позиция в треке");
        progress.setProgressTintList(android.content.res.ColorStateList.valueOf(MINT));
        progress.setThumbTintList(android.content.res.ColorStateList.valueOf(MINT));
        progress.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar s){seeking=true;}
            public void onStopTrackingTouch(SeekBar s){
                seeking=false;
                if(WaveService.live!=null)WaveService.live.seek(s.getProgress());
            }
            public void onProgressChanged(SeekBar s,int value,boolean user){
                if(user)times.setText(WaveQueue.clock(value)+"   /   "+WaveQueue.clock(s.getMax()));
            }
        });
        page.addView(progress,-1,d(38));
        times=txt("",13,SOFT,false);times.setGravity(Gravity.CENTER);
        page.addView(times,-1,-2);space(7);
        LinearLayout commands=row();commands.setGravity(Gravity.CENTER);
        commands.addView(icon(android.R.drawable.ic_media_previous,"Предыдущий трек",CARD,()->WaveService.send(this,"prev")),d(50),d(50));
        gap(commands);
        play=icon(android.R.drawable.ic_media_play,"Воспроизвести",MINT,()->WaveService.send(this,"toggle"));
        commands.addView(play,d(73),d(59));gap(commands);
        commands.addView(icon(android.R.drawable.ic_media_next,"Следующий трек",CARD,()->WaveService.send(this,"next")),d(50),d(50));
        page.addView(commands,-1,-2);space(12);
        LinearLayout controls=row();
        modeBtn=btn("",false,()->{
            prefs(this).edit().putInt("mode",(mode(this)+1)%WaveQueue.MODES.length).apply();
            render();
        });
        timerBtn=btn("",false,this::timer);
        add(controls,modeBtn,1);gap(controls);add(controls,timerBtn,1);
        page.addView(controls,-1,-2);space(19);
        LinearLayout header=row();
        add(header,txt("Очередь",20,LIGHT,true),1);
        header.addView(btn("＋  Из файлов",true,this::pick));page.addView(header,-1,-2);
        space(7);playlist=group();page.addView(playlist,-1,-2);space(12);
        button("Остановить плеер",false,()->{if(WaveService.live!=null)WaveService.send(this,"stop");});
        note("Музыка продолжит играть после выхода в каталог. Удерживай W для управления в играх и приложениях.");
    }
    @Override protected void onStart(){
        super.onStart();active=true;WaveService.changed=changed;queue=read(this);shown=null;render();tick.run();
    }
    @Override protected void onStop(){
        active=false;if(WaveService.changed==changed)WaveService.changed=null;
        progress.removeCallbacks(tick);super.onStop();
    }
    private void render(){
        WaveService s=WaveService.live;
        Track t=s==null?selected(this,queue):s.current;
        boolean on=s!=null&&(s.playing||s.loading);
        badge.setText(on?(s.loading?"ЗАГРУЗКА":"СЕЙЧАС ИГРАЕТ"):s==null?"WINTR WAVE":"ПАУЗА");
        play.setContentDescription(on?"Пауза":"Воспроизвести");
        paintIcon(play,on?android.R.drawable.ic_media_pause:android.R.drawable.ic_media_play,INK);
        modeBtn.setText(WaveQueue.MODES[mode(this)]);
        if(!t.id.equals(shown)){
            shown=t.id;art.track(t.id);title.setText(t.title);caption.setText(t.caption);
            playlist.removeAllViews();
            for(int i=0;i<queue.tracks.size();i++){
                Track item=queue.tracks.get(i);
                boolean current=t.id.equals(item.id);
                LinearLayout card=row();card.setPadding(d(10),d(7),d(3),d(7));card.setMinimumHeight(d(60));
                if(current)card.setBackground(bg(0xff183030));
                TextView number=line(String.format(Locale.ROOT,"%02d",i+1),14,current?MINT:SOFT,true);
                card.addView(number,d(34),-2);
                LinearLayout info=group();
                info.addView(line(item.title,16,current?MINT:LIGHT,true));
                info.addView(line(item.imported()?"Из файлов":"Wintr Wave  •  1:00",12,SOFT,false));
                add(card,info,1);
                card.setOnClickListener(v->WaveService.send(this,"pick",item.id));
                if(item.imported()){
                    TextView remove=txt("×",23,SOFT,false);remove.setContentDescription("Убрать "+item.title);
                    remove.setGravity(17);remove.setOnClickListener(v->remove(item));card.addView(remove,d(48),d(48));
                }
                playlist.addView(card,-1,-2);
            }
        }
        syncTime();
    }
    private void syncTime(){
        WaveService s=WaveService.live;
        long remaining=s==null?0:s.deadline-SystemClock.elapsedRealtime();
        timerBtn.setText(remaining>0?"Сон  "+WaveQueue.clock(remaining+999):"Таймер сна");
        if(seeking)return;
        int duration=s==null?(selected(this,queue).imported()?0:60000):s.length;
        int position=s==null?prefs(this).getInt("position",0):s.position();
        progress.setEnabled(s!=null&&duration>0);
        progress.setMax(Math.max(1,duration));progress.setProgress(position);
        times.setText(WaveQueue.clock(position)+"   /   "+(duration>0?WaveQueue.clock(duration):"–:––"));
    }
    private void timer(){
        if(WaveService.live==null){toast("Сначала включи музыку");return;}
        new AlertDialog.Builder(this).setTitle("Остановить музыку через")
            .setItems(new String[]{"5 минут","15 минут","30 минут","1 час","2 часа","Выключить таймер"},
            (dialog,i)->{WaveService s=WaveService.live;if(s!=null)s.timer(new int[]{5,15,30,60,120,0}[i]);}).show();
    }
    private void pick(){
        if(importing){toast("Ещё добавляю треки");return;}
        try{
            startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("audio/*")
                .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION),PICK_AUDIO);
        }catch(ActivityNotFoundException e){toast("Не найдено приложение для выбора файлов");}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request!=PICK_AUDIO||result!=RESULT_OK||data==null)return;
        Set<Uri> uris=new LinkedHashSet<>();
        if(data.getData()!=null)uris.add(data.getData());
        ClipData clip=data.getClipData();
        if(clip!=null)for(int i=0;i<clip.getItemCount();i++)uris.add(clip.getItemAt(i).getUri());
        importing=true;
        io.execute(()->{
            Map<String,String> titles=new LinkedHashMap<>();
            for(Uri u:uris){
                if(u==null||!"content".equals(u.getScheme())||titles.size()>=WaveQueue.MAX)continue;
                String name="";
                try(Cursor c=getContentResolver().query(u,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
                    if(c!=null&&c.moveToFirst()&&!c.isNull(0))name=c.getString(0);
                    titles.put(u.toString(),name);
                }catch(RuntimeException ignored){}
            }
            runOnUiThread(()->{
                importing=false;
                int count=0;
                for(Map.Entry<String,String> entry:titles.entrySet()){
                    String id=entry.getKey();
                    if(queue.index(id)>=0||queue.tracks.size()>=WaveQueue.MAX+3)continue;
                    try{
                        getContentResolver().takePersistableUriPermission(Uri.parse(id),Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        if(queue.add(id,entry.getValue()))count++;
                    }catch(SecurityException ignored){}
                }
                save(this,queue);
                if(!isDestroyed()){
                    shown=null;render();
                    toast(count==0?"Нет новых файлов с доступом для чтения":"Добавлено треков · "+count);
                }
            });
        });
    }
    private void remove(Track t){
        new AlertDialog.Builder(this).setTitle("Убрать трек из очереди?")
            .setMessage(t.title+"\nСам файл останется на устройстве.")
            .setNegativeButton("Отмена",null).setPositiveButton("Убрать",(dlg,which)->{
                if(t.id.equals(selected(this,queue).id)){
                    if(WaveService.live!=null)WaveService.send(this,"stop");
                    prefs(this).edit().remove("selected").remove("position").apply();
                }
                queue.tracks.remove(t);save(this,queue);shown=null;render();
            }).show();
    }
}
