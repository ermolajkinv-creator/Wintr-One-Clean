package games.afterbell.sudo

data class Line(val who:String, val text:String, val sound:String="", val actor:String="", val room:String="", val legacy:Int?=null)
data class Action(val id:String, val label:String, val tone:String="")
data class Ending(val title:String, val story:String, val art:String, val clue:String)
data class Secret(val cmd:String, val label:String, val clue:String)
class Scene(val id:String, val room:String, val condition:String) {
    val lines = mutableListOf<Line>()
    val choices = mutableListOf<Action>()
    var next = ""
    var task = ""
    var dark = false
    var knock = false
    private val tests = condition.split(';').map { alternative ->
        alternative.split(',').filter { it.isNotEmpty() }.map { it.substringBefore('=') to it.substringAfter('=') }
    }
    fun matches(state:State) = tests.any { group -> group.all { state.value(it.first)==it.second } }
}

class Book(read:(String)->String) {
    val names = linkedMapOf<String,String>()
    val rooms = linkedMapOf<String,String>()
    val endings = linkedMapOf<String,Ending>()
    val secrets = linkedMapOf<String,Secret>()
    val scenes = linkedMapOf<String,MutableList<Scene>>()
    init {
        read("catalog").lineSequence().forEach {
            val p=it.split('|')
            when(p[0]){
                "name" -> names[p[1]]=p[2]
                "room" -> rooms[p[1]]=p[2]
                "ending" -> endings[p[1]]=Ending(p[2],p[3],p[4],p[5])
                "secret" -> secrets[p[1]]=Secret(p[2],p[3],p[4])
            }
        }
        for ((file,exit) in mapOf("original" to "", "ward" to "locker","pool" to "hub","stage" to "server","homes" to "")) {
            lateinit var scene:Scene
            for (raw in read(file).lineSequence()) {
                val row=raw.trim()
                if(row.isEmpty() || row.startsWith('#')) continue
                val body=row.drop(1)
                when(row[0]){
                    '@' -> {
                        val p=body.split(' ',limit=3)
                        scene=Scene(p[0],p[1],p.getOrElse(2){""})
                        scenes.getOrPut(p[0]){mutableListOf()}.add(scene)
                    }
                    '?' -> {
                        val p=body.split('|')
                        scene.choices+=Action(p[0],p[1],p.getOrElse(2){""})
                    }
                    '>' -> scene.next=if(body=="END")exit else body
                    '~' -> scene.task=body
                    '*' -> when(body){"knock"->scene.knock=true; "dark"->scene.dark=true}
                    else -> {
                        val p=row.split('|')
                        val actor=p.getOrNull(3).orEmpty().ifEmpty {
                            if(p[0] in listOf("mio","aki","rin"))p[0] else "none"
                        }
                        scene.lines+=Line(p[0],p[1].replace("\\n","\n"),p.getOrNull(2).orEmpty(),actor,
                            p.getOrNull(4).orEmpty(),p.getOrNull(5)?.toIntOrNull())
                    }
                }
            }
        }
    }
    fun scene(state:State) = scenes.getValue(state.node).first { it.matches(state) }
}

data class State(
    var node:String="wake", var i:Int=0, val run:Int=1, val prev:String="",
    var power:Boolean=false, var opened:Boolean=false, var restored:Boolean=false,
    var kept:String="", var photo:Boolean=false, var note:Boolean=false, var tape:Boolean=false,
    var wrong:Int=0, var stageDone:Boolean=false, var phoneNode:String="", var phoneIndex:Int=0,
    var ending:String="", val keys:MutableMap<String,String> = linkedMapOf(),
    val removed:MutableList<String> = mutableListOf(), val history:MutableList<Line> = mutableListOf(),
    val logs:MutableList<Pair<String,String>> = mutableListOf()
) {
    val pair get() = keys["mio"]=="friend" && keys["aki"]=="friend"
    val active get() = listOf("mio","aki")-removed.toSet()
    private fun bit(b:Boolean) = if(b)"1" else "0"
    fun value(test:String):String = when(test){
        "again" -> bit(run>1)
        "prevM" -> if(prev in listOf("quiet","unknown")) prev else if(run>1)"other" else "first"
        "prevA" -> if(prev=="air")prev else if(run>1)"other" else "first"
        "prevR" -> if(prev=="negative" || prev=="print")prev else "first"
        "mio","aki" -> bit(test in keys)
        "mf" -> bit(keys["mio"]=="friend")
        "af" -> bit(keys["aki"]=="friend")
        "pair" -> bit(pair)
        "removed" -> removed.firstOrNull()?:"-"
        "item" -> bit(kept.isNotEmpty())
        "kept" -> kept.ifEmpty{"-"}
        "photo" -> bit(photo)
        "note" -> bit(note)
        "tape" -> bit(tape)
        "wrong" -> bit(wrong>0)
        else -> error("Unknown condition "+test)
    }
}

