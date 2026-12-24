package dev.iamwinter
import dev.wintr.suite.R

import android.Manifest
import android.content.*
import android.content.pm.PackageManager
import android.os.*
import android.widget.Toast
import androidx.activity.*
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*

class MainActivity:ComponentActivity(){
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        setContent { MaterialTheme(typography = dev.wintr.suite.TerraTypography, colorScheme=Palette){ App() } }
    }
}

fun copy(c:Context,text:String,secret:Boolean=false) {
    val clip=ClipData.newPlainText("iamwinter",text)
    if(secret && Build.VERSION.SDK_INT>=33)clip.description.extras=PersistableBundle().apply {
        putBoolean(ClipDescription.EXTRA_IS_SENSITIVE,true)
    }
    c.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
    if(Build.VERSION.SDK_INT<33)Toast.makeText(c,"Скопировано",Toast.LENGTH_SHORT).show()
}

@Composable fun App() {
    var page by rememberSaveable{mutableIntStateOf(0)}
    var help by remember{mutableStateOf(false)}
    var lan by rememberSaveable{mutableStateOf(Hub.wifi!=null)}
    val tabs=listOf("Сервер" to "server","Функции" to "tools","Блокнот" to "note","Журнал" to "pulse")
    BackHandler(enabled=page!=0){page=0}
    Column(Modifier.fillMaxSize().background(Ink).safeDrawingPadding().imePadding(),horizontalAlignment=Alignment.CenterHorizontally){
        Row(Modifier.widthIn(max=930.dp).fillMaxWidth().padding(start=19.dp,end=7.dp).heightIn(min=61.dp),verticalAlignment=Alignment.CenterVertically){
            Glyph("snow",Mint,29);Gap(9)
            Text("iamwinter",fontSize=22.sp,letterSpacing=(-.65).sp,fontWeight=FontWeight.Bold,color=Light)
            Spacer(Modifier.weight(1f))
            if(page!=0 && Hub.running) {Dot(Mint);Gap(7);Text("MCP",fontSize=13.sp,color=Mint,fontWeight=FontWeight.Bold)}
            IconKey("info","Как подключиться"){help=true}
        }
        Box(Modifier.weight(1f).widthIn(max=930.dp).fillMaxWidth()){
            when(page){
                0->Home(lan,{lan=it},{help=true}){page=it}
                1->ToolsScreen()
                2->BookScreen()
                else->LogScreen()
            }
        }
        HorizontalDivider(color=Line)
        Row(Modifier.widthIn(max=740.dp).fillMaxWidth().padding(vertical=6.dp),horizontalArrangement=Arrangement.SpaceAround) {
            tabs.forEachIndexed{i,(label,icon)->
                val active=i==page
                Column(Modifier.weight(1f).clip(Soft).clickable{page=i}.padding(vertical=5.dp),horizontalAlignment=Alignment.CenterHorizontally){
                    Box(Modifier.clip(CircleShape).background(if(active)Mint.copy(alpha=.13f) else Color.Transparent).padding(horizontal=17.dp,vertical=5.dp)){
                        Glyph(icon,if(active)Mint else Muted,21)
                    }
                    Text(label,fontSize=12.sp,lineHeight=18.sp,color=if(active)Mint else Muted,fontWeight=if(active)FontWeight.Bold else FontWeight.Medium)
                }
            }
        }
    }
    if(help)HelpDialog{help=false}
}

@Composable fun Dot(color:Color){Box(Modifier.size(8.dp).background(color,CircleShape))}

