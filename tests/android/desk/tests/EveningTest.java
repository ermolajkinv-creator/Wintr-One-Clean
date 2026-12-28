import static org.junit.Assert.*;
import com.google.mlkit.genai.common.FeatureStatus;
import com.localmind.chat.ChatInference;
import com.localmind.chat.Mode;
import games.afterbell.afterstory.AfterStoryActivity;
import games.afterbell.afterstory.Evening;
import games.afterbell.afterstory.WindowBook;
import games.afterbell.afterstory.WindowStory;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,qualifiers="w390dp-h820dp-port-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class EveningTest extends WindowUi {
    private void play(String id,String moves) {
        if(id.equals("aki"))tap("Запомнил");
        for(char key:moves.toCharArray())tap(switch(id) {
            case "mio" -> "Карточка "+key;
            case "aki" -> key=='1'?"Точка":"Тире";
            case "rin" -> "Окно "+key;
            case "yuna" -> "Кадр "+key;
            case "all" -> "Билет "+key;
            default -> throw new AssertionError(id);
        });
        tap("Дальше");
    }

    private void winAndDiscuss(String id,String... rounds) throws Exception {
        launch(id,false);
        var saved=state(id);
        int count=ChatInference.questions.size();
        tap("Занятия");
        var game=Evening.Companion.get(id);
        find(game.getTitle());
        snapshot("evening-"+id);
        for(String round:rounds)play(id,round);
        find(game.getPrize());
        if(id.equals("all"))snapshot("evening-finish");
        tap("Обсудить с ИИ");
        assertEquals(game.getQuestion(),entry().getText().toString());
        assertEquals(count,ChatInference.questions.size());
        tap("Отправить");
        assertEquals(Mode.NANO,ChatInference.engines.get(count));
        assertEquals(game.getQuestion(),ChatInference.questions.get(count));
        assertTrue(ChatInference.history.get(count).isEmpty());
        String prompt=ChatInference.prompts.get(count);
        assertTrue(prompt.contains(game.getPrize()));
        for(String other:Evening.Companion.getRooms())if(!other.equals(id))
            assertFalse(prompt.contains(Evening.Companion.get(other).getPrize()));
        find("Ответ Nano "+(count+1));
        tap("Сюжет");
        assertEquals(saved,state(id));
    }

    @Test public void allFourSouvenirsUnlockTheGroupActivity() throws Exception {
        var app=RuntimeEnvironment.getApplication();
        var book=new WindowBook(app);
        app.getSharedPreferences("models",0).edit().putBoolean("afterStoryNano",true).apply();
        ChatInference.nanoStatus=FeatureStatus.AVAILABLE;
        winAndDiscuss("mio","1324","142635","16253847");
        winAndDiscuss("aki","112","2112","12112");
        winAndDiscuss("rin","5","37","258");
        assertFalse(book.getUnlocked());
        winAndDiscuss("yuna","231","3142","42513");
        assertTrue(book.getUnlocked());
        winAndDiscuss("all","2413");
        assertEquals(5,ChatInference.questions.size());
        assertEquals(0,ChatInference.downloads);
        assertEquals(ChatInference.opened,ChatInference.closed);
    }

    @Test public void cluesAloneOpenTheRoomButNotTheGroupActivity() {
        var book=new WindowBook(RuntimeEnvironment.getApplication());
        for(String id:new String[]{"mio","aki"})book.remember(WindowStory.INSTANCE.restore(id+":start:7"));
        launch("all",false);
        tap("Занятия");
        find("Нужно четыре сувенира");
        tap("Назад");
        assertEquals("start",state("all").getNode());
    }

    @Test @Config(qualifiers="w340dp-h620dp-port-xhdpi")
    public void albumStartsTheChosenGameFromMenu() throws Exception {
        host=Robolectric.buildActivity(AfterStoryActivity.class).setup();
        a=host.get();
        settle();
        tap("Занятия");
        var intent=Shadows.shadowOf(a).getNextStartedActivity();
        assertNotNull(intent);
        enterWindow(intent);
        snapshot("evening-album-small");
        tap(Evening.Companion.get("rin").getTitle());
        assertEquals("start",state("rin").getNode());
        play("rin","5");
        find("Этап 2 из 3");
        tap("Назад");
        rotate("w390dp-h820dp-port-xhdpi");
        snapshot("evening-album");
        find("1/3");
        assertFalse(lookup(Evening.Companion.get("all").getTitle()).isEnabled());
        tap("Закрыть");
        assertTrue(a.isFinishing());
    }

    @Test @Config(qualifiers="w762dp-h810dp-port-xhdpi",sdk=36)
    public void cardProgressSurvivesRotationAndLeavingWithoutAModel() throws Exception {
        launch("mio",false);
        var saved=state("mio");
        tap("Занятия");
        tap("Карточка 1");
        tap("Карточка 2");
        tap("Заново");
        tap("Подсказка");
        tap("Карточка 1");
        snapshot("evening-fold");
        rotate("w890dp-h412dp-land-xhdpi");
        snapshot("evening-wide");
        tap("Карточка 3");
        tap("Назад");
        tap("Занятия");
        play("mio","24");
        tap("Назад");
        assertEquals(saved,state("mio"));
        assertTrue(ChatInference.questions.isEmpty());
    }
}
