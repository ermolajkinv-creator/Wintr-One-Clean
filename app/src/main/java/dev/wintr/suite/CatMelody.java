package dev.wintr.suite;

import android.app.*;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.media.*;
import android.os.*;
import android.view.Gravity;
import android.widget.*;
import java.util.ArrayList;
import java.util.Random;

/** A self-contained memory game for the Yulik module. Playable with sound muted. */
final class CatMelody {
    private final Activity host;
    private final SharedPreferences prefs;
    private final Handler timer=new Handler(Looper.getMainLooper());
    private final Random rng=new Random();
    private final ArrayList<Integer> pattern=new ArrayList<>();
    private final TextView[] pads=new TextView[4];
    private final int[] colors={0xfffba18f,0xffffda83,0xff8fe3cb,0xffb6abff};
    private final String[] notes={"До","Ми","Соль","Ля"};
    private final int[] flashId=new int[4];
    private final AudioTrack[] sounds=new AudioTrack[4];
    private TextView message,score;
    private Button again;
    private int index,best;
    private boolean listening;
    private final boolean fromSchool;

    CatMelody(Activity host){
        this.host=host;
        fromSchool=host.getIntent().getBooleanExtra("sudo.desk",false);
        prefs=host.getSharedPreferences("one.melody",0);
        best=prefs.getInt("best",0);
    }
    private int dp(int d){return Math.round(d*host.getResources().getDisplayMetrics().density);}
    private TextView label(String name,int size,int color){
        TextView t=new TextView(host);t.setText(name);t.setTextSize(size);t.setTextColor(color);
        t.setGravity(Gravity.CENTER);t.setPadding(0,dp(9),0,dp(9));return t;
    }
    void show(){
        LinearLayout body=new LinearLayout(host);body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16),dp(10),dp(16),dp(16));body.setBackgroundColor(0xff171927);
        body.addView(label(fromSchool?"Кассета из 3-Б":"Мелодия Юлика",21,Color.WHITE));
        if(fromSchool)body.addView(label("Повтори за Юликом три ноты подряд, чтобы услышать конец записи.",15,0xffffda83));
        score=label("",15,0xffc7b9ff);body.addView(score);
        message=label("Повтори ноты по цветам",16,Color.WHITE);body.addView(message);
        LinearLayout row=new LinearLayout(host);
        for(int i=0;i<4;i++){
            int n=i;
            TextView p=label(notes[i],17,0xff181729);pads[i]=p;
            GradientDrawable bg=new GradientDrawable();bg.setColor(colors[i]);bg.setCornerRadius(dp(18));p.setBackground(bg);
            p.setAlpha(.67f);p.setOnClickListener(v->press(n));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(105),1);
            lp.setMargins(dp(3),dp(5),dp(3),dp(7));row.addView(p,lp);
        }
        body.addView(row);
        again=new Button(host);again.setText("Начать");again.setAllCaps(false);
        again.setOnClickListener(v->{
            if(!listening)pattern.clear();
            round();
        });
        body.addView(again);
        ScrollView scroll=new ScrollView(host);scroll.addView(body);
        AlertDialog d=new AlertDialog.Builder(host).setView(scroll).setNegativeButton("К Юлику",null).create();
        d.setOnDismissListener(x->{
            timer.removeCallbacksAndMessages(null);
            for(AudioTrack track:sounds)if(track!=null)track.release();
        });
        d.show();showScore(0);
    }
    private void showScore(int n){score.setText("Угадано   "+n+"    ·    Рекорд   "+best);}
    private void play(int n){
        int seq=++flashId[n];
        TextView p=pads[n];
        p.setAlpha(1);p.setTranslationY(-dp(6));p.setText("♪ "+notes[n]);
        timer.postDelayed(()->{
            if(seq!=flashId[n])return;
            p.setAlpha(.67f);p.setTranslationY(0);p.setText(notes[n]);
        },310);
        try {
            AudioTrack track=sounds[n];
            if(track==null){
                int hz=24000;
                short[] pcm=new short[7200];
                double freq=new double[]{523.25,659.26,784,880}[n];
                for(int i=0;i<pcm.length;i++){
                    double t=i/(double)hz,a=2*Math.PI*freq*t;
                    double env=Math.min(i/180.,1)*Math.exp(-10*t)*Math.min(1,(pcm.length-i)/400.);
                    pcm[i]=(short)(11000*env*(Math.sin(a)+.21*Math.sin(2*a)));
                }
                track=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    .setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(hz).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(pcm.length*2).build();
                sounds[n]=track;
                track.write(pcm,0,pcm.length);
            }else {track.stop();track.reloadStaticData();}
            track.play();
        }catch(IllegalStateException|UnsupportedOperationException|IllegalArgumentException ignored){ /* Light cues stay active. */ }
    }
    private void round(){
        index=0;
        if(!listening)pattern.add(rng.nextInt(4));
        listening=false;again.setEnabled(false);again.setText("Повторить мелодию");
        message.setText("Смотри и запоминай");
        showScore(pattern.size()-1);
        int delay=550;
        for(int n:pattern){
            timer.postDelayed(()->play(n),delay);
            delay+=Math.max(440,730-pattern.size()*22);
        }
        timer.postDelayed(()->{
            listening=true;again.setEnabled(true);message.setText("Твой ход   0 / "+pattern.size());
        },delay);
    }
    private void press(int n){
        if(!listening)return;
        play(n);
        if(pattern.get(index)!=n){
            listening=false;message.setText("Здесь была нота «"+notes[pattern.get(index)]+"»");
            again.setText("Начать заново");return;
        }
        if(++index<pattern.size()){message.setText("Твой ход   "+index+" / "+pattern.size());return;}
        if(index>best){best=index;prefs.edit().putInt("best",best).apply();}
        showScore(index);listening=false;
        if(fromSchool && index==3){
            host.setResult(Activity.RESULT_OK,new android.content.Intent().putExtra("sudo.outcome","answer"));
            message.setText("На плёнке мой голос. «Длинной дорогой?» Юлик отвечает за всех троих. «А то!»");
            again.setText("Вернуться в SUDO");again.setEnabled(true);
            again.setOnClickListener(v->host.finish());
            return;
        }
        message.setText("Верно! Ещё одна нота");
        again.setEnabled(false);timer.postDelayed(this::round,750);
    }
}
