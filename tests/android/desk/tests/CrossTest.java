import static org.junit.Assert.*;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Rect;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import java.io.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.android.controller.ActivityController;
import games.afterbell.before.BeforeActivity;
import games.afterbell.sudo.GameActivity;
import games.afterbell.afterstory.AfterStoryActivity;
import games.afterbell.wait.WaitActivity;
import games.afterbell.cross.DeskActivity;
import games.afterbell.cross.Crossroads;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class CrossTest extends UiTest {
    static final String DESK = "games.afterbell.cross.DeskActivity";
    static final String CHESS = "dev.rustfish.chess.MainActivity";
    static final String[] HOTSPOTS={"Шахматы","Радио","Котёнок","Наушники","Телефон","Кейс"};
    static final String[] TARGETS={CHESS, "dev.sever.polarnight.Game",
        "com.nachofarm.game.FarmActivity","com.yulik.game.MainActivity",
        "games.signal.collection.MainActivity","com.phonesimulator.game.MainActivity"};
    static final String[] NAMES={"Мио","Аки","Рин","Боты"};
    static final String[] KEYS={"mio","aki","rin","bots"};
    ActivityController<? extends Activity> c;
    Context app(){return RuntimeEnvironment.getApplication();}
    void start(Class<? extends Activity> cls,Intent intent) {
        stop();
        c=Robolectric.buildActivity(cls,intent).setup();a=c.get();
        render();idle(250);render();
    }
    void start(Class<? extends Activity> cls){start(cls,new Intent(app(),cls));}
    @After public void stop(){if(c!=null){c.pause().stop().destroy();c=null;}}
    void desk(int hidden){
        Intent intent=new Intent(app(),DeskActivity.class)
            .putExtra("episode","wait").putExtra("place","class").putExtra("hidden",hidden);
        start(DeskActivity.class,intent);
    }
    static String label(View v) {
        if(v instanceof TextView t && t.getText().length()>0)return t.getText().toString();
        return v.getContentDescription()==null?"":v.getContentDescription().toString();
    }
    static boolean visible(View v){Rect r=new Rect();return v.isShown()&&v.getGlobalVisibleRect(r)&&r.width()>0&&r.height()>0;}
    View exact(String q){
        for(View v:views())if(visible(v)&&label(v).equals(q))return v;
        return null;
    }
    void tap(View v) {
        assertNotNull(v);
        assertTrue("Offscreen or invisible "+label(v),visible(v));
        while(!v.isClickable()&&v.getParent() instanceof View p)v=p;
        assertTrue("Not clickable "+label(v),v.isClickable());
        assertTrue("Disabled "+label(v),v.isEnabled());
        click(v);idle(200);render();
    }
    void tap(String q){var v=exact(q);tap(v==null?find(q):v);}
    void hotspot(String q){
        for(View v:views())if(q.contentEquals(Objects.toString(v.getContentDescription(),""))){
            tap(v);return;
        }
        fail("No accessible hotspot "+q+" in "+views().stream().map(CrossTest::label).toList());
    }
    void snapshot(String name) throws Exception {
        shot("cross-"+name);
        try(PrintWriter log=new PrintWriter(new File(System.getProperty("shots"),"cross-"+name+".txt"),"UTF-8")){
            for(View v:views()){
                String text=label(v);if(text.isEmpty()) continue;
                Rect box=new Rect();boolean vis=v.getGlobalVisibleRect(box);
                log.println((vis?"":"OFFSCREEN ")+(v.isClickable()?"* ":"  ")+box+" "+text);
            }
        }
    }
    Intent outgoing(String target){
        var shadow=Shadows.shadowOf(a);
        Intent i=shadow.getNextStartedActivity();
        assertNotNull("No launch of "+target,i);assertNotNull(i.getComponent());
        assertEquals(target,i.getComponent().getClassName());
        if(!DESK.equals(target))assertTrue("Missing source for "+target,i.getBooleanExtra("sudo.desk",false));
        assertEquals(app().getPackageName(),i.getComponent().getPackageName());
        assertNull("Multiple launches",shadow.getNextStartedActivity());
        return i;
    }
    void resumeHost(){
        c.pause().resume();
        render();idle(250);
        assertNull("Auto-relaunch on return",Shadows.shadowOf(a).getNextStartedActivity());
    }
    void visit(String episode,String place,int hidden,boolean pause){
        tap(pause?"Осмотреться":Crossroads.INSTANCE.label(place));
        Intent i=outgoing(DESK);
        assertEquals(episode,i.getStringExtra("episode"));
        assertEquals(place,i.getStringExtra("place"));
        assertEquals(hidden,i.getIntExtra("hidden",0));
        resumeHost();
    }
    @Test @Config(qualifiers="w390dp-h820dp-port-xhdpi")
    public void northCompletedDoesNotLoseClueOnRevisit() {
        var notes=app().getSharedPreferences("sudo.desk.notes",0);
        Crossroads.INSTANCE.northReturn(app(),"empty",new Intent().putExtra("sudo.outcome","found"));
        assertTrue(Crossroads.INSTANCE.found(app(),"empty"));
        assertFalse(Crossroads.INSTANCE.found(app(),"echo"));
        String first=notes.getString("RADIO","");
        assertFalse(first.isBlank());
        Crossroads.INSTANCE.northReturn(app(),"empty",null);
        assertEquals(first,notes.getString("RADIO",""));
        assertTrue(Crossroads.INSTANCE.found(app(),"empty"));
    }
    @Test @Config(qualifiers="w390dp-h820dp-port-xhdpi")
    public void deskPortraitAllGames() throws Exception {
        desk(0);
        snapshot("desk-portrait");
        for (String text:HOTSPOTS)assertNotNull("Missing "+text,exact(text));
        for (int i=1;i<TARGETS.length;i++){
            if(i!=1)desk(0);
            hotspot(HOTSPOTS[i]);
            if(i==1||i==4)snapshot("selected-"+i+"-portrait");
            tap("Играть");
            outgoing(TARGETS[i]);
        }
    }
    @Test @Config(qualifiers="w890dp-h412dp-land-xhdpi")
    public void deskWideAllOpponents() throws Exception {
        for(int i=0;i<4;i++){
            desk(0);
            if(i==0)snapshot("desk-wide");
            hotspot("Шахматы");
            if(i==0)snapshot("board-wide");
            tap(NAMES[i]);
            assertEquals(KEYS[i],outgoing(CHESS).getStringExtra("sudo.opponent"));
        }
    }
    @Test @Config(qualifiers="w340dp-h650dp-port-xhdpi")
    public void yunaIsExclusiveToAfterStory() throws Exception {
        com.localmind.chat.ChatInference.reset();
        start(AfterStoryActivity.class);
        click("Юна");
        tap(Crossroads.INSTANCE.label("yuna"));
        Intent deskIntent=outgoing(DESK);
        assertEquals("afterstory",deskIntent.getStringExtra("episode"));
        assertEquals("yuna",deskIntent.getStringExtra("place"));
        start(DeskActivity.class,deskIntent);
        hotspot("Шахматы");
        snapshot("yuna-chess");
        for(String name:NAMES)assertNotNull("Missing opponent "+name,exact(name));
        tap("Юна");
        assertEquals("yuna",outgoing(CHESS).getStringExtra("sudo.opponent"));
        desk(0);
        hotspot("Шахматы");
        assertNull(exact("Юна"));
    }

    @Test @Config(qualifiers="w340dp-h650dp-port-xhdpi")
    public void deskSmallAndHiddenPlayers() throws Exception {
        for(int mask:new int[]{0,1,3,7}){
            desk(mask);
            if(mask==0)snapshot("desk-small");
            hotspot("Шахматы");
            snapshot("board-small-"+mask);
            for(int i=0;i<3;i++){
                if((mask&(1<<i))!=0)assertNull("Removed opponent "+NAMES[i],exact(NAMES[i]));
                else assertNotNull("Expected opponent "+NAMES[i],exact(NAMES[i]));
            }
            if(mask==7){tap("Боты");assertEquals("bots",outgoing(CHESS).getStringExtra("sudo.opponent"));}
        }
    }
    @Test @Config(qualifiers="w762dp-h810dp-port-xhdpi",sdk=36)
    public void deskFoldAndRotate() throws Exception {
        desk(4);snapshot("desk-fold");hotspot("Шахматы");snapshot("board-fold");
        RuntimeEnvironment.setQualifiers("w890dp-h412dp-land-xhdpi");
        c.configurationChange();a=c.get();render();idle(300);render();snapshot("rotated");
        if(exact("Боты")==null)hotspot("Шахматы");
        assertNull("Hidden player returned after rotate",exact("Рин"));
        tap("Аки");assertEquals("aki",outgoing(CHESS).getStringExtra("sudo.opponent"));
    }
    @Test @Config(qualifiers="w340dp-h650dp-port-xhdpi")
    public void beforeKeepsProgress() throws Exception {
        start(BeforeActivity.class);tap("Новая игра");idle(3200);snapshot("before-small");
        var pref=a.getSharedPreferences("sudo.before",0);
        assertEquals("meet:0",pref.getString("moment",""));
        visit("before","yard",0,false);
        assertEquals("meet:0",pref.getString("moment",""));
        tap("Меню");snapshot("before-pause");visit("before","yard",0,true);tap("Продолжить");
        assertEquals("meet:0",pref.getString("moment",""));
    }
    @Test @Config(qualifiers="w320dp-h640dp-port-xhdpi")
    public void schoolKeepsProgress() throws Exception {
        start(GameActivity.class);tap("Новая игра");idle(3200);snapshot("school-small");
        var pref=a.getSharedPreferences("sudo.story",0);
        String progress=pref.getString("progress","");
        assertTrue(progress.contains("wake"));
        visit("school","class",4,false);
        tap("Пауза");snapshot("school-pause");visit("school","class",4,true);tap("Продолжить");
        find("Щекой я лежу");assertEquals(progress,pref.getString("progress",""));
    }
    @Test @Config(qualifiers="w890dp-h412dp-land-xhdpi")
    public void schoolRemovedProfiles() throws Exception {
        var pref=app().getSharedPreferences("sudo.story",0);
        String progress="""
         {"speed":2,"save":{"chapterVersion":2,"node":"deleted","i":0,"run":1,
         "keys":{"mio":"friend","aki":"friend"},"photo":true,"removed":["mio"]}}
        """;
        pref.edit().putString("progress",progress).commit();
        start(GameActivity.class);tap("Продолжить");snapshot("school-removed");
        visit("school","server",1,false);
    }
    EditText input(){
        for(View v:views())if(v instanceof EditText e)return e;
        throw new AssertionError("No edit field");
    }
    @Test @Config(qualifiers="w320dp-h640dp-port-xhdpi")
    public void afterStoryAllProfilesKeepDrafts() throws Exception {
        com.localmind.chat.ChatInference.reset();
        start(AfterStoryActivity.class);
        for(int i=0;i<3;i++){
            click(NAMES[i]);render();
            String draft="Будем играть, "+NAMES[i]+"?";
            input().setText(draft);
            snapshot("chat-"+KEYS[i]);
            visit("afterstory",KEYS[i],0,false);
            assertEquals(draft,input().getText().toString());
            a.onBackPressed();render();
        }
    }

    @Test @Config(qualifiers="w340dp-h650dp-port-xhdpi")
    public void waitPartialAndTerminalDraft() throws Exception {
        var pref=app().getSharedPreferences("sudo.wait",0);
        pref.edit().putString("save","gone3:3:0").commit();
        start(WaitActivity.class);tap("Продолжить");snapshot("wait-partial");
        visit("wait","radio",3,false);assertEquals("gone3:3:0",pref.getString("save",""));
        stop();pref.edit().putString("save","void:0:0").commit();
        start(WaitActivity.class);tap("Продолжить");input().setText("sudo wa");snapshot("wait-void");
        visit("wait","platform",7,false);assertEquals("sudo wa",input().getText().toString());
        assertEquals("void:0:0",pref.getString("save",""));
    }
    @Test @Config(qualifiers="w390dp-h820dp-port-xhdpi")
    public void sixNotesAndReplay() throws Exception {
        String[] outcome={"win","found","portrait","answer","photo","unboxed"};
        String[] tags={"BOARD","RADIO","CAT","TAPE","PHONE","CASE"};
        String[] token={"Я выиграл","карандаш","кошачьего портрета","Юлик повторил","собственный локоть","вырезаны две буквы"};
        var notes=app().getSharedPreferences("sudo.desk.notes",0);
        desk(0);
        for(int i=0;i<6;i++) {
            hotspot(HOTSPOTS[i]);
            tap(i==0?"Мио":"Играть");
            Intent intent=outgoing(TARGETS[i]);
            if(i==1)assertEquals("visit",intent.getStringExtra("sudo.sever"));
            var shadow=Shadows.shadowOf(a);
            var launch=shadow.getNextStartedActivityForResult();
            assertNotNull(launch);assertTrue(launch.requestCode>=0);
            c.pause();
            shadow.callOnActivityResult(launch.requestCode,Activity.RESULT_OK,new Intent().putExtra("sudo.outcome",outcome[i]));
            c.resume();
            render();
            String note=notes.getString(tags[i],"");
            assertTrue(tags[i]+" "+note,note.contains(token[i]));
            find(note);find((i+1)+"/6");
        }
        tap("Прочитать записку");find("Записка под столом");snapshot("all-six");
        c.recreate();a=c.get();render();find("Записка под столом");
        a.onBackPressed();render();assertFalse(a.isFinishing());
        a.onBackPressed();render();assertTrue(a.isFinishing());
        desk(7);tap("Записки");find("три черты");snapshot("all-six-alone");
    }

    @Test @Config(qualifiers="w390dp-h820dp-port-xhdpi")
    public void matchFollowUpBelongsToCorrectOpponent() throws Exception {
        com.localmind.chat.ChatInference.reset();
        com.localmind.chat.ChatInference.available=true;
        desk(0);
        hotspot("Шахматы");tap("Мио");outgoing(CHESS);
        var shadow=Shadows.shadowOf(a);
        var launch=shadow.getNextStartedActivityForResult();
        c.pause();
        shadow.callOnActivityResult(launch.requestCode,Activity.RESULT_OK,new Intent().putExtra("sudo.outcome","win"));
        c.resume();render();
        String memory=Crossroads.INSTANCE.match(a,"mio");
        assertNotNull(memory);assertTrue(memory.contains("ты проиграла"));
        assertNull(Crossroads.INSTANCE.match(a,"rin"));
        assertNull(Crossroads.INSTANCE.match(a,"aki"));
        start(AfterStoryActivity.class);tap("Мио");
        snapshot("chess-chat");
        String text="Помнишь нашу партию в шахматы?";
        View suggestion=find(text);
        assertTrue("Chess prompt immediately visible",visible(suggestion));
        tap(suggestion);
        assertEquals(text,input().getText().toString());
        tap("Отправить");idle(900);render();
        assertEquals(1,com.localmind.chat.ChatInference.prompts.size());
        assertTrue(com.localmind.chat.ChatInference.prompts.get(0).contains(memory));
        Crossroads.INSTANCE.forgetMatch(a,"mio");
        assertNull(Crossroads.INSTANCE.match(a,"mio"));
    }
}
