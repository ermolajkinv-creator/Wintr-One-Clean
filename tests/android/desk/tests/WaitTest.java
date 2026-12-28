import static org.junit.Assert.*;
import android.app.Activity;
import android.content.res.Configuration;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.TextView;
import java.io.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.android.controller.ActivityController;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class WaitTest extends UiTest {
    static final String CHECK = "sudo check char";
    static final String REMOVE = "sudo rm -rf /char/girls pid:0002,0003,0004";
    static final String WAIT = "sudo wait";
    static final String ACTIVITY = "games.afterbell.wait.WaitActivity";
    ActivityController<? extends Activity> controller;
    Map<String,List<String>> book=new LinkedHashMap<>();
    void start() throws Exception {
        controller = Robolectric.buildActivity(Class.forName(ACTIVITY).asSubclass(Activity.class)).setup();
        a=controller.get();
        render(); idle(240);
        if(book.isEmpty())try(BufferedReader in=new BufferedReader(new InputStreamReader(a.getAssets().open("wait/story.txt"),"UTF-8"))){
            List<String> lines=null;
            for(String raw;(raw=in.readLine())!=null;){
                String s=raw.trim();
                if (s.startsWith("@")) {
                    String name=s.substring(1).split("\\s+",2)[0];
                    lines=new ArrayList<>();assertNull("Duplicate scene "+name,book.put(name,lines));
                }else if(!s.isEmpty()&&!s.startsWith("#")){
                    assertNotNull(lines);
                    lines.add(s.split("\\|",-1)[1].replace("\\n","\n").trim());
                }
            }
        }
        assertFalse("Empty intro",lines("intro").isEmpty());
    }
    List<String> lines(String scene) {
        List<String> result=book.get(scene);
        assertNotNull("Missing scene "+scene,result);return result;
    }
    String line(String scene,int i){List<String> l=lines(scene);return l.get(i<0?l.size()+i:i);}
    String label(View v) {
        if(v instanceof TextView t && t.getText().length()>0) return t.getText().toString();
        CharSequence desc=v.getContentDescription();
        return desc==null?"":desc.toString();
    }
    void stop(){controller.pause().stop().destroy();controller=null;}
    @After public void close(){if(controller!=null)stop();}
    void back(){a.onBackPressed();render();idle(250);}
    void read(){idle(120);render();}
    void cycle(){controller.recreate();a=controller.get();render();read();}
    void rotate(String q) {
        RuntimeEnvironment.setQualifiers(q);
        controller.configurationChange();
        a=controller.get();
        render();read();
    }
    boolean visible(View v) {
        Rect r=new Rect();
        return v.isShown()&&v.getGlobalVisibleRect(r)&&r.width()>0&&r.height()>0;
    }
    View byText(String... options) {
        for (String q:options) for(View v:views()) if(label(v).equalsIgnoreCase(q)) return v;
        for (String q:options) for(View v:views()) if(label(v).toLowerCase(Locale.ROOT).contains(q.toLowerCase(Locale.ROOT))) return v;
        return find(options[0]);
    }
    boolean has(String q){for(View v:views())if(label(v).toLowerCase(Locale.ROOT).contains(q.toLowerCase(Locale.ROOT)))return true;return false;}
    void tap(View v) {
        assertTrue("Offscreen or invisible "+label(v),visible(v));
        while(!v.isClickable() && v.getParent() instanceof View p) v=p;
        assertTrue("Not clickable "+label(v),v.isClickable());
        assertTrue("Disabled "+label(v),v.isEnabled());
        click(v);
    }
    void tap(String... labels){tap(byText(labels));}
    void snapshot(String name) throws Exception {
        shot("wait-"+name);
        try(PrintWriter text = new PrintWriter(new File(System.getProperty("shots"),"wait-"+name+".txt"),"UTF-8")) {
            for(View v:views()) {
                String s=label(v);
                if (v instanceof EditText e) s="(Editor) "+s+" [Hint: "+e.getHint()+"]";
                if (s.isEmpty()) continue;
                Rect box=new Rect();v.getGlobalVisibleRect(box);
                boolean crop=false;
                if(v instanceof TextView t && t.getLayout()!=null){
                   for(int i=0;i<t.getLineCount();i++) crop|=t.getLayout().getEllipsisCount(i)!=0;
                }
                text.println((v.isClickable()?"* ":"  ")+v.getWidth()+"x"+v.getHeight()+" "+box+(crop?" […] ":" ")+s);
            }
        }
    }
    EditText editorOrNull(){
        for(View v:views())if(v instanceof EditText e && visible(v))return e;
        return null;
    }
    EditText editor(){
        EditText e=editorOrNull();
        if(e==null)find("Не найдено видимое поле EditText");
        return e;
    }
    void type(String cmd){
        EditText e=editor();e.requestFocus();e.setText(cmd);e.setSelection(cmd.length());render();
        assertEquals(cmd,e.getText().toString());
    }
    void enter(String cmd){
        type(cmd);
        EditText e=editor();
        int action=e.getImeOptions()&EditorInfo.IME_MASK_ACTION;
        if(action==EditorInfo.IME_ACTION_UNSPECIFIED || action==EditorInfo.IME_ACTION_NONE){
           e.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_ENTER));
           e.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,KeyEvent.KEYCODE_ENTER));
        }else e.onEditorAction(action);
        render();read();
    }
    void newGame(){tap("Новая игра","Начать","Запустить","Войти");read();}
    View expect(String scene,int idx) {
        String q=line(scene,idx);
        return byText(q,q.substring(0,Math.min(q.length(),30)));
    }
    void through(String scene){
        List<String> all=lines(scene);
        for(int i=0;i<all.size();i++){
             View v=expect(scene,i);
             tap(v);
        }
    }
    void basic(String mode) throws Exception {
        start();
        snapshot("menu-"+mode);
        newGame();snapshot("start-"+mode);
        tap(expect("intro",0));read();
        expect("intro",1);
    }
    @Test @Config(qualifiers="w890dp-h412dp-land-xhdpi")
    public void wide() throws Exception{basic("wide");}
    @Test @Config(qualifiers="w390dp-h820dp-port-xhdpi")
    public void portrait() throws Exception{basic("portrait");}
    @Test @Config(qualifiers="w762dp-h810dp-port-xhdpi",sdk=36)
    public void fold() throws Exception{basic("fold");}
    @Test @Config(qualifiers="w340dp-h650dp-port-xhdpi")
    public void smallPhone() throws Exception{basic("small");}
    @Test @Config(qualifiers="w390dp-h820dp-port-xhdpi")
    public void saveRotation() throws Exception {
        start();newGame();tap(expect("intro",0));read();
        expect("intro",1);cycle();
        if(has("Продолжить"))tap("Продолжить");expect("intro",1);
        rotate("w890dp-h412dp-land-xhdpi");expect("intro",1);snapshot("rotated");
        stop();start();tap("Продолжить");read();
        expect("intro",1);
    }
    void terminalStart() throws Exception {
        start();newGame();through("intro");editor();
    }
    void login() throws Exception {
        terminalStart();type(CHECK);tap("Ввод");
        through("found");assertPids();
    }
    void assertPids(){
        editor();
        for(String pid:new String[]{"0002","0003","0004"})find(pid);
    }
    void finale(String scene) {
        through(scene);
        assertNull(editorOrNull());
    }
    void stayInTerminal(String cmd) {
        type(cmd);tap("Ввод");editor();
    }
    void contact(int pid) {
        String q="000"+pid;
        for(View v:views()){
            if(v instanceof EditText || !label(v).contains(q) || !visible(v))continue;
            View p=v;
            while(!p.isClickable() && p.getParent() instanceof View parent)p=parent;
            if(!p.isClickable())continue;
            tap(v);through("talk"+pid);editor();return;
        }
        tap(q);through("talk"+pid);editor();
    }
    void severAndReturn(String ending) {
        idle(800);
        var shadow=Shadows.shadowOf(a);
        var launch=shadow.getNextStartedActivityForResult();
        assertNotNull("No Sever launch on "+ending,launch);
        assertTrue("No request code", launch.requestCode>=0);
        assertEquals("dev.sever.polarnight.Game",launch.intent.getComponent().getClassName());
        assertEquals(ending,launch.intent.getStringExtra("sudo.sever"));
        var prefs=a.getSharedPreferences("sudo.wait",0);
        String saved=prefs.getString("save","");
        assertTrue("Wrong saved ending "+saved,saved.startsWith("end."+ending+":"));
        assertTrue(prefs.getStringSet("seen",Set.of()).contains(ending));
        controller.pause();
        boolean found="echo".equals(ending);
        shadow.callOnActivityResult(launch.requestCode,found?Activity.RESULT_OK:Activity.RESULT_CANCELED,
                found?new android.content.Intent().putExtra("sudo.outcome","found"):null);
        controller.resume();
        render();idle(800);
        assertEquals(found,games.afterbell.cross.Crossroads.INSTANCE.found(a,ending));
        if(found)find("Оба шнурка завязаны");
        assertNull("Returned to Sever twice",shadow.getNextStartedActivityForResult());
        assertEquals(saved,prefs.getString("save",""));
        cycle();idle(800);
        assertNull("Restarted Sever after restore",Shadows.shadowOf(a).getNextStartedActivityForResult());
        assertEquals(saved,prefs.getString("save",""));
    }
    @Test @Config(qualifiers="w390dp-h820dp-port-xhdpi")
    public void canonical() throws Exception {
        terminalStart();snapshot("terminal-portrait");
        type(CHECK);tap("Ввод");snapshot("after-check");
        through("found");assertPids();snapshot("pids-portrait");
        type(REMOVE);snapshot("command-portrait");tap("Ввод");snapshot("gone2");
        through("gone2");through("gone3");through("gone4");through("empty");
        severAndReturn("empty");find("Можно уходить");snapshot("deleted");
        tap("Открыть терминал");editor();snapshot("post-delete");
        type(WAIT);tap("Ввод");finale("echo");severAndReturn("echo");find("Кто последний");snapshot("echo");
    }
    @Test @Config(qualifiers="w890dp-h412dp-land-xhdpi")
    public void waitEarlyAndReject() throws Exception {
        terminalStart();snapshot("terminal-wide");
        stayInTerminal(REMOVE);
        stayInTerminal("sudo check");
        stayInTerminal("other");
        snapshot("reject-early");
        enter(CHECK);through("found");assertPids();snapshot("pids-wide");
        stayInTerminal(REMOVE.replace("0003","0002"));assertPids();
        stayInTerminal(REMOVE.replace("0003","0001"));assertPids();
        stayInTerminal(REMOVE.replace("0004","004"));assertPids();
        stayInTerminal(REMOVE+" more");assertPids();
        snapshot("reject-mid");
        enter(WAIT);finale("stay");snapshot("stay");assertNull(Shadows.shadowOf(a).getNextStartedActivity());
    }
    @Test @Config(qualifiers="w762dp-h810dp-port-xhdpi",sdk=36)
    public void together() throws Exception {
        login();snapshot("pids-fold");
        contact(3);assertPids();snapshot("post-call");
        contact(2);assertPids();
        contact(4);assertPids();snapshot("called-all");
        type(WAIT);tap("Ввод");finale("together");snapshot("together");assertNull(Shadows.shadowOf(a).getNextStartedActivity());
    }
    @Test @Config(qualifiers="w340dp-h650dp-port-xhdpi")
    public void terminalSave() throws Exception {
        login();snapshot("pids-small");
        tap("Меню");snapshot("pause");find("К развилке");tap("Продолжить");
        assertPids();
        type(REMOVE);snapshot("command-small");
        cycle();if(has("Продолжить"))tap("Продолжить");
        assertPids();stop();start();tap("Продолжить");assertPids();
        rotate("w890dp-h412dp-land-xhdpi");assertPids();snapshot("pids-rotated");
    }
    @Test @Config(qualifiers="w390dp-h820dp-port-xhdpi")
    public void paste() throws Exception {
        start();tap("Сразу к терминалу");editor();
        tap("Проверить PID");assertEquals(CHECK,editor().getText().toString());
        tap("Ввод");through("found");assertPids();tap("Удалить всех троих");
        assertEquals(REMOVE,editor().getText().toString());
        cycle();assertEquals(REMOVE,editor().getText().toString());
        tap("Остаться ждать");assertEquals(WAIT,editor().getText().toString());
        tap("Ввод");finale("stay");find("Я подожду");tap("Главное меню");tap("Финалы");
        snapshot("album");find("Я подожду");
    }
    @Test @Config(qualifiers="w390dp-h820dp-port-xhdpi")
    public void logAndEffects() throws Exception {
        start();newGame();tap(expect("intro",0));tap("Меню");tap("Журнал");
        expect("intro",0);expect("intro",1);snapshot("journal");back();
        tap("Помехи");tap("Звук");find("Помехи  выкл.");find("Звук  выкл.");
        back();expect("intro",1);
    }
}
