import static org.junit.Assert.*;
import android.content.Intent;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import com.localmind.chat.ChatInference;
import games.afterbell.afterstory.*;
import android.app.Activity;
import java.io.*;
import java.util.Objects;
import org.junit.*;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;

/** Screen-level helpers shared by the authored routes and local AI conversations. */
public abstract class WindowUi extends UiTest {
    ActivityController<? extends Activity> host;

    @Before public void resetInference() { ChatInference.reset(); }
    void settle(){ render(); idle(240); render(); }
    @After public void close() {
        if(host!=null)host.pause().stop().destroy();
        ChatInference.reset();
    }
    void rotate(String spec) {
        RuntimeEnvironment.setQualifiers(spec);
        host.configurationChange();a=host.get();settle();
    }
    void recreate() {
        host.recreate();a=host.get();settle();
    }
    static String label(View view) {
        if(view instanceof TextView text && text.length()>0)return text.getText().toString();
        return Objects.toString(view.getContentDescription(),"");
    }
    static boolean visible(View view) {
        Rect box=new Rect();
        return view.isShown() && view.getGlobalVisibleRect(box) && !box.isEmpty();
    }
    View lookup(String query) {
        for(View v:views())if(visible(v) && v.isClickable() && query.equals(v.getContentDescription()))return v;
        for(View v:views())if(visible(v) && query.equals(label(v)))return v;
        for(View v:views())if(query.equals(label(v)))return v;
        for(View v:views())if(visible(v) && label(v).contains(query))return v;
        return find(query);
    }
    void tap(String query) {
        View view=lookup(query);
        if(!visible(view)){
            view.requestRectangleOnScreen(new Rect(0,0,view.getWidth(),view.getHeight()),true);
            settle();
        }
        assertTrue("Offscreen: "+query,visible(view));
        Rect target=new Rect();
        assertTrue(view.getGlobalVisibleRect(target));
        long start=SystemClock.uptimeMillis();
        for(int action:new int[]{MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP}) {
            MotionEvent event=MotionEvent.obtain(start,start+action*42,action,target.exactCenterX(),target.exactCenterY(),0);
            try {assertTrue("Touch not handled: "+query,root().dispatchTouchEvent(event));}
            finally {event.recycle();}
        }
        settle();
    }
    void snapshot(String name) throws Exception {
        shot("window-"+name);
        try(PrintWriter log=new PrintWriter(new File(System.getProperty("shots"),"window-"+name+".txt"),"UTF-8")) {
            for(View view:views()) {
                String label=label(view);
                if(label.isEmpty())continue;
                Rect box=new Rect();boolean vis=view.getGlobalVisibleRect(box);
                boolean clipped=false;
                if(view instanceof TextView t && t.getLayout()!=null) {
                    for(int i=0;i<t.getLineCount();i++)clipped|=t.getLayout().getEllipsisCount(i)!=0;
                }
                log.println((vis?"":"OFFSCREEN ")+(clipped?"ELLIPSIS ":"")+(view.isClickable()?"* ":"  ")+box+" "+label);
            }
        }
    }
    EditText entry(){
        for(View v:views())if(v instanceof EditText e && visible(v))return e;
        throw new AssertionError("Chat has no visible text field");
    }
    void enterWindow(Intent intent){
        if(host!=null)host.pause().stop().destroy();
        host=Robolectric.buildActivity(WindowActivity.class,intent).setup();
        a=host.get();settle();
    }

    WindowState state(String id){
        var prefs=a.getSharedPreferences("sudo_window",0);
        WindowState saved=WindowStory.INSTANCE.restore(prefs.getString(id,null));
        assertNotNull("No save for "+id,saved);
        assertEquals(id,saved.getId());
        return saved;
    }
    WindowState follow(String id,int index) {
        WindowState prev=state(id);
        var page=WindowStory.INSTANCE.page(prev);
        tap(page.getChoices().get(index));
        WindowState next=state(id);
        assertEquals(WindowStory.INSTANCE.choose(prev,index),next);
        return next;
    }
    void finishStory(String id) {
        for(int i=0;i<10;i++) {
            var page=WindowStory.INSTANCE.page(state(id));
            if(page.getEnding()!=null) {
                find(page.getEnding());
                return;
            }
            follow(id,0);
        }
        fail("No ending after ten choices for "+id);
    }

    void launch(String id, boolean ai) {
        Intent intent=new Intent(RuntimeEnvironment.getApplication(),WindowActivity.class);
        enterWindow(intent.putExtra("id",id).putExtra("ai",ai));
    }
}
