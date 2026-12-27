package games.afterbell.sudo

import android.content.Context
import android.media.*
import android.net.Uri
import java.io.File

class Audio(private val ctx:Context){
    private val attr=AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build()
    private val pool=SoundPool.Builder().setMaxStreams(6).setAudioAttributes(attr).build()
    private val samples=mutableMapOf<String,Int>()
    private var ambient=0
    private var current=""
    private var player:MediaPlayer?=null
    private val custom=File(ctx.filesDir,"sudo.ringtone")
    val imported get()=custom.isFile
    var enabled=true
    var calm=false
    init {
        pool.setOnLoadCompleteListener { _,id,status ->
            if(status==0 && samples[current]==id && ambient==0 && enabled)loop()
        }
        for(name in ctx.assets.list("sudo/fx").orEmpty())ctx.assets.openFd("sudo/fx/"+name).use {
            samples[name.substringBefore(".")]=pool.load(it,1)
        }
    }
    fun hit(name:String){
        if(!enabled)return
        val id=samples[name]?:return
        val gain=if(calm || name=="shock").42f else .78f
        pool.play(id,gain,gain,2,0,1f)
    }
    private fun loop(){
        ambient=pool.play(samples[current]?:return,.33f,.33f,1,-1,1f)
    }
    fun room(name:String){
        val id=when(name){
            "sunset","pool","station","wagon" -> "surf"
            "cover","library","class","blue","green","red","end" -> "rain"
            else -> "hum"
        }
        if(!enabled){stop();return}
        if(current==id && ambient!=0)return
        if(ambient!=0)pool.stop(ambient)
        current=id;loop()
    }
    private fun prepare(file:File?):MediaPlayer{
        val p=MediaPlayer()
        try {
            p.setAudioAttributes(attr)
            if(file!=null) p.setDataSource(file.path)
            else ctx.assets.openFd("sudo/art/call.mp3").use {p.setDataSource(it.fileDescriptor,it.startOffset,it.length)}
            p.prepare()
            return p
        } catch(e:Exception){p.release();throw e}
    }
    fun ring(){
        if(!enabled || player!=null)return
        player=runCatching { prepare(custom.takeIf{it.isFile}) }.getOrElse {runCatching{prepare(null)}.getOrNull()}
        player?.apply {isLooping=true;setVolume(.55f,.55f);start()}
    }
    fun silence(){player?.release();player=null}
    fun stop(){
        silence()
        pool.autoPause()
        if(ambient!=0)pool.stop(ambient)
        ambient=0;current=""
    }
    fun release(){stop();pool.release()}
    fun forget(){silence();custom.delete()}
    fun selectFile(uri:Uri){
        require(uri.scheme=="content")
        val tmp=File.createTempFile("ring",".audio",ctx.cacheDir)
        try {
            ctx.contentResolver.openInputStream(uri)!!.use { input ->
                tmp.outputStream().use { out ->
                    val b=ByteArray(8192)
                    var size=0
                    while(true){
                        val n=input.read(b)
                        if(n<0)break
                        size+=n
                        require(size<=15*1024*1024)
                        out.write(b,0,n)
                    }
                }
            }
            val p=prepare(tmp)
            try { require(p.duration>0 && p.trackInfo.any{it.trackType==MediaPlayer.TrackInfo.MEDIA_TRACK_TYPE_AUDIO}) }
            finally {p.release()}
            check(tmp.renameTo(custom))
        }finally{tmp.delete()}
    }
}
