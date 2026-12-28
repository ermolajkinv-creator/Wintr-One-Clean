@file:Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
package games.afterbell.before

import android.app.Activity
import android.app.AlertDialog
import android.content.res.Configuration
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.util.TypedValue
import android.view.*
import android.widget.*
import games.afterbell.cross.Crossroads
import games.afterbell.sudo.Audio
import games.afterbell.sudo.Wordmark
import kotlin.math.*

class BeforeActivity : Activity() {
    private val saved by lazy { getSharedPreferences("sudo.before", MODE_PRIVATE) }
    private val story by lazy { BeforeStory { name ->
        assets.open("before/$name.txt").bufferedReader().use { it.readText() }
    } }
    private val art by lazy { SummerArt(this) }
    private val font by lazy { Typeface.createFromAsset(assets,"sudo/art/FiraSans-Regular.ttf") }
    private val bold by lazy { Typeface.createFromAsset(assets,"sudo/art/FiraSans-Bold.ttf") }
    private lateinit var screen:FrameLayout
    private lateinit var body:FrameLayout
    private lateinit var backdrop:Backdrop
    private lateinit var audio:Audio
    private var moment = Moment()
    private var page = "menu"
    private var source = "menu"
    private var albumTab = 0
    private var sequence = ""
    private var feedback = ""
    private var active = false
    private var fullText: (() -> Unit)? = null
    private var stopTyping: (() -> Unit)? = null
    private val density get() = resources.displayMetrics.density
    private fun px(v:Int) = (v*density).roundToInt()
    private val w get() = (body.width/density).roundToInt()
    private val h get() = (body.height/density).roundToInt()
    private val tall get() = w<h*1.26
    private val compact get() = h<450
    private val pad get() = (w/23).coerceIn(12,48)
    private val sound get() = saved.getBoolean("sound",true)
    private val slow get() = saved.getBoolean("type",true)
    private val calm get() = saved.getBoolean("calm",false)
    private val collected get() = saved.getStringSet("seen",emptySet()).orEmpty()
    private val hasSave get() = saved.contains("moment")
    private val current get() = story[moment]
    private val fullscreen = FrameLayout.LayoutParams(-1,-1)
    private val sharp = 0xff233450.toInt()
    private val night = 0xf410192e.toInt()

