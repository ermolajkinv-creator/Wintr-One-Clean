package games.afterbell.wait

import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.view.View
import games.afterbell.sudo.Gallery
import kotlin.math.*

internal val abyss=0xff050d17.toInt()
internal val dark=0xff0b1c29.toInt()
internal val ice=0xffeffbff.toInt()
internal val light=0xff96fecf.toInt()
internal val mist=0xffb0c6d8.toInt()
internal val coral=0xffff9a99.toInt()
internal val seam=0xff294453.toInt()

internal class WaitWindow(ctx:Context): View(ctx) {
    private val art=Gallery(ctx)
    private fun load(id:String)=context.assets.open("wait/$id.png").use{ BitmapFactory.decodeStream(it)!! }
    private val glass by lazy{load("window")}
    private val rain by lazy{load("empty")}
    private val pen=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val dp=resources.displayMetrics.density
    var mode="menu"
    var room="platform"
    var actor=""
    var base=0f
    var missing=0
    var vertical=false
    var inset=0f
    var menuEdge=0f
    private var start=0L
    fun erase(){start=SystemClock.uptimeMillis();invalidate()}

    fun portrait(id:String):View = object:View(this@WaitWindow.context) {
        private val edge=Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(c:Canvas){
            val w=width.toFloat()
            val h=height.toFloat()
            if(w<=1 || h<=1)return
            val shift=when(id) {"mio" -> .11f; "aki" -> -.08f; else -> -.03f}
            val tint=games.afterbell.sudo.hue(id)
            edge.shader=RadialGradient(w/2,h*.67f,h*.8f,(tint and 0xffffff) or 0x54000000,0x00102636,Shader.TileMode.CLAMP)
            c.drawRect(0f,0f,w,h,edge)
            art.actor(c,id,w*.5f+h*shift,0f,h*2.36f)
            edge.shader=LinearGradient(0f,h*.81f,0f,h,0x00102636,0xff102636.toInt(),Shader.TileMode.CLAMP)
            c.drawRect(0f,h*.81f,w,h,edge)
        }
    }

    private fun cover(c:Canvas,w:Float,h:Float) {
        val scale=max(w/glass.width,h/glass.height)
        val full=glass.width*scale
        val x=(w*.5f-.686f*full).coerceIn(w-full-.1f,0f)
        val y=min(0f,(h-glass.height*scale)*.16f)
        val dst=RectF(x,y,x+full,y+glass.height*scale)
        c.save()
        c.clipRect(0f,0f,w,h)
        c.drawBitmap(if(missing==3)rain else glass,null,dst,pen)
        if(missing in 1..2) {
            // The order of the reflections on the glass is Rin, Mio, Aki.
            c.save()
            c.clipRect(x+.59f*full,0f,x+(if(missing==1).755f else 1f)*full,h)
            c.drawBitmap(rain,null,dst,pen)
            c.restore()
        }
        c.restore()
    }
    private fun fade(c:Canvas,x:Float,y:Float,u:Float,v:Float,a:Int,b:Int) {
        if(x==u && y==v)return
        pen.shader=LinearGradient(x,y,u,v,a,b,Shader.TileMode.CLAMP)
        c.drawRect(0f,0f,width.toFloat(),height.toFloat(),pen)
        pen.shader=null
    }
    override fun onDraw(c:Canvas){
        val w=width.toFloat()
        val h=height.toFloat()
        if(w<=1 || h<=1)return
        c.drawColor(abyss)
        val title=mode=="menu" || mode=="ending"
        if(title) {
            if(vertical) {
                val edge=menuEdge.coerceIn(1f,h)
                cover(c,w,edge)
                fade(c,0f,edge*.61f,0f,edge,0x00050d17,abyss)
            } else {
                cover(c,w,h)
                fade(c,0f,0f,w*.52f,0f,0xf8050d17.toInt(),0x00050d17)
                fade(c,0f,h,0f,h*.70f,0x8c050d17.toInt(),0x00050d17)
            }
            return
        }
        if(mode=="terminal" || mode=="overlay") {
            cover(c,w,min(h,w*1.03f))
            c.drawColor(if(mode=="overlay")0xcc020914.toInt() else 0x90020b13.toInt())
            fade(c,0f,0f,0f,min(h,w),0x00050d17,abyss)
            return
        }
        val floor=if(base>1f) min(h,base) else h*.75f
        val end=if(vertical)min(h,floor+65*dp) else h
        if(room=="platform") {
            val edge=min(end,w*1.02f)
            val top=max(0f,(floor-edge)*.48f)
            c.save()
            c.translate(0f,top)
            cover(c,w,edge)
            if(top>2f)fade(c,0f,0f,0f,edge*.12f,abyss,0x00050d17)
            fade(c,0f,edge*.73f,0f,edge,0x00050d17,abyss)
            c.restore()
        } else {
            art.paint(c,room,RectF(0f,0f,w,end))
            if(actor in contacts) {
                val head=inset+min(h*.15f,65*dp)
                val size=min(max(1f,floor-head)*1.76f,w*1.96f)
                art.actor(c,actor,w*.5f,max(head,floor-size*.87f),size)
            }
        }
        fade(c,0f,0f,0f,min(105*dp,floor*.46f),0xad020914.toInt(),0x00020914)
        fade(c,0f,floor*.74f,0f,end,0x00050d17,abyss)
        val age=SystemClock.uptimeMillis()-start
        if(start>0L && age in 0..440) {
            pen.color=light
            pen.alpha=(110*(1f-age/440f)).toInt()
            for(j in 1..13) {
                val v=((j*43+age/65*17)%211)/211f*floor
                c.drawRect((j%4)*w*.16f,v,w-(j%3)*w*.13f,v+dp*(1+j%4),pen)
            }
            pen.alpha=255
            postInvalidateOnAnimation()
        }
    }
}