@Composable fun Home(lan:Boolean,mode:(Boolean)->Unit,help:()->Unit,navigate:(Int)->Unit){
    val c=LocalContext.current
    var warning by remember{mutableStateOf(false)}
    var confirm by remember{mutableStateOf(false)}
    val on=Hub.running
    val isWifi=if(on)Hub.wifi!=null else lan
    fun start(){
        val ip=if(isWifi)c.wifiAddress() else null
        if(isWifi && ip==null)Hub.error="Не найден адрес Wi-Fi. Подключитесь к домашней сети или выберите «Телефон»."
        else Hub.start(c,ip)
    }
    val request=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){start()}
    fun launch(){
        if(Build.VERSION.SDK_INT>=33 && c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
            request.launch(Manifest.permission.POST_NOTIFICATIONS)
        else start()
    }
    val hero:@Composable ()->Unit={
        Box(Modifier.fillMaxWidth().clip(Round).border(1.dp,Color(0xFF30455F),Round)){
            PolarSky(on,Modifier.matchParentSize())
            Column(Modifier.padding(19.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Dot(if(on)Mint else Muted);Gap(8)
                    Text("MCP-СЕРВЕР",color=if(on)Mint else Light,fontWeight=FontWeight.Bold,fontSize=11.sp,letterSpacing=1.6.sp)
                }
                Gap(14)
                Text(if(on)"Работает" else if(Hub.busy)"Запуск…" else "Остановлен",color=Light,fontWeight=FontWeight.SemiBold,fontSize=31.sp,letterSpacing=(-.8).sp)
                Text(if(isWifi)"Телефон и Wi-Fi" else "Только этот телефон",color=Color(0xFFC9D8E9),fontSize=14.sp)
                Gap(40)
                MainButton(if(on)"Остановить" else "Запустить сервер","power",!Hub.busy,on){
                    when{on->Hub.stop(c);isWifi->warning=true;else->launch()}
                }
            }
        }
        if(Hub.error.isNotEmpty()){Gap();Body(Hub.error,color=Peach)}
    }

    val stats:@Composable ()->Unit={
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
            for((index,label) in listOf("Функции","Вызовы").withIndex()){
                Column(Modifier.weight(1f).clip(Round).background(CardBg).clickable{navigate(if(index==0)1 else 3)}.padding(16.dp)) {
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Glyph(if(index==0)"tools" else "pulse",if(index==0)Mint else Color(0xFFB8BBFF),17);Gap(8)
                        Text(label,fontSize=14.sp,color=Muted)
                    }
                    Gap(6)
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Text(if(index==0)"${Hub.enabled.size}" else "${Hub.calls}",color=Light,fontSize=26.sp,fontWeight=FontWeight.Bold)
                        if(index==0)Body(" / ${Hub.tools.size}")
                        Spacer(Modifier.weight(1f));Glyph("arrow",Muted,15)
                    }
                }
            }
        }
    }
    val connection:@Composable ()->Unit={
        Panel{
            Row(verticalAlignment=Alignment.CenterVertically){
                Title("Подключение")
                Spacer(Modifier.weight(1f));Text("HTTP",fontSize=11.sp,fontWeight=FontWeight.Bold,color=Muted,letterSpacing=1.sp)
            }
            Gap(14)
            if(!on)Row(Modifier.fillMaxWidth().clip(Soft).background(Ink).padding(4.dp)){
                for((i,option) in listOf("Телефон","Wi-Fi").withIndex()){
                    val selected=isWifi==(i==1)
                    val color=if(selected)Light else Muted
                    Row(Modifier.weight(1f).clip(RoundedCornerShape(11.dp)).background(if(selected)Sea else Ink).clickable(enabled=!Hub.busy){mode(i==1);Hub.error=""}.padding(vertical=10.dp),
                        horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically){
                        Glyph(if(i==0)"phone" else "wifi",color,17);Gap(7)
                        Text(option,color=color,fontSize=14.sp,fontWeight=FontWeight.SemiBold)
                    }
                }
            }
            if(!on && isWifi){
                Gap(12)
                Body("Для компьютера в той же доверенной сети. Адрес и разовый токен Wi-Fi появятся после запуска.")
                Gap(12)
            }else{
                Hub.wifi?.let { ip ->
                    Pairing(ip,Hub.lanKey,"Адрес в Wi-Fi")
                    HorizontalDivider(color=Line)
                }
                Pairing(LOCAL,Hub.localKey,"Адрес на телефоне")
            }
            HorizontalDivider(color=Line)
            Row(Modifier.fillMaxWidth().clip(Soft).clickable{help()}.padding(top=15.dp,bottom=3.dp),verticalAlignment=Alignment.CenterVertically){
                Text("Как подключить клиент",color=Mint,fontWeight=FontWeight.Medium,fontSize=15.sp)
                Spacer(Modifier.weight(1f));Glyph("arrow",Mint,16)
            }
        }
        Gap(8)
        if(!on && !isWifi)TextButton(onClick={confirm=true},enabled=!Hub.busy){Text("Сменить токен телефона",color=Muted)}
        if(on)Body("Чтобы изменить режим сети, остановите сервер.",Modifier.padding(6.dp))
    }
    BoxWithConstraints(Modifier.fillMaxSize()){
        val wide=maxWidth>=680.dp
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal=16.dp,vertical=8.dp)) {
            if(wide)Row(horizontalArrangement=Arrangement.spacedBy(16.dp)){
                Column(Modifier.weight(1f)){hero();Gap(14);stats()}
                Column(Modifier.weight(1f)){connection()}
            } else {
                hero();Gap(13);stats();Gap(13);connection()
            }
            Gap()
        }
    }
    if(warning)AlertDialog(onDismissRequest={warning=false},title={Title("Доступ по Wi-Fi")},text={
        Body("Включайте только в доверенной сети. HTTP передаёт запросы и токен без шифрования. Устройство с токеном получит все включённые функции. Для подключения по USB оставьте режим «Телефон».")
    },confirmButton={TextButton(onClick={warning=false;launch()}){Text("Включить Wi-Fi")}},
        dismissButton={TextButton(onClick={warning=false}){Text("Отмена")}})
    if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Title("Сменить токен?")},text={Body("Предыдущий токен перестанет работать. Обновите его в клиенте.")},
        confirmButton={TextButton(onClick={Hub.resetKey();confirm=false}){Text("Сменить")}},
        dismissButton={TextButton(onClick={confirm=false}){Text("Отмена")}})
}

