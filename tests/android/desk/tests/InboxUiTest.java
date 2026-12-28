import static org.junit.Assert.*;
import com.localmind.chat.ChatInference;
import games.afterbell.afterstory.AfterStoryActivity;
import games.afterbell.afterstory.Letters;
import games.afterbell.afterstory.IncomingLines;
import android.content.Intent;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,qualifiers="w390dp-h820dp-port-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class InboxUiTest extends WindowUi {
    void menu() {
        host=Robolectric.buildActivity(AfterStoryActivity.class).setup();
        a=host.get();settle();
    }
    void say(String text) {
        entry().setText(text);tap("Отправить");
    }
    @Test public void initialLetterCanBeReadOfflineAndAskedAbout() throws Exception {
        menu();
        var box=new Letters(a, System::currentTimeMillis);
        assertEquals(1,box.count());
        snapshot("letters-inbox");
        tap("Прочитать письмо · Юна");
        String initial=IncomingLines.INSTANCE.line("yuna",null,0);
        find(initial);assertEquals(0,box.count());
        assertTrue(ChatInference.prompts.isEmpty());
        recreate();find(initial);
        ChatInference.available=true;
        say("Я хочу узнать подробности");
        assertTrue(ChatInference.prompts.get(0).contains(initial));
        assertTrue(ChatInference.prompts.get(0).contains("4–7 фраз"));
        assertTrue(ChatInference.history.get(0).isEmpty());
        assertEquals(2,box.history("yuna").size());
    }

    @Test public void completedExchangeTriggersAnotherChatWithoutSharingText() throws Exception {
        ChatInference.available=true;
        menu();tap("Мио");say("Пусть в дневнике останется 97125");
        tap("К историям");tap("Рин");
        ChatInference.fail=true;
        say("Мой секрет 98631");
        var box=new Letters(a, System::currentTimeMillis);
        assertFalse(box.unread("mio"));
        ChatInference.fail=false;
        tap("Отправить");
        assertTrue(box.unread("mio"));
        var prompt=ChatInference.prompts.get(2);
        assertTrue(prompt.contains("Мио"));
        assertFalse(prompt.contains("97125"));
        assertTrue(prompt.contains("Ты ревнуешь"));
        entry().setText("Черновик для Рин");
        tap("Прочитать письмо · Мио");
        assertFalse(box.unread("mio"));
        String letter=IncomingLines.INSTANCE.line("mio","rin",0);
        find(letter);snapshot("letters-reaction");
        say("Почему ты так поступила?");
        prompt=ChatInference.prompts.get(3);
        assertTrue(prompt.contains(letter));
        assertFalse(prompt.contains("98631"));
        assertEquals(2,ChatInference.history.get(3).size());
        tap("К историям");tap("Рин");
        assertEquals("Черновик для Рин",entry().getText().toString());
    }

    @Test public void storyChoicesWorkOfflineAndOpenTheRightSender() {
        launch("mio",false);
        follow("mio",0);
        tap("Истории");tap("Рин");follow("rin",0);
        tap("Прочитать письмо · Мио");
        Intent open=Shadows.shadowOf(a).getNextStartedActivity();
        assertEquals(AfterStoryActivity.class.getName(),open.getComponent().getClassName());
        assertEquals("mio",open.getStringExtra("sender"));
        assertTrue(ChatInference.prompts.isEmpty());
    }
}
