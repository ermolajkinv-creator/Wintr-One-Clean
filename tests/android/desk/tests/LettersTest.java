import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.app.AlarmManager;
import android.app.Application;
import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import com.localmind.chat.ChatInference;
import games.afterbell.afterstory.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35)
public class LettersTest {
    private static final long MINUTE = 60_000L;
    private long now;
    private Application app;
    private Letters box;
    private AlarmManager alarms;
    private NotificationManager notices;

    @Before public void init() {
        app = RuntimeEnvironment.getApplication();
        app.getSharedPreferences("sudo.afterstory", Context.MODE_PRIVATE).edit().clear().commit();
        now = System.currentTimeMillis();
        box = new Letters(app, () -> now);
        alarms = app.getSystemService(AlarmManager.class);
        notices = app.getSystemService(NotificationManager.class);
        shadowOf(notices).setNotificationsEnabled(true);
        ChatInference.reset();
    }

    @After public void offline() {
        assertTrue(ChatInference.prompts.isEmpty());
        assertTrue(ChatInference.questions.isEmpty());
        assertEquals(0, ChatInference.opened);
    }

    @Test public void visitsDeliverAtMostOneLetterAndSurviveRestart() {
        assertTrue(box.getEnabled());
        String first = box.visit(null).getId();
        assertTrue(box.unread(first));
        assertEquals(1, box.count());
        assertTrue(box.history(first).get(0).getLetter());
        box = new Letters(app, () -> now);
        assertEquals(first, box.latest().getId());
        box.markRead(first);
        assertEquals(0, box.count());
        assertNull(box.latest());
        assertEquals(1, box.history(first).size());
        now += 12 * MINUTE - 1;
        assertNull(box.visit(null));
        now++;
        String next = box.visit(first).getId();
        assertNotEquals(first, next);
        now += 48 * 60 * MINUTE;
        assertNotNull(box.visit(null));
        assertNull(box.visit(null));
        assertEquals(2, box.count());
    }

    @Test public void oldChatsAndDraftsSurviveOrdinaryLetterRotation() {
        var prefs = app.getSharedPreferences("sudo.afterstory", Context.MODE_PRIVATE);
        prefs.edit().putString("mio", "[[\"Привет\",\"Давно не виделись\"]]")
                .putString("draft.mio", "Мой черновик").commit();
        assertNull(box.history("mio").get(0).getRival());
        var senders = new java.util.HashSet<String>();
        String first = null;
        for (int i = 0; i < 4; i++) {
            String id = box.visit(null).getId();
            if (i == 0) first = id;
            assertTrue(senders.add(id));
            box.markRead(id);
            now += 12 * MINUTE;
        }
        assertEquals("Мой черновик", prefs.getString("draft.mio", ""));
        assertEquals("Давно не виделись", box.history("mio").get(0).getAnswer());
        assertTrue(box.history("mio").get(1).getLetter());
        var history = box.history(first);
        String previous = history.get(history.size() - 1).getAnswer();
        assertEquals(first, box.visit(null).getId());
        assertNotEquals(previous, box.history(first).get(history.size()).getAnswer());
    }

    @Test public void oneJealousFollowUpWithoutLeakingTheOtherConversation() {
        String id = box.visit(null).getId();
        String other = id.equals("aki") ? "mio" : "aki";
        box.spoke(id);
        assertEquals(id, box.rival(other, "Привет"));
        box.replied(other, new Exchange("Личный вопрос 831", "Секрет 724", id), true);
        var log = box.history(id);
        assertEquals(2, log.size());
        var follow = log.get(1);
        assertTrue(follow.getLetter());
        assertEquals(other, follow.getRival());
        assertTrue(follow.getAnswer().contains(other.equals("aki") ? "Аки" : "Мио"));
        assertFalse(follow.getAnswer().contains("831"));
        assertFalse(follow.getAnswer().contains("724"));
        assertEquals(1, box.count());
        assertEquals("Секрет 724", box.history(other).get(0).getAnswer());
        now += 6 * MINUTE;
        box.spoke(id);
        box.spoke(other);
        assertEquals(2, box.history(id).size());
        box.markRead(id);
        now += 6 * MINUTE;
        box.spoke(id);
        box.spoke(other);
        assertEquals(3, box.history(id).size());
        assertNotEquals(follow.getAnswer(), box.history(id).get(2).getAnswer());
    }

