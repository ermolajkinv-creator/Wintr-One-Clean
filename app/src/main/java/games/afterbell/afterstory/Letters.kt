package games.afterbell.afterstory

import android.app.*
import android.content.*
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONException

/**
 * All writes are serialized on the main looper, including the private receiver.
 * No other conversation's text is ever passed to the speaker or to the notification.
 */
internal class Letters(private val context: Context, private val clock: () -> Long = System::currentTimeMillis) {
    private val store = context.getSharedPreferences("sudo.afterstory", Context.MODE_PRIVATE)
    private val handler = Handler(Looper.getMainLooper())
    private val notifications get() = context.getSystemService(NotificationManager::class.java)
    private val alarms get() = context.getSystemService(AlarmManager::class.java)
    private fun actor(id: String?) = routes.firstOrNull { it.id == id }
    private fun elapsed(key: String) = if (store.contains(key)) clock() - store.getLong(key, 0) else Long.MAX_VALUE
    private fun recent(key: String, ms: Long) = elapsed(key) in 0 until ms
    private fun available(id: String) = !store.getBoolean("quiet.$id", false)
    fun unread(id: String) = store.contains("unread.$id")
    fun latest(): Route? = routes.filter { unread(it.id) }.maxByOrNull { store.getLong("unread." + it.id, 0) }
    fun count() = routes.count { unread(it.id) }
    var enabled: Boolean
        get() = store.getBoolean("letters", true)
        set(value) {
            store.edit().putBoolean("letters", value).remove("last").remove("lastAt").apply()
            if (!value) phone = false
        }
    var phone: Boolean
        get() = store.getBoolean("phone", false)
        set(value) {
            store.edit().putBoolean("phone", value && enabled).apply()
            if (!value) {
                cancelAlarm()
                routes.forEach { notifications.cancel(it.id, NOTICE) }
            }
        }

    fun history(id: String): List<Exchange> = try {
        val records = JSONArray(store.getString(id, "[]"))
        List(records.length()) { i ->
            val t = records.getJSONArray(i)
            Exchange(t.getString(0), t.getString(1), actor(t.optString(2))?.id)
        }
    } catch (_: JSONException) { emptyList() }

    private fun append(id: String, turn: Exchange) {
        val data = JSONArray()
        for (pair in history(id).takeLast(47) + turn) {
            data.put(JSONArray().put(pair.player).put(pair.answer).put(pair.rival.orEmpty()))
        }
        val update = store.edit().putString(id, data.toString())
        if (turn.letter) {
            val seq = store.getLong("serial", 0) + 1
            update.putLong("serial", seq).putLong("unread.$id", seq).putLong("arrived.$id", clock())
        } else update.remove("draft.$id")
        update.apply()
    }

    /** Return the one pending sender for the compact in-game banner. */
    fun banner(view: android.widget.TextView, detail: Boolean, open: (Route) -> Unit) {
        val sender = latest()
        view.visibility = if (sender != null) android.view.View.VISIBLE else android.view.View.GONE
        if (sender == null) return
        val letter = history(sender.id).lastOrNull() ?: return
        view.setTextColor(games.afterbell.sudo.hue(sender.id))
        view.text = if (detail) "●  " + sender.name + "   ·   Новое сообщение\n" + letter.answer
            else "●  " + sender.name + "   ·   " + letter.answer
        view.contentDescription = "Прочитать письмо · " + sender.name
        view.setOnClickListener { open(sender) }
    }

    fun markRead(id: String) {
        if (!unread(id)) return
        store.edit().remove("unread.$id").apply()
        notifications.cancel(id, NOTICE)
    }

    fun reset(id: String) {
        markRead(id)
        val edit = store.edit().remove(id).remove("draft.$id").remove("quiet.$id")
            .remove("jealous.$id").remove("arrived.$id")
        if (store.getString("last", null) == id) edit.remove("last").remove("lastAt")
        edit.apply()
    }

    private fun deliver(id: String, rival: String?): Boolean {
        if (!enabled || !available(id) || id == rival) return false
        if (unread(id) && (rival == null || history(id).lastOrNull()?.rival != null)) return false
        val key = "line.$id." + (rival ?: "alone")
        val n = store.getInt(key, 0)
        append(id, Exchange("", IncomingLines.line(id, rival, n), rival))
        store.edit().putInt(key, n + 1).putLong("posted", clock()).apply()
        return true
    }

