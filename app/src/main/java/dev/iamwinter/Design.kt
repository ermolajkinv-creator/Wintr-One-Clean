package dev.iamwinter
import dev.wintr.suite.R

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.semantics.*
import kotlin.random.Random

val Ink=Color(0xFF0B1018)
val CardBg=Color(0xFF151D29)
val Light=Color(0xFFF2F6FC)
val Muted=Color(0xFFA3B2C7)
val Mint=Color(0xFF82EBDB)
val Sea=Color(0xFF283949)
val Line=Color(0xFF293544)
val Peach=Color(0xFFFFB49E)
val Palette=darkColorScheme(primary=Mint,onPrimary=Ink,surface=CardBg,onSurface=Light,
    background=Ink, onBackground=Light,surfaceContainerHigh=CardBg,surfaceContainer=CardBg,
    onSurfaceVariant=Muted,outline=Sea,secondary=Mint,secondaryContainer=Sea)
val Round=RoundedCornerShape(22.dp)
val Soft=RoundedCornerShape(14.dp)
private val icons=mapOf(
    "snow" to "M12 2V22 M9 4L12 7L15 4 M9 20L12 17L15 20 M3 7L21 17 M3 11L8 10L7 5 M21 13L16 14L17 19 M3 17L21 7 M7 19L8 14L3 13 M17 5L16 10L21 11",
    "phone" to "M8 2H16Q19 2 19 5V19Q19 22 16 22H8Q5 22 5 19V5Q5 2 8 2 M11 18H13",
    "server" to "M5 3H19Q21 3 21 5V8Q21 10 19 10H5Q3 10 3 8V5Q3 3 5 3 M5 14H19Q21 14 21 16V19Q21 21 19 21H5Q3 21 3 19V16Q3 14 5 14 M7 6.5H7.2 M7 17.5H7.2",
    "tools" to "M4 3H9V9H3V4Z M15 3H21V9H15Z M3 15H9V21H3Z M15 18H21 M18 15V21",
    "note" to "M6 3H18Q21 3 21 6V15L15 21H6Q3 21 3 18V6Q3 3 6 3 M15 21V15H21 M8 8H16 M8 12H12",
    "pulse" to "M2 12H7L10 4L14 20L17 12H22",
    "copy" to "M8 10Q8 8 10 8H19Q21 8 21 10V19Q21 21 19 21H10Q8 21 8 19Z M15 4V3H5Q3 3 3 5V15H4",
    "wifi" to "M2 8Q12 -1 22 8 M5 12Q12 5 19 12 M8 16Q12 12 16 16 M12 20H12.2",
    "globe" to "M12 2A10 10 0 1 1 11.99 2 M12 2C6 7 6 17 12 22C18 17 18 7 12 2 M2 12H22",
    "calc" to "M7 2H17Q20 2 20 5V19Q20 22 17 22H7Q4 22 4 19V5Q4 2 7 2 M8 7H16 M8 12H8.1 M12 12H12.1 M16 12H16.1 M8 17H8.1 M12 17H12.1 M16 17H16.1",
    "zap" to "M14 2L4 14H11L10 22L20 10H13Z",
    "info" to "M12 2A10 10 0 1 1 11.99 2 M9 9Q9 6 12 6Q15 6 15 9C15 12 12 11 12 14 M12 17H12.1",
    "key" to "M15 14A6 6 0 1 0 10 9L3 16V21H8V18H11Z M16 8H16.2",
    "power" to "M12 2V11 M6 6A9 9 0 1 0 18 6",
    "arrow" to "M9 5L16 12L9 19","down" to "M5 9L12 16L19 9",
    "plus" to "M4 12H20 M12 4V20","tick" to "M4 12L10 18L20 6",
    "close" to "M6 6L18 18 M6 18L18 6","search" to "M10 3A7 7 0 1 1 9.99 3 M15 15L21 21",
    "trash" to "M4 6H20 M9 6V3H15V6 M6 6L7 21H17L18 6 M10 10V17 M14 10V17"
)
@Composable fun Glyph(name:String,color:Color=Light,size:Int=21){
    val p=remember(name){PathParser().parsePathString(icons.getValue(name)).toPath()}
    Canvas(Modifier.size(size.dp)){
        scale(this.size.width/24f, pivot=Offset.Zero){ drawPath(p,color,style=Stroke(1.8f,cap=StrokeCap.Round,join=StrokeJoin.Round)) }
    }
}
@Composable fun IconKey(name:String,label:String,onClick:()->Unit){
    IconButton(onClick=onClick,modifier=Modifier.semantics{contentDescription=label}){Glyph(name,Muted)}
}
@Composable fun Panel(mod:Modifier=Modifier,content:@Composable ColumnScope.()->Unit) {
    Column(mod.fillMaxWidth().clip(Round).background(CardBg).border(1.dp,Line,Round).padding(18.dp),content=content)
}
@Composable fun Title(s:String){Text(s,color=Light,fontWeight=FontWeight.Bold,fontSize=20.sp)}
@Composable fun Body(s:String,mod:Modifier=Modifier,color:Color=Muted){
    Text(s,mod,color=color,fontSize=14.sp,lineHeight=20.sp)
}
@Composable fun Gap(n:Int=12){Spacer(Modifier.size(n.dp))}
@Composable fun MainButton(label:String,icon:String,enabled:Boolean=true,active:Boolean=false,click:()->Unit){
    Button(onClick=click,enabled=enabled,shape=Soft,colors=ButtonDefaults.buttonColors(
        containerColor=if(active)Color(0xFF213346) else Mint,contentColor=if(active)Light else Ink),
        modifier=Modifier.fillMaxWidth().heightIn(min=52.dp)) {
        Glyph(icon,LocalContentColor.current,19);Gap(9)
        Text(label,fontSize=16.sp,fontWeight=FontWeight.SemiBold)
    }
}
@Composable fun PolarSky(on:Boolean,mod:Modifier){
    Canvas(mod){
        val w=size.width;val h=size.height
        drawRect(Brush.linearGradient(listOf(Color(0xFF192F48),Color(0xFF142136),Color(0xFF1F3850))))
        drawRect(Brush.radialGradient(listOf((if(on)Mint else Color(0xFF6D88FF)).copy(alpha=.36f),Color.Transparent),Offset(w*.83f,h*.38f),w*.48f))
        val r=Random(72)
        repeat(75){drawCircle(Light.copy(alpha=.2f+r.nextFloat()*.52f),(.35f+r.nextFloat()*.55f).dp.toPx(),Offset(w*r.nextFloat(),h*r.nextFloat()*.6f))}
        val center=Offset(w*.81f,h*.33f)
        val rad=minOf(h*.15f,w*.095f)
        for(i in 1..3) drawCircle(Mint.copy(alpha=if(on).27f else .14f),rad*i*.87f,center, style=Stroke(1.dp.toPx()))
        drawCircle(if(on)Mint else Color(0xFFC5DCFA),rad*.7f,center)
        for(i in 0..2) {
            val x=(i-1)*.84f
            drawCircle(Mint,2.4.dp.toPx(),center+Offset(x*rad,rad*listOf(-1.52f,.87f,.23f)[i]))
        }
        fun ridge(c:Color, vararg points:Float){
            val p=Path().apply{
                moveTo(w*points[0],h*points[1])
                for(i in points.indices step 2)lineTo(w*points[i],h*points[i+1])
                if(points[0]==0f){lineTo(w,h);lineTo(0f,h)};close()
            }
            drawPath(p,c)
        }
        ridge(Color(0xFF385673),0f,.65f,.14f,.5f,.28f,.61f,.48f,.44f,.56f,.5f,.75f,.29f,.92f,.51f,1f,.42f)
        ridge(if(on) Color(0xFF84C6C9) else Color(0xFF90ABC6),.54f,.52f,.75f,.29f,.91f,.5f,.78f,.42f,.74f,.46f,.72f,.408f,.65f,.48f)
        ridge(Color(0xFF253E59),0f,.59f,.16f,.64f,.35f,.48f,.52f,.61f,.61f,.52f,.69f,.58f,.92f,.41f,1f,.5f)
        ridge(Color(0xFF17283D),0f,.55f,.15f,.64f,.28f,.58f,.59f,.71f,.86f,.57f,1f,.62f)
        drawRect(Brush.verticalGradient(listOf(Color.Transparent,Color(0xFF121E30)),h*.53f,h))
    }
}
