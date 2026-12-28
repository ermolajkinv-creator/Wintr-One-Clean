@file:Suppress("DEPRECATION","OVERRIDE_DEPRECATION")
package games.afterbell.cross

import android.app.Activity
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.os.Bundle
import android.view.*
import android.widget.*
import games.afterbell.sudo.Gallery
import games.afterbell.sudo.hue
import kotlin.math.*

/** A regular screen on the story's own back stack. No links, shell or external app intents. */
class DeskActivity: Activity() {
    private val regular by lazy { Typeface.createFromAsset(assets,"sudo/art/FiraSans-Regular.ttf") }
    private val bold by lazy { Typeface.createFromAsset(assets,"sudo/art/FiraSans-Bold.ttf") }
    private val gallery by lazy { Gallery(this) }
    private val desk by lazy { assets.open("cross/desk.png").use { BitmapFactory.decodeStream(it)!! } }
    private val notes by lazy { getSharedPreferences(Crossroads.NOTES,MODE_PRIVATE) }
    private val episode by lazy { intent.getStringExtra("episode").orEmpty() }
    private val hidden by lazy { intent.getIntExtra("hidden",0) and 7 }
    private val all=ObjectOnDesk.values()
    private val count get()=all.count{notes.contains(it.name)}
    private var selected=ObjectOnDesk.BOARD
    private var opponent=""
    private var reading=false
    private var message=""
    private var inGame=false
    private val density get()=resources.displayMetrics.density
    private fun px(n:Int)=(n*density).roundToInt()
    private val ink=0xff0c1724.toInt()
    private val paper=0xfffff5e4.toInt()
    private val gold=0xffffcc83.toInt()
    private val mint=0xff91edd4.toInt()
    private val pale=0xffc7d5df.toInt()
    private val seam=0xff354658.toInt()
    private lateinit var body:FrameLayout
    private val request=1610
    private val layout=Runnable { render() }

