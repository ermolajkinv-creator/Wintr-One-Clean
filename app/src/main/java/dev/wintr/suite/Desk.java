package dev.wintr.suite;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.nio.charset.StandardCharsets;
import java.io.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import static dev.wintr.suite.Home.*;

public abstract class Desk extends Activity {
    LinearLayout page;
    final ExecutorService io=Executors.newSingleThreadExecutor();
    int accent=LILAC;
    void openPage(String label, int tint) {
        accent=tint;
        getWindow().getDecorView().setSystemUiVisibility(1792);
        LinearLayout wrap=group();wrap.setBackgroundColor(BG);
        wrap.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
        TextView back=txt("‹    TerraOne",16,tint,true);back.setOnClickListener(v->finish());
        wrap.addView(back,-1,d(52));back.setPadding(d(20),0,0,0);
        ScrollView scroll=new ScrollView(this);wrap.addView(scroll,-1,-1);
        page=group();page.setPadding(d(18),0,d(18),d(32));scroll.addView(page,-1,-2);setContentView(wrap);wrap.requestApplyInsets();
        page.addView(txt(label,28,LIGHT,true));space(12);
    }
    int d(int n){return Math.round(getResources().getDisplayMetrics().density*n);}
    LinearLayout group(){LinearLayout g=new LinearLayout(this);g.setOrientation(1);return g;}
    GradientDrawable bg(int col){GradientDrawable b=new GradientDrawable();b.setCornerRadius(d(17));b.setColor(col);return b;}
    TextView txt(String text,int size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(text);t.setTextSize(size);t.setTextColor(color);t.setGravity(Gravity.CENTER_VERTICAL);t.setLineSpacing(d(2),1);
        if(bold)t.setTypeface(Typeface.create(t.getResources().getFont(dev.wintr.suite.R.font.terra_family),500,false));return t;
    }
    void space(int h){page.addView(new Space(this),-1,d(h));}
    TextView note(String s){TextView v=txt(s,15,SOFT,false);page.addView(v);space(10);return v;}
    TextView btn(String text,boolean primary,Runnable click){
        TextView v=txt(text,15,primary?INK:LIGHT,true);
        v.setPadding(d(15),d(11),d(15),d(11));v.setGravity(17);v.setMinHeight(d(48));
        v.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x33ffffff),bg(primary?accent:CARD),bg(-1)));
        v.setOnClickListener(x->click.run());return v;
    }
    void button(String text,boolean primary,Runnable click){page.addView(btn(text,primary,click),-1,-2);space(9);}
    EditText input(String hint,boolean multi){
        EditText t=new EditText(this);t.setHint(hint);t.setHintTextColor(SOFT);t.setTextColor(LIGHT);t.setBackground(bg(CARD));t.setTextSize(16);t.setSingleLine(!multi);
        t.setMinLines(multi?3:1);t.setPadding(d(16),d(14),d(16),d(14));t.setGravity(Gravity.START|Gravity.TOP);
        page.addView(t,-1,-2);space(10);return t;
    }
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    void web(String url){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(ActivityNotFoundException e){toast("Установи браузер");}}
    public static String binary(Context c){return new File(c.getApplicationInfo().nativeLibraryDir,"libfrost.so").getPath();}
    public static String transform(Context c,String op,String input)throws IOException{
        java.lang.Process p=new ProcessBuilder(binary(c),op).start();
        try{try(OutputStream o=p.getOutputStream()){o.write(input.getBytes(StandardCharsets.UTF_8));}
            BufferedReader r=new BufferedReader(new InputStreamReader(p.getInputStream(),StandardCharsets.UTF_8));String answer=r.readLine();
            if(answer==null||p.waitFor()!=0)throw new IOException("invalid input");
            return answer;
        }catch(InterruptedException ex){throw new IOException(ex);}finally{p.destroy();}
    }
    protected void onDestroy(){io.shutdownNow();super.onDestroy();}
}
