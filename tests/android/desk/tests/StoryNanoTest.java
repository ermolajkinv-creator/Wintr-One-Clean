import static org.junit.Assert.*;
import static games.afterbell.afterstory.WindowDialogueKt.WORLD_RULE;
import android.content.SharedPreferences;
import com.google.mlkit.genai.common.FeatureStatus;
import com.localmind.chat.ChatInference;
import com.localmind.chat.Mode;
import com.localmind.chat.Turn;
import games.afterbell.afterstory.AfterStoryActivity;
import java.util.List;
import java.util.UUID;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,qualifiers="w390dp-h820dp-port-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class StoryNanoTest extends WindowUi {
    private SharedPreferences models() {
        return RuntimeEnvironment.getApplication().getSharedPreferences("models",0);
    }
    private void menu() {
        host=Robolectric.buildActivity(AfterStoryActivity.class).setup();
        a=host.get();
        settle();
    }
    private void send(String text) {
        entry().setText(text);
        tap("Отправить");
    }
    private void clientsClosed() {
        assertTrue(ChatInference.opened>0);
        assertEquals(ChatInference.opened,ChatInference.closed);
    }

    @Test @Config(qualifiers="w340dp-h620dp-port-xhdpi")
    public void explicitConsentAndDownloadRetryWithoutAFile() throws Exception {
        ChatInference.nanoStatus=FeatureStatus.DOWNLOADABLE;
        models().edit().putBoolean("nanoAllowed",false).putString("mode","FILE").apply();
        menu();
        snapshot("nano-menu");
        tap("AICore");
        assertEquals(0,ChatInference.opened);
        tap("Разрешить AICore");
        assertTrue(models().getBoolean("nanoAllowed",false));
        assertEquals(0,ChatInference.downloads);
        snapshot("nano-download");
        ChatInference.downloadFails=true;
        tap("Загрузить Gemini Nano");
        assertFalse(models().getBoolean("afterStoryNano",false));
        assertEquals(1,ChatInference.downloads);
        ChatInference.downloadFails=false;
        tap("Проверить ещё раз");
        assertEquals(1,ChatInference.downloads);
        tap("Загрузить Gemini Nano");
        assertEquals(2,ChatInference.downloads);
        snapshot("nano-ready");
        tap("Использовать AICore");
        assertTrue(models().getBoolean("afterStoryNano",false));
        assertEquals("FILE",models().getString("mode",null));
        recreate();
        tap("Юна");
        send("Что будем смотреть?");
        find("Ответ Nano 1");
        assertEquals(List.of(Mode.NANO),ChatInference.engines);
        assertTrue(ChatInference.prompts.get(0).contains("Ты Юна"));
        assertEquals(0,ChatInference.releaseCount);
        clientsClosed();
    }

    @Test public void privateAndWindowChatsUseFreshSessionsAndOwnHistories() throws Exception {
        ChatInference.nanoStatus=FeatureStatus.AVAILABLE;
        menu();
        tap("Мио");
        String personal="Привет, помнишь наше обещание?";
        entry().setText(personal);
        tap("Выбор ИИ");
        tap("Использовать AICore");
        assertEquals(personal,entry().getText().toString());
        tap("Отправить");
        find("Ответ Nano 1");
        snapshot("nano-personal");
        launch("mio",true);
        snapshot("nano-window");
        String first="Который час?";
        send(first);
        find("Ответ Nano 2");
        assertTrue(ChatInference.prompts.get(0).contains(WORLD_RULE));
        assertTrue(ChatInference.prompts.get(1).contains(WORLD_RULE));
        assertTrue(ChatInference.history.get(1).isEmpty());
        assertFalse(ChatInference.prompts.get(1).contains(personal));
        send("Уже так поздно?");
        find("Ответ Nano 3");
        assertEquals(List.of(new Turn(true,first),new Turn(false,"Ответ Nano 2")),
            ChatInference.history.get(2));
        assertEquals(List.of(Mode.NANO,Mode.NANO,Mode.NANO),ChatInference.engines);
        assertEquals(3L,ChatInference.nanoSessions.stream().map(UUID::fromString).distinct().count());
        assertEquals(0,ChatInference.downloads);
        assertEquals(0,ChatInference.releaseCount);
        clientsClosed();
    }

    @Test @Config(qualifiers="w890dp-h412dp-land-xhdpi")
    public void unavailableNanoKeepsDraftAndOnlyChangesEngineOnRequest() throws Exception {
        launch("aki",true);
        String draft="Что за звук в эфире?";
        entry().setText(draft);
        tap("Выбор ИИ");
        snapshot("nano-unavailable");
        tap("Закрыть");
        assertEquals(draft,entry().getText().toString());
        tap("Выбор ИИ");
        ChatInference.nanoStatus=FeatureStatus.AVAILABLE;
        tap("Проверить ещё раз");
        tap("Использовать AICore");
        assertEquals(draft,entry().getText().toString());
        ChatInference.available=true;
        ChatInference.nanoStatus=FeatureStatus.DOWNLOADING;
        tap("Отправить");
        assertEquals(draft,entry().getText().toString());
        assertTrue(ChatInference.engines.isEmpty());
        tap("Выбор ИИ");
        tap("Использовать GPU");
        assertFalse(models().getBoolean("afterStoryNano",true));
        tap("Отправить");
        assertEquals(List.of(Mode.FILE),ChatInference.engines);
        assertEquals(List.of(draft),ChatInference.questions);
        assertTrue(ChatInference.history.get(0).isEmpty());
        find("Контрольный ответ 1");
        ChatInference.nanoStatus=FeatureStatus.AVAILABLE;
        tap("Выбор ИИ");
        tap("Использовать AICore");
        assertEquals(1,ChatInference.releaseCount);
        assertEquals(0,ChatInference.downloads);
        clientsClosed();
    }

    @Test public void inProgressDoesNotStartANewDownload() {
        ChatInference.nanoStatus = FeatureStatus.DOWNLOADING;
        menu();
        tap("AICore");
        ChatInference.nanoStatus = FeatureStatus.AVAILABLE;
        idle(5400);
        settle();
        find("Использовать AICore");
        assertEquals(0, ChatInference.downloads);
        clientsClosed();
    }

    @Test public void jealousyLightingAndBoundaryFollowTheActiveRoom() throws Exception {
        ChatInference.nanoStatus = FeatureStatus.AVAILABLE;
        models().edit().putBoolean("afterStoryNano",true).apply();
        launch("yuna",true);
        entry().setText("Я встречаюсь с другой");
        tap("Свет · Ночь");
        assertEquals("Я встречаюсь с другой",entry().getText().toString());
        snapshot("lamp");
        tap("Отправить");
        assertTrue(ChatInference.prompts.get(0).contains("Ты ревнуешь"));
        assertTrue(ChatInference.prompts.get(0).contains("Горит тёплая лампа"));
        find("В звуке чужого имени слышен щелчок ножниц.");
        tap("Свет · Лампа");
        recreate();
        find("Тьма");
        snapshot("dark");
        tap("Свет · Тьма");
        snapshot("reflection");
        send("Хватит");
        assertTrue(ChatInference.prompts.get(1).contains("Остановись"));
        find("Продолжим");
        send("Как дела?");
        assertTrue(ChatInference.prompts.get(2).contains("просил остановиться"));
        send("Продолжим");
        assertFalse(ChatInference.prompts.get(3).contains("просил остановиться"));
        clientsClosed();
    }
}
