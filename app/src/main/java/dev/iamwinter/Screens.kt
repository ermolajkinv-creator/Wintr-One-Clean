package dev.iamwinter
import dev.wintr.suite.R

import android.os.SystemClock
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

private val tester=OkHttpClient.Builder().proxy(java.net.Proxy.NO_PROXY).readTimeout(35,TimeUnit.SECONDS)
    .followRedirects(false).retryOnConnectionFailure(false).build()

/** The built-in tester is a real MCP client using the same loopback URL and token. */
fun testTool(id:String,data:JSONObject):String {
    val endpoint="http://$LOCAL:$PORT/mcp"
    fun send(method:String,n:Int?,params:JSONObject):JSONObject {
        val message=obj("jsonrpc" to "2.0","method" to method,"params" to params)
        if(n!=null)message.put("id",n)
        val r=Request.Builder().url(endpoint).header("Authorization","Bearer ${Hub.localKey}")
            .header("Accept","application/json, text/event-stream").header("MCP-Protocol-Version",versions[0])
            .post(message.toString().toRequestBody("application/json".toMediaType())).build()
        return tester.newCall(r).execute().use{
            if(!it.isSuccessful)throw UserError("HTTP ${it.code}")
            if(n==null)return@use obj()
            val reply=JSONObject(it.body!!.string())
            reply.optJSONObject("error")?.let{e->throw UserError(e.s("message"))}
            reply.getJSONObject("result")
        }
    }
    send("initialize",1,obj("clientInfo" to obj("name" to "iamwinter-test","version" to VERSION),
        "capabilities" to obj(),"protocolVersion" to versions.first()))
    send("notifications/initialized",null,obj())
    return send("tools/call",2,obj("name" to id,"arguments" to data))
        .getJSONArray("content").getJSONObject(0).getString("text")
}

@Composable fun ToolsScreen(){
    var query by remember{mutableStateOf("")}
    var detail by remember{mutableStateOf<Tool?>(null)}
    val filtered=Hub.tools.filter{it.title.contains(query.trim(),true)||it.id.contains(query.trim(),true)}
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(16.dp,6.dp,16.dp,24.dp)){
        item {
            Title("Функции MCP")
            Gap(6);Body("Клиенту доступны только включённые функции. Нажмите на название, чтобы проверить вызов.")
            Gap(12)
            OutlinedTextField(query,{query=it},Modifier.fillMaxWidth(),placeholder={Text("Поиск по названию")},singleLine=true,
                shape=Soft,leadingIcon={Glyph("search",Muted)},trailingIcon={if(query.isNotEmpty())IconKey("close","Сбросить"){query=""}})
        }
        if(filtered.isEmpty())item {Gap(16);Body("Ничего не найдено")}
        Group.entries.forEach{ group->
            val items=filtered.filter{it.group==group}
            if(items.isNotEmpty()){
                val ids=items.map{it.id}.toSet()
                val all=Hub.enabled.containsAll(ids)
                item {
                    Gap(16)
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Glyph(group.icon,Mint,19);Gap(9);Text(group.title,color=Light,fontWeight=FontWeight.Bold,fontSize=17.sp)
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick={Hub.setAllowed(ids,!all)}){Text(if(all)"Выключить все" else "Включить все",fontSize=13.sp)}
                    }
                    val info=when(group){
                        Group.WEB->"Запросы получают внешние сайты и поисковики."
                        Group.NOTES->"Разрешает доступ к записям внутри iamwinter."
                        Group.ACTION->"Уведомления и вибрацию сможет вызывать подключённый клиент."
                        else->""
                    }
                    if(info.isNotBlank()){ Body(info);Gap(10) }
                }
                items(items,key={it.id}) {t->
                    Row(Modifier.fillMaxWidth().padding(bottom=4.dp).clip(Soft).background(CardBg).clickable{detail=t}.padding(start=15.dp,end=12.dp,top=10.dp,bottom=10.dp),
                        verticalAlignment=Alignment.CenterVertically){
                        Column(Modifier.weight(1f)){
                            Text(t.title,color=Light,fontSize=16.sp,fontWeight=FontWeight.Medium)
                            Text(t.id,color=Muted,fontSize=13.sp)
                        }
                        Switch(t.id in Hub.enabled,{Hub.setAllowed(setOf(t.id),it)})
                    }
                }
            }
        }
    }
    detail?.let{ToolDialog(it){detail=null}}
}