    private fun last(): String? = actor(store.getString("last", null))?.id?.takeIf {
        recent("lastAt", 30 * MINUTE) && available(it)
    }

    fun rival(id: String, message: String): String? {
        if (!enabled || !available(id) || Attachment.stopping(message) || Attachment.resuming(message)) return null
        return last()?.takeIf { it != id }
    }

    // Honouring a request for quiet does not depend on a working model or a successful response.
    fun beforeSend(id: String, message: String) {
        if (!Attachment.stopping(message)) return
        val edit = store.edit().putBoolean("quiet.$id", true)
        if (store.getString("last", null) == id) edit.remove("last").remove("lastAt")
        edit.apply()
    }

    fun replied(id: String, turn: Exchange, personal: Boolean) {
        if (personal) append(id, turn)
        if (Attachment.resuming(turn.player) && !Attachment.stopping(turn.player))
            store.edit().remove("quiet.$id").apply()
        if (!Attachment.stopping(turn.player)) spoke(id)
    }

    /** Successful chats and actual story choices count. Merely looking at a portrait does not. */
    fun spoke(id: String) {
        if (!enabled || actor(id) == null || !available(id)) return
        val previous = last()
        store.edit().putString("last", id).putLong("lastAt", clock()).apply()
        if (previous != null && previous != id && !recent("jealous.$previous", 5 * MINUTE)) {
            if (deliver(previous, id)) store.edit().putLong("jealous.$previous", clock()).apply()
        }
    }

    /** One new letter at a time, never a backlog of missed timers. */
    fun visit(active: String?): Route? {
        if (!enabled || recent("posted", 12 * MINUTE)) return null
        val start = store.getInt("cursor", routes.lastIndex)
        for (i in routes.indices) {
            val pos = (start + i) % routes.size
            val route = routes[pos]
            if (route.id == active || recent("arrived." + route.id, 10 * MINUTE)) continue
            if (deliver(route.id, null)) {
                store.edit().putInt("cursor", (pos + 1) % routes.size).apply()
                return route
            }
        }
        return null
    }

    fun resume(active: () -> String?, arrived: () -> Unit) {
        cancelAlarm()
        handler.removeCallbacksAndMessages(null)
        visit(active())
        handler.postDelayed(object : Runnable {
            override fun run() {
                if (visit(active()) != null) arrived()
                handler.postDelayed(this, MINUTE)
            }
        }, MINUTE)
    }

    fun pause() {
        handler.removeCallbacksAndMessages(null)
        if (!phone || !enabled || !notifications.areNotificationsEnabled()) return
        // At most one opt-in reminder after leaving, and no repeating background service.
        val next = clock() + 45 * MINUTE
        store.edit().putLong("alarm", next).apply()
        alarms.set(AlarmManager.RTC_WAKEUP, next, pending())
    }

    private fun pending() = PendingIntent.getBroadcast(context, NOTICE,
        Intent(context, LetterReceiver::class.java), PendingIntent.FLAG_IMMUTABLE)
    private fun cancelAlarm() {
        if (store.contains("alarm")) {
            store.edit().remove("alarm").apply()
            alarms.cancel(pending())
        }
    }

    fun receive() {
        val due = store.getLong("alarm", Long.MAX_VALUE)
        if (due > clock()) return
        store.edit().remove("alarm").apply()
        if (!phone || !enabled || !notifications.areNotificationsEnabled() ||
            recent("notice", 6 * 60 * MINUTE)) return
        val sender = visit(null) ?: return
        notifications.createNotificationChannel(NotificationChannel(CHANNEL, "After Story · Письма",
            NotificationManager.IMPORTANCE_LOW))
        val intent = Intent(context, AfterStoryActivity::class.java).putExtra("sender", sender.id)
        val open = PendingIntent.getActivity(context, NOTICE + routes.indexOf(sender), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val item = Notification.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_email)
            .setContentTitle("SUDO · After Story")
            .setContentText(sender.name + " оставила тебе сообщение.")
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setCategory(Notification.CATEGORY_MESSAGE)
            .setAutoCancel(true).setContentIntent(open).build()
        try {
            notifications.notify(sender.id, NOTICE, item)
            store.edit().putLong("notice", clock()).apply()
        } catch (_: SecurityException) {
            // Android permission may have changed since the alarm was scheduled.
        }
    }

    private companion object {
        const val MINUTE = 60_000L
        const val NOTICE = 13200
        const val CHANNEL = "afterstory_letters"
    }
}

class LetterReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Letters(context).receive()
    }
}
