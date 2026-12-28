import static org.junit.Assert.*;
import android.content.Intent;
import android.view.View;
import com.localmind.chat.ChatInference;
import games.afterbell.afterstory.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class WindowTest extends WindowUi {
    @Before public void init() {
        host=Robolectric.buildActivity(AfterStoryActivity.class).setup();
        a=host.get();
        settle();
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

    private void launch(String id) { launch(id,false); }
    @Test @Config(qualifiers="w390dp-h820dp-port-xhdpi")
    public void recoverOriginalRepliesInFiveEndings() throws Exception {
        var originals=new java.util.ArrayList<String>();
        for(String id:new String[]{"mio","aki","rin","yuna","all"}) {
            launch(id);
            if(id.equals("all")) {
                for(int i=0;i<3;i++)follow(id,0);
                follow(id,1);
            } else finishStory(id);
            var ending=state(id);
            String original=WindowStoryKt.getOriginalTake(ending);
            assertNotNull(id,original);
            originals.add(original);
            if(id.equals("mio"))snapshot("overwritten");
            tap("Прочитать исходный ответ");
            find(original);
            if(id.equals("mio"))snapshot("original");
            tap("Закрыть");
            assertEquals(ending,state(id));
            find(WindowStory.INSTANCE.page(ending).getEnding());
        }
        tap("Пройти ещё раз");
        launch("mio");
        tap("Истории");tap("Архив WORLD");
        find("Записи  5/5");
        for(String original:originals)find(original);
        snapshot("archive-full");
        tap("Ответить на звонок");
        tap("Снять вторую трубку");
        find("Абонент 0001");
        snapshot("call-third");
        a.onBackPressed();settle();
        find("Звонок  Абонент 0001");
        a.onBackPressed();settle();
        find("Архив WORLD");
        assertEquals("start",state("all").getNode());
    }

    @Test @Config(qualifiers="w340dp-h650dp-port-xhdpi")
    public void archiveCallWithoutProgressLoss() throws Exception {
        launch("mio");
        tap("Истории");tap("Архив WORLD");
        find("Записи  0/5");
        for(View v:views())assertFalse(label(v).contains("Ответить на звонок"));
        tap("Закрыть");tap("Мио");
        finishStory("mio");
        var ending=state("mio");
        var original=WindowStoryKt.getOriginalTake(ending);
        assertNotNull(original);
        tap("Пройти ещё раз");tap("Книга");tap("Закрыть");
        var current=follow("mio",1);
        assertEquals(4,current.getClues());
        launch("mio");
        tap("Истории");tap("Архив WORLD");
        find("Записи  1/5");
        find(original);
        String locked=WindowStoryKt.getOriginalTake(new WindowState("rin","home",0));
        assertNotNull(locked);
        for(View v:views())assertFalse(label(v).contains(locked));
        snapshot("archive");
        tap("Ответить на звонок");
        for(View v:views())assertFalse(label(v).contains("Снять вторую трубку") && v.isClickable() && v.isEnabled());
        snapshot("call");
        tap("Попросить остаться");
        recreate();
        find("На удержании");
        snapshot("call-stay");
        tap("К записям");
        find(original);
        find("Звонок  На удержании");
        tap("Ответить на звонок");tap("Промолчать");
        find("Гудки");
        snapshot("call-silence");
        tap("К записям");tap("Закрыть");tap("Закрыть");
        launch("mio");
        tap("Истории");tap("Архив WORLD");
        String history=label(find("Звонок  "));
        assertTrue(history,history.contains("Гудки") && history.contains("На удержании"));
        tap("Закрыть");tap("Закрыть");
        assertEquals(current,state("mio"));
        find(WindowStory.INSTANCE.page(current).getText());
        var prefs=a.getSharedPreferences("sudo_window",0);
        assertEquals(java.util.Set.of(WindowStory.INSTANCE.page(ending).getEnding()),prefs.getStringSet("seen.mio",null));
        assertEquals("mio",prefs.getString("last",null));
        assertTrue(ChatInference.prompts.isEmpty());
    }

    private void openFromMenu(){
        tap("У окна");
        Intent intent=Shadows.shadowOf(a).getNextStartedActivity();
        assertNotNull(intent);
        assertEquals(WindowActivity.class.getName(),intent.getComponent().getClassName());
        enterWindow(intent);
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
