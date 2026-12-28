@file:Suppress("DEPRECATION","OVERRIDE_DEPRECATION")
package games.afterbell.wait

import android.app.Activity
import android.content.Intent
import games.afterbell.cross.Crossroads
import android.app.AlertDialog
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.util.TypedValue
import android.view.*
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.*
import games.afterbell.sudo.Audio
import games.afterbell.sudo.Wordmark
import games.afterbell.sudo.hue
import kotlin.math.*

class WaitActivity:Activity() {
    private val prefs by lazy{getSharedPreferences("sudo.wait",MODE_PRIVATE)}
    private val script by lazy{WaitScript(assets.open("wait/story.txt").bufferedReader().use{it.readText()})}
    private val font by lazy{Typeface.createFromAsset(assets,"sudo/art/FiraSans-Regular.ttf")}
    private val bold by lazy{Typeface.createFromAsset(assets,"sudo/art/FiraSans-Bold.ttf")}
    private val density get()=resources.displayMetrics.density
    private fun px(v:Int)=(v*density).roundToInt()
    private lateinit var art:WaitWindow
    private lateinit var body:FrameLayout
    private lateinit var audio:Audio
    private var running=false
    private var layer="title"
    private var point=Save()
    private var tips=""
    private var warning=false
    private var editor:EditText?=null
    private var typed=""
    private var pageBefore="title"
    private val music get()=prefs.getBoolean("sound",true)
    private val calm get()=prefs.getBoolean("calm",false)
    private val seen get()=prefs.getStringSet("seen",emptySet()).orEmpty()
    private val saved get()=prefs.contains("save")
    private val w get()=(body.width/density).roundToInt()
    private val h get()=(body.height/density).roundToInt()
    private val pad get()=(w/24).coerceIn(12,40)
    private val narrow get()=w<h*1.32
    private val compact get()=h<490
    private val gap get()=if(compact)6 else 10
    private val panel=0xf3091724.toInt()
    private val glass=0xe00a1727.toInt()