    override fun onCreate(state:Bundle?) {
        super.onCreate(state)
        val root=FrameLayout(this)
        root.background=GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0xff1a2a3c.toInt(),ink,0xff08101c.toInt()))
        body=FrameLayout(this)
        root.addView(body,FrameLayout.LayoutParams(-1,-1))
        selected=all.getOrNull(state?.getInt("index") ?: -1) ?: Crossroads.item(intent.getStringExtra("place").orEmpty())
        reading=state?.getBoolean("reading")==true
        message=state?.getString("message").orEmpty()
        opponent=state?.getString("opponent").orEmpty()
        inGame=state?.getBoolean("busy")==true
        root.setOnApplyWindowInsetsListener { _,ins ->
            val cut=ins.displayCutout
            root.setPadding(cut?.safeInsetLeft?:0,cut?.safeInsetTop?:0,cut?.safeInsetRight?:0,cut?.safeInsetBottom?:0)
            ins
        }
        body.addOnLayoutChangeListener { _,l,t,r,b,ol,ot,orr,ob ->
            if(r-l!=orr-ol || b-t!=ob-ot) {
                body.removeCallbacks(layout)
                body.post(layout)
            }
        }
        setContentView(root)
        if(Build.VERSION.SDK_INT>=30) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.apply {
                systemBarsBehavior=WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsets.Type.systemBars())
            }
        } else window.decorView.systemUiVisibility=5894
    }

    override fun onSaveInstanceState(out:Bundle) {
        out.putInt("index",selected.ordinal)
        out.putString("opponent",opponent)
        out.putBoolean("reading",reading)
        out.putBoolean("busy",inGame)
        out.putString("message",message)
        super.onSaveInstanceState(out)
    }
    override fun onDestroy(){body.removeCallbacks(layout);super.onDestroy()}
    override fun onBackPressed(){if(reading){reading=false;render()}else finish()}

    private fun launch(who:String="") {
        if(inGame || isFinishing)return
        inGame=true
        opponent=who
        if(selected==ObjectOnDesk.RADIO) {
            Crossroads.north(this,if(episode=="wait" && hidden==7)"empty" else "visit",request)
        } else {
            val route=Crossroads.game(this,selected)
            if(selected==ObjectOnDesk.BOARD)route.putExtra("sudo.opponent",who)
            startActivityForResult(route,request)
        }
    }

    override fun onActivityResult(code:Int,result:Int,data:Intent?) {
        super.onActivityResult(code,result,data)
        if(code!=request)return
        inGame=false
        val answer=if(result==RESULT_OK)data?.getStringExtra(Crossroads.OUTCOME).orEmpty() else ""
        message=Crossroads.record(this,selected,answer,opponent)
        render()
    }

    private fun shape(color:Int,line:Int=0,radius:Int=14)=GradientDrawable().apply {
        setColor(color);cornerRadius=px(radius).toFloat()
        if(line!=0)setStroke(px(1),line)
    }
    private fun label(str:String,size:Int,color:Int=paper,strong:Boolean=false)=TextView(this).apply {
        typeface=if(strong)bold else regular
        text=str;setTextColor(color);textSize=size.toFloat()
        includeFontPadding=false
        setLineSpacing(px(2).toFloat(),1f)
    }
    private fun View.action(block:()->Unit) {
        isFocusable=true
        setOnClickListener{if(isAttachedToWindow && !inGame)block()}
    }
    private fun button(str:String,accent:Boolean=false,block:()->Unit)=
        label(str,if(accent)17 else 15,if(accent)ink else paper,true).apply {
            minHeight=px(if(accent)49 else 42)
            gravity=Gravity.CENTER
            setPadding(px(12),px(6),px(12),px(6))
            background=RippleDrawable(ColorStateList.valueOf(0x49ffffff),
                shape(if(accent)gold else 0xff1d2c3d.toInt(),if(accent)0 else seam,12),null)
            action(block)
        }
    private fun col()=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
    private fun row()=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL}
    private fun LinearLayout.put(v:View,space:Int=0,ht:Int=-2) {
        addView(v,LinearLayout.LayoutParams(-1,ht).apply{topMargin=px(space)})
    }
    private fun LinearLayout.flex(v:View,space:Int=0) {
        addView(v,LinearLayout.LayoutParams(0,-2,1f).apply{leftMargin=px(space)})
    }
    private fun place(view:View,x:Int,y:Int,w:Int,h:Int){
        body.addView(view,FrameLayout.LayoutParams(px(w),px(h)).apply{leftMargin=px(x);topMargin=px(y)})
    }

    /** The six touch areas follow the two rows in the uncropped 3:2 illustration. */
    private fun objects():View {
        val frame=FrameLayout(this)
        frame.background=shape(ink,radius=17)
        frame.clipToOutline=true
        frame.addView(ImageView(this).apply {
            scaleType=ImageView.ScaleType.FIT_XY
            setImageBitmap(desk)
        },-1,-1)
        val grid=col()
        for(i in 0..1) {
            val r=row()
            for(j in 0..2) {
                val obj=all[i*3+j]
                val active=selected==obj
                val seen=notes.contains(obj.name)
                val cell=FrameLayout(this).apply{
                    contentDescription=obj.label
                    isSelected=active
                    foreground=RippleDrawable(ColorStateList.valueOf(0x42ffdcab),null,shape(Color.WHITE))
                    action { selected=obj;message="";reading=false;render() }
                }
                val chip=label((if(seen)"✓  " else "")+obj.label,13,
                    if(active)ink else if(seen)mint else paper,true).apply {
                    importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    gravity=Gravity.CENTER
                    setPadding(px(8),px(4),px(8),px(4))
                    background=shape(if(active)gold else 0xe1111c29.toInt(),
                        if(active)paper else if(seen)mint else 0x7afff4de,18)
                }
                cell.addView(chip,FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
                    .apply{bottomMargin=px(if(i==0)5 else 10)})
                r.addView(cell,LinearLayout.LayoutParams(0,-1,1f))
            }
            grid.addView(r,LinearLayout.LayoutParams(-1,0,1f))
        }
        frame.addView(grid,-1,-1)
        return frame
    }

    private fun faces(availableHeight:Int):View {
        val bar=row()
        // The first three positions correspond to the existing Wait mask.
        val players=linkedMapOf("mio" to "Мио","aki" to "Аки","rin" to "Рин")
        if(episode=="afterstory" && hidden==0)players["yuna"]="Юна"
        players["bots"]="Боты"
        val portraitHeight=((availableHeight-170)*.7f).toInt().coerceIn(0,104)
        for((i,player) in players.entries.withIndex()) {
            if((hidden and (1 shl i))!=0)continue
            val (id,name)=player
            val color=if(id=="bots")gold else hue(id)
            val card=col().apply{
                gravity=Gravity.CENTER_HORIZONTAL
                background=RippleDrawable(ColorStateList.valueOf(0x45ffffff),
                    shape(0xff172839.toInt(),color,12),null)
                clipToOutline=true
                action{launch(id)}
                contentDescription=if(id=="bots")"Боты Rustfish" else "Играть с "+name
                if(portraitHeight>=38) {
                    if(id=="bots")put(label("♞",min(48,portraitHeight*2/3),gold).apply{gravity=Gravity.CENTER},4,px(portraitHeight))
                    else put(object:View(this@DeskActivity){
                        override fun onDraw(canvas:Canvas){
                            val offset=when(id){"mio"->.11f;"aki"->-.08f;else->-.03f}
                            gallery.actor(canvas,id,width*.5f+height*offset,0f,height*2.35f)
                        }
                    },4,px(portraitHeight))
                }
                put(label(name,if(players.size==5)14 else 16,color,true).apply{
                    gravity=Gravity.CENTER
                    minHeight=px(if(portraitHeight>=38)36 else 48)
                })
            }
            bar.flex(card,if(bar.childCount==0)0 else 7)
        }
        return bar
    }

    private fun details(availableHeight:Int):View {
        val box=col()
        val tight=availableHeight<250
        val step=if(tight)7 else 12
        if(reading) {
            box.put(label(if(count==all.size)"Записка под столом" else "На полях тетради",23,gold,true))
            val letter=when {
                count<all.size -> "За каждым предметом — своя игра. Загляни во все шесть и переверни лист."
                hidden==7 -> "«Если однажды останешься один, посмотри под парту». Наклоняюсь. На дереве три черты, а четвёртая не закончена. Достаю синий карандаш."
                else -> "«Мы ушли длинной дорогой. Ключ под котом. Догоняй!» Вместо подписи три почерка и жирный отпечаток лапы."
            }
            box.put(label(letter,16,paper),8)
            for(item in all) {
                val note=notes.getString(item.name,null) ?: continue
                box.put(label(item.game,16,mint,true),17)
                box.put(label(note,15,pale),5)
            }
            box.put(button("К парте"){reading=false;render()},18)
        } else {
            val head=row()
            head.flex(label(selected.game,if(tight)20 else 24,paper,true))
            val order=(selected.ordinal+1).toString().padStart(2,'0')
            head.addView(label(order+"   /   06",13,gold,true))
            box.put(head)
            box.put(label(message.ifEmpty{selected.story(episode,hidden)},if(tight)15 else 17,
                if(message.isEmpty())pale else mint),step)
            if(selected==ObjectOnDesk.BOARD) {
                box.put(label(if(hidden==7)"Остались только боты" else "С кем сыграть?",15,paper,true),step)
                box.put(faces(availableHeight),8)
            } else {
                box.put(button("Играть",true){launch()},step+2)
            }
            if(count==all.size)box.put(button("Прочитать записку"){reading=true;render()},step)
        }
        box.setPadding(px(2),px(2),px(2),px(12))
        return ScrollView(this).apply{addView(box,FrameLayout.LayoutParams(-1,-2))}
    }
    private fun render(){
        if(isDestroyed)return
        val w=(body.width/density).toInt()
        val h=(body.height/density).toInt()
        if(w<160 || h<140)return
        body.removeAllViews()
        val pad=(w/26).coerceIn(10,32)
        val spread=w>=h*1.17 && w>=535
        val area=min(w-pad*2,if(spread)1260 else 680)
        val x=(w-area)/2
        val header=row()
        header.addView(button(if(reading)"‹   К парте" else "‹   К сюжету"){onBackPressed()})
        if(area>=326)header.flex(label(if(area>400)"Парта  •  3-Б" else "3-Б",16,gold,true)
            .apply{gravity=Gravity.CENTER})
        else header.flex(View(this))
        header.addView(button("Записки  "+count+"/6"){reading=!reading;render()})
        val edge=if(h>450)14 else 6
        header.measure(View.MeasureSpec.makeMeasureSpec(px(area),View.MeasureSpec.EXACTLY),View.MeasureSpec.UNSPECIFIED)
        val hh=ceil(header.measuredHeight/density).toInt()
        place(header,x,edge,area,hh)
        val top=hh+edge*2
        val room=h-top-edge
        if(reading && !spread) {
            place(details(room),x,top+edge,area,room-edge)
        } else if(spread) {
            val span=min((area*.57).roundToInt(),room*3/2)
            val split=span+pad
            val dh=span*2/3
            place(objects(),x,top+(room-dh)/2,span,dh)
            val txt=details(room)
            txt.measure(View.MeasureSpec.makeMeasureSpec(px(area-split),View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(px(room),View.MeasureSpec.AT_MOST))
            val y=top+max(0,(room-(txt.measuredHeight/density).toInt())/2)
            place(txt,x+split,y,area-split,room-(y-top))
        } else {
            val span=min(area,max(174,(room*.87f).roundToInt()))
            val dh=span*2/3
            val gap=if(h>580)22 else 12
            place(objects(),(w-span)/2,top,span,dh)
            val box=min(area,560)
            place(details(room-dh-gap),(w-box)/2,top+dh+gap,box,max(54,room-dh-gap))
        }
    }
}