@Composable fun Pairing(ip:String,key:String,label:String){
    val c=LocalContext.current
    val url="http://$ip:$PORT/mcp"
    fun transfer(value:String,sensitive:Boolean=false){copy(c,value,sensitive)}
    Column(Modifier.fillMaxWidth().padding(vertical=6.dp)){
        Row(Modifier.fillMaxWidth().clip(Soft).clickable{transfer(url)}.padding(vertical=9.dp),verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.weight(1f)){
                Body(label);Gap(4)
                Text(url,color=Light,fontSize=14.sp,fontFamily=FontFamily.Monospace)
            }
            Gap(5);Glyph("copy",Mint,18)
        }
        Row(Modifier.fillMaxWidth().clip(Soft).clickable{transfer(key,true)}.padding(vertical=10.dp),verticalAlignment=Alignment.CenterVertically) {
            Glyph("key",Muted,18);Gap(8)
            Text("Bearer-токен",color=Light,fontSize=15.sp)
            Spacer(Modifier.weight(1f));Text("••••••••",color=Muted,letterSpacing=2.sp);Gap();Glyph("copy",Mint,18)
        }
    }
}

@Composable fun HelpDialog(close:()->Unit) {
    val context=LocalContext.current
    AlertDialog(onDismissRequest=close,title={Title("Подключение к iamwinter")},text={
        Column(Modifier.verticalScroll(rememberScrollState())){
            Body("1. Запустите сервер. Нажмите на адрес и строку токена, чтобы по очереди скопировать их в клиент.")
            Gap();Body("2. В LocalMind откройте «Инструменты» → MCP. Укажите адрес телефона и вставьте токен без слова Bearer.")
            Gap();Body("3. Выберите подключение. Попробуйте battery или web_search. Здесь, в разделе «Функции», тоже можно запустить проверку.")
            Gap();Body("Другие клиенты",color=Mint);Gap(6)
            Body("Выберите Streamable HTTP. Если у клиента есть только поля заголовков, укажите Authorization со значением Bearer и через пробел токен.")
            Gap();Body("Для компьютера включите режим Wi-Fi в доверенной сети и используйте отдельную пару адреса и токена. Токен Wi-Fi меняется при каждом запуске.")
            Gap();Body("Через USB с отладкой ADB оставьте режим «Телефон» и выполните на компьютере команду ниже. Затем используйте локальный адрес телефона.")
            TextButton(onClick={copy(context,"adb forward tcp:$PORT tcp:$PORT")}){Text("adb forward tcp:$PORT tcp:$PORT",fontFamily=FontFamily.Monospace,fontSize=13.sp)}
            Body("Не передавайте токены в чат с ИИ. Поиск отправляет запрос внешним сайтам. После закрытия окна сервер продолжит работу до остановки или выгрузки Android.")
            Gap();Body("iamwinter  $VERSION")
        }
    },confirmButton={TextButton(onClick=close){Text("Понятно")}})
}
