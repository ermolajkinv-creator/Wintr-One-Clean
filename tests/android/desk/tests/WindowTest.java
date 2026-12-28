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
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class WindowTest extends UiTest {
    ActivityController<? extends Activity> host;

    @Before public void init() {
        ChatInference.reset();
        host=Robolectric.buildActivity(AfterStoryActivity.class).setup();
        a=host.get();
        settle();
    }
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
    private EditText entry(){
        for(View v:views())if(v instanceof EditText e && visible(v))return e;
        throw new AssertionError("Chat has no visible text field");
    }
    @Test @Config(qualifiers="w340dp-h650dp-port-xhdpi")
    public void yunaDraftAndChatAreIsolated() throws Exception {
        ChatInference.available=true;
        snapshot("menu-small");
        tap("Юна");
        snapshot("chat-yuna-small");
        String draft="Что за спираль на окне?";
        entry().setText(draft);
        recreate();
        assertEquals(draft,entry().getText().toString());
        tap("Отправить");idle(900);render();
        assertEquals(1,ChatInference.questions.size());
        assertEquals(draft,ChatInference.questions.get(0));
        assertTrue(ChatInference.prompts.get(0).contains("Ты Юна"));
        find("Контрольный ответ");
        a.onBackPressed();settle();
        tap("Мио");
        assertEquals("",entry().getText().toString());
        for(View v:views())assertFalse(label(v).contains(draft));
        a.onBackPressed();settle();
        tap("Юна");
        find(draft);find("Контрольный ответ");
    }

    private void enterWindow(Intent intent){
        host.pause().stop().destroy();
        host=Robolectric.buildActivity(WindowActivity.class,intent).setup();
        a=host.get();settle();
    }

    @Test @Config(qualifiers="w390dp-h820dp-port-xhdpi")
    public void visitFromChatPreservesDraftAndKeepsCluePrivate() throws Exception {
        ChatInference.available=true;
        tap("Мио");
        String question="Что было в книге?";
        entry().setText(question);
        tap("У окна");
        Intent scene=Shadows.shadowOf(a).getNextStartedActivity();
        assertNotNull(scene);
        assertEquals("mio",scene.getStringExtra("id"));
        var chat=host;
        chat.pause();
        host=Robolectric.buildActivity(WindowActivity.class,scene).setup();
        a=host.get();settle();
        tap("Книга");
        String clue=WindowStory.INSTANCE.clue(state("mio"),2);
        tap("Закрыть");tap("Назад");
        assertTrue(a.isFinishing());
        host.pause().stop().destroy();
        host=chat.resume();a=host.get();settle();
        assertEquals(question,entry().getText().toString());
        tap("Отправить");idle(900);render();
        assertTrue(ChatInference.prompts.get(0).contains(clue));
        a.onBackPressed();settle();
        tap("Юна");
        entry().setText(question);
        tap("Отправить");idle(900);render();
        assertFalse(ChatInference.prompts.get(1).contains(clue));
    }

    private void launch(String id) {
        enterWindow(new Intent(a,WindowActivity.class).putExtra("id",id));
    }
    private void openFromMenu(){
        tap("У окна");
        Intent intent=Shadows.shadowOf(a).getNextStartedActivity();
        assertNotNull(intent);
        assertEquals(WindowActivity.class.getName(),intent.getComponent().getClassName());
        enterWindow(intent);
    }
    private WindowState state(String id){
        var prefs=a.getSharedPreferences("sudo_window",0);
        WindowState saved=WindowStory.INSTANCE.restore(prefs.getString(id,null));
        assertNotNull("No save for "+id,saved);
        assertEquals(id,saved.getId());
        return saved;
    }
    private WindowState follow(String id,int index) {
        WindowState prev=state(id);
        var page=WindowStory.INSTANCE.page(prev);
        tap(page.getChoices().get(index));
        WindowState next=state(id);
        assertEquals(WindowStory.INSTANCE.choose(prev,index),next);
        return next;
    }
    private void finishStory(String id) {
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

    @Test @Config(qualifiers="w390dp-h820dp-port-xhdpi")
    public void menuIntoWindowOffline() throws Exception {
        snapshot("menu");
        openFromMenu();
        snapshot("yuna");
        assertEquals(0,state("yuna").getClues());
        tap("Спираль");
        snapshot("spiral");
        tap("Закрыть");
        assertEquals(1,state("yuna").getClues());
        tap("Юна");tap("Закрыть");
        tap("Катушка");tap("Закрыть");
        assertEquals(7,state("yuna").getClues());
        snapshot("all-clues");
        tap("Улики");
        snapshot("notes");
        a.onBackPressed();settle();
        WindowState next=follow("yuna",2);
        recreate();
        assertEquals(next,state("yuna"));
        find(WindowStory.INSTANCE.page(next).getText());
        assertNotNull(WindowStory.INSTANCE.page(follow("yuna",0)).getEnding());
        snapshot("bonus");
        tap("Дальше · Две субботы");
        assertEquals("mio",a.getSharedPreferences("sudo_window",0).getString("last",null));
        find(WindowStory.INSTANCE.page(state("mio")).getText());
        snapshot("next-mio");
        assertTrue(ChatInference.prompts.isEmpty());
    }

    @Test @Config(qualifiers="w762dp-h810dp-port-xhdpi",sdk=36)
    public void foldedScreenRotationAndReplay() throws Exception {
        launch("yuna");
        snapshot("fold");
        tap("Катушка");tap("Закрыть");
        WindowState first=follow("yuna",0);
        rotate("w890dp-h412dp-land-xhdpi");
        assertEquals(first,state("yuna"));
        snapshot("wide");
        find(WindowStory.INSTANCE.page(first).getText());
        finishStory("yuna");
        snapshot("ending");
        tap("Пройти ещё раз");
        assertEquals("start",state("yuna").getNode());
        assertEquals(0,state("yuna").getClues());
        assertEquals(1,a.getSharedPreferences("sudo_window",0).getStringSet("seen.yuna",java.util.Set.of()).size());
        snapshot("wide-start");
    }

    @Test @Config(qualifiers="w340dp-h650dp-port-xhdpi")
    public void routesIndependentAndFinale() throws Exception {
        launch("yuna");
        snapshot("short");
        tap("Истории");snapshot("picker");
        assertFalse(lookup("Все вместе").isEnabled());
        tap("Мио");snapshot("mio");
        tap("Книга");tap("Закрыть");
        WindowState mio=follow("mio",0);
        tap("Истории");tap("Аки");
        snapshot("aki");
        finishStory("aki");
        tap("Истории");tap("Рин");
        snapshot("rin");
        finishStory("rin");
        tap("Истории");snapshot("unlock");
        assertTrue(lookup("Все вместе").isEnabled());
        tap("Мио");find(WindowStory.INSTANCE.page(mio).getText());
        assertEquals(mio,state("mio"));
        tap("Истории");tap("Все вместе");
        snapshot("finale");
        finishStory("all");
        assertTrue(ChatInference.prompts.isEmpty());
    }
}
