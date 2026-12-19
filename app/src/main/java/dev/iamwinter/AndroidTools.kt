package dev.iamwinter
import dev.wintr.suite.R

import android.app.*
import android.content.*
import android.hardware.Sensor
import android.hardware.SensorManager
import android.media.AudioManager
import android.net.*
import android.os.*
import android.provider.CalendarContract
import androidx.compose.runtime.*
import org.json.JSONArray
import java.net.Inet4Address
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.UUID

fun Context.wifiAddress():String? {
    val cm=getSystemService(ConnectivityManager::class.java)
    return cm.allNetworks.asSequence().filter{n->
        val caps=cm.getNetworkCapabilities(n)
        caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)==true && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
    }.flatMap {cm.getLinkProperties(it)?.linkAddresses.orEmpty().asSequence()}
        .map{it.address}.firstOrNull{it is Inet4Address && it.isSiteLocalAddress}?.hostAddress
}

data class Memo(val id:String,val text:String,val task:Boolean,val done:Boolean)
class Notebook(private val prefs:SharedPreferences) {
    var items by mutableStateOf(JSONArray(prefs.getString("memos","[]")?:"[]").rows().map{
        Memo(it.s("id"),it.s("text"),it.optBoolean("task"),it.optBoolean("done"))
    })
        private set
    private fun save(list:List<Memo>){
        prefs.edit().putString("memos",arr(list.map{obj("id" to it.id,"text" to it.text,"task" to it.task,"done" to it.done)}).toString()).apply()
        items=list
    }
    @Synchronized fun add(text:String,task:Boolean):String {
        if(items.size>=200) throw UserError("В блокноте 200 записей. Сначала удалите ненужные записи на телефоне.")
        if(text.isBlank()||text.length>2000)throw UserError("Нужно от 1 до 2000 символов")
        val item=Memo(UUID.randomUUID().toString().take(12),text.trim(),task,false)
        save(listOf(item)+items)
        return "Сохранено · ${item.id}"
    }
    @Synchronized fun remove(id:String)=save(items.filterNot{it.id==id})
    @Synchronized fun mark(id:String,done:Boolean=true):String {
        if(items.none{it.task&&it.id==id})throw UserError("Задача не найдена")
        save(items.map{if(it.id==id)it.copy(done=done) else it})
        return "Задача обновлена"
    }
    fun tools()=listOf(
        Tool("notes_list","Поиск по блокноту",Group.NOTES,"Найти записи и задачи только из iamwinter. Возвращает до 8 записей с ID.",
            listOf(Arg("query","Слова для поиска",false),Arg("offset","Сколько записей пропустить",false))){
            val q=it.s("query")
            val offset=it.s("offset","0").toIntOrNull()?.coerceIn(0,200)?:0
            items.filter{m->m.text.contains(q,true)}.drop(offset).take(8).joinToString("\n"){m->
                "${m.id} · "+(if(m.task)if(m.done)"[x] " else "[ ] " else "")+m.text
            }.ifBlank{"Нет записей"}
        },
        Tool("note_add","Записать заметку",Group.NOTES,"Сохранить текст в блокноте iamwinter.",
            listOf(Arg("text","Заметка",limit=2000)),true){add(it.s("text"),false)},
        Tool("task_add","Создать задачу",Group.NOTES,"Добавить задачу в блокнот iamwinter.",
            listOf(Arg("text","Задача",limit=2000)),true){add(it.s("text"),true)},
        Tool("task_done","Завершить задачу",Group.NOTES,"Отметить задачу из блокнота как выполненную.",
            listOf(Arg("id","ID из notes_list")),true){mark(it.s("id"))}
    )
}

private fun gib(n:Long)="%.2f ГиБ".format(n/1073741824.0)
fun phoneTools(c:Context)=listOf(
    Tool("phone_info","О телефоне",Group.PHONE,"Модель, версия Android, архитектура и время работы без перезагрузки."){
        "${Build.MANUFACTURER} ${Build.MODEL}\nAndroid ${Build.VERSION.RELEASE}, API ${Build.VERSION.SDK_INT} · ${Build.SUPPORTED_ABIS.joinToString()}\nРаботает ${SystemClock.elapsedRealtime()/60000} мин"
    },
    Tool("battery","Батарея",Group.PHONE,"Заряд, температура и подключение к питанию."){
        val b=c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))?:throw UserError("Нет данных")
        val level=b.getIntExtra(BatteryManager.EXTRA_LEVEL,0)*100/b.getIntExtra(BatteryManager.EXTRA_SCALE,100).coerceAtLeast(1)
        val power=when(b.getIntExtra(BatteryManager.EXTRA_PLUGGED,0)){1->"адаптер";2->"USB";4->"беспроводное питание";else->"от батареи"}
        "$level% · $power\n${b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,0)/10.0} °C · ${b.getIntExtra(BatteryManager.EXTRA_VOLTAGE,0)} мВ"
    },
    Tool("storage","Накопитель",Group.PHONE,"Доступное и общее место во внутренней памяти."){
        val fs=StatFs(c.filesDir.path)
        "Свободно ${gib(fs.availableBytes)} из ${gib(fs.totalBytes)}"
    },
    Tool("memory","Оперативная память",Group.PHONE,"Сколько оперативной памяти видно Android и сколько доступно."){
        val m=ActivityManager.MemoryInfo()
        c.getSystemService(ActivityManager::class.java).getMemoryInfo(m)
        "Доступно ${gib(m.availMem)} из ${gib(m.totalMem)} · ${if(m.lowMemory)"нехватка памяти" else "в норме"}"
    },
    Tool("network","Подключение",Group.PHONE,"Тип сети, проверка доступа в интернет и тарификация. Без SSID и IP."){
        val cm=c.getSystemService(ConnectivityManager::class.java)
        val caps=cm.getNetworkCapabilities(cm.activeNetwork)
        val type=when {
            caps==null->"Нет подключения"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)->"VPN"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)->"Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)->"Мобильная сеть"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)->"Ethernet"
            else->"Другая сеть"
        }
        "$type · ${if (caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)==true)"интернет доступен" else "доступ не подтверждён"} · ${if(cm.isActiveNetworkMetered)"тарифицируется" else "без тарификации"}"
    },
    Tool("screen","Экран",Group.PHONE,"Текущий размер экрана приложения и плотность пикселей."){
        val d=c.resources.displayMetrics
        "${d.widthPixels} × ${d.heightPixels} px · ${d.densityDpi} dpi"
    },
    Tool("sensors","Датчики",Group.PHONE,"Перечень доступных датчиков без считывания их показаний."){
        c.getSystemService(SensorManager::class.java).getSensorList(Sensor.TYPE_ALL).map{it.name}.distinct().joinToString("\n").ifBlank{"Нет датчиков"}
    },
    Tool("volume","Громкость",Group.PHONE,"Уровень звука для музыки, звонков и будильника."){
        val a=c.getSystemService(AudioManager::class.java)
        listOf("Музыка" to AudioManager.STREAM_MUSIC,"Звонок" to AudioManager.STREAM_RING,"Будильник" to AudioManager.STREAM_ALARM).joinToString("\n"){(s,i)->
            "$s · ${a.getStreamVolume(i)}/${a.getStreamMaxVolume(i)}"
        }
    }
)