    private fun immersive(){
        if(Build.VERSION.SDK_INT>=30) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.apply {
                systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsets.Type.systemBars())
            }
        } else window.decorView.systemUiVisibility=5894
    }
    override fun onCreate(state:Bundle?) {
        super.onCreate(state)
        screen=FrameLayout(this)
        backdrop=Backdrop(this,art)
        body=FrameLayout(this)
        screen.addView(backdrop,FrameLayout.LayoutParams(-1,-1))
        screen.addView(body,fullscreen)
        val restored=story.restore(saved.getString("moment",null))
        if(restored!=null) moment=restored else saved.edit().remove("moment").apply()
        if(state!=null) {
            page=state.getString("page","menu")
            source=state.getString("source","menu")
            sequence=state.getString("sequence","")
            albumTab=state.getInt("tab")
        }
        audio=Audio(this)
        screen.setOnApplyWindowInsetsListener { _, ins ->
            if(Build.VERSION.SDK_INT>=28){
                val cut=ins.displayCutout
                val l=cut?.safeInsetLeft ?: 0
                val r=cut?.safeInsetRight ?: 0
                val t=cut?.safeInsetTop ?: 0
                val b=cut?.safeInsetBottom ?: 0
                if(fullscreen.leftMargin!=l || fullscreen.rightMargin!=r || fullscreen.topMargin!=t || fullscreen.bottomMargin!=b){
                    fullscreen.setMargins(l,t,r,b)
                    body.layoutParams=fullscreen
                }
                backdrop.inset=t.toFloat()
            }
            ins
        }
        body.addOnLayoutChangeListener { _,l,t,r,b,ol,ot,orr,ob ->
            if (r-l!=orr-ol || b-t!=ob-ot) body.post { render() }
        }
        setContentView(screen)
        immersive()
    }
    override fun onSaveInstanceState(out:Bundle){
        out.putString("page",page)
        out.putString("source",source)
        out.putInt("tab",albumTab)
        out.putString("sequence",sequence)
        super.onSaveInstanceState(out)
    }
    override fun onConfigurationChanged(config:Configuration){
        super.onConfigurationChanged(config)
        body.post { render() }
    }
    override fun onResume(){
        super.onResume()
        active=true
        immersive()
        syncAudio()
    }
    override fun onPause(){
        active=false
        audio.stop()
        super.onPause()
    }
    override fun onDestroy(){
        stopTyping?.invoke()
        audio.release()
        super.onDestroy()
    }
    override fun onKeyDown(code:Int,event:KeyEvent):Boolean{
        if(page=="play" && code in listOf(KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_ENTER) && currentFocus==null) {
            if(event.repeatCount==0) next()
            return true
        }
        return super.onKeyDown(code,event)
    }
    override fun onBackPressed(){
        when(page) {
            "menu" -> finish()
            "play" -> show("pause")
            "pause","log" -> show("play")
            "album","options" -> show(source)
            else -> show("menu")
        }
    }

    private fun syncAudio(){
        if (!active) return
        audio.enabled=sound
        audio.calm=calm
        val room=backdrop.room
        audio.room(when(room) {
            "rain" -> "class"
            "yard","shop","shore","hill","cover" -> "sunset"
            else -> room
        })
    }
    private fun box(fill:Int,r:Int=12,line:Int=0)=GradientDrawable().apply {
        setColor(fill)
        cornerRadius=px(r).toFloat()
        if(line!=0)setStroke(px(1),line)
    }
    private fun txt(s:String,sp:Int=16,col:Int=paper,strong:Boolean=false,mono:Boolean=false)=TextView(this).apply {
        text=s
        setTextColor(col)
        typeface=if(mono)Typeface.MONOSPACE else if(strong)bold else font
        setTextSize(TypedValue.COMPLEX_UNIT_DIP,sp.toFloat())
        includeFontPadding=false
        gravity=Gravity.CENTER_VERTICAL
    }
    private fun label(s:String,color:Int=apricot)=txt(s,if(compact)11 else 12,color,mono=true).apply {
        letterSpacing=.06f
    }
    private fun col()=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
    private fun row()=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL}
    private fun LinearLayout.put(v:View, gap:Int=0, wide:Boolean=true) {
        addView(v,LinearLayout.LayoutParams(if(wide)-1 else -2,-2).apply{topMargin=px(gap)})
    }
    private fun LinearLayout.flex(v:View,gap:Int=0) {
        addView(v,LinearLayout.LayoutParams(0,-2,1f).apply{leftMargin=px(gap)})
    }
    private fun button(title:String,fill:Int=sharp,color:Int=paper,small:Boolean=false,click:()->Unit) =
        txt(title,if(small)14 else if(compact)16 else 17,color,true).apply {
            val normal=box(fill,10,if(fill==apricot || fill==sharp)0 else 0x36ffffff)
            background=android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x33ffffff),normal,null)
            gravity=Gravity.CENTER
            minHeight=px(if(small || compact)42 else 50)
            setPadding(px(if(small)11 else 14),px(9),px(if(small)11 else 14),px(9))
            isFocusable=true
            setOnClickListener { click() }
        }
    private fun mini(s:String,fn:()->Unit) = button(s,0xda121e34.toInt(),paper,true,fn)
    private fun container(v:View):ScrollView = ScrollView(this).apply {
        overScrollMode=View.OVER_SCROLL_IF_CONTENT_SCROLLS
        isVerticalScrollBarEnabled=false
        addView(v, ViewGroup.LayoutParams(-1,-2))
    }
    private fun place(view:View, width:Int, height:Int, gravity:Int, x:Int=0, y:Int=0) {
        body.addView(view,FrameLayout.LayoutParams(if(width<0)width else px(width),if(height<0)height else px(height),gravity).apply {
            leftMargin=px(x);topMargin=px(y)
        })
    }
    private fun show(p:String){
        if(p=="album" || p=="options")source=page
        page=p
        render()
    }
    private fun render(fresh:Boolean=false) {
        if(w<160 || h<110 || isDestroyed)return
        stopTyping?.invoke()
        fullText=null
        stopTyping=null
        body.removeAllViews()
        body.setBackgroundColor(Color.TRANSPARENT)
        backdrop.menu = page=="menu" || !hasSave
        backdrop.vertical = tall
        backdrop.safety = calm
        backdrop.day = current.day
        backdrop.room = if(backdrop.menu)"cover" else current.place
        backdrop.actor=""
        backdrop.bottom=0f
        backdrop.setOnClickListener(null)
        backdrop.isClickable=false
        when(page){
            "menu" -> menu()
            "play" -> play(fresh)
            "album" -> album()
            "log" -> transcript()
            "end" -> end()
            else -> options()
        }
        backdrop.invalidate()
        syncAudio()
    }
    private fun menu() {
        val width=if(tall)min(w-2*pad,410) else (w*.335).roundToInt().coerceIn(208,365).coerceAtMost(w-pad*2)
        val stack=col()
        val logoW=min(width,if(compact)236 else 334)
        stack.gravity=if(tall)Gravity.CENTER_HORIZONTAL else Gravity.START
        stack.put(label("04 АВГ   /   16:10").apply{if(tall)gravity=Gravity.CENTER},wide=false)
        stack.addView(Wordmark(this,"BEFORE"), LinearLayout.LayoutParams(px(logoW),px(logoW*108/342)).apply {
            topMargin=px(if(compact)9 else 15)
        })
        val space=if(compact)14 else 26
        val resume=if(story.finish(moment))"Последний кадр" else "Продолжить  ·  "+dates[current.day-1]+" авг"
        stack.put(button(if(hasSave)resume else "Новая игра",apricot,ink){
            if(hasSave)show("play") else enter(Moment())
        },space)
        val tools=row()
        tools.flex(button("Альбом   "+collected.size+"/"+story.endings.size,0xea172540.toInt(),paper,true) {
            albumTab=0;show("album")
        })
        tools.flex(button("Настройки",0xea172540.toInt(),paper,true){show("options")},8)
        stack.put(tools,9)
        if(hasSave)stack.put(button("Новая игра",0xd9112039.toInt(),paper,true){confirm(Moment())},8)
        val margin=if(tall) max(10,min(h-290,(min(h*.72,w*.96)*.82).toInt())) else 10
        val available=max(88,h-margin-10)
        stack.measure(View.MeasureSpec.makeMeasureSpec(px(width),View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED)
        val height=min(available,ceil(stack.measuredHeight/density).toInt()+3)
        val y=if(tall) margin+max(0,(available-height)/3) else max(10,(h-height)/2)
        place(container(stack),width,height,Gravity.TOP or Gravity.LEFT,if(tall)(w-width)/2 else pad,y)
    }
    private fun enter(next:Moment) {
        moment=next
        sequence=""; feedback=""
        val ed=saved.edit().putString("moment",moment.pack())
        if(story.finish(moment))ed.putStringSet("seen",collected + moment.here)
        ed.apply()
        page="play"
        render(true)
    }
    private fun next(input:String="") {
        if(page!="play")return
        if(fullText!=null){fullText?.invoke();return}
        if(story.finish(moment)){show("end");return}
        val m=story.advance(moment,input)
        if(m!=moment)enter(m)
    }
    private fun confirm(target:Moment) {
        AlertDialog.Builder(this).setTitle(if(target==Moment())"Начать заново?" else "Вернуться к началу дня?")
            .setMessage("Текущее прохождение будет заменено. Открытые финалы останутся в альбоме.")
            .setPositiveButton("Начать"){_,_->enter(target)}.setNegativeButton("Отмена",null).show()
    }

    private fun typeLine(text:TextView, value:String) {
        // Reserve all lines before drawing the first character, keeping controls still.
        var i=0
        val span=SpannableString(value)
        val invisible=ForegroundColorSpan(Color.TRANSPARENT)
        val task=object:Runnable {
            override fun run() {
                i=min(i+2,value.length)
                span.removeSpan(invisible)
                if(i==value.length){fullText?.invoke();return}
                span.setSpan(invisible,i,value.length,SpannableString.SPAN_EXCLUSIVE_EXCLUSIVE)
                text.text=span
                text.postDelayed(this,27)
            }
        }
        stopTyping={text.removeCallbacks(task)}
        fullText={text.removeCallbacks(task);text.text=value;fullText=null}
        task.run()
    }

    private fun inspectScene() = Crossroads.open(this, "before", current.place, 0)

    private fun play(fresh:Boolean) {
        val scene=current
        val beat=scene.beats[moment.index]
        val last=story.last(moment)
        val choices=if(last)scene.roads(moment.trail).filter{it.text.isNotEmpty()} else emptyList()
        val puzzle=if(last)scene.puzzle else ""
        val decision=choices.isNotEmpty() || puzzle!=""
        backdrop.actor=when(beat.who){
            "mio","aki","rin","all","os" -> beat.who
            "me","n" -> scene.beats.subList(0,moment.index).takeLast(2).lastOrNull{it.who in actors}?.who.orEmpty()
            else -> ""
        }
        backdrop.setOnClickListener { next() }
        val header=row()
        val tag=col().apply{
            val inset=px(if(w<365)5 else 11)
            setPadding(inset,px(6),inset,px(6))
            background=box(0xdd0c172e.toInt(),9)
            val day=if(w>=400)"  /  "+scene.day.toString().padStart(2,'0') else ""
            put(label(dates[scene.day-1]+" АВГ"+day))
            if(!compact && w>320)put(txt(places.getValue(scene.place),if(w<365)12 else 14,paper,true),3)
        }
        header.flex(FrameLayout(this).apply{addView(tag,FrameLayout.LayoutParams(-2,-2))})
        val item=button(Crossroads.label(scene.place),apricot,ink,true){inspectScene()}
        if(w<365)item.setPadding(px(6),0,px(6),0)
        header.addView(item,LinearLayout.LayoutParams(-2,-2).apply{rightMargin=px(7)})
        header.put(mini("Журнал"){show("log")},wide=false)
        header.addView(mini("Меню"){show("pause")},LinearLayout.LayoutParams(-2,-2).apply{leftMargin=px(7)})
        place(header,w-2*pad,-2,Gravity.TOP or Gravity.LEFT,pad,if(compact)7 else 12)

        val content=col()
        val space=if(compact)9 else 15
        content.setPadding(px(space+3),px(space),px(space+3),px(space))
        val top=row()
        val name=who.getValue(beat.who)
        top.flex(if(name=="")label(titles[scene.day-1].uppercase(),haze)
                 else txt(name,if(compact)16 else 18,accent(beat.who),true,beat.who=="os"))
        if(!decision)top.put(label(if(story.finish(moment))"ФИНАЛ  ›" else "ДАЛЬШЕ  ›",apricot),wide=false)
        content.put(top)
        val text=txt(beat.text,when {compact -> 17; w>=700 -> 21; else -> 19},
            if(beat.who=="os")accent("os") else paper,mono=beat.who=="os")
        text.setLineSpacing(px(2).toFloat(),1.02f)
        content.put(text,if(compact)5 else 9)
        content.isFocusable=true
        content.setOnClickListener { next() }
        if(choices.isNotEmpty()) {
            val horizontal = w>=730 && choices.size<=3
            val list=if(horizontal)row() else col()
            choices.forEachIndexed { i,road ->
                val color = when(road.to){
                    "walkM" -> accent("mio")
                    "walkA" -> accent("aki")
                    "walkR" -> accent("rin")
                    else -> paper
                }
                val b=button(road.text,0xff293a59.toInt(),color,compact) { next(road.to) }
                if(horizontal)list.flex(b, if(i>0)7 else 0) else list.put(b,if(i>0)6 else 0)
            }
            content.put(list,if(compact)7 else 12)
        }
        if(puzzle!="")puzzlePanel(content,puzzle)
        val panel=container(content)
        panel.background=box(night,16,0x55ffe1b4)
        val width=min(w-2*max(9,pad/2),880)
        val maxH=max(80,h- if(compact)75 else 112)
        val margin=if(compact)9 else 16
        panel.measure(View.MeasureSpec.makeMeasureSpec(px(width),View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(px(maxH),View.MeasureSpec.AT_MOST))
        val height=ceil(panel.measuredHeight/density).toInt().coerceIn(min(maxH,if(compact)89 else 116),maxH)
        backdrop.bottom=(body.top+px(h-height-margin)).toFloat()
        place(panel,width,height,Gravity.TOP or Gravity.LEFT,(w-width)/2,h-height-margin)
        if(fresh && !decision && slow && !calm)typeLine(text,beat.text)
        if(fresh && active && sound) {
            if(beat.sound.isNotEmpty())audio.hit(beat.sound)
            if(!calm && beat.sound=="glitch") {
                panel.translationX=px(5).toFloat()
                panel.animate().translationX(0f).setDuration(125).start()
            }
        }
    }

    private fun puzzlePanel(column:LinearLayout, kind:String) {
        val knock=kind=="knock"
        val keys=if(knock)listOf("Короткий","Длинный") else listOf("show","sudo","route")
        val prefix=if(knock)"СТУК   " else "> "
        val value=if(knock)sequence.map { if(it=='.')"●" else "━━" }.joinToString("  ") else sequence
        column.put(txt(prefix+value+"  _",16,accent("os"),mono=true),9)
        column.put(txt(feedback.ifEmpty{current.hint},15,if(feedback=="")haze else accent("aki")),6)
        val keysRow=row()
        keys.forEachIndexed { i,k->
            keysRow.flex(button(k,sharp,paper,true){
                if(knock) {
                    audio.hit(if(i==0)"short" else "long")
                    sequence+=if(i==0)"." else "-"
                } else {
                    audio.hit("key")
                    sequence=(sequence+" "+k).trim()
                }
                feedback=""
                if((if(knock)sequence.length else sequence.split(' ').size)==3) {
                    val after=story.advance(moment,sequence)
                    if(after!=moment)enter(after) else {
                        sequence=""
                        feedback=if(knock)"Ещё раз. Два коротких, потом длинный." else "Команда не найдена. Попробуй sudo route show."
                        render()
                    }
                } else render()
            },if(i==0)0 else 6)
        }
        keysRow.addView(button("Сброс",night,haze,true){sequence="";feedback="";render()},
            LinearLayout.LayoutParams(-2,-2).apply{leftMargin=px(5)})
        column.put(keysRow,8)
    }

    private fun sheet(title:String, build:LinearLayout.()->Unit):ScrollView {
        body.setBackgroundColor(0xbb07101f.toInt())
        val width=min(w-2*max(10,pad/2),650)
        val root=col()
        root.background=box(0xf810192e.toInt(),16,0x405e6f8f)
        val bar=row().apply {
            setPadding(px(16),px(10),px(12),px(9))
            flex(txt(title,22,paper,true))
            put(mini("Назад"){onBackPressed()},wide=false)
        }
        root.put(bar)
        val list=col().apply { setPadding(px(16),px(2),px(16),px(19)) }
        list.build()
        val scroll=container(list)
        root.addView(scroll,LinearLayout.LayoutParams(-1,-2))
        place(root,width,-2,Gravity.CENTER)
        return scroll
    }
    private fun options(){
        val paused=page=="pause"
        sheet(if(paused)"Пауза" else "Настройки") {
            if(paused) {
                put(button("Продолжить",apricot,ink){show("play")})
                put(button("Осмотреться  ·  "+Crossroads.label(current.place),sharp,apricot){inspectScene()},8)
                if(moment!=Moment())put(button("На реплику назад"){enter(story.previous(moment))},8)
                put(button("Альбом и выбор дня"){albumTab=0;show("album")},8)
            }
            fun toggle(key:String,value:Boolean,on:String,off:String){
                put(button(if(value)on else off,sharp,if(value)apricot else haze){
                    saved.edit().putBoolean(key,!value).apply()
                    render()
                },8)
            }
            toggle("sound",sound,"Звук включён","Звук выключен")
            if(!calm)toggle("type",slow,"Текст по буквам","Текст сразу")
            toggle("calm",calm,"Без эффектов","Эффекты включены")
            if(paused)put(button("В главное меню",ink,haze){show("menu")},12)
        }
    }
    private fun transcript(){
        val scroll=sheet("Журнал"){
            var day=0
            for (id in moment.trail) {
                val walk=story.walks.getValue(id)
                if(day!=walk.day){
                    day=walk.day
                    put(label(dates[day-1]+" АВГ   /   "+titles[day-1].uppercase()),16)
                }
                val count=if(id==moment.here)moment.index+1 else walk.beats.size
                for(beat in walk.beats.take(count)){
                    val name=who.getValue(beat.who)
                    if(name!="")put(txt(name,15,accent(beat.who),true),13)
                    put(txt(beat.text,17,if(name=="")haze else paper),if(name=="")10 else 4)
                }
            }
        }
        scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
    }
    private fun album(){
        sheet("Альбом") {
            val pages=row()
            for ((i,title) in listOf("Прогулки","Финалы   "+collected.size+"/"+story.endings.size).withIndex()){
                pages.flex(button(title,if(i==albumTab)apricot else sharp,
                    if(i==albumTab)ink else paper,true){albumTab=i;render()},i*8)
            }
            put(pages,4)
            if(albumTab==0) {
                put(txt("Выбери день, чтобы пройти его заново. Доступны прогулки текущей истории.",15,haze),14)
                for(i in 1..8){
                    val free=hasSave && i<=current.day
                    val caption=dates[i-1]+" авг    "+if(free)titles[i-1] else "· · ·"
                    val item=row().apply {
                        background=box(if(free)sharp else ink,9)
                        setPadding(px(7),px(7),px(12),px(7))
                    }
                    val picture=object :View(this@BeforeActivity) {
                        val rooms=listOf("yard","shore","rain","hill","shop","green","lobby","station")
                        override fun onDraw(canvas: Canvas) {
                            if(free) art.paint(canvas,rooms[i-1],RectF(0f,0f,width.toFloat(),height.toFloat()))
                            else canvas.drawColor(0xff192940.toInt())
                        }
                    }
                    item.addView(picture,LinearLayout.LayoutParams(px(if(w<375)51 else 74),px(49)))
                    item.flex(txt(caption,16,if(free)paper else haze,true),11)
                    if(free){
                        item.put(txt("›",24,apricot),wide=false)
                        item.isFocusable=true
                        item.setOnClickListener {confirm(story.rewind(moment,i))}
                    }
                    put(item,8)
                }
            } else {
                for((i,final) in story.endings.withIndex()) {
                    val unlocked=final.id in collected
                    val item=col().apply {
                        background=box(if(unlocked)sharp else ink,10)
                        setPadding(px(14),px(14),px(14),px(14))
                        put(label("0"+(i+1)+"   /   "+if(unlocked)final.ending.uppercase() else "· · ·",if(unlocked)apricot else haze))
                        if(unlocked) put(txt(final.hint,16),7)
                    }
                    put(item,10)
                }
            }
        }
    }
    private fun end(){
        val stack=col().apply{
            setPadding(px(19),px(18),px(19),px(18))
            put(label("ФИНАЛ   /   "+collected.size+" ИЗ "+story.endings.size))
            put(txt(current.ending,28,paper,true),10)
            put(txt(current.hint,17,haze),7)
            put(button("Выбрать другой день",apricot,ink){albumTab=0;show("album")},18)
            put(button("В главное меню"){show("menu")},8)
        }
        val card=container(stack)
        card.background=box(night,16,0x45ffffff)
        place(card,min(w-pad*2,440),-2,Gravity.CENTER)
    }
}
