package com.localmind.chat

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings

internal data class PhonePreview(val step: PhoneStep, val target: ComponentName? = null) {
    val detail get() = if (target == null) step.detail else step.detail + "\n" + target.packageName
}

internal object PhoneRunner {
    private val internalApps = mapOf(
        "rustfish" to "dev.rustfish.chess.MainActivity",
        "sudo wait" to "games.afterbell.wait.WaitActivity",
        "sudo before" to "games.afterbell.before.BeforeActivity",
        "sudo after school" to "games.afterbell.sudo.GameActivity",
        "sudo after story" to "games.afterbell.afterstory.AfterStoryActivity",
        "север" to "dev.sever.polarnight.Game",
        "блокнот" to "dev.wintr.suite.Notebook",
        "winter browser" to "gmd.wintersnow.browser.BrowserActivity",
        "wintr wave" to "dev.wintr.suite.Wave"
    )
    private val aliases = mapOf(
        "ютуб" to "youtube", "ютубчик" to "youtube", "телеграм" to "telegram",
        "телеграмм" to "telegram", "ватсап" to "whatsapp", "хром" to "chrome",
        "шахматы" to "rustfish", "растфиш" to "rustfish", "судо" to "sudo after school"
    )

    /** Only exact launcher labels and a few known TerraOne activities are eligible. */
    fun prepare(context: Context, step: PhoneStep): PhonePreview {
        if (step.kind != PhoneKind.APP) return PhonePreview(step)
        val label = step.text.lowercase().replace(":", " ").replace(Regex("""\s+"""), " ").trim()
        val key = aliases[label] ?: label
        internalApps[key]?.let { return PhonePreview(step.copy(text = key), ComponentName(context, it)) }
        val pm = context.packageManager
        val launch = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val found = pm.queryIntentActivities(launch, 0).filter {
            it.activityInfo.exported && it.activityInfo.enabled && it.loadLabel(pm).toString().equals(key, true)
        }
        val app = found.singleOrNull() ?: error(if (found.isEmpty())
            "Приложение «${step.text}» не найдено. Проверь название на рабочем столе."
            else "На телефоне несколько приложений с таким именем. Открой нужное вручную.")
        return PhonePreview(step.copy(text = app.loadLabel(pm).toString()),
            ComponentName(app.activityInfo.packageName, app.activityInfo.name))
    }

    /** Called only by the visible confirmation button. Never invoked by an inference callback. */
    fun perform(activity: Activity, preview: PhonePreview): String {
        val s = preview.step
        val intent = when (s.kind) {
            PhoneKind.WIFI -> Intent(Settings.ACTION_WIFI_SETTINGS)
            PhoneKind.BLUETOOTH -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            PhoneKind.DISPLAY -> Intent(Settings.ACTION_DISPLAY_SETTINGS)
            PhoneKind.BATTERY -> Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
            PhoneKind.SOUND -> Intent(Settings.ACTION_SOUND_SETTINGS)
            PhoneKind.SETTINGS -> Intent(Settings.ACTION_SETTINGS)
            PhoneKind.CAMERA -> Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
            PhoneKind.APP -> {
                val target = requireNotNull(preview.target)
                if (target.packageName == activity.packageName) Intent().setComponent(target)
                else {
                    check(prepare(activity, s).target == target) { "Список приложений изменился. Повтори команду." }
                    Intent.makeMainActivity(target).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            PhoneKind.MAP -> Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(s.text)))
            PhoneKind.SEARCH -> Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(s.text)))
            PhoneKind.DIAL -> Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", s.address, null))
            PhoneKind.SMS -> Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", s.address, null)).putExtra("sms_body", s.text)
            PhoneKind.SHARE -> Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, s.text), "Поделиться текстом")
            PhoneKind.TIMER -> Intent(AlarmClock.ACTION_SET_TIMER)
                .putExtra(AlarmClock.EXTRA_LENGTH, s.number).putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            PhoneKind.ALARM -> Intent(AlarmClock.ACTION_SET_ALARM)
                .putExtra(AlarmClock.EXTRA_HOUR, s.number / 60).putExtra(AlarmClock.EXTRA_MINUTES, s.number % 60)
                .putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            PhoneKind.VOLUME -> {
                val audio = activity.getSystemService(AudioManager::class.java)
                check(!audio.isVolumeFixed) { "На этом устройстве громкость фиксирована." }
                val stream = AudioManager.STREAM_MUSIC
                val max = audio.getStreamMaxVolume(stream)
                val target = ((max * s.number + 50) / 100).coerceIn(audio.getStreamMinVolume(stream), max)
                audio.setStreamVolume(stream, target, AudioManager.FLAG_SHOW_UI)
                val current = audio.getStreamVolume(stream)
                return "Громкость медиа • $current из $max"
            }
        }
        activity.startActivity(intent)
        return when (s.kind) {
            PhoneKind.DIAL -> "Открыт набор номера"
            PhoneKind.SMS -> "Открыт черновик"
            PhoneKind.SHARE -> "Открыт выбор приложения"
            PhoneKind.TIMER, PhoneKind.ALARM -> "Запрос передан в Часы"
            else -> "Открыто"
        }
    }
}
