import com.localmind.chat.ChatRule;
import dev.rustfish.chess.CoachModes;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Run on the JVM with release Kotlin classes, kotlin-stdlib and org.json. */
public final class CoachModesTest {
    public static void main(String[] args) {
        List<ChatRule> saved = List.of(
            new ChatRule("abc", "Тренер по тактике", "Объясни, как заметить угрозу мата. Дай одну подсказку и задай вопрос о защите."),
            new ChatRule("def", "Study", "Покажи два варианта защиты.")
        );
        JSONArray modes = CoachModes.INSTANCE.encode(saved);
        assert modes.length() == 14;
        JSONObject study = modes.getJSONObject(0);
        assert study.getString("command").equals("/study") && !study.getBoolean("custom");
        assert study.getString("instruction").contains("простыми словами");
        JSONObject mine = modes.getJSONObject(12);
        assert mine.getString("id").equals("abc") && mine.getBoolean("custom");
        assert mine.getString("command").equals("/тренер-по-тактике");
        assert mine.getString("instruction").equals(saved.get(0).getText());
        assert modes.getJSONObject(13).getString("command").equals("/study-2");
        assert CoachModes.INSTANCE.encode(List.of()).length() == 12;
        System.out.println(modes);
    }
}
