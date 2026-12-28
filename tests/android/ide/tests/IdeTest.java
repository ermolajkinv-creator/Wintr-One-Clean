import static org.junit.Assert.*;

import android.app.Dialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.os.Looper;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import com.localmind.chat.IdeActivity;
import com.localmind.chat.TerraAssistant;
import com.localmind.chat.TerraPreview;
import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowDialog;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class IdeTest {
    private ActivityController<IdeActivity> host;
    private static final String REPLACEMENT = "<h1>Проверка</h1>";

    @Before public void start() {
        TerraAssistant.answer = "Готово.\n```html\n" + REPLACEMENT + "\n```";
        TerraAssistant.calls = 0;
        TerraAssistant.lastQuestion = "";
        host = Robolectric.buildActivity(IdeActivity.class).setup();
        render();
    }

    @After public void close() {
        if (host != null) host.pause().stop().destroy();
    }

    private View root() {
        return host.get().findViewById(android.R.id.content);
    }

    private View active() {
        List<Dialog> dialogs = ShadowDialog.getShownDialogs();
        for (int i = dialogs.size() - 1; i >= 0; i--) {
            Dialog dialog = dialogs.get(i);
            if (dialog.isShowing()) return dialog.getWindow().getDecorView();
        }
        return root();
    }

    private void render() {
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(250, TimeUnit.MILLISECONDS);
        DisplayMetrics m = host.get().getResources().getDisplayMetrics();
        View content = root();
        content.measure(View.MeasureSpec.makeMeasureSpec(m.widthPixels, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(m.heightPixels, View.MeasureSpec.EXACTLY));
        content.layout(0, 0, m.widthPixels, m.heightPixels);
        View dialog = active();
        if (dialog != content) {
            int width = Math.min(m.widthPixels, (int) (560 * m.density));
            dialog.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                           View.MeasureSpec.makeMeasureSpec(m.heightPixels, View.MeasureSpec.AT_MOST));
            dialog.layout(0, 0, width, dialog.getMeasuredHeight());
        }
    }

    private void collect(View view, List<View> all) {
        if (view.getVisibility() != View.VISIBLE) return;
        all.add(view);
        if (view instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) collect(group.getChildAt(i), all);
        }
    }

    private static String label(View view) {
        return view instanceof TextView text ? text.getText().toString() : "";
    }

    private View find(View container, String query) {
        List<View> all = new ArrayList<>();
        collect(container, all);
        for (View v : all) if (query.equals(v.getContentDescription()) ||
                query.equalsIgnoreCase(label(v))) return v;
        for (View v : all) if (!(v instanceof EditText) && label(v).contains(query)) return v;
        StringBuilder tree = new StringBuilder();
        for (View v : all) tree.append(v.getContentDescription()).append(" / ").append(label(v)).append('\n');
        throw new AssertionError(query + " missing from " + tree);
    }

    private EditText editor() {
        return (EditText) find(root(), "Редактор кода");
    }

    private String code() {
        return editor().getText().toString();
    }

    private void tap(String name) {
        View container = active();
        View control = find(container, name);
        control.requestRectangleOnScreen(new Rect(0, 0, control.getWidth(), control.getHeight()), true);
        render();
        Rect touch = new Rect();
        assertTrue("Offscreen " + name, control.getGlobalVisibleRect(touch));
        long start = SystemClock.uptimeMillis();
        for (int event : new int[]{MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP}) {
            MotionEvent action = MotionEvent.obtain(start, start + event * 38L, event,
                touch.exactCenterX(), touch.exactCenterY(), 0);
            try {
                assertTrue("Touch not handled " + name, container.dispatchTouchEvent(action));
            } finally {
                action.recycle();
            }
        }
        render();
    }

    private void snapshot(String name) throws Exception {
        render();
        View content = root();
        Bitmap bmp = Bitmap.createBitmap(content.getWidth(), content.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        content.draw(canvas);
        View dialog = active();
        if (dialog != content) {
            canvas.drawColor(0x73000000);
            canvas.translate((content.getWidth() - dialog.getWidth()) / 2f,
                             (content.getHeight() - dialog.getHeight()) / 2f);
            dialog.draw(canvas);
        }
        File dir = new File(System.getProperty("shots"));
        dir.mkdirs();
        try (FileOutputStream stream = new FileOutputStream(new File(dir, "ide-" + name + ".png"))) {
            assertTrue(bmp.compress(Bitmap.CompressFormat.PNG, 100, stream));
        } finally {
            bmp.recycle();
        }
    }

    private void workflow(String device) throws Exception {
        find(root(), "Старт");
        find(root(), "index.html");
        assertTrue(code().contains("Привет, мир!"));
        snapshot(device);
        String edited = code() + "<!-- Изменение -->";
        editor().setText(edited);
        tap("Файлы");
        snapshot(device + "-picker");
        tap("style.css");
        assertTrue(code().contains("display: grid"));
        String style = code() + "footer { color: red }";
        editor().setText(style);
        host.recreate();
        render();
        assertEquals(style, code());
        tap("Файлы"); tap("index.html");
        assertEquals(edited, code());
        tap("Запуск");
        Intent intent = Shadows.shadowOf(host.get()).getNextStartedActivity();
        assertNotNull(intent);
        assertEquals(TerraPreview.class.getName(), intent.getComponent().getClassName());
        assertEquals("Старт", intent.getStringExtra("project"));
        assertEquals("index.html", intent.getStringExtra("file"));
        assertEquals(0, TerraAssistant.calls);
    }

    private void proposal(String device) throws Exception {
        String before = code();
        tap("ИИ");
        tap("Исправить");
        assertEquals(1, TerraAssistant.calls);
        assertTrue(TerraAssistant.lastQuestion.contains("Привет, мир!"));
        find(active(), "Применить");
        assertEquals(before, code());
        snapshot(device + "-proposal");
        tap("Отмена");
        assertEquals(before, code());
        tap("ИИ"); tap("Исправить"); tap("Применить");
        assertEquals(REPLACEMENT, code());
    }

    @Test @Config(qualifiers="w360dp-h740dp-port-xhdpi")
    public void onlySelectedFragmentSentAndReplaced() {
        String before = code();
        String fragment = "<h1>Привет, мир!</h1>";
        int start = before.indexOf(fragment);
        assertTrue(start >= 0);
        editor().requestFocus();
        editor().setSelection(start, start + fragment.length());
        tap("ИИ"); tap("Исправить");
        assertTrue(TerraAssistant.lastQuestion.endsWith(fragment));
        assertFalse(TerraAssistant.lastQuestion.contains("style.css"));
        assertEquals(before, code());
        tap("Применить");
        assertEquals(before.replace(fragment, REPLACEMENT), code());
        tap("Отменить правку");
        assertEquals(before, code());
    }

    @Test @Config(qualifiers="w360dp-h740dp-port-xhdpi")
    public void searchUndoAndRedo() {
        String before = code();
        tap("Поиск");
        List<View> fields = new ArrayList<>();
        collect(active(), fields);
        int count = 0;
        for (View field : fields) if (field instanceof EditText text) {
            text.setText(count++ == 0 ? "мир" : "Terra");
        }
        assertEquals(2, count);
        tap("Заменить все");
        String changed = before.replace("мир", "Terra");
        assertNotEquals(before, changed);
        assertEquals(changed, code());
        tap("Отменить правку");
        assertEquals(before, code());
        tap("Повторить правку");
        assertEquals(changed, code());
    }

    @Test @Config(qualifiers="w360dp-h740dp-port-xhdpi")
    public void phoneFilesAndRun() throws Exception {
        workflow("phone");
        String before = code();
        RuntimeEnvironment.setQualifiers("w740dp-h360dp-land-xhdpi");
        host.configurationChange();
        render();
        assertEquals(before, code());
        snapshot("landscape");
    }

    @Test @Config(sdk=36, qualifiers="w820dp-h740dp-land-xhdpi")
    public void foldFilesAndRun() throws Exception {
        workflow("fold");
    }

    @Test @Config(qualifiers="w360dp-h740dp-port-xhdpi")
    public void phoneRequiresApproval() throws Exception {
        proposal("phone");
    }

    @Test @Config(sdk=36, qualifiers="w820dp-h740dp-land-xhdpi")
    public void foldRequiresApproval() throws Exception {
        proposal("fold");
    }
}