    override fun onCreate(state:Bundle?) {
        super.onCreate(state)
        val root=FrameLayout(this)
        art=WaitWindow(this)
        body=FrameLayout(this)
        val full=FrameLayout.LayoutParams(-1,-1)
        root.addView(art,FrameLayout.LayoutParams(-1,-1))
        root.addView(body,full)
        val loaded=script.restore(prefs.getString("save",null))
        if(loaded!=null)point=loaded else prefs.edit().remove("save").apply()
        if(state!=null && loaded!=null) {
            layer=state.getString("layer","title")
            pageBefore=state.getString("source","title")
            typed=state.getString("typed","")
            tips=state.getString("tips","")
            warning=state.getBoolean("warning")
        }
        audio=Audio(this)
        root.setOnApplyWindowInsetsListener { _,ins ->
            val cut=ins.displayCutout
            val l=cut?.safeInsetLeft?:0
            val r=cut?.safeInsetRight?:0
            val t=cut?.safeInsetTop?:0
            val k=if(Build.VERSION.SDK_INT>=30) ins.getInsets(WindowInsets.Type.ime()).bottom else 0
            val b=max(cut?.safeInsetBottom?:0,k)
            if(full.leftMargin!=l || full.rightMargin!=r || full.topMargin!=t || full.bottomMargin!=b){
                full.setMargins(l,t,r,b);body.layoutParams=full
            }
            art.inset=t.toFloat()
            ins
        }
        body.addOnLayoutChangeListener { _,l,t,r,b,ol,ot,orr,ob ->
            if(r-l!=orr-ol || (b-t!=ob-ot && !(point.terminal && layer=="play" && editor!=null))) {
                body.removeCallbacks(layoutTask)
                body.post(layoutTask)
            }
        }
        setContentView(root)
        if(Build.VERSION.SDK_INT>=30) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.apply{
                systemBarsBehavior=WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsets.Type.systemBars())
            }
        } else window.decorView.systemUiVisibility=5894
    }
    private val layoutTask=Runnable{render()}
    override fun onSaveInstanceState(b:Bundle) {
        b.putString("layer",layer);b.putString("source",pageBefore)
        b.putString("typed",editor?.text?.toString()?:typed)
        b.putString("tips",tips);b.putBoolean("warning",warning)
        super.onSaveInstanceState(b)
    }
    override fun onResume(){super.onResume();running=true;ambient()}
    override fun onPause(){running=false;audio.stop();super.onPause()}
    override fun onDestroy(){body.removeCallbacks(layoutTask);audio.release();super.onDestroy()}
    override fun onBackPressed(){
        when(layer) {
            "title" -> finish()
            "log","album" -> show(pageBefore)
            "pause" -> show("play")
            else -> if(point.ending)show("title") else show("pause")
        }
    }
    private fun ambient(){
        if(!running)return
        audio.enabled=music
        audio.calm=calm
        audio.room(if(art.mode=="terminal")"server" else if(art.room=="platform")"class" else art.room)
    }
    private fun fill(color:Int,line:Int=0,r:Int=12)=GradientDrawable().apply{
        setColor(color);cornerRadius=px(r).toFloat()
        if(line!=0)setStroke(px(1),line)
    }
    private fun label(str:String,size:Int=16,tint:Int=ice,strong:Boolean=false,mono:Boolean=false)=TextView(this).apply{
        text=str;setTextColor(tint);typeface=if(mono)Typeface.MONOSPACE else if(strong)bold else font
        setTextSize(TypedValue.COMPLEX_UNIT_SP,size.toFloat())
        includeFontPadding=false
        setLineSpacing(px(2).toFloat(),1f)
        if(Build.VERSION.SDK_INT>=28)isFallbackLineSpacing=false
    }
    private fun row()=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
    private fun col()=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
    private fun LinearLayout.put(v:View,space:Int=0,width:Int=-1,height:Int=-2) {
        addView(v,LinearLayout.LayoutParams(width,height).apply{topMargin=px(space)})
    }
    private fun LinearLayout.flex(v:View,space:Int=0,weight:Float=1f){
        addView(v,LinearLayout.LayoutParams(0,-2,weight).apply{leftMargin=px(space)})
    }
    private fun View.action(block:()->Unit) {
        isFocusable=true
        setOnClickListener{if(isAttachedToWindow)block()}
    }
    private fun button(str:String,primary:Boolean=false,small:Boolean=false,block:()->Unit):TextView {
        return label(str,if(small)14 else 16,if(primary)abyss else ice,true).apply{
            gravity=Gravity.CENTER
            setPadding(px(if(small)10 else 14),px(9),px(if(small)10 else 14),px(9))
            minHeight=px(if(small)40 else if(compact)44 else 49)
            background=android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x398ffff2),
                fill(if(primary)light else glass,if(primary)0 else seam,10),null)
            action(block)
        }
    }
    private fun scroll(child:View)=ScrollView(this).apply{
        isVerticalScrollBarEnabled=false
        addView(child,FrameLayout.LayoutParams(-1,-2))
    }
    private fun place(view:View,width:Int,height:Int,x:Int,y:Int) {
        body.addView(view,FrameLayout.LayoutParams(px(width),px(height)).apply{
            leftMargin=px(x);topMargin=px(y)
        })
    }
    private fun measure(v:View,width:Int):Int{
        v.measure(View.MeasureSpec.makeMeasureSpec(px(width),View.MeasureSpec.EXACTLY),View.MeasureSpec.UNSPECIFIED)
        return ceil(v.measuredHeight/density).toInt()+2
    }
    private fun blur(){
        editor?.let{
            typed=it.text.toString()
            getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(it.windowToken,0)
            it.clearFocus()
        }
        editor=null
    }
    private fun show(next:String){
        blur()
        if(next=="album" || next=="log")pageBefore=layer
        layer=next;render()
    }
    private val northRequest=1611
    private val nearby get()=if(point.terminal || point.ending)"platform" else script.scene(point).room
    private fun inspect(){
        editor?.let{
            typed=it.text.toString()
            it.clearFocus()
            getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(it.windowToken,0)
        }
        Crossroads.open(this,"wait",nearby,(1 shl script.deleted(point))-1)
    }
    override fun onActivityResult(code:Int,result:Int,data:Intent?){
        super.onActivityResult(code,result,data)
        if(code==northRequest && point.ending && point.cleared){
            Crossroads.northReturn(this,point.result,if(result==RESULT_OK)data else null)
            render()
        }
    }
    private fun jump(s:Save,sfx:Boolean=true){
        val crossAfterEnding=s!=point && s.ending && s.cleared
        blur()
        typed="";tips="";warning=false
        point=s
        val write=prefs.edit().putString("save",s.pack())
        if(s.ending) write.putStringSet("seen",seen+s.result)
        write.apply()
        layer="play"
        render()
        // Launch only on the story transition. Rendering an old ending or returning must not relaunch.
        if(crossAfterEnding)Crossroads.north(this,s.result,northRequest)
        if(sfx && running && !s.terminal && !s.ending) {
            val cue=script.beat(s).sound
            if(cue.isNotEmpty())audio.hit(cue)
            if(!calm && cue in listOf("delete","glitch"))art.erase()
        }
    }
    private fun start(s:Save){
        if(!saved || point.ending) jump(s) else AlertDialog.Builder(this)
            .setTitle("Заменить текущее сохранение?")
            .setMessage("Открытые финалы Wait сохранятся. Другие игры продолжатся с прежнего места.")
            .setPositiveButton("Продолжить"){_,_->jump(s)}.setNegativeButton("Отмена",null).show()
    }
    private fun render(){
        if(isDestroyed || w<160 || h<90)return
        editor?.let{typed=it.text.toString()};editor=null
        body.removeAllViews()
        art.setOnClickListener(null);art.isClickable=false
        art.vertical=narrow;art.actor="";art.room="platform";art.missing=0;art.mode="overlay"
        when {
            layer=="title" -> title(false)
            layer=="album" -> album()
            layer=="pause" -> pause()
            layer=="log" -> log()
            point.terminal -> terminal()
            point.ending -> title(true)
            else -> dialogue()
        }
        art.invalidate();ambient()
    }
    private fun title(final:Boolean) {
        art.mode=if(final)"ending" else "menu"
        art.missing=if(final && point.cleared)3 else 0
        val width=if(narrow)min(w-pad*2,390) else min(w-pad*2,(w*.35).toInt().coerceIn(216,376))
        val stack=col().apply{gravity=if(narrow)Gravity.CENTER_HORIZONTAL else Gravity.START}
        val centered=if(narrow) Gravity.CENTER else Gravity.START
        val key=point.result
        val top=if(final)"ФИНАЛ   0"+(endings.keys.indexOf(key)+1)+"   /   04" else "WORLD OS    /    16:10"
        stack.put(label(top,12,light,mono=true).apply{gravity=centered})
        if(!final){
            val logo=min(width,if(compact)238 else 345)
            stack.put(Wordmark(this,"WAIT"),gap,px(logo),px(logo*108/342))
            if(saved)stack.put(button("Продолжить",true){show("play")},gap*2)
            stack.put(button("Новая игра",!saved){start(Save())},if(saved)gap else gap*2)
            stack.put(button("Сразу к терминалу",small=true){start(Save("boot"))},gap)
            val tools=row()
            tools.flex(button("Финалы   "+seen.size+"/4",small=true){show("album")})
            tools.flex(button(if(music)"Звук  вкл." else "Звук  выкл.",small=true){sound()},8)
            stack.put(tools,gap)
        } else {
            stack.put(label(endings.getValue(key),if(compact)27 else 33,ice,true).apply{gravity=centered},gap)
            val note=when(key) {
                "empty" -> "В сети  1  /  4. На странице ещё виден след карандаша."
                "echo" -> "В журнале осталась одна строка ожидания."
                "stay" -> "В этот раз ты остался ждать сам."
                else -> "Следующий звонок в субботу. Можно и на три минуты позже."
            }
            stack.put(label(note,15,mist).apply{gravity=centered},gap)
            if(point.cleared) {
                if(Crossroads.found(this,key))stack.put(label(if(key=="empty")
                    "На рукаве синяя буква. В кармане тает снег." else "Оба шнурка завязаны. Теперь можно идти.",
                    15,light).apply{gravity=centered},gap)
                stack.put(button("Вернуться в Север",small=true){Crossroads.north(this,key,northRequest)},gap)
                stack.put(button("Осмотреть парту",small=true){inspect()},gap)
            }
            if(key=="empty")stack.put(button("Открыть терминал",true){jump(Save("void",0,point.calls))},gap*2)
            stack.put(button("К развилке",key!="empty"){jump(Save("list"))},gap)
            stack.put(button("Главное меню",small=true){show("title")},gap)
        }
        val want=measure(stack,width)
        val edge=min(h*.71f,w*1.01f)
        val topGap=if(narrow)min((edge*.89f).toInt(),max(12,h-want-18)) else 8
        art.menuEdge=px(min(edge.toInt(),topGap+max(54,h/10))).toFloat()
        val height=min(h-topGap-8,want)
        val y=if(narrow)topGap+(h-topGap-height-8)/4 else (h-height)/2
        place(scroll(stack),width,height,if(narrow)(w-width)/2 else pad,y)
    }
    private fun sound(){
        prefs.edit().putBoolean("sound",!music).apply();render()
    }
    private fun header(caption:String):LinearLayout{
        val bar=row()
        val title=label(caption,if(compact || w<370)14 else 15,ice,true).apply{
            setPadding(px(12),px(9),px(12),px(9))
            background=fill(glass,seam,10)
            maxLines=2
        }
        bar.flex(title)
        bar.addView(button(Crossroads.label(nearby),true,true){inspect()},
            LinearLayout.LayoutParams(-2,-2).apply{leftMargin=px(7)})
        if(!point.terminal && w>462)bar.addView(button("Журнал",small=true){show("log")},
            LinearLayout.LayoutParams(-2,-2).apply{leftMargin=px(7)})
        bar.addView(button("Меню",small=true){show("pause")},LinearLayout.LayoutParams(-2,-2).apply{leftMargin=px(7)})
        return bar
    }
    private fun dialogue(){
        val s=point
        val scene=script.scene(s)
        val line=script.beat(s)
        val gone=script.deleted(s)
        val crossed=s.id.startsWith("gone")
        val missingNow=crossed && gone==s.id.last()-'1'
        val character=if(s.id.startsWith("talk") || crossed)contacts[s.id.last()-'2'] else ""
        art.mode="line"
        art.room=when {
            missingNow -> "platform"
            s.id=="together" && scene.lines.take(s.line+1).any{it.sound=="train"} -> "wagon"
            else -> scene.room
        }
        art.missing=gone
        art.actor=when{
            missingNow -> ""
            character.isNotEmpty() -> character
            line.who in contacts -> line.who
            else -> ""
        }
        val wide=min(w-pad*2,1024)
        val x=(w-wide)/2
        val bar=header(titles.getValue(s.id)+"    ·    "+(s.line+1)+"/"+scene.lines.size)
        val topHeight=measure(bar,wide)
        place(bar,wide,topHeight,x,gap)
        val prompt=when{
            !script.last(s) -> "ДАЛЬШЕ"
            s.id in endings -> "Финал"
            s.id.startsWith("gone") -> "ДАЛЬШЕ"
            else -> "Открыть терминал"
        }
        val pane=col()
        val tint=when(line.who) {
            "me","os" -> light
            "n" -> mist
            else -> hue(line.who)
        }
        val head=row()
        head.flex(label(if(line.who=="n")"16:10" else names.getValue(line.who),14,tint,true))
        head.put(label(prompt,12,light,true),width=-2)
        pane.background=fill(panel,seam,15)
        pane.setPadding(px(16),px(12),px(16),px(14))
        pane.put(head)
        val code=line.who=="os"
        pane.put(label(line.text,if(code)15 else if(compact)17 else 18,if(code)light else ice,mono=code)
            .apply{setLineSpacing(px(3).toFloat(),1.05f)},7)
        val height=measure(pane,wide).coerceAtMost(max(60,h-topHeight-gap*4))
        val y=h-height-gap
        art.base=(body.top+px(y)).toFloat()
        val next={if(s==point && layer=="play")jump(script.next(s))}
        pane.action(next)
        art.setOnClickListener{next()}
        place(scroll(pane),wide,height,x,y)
        val between=y-topHeight-gap*3
        if(s.id=="found" || crossed){
            val info=col().apply{
                background=fill(0xe2061521.toInt(),seam,11)
                setPadding(px(13),px(9),px(13),px(9))
            }
            if(s.id=="found")info.put(label("0001    Я   ·  3-Б",13,light,mono=true))
            for(i in 0..2) {
                val name=contacts[i]
                val state=if(i<gone)"—" else if(crossed && i==gone)"…" else "●"
                info.put(label("000"+(i+2)+"    "+names[name]+"   "+state,13,
                    if(i<gone)mist else hue(name),mono=true).apply{if(i<gone)paintFlags=paintFlags or Paint.STRIKE_THRU_TEXT_FLAG},3)
            }
            val space=min(wide,182)
            val bh=measure(info,space)
            if(bh<=between) {
                info.action(next)
                place(info,space,bh,x,topHeight+gap*2)
            }
        }
    }

    private fun terminal(){
        val state=point
        art.mode="terminal"
        if(state.cleared)art.missing=3
        val boot=state.id=="boot"
        val live=state.id=="list"
        val width=min(w-pad*2,785)
        val shell=col()
        val contents=col()
        contents.put(header("WORLD OS    /    16:10"))
        val screen=col().apply{
            background=fill(0xf0081823.toInt(),0xff27534f.toInt(),14)
            setPadding(px(15),px(if(compact)11 else 17),px(15),px(if(compact)11 else 17))
        }
        val count=when{boot -> "—";live -> "04";else -> "01"}
        val strip=row()
        strip.flex(label("●  ТЕРМИНАЛ  /  3-Б",12,light,mono=true))
        strip.put(label("PID  "+count,12,mist,mono=true),width=-2)
        screen.put(strip)
        if(boot) {
            screen.put(label("Кто меня ждёт?",22,ice,true),14)
            screen.put(label("В тетради под клавиатурой осталась команда. Введи её, чтобы узнать номера персонажей.",16,mist),7)
        } else {
            screen.put(label("> "+CHECK,14,light,mono=true),gap)
            screen.put(label("0001   Я     /     игрок",14,mist,mono=true),gap)
            if(live){
                val cards=row()
                for(i in 0..2) {
                    val id=contacts[i]
                    val pid=i+2
                    val tile=col().apply{
                        gravity=Gravity.CENTER
                        setPadding(px(2),px(9),px(2),px(10))
                        background=fill(0xff102636.toInt(),if(state.heard(pid))light else seam,10)
                        if(h>=615)put(art.portrait(id),height=px(((h-490)*.46f).roundToInt().coerceIn(56,148)))
                        put(label(names.getValue(id),17,hue(id),true),width=-2)
                        put(label("000$pid",15,ice,mono=true),3,width=-2)
                        put(label(if(state.heard(pid))"Ещё раз" else "Позвать",12,mist),4,width=-2)
                        action{jump(script.call(point,pid))}
                    }
                    cards.flex(tile,if(i==0)0 else 6)
                }
                screen.put(cards,gap)
                if(!compact)screen.put(label("Разговоры    "+Integer.bitCount(state.calls)+" / 3",14,mist),gap)
            }else{
                screen.put(label("0002    0003    0004",15,coral,mono=true).apply{
                    paintFlags=paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                },gap)
                screen.put(label("В классе пусто. Внизу страницы остался след карандаша.",16,ice),gap)
            }
        }
        contents.put(screen,gap)
        val keys=col().apply{
            setPadding(px(1),px(7),px(1),px(6))
        }
        fun example(cmd:String,title:String,c:Int) {
            val tile=col().apply{
                background=fill(0xe711202e.toInt(),seam,10)
                setPadding(px(12),px(8),px(12),px(9))
                put(label(title,13,c,true))
                put(label(cmd,13,ice,mono=true),4)
                action{
                    editor?.apply{setText(cmd);setSelection(cmd.length)}
                    typed=cmd
                    audio.hit("key")
                }
            }
            keys.put(tile,5)
        }
        if(live)example(PURGE,"Удалить всех троих  ·  вставить",coral)
        if(!boot)example(WAIT,"Остаться ждать  ·  вставить",light)
        else example(CHECK,"Проверить PID  ·  вставить",light)
        contents.put(keys)
        contents.put(label("Команды действуют только внутри игры.",13,mist).apply{gravity=Gravity.CENTER},4)
        val scroll=scroll(contents)
        shell.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        val status=label(tips,14,if(warning)coral else light,true).apply{
            visibility=if(tips.isEmpty())View.GONE else View.VISIBLE
            maxLines=3
            setPadding(px(6),px(5),px(6),px(4))
        }
        shell.put(status)
        val entry=row()
        val input=EditText(this).apply{
            setTextColor(ice);setHintTextColor(mist)
            hint="Введи команду"
            setTextSize(TypedValue.COMPLEX_UNIT_SP,15f)
            typeface=Typeface.MONOSPACE
            importantForAutofill=View.IMPORTANT_FOR_AUTOFILL_NO
            isSaveEnabled=false
            inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or
                        InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            maxLines=3
            filters=arrayOf(InputFilter.LengthFilter(96))
            imeOptions=EditorInfo.IME_ACTION_DONE or EditorInfo.IME_FLAG_NO_EXTRACT_UI or EditorInfo.IME_FLAG_NO_FULLSCREEN or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
            background=fill(abyss,0xff3d857a.toInt(),10)
            setPadding(px(11),px(10),px(11),px(10))
            minHeight=px(48)
            setText(typed)
            setSelection(text.length)
        }
        editor=input
        fun submit(){
            if(editor!==input || point!=state)return
            val reply=script.enter(state,input.text.toString())
            if(reply.state!=point){
                audio.hit(if(reply.state.id=="found")"boot" else "key")
                jump(reply.state)
            } else {
                warning=reply.error;tips=reply.tip
                audio.hit(if(warning)"error" else "key")
                status.text=tips;status.setTextColor(if(warning)coral else light);status.visibility=View.VISIBLE
                input.selectAll()
            }
        }
        input.setOnEditorActionListener { _,action,event ->
            when{
                action==EditorInfo.IME_ACTION_DONE || action==EditorInfo.IME_ACTION_GO -> {submit();true}
                event?.keyCode==KeyEvent.KEYCODE_ENTER -> {if(event.action==KeyEvent.ACTION_DOWN)submit();true}
                else -> false
            }
        }
        entry.flex(input)
        entry.addView(button("Ввод",true){submit()},LinearLayout.LayoutParams(-2,-2).apply{leftMargin=px(8)})
        shell.put(entry,6)
        body.addView(shell,FrameLayout.LayoutParams(px(width),-1,Gravity.CENTER_HORIZONTAL).apply{
            topMargin=px(8);bottomMargin=px(8)
        })
    }
    private fun sheet(heading:String,content:LinearLayout){
        val width=min(w-2*pad,505)
        val stack=col().apply{
            setPadding(px(14),px(14),px(14),px(14))
            background=fill(panel,seam,16)
        }
        val head=row()
        head.flex(label(heading,21,ice,true))
        head.put(button("Назад",small=true){onBackPressed()},width=-2)
        stack.put(head)
        stack.put(content,12)
        val height=min(h-20,measure(stack,width))
        place(scroll(stack),width,height,(w-width)/2,(h-height)/2)
    }
    private fun pause(){
        val box=col()
        box.put(button("Продолжить",true){show("play")})
        box.put(button("Осмотреть парту"){inspect()},gap)
        if(!point.terminal)box.put(button("Журнал"){show("log")},gap)
        if(point.checkpoint)box.put(button("К развилке"){start(Save("list"))},gap)
        box.put(button("В начало"){start(Save())},gap)
        val tools=row()
        tools.flex(button(if(music)"Звук  вкл." else "Звук  выкл.",small=true){sound()})
        tools.flex(button(if(calm)"Помехи  выкл." else "Помехи  вкл.",small=true){
            prefs.edit().putBoolean("calm",!calm).apply();render()
        },7)
        box.put(tools,gap)
        box.put(button("Главное меню"){show("title")},gap)
        sheet("Пауза",box)
    }
    private fun album(){
        val box=col()
        for((i,item) in endings.entries.withIndex()){
            val open=item.key in seen
            val note=if(open)"Открыт" else when(item.key){
                "empty" -> "В тетради остались три галочки."
                "echo" -> "Открой терминал в пустом классе."
                "stay" -> "Ожидание можно взять на себя."
                else -> "Выслушай всех троих до конца."
            }
            box.put(label("0"+(i+1)+"    "+if(open)item.value else "· · · · ·",18,if(open)light else mist,true),if(i==0)0 else 21)
            box.put(label(note,15,mist),4)
        }
        if(seen.isNotEmpty())box.put(button("К развилке",true){start(Save("list"))},21)
        sheet("Финалы   "+seen.size+"/4",box)
    }
    private fun log(){
        val box=col()
        if(point.id in titles){
            for(i in point.line downTo 0) {
                val line=script.scene(point).lines[i]
                if(line.who!="n")box.put(label(names.getValue(line.who),14,hue(line.who),true),if(i==point.line)0 else 16)
                box.put(label(line.text,16,ice),if(line.who=="n")12 else 4)
            }
        }
        sheet("Журнал сцены",box)
    }
}
