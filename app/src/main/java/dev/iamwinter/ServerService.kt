package dev.iamwinter
import dev.wintr.suite.R

import android.app.*
import android.content.*
import android.os.*
import androidx.compose.runtime.*
import java.net.*
import java.util.concurrent.Executors

class WinterApp:Application(){
    override fun onCreate(){
        super.onCreate()
        Hub.setup(this)
        registerActivityLifecycleCallbacks(dev.wintr.suite.WintrDock())
    }
}

object Hub {
    lateinit var tools:List<Tool>
    lateinit var book:Notebook
    private lateinit var prefs:SharedPreferences
    var enabled by mutableStateOf(emptySet<String>())
        private set
    var localKey by mutableStateOf("")
        private set
    var lanKey by mutableStateOf("")
    var wifi by mutableStateOf<String?>(null)
    var running by mutableStateOf(false)
    var error by mutableStateOf("")
    var busy by mutableStateOf(false)
    var since by mutableLongStateOf(0L)
    var events by mutableStateOf(emptyList<Event>())
    var calls by mutableIntStateOf(0)
    private val main=Handler(Looper.getMainLooper())
    val protocol=Protocol({tools.filter{it.id in enabled}}){ event ->
        main.post {
            calls++
            events=(listOf(event)+events).take(100)
        }
    }

    fun setup(c:Context){
        prefs=c.getSharedPreferences("iamwinter",Context.MODE_PRIVATE)
        book=Notebook(prefs)
        tools=Internet.tools()+phoneTools(c)+utilityTools()+book.tools()+Actions(c).tools()
        val defaults=tools.filter{it.group!=Group.ACTION && it.group!=Group.NOTES}.map{it.id}.toSet()
        enabled=prefs.getStringSet("enabled",defaults)?.toSet()?:defaults
        localKey=prefs.getString("token",null)?:freshKey().also{prefs.edit().putString("token",it).apply()}
    }
    fun setAllowed(ids:Set<String>,value:Boolean){
        enabled=if(value)enabled+ids else enabled-ids
        prefs.edit().putStringSet("enabled",enabled).apply()
    }
    fun resetKey(){
        check(!running && !busy)
        localKey=freshKey()
        prefs.edit().putString("token",localKey).apply()
    }
    fun start(c:Context,lan:String?){
        if(busy || running)return
        busy=true
        error=""
        try {
            c.startForegroundService(Intent(c,ServerService::class.java).putExtra("wifi",lan))
        }catch(_:Exception){error="Не удалось запустить службу. Откройте приложение и повторите.";busy=false}
    }
    fun stop(c:Context){
        c.stopService(Intent(c,ServerService::class.java))
    }
    fun clearHistory(){events=emptyList();calls=0}
}

class ServerService:Service() {
    private val main=Handler(Looper.getMainLooper())
    private var server:Transport?=null
    private val worker=Executors.newSingleThreadExecutor()
    @Volatile private var gone=false
    override fun onBind(intent:Intent?)=null
    private fun notification(lan:String?):Notification{
        val mgr=getSystemService(NotificationManager::class.java)
        mgr.createNotificationChannel(NotificationChannel("listener","Сервер MCP",NotificationManager.IMPORTANCE_LOW))
        val open=PendingIntent.getActivity(this,1,Intent(this,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE)
        val stop=PendingIntent.getService(this,2,Intent(this,ServerService::class.java).setAction("STOP"),PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this,"listener").setContentTitle("iamwinter · MCP работает")
            .setContentText(if(lan==null)"Только на этом телефоне" else "Телефон и домашний Wi-Fi")
            .setSmallIcon(R.drawable.ic_stat).setOngoing(true).setContentIntent(open)
            .addAction(Notification.Action.Builder(null,"Остановить",stop).build()).build()
    }
    private val monitor=object:Runnable {
        override fun run(){
            val ip=Hub.wifi?:return
            if(runCatching{wifiAddress()}.getOrNull()!=ip){
                Hub.error="Сеть Wi-Fi изменилась. Сервер остановлен."
                stopSelf()
            }else main.postDelayed(this,3000)
        }
    }
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{
        if(intent?.action=="STOP" || intent==null){stopSelf();return START_NOT_STICKY}
        if(server!=null)return START_NOT_STICKY
        val lan=intent.getStringExtra("wifi")
        try{ startForeground(23,notification(lan)) }catch(_:Exception){
            Hub.error="Android не разрешил запуск службы"
            stopSelf()
            return START_NOT_STICKY
        }
        val s=Transport(Hub.protocol)
        server=s
        val localKey=Hub.localKey
        worker.execute{
            try{
                s.listen(LOCAL,localKey)
                val remoteKey=if(lan!=null){
                    if(lan!=wifiAddress())throw UserError("Подключитесь к домашней сети Wi-Fi без изоляции устройств.")
                    freshKey().also{s.listen(lan,it)}
                }else ""
                main.post{
                    if(gone){s.close();return@post}
                    Hub.lanKey=remoteKey
                    Hub.wifi=lan
                    Hub.since=SystemClock.elapsedRealtime()
                    Hub.running=true
                    Hub.busy=false
                    if(lan!=null)main.post(monitor)
                }
            }catch(e:Exception){
                s.close()
                main.post{
                    if(!gone) {
                        Hub.error=when(e){
                            is UserError ->e.message.orEmpty()
                            is BindException ->"Адрес или порт $PORT недоступен. Остановите другой сервер и попробуйте снова."
                            else->"Android не разрешил открыть адрес. Проверьте сеть и разрешения."
                        }
                        stopSelf()
                    }
                }
            }
        }
        return START_NOT_STICKY
    }
    override fun onDestroy(){
        gone=true
        main.removeCallbacks(monitor)
        server?.close()
        worker.shutdownNow()
        Internet.stop()
        getSystemService(NotificationManager::class.java).cancel(35)
        Hub.running=false
        Hub.wifi=null
        Hub.lanKey=""
        Hub.busy=false
        super.onDestroy()
    }
}
