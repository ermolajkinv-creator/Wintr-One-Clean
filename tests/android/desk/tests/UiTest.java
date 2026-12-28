import static org.junit.Assert.*;
import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.io.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.robolectric.Shadows;
import org.robolectric.Robolectric;
import org.robolectric.android.controller.ActivityController;

class UiTest {
    Activity a;
    View root(){return a.findViewById(android.R.id.content);}
    static void idle(int ms){
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(ms,TimeUnit.MILLISECONDS);
    }
    void render() {
        idle(100);
        int width = a.getResources().getDisplayMetrics().widthPixels;
        int height = a.getResources().getDisplayMetrics().heightPixels;
        root().measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),
                       View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY));
        root().layout(0,0,width,height);
        idle(70);
    }
    void visit(View v,List<View> out) {
       if (v.getVisibility()!=View.VISIBLE) return;
       out.add(v);
       if (v instanceof ViewGroup g) for(int i=0;i<g.getChildCount();i++)visit(g.getChildAt(i),out);
    }
    List<View> views(){ List<View> all=new ArrayList<>();visit(root(),all);return all;}
    View find(String q) {
       StringBuilder tree=new StringBuilder();
       for(View v:views()){
          String text=(v instanceof TextView t?t.getText().toString():"");
          String desc=v.getContentDescription()==null?"":v.getContentDescription().toString();
          if(text.contains(q)||desc.contains(q))return v;
          tree.append(text+" "+desc+"\n");
       }
       throw new AssertionError("Missing "+q+" from "+tree);
    }
    void click(String s){ click(find(s)); }
    void click(View v){
       while(v!=null && !v.isClickable() && v.getParent() instanceof View p) v=p;
       assertTrue(v.performClick());render();
    }
    void shot(String name) throws Exception {
       render();
       Bitmap bmp=Bitmap.createBitmap(root().getWidth(),root().getHeight(),Bitmap.Config.ARGB_8888);
       root().draw(new Canvas(bmp));
       File dir = new File(System.getProperty("shots"));
       dir.mkdirs();
       try(var out=new FileOutputStream(new File(dir,name+".png"))){
            assertTrue(bmp.compress(Bitmap.CompressFormat.PNG,100,out));
       }
       bmp.recycle();
    }
}
