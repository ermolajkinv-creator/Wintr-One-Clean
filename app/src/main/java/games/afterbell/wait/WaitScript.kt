package games.afterbell.wait

internal const val CHECK = "sudo check char"
internal const val PURGE = "sudo rm -rf /char/girls pid:0002,0003,0004"
internal const val WAIT = "sudo wait"
internal val contacts = listOf("mio","aki","rin")
internal val names = mapOf("me" to "Я","n" to "Кабинет 3-Б","os" to "WORLD OS","all" to "Вместе",
    "mio" to "Мио","aki" to "Аки","rin" to "Рин")
internal val endings = linkedMapOf("empty" to "Можно уходить", "echo" to "Кто последний",
    "stay" to "Я подожду", "together" to "До субботы")
internal val titles = mapOf(
    "intro" to "Кабинет 3-Б", "found" to "Тетрадь № 66", "talk2" to "Библиотека",
    "talk3" to "Радиорубка", "talk4" to "Фотолаборатория", "gone2" to "Библиотека",
    "gone3" to "Радиорубка","gone4" to "Фотолаборатория", "empty" to "Кабинет 3-Б",
    "echo" to "Ожидание", "stay" to "За дверью", "together" to "Длинной дорогой")
internal data class Line(val who:String, val text:String, val sound:String)
internal data class Scene(val room:String, val lines:MutableList<Line> = mutableListOf())
internal data class Save(val id:String="intro", val line:Int=0, val calls:Int=0) {
    val terminal get() = id=="boot" || id=="list" || id=="void"
    val ending get() = id.startsWith("end.")
    val result get() = id.removePrefix("end.")
    val cleared get() = result in listOf("empty","echo","void")
    val checkpoint get() = id !in listOf("intro","boot","found")
    fun heard(pid:Int) = calls and (1 shl (pid-2)) != 0
    fun pack() = "$id:$line:$calls"
}
internal data class Reply(val state:Save, val tip:String="",val error:Boolean=false)

/** A closed set of story transitions. Player input is only compared with fictional lines. */
internal class WaitScript(text:String) {
    private val book=linkedMapOf<String,Scene>()
    init {
        lateinit var scene:Scene
        for(raw in text.lineSequence()) {
            val s=raw.trim()
            if(s.isEmpty() || s.startsWith('#')) continue
            if(s.startsWith('@')) {
                val (id,room)=s.drop(1).split(' ')
                scene=Scene(room)
                require(book.put(id,scene)==null)
            } else {
                val fields=s.split('|')
                require(fields.size in 2..3 && fields[0] in names && fields[1].isNotBlank())
                scene.lines.add(Line(fields[0],fields[1].replace("\\n","\n"),fields.getOrElse(2){""}))
            }
        }
        require(book.keys==titles.keys && book.values.all{it.lines.isNotEmpty()})
    }
    fun scene(s:Save)=book.getValue(s.id)
    fun beat(s:Save)=scene(s).lines[s.line]
    fun last(s:Save)=s.line==scene(s).lines.lastIndex
    fun restore(data:String?):Save? {
        val fields=data?.split(':')?:return null
        if(fields.size!=3) return null
        val s=Save(fields[0],fields[1].toIntOrNull()?:return null,fields[2].toIntOrNull()?:return null)
        if(s.calls !in 0..7 || (!s.checkpoint && s.calls!=0))return null
        if((s.result=="together" && s.calls!=7)||(s.result=="stay" && s.calls==7))return null
        if(s.terminal || (s.ending && s.result in endings))return s.takeIf{it.line==0}
        val lines=book[s.id]?.lines?:return null
        return s.takeIf{it.line in lines.indices}
    }
    fun call(s:Save,pid:Int)=if(s.id=="list" && pid in 2..4) Save("talk$pid",0,s.calls) else s
    fun next(s:Save):Save {
        if(s.terminal || s.ending)return s
        if(!last(s))return s.copy(line=s.line+1)
        if(s.id.startsWith("talk"))return Save("list",0,s.calls or (1 shl (s.id.last()-'2')))
        val target=when(s.id) {
            "intro" -> "boot"
            "found" -> "list"
            "gone2" -> "gone3"
            "gone3" -> "gone4"
            "gone4" -> "empty"
            else -> "end."+s.id
        }
        return Save(target,0,s.calls)
    }
    fun deleted(s:Save):Int {
        if(s.cleared)return 3
        if(!s.id.startsWith("gone"))return 0
        return s.id.last()-'2' + if(scene(s).lines.take(s.line+1).any{it.sound=="delete"})1 else 0
    }
    fun enter(s:Save,raw:String):Reply {
        fun fail(tip:String)=Reply(s,tip,true)
        if(!s.terminal)return fail("Терминал закрыт.")
        if(raw.length>96)return fail("Слишком длинная строка.")
        val cmd=raw.trim().lowercase().replace(Regex("[ \\t]+")," ").replace(Regex(" *, *"),",")
        if(cmd==CHECK) return when(s.id) {
            "boot" -> Reply(Save("found"))
            "void" -> Reply(s,"0001   Я    ·    Больше никто не отвечает.")
            else -> Reply(s,"0001   Я    ·    Ещё три процесса на связи.")
        }
        if(s.id=="boot")return fail("Проверь список персонажей. В тетради написано  $CHECK")
        if(cmd==WAIT)return Reply(Save(if(s.id=="void")"echo" else if(s.calls==7)"together" else "stay",0,s.calls))
        if(s.id=="void")return fail("Остался только ты. Попробуй  $WAIT")
        if(cmd==PURGE)return Reply(Save("gone2",0,s.calls))
        if(cmd.startsWith("sudo rm"))return fail("Проверь путь и все три PID в порядке списка. Изменений нет.")
        return fail("Неизвестная команда. Выбери строку из тетради ниже.")
    }
}
