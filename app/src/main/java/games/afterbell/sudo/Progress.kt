package games.afterbell.sudo

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

private fun JSONObject.str(key:String)=if(isNull(key))"" else optString(key)
private fun JSONObject.array(key:String):List<String>{
    val arr=optJSONArray(key)?:return emptyList()
    return List(arr.length()){arr.getString(it)}
}
private fun State.encode():JSONObject=JSONObject().apply {
    put("chapterVersion",2)
    put("node",node);put("i",i);put("run",run);put("prev",prev)
    put("power",power);put("opened",opened);put("restored",restored)
    put("kept",kept);put("photo",photo);put("note",note);put("tape",tape)
    put("wrong",wrong);put("stageDone",stageDone)
    put("keys",JSONObject(keys));put("removed",JSONArray(removed))
    if(phoneNode!="")put("returnTo",JSONObject().put("node",phoneNode).put("i",phoneIndex))
    put("history",JSONArray(history.map{JSONObject().put("who",it.who).put("text",it.text)}))
    put("logs",JSONArray(logs.map{JSONObject().put("cmd",it.first).put("msg",it.second)}))
}
class Progress(private val prefs:SharedPreferences, val book:Book){
    private val data=runCatching{JSONObject(prefs.getString("progress","")!!)}.getOrDefault(JSONObject())
    var runs=data.optInt("runs")
    var last=data.str("last")
    val found=data.array("found").toMutableSet()
    val eggs=data.array("eggs").toMutableSet()
    var sound=data.optBoolean("sound",true)
    var calm=data.optBoolean("calm")
    var speed=data.optInt("speed",1).coerceIn(0,2)
    var saved=restore(data.optJSONObject("save"))
    var checkpoint=restore(data.optJSONObject("checkpoint"))?.encode()
    fun restore(o:JSONObject?):State? {
        o?:return null
        val version=o.optInt("chapterVersion")
        val s=State(o.str("node"),o.optInt("i"),o.optInt("run",1),o.str("prev"),
            o.optBoolean("power"),o.optBoolean("opened"),o.optBoolean("restored"),
            o.str("kept"),o.optBoolean("photo"),o.optBoolean("note"),o.optBoolean("tape"),
            o.optInt("wrong"),o.optBoolean("stageDone"))
        if(s.node !in book.scenes)return null
        for(k in listOf("mio","aki")){
            val key=o.optJSONObject("keys")?.str(k)
            if(!key.isNullOrEmpty())s.keys[k]=key
        }
        s.removed.addAll(o.array("removed"))
        fun migrate(node:String,i:Int):Pair<String,Int>{
            val legacy=version<2 && i>0 && node in listOf("quiet","air","print")
            val scene=book.scene(s.copy(node=if(legacy)node+"Old" else node))
            val idx=when {
                legacy -> i-1
                version==0 -> scene.lines.indexOfFirst { it.legacy==i }.takeIf{it>=0}?:i
                else -> i
            }
            return scene.id to idx.coerceIn(scene.lines.indices)
        }
        val loc=migrate(s.node,s.i)
        s.node=loc.first;s.i=loc.second
        o.optJSONObject("returnTo")?.let {
            if(it.str("node") in book.scenes){
                val back=migrate(it.str("node"),it.optInt("i"))
                s.phoneNode=back.first;s.phoneIndex=back.second
            }
        }
        // Only keep transcripts written for the current edition of the story.
        if(version>=2){
            o.optJSONArray("history")?.let { a -> repeat(a.length()){val r=a.getJSONObject(it);s.history+=Line(r.str("who"),r.str("text"))} }
            o.optJSONArray("logs")?.let { a -> repeat(a.length()){val r=a.getJSONObject(it);s.logs+=r.str("cmd") to r.str("msg")} }
        }
        return s
    }
    fun record(e:Engine) {
        val s=e.s
        if(s.ending.isNotEmpty()){
            found+=s.ending;last=s.ending;saved=null
        }else{
            saved=s
            if(e.choices.isNotEmpty() || e.knock)checkpoint=s.encode()
        }
        write()
    }
    fun write(){
        data.put("runs",runs).put("last",last).put("sound",sound).put("calm",calm).put("speed",speed)
            .put("found",JSONArray(found)).put("eggs",JSONArray(eggs))
            .put("save",saved?.encode()).put("checkpoint",checkpoint)
        prefs.edit().putString("progress",data.toString()).apply()
    }
}
