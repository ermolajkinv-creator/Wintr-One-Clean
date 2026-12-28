import static org.junit.Assert.*;
import android.content.Intent;
import android.graphics.Rect;
import android.view.View;
import com.localmind.chat.ChatInference;
import com.localmind.chat.Turn;
import games.afterbell.afterstory.AfterStoryActivity;
import games.afterbell.afterstory.WindowActivity;
import games.afterbell.afterstory.WindowBook;
import games.afterbell.afterstory.WindowDialogue;
import games.afterbell.afterstory.WindowStory;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,qualifiers="w390dp-h820dp-port-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class WindowAiTest extends WindowUi {
    private void send(String text) {
        int turn=ChatInference.questions.size();
        entry().setText(text);
        tap("Отправить");
        assertEquals(turn+1,ChatInference.questions.size());
        assertEquals(text,ChatInference.questions.get(turn));
    }
    private void choose(String name) {
        tap("Истории");
        tap(name);
        assertTrue("Lost AI mode",visible(lookup("Сюжет")));
    }

    @Test public void charactersRememberOnlyTheirOwnConversations() throws Exception {
        ChatInference.available=true;
        host=Robolectric.buildActivity(AfterStoryActivity.class).setup();
        a=host.get();
        settle();
        tap("Юна · У окна с ИИ");
        Intent scene=Shadows.shadowOf(a).getNextStartedActivity();
        assertNotNull(scene);
        assertEquals(WindowActivity.class.getName(),scene.getComponent().getClassName());
        assertEquals("yuna",scene.getStringExtra("id"));
        assertTrue(scene.getBooleanExtra("ai",false));
        enterWindow(scene);
        String[] ids={"yuna","mio","aki","rin"};
        String[] names={"Юна","Мио","Аки","Рин"};
        for(int i=0;i<ids.length;i++) {
            if(i>0)choose(names[i]);
            assertEquals("start",state(ids[i]).getNode());
            assertEquals("",entry().getText().toString());
            snapshot("ai-"+ids[i]+"-intro");
            send(names[i]+", ты видишь звёзды?");
            find("Контрольный ответ "+(i+1));
            String prompt=ChatInference.prompts.get(i);
            assertTrue(prompt.contains("Ты "+names[i]));
            assertTrue(ChatInference.history.get(i).isEmpty());
            for(int j=0;j<i;j++)assertFalse(prompt.contains(ChatInference.questions.get(j)));
            snapshot("ai-"+ids[i]);
        }
        recreate();
        assertEquals(1,ChatInference.releaseCount);
        find("Контрольный ответ 4");
        choose("Мио");
        find("Контрольный ответ 2");
        send("Ты успела загадать желание?");
        assertEquals(List.of(new Turn(true,ChatInference.questions.get(1)),
            new Turn(false,"Контрольный ответ 2")),ChatInference.history.get(4));
        tap("Диалог");
        find(ChatInference.questions.get(1));
        find("Контрольный ответ 2");
        find("Контрольный ответ 5");
        snapshot("ai-log");
    }

    private void unlockGroup() {
        var book=new WindowBook(RuntimeEnvironment.getApplication());
        for(String id:List.of("mio","aki"))book.remember(WindowStory.INSTANCE.restore(id+":start:7"));
    }

    @Test public void groupMembersSeeGroupTurnsButNotPrivateChats() throws Exception {
        ChatInference.available=true;
        launch("yuna",true);
        send("Это между нами");
        unlockGroup();
        choose("Все вместе");
        send("Юна, что будем смотреть?");
        assertTrue(ChatInference.history.get(1).isEmpty());
        assertTrue(ChatInference.prompts.get(1).contains("Ты Юна"));
        assertFalse(ChatInference.prompts.get(1).contains(ChatInference.questions.get(0)));
        tap("Говорить с Аки");
        send("Аки, а ты что думаешь?");
        assertTrue(ChatInference.prompts.get(2).contains("Ты Аки"));
        assertEquals(List.of(new Turn(true,ChatInference.questions.get(1)),
            new Turn(false,"Юна — Контрольный ответ 2")),ChatInference.history.get(2));
        snapshot("ai-group");
        choose("Юна");
        send("Продолжим?");
        assertEquals(List.of(new Turn(true,ChatInference.questions.get(0)),
            new Turn(false,"Контрольный ответ 1")),ChatInference.history.get(3));
    }

    @Test @Config(qualifiers="w890dp-h412dp-land-xhdpi")
    public void shortLandscapeWindowKeepsGroupMessageAccessible() {
        ChatInference.available=true;
        unlockGroup();
        launch("all",true);
        tap("Говорить с Рин");
        var field=entry();
        String question="Рин, ты тоже здесь?";
        field.requestFocus();
        field.setText(question);
        // Simulate adjustResize while the keyboard occupies the lower part of the window.
        int width=root().getWidth();
        int height=Math.round(164*a.getResources().getDisplayMetrics().density);
        root().measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY));
        root().layout(0,0,width,height);
        assertSame(field,entry());
        for(View control:List.of(field,lookup("Отправить"))) {
            Rect box=new Rect();
            assertTrue(control.getLocalVisibleRect(box));
            assertEquals(new Rect(0,0,control.getWidth(),control.getHeight()),box);
        }
        tap("Отправить");
        assertEquals(List.of(question),ChatInference.questions);
        assertTrue(ChatInference.prompts.get(0).contains("Ты Рин"));
        find("Говорить с Рин");
    }

    @Test public void replayStartsCleanButPreservesTheOldJournal() throws Exception {
        ChatInference.available=true;
        launch("mio",false);
        finishStory("mio");
        var ending=WindowStory.INSTANCE.page(state("mio")).getEnding();
        tap("ИИ");
        send("Ты довольна концовкой?");
        assertTrue(ChatInference.prompts.get(0).contains(ending));
        tap("Сюжет");
        tap("Пройти ещё раз");
        tap("ИИ");
        assertEquals("start",state("mio").getNode());
        for(View v:views())assertFalse(label(v).contains("Контрольный ответ"));
        send("Привет, Мио!");
        assertTrue(ChatInference.history.get(1).isEmpty());
        assertFalse(ChatInference.prompts.get(1).contains(ending));
        tap("Диалог");
        find("Контрольный ответ 1");
        find("Новая встреча");
        find("Контрольный ответ 2");
        snapshot("ai-replay");
    }

    @Test public void askAboutClueThenResumeTheExactBranch() throws Exception {
        ChatInference.available=true;
        launch("mio",false);
        String decision=WindowStory.INSTANCE.page(state("mio")).getChoices().get(1);
        var branch=follow("mio",1);
        tap("ИИ");
        tap("Книга");
        var save=state("mio");
        assertEquals(branch.getNode(),save.getNode());
        assertEquals(4,save.getClues());
        snapshot("ai-item");
        tap("Спросить об этом");
        String suggestion=entry().getText().toString();
        assertEquals(WindowDialogue.INSTANCE.askAbout(save,2),suggestion);
        assertTrue(ChatInference.questions.isEmpty());
        tap("Отправить");
        assertEquals(List.of(suggestion),ChatInference.questions);
        String prompt=ChatInference.prompts.get(0);
        assertTrue(prompt.contains(decision));
        assertTrue(prompt.contains(WindowStory.INSTANCE.clue(save,2)));
        for(int spot=0;spot<2;spot++)assertFalse(prompt.contains(WindowStory.INSTANCE.clue(save,spot)));
        assertTrue(prompt.contains(WindowStory.INSTANCE.page(save).getText()));
        tap("Сюжет");
        assertEquals(save,state("mio"));
        find(WindowStory.INSTANCE.page(save).getText());
        follow("mio",0);
        assertEquals(1,ChatInference.questions.size());
    }

    @Test @Config(qualifiers="w340dp-h620dp-port-xhdpi")
    public void noModelStillAllowsStoryAndLibrary() throws Exception {
        launch("aki",false);
        var scene=state("aki");
        tap("ИИ");
        snapshot("ai-offline");
        tap("Выбрать модель");
        Intent library=Shadows.shadowOf(a).getNextStartedActivity();
        assertNotNull(library);
        assertEquals("com.localmind.chat.MainActivity",library.getComponent().getClassName());
        assertEquals("games.afterbell.SELECT_MODEL",library.getAction());
        assertTrue(library.getBooleanExtra("showLibrary",false));
        host.pause();
        ChatInference.available=true;
        host.resume();
        settle();
        assertTrue(visible(entry()));
        tap("Сюжет");
        assertEquals(scene,state("aki"));
        follow("aki",0);
        assertTrue(ChatInference.questions.isEmpty());
    }

    @Test @Config(qualifiers="w762dp-h810dp-port-xhdpi",sdk=36)
    public void foldDraftRotationCancelAndRetry() throws Exception {
        ChatInference.available=true;
        launch("rin",true);
        String draft="Кто нажал на затвор?";
        entry().setText(draft);
        snapshot("ai-fold");
        rotate("w890dp-h412dp-land-xhdpi");
        assertEquals(draft,entry().getText().toString());
        snapshot("ai-wide");
        recreate();
        assertEquals(draft,entry().getText().toString());
        ChatInference.delayMs=8000L;
        tap("Отправить");
        find("Контрольный");
        tap("Остановить");
        idle(8100);
        render();
        assertEquals(draft,entry().getText().toString());
        ChatInference.delayMs=20L;
        tap("Отправить");
        assertEquals(List.of(draft,draft),ChatInference.questions);
        assertTrue(ChatInference.history.get(1).isEmpty());
        find("Контрольный ответ 2");
    }

    @Test public void failedInferenceDoesNotCountAsAnAnswer() throws Exception {
        ChatInference.available=true;
        ChatInference.fail=true;
        launch("yuna",true);
        var origin=state("yuna");
        String text="Покажешь остаток плёнки?";
        send(text);
        assertEquals(text,entry().getText().toString());
        assertEquals(origin,state("yuna"));
        snapshot("ai-retry");
        ChatInference.fail=false;
        tap("Отправить");
        assertEquals(List.of(text,text),ChatInference.questions);
        assertTrue(ChatInference.history.get(1).isEmpty());
        find("Контрольный ответ 2");
    }
}