class Actions(private val c:Context) {
    private val nm=c.getSystemService(NotificationManager::class.java)
    private var last=0L
    @Synchronized private fun allow() {
        val now=SystemClock.elapsedRealtime()
        if(now-last<3000L && last!=0L)throw UserError("Повторите через 3 секунды")
        last=now
    }
    private fun show(title:String,detail:String,action:Intent?=null):String {
        if(!nm.areNotificationsEnabled())throw UserError("Разрешите уведомления iamwinter на телефоне")
        nm.createNotificationChannel(NotificationChannel("requests","Запросы MCP",NotificationManager.IMPORTANCE_DEFAULT))
        if (nm.getNotificationChannel("requests").importance==NotificationManager.IMPORTANCE_NONE)throw UserError("Включите канал «Запросы MCP»")
        allow()
        val n=Notification.Builder(c,"requests").setSmallIcon(R.drawable.ic_stat).setContentTitle("MCP · $title")
            .setContentText(detail).setVisibility(Notification.VISIBILITY_PRIVATE)
            .setStyle(Notification.BigTextStyle().bigText(detail)).setAutoCancel(true)
        val intent=action?:Intent(c,MainActivity::class.java)
        val p=PendingIntent.getActivity(c,35,intent,PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        n.setContentIntent(p)
        nm.notify(35,n.build())
        return if(action==null)"Уведомление отправлено" else "На телефоне показано предложение. Для открытия пользователь должен нажать уведомление."
    }
    fun tools()=listOf(
        Tool("notify","Уведомление",Group.ACTION,"Показать текст в уведомлении на телефоне.",listOf(Arg("text","Текст",limit=600)),true){
            show("Сообщение",it.s("text"))
        },
        Tool("open_link","Открыть ссылку",Group.ACTION,"Предложить перейти по HTTPS-ссылке нажатием на уведомление.",
            listOf(Arg("url","Ссылка HTTPS",limit=2048)),true){
            val url=Internet.safeUrl(it.s("url"))
            show("Открыть ${url.host}",url.toString(),Intent(Intent.ACTION_VIEW,Uri.parse(url.toString())).addCategory(Intent.CATEGORY_BROWSABLE))
        },
        Tool("open_map","Показать на карте",Group.ACTION,"Предложить поиск места в приложении карт через уведомление.",
            listOf(Arg("place","Название или адрес")),true){
            val q=it.s("place")
            show("Найти на карте",q,Intent(Intent.ACTION_VIEW,Uri.parse("geo:0,0?q="+Uri.encode(q))))
        },
        Tool("calendar_draft","Событие календаря",Group.ACTION,"Уведомление откроет черновик события на час. Сохранение вручную.",
            listOf(Arg("title","Название"),Arg("start","Дата и время на телефоне, ГГГГ-ММ-ДДTчч:мм")),true){
            val start=try{LocalDateTime.parse(it.s("start")).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()}
                catch(_:Exception){throw UserError("Введите дату и время, например 2027-01-21T16:30")}
            val intent=Intent(Intent.ACTION_INSERT,CalendarContract.Events.CONTENT_URI).putExtra(CalendarContract.Events.TITLE,it.s("title"))
                .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME,start).putExtra(CalendarContract.EXTRA_EVENT_END_TIME,start+3600000L)
            show("Черновик события",it.s("title")+" · "+it.s("start"),intent)
        },
        Tool("vibrate","Вибрация",Group.ACTION,"Короткий сигнал на телефоне.",write=true){
            val v=c.getSystemService(Vibrator::class.java)
            if(!v.hasVibrator())throw UserError("Нет вибромотора")
            allow()
            v.vibrate(VibrationEffect.createOneShot(350,VibrationEffect.DEFAULT_AMPLITUDE))
            "Сигнал отправлен"
        }
    )
}