data class Reply(val text:String="", val mode:String="", val secret:String="")
class Engine(val book:Book, val s:State) {
    val scene get()=book.scene(s)
    val line get()=scene.lines[s.i].let { it.copy(text=it.text.replace("{run}",s.run.toString())) }
    val last get()=s.i==scene.lines.lastIndex
    val choices get()=if(last)scene.choices else emptyList()
    val knock get()=last && scene.knock
    val hint get()=if(!last)"Коснись экрана, чтобы дочитать сцену." else
        scene.task.ifEmpty { if(knock)"Повтори ритм Аки." else "Сделай выбор или открой терминал." }
    private fun go(target:String) {
        if(target=="@school"){s.power=true;s.wrong=0}
        if(target.startsWith('!')) { s.ending=target.drop(1);return }
        s.node=when {
            target=="@school" -> if(s.opened)"hub" else "deny"
            target=="server" && !s.stageDone -> {s.stageDone=true; "c01"}
            else -> target
        }
        s.i=0
        when(s.node){
            "stub","case" -> s.kept=s.node
            "desk" -> s.note=true
            "window04" -> s.photo=true
            "light" -> s.power=true
            "out" -> s.opened=true
            "choiceM" -> s.restored=true
            "dark" -> {s.power=false;s.wrong=0}
            "gotMF","gotMS","gotAF","gotAS" -> {
                s.keys[if(s.node[3]=='M')"mio" else "aki"]=if(s.node.endsWith('F'))"friend" else "taken"
                s.power=true
            }
            "tape" -> s.tape=true
        }
    }
    fun remember(){
        s.history+=line
        if(s.history.size>70)s.history.removeAt(0)
    }
    fun act(id:String="next"):Boolean {
        if(s.ending.isNotEmpty())return false
        when {
            id=="next" && !last -> {remember();s.i++}
            id=="next" && scene.next.isNotEmpty() -> {remember();go(scene.next)}
            knock && id in listOf("..-","bad") -> {
                remember()
                go(if(id=="..-")"choiceA" else if(++s.wrong>=3)"air" else "knocks")
            }
            id!="@shell" && choices.any { it.id==id } -> {
                remember()
                if(id=="@hangup") {
                    s.node=s.phoneNode.ifEmpty{"wake"};s.i=s.phoneIndex
                    s.phoneNode=""; s.phoneIndex=0
                } else go(id)
            }
            else -> return false
        }
        return true
    }
    fun commands()=buildList {
        if(last) when(s.node){
            "wake" -> add(Action("sudo power on","Подать питание"))
            "deny" -> add(Action("sudo unlock classroom","Отпереть 3-Б"))
            "library" -> add(Action("sudo restore","Вернуть ответы"))
            "develop" -> add(Action("sudo develop 04","Проявить кадр 04"))
            "radio","hide" -> add(Action("sudo power off","Погасить свет"))
            "console" -> {
                if(!s.tape && s.removed.isEmpty())add(Action("sudo play","Прослушать архив"))
                if(s.tape && s.pair && s.removed.isEmpty())add(Action("sudo revoke admin","Отказаться от прав"))
                for(k in s.active)add(Action("sudo delete "+k,"Удалить профиль "+book.names[k],"red"))
            }
        }
        if(s.opened && s.power){
            if(s.removed.isEmpty())add(Action("sudo cameras","Камеры школы"))
            for(k in s.active)if(k !in s.keys)add(Action("sudo locate "+k,"Найти "+book.names[k]))
        }
        add(Action("status","Статус сети"))
        add(Action("sudo world reset","Перезапустить мир","red"))
    }
    // Only the fictional school state can be changed by this interpreter.
    fun command(input:String,confirmed:Boolean=false,answer:Boolean=true):Reply {
        val code=input.trim().lowercase().replace(Regex("\\s+")," ")
        val available=commands()
        fun move(target:String,text:String="",egg:String=""):Reply{
            remember();go(target)
            return Reply(text,"move",egg)
        }
        if(s.ending.isNotEmpty())return Reply("Сеанс завершён.")
        if(code=="samsung galaxy s3" || Regex("((samsung )?(galaxy )?)z ?fold ?8 ultra").matches(code)){
            val id=if(code.endsWith("s3"))"s3" else "fold"
            if(!answer)return Reply("Входящий вызов","phone",id)
            if(s.phoneNode.isEmpty()){s.phoneNode=s.node;s.phoneIndex=s.i}
            return move(id+"Call","Входящий вызов",id)
        }
        when(code){
            "help","?" -> return Reply(available.joinToString("\n"){it.id+" · "+it.label})
            "clear" -> return Reply(mode="clear")
            "sudo rm -rf /" -> return if(confirmed)move("eraseWorld","Завершение симуляции.","root")
                else Reply("Стереть мир этой игры? Телефон, концовки и секреты останутся целы.","confirm")
            "67" -> return Reply("Шкафчик 67. Рин оставила записку. «Я не забыла номер. Даже когда кончились все остальные воспоминания». Попробуй cat 04.",secret="67")
            "whoami" -> return Reply("YOU   /   Цикл "+s.run+". Ты сел в поезд пять лет назад. Проверь date.",secret="whoami")
            "date" -> return Reply("Последний день каникул. Сегодня снова вчера. Посмотри каталог через ls.",secret="date")
            "ls" -> return Reply("MIO/   AKI/   04   67   train.wav\nЧтение кадра — cat 04\nКонец симуляции — sudo rm -rf /",secret="ls")
            "cat 04" -> return Reply(if(s.photo)"Рин, на обороте. «Ты сфотографировал меня в окне. Значит, когда я отвернулась, ты тоже меня искал»." else "Кадр 04 не проявлен. Найди Рин в фотолаборатории.",secret="photo")
            "status" -> return Reply(if(s.node=="purge")"YOU   /   UNKNOWN" else
                "Цикл "+s.run+"   /   "+(if(s.power)"Сеть включена" else "Без питания")+"\nНоутбуки "+s.keys.size+"/2   ·   YOU  "+s.active.joinToString("  ").uppercase())
        }
        if(code=="sudo play" || code.startsWith("sudo play ")){
            if(!last || s.node!="console" || s.removed.isNotEmpty() || s.tape)return Reply("Архив закрыт.")
            if(code=="sudo play")return Reply("Введи четыре цифры. Сначала часы, потом минуты.","code")
            return if(Regex("sudo play 23[: ]?47").matches(code))move("tape","Кассета 03   /   PLAY")
                else Reply("Не тот код. Ключ Мио, затем ключ Аки.","code")
        }
        val action=available.find { it.id==code } ?: return Reply(when {
            code.startsWith("sudo delete") -> "Нужны оба ноутбука и серверная."
            code=="sudo revoke admin" -> "Нужны запись и согласие обеих владелиц."
            else -> "Недоступно. Проверь журнал или введи help."
        })
        if(action.tone=="red" && !confirmed)return Reply(action.label+"? Это изменит текущий цикл.","confirm")
        return when(code){
            "sudo world reset" -> move("reset")
            "sudo power on" -> move("light")
            "sudo unlock classroom" -> move("out")
            "sudo restore" -> move("choiceM")
            "sudo develop 04" -> move("window04")
            "sudo power off" -> move("dark")
            "sudo cameras" -> Reply("Видеопоток открыт.","cameras")
            "sudo locate mio" -> Reply("02   Библиотека. Правка текста. Восстановление — sudo restore.")
            "sudo locate aki" -> Reply("03   Радиорубка. В темноте Аки узнаёт друзей по стуку.")
            "sudo revoke admin" -> move("free")
            else -> {
                require(code.startsWith("sudo delete "))
                s.removed+=code.substringAfterLast(' ')
                move(if(s.removed.size==1)"deleted" else "purge")
            }
        }
    }
}
