package com.phonesimulator.game
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.widget.*
import kotlin.random.Random
class MainActivity : Activity() {
 private val phones=listOf("Nokia 3310","Redmi Note","Google Pixel","Samsung Galaxy S","iPhone Pro","Samsung Z Fold 8 Ultra")
 private val prices=listOf(50,150,500,1200,2500,25000)
 private val prefs by lazy { getSharedPreferences("phoneclassic",MODE_PRIVATE) }
 private var coins=1000
 private var owned=mutableListOf<Int>()
 private lateinit var root:LinearLayout
 private val fromSudo by lazy { intent.getBooleanExtra("sudo.desk",false) }
 private var unboxed=false
 private fun markUnboxed(){
    unboxed=true
    setResult(RESULT_OK,Intent().putExtra("sudo.outcome","unboxed"))
 }
 override fun onSaveInstanceState(outState:Bundle){
    if(fromSudo)outState.putBoolean("unboxed",unboxed)
    super.onSaveInstanceState(outState)
 }
 override fun onCreate(savedInstanceState:Bundle?) {
    super.onCreate(savedInstanceState)
    if(fromSudo && savedInstanceState?.getBoolean("unboxed")==true)markUnboxed()
    coins=prefs.getInt("coins",1000); owned=prefs.getString("owned","")!!.split(",").mapNotNull{it.toIntOrNull()}.filter{it in phones.indices}.toMutableList(); home() }
 private fun save(){prefs.edit().putInt("coins",coins).putString("owned",owned.joinToString(",")).apply()}
 private fun label(s:String,size:Float=20f){root.addView(TextView(this).apply{text=s;textSize=size;setTextColor(Color.WHITE);gravity=Gravity.CENTER;setPadding(12,20,12,20)})}
 private fun screen(s:String){val sc=ScrollView(this).apply{setBackgroundColor(Color.rgb(15,12,34))};root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(24,32,24,48)};sc.addView(root);setContentView(sc);label("📱 PHONE CASE SIMULATOR",25f);label(s,27f);label("🪙 $coins монет")}
 private fun button(s:String,action:()->Unit){root.addView(Button(this).apply{text=s;isAllCaps=false;textSize=17f;minHeight=(54*resources.displayMetrics.density).toInt();setOnClickListener{action()}},LinearLayout.LayoutParams(-1,-2))}
 private fun returnToStory(){
    if(!fromSudo)return
    root.addView(Button(this,null,android.R.attr.borderlessButtonStyle).apply{
        text="←  Вернуться в SUDO"
        isAllCaps=false
        textSize=16f
        setTextColor(Color.rgb(203,193,248))
        setOnClickListener{finish()}
    },LinearLayout.LayoutParams(-1,-2))
 }
 private fun home(){screen("Открывай кейсы!");returnToStory();label("Собери все телефоны! Z Fold 8 Ultra — шанс 0,1%");button("🎁 Открыть кейс — 100 монет"){openCase()};button("Сразу 5 кейсов · 500 монет"){openCase(5)};label("Собрано "+owned.distinct().size+" из "+phones.size,16f);button("📦 Коллекция"){collection()};button("Обмен повторов"){exchange()};button("Статистика"){stats()};button("🛒 Магазин"){shop()}}
 private var drawing=false
 private fun exchange(){
    screen("Обмен повторов")
    label("Четыре одинаковых повтора можно обменять на модель выше. Один телефон остаётся у тебя.",16f)
    for (i in 0 until phones.lastIndex) {
        val n=owned.count{it==i}
        val extra=maxOf(0,n-1)
        label(phones[i]+"   →   "+phones[i+1],18f)
        if(extra<4){label("Повторы   $extra / 4",15f);continue}
        button("Обменять 4 из $extra повторов"){
            if(drawing)return@button
            android.app.AlertDialog.Builder(this).setTitle("Получить "+phones[i+1]+"?")
                .setMessage("После обмена останется "+phones[i]+" × "+(n-4)+". Монеты не тратятся.")
                .setNegativeButton("Отмена",null)
                .setPositiveButton("Обменять"){_,_->
                    if(!drawing && owned.count{it==i}>=5) {
                        repeat(4){owned.remove(i)}
                        owned.add(i+1)
                        save()
                        exchange()
                        Toast.makeText(this,"Получено · "+phones[i+1],Toast.LENGTH_SHORT).show()
                    }
                }.show()
        }
    }
    button("Главная"){home()}
 }
 private fun openCase(n:Int=1){
    if(drawing)return
    if(coins<100*n){Toast.makeText(this,"Недостаточно монет",Toast.LENGTH_SHORT).show();return}
    drawing=true
    Thread{
        val picks=runCatching{dev.wintr.suite.Desk.transform(this,"cases",n.toString()).split(",").map{it.toInt()}}.getOrDefault(emptyList())
        runOnUiThread{
            drawing=false
            if(isDestroyed||isFinishing)return@runOnUiThread
            if(picks.size!=n||picks.any{it !in phones.indices}||coins<100*n){Toast.makeText(this,"Кейс не открыт. Монеты сохранены.",Toast.LENGTH_LONG).show();return@runOnUiThread}
            coins-=100*n;owned.addAll(picks);save()
            prefs.edit().putLong("opened",prefs.getLong("opened",0L)+n).apply()
            screen(if(n==1)"Кейс открыт!" else "Открыто кейсов · "+n)
            if(fromSudo && !unboxed){
                markUnboxed()
                label("Под телефоном лежит библиотечный карандаш. На грани почерком Мио выведено «Твой ход».",17f)
            }
            for(i in picks){label(phones[i],22f);if(i==5)label("УЛЬТРАЛЕГЕНДАРНЫЙ!",16f)}
            button("Открыть ещё · "+100*n){openCase(n)};button("Главная"){home()};returnToStory()
        }
    }.start()
 }
 private fun stats(){
    screen("Статистика")
    label("Открыто кейсов с версии 1.2 · "+prefs.getLong("opened",0L))
    label("Стоимость коллекции · "+owned.sumOf{prices[it].toLong()}+" монет")
    label("Повторов · "+(owned.size-owned.distinct().size))
    val missing=phones.filterIndexed{i,_->i !in owned}
    label(if(missing.isEmpty())"Коллекция собрана!" else "Осталось найти\n"+missing.joinToString("\n"),17f)
    button("Главная"){home()}
 }
 private fun sellDuplicates(){
    val keep=owned.distinct()
    val count=owned.size-keep.size
    val earned=owned.sumOf{prices[it].toLong()}-keep.sumOf{prices[it].toLong()}
    if(count==0||drawing||earned+coins>Int.MAX_VALUE)return
    android.app.AlertDialog.Builder(this).setTitle("Продать повторы?")
        .setMessage("Телефонов на продажу · $count\nЗа них ты получишь $earned монет. Останется по одному телефону каждой модели.")
        .setNegativeButton("Отмена",null).setPositiveButton("Продать"){_,_->
            owned=keep.toMutableList();coins+=earned.toInt();save();collection()
        }.show()
 }
 private fun collection(){screen("Моя коллекция");if(owned.size>owned.distinct().size)button("Продать все повторы"){sellDuplicates()};if(owned.isEmpty())label("Пока пусто");owned.groupingBy{it}.eachCount().toSortedMap().forEach{(i,n)->label(phones[i]+" × "+n);button("Продать за "+prices[i]){
    fun sell(){if(!drawing&&coins<=Int.MAX_VALUE-prices[i]&&owned.remove(i)){coins+=prices[i];save();collection()}}
    if(n==1) android.app.AlertDialog.Builder(this).setTitle("Продать последний "+phones[i]+"?")
        .setNegativeButton("Отмена",null).setPositiveButton("Продать"){_,_->sell()}.show()
    else sell()
 }};button("Назад"){home()}}
 private fun shop(){screen("Магазин");label("Бонус: 500 монет");button("Получить бонус"){coins+=500;save();home()};button("Назад"){home()}}
}