@Composable fun ToolDialog(t:Tool,close:()->Unit){
    var result by remember{mutableStateOf("")}
    val args=remember {mutableStateMapOf<String,String>()}
    val scope=rememberCoroutineScope()
    var loading by remember{mutableStateOf(false)}
    val allowed=t.id in Hub.enabled
    AlertDialog(onDismissRequest=close,title={Title(t.title)},text={
        Column(Modifier.verticalScroll(rememberScrollState())){
            Body(t.description)
            t.args.forEach{a->
                Gap(12)
                OutlinedTextField(args[a.key].orEmpty(),{args[a.key]=it.take(a.limit)}, Modifier.fillMaxWidth(),
                    shape=Soft,label={Text(a.key+if(a.required)"" else " · необязательно")},supportingText={Text(a.hint)},maxLines=4)
            }
            Gap()
            if(!allowed)Body("Сначала включите эту функцию.",color=Peach)
            else if(!Hub.running)Body("Запустите сервер на главном экране.",color=Peach)
            if(result.isNotEmpty()){
                Gap()
                SelectionContainer{Body(result,color=Light)}
            }
        }
    },confirmButton={
        TextButton(onClick={
            loading=true;result=""
            val data=JSONObject().apply{args.forEach{(key,value)->if(value.isNotBlank())put(key,value)}}
            scope.launch {
                result=withContext(Dispatchers.IO){
                    try{testTool(t.id,data)}catch(e:UserError){e.message.orEmpty()}catch(_:Exception){"Сервер недоступен. Проверьте подключение."}
                }
                loading=false
            }
        },enabled=allowed && Hub.running && !loading && t.args.none{it.required&&args[it.key].isNullOrBlank()}){
            Text(if(loading)"Выполняется…" else "Выполнить")
        }
    },dismissButton={TextButton(onClick=close){Text("Закрыть")}})
}
@Composable fun BookScreen(){
    var writing by remember { mutableStateOf(false) }
    var removing by remember{mutableStateOf<Memo?>(null)}
    val book=Hub.book
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(16.dp,6.dp,16.dp,24.dp)){
        item {
            Title("Блокнот")
            Gap(7);Body("Общие записи телефона и MCP. Доступ клиента настраивается в разделе «Функции».")
            Gap(14);MainButton("Добавить запись","plus"){writing=true};Gap(16)
        }
        if(book.items.isEmpty())item{Panel{Glyph("note",Mint,28);Gap();Title("Здесь пока пусто");Gap(6);Body("Сохраните идею или добавьте задачу. Записи останутся в приложении после остановки сервера.")}}
        items(book.items,key={it.id}){m->
            Row(Modifier.fillMaxWidth().padding(bottom=7.dp).clip(Soft).background(CardBg).padding(vertical=9.dp,horizontal=6.dp),verticalAlignment=Alignment.CenterVertically){
                if(m.task)Checkbox(m.done,{book.mark(m.id,it)}) else Gap(10)
                SelectionContainer(Modifier.weight(1f)){Body(m.text,color=if(m.done)Muted else Light)}
                IconKey("trash","Удалить запись"){removing=m}
            }
        }
    }
    if(writing){
        var s by remember{mutableStateOf("")}
        var task by remember{mutableStateOf(false)}
        AlertDialog(onDismissRequest={writing=false},title={Title("Новая запись")},text={Column{
            OutlinedTextField(s,{s=it.take(2000)},Modifier.fillMaxWidth(),shape=Soft,placeholder={Text("Что запомнить?")},minLines=3,maxLines=8)
            Row(verticalAlignment=Alignment.CenterVertically){Checkbox(task,{task=it});Text("Это задача")}
            if(book.items.size>=200)Body("Блокнот заполнен. Удалите ненужные записи.",color=Peach)
        }},confirmButton={TextButton(onClick={book.add(s,task);writing=false},enabled=s.isNotBlank()&&book.items.size<200){Text("Сохранить")}},
            dismissButton={TextButton(onClick={writing=false}){Text("Отмена")}})
    }
    removing?.let{m->
        AlertDialog(onDismissRequest={removing=null},title={Title("Удалить запись?")},text={Body(m.text.take(120))},
            confirmButton={TextButton(onClick={book.remove(m.id);removing=null}){Text("Удалить",color=Peach)}},
            dismissButton={TextButton(onClick={removing=null}){Text("Отмена")}})
    }
}

@Composable fun LogScreen(){
    val entries=Hub.events
    val time=remember{DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault())}
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(16.dp,4.dp,16.dp,24.dp)){
        item {
            Row(verticalAlignment=Alignment.CenterVertically){
                Title("Журнал вызовов");Spacer(Modifier.weight(1f))
                TextButton(onClick={Hub.clearHistory()},enabled=entries.isNotEmpty()){Text("Очистить")}
            }
            Body("Последние 100 вызовов в памяти. Тексты запросов, ответы и токены сюда не попадают.")
            Gap(18)
            if(entries.isEmpty())Panel{Glyph("pulse",Mint,28);Gap();Title("Пока нет вызовов");Gap(6);Body("Выполните функцию через MCP-клиент или протестируйте её на вкладке «Функции».")}
        }
        items(entries){e->
            Row(Modifier.fillMaxWidth().padding(bottom=5.dp).clip(Soft).background(CardBg).padding(15.dp),verticalAlignment=Alignment.CenterVertically){
                Dot(if(e.ok)Mint else Peach);Gap()
                Column(Modifier.weight(1f)){Text(e.name,color=Light);Body(if(e.ok)"Выполнено" else "Ошибка",color=if(e.ok)Muted else Peach)}
                Column(horizontalAlignment=Alignment.End){Text(time.format(Instant.ofEpochMilli(e.time)),color=Light);Body("${e.elapsed} мс")}
            }
        }
    }
}
