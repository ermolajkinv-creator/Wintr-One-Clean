@file:Suppress("DEPRECATION","OVERRIDE_DEPRECATION")
package games.afterbell.sudo

import android.app.Activity
import android.content.Intent
import android.content.res.Configuration
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.*
import android.text.*
import android.util.TypedValue
import android.view.*
import android.view.inputmethod.*
import android.widget.*
import games.afterbell.cross.Crossroads
import kotlin.math.*

class GameActivity:Activity() {
    private lateinit var screen:FrameLayout
    private lateinit var art:Artwork
    private lateinit var book:Book
    private lateinit var save:Progress
    private lateinit var audio:Audio
    private lateinit var engine:Engine
    private val regular by lazy {Typeface.createFromAsset(assets,"sudo/art/FiraSans-Regular.ttf")}
    private val bold by lazy {Typeface.createFromAsset(assets,"sudo/art/FiraSans-Bold.ttf")}
    private val density get()=resources.displayMetrics.density
    private fun px(dp:Float)=max(0,(dp*density).roundToInt())
    private var w=0f
    private var h=0f
    private var left=0f
    private var top=0f
    private val safe=Rect()
    private var keyboard=0
    private var modal:LinearLayout?=null
    private var page="title"
    private var sheet=""
    private var draft=""
    private var code=""
    private var check=""
    private var notice=""
    private var dialing=""
    private var knock=""
    private var camera="hall"
    private var active=false
    private var typing:Runnable?=null
    private var finishLine:(()->Unit)?=null
    private var input:EditText?=null
    private var first=false
    private val tall get()=w<h*.83f
    private val compact get()=h<440
    private val pad get()=min(48f,max(12f,w*.045f))
    private val small get()=min(16f,max(13f,w*.019f))
    private val font get()=min(22f,max(17f,min(w,h)*.039f))
    private val buttonH get()=if(h<340)40f else if(compact)44f else 51f
    private val s get()=engine.s
    private val imm get()=getSystemService(InputMethodManager::class.java)
    private fun immersive(){
        if(Build.VERSION.SDK_INT>=30){
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.apply{
                systemBarsBehavior=WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsets.Type.systemBars())
            }
        }else window.decorView.systemUiVisibility=5894
    }
    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        if(Build.VERSION.SDK_INT>=28){
            val p=window.attributes
            p.layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            window.attributes=p
        }
        book=Book { file-> assets.open("sudo/novel/"+file+".txt").bufferedReader().use{it.readText()} }
        save=Progress(getSharedPreferences("sudo.story",MODE_PRIVATE),book)
        audio=Audio(this)
        screen=FrameLayout(this)
        art=Artwork(this,Gallery(this))
        screen.addView(art,FrameLayout.LayoutParams(-1,-1))
        if(state?.getBoolean("playing")==true && save.saved!=null){
            engine=Engine(book,save.saved!!)
            page="play"
            if(state.getString("sheet")=="shell")sheet="shell"
            draft=state.getString("draft").orEmpty()
        }
        screen.addOnLayoutChangeListener { _,_,_,_,_,_,_,_,_-> screen.post {resize()} }
        screen.setOnApplyWindowInsetsListener { _,ins->
            if(Build.VERSION.SDK_INT>=30){
                val cut=ins.getInsets(WindowInsets.Type.displayCutout())
                safe.set(cut.left,cut.top,cut.right,cut.bottom)
                keyboard=ins.getInsets(WindowInsets.Type.ime()).bottom
            }else if(Build.VERSION.SDK_INT>=28){
                ins.displayCutout?.let{safe.set(it.safeInsetLeft,it.safeInsetTop,it.safeInsetRight,it.safeInsetBottom)}
            }
            screen.post {resize()}
            ins
        }
        setContentView(screen)
        immersive()
        if(Build.VERSION.SDK_INT>=33)onBackInvokedDispatcher.registerOnBackInvokedCallback(0){back()}
    }
    override fun onConfigurationChanged(config:Configuration){
        super.onConfigurationChanged(config)
        screen.post {resize(true)}
    }
    override fun onSaveInstanceState(out:Bundle){
        out.putBoolean("playing",page=="play")
        out.putString("sheet",sheet)
        out.putString("draft",input?.text?.toString()?:draft)
        super.onSaveInstanceState(out)
    }
    private fun resize(force:Boolean=false){
        val width=(screen.width-safe.left-safe.right)/density
        val height=(screen.height-safe.top-safe.bottom)/density
        if(width<100 || height<98)return
        val changed=width!=w || height!=h || left!=safe.left/density || top!=safe.top/density
        w=width;h=height;left=safe.left/density;top=safe.top/density
        if(changed || force)render() else sizeModal()
    }
    override fun onResume(){super.onResume();active=true;immersive();if(::audio.isInitialized)syncSound()}
    override fun onPause(){active=false;audio.stop();super.onPause()}
    override fun onDestroy(){cancelTyping();audio.release();super.onDestroy()}
    override fun onBackPressed(){back()}
    override fun onKeyDown(keyCode:Int,event:KeyEvent):Boolean{
        if(keyCode==KeyEvent.KEYCODE_ESCAPE){back();return true}
        if(page=="play" && sheet=="" && keyCode in listOf(KeyEvent.KEYCODE_SPACE,KeyEvent.KEYCODE_ENTER)){
            if(event.repeatCount==0){
                if(finishLine!=null)finishLine?.invoke() else act()
            }
            return true
        }
        return super.onKeyDown(keyCode,event)
    }
    private fun back(){
        when{
            sheet in listOf("confirm","cameras","code","phone") -> open("shell")
            sheet=="restart" -> open(if(page=="play")"pause" else "")
            sheet!="" -> open("")
            page=="play" -> open("pause")
            page=="end" -> title()
            else -> finish()
        }
    }
    private fun syncSound(){
        audio.enabled=active && save.sound
        audio.calm=save.calm
        audio.room(art.room)
        if(sheet=="phone" && dialing=="s3")audio.ring() else audio.silence()
    }
    private fun bg(fill:Int,stroke:Int=0,radius:Float=6f)=GradientDrawable().apply {
        setColor(fill);cornerRadius=px(radius).toFloat()
        if(stroke!=0)setStroke(max(1,px(.85f)),stroke)
    }
    private fun label(str:String,size:Float,col:Int=white,strong:Boolean=false,align:Int=Gravity.CENTER_VERTICAL,mono:Boolean=false)=TextView(this).apply {
        typeface=if(mono)Typeface.MONOSPACE else if(strong)bold else regular
        setTextSize(TypedValue.COMPLEX_UNIT_PX,size*density)
        includeFontPadding=false;setTextColor(col);text=str;gravity=align
        setLineSpacing(0f,1.08f)
    }
    private fun button(str:String,tone:String="",primary:Boolean=false,size:Float=small+1,center:Boolean=true,fn:()->Unit):TextView {
        val color=hue(tone)
        val v=label(str,size,if(primary)navy else color,true,if(center)Gravity.CENTER else Gravity.CENTER_VERTICAL)
        val fill=if(primary)color else if(tone=="red")0xEF321425.toInt() else 0xF00A1326.toInt()
        val edge=if(primary)color else if(tone=="")0x99526988.toInt() else color and 0xffffff or 0x84000000.toInt()
        v.background=android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x5076F6FE),bg(fill,edge),null)
        val x=px(if(center)7f else 15f)
        v.setPadding(x,px(3f),x,px(3f))
        v.minHeight=px(buttonH)
        v.setOnClickListener{audio.hit("key");fn()}
        return v
    }
    private fun put(view:View,x:Float,y:Float,width:Float,height:Float){
        screen.addView(view,FrameLayout.LayoutParams(px(width),px(height)).apply{
            leftMargin=px(left+x);topMargin=px(top+y)
        })
    }
    private fun stack(horizontal:Boolean=false)=LinearLayout(this).apply{
        orientation=if(horizontal)LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        gravity=Gravity.CENTER_VERTICAL
    }
    private fun LinearLayout.pile(v:View,height:Float=0f,gap:Float=7f){
        addView(v,LinearLayout.LayoutParams(-1,if(height==0f)-2 else px(height)).apply{topMargin=px(gap)})
    }
    private fun LinearLayout.cell(v:View,weight:Float=1f,gap:Float=6f){
        addView(v,LinearLayout.LayoutParams(0,-1,weight).apply{if(childCount>0)leftMargin=px(gap)})
    }
    private fun scroll(child:View)=ScrollView(this).apply {
        isFillViewport=false;isVerticalScrollBarEnabled=true
        addView(child,FrameLayout.LayoutParams(-1,-2))
    }
    private fun cancelTyping(){typing?.let{screen.removeCallbacks(it)};typing=null;finishLine=null}
    private fun hideKeys(){
        input?.let{imm.hideSoftInputFromWindow(it.windowToken,0)}
        keyboard=0
    }
    private fun open(target:String){
        if(target!="shell")hideKeys()
        if(target.isEmpty())immersive()
        sheet=target;render()
    }
    private fun title(){page="title";draft="";knock="";open("")}
    private fun startGame(state:State?=null){
        if(state==null){save.checkpoint=null;save.runs++}
        engine=Engine(book,state?:State(run=save.runs,prev=save.last))
        page="play";draft="";knock="";entered()
    }
    private fun entered(){
        hideKeys();sheet=""
        if(s.ending.isNotEmpty())page="end"
        save.record(engine)
        first=true
        render()
        if(page=="play"){
            val fx=engine.line.sound
            audio.hit(fx)
            if(fx=="shock" || fx=="glitch")art.shock()
        }
    }
    private fun act(id:String="next"){
        if(id=="@shell")open("shell") else if(engine.act(id))entered()
    }
    private fun render(){
        if(w<=0f)return
        input?.let {draft=it.text.toString()}
        input=null;modal=null;cancelTyping()
        if(screen.childCount>1)screen.removeViews(1,screen.childCount-1)
        art.apply {
            menu=page=="title";room="cover";actor="";base=height.toFloat()
            tall=this@GameActivity.tall;dark=false;split=false;dim=sheet!=""
            calm=save.calm;marginTop=px(this@GameActivity.top).toFloat()
            setOnClickListener(null)
        }
        when(page){
            "title" -> titlePage()
            "play" -> playPage()
            "end" -> endPage()
        }
        if(sheet!="")overlay()
        art.invalidate()
        syncSound()
        first=false
    }
    private fun titlePage(){
        val x=if(tall)pad*1.35f else max(22f,w*.083f)
        val unit=min(if(tall)w-x*2 else w*.39f,h*.63f)
        val width=if(tall)min(w-2*x,440f) else max(unit*.85f,min(215f,w*.38f))
        val row=min(buttonH,h*.138f)
        val mark=unit*.318f
        val count=if(save.saved==null)2 else 3
        val block=mark+row*count+7*(count-1)+min(30f,h*.067f)
        val y=if(tall)max(40f,h-block-h*.115f) else max(33f,(h-block)*.52f)
        val badge=label("●  23:47   /   WORLD OS",min(small,12f),mint,mono=true)
        put(badge,x,h*.043f,w*.54f,30f)
        put(button("Настройки",size=13f){open("settings")},w-pad-99,h*.038f,99f,36f)
        put(Wordmark(this).apply{contentDescription="SUDO After School"},x,y,unit,mark)
        var cy=y+mark+min(30f,h*.067f)
        fun menuItem(text:String,primary:Boolean=false,fn:()->Unit){
            val v=button(text,if(primary)"cyan" else "",primary,min(19f,max(15f,unit*.057f)),false,fn)
            put(v,x,cy,width,row)
            cy+=row+7
        }
        if(save.saved!=null)menuItem("▶    Продолжить",true){startGame(save.saved)}
        menuItem((if(save.saved==null)"▶    " else "＋    ")+"Новая игра",save.saved==null){
            if(save.saved==null)startGame() else open("restart")
        }
        menuItem("Архив     "+save.found.size+" / "+book.endings.size){open("archive")}
        if(cy<h-19)put(label("▏▎▏▍▎    ЦИКЛ "+save.runs.toString().padStart(2,'0'),11f,muted,mono=true),x,cy+3,width,20f)
        if(!tall)put(label("SYS.  04    /    V 2.0",11f,muted,align=Gravity.END or Gravity.CENTER_VERTICAL,mono=true),w-pad-163,h-37,163f,22f)
    }
    private val currentRoom get()=engine.line.room.ifEmpty{engine.scene.room}
    private fun inspectScene(){
        val line=engine.line
        val rinKnown=s.photo || line.who=="rin" || line.actor=="rin" || s.history.any{it.who=="rin"}
        var hidden=if(rinKnown)0 else 4
        if("mio" in s.removed)hidden=hidden or 1
        if("aki" in s.removed)hidden=hidden or 2
        if("rin" in s.removed)hidden=hidden or 4
        Crossroads.open(this, "school", currentRoom, hidden)
    }

    private fun playPage(){
        val e=engine
        val scene=e.scene
        val line=e.line
        val location=currentRoom
        val opts=e.choices
        val hasChoices=opts.isNotEmpty() || e.knock
        val split=hasChoices && w>=535 && w>=h*.85
        val gutter=if(tall)min(pad,19f) else min(pad*1.35f,65f)
        val boxW=w-gutter*2
        val topH=if(compact)39f else 46f
        val hudY=if(compact)7f else 13f
        val nav=if(w<375)174f else if(w<565)212f else 300f
        val hud=stack(true)
        val epilogue=location=="sunset"
        val prefix=when{
            w<585 -> ""
            epilogue -> "Спустя годы    /    "
            else -> "23:47    /    "
        }
        val heading=prefix+book.rooms[location].orEmpty()
        val roomW=w-pad*2-nav-6
        val item=Crossroads.label(location)
        if(roomW>=195f){
            val itemW=min(126f,roomW*.48f)
            val hTitle=label(heading,small,white,true)
            hTitle.setShadowLayer(5f,1f,2f,Color.BLACK)
            hTitle.maxLines=2
            put(hTitle,pad,hudY,roomW-itemW-6,topH)
            put(button(item,"cyan",true,small){inspectScene()},pad+roomW-itemW,hudY,itemW,topH)
        }else{
            val title=if(roomW<98f)item else heading+"\n"+item+"  ›"
            val plaque=button(title,"cyan",size=small){inspectScene()}
            plaque.maxLines=2
            plaque.setAutoSizeTextTypeUniformWithConfiguration(px(10f),px(small),1,TypedValue.COMPLEX_UNIT_PX)
            put(plaque,pad,hudY,roomW,topH)
        }
        hud.cell(button(if(w<565)s.keys.size.toString()+"/2" else "Журнал "+s.keys.size+"/2",size=min(14f,small)){open("journal")},if(w<565).49f else .94f)
        hud.cell(button(if(w<365)">_  sudo" else "Терминал","cyan",size=small){open("shell")})
        hud.cell(button("Ⅱ",size=16f){open("pause")}.apply{contentDescription="Пауза"},.43f)
        put(hud,w-pad-nav,hudY,nav,topH)
        val textX=if(compact)16f else 19f
        val inner=boxW-textX*2-8
        var fs=font
        fun textHeight():Float{
            val p=TextPaint(Paint.ANTI_ALIAS_FLAG).apply{typeface=regular;textSize=fs*density}
            return StaticLayout.Builder.obtain(line.text,0,line.text.length,p,px(inner)).setIncludePad(false)
                .setLineSpacing(0f,1.08f).build().height/density
        }
        val cap=if(tall)h*.36f else h*.37f
        while(fs>14 && textHeight()+32>cap)fs-=.5f
        val boxH=max(min(138f,h*.26f),min(textHeight()+40,cap))
        val y=h-(if(compact)15 else 24)-boxH
        val speaker=if(epilogue && line.who=="n")"Эпилог" else book.names[line.who]?:line.who
        val color=if(line.who=="n")mint else hue(line.who)
        val card=FrameLayout(this).apply{
            background=bg(0xF3081224.toInt(),0x90506075.toInt(),7f)
            addView(View(this@GameActivity).apply{setBackgroundColor(color)},FrameLayout.LayoutParams(px(2.5f),-1))
        }
        val text=label(line.text,fs,white)
        val lineBox=scroll(text).apply {isFillViewport=true}
        val advance={if(finishLine!=null)finishLine?.invoke() else act()}
        text.setOnClickListener{advance()}
        card.setOnClickListener{advance()}
        art.setOnClickListener{advance()}
        card.addView(lineBox,FrameLayout.LayoutParams(px(inner),-1).apply{
            leftMargin=px(textX);topMargin=px(13f);bottomMargin=px(7f)
        })
        if(!hasChoices)card.addView(label("›",24f,mint,true,Gravity.CENTER),
            FrameLayout.LayoutParams(px(22f),-1,Gravity.END).apply{rightMargin=px(3f)})
        put(card,gutter,y,boxW,boxH)
        val tag=label(speaker,small+1,navy,true,Gravity.CENTER)
        tag.background=bg(color,radius=3f)
        put(tag,gutter,y-16f,min(boxW,max(95f,speaker.length*9f+27)),29f)
        val bottom=y-24
        val high=hudY+topH+8
        var artLimit=y
        if(hasChoices){
            val list=stack()
            val count=if(e.knock)3 else opts.size
            val wide=if(split)w*.452f else boxW
            val available=max(25f,bottom-high)
            val bh=min(buttonH,max(38f,(available-5*(count-1))/count))
            if(e.knock){
                val marks=knock.padEnd(3,'_').toList().joinToString("   "){when(it){'.'->"•";'-'->"━";else->"_" }}
                list.pile(label("Ритм     "+marks,small+1,mint,true,Gravity.CENTER).apply{background=bg(0xED0B1426.toInt())},bh,0f)
                fun tap(symbol:String){
                    knock+=symbol;audio.hit(if(symbol==".")"short" else "long")
                    if(knock.length>=3){
                        val id=if(knock=="..-")knock else "bad";knock="";act(id)
                    }else render()
                }
                list.pile(button("Короткий","cyan"){tap(".")},bh,5f)
                list.pile(button("Длинный","cyan"){tap("-")},bh,5f)
            }else opts.forEachIndexed { index,opt->
                val str=(index+1).toString().padStart(2,'0')+"     "+opt.label
                val v=button(str,opt.tone,size=min(17f,small+1),center=false){act(opt.id)}
                v.maxLines=2
                v.setAutoSizeTextTypeUniformWithConfiguration(px(11.5f),px(min(17f,small+1)),1,TypedValue.COMPLEX_UNIT_PX)
                list.pile(v,bh,if(index>0)5f else 0f)
            }
            val total=min(available,bh*count+(count-1)*5)
            val start=if(split)high+(available-total)*.5f else bottom-total
            put(scroll(list),if(split)w-pad-wide else gutter,start,wide,total)
            if(!split)artLimit=start
        }
        art.room=location;art.actor=line.actor;art.dark=scene.dark;art.split=split
        art.base=px(top+artLimit).toFloat()
        if(first && save.speed!=2 && !hasChoices && sheet==""){
            val full=line.text
            val then=SystemClock.uptimeMillis()
            val delay=if(save.speed==0)34 else 16
            text.text=""
            finishLine={cancelTyping();text.text=full}
            val run=object:Runnable{
                override fun run(){
                    val chars=((SystemClock.uptimeMillis()-then)/delay).toInt()+1
                    if(chars>=full.length)finishLine?.invoke()
                    else {text.text=full.take(chars);screen.postDelayed(this,delay.toLong())}
                }
            }
            typing=run;run.run()
        }
    }
    private fun endPage(){
        val end=book.endings.getValue(s.ending)
        art.room=end.art
        if(save.calm && end.art.endsWith("Fear"))art.room=engine.scene.room
        val block=stack()
        block.background=bg(0xEF081222.toInt(),0x806BB6BE.toInt(),12f)
        val margin=px(if(compact)16f else 24f)
        block.setPadding(margin,margin,margin,margin)
        val id=book.endings.keys.indexOf(s.ending)+1
        block.pile(label("КОНЦОВКА   "+id+" / "+book.endings.size,13f,mint,mono=true),gap=0f)
        block.pile(label(end.title,if(tall)28f else 33f,white,true))
        block.pile(label(end.story,font))
        if(save.checkpoint!=null) block.pile(button("К последнему выбору","cyan",true){startGame(save.restore(save.checkpoint))},gap=18f)
        val row=stack(true)
        row.cell(button("Новый цикл"){startGame()})
        row.cell(button("В меню"){title()})
        block.pile(row,buttonH)
        val width=min(605f,w-pad*2)
        block.measure(View.MeasureSpec.makeMeasureSpec(px(width),View.MeasureSpec.EXACTLY),0)
        val height=min(h-pad*2,block.measuredHeight/density+1)
        put(scroll(block),(w-width)/2,h-height-pad,width,height)
    }
    private fun sizeModal(){
        val v=modal?:return
        val wide=min(w-2*min(14f,pad),if(sheet in listOf("archive","journal","shell","cameras"))720f else 550f)
        val free=h-max(0,keyboard-safe.bottom)/density
        val mh=when(sheet){
            "restart","confirm" -> 296f
            "code" -> 460f
            "phone" -> 520f
            "settings","pause" -> 565f
            else -> 750f
        }
        val high=min(mh,max(102f,free-if(free<300)6 else 28))
        val params=FrameLayout.LayoutParams(px(wide),px(high)).apply {
            leftMargin=px(left+(w-wide)/2)
            topMargin=px(top+max(0f,(free-high)/2))
        }
        if(v.parent==null)screen.addView(v,params) else {
            val old=v.layoutParams as FrameLayout.LayoutParams
            if(old.width!=params.width || old.height!=params.height || old.topMargin!=params.topMargin || old.leftMargin!=params.leftMargin)v.layoutParams=params
        }
    }
    private fun overlay(){
        val scrim=View(this).apply{setOnClickListener{back()}}
        put(scrim,0f,0f,w,h)
        val frame=stack()
        frame.isClickable=true
        modal=frame
        val inset=px(if(compact || tall)12f else 21f)
        frame.setPadding(inset,px(6f),inset,px(8f))
        frame.background=bg(0xFC071225.toInt(),0x8065A1B3.toInt(),10f)
        val heading=when(sheet){
            "shell" -> ">_  WORLD OS"
            "confirm" -> "Подтвердить команду"
            "code" -> "Кассета 03"
            "journal" -> "Журнал"
            "archive" -> "Архив"
            "pause" -> "Пауза"
            "restart" -> "Новая игра"
            "cameras" -> "Камеры школы"
            "phone" -> if(dialing=="s3")"Samsung Galaxy S3" else "Z Fold 8 Ultra"
            else -> "Настройки"
        }
        val header=stack(true)
        header.cell(label(heading,if(tall)19f else 21f,mint,true),5f)
        header.cell(button("×",size=23f){back()}.apply{contentDescription="Закрыть"},.82f)
        frame.pile(header,if(compact)37f else 43f,0f)
        val list=stack()
        list.setPadding(0,px(4f),0,px(12f))
        val area=scroll(list)
        frame.addView(area,LinearLayout.LayoutParams(-1,0,1f))
        fun row(str:String,tone:String="",primary:Boolean=false,fn:()->Unit){
            list.pile(button(str,tone,primary,small+1,false,fn))
        }
        fun info(str:String,col:Int=white,mono:Boolean=false,size:Float=small+2){
            val v=label(str,size,col,mono=mono)
            v.setPadding(px(5f),px(3f),px(4f),px(3f))
            list.pile(v)
        }
        fun section(str:String){info(str,mint,true,small)}
        fun preview(room:String,height:Float){
            list.pile(object:View(this){
                override fun onDraw(canvas:Canvas){
                    art.gallery.paint(canvas,room,RectF(0f,0f,width.toFloat(),this.height.toFloat()))
                }
            },height)
        }
        when(sheet){
            "settings","pause" -> {
                if(sheet=="pause"){
                    info(engine.hint)
                    row("Продолжить","cyan",true){open("")}
                    row("Осмотреться  ·  "+Crossroads.label(currentRoom),"cyan"){inspectScene()}
                    if(!engine.last)row("К концу сцены"){
                        while(!engine.last)engine.act()
                        entered()
                    }
                    row("Журнал и ключи"){open("journal")}
                }
                val speeds=listOf("Медленно","Обычно","Сразу")
                row("Текст     /     "+speeds[save.speed]){save.speed=(save.speed+1)%3;save.write();render()}
                row("Звук     /     "+(if(save.sound)"Вкл" else "Выкл")){save.sound=!save.sound;save.write();render()}
                row("Спокойный режим     /     "+(if(save.calm)"Вкл" else "Выкл")){save.calm=!save.calm;save.write();render()}
                info("Спокойный режим убирает резкие вспышки, крупные планы и приглушает эффекты.",muted,size=small)
                if(sheet=="pause")row("Сохранить и выйти в меню","cyan"){title()}
                section("ЗВОНОК  /  GALAXY S3")
                row(if(audio.imported)"Заменить аудиофайл" else "Выбрать свой аудиофайл"){pickAudio()}
                if(audio.imported)row("Вернуть встроенный звонок"){audio.forget();render()}
                info("Аудиофайл до 15 МБ хранится только на телефоне. Встроенный звонок — «Школьный вальс».",muted,size=small)
            }
            "archive" -> {
                section("КОНЦОВКИ    "+save.found.size+" / "+book.endings.size)
                book.endings.entries.forEachIndexed { i,(id,end)->
                    val seen=id in save.found
                    info((i+1).toString().padStart(2,'0')+"     "+if(seen)end.title else "······",if(seen)mint else muted)
                    info(if(seen)end.story else end.clue,if(seen)white else muted,size=small+1)
                }
                section("СЕКРЕТЫ    "+save.eggs.size+" / "+book.secrets.size)
                for((id,egg)in book.secrets){
                    info(egg.label)
                    if(id in save.eggs)section(egg.cmd) else info(egg.clue,muted,size=small)
                }
            }
            "journal" -> {
                section("ЦИКЛ  "+s.run+"   /   "+book.rooms[engine.scene.room])
                info(engine.hint)
                for((k,num) in mapOf("mio" to "23","aki" to "47")){
                    val status=when {
                        k in s.removed -> "Профиль удалён"
                        k !in s.keys -> "Ноутбук не получен"
                        s.keys[k]=="friend" -> "Ключ "+num+"   ·   доверие"
                        else -> "Ключ "+num+"   ·   взят силой"
                    }
                    info(book.names[k]+"     "+status,hue(k))
                }
                if(s.kept!="")info(if(s.kept=="case")"Красная коробка" else "Синий билет")
                if(s.note)info("Надписи под партой   /   Samsung Galaxy S3   ·   Z Fold 8 Ultra")
                if(s.photo)info("Кадр 04 проявлен   ·   cat 04")
                if(s.tape)info("Кассета 03 прослушана")
                section("ПОСЛЕДНИЕ РЕПЛИКИ")
                for(line in listOf(engine.line)+s.history.asReversed()){
                    info((book.names[line.who]?:line.who)+"   /   "+line.text,if(line.who=="n")muted else hue(line.who),size=small+1)
                }
            }
            "restart","confirm" -> {
                if(sheet=="confirm")section(check)
                info(if(sheet=="confirm")notice else "Текущее прохождение будет заменено. Открытые концовки и секреты останутся в архиве.")
                row(if(sheet=="confirm")"Выполнить в игре" else "Начать заново","red"){if(sheet=="confirm")submit(check,true) else startGame()}
                row("Отмена","cyan"){back()}
            }
            "shell" -> {
                val last=s.logs.lastOrNull()
                if(last!=null){
                    section("> "+last.first);info(last.second)
                }else info(engine.hint,muted)
                for(cmd in engine.commands()){
                    row(cmd.id+"     ·     "+cmd.label,cmd.tone.ifEmpty{"cyan"}){submit(cmd.id)}
                }
                info("Введи help для списка команд или clear для очистки экрана.",muted,size=small)
                for(msg in s.logs.dropLast(1).asReversed()){
                    section("> "+msg.first);info(msg.second,muted)
                }
                val bar=stack(true)
                val edit=EditText(this)
                input=edit
                edit.apply{
                    setSingleLine()
                    setTextColor(mint)
                    setHintTextColor(muted)
                    setTextSize(TypedValue.COMPLEX_UNIT_PX,16*density)
                    hint=">_ команда"
                    typeface=Typeface.MONOSPACE
                    setPadding(px(10f),0,px(6f),0)
                    background=bg(0xFF030A14.toInt(),0xFF265066.toInt())
                    inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                    imeOptions=EditorInfo.IME_ACTION_SEND or EditorInfo.IME_FLAG_NO_EXTRACT_UI or EditorInfo.IME_FLAG_NO_FULLSCREEN
                    filters=arrayOf(InputFilter.LengthFilter(120))
                    setText(draft);setSelection(text.length)
                    setOnEditorActionListener { _,id,event->
                        if(id==EditorInfo.IME_ACTION_SEND || event?.let{it.keyCode==KeyEvent.KEYCODE_ENTER && it.action==KeyEvent.ACTION_DOWN}==true){
                            submit(text.toString());true
                        }else false
                    }
                }
                bar.cell(edit,3.8f);bar.cell(button("Ввод","cyan",true){submit(edit.text.toString())})
                frame.pile(bar,if(compact)41f else 49f,4f)
            }
            "phone" -> {
                section("●  ВХОДЯЩИЙ ВЫЗОВ    /    00:00")
                preview(if(dialing=="s3")"phone" else "station",if(compact)90f else 190f)
                info(if(dialing=="s3")"Звонок из прошлого" else "Две линии на одном экране")
                val buttons=stack(true)
                buttons.cell(button("Сбросить","red"){back()})
                buttons.cell(button("Ответить","green",true){
                    engine.command(if(dialing=="s3")"samsung galaxy s3" else "z fold 8 ultra")
                    entered()
                })
                list.pile(buttons,buttonH)
                if(dialing=="s3")row(if(audio.imported)"Свой звонок" else "Звонок  /  Школьный вальс"){pickAudio()}
            }
            "code" -> {
                info(notice)
                section(code.padEnd(4,'_').toList().joinToString("   "))
                for(keys in listOf("123","456","789","×0‹")){
                    val buttons=stack(true)
                    for(key in keys)buttons.cell(button(key.toString(),"cyan",size=18f){
                        code=when(key){'×'->"";'‹'->code.dropLast(1);else->code+key}
                        if(code.length==4)submit("sudo play "+code) else render()
                    })
                    list.pile(buttons,buttonH)
                }
            }
            "cameras" -> {
                val row=stack(true)
                for(k in listOf("hall","library","radio"))row.cell(button(if(k=="hall")"Холл" else if(k=="library")"Книги" else "Радио","cyan",k==camera){camera=k;render()})
                list.pile(row,buttonH)
                info(book.rooms[camera].orEmpty())
                preview(camera,min(330f,h*.52f))
                info(when(camera){"library"->"У книг меняются названия. Попробуй sudo restore.";"radio"->"Сначала выключи свет. Два коротких звука, потом длинный.";else->"На стене царапины. 67, 04, 03."},muted)
            }
        }
        sizeModal()
    }
    private fun submit(value:String,confirmed:Boolean=false){
        val cmd=value.trim().lowercase().replace(Regex("\\s+")," ")
        if(cmd=="")return
        input?.setText("");draft=""
        val reply=engine.command(cmd,confirmed,answer=false)
        hideKeys()
        if(reply.secret!="")save.eggs+=reply.secret
        when(reply.mode){
            "clear" -> s.logs.clear()
            "confirm" -> {check=cmd;notice=reply.text;open("confirm");return}
            "code" -> {code="";notice=reply.text;open("code");return}
            "cameras" -> {camera="hall";open("cameras");return}
            "phone" -> {save.write();dialing=reply.secret;open("phone");return}
            "move" -> {entered();return}
            else -> {
                s.logs+=cmd to reply.text
                if(s.logs.size>10)s.logs.removeAt(0)
            }
        }
        save.write();open("shell")
    }
    private fun pickAudio(){
        val picker=Intent(Intent.ACTION_OPEN_DOCUMENT).apply{addCategory(Intent.CATEGORY_OPENABLE);type="audio/*"}
        runCatching {startActivityForResult(picker,41)}.onFailure{
            Toast.makeText(this,"Нет приложения для выбора файлов",Toast.LENGTH_SHORT).show()
        }
    }
    override fun onActivityResult(request:Int,result:Int,data:Intent?){
        super.onActivityResult(request,result,data)
        if(request!=41 || result!=RESULT_OK)return
        val uri=data?.data?:return
        Thread {
            val ok=runCatching{audio.selectFile(uri)}.isSuccess
            runOnUiThread{
                if(!isDestroyed){
                    audio.silence()
                    Toast.makeText(this,if(ok)"Звонок изменён" else "Нужен аудиофайл до 15 МБ",Toast.LENGTH_SHORT).show()
                    render()
                }
            }
        }.start()
    }
}
