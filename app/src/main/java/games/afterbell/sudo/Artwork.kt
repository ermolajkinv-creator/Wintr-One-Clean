package games.afterbell.sudo

import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.util.LruCache
import android.view.View
import kotlin.math.*

val mint=0xFF8FF5F0.toInt()
val white=0xFFF2F7FF.toInt()
val muted=0xFFACBBD2.toInt()
val red=0xFFFF889B.toInt()
val navy=0xFF061024.toInt()
fun hue(id:String)=when(id) {
    "yuna" -> 0xFFFFCE80.toInt()
    "blue","mio" -> 0xFF94C9FF.toInt()
    "red","aki" -> red
    "green","rin" -> 0xFF8DFFCE.toInt()
    "cyan","os" -> mint
    else -> white
}
class Gallery(private val ctx:Context){
    private val cache=LruCache<String,Bitmap>(4)
    private val sheets=mapOf(
        "school" to listOf("class","hall","library","radio"),
        "windows" to listOf("window_mio","window_aki","window_rin","window_all"),
        "nightmare" to listOf("server","end","mioFear","akiFear"),
        "after" to listOf("photo","station","rinFear","phone"),
        "gate" to listOf("lockers","wagon","plan","lobby"),
        "wings" to listOf("nurse","pool","gym","theatre"),
        "homes" to listOf("blue","red","green","sunset")
    )
    private val brush=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private fun bitmap(name:String):Bitmap=cache.get(name)?:ctx.assets.open("sudo/art/"+name+".png").use {
        BitmapFactory.decodeStream(it)!!.also { bmp-> cache.put(name,bmp) }
    }
    fun paint(canvas:Canvas,room:String,box:RectF,focus:Float=.5f, light: Paint = brush) {
        val key=sheets.entries.firstOrNull { room in it.value }?.key
        val bmp=bitmap(key ?: if(room=="window") "window" else "cover")
        val n=if(key==null)0 else sheets.getValue(key).indexOf(room)
        val w=if(key==null)bmp.width else bmp.width/2
        val h=if(key==null)bmp.height else bmp.height/2
        val scale=max(box.width()/(w-4),box.height()/(h-4))
        val cw=(box.width()/scale).roundToInt()
        val ch=(box.height()/scale).roundToInt()
        val x=(w*focus-cw/2).roundToInt().coerceIn(2,w-2-cw)+(n%2)*w
        val y=(h-ch)/2+(n/2)*h
        canvas.drawBitmap(bmp,Rect(x,y,x+cw,y+ch),box,light)
    }
    fun actor(canvas:Canvas,id:String,x:Float,top:Float,height:Float, light: Paint = brush) {
        val solo=id=="rin" || id=="yuna"
        val bmp=bitmap(if(solo) id else "girls")
        val w=if(solo)bmp.width else bmp.width/2
        val start=if(id=="aki")w else 0
        val width=w*height/bmp.height
        canvas.drawBitmap(bmp,Rect(start,0,start+w,bmp.height),RectF(x-width/2,top,x+width/2,top+height),light)
    }
}
class Artwork(ctx:Context,val gallery:Gallery):View(ctx) {
    var room="cover"
    var actor=""
    var menu=true
    var dark=false
    var calm=false
    var tall=false
    var split=false
    var dim=false
    var base=0f
    var marginTop=0f
    private var flash=0L
    private val brush=Paint()
    fun shock(){if(!calm){flash=SystemClock.uptimeMillis();invalidate()}}
    private fun fade(c:Canvas,x1:Float,y1:Float,x2:Float,y2:Float,a:Int,b:Int) {
        if(x1==x2 && y1==y2)return
        brush.shader=LinearGradient(x1,y1,x2,y2,a,b,Shader.TileMode.CLAMP)
        c.drawRect(0f,0f,width.toFloat(),height.toFloat(),brush)
        brush.shader=null
    }
    override fun onDraw(c:Canvas){
        val w=width.toFloat()
        val h=height.toFloat()
        val t=SystemClock.uptimeMillis()-flash
        val panic=t<240 && !calm && !dim
        c.drawColor(0xFF030916.toInt())
        c.save()
        if(panic)c.translate((sin(t*.084)*(240-t)/18).toFloat(),0f)
        if(menu){
            val ceiling=if(tall)min(h*.75f,w*1.35f) else h
            gallery.paint(c,"cover",RectF(0f,0f,w,ceiling),if(tall).707f else (.5f+(.125f*(2f-w/h)).coerceIn(0f,.135f)))
            if(tall)fade(c,0f,ceiling*.48f,0f,ceiling,0x00030916,0xFF030916.toInt())
            else fade(c,0f,0f,w*.62f,0f,0xEE030811.toInt(),0x00040B16)
        }else{
            val fear=actor.endsWith("Fear") && !calm
            val show=if(fear)actor else room
            val bottom=if(tall || fear)min(h,max(base*1.13f,h*.52f)) else h
            gallery.paint(c,show,RectF(0f,0f,w,bottom))
            if(dark)c.drawColor(0x8100091A.toInt())
            if(!fear && actor.removeSuffix("Fear") in listOf("aki","rin","mio")){
                val id=actor.removeSuffix("Fear")
                val head=marginTop+min(h*.026f,18f)
                val size=min(max(1f,base-head)*1.78f,w*if(split)1.03f else 2f)
                gallery.actor(c,id,w*(if(split).265f else .5f),head,size)
            }
            if(tall)fade(c,0f,base*.65f,0f,bottom,0x00040A14,0xFF030916.toInt())
        }
        c.restore()
        fade(c,0f,0f,0f,h*.2f,0xA0030715.toInt(),0x00060E21)
        fade(c,0f,h*.60f,0f,h,0x00060D19,0xB4030A18.toInt())
        if(dim)c.drawColor(0xB4020612.toInt())
        if(panic) {
            brush.color=Color.argb(((240-t)*.34).toInt(),180,0,20)
            c.drawRect(0f,0f,w,h,brush)
            for(j in 1..4){
                val y=((j*87+t/25*41)%211)*h/211f
                c.drawRect(0f,y,w,y+2,brush)
            }
            postInvalidateOnAnimation()
        }
    }
}
class Wordmark(ctx:Context, private val caption:String="AFTER SCHOOL"):View(ctx){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val logo=Path().apply {
        fillType=Path.FillType.EVEN_ODD
        fun poly(vararg coords:Int){
            moveTo(coords[0].toFloat(),coords[1].toFloat())
            for(i in 2 until coords.size step 2)lineTo(coords[i].toFloat(),coords[i+1].toFloat())
            close()
        }
        poly(10,1,77,1,77,17,21,17,21,29,77,29,77,66,67,76,1,76,1,60,57,60,57,46,1,46,1,10)
        poly(85,1,105,1,105,59,141,59,141,1,161,1,161,65,150,76,96,76,85,65)
        poly(169,1,228,1,246,19,246,58,228,76,169,76)
        poly(189,17,220,17,226,23,226,53,220,59,189,59)
        poly(265,1,318,1,330,13,330,64,318,76,265,76,253,64,253,13)
        poly(273,17,310,17,310,60,273,60)
    }
    override fun onDraw(c:Canvas){
        c.scale(width/342f,height/108f)
        fun print(x:Float,y:Float,color:Int){
            c.save();c.translate(x,y);p.color=color;c.drawPath(logo,p);c.restore()
        }
        print(8f,1f,0xFFED1647.toInt());print(2f,4f,0xFF00E3F8.toInt());print(5f,3f,white)
        p.color=navy
        c.drawRect(0f,25f,330f,26.8f,p);c.drawRect(64f,52f,335f,54f,p)
        p.color=red;c.drawRect(6f,95f,36f,97f,p);c.drawRect(304f,95f,333f,97f,p)
        p.typeface=Typeface.DEFAULT_BOLD;p.textSize=16f;p.letterSpacing=.38f
        p.color=white;p.textAlign=Paint.Align.CENTER
        c.drawText(caption,170f,103f,p)
    }
}
