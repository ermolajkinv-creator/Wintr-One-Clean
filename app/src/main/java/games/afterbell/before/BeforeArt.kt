package games.afterbell.before

import android.content.Context
import android.graphics.*
import android.view.View
import games.afterbell.sudo.Gallery
import kotlin.math.*

internal val ink = 0xff10192e.toInt()
internal val paper = 0xfffff6e5.toInt()
internal val apricot = 0xffffcc83.toInt()
internal val haze = 0xffb7c8e1.toInt()
internal val actors = listOf("rin","mio","aki")
internal val town = listOf("yard","shop","shore","hill")
internal fun accent(id:String) = when(id) {
    "aki" -> 0xffff9a96.toInt()
    "mio" -> 0xffa4ceff.toInt()
    "rin" -> 0xff8bf1c7.toInt()
    "os" -> 0xff8ffff1.toInt()
    else -> apricot
}

internal class SummerArt(private val ctx: Context) {
    val original = Gallery(ctx)
    private fun bitmap(name:String) = ctx.assets.open("before/$name.png").use { BitmapFactory.decodeStream(it)!! }
    private val cover by lazy { bitmap("cover") }
    private val friends by lazy { bitmap("friends") }
    private val views by lazy { bitmap("town") }
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    fun paint(canvas: Canvas, id: String, dst: RectF, focus: Float = .5f) {
        if (dst.isEmpty) return
        val scene = if (id=="rain") "shop" else id
        val index = town.indexOf(scene)
        if (scene!="cover" && index<0) {
            original.paint(canvas, scene, dst, focus)
            return
        }
        val picture = if (index<0) cover else views
        val div = if (index<0) 1 else 2
        val width = picture.width/div
        val height = picture.height/div
        val scale = max(dst.width()/(width-6), dst.height()/(height-6))
        val w = (dst.width()/scale).roundToInt().coerceIn(1,width-6)
        val h = (dst.height()/scale).roundToInt().coerceIn(1,height-6)
        val x = (width*focus - w/2f).roundToInt().coerceIn(3,width-3-w) + (max(0,index)%2)*width
        val y = ((height-h)*.35f).roundToInt().coerceIn(3,height-h-3) + (max(0,index)/2)*height
        canvas.drawBitmap(picture,Rect(x,y,x+w,y+h),dst,pen)
    }

    fun portrait(c:Canvas, id:String, center:Float, top:Float, size:Float) {
        val x = actors.indexOf(id)
        if(x<0) return
        val part = friends.width/3
        val half = .5f*size*part/friends.height
        c.drawBitmap(friends,Rect(x*part,0,(x+1)*part,friends.height),RectF(center-half,top,center+half,top+size),pen)
    }
}

internal class Backdrop(ctx:Context, private val art: SummerArt): View(ctx) {
    var menu = true
    var vertical = false
    var actor = ""
    var day = 0
    var room = "cover"
    var safety = false
    var inset = 0f
    var bottom = 0f
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG)
    private val density = resources.displayMetrics.density

    private fun shade(c:Canvas, x:Float, y:Float, endX:Float, endY:Float, from:Int, to:Int) {
        if (x==endX && y==endY) return
        pen.shader=LinearGradient(x,y,endX,endY,from,to,Shader.TileMode.CLAMP)
        c.drawRect(0f,0f,width.toFloat(),height.toFloat(),pen)
        pen.shader=null
    }

    override fun onDraw(c:Canvas) {
        val w=width.toFloat()
        val h=height.toFloat()
        if (w<1 || h<1) return
        c.drawColor(ink)
        if(menu) {
            if (vertical) {
                val edge = min(h*.72f,w*.96f)
                art.paint(c,"cover",RectF(0f,0f,w,edge),.661f)
                shade(c,0f,edge*.64f,0f,edge,0x0010192e,ink)
            } else {
                val edge=max(w,h*1.52f)
                val shift=min(0f,w-edge)
                art.paint(c,"cover",RectF(shift,0f,w,h),.65f)
                shade(c,0f,0f,w*.46f,0f,0xfa0b1528.toInt(),0x00091323)
                shade(c,0f,h,0f,h*.65f,0x82091221.toInt(),0x00091221)
            }
            return
        }
        val base = if(bottom>0f) bottom.coerceAtMost(h) else .62f*h
        val limit = if (vertical) min(h,base+65*density) else h
        art.paint(c,room,RectF(0f,0f,w,limit),when(room){
            "cover" -> .667f
            "shore" -> .33f
            else -> .5f
        })
        if(room == "rain") c.drawColor(0x74324a79)
        if(day>=5) c.drawColor(if(day>=7)0x40060d29 else 0x25111343)
        val head = max(inset+8*density, min(base*.15f,64*density))
        val size = max(base-head,1f)
        if (actor in actors) {
            val x=w*.5f
            val portraitHeight = if(day>=7) min(size*1.84f,w*2.15f)
                                 else min(size*1.22f,w*1.52f)
            val top = max(head,base-portraitHeight*.94f)
            if (day>=7) art.original.actor(c,actor,x,top,portraitHeight)
            else art.portrait(c,actor,x,top,portraitHeight)
        } else if (actor == "all") {
            val spacing = min(w*.275f,size*.65f)
            val portraitHeight = if(day>=7) min(size*1.87f,w*.91f)
                                 else min(size*1.24f,w*.63f)
            val top = max(head,base-portraitHeight*.94f)
            for (i in listOf(0,2,1)) {
                val x=w/2+(i-1)*spacing
                if(day>=7) art.original.actor(c,actors[i],x,top,portraitHeight)
                else art.portrait(c,actors[i],x,top,portraitHeight)
            }
        }
        if(room=="rain" || room=="station") {
            pen.color = 0x65d4ecff
            pen.strokeWidth = density*.8f
            for(i in 0..79) {
                val x=(i*127.31f*density)%w
                val y=(i*i*31.7f*density)%h
                c.drawLine(x,y,x-3*density,y+(6+i%10)*density,pen)
            }
        }
        if(day>=5 && actor=="os" && !safety) {
            pen.color=0x491dfbd9
            for (i in 0 until 6) {
                val y=(i*131f+13f)*density%max(base,1f)
                c.drawRect(0f,y,w,y+density,pen)
            }
        }
        shade(c,0f,0f,0f,min(base*.36f,105*density),0x970b1528.toInt(),0x00091323)
        shade(c,0f,base*.74f,0f,limit,0x0010192e,ink)
    }
}