    @Test public void jealousyHasBothACooldownAndAConversationExpiry() {
        box.spoke("mio");
        box.spoke("rin");
        box.markRead("mio");
        now += 5 * MINUTE - 1;
        box.spoke("mio");
        box.spoke("rin");
        assertFalse(box.unread("mio"));
        now++;
        box.spoke("mio");
        box.spoke("rin");
        assertTrue(box.unread("mio"));
        now += 30 * MINUTE;
        assertNull(box.rival("aki", "Привет"));
        box.spoke("aki");
        assertEquals(1, box.history("rin").size());
    }

    @Test public void pauseIsEffectiveEvenIfTheModelNeverAnswers() {
        box.spoke("mio");
        box.beforeSend("mio", "Перестань");
        box = new Letters(app, () -> now);
        assertNull(box.rival("rin", "Привет"));
        box.spoke("mio");
        box.spoke("rin");
        assertFalse(box.unread("mio"));
        assertNull(box.rival("mio", "Продолжим"));
        box.replied("mio", new Exchange("Продолжим", "Хорошо", null), false);
        box.spoke("rin");
        assertTrue(box.unread("mio"));
        box.reset("mio");
        assertFalse(box.unread("mio"));
        assertTrue(box.history("mio").isEmpty());
    }

    @Test @Config(sdk=36) public void optInSchedulesOnePrivateNotificationAndReadCancelsIt() {
        assertFalse(box.getPhone());
        box.pause();
        assertNull(shadowOf(alarms).peekNextScheduledAlarm());
        box.setPhone(true);
        box.pause();
        box.pause();
        assertEquals(1, shadowOf(alarms).getScheduledAlarms().size());
        var alarm = shadowOf(alarms).getNextScheduledAlarm();
        assertEquals(AlarmManager.RTC_WAKEUP, alarm.getType());
        assertEquals(0L, alarm.getIntervalMs());
        assertEquals(now + 45 * MINUTE, alarm.getTriggerAtMs());
        assertEquals(LetterReceiver.class.getName(),
                shadowOf(alarm.operation).getSavedIntent().getComponent().getClassName());
        now = alarm.getTriggerAtMs() - 1;
        box.receive();
        assertEquals(0, box.count());
        now++;
        box.receive();
        box.receive();
        assertEquals(1, notices.getActiveNotifications().length);
        Notification item = notices.getActiveNotifications()[0].getNotification();
        assertEquals(Notification.VISIBILITY_PRIVATE, item.visibility);
        String sender = box.latest().getId();
        assertFalse(item.extras.getString(Notification.EXTRA_TEXT).contains(box.history(sender).get(0).getAnswer()));
        Intent open = shadowOf(item.contentIntent).getSavedIntent();
        assertEquals(AfterStoryActivity.class.getName(), open.getComponent().getClassName());
        assertEquals(sender, open.getStringExtra("sender"));
        box.markRead(sender);
        assertEquals(0, notices.getActiveNotifications().length);
        box.pause();
        now += 45 * MINUTE;
        box.receive();
        assertEquals(0, notices.getActiveNotifications().length);
    }

    @Test public void revokedPermissionAndDisabledLettersCancelDelivery() {
        box.setPhone(true);
        box.pause();
        shadowOf(notices).setNotificationsEnabled(false);
        now += 45 * MINUTE;
        box.receive();
        assertEquals(0, box.count());
        shadowOf(notices).setNotificationsEnabled(true);
        box.pause();
        box.setEnabled(false);
        assertFalse(box.getPhone());
        assertNull(shadowOf(alarms).peekNextScheduledAlarm());
        box.setPhone(true);
        assertFalse(box.getPhone());
        now += 45 * MINUTE;
        box.receive();
        assertNull(box.visit(null));
        box.spoke("mio");
        box.spoke("yuna");
        assertEquals(0, box.count());
        assertEquals(0, notices.getActiveNotifications().length);
    }
}
