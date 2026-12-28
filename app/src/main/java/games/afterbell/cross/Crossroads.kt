@file:Suppress("DEPRECATION")
package games.afterbell.cross

import android.app.Activity
import android.content.Context
import android.content.Intent

/** Only these six built-in destinations can ever be started from a desk. */
internal enum class ObjectOnDesk(val label:String, val game:String, val target:String, val souvenir:String) {
    BOARD("Шахматы","Rustfish","dev.rustfish.chess.MainActivity","На полях отпечаталась ладья. Крестообразная царапина на донце совсем как наша буква «т»."),
    RADIO("Радио","Север","dev.sever.polarnight.Game","В динамике хрустит снег. К ручке настройки примёрз билет на семёрку."),
    CAT("Котёнок","Котики","com.nachofarm.game.FarmActivity","Ставлю на подоконник блюдце. На обратной стороне написано «Вернуть в 3-Б»."),
    TAPE("Наушники","Говорящий Юлик","com.yulik.game.MainActivity","В самом конце кассеты слышно, как я безуспешно учу кота говорить «до завтра»."),
    PHONE("Телефон","Сигнал","games.signal.collection.MainActivity","Под крышкой телефона лежит негатив. На просвет видно окно нашего класса."),
    CASE("Кейс","Phone Case Simulator","com.phonesimulator.game.MainActivity","На бархатной подкладке остались вмятины. Прикладываю пальцы. Как раз моя рука.");

    fun story(episode:String,hidden:Int):String {
        if(hidden==7) return when(this) {
            BOARD -> "Три стула пустуют. Электронные часы всё ещё предлагают выбрать бота."
            RADIO -> "Из пустого динамика объявляют остановку. На стекле проступает иней."
            CAT -> "В классе снова двое. Второй, рыжий и голодный, тычется носом в ладонь."
            TAPE -> "В пустом классе кто-то повторяет за мной каждое слово. Юлик, это ты?"
            PHONE -> "Память пуста, но счётчик показывает один снимок. Попробую сравнить камеры."
            CASE -> "На замке три нуля и единица. В первый раз я знаю, чей это номер."
        }
        // One clue per chapter. The same object changes meaning across the story.
        return when(this) {
            BOARD -> when(episode) {
                "before" -> "До прогулки ещё целая партия. На спор играем за право выбрать дорогу домой."
                "school" -> "Белый конь уже вышел. Напротив меня кто-то аккуратно придвинул стул."
                "afterstory" -> "В переписке всплыла старая фотография доски. Доиграем ту партию?"
                else -> "Оба циферблата показывают 16:10. Если я сделаю ход, пойдёт ли время?"
            }
            RADIO -> when(episode) {
                "before" -> "На улице жара. А в приёмнике водитель просит стряхнуть снег с ботинок."
                "school" -> "Между объявлениями о пропавших вещах — маршрут до Северного двора."
                "afterstory" -> "Вместо голосового сообщения играет радио. Последний автобус ещё на остановке."
                else -> "Из динамика доносится скрип колёсика. Кажется, я знаю, куда уехал стул."
            }
            CAT -> when(episode) {
                "before" -> "Вот кто каждое утро снимает крышку с бидона. Проводить его на ферму?"
                "school" -> "Рыжий забрался на тетрадь. Под лапой — план фермы с отпечатком вместо печати."
                "afterstory" -> "Получено фото котёнка. На ошейнике вместо адреса нарисован маленький домик."
                else -> "У двери цепочка мокрых следов. Котёнок знает короткий путь на ферму."
            }
            TAPE -> when(episode) {
                "before" -> "Запишем на кассету свой тайный пароль. Лишь бы Юлик снова его не разболтал."
                "school" -> "На кассете с диктантом мяукают. Хочу услышать, что Юлик запомнил ещё."
                "afterstory" -> "Длительность записи — три секунды. Этого Юлику хватит, чтобы передразнить меня."
                else -> "В наушниках мяукнули два раза коротко и один раз длинно. Юлик выучил наш стук."
            }
            PHONE -> when(episode) {
                "before" -> "Отпечатались сразу два летних кадра. Сравню камеры и найду, каким телефоном мы снимали."
                "school" -> "На снимке из класса виден блик. Если сравнить две камеры, можно разглядеть, что за ним."
                "afterstory" -> "Из чата выгрузились два почти одинаковых фото. Сравню камеры на старом телефоне."
                else -> "На двух снимках разное время. Телефон предлагает сравнить камеры."
            }
            CASE -> when(episode) {
                "before" -> "Условились спрятать здесь по одной вещи до конца лета. Кто-то подменил замок."
                "school" -> "В бюро находок лежит мой ключ. Он подходит к фиолетовому кейсу."
                "afterstory" -> "Мне пришла посылка. На наклейке вместо адреса — номер нашего класса."
                else -> "Под крышкой что-то перекатывается. На бирке знакомый номер тетради — 66."
            }
        }
    }

    fun memory(result:String,opponent:String):String = when(this) {
        BOARD -> {
            val name=when(opponent){"mio"->"Мио";"aki"->"Аки";"rin"->"Рин";"yuna"->"Юна";else->"Бот"}
            when(result) {
                "win" -> "Я выиграл! На краю парты мелом выведено «Я — 1, $name — 0»."
                "loss" -> "$name забирает партию. Я прячу в карман записку с ходом для реванша."
                "draw" -> "Ничья. На листке две половинки очка. Если сложить его, они совпадут."
                else -> souvenir
            }
        }
        RADIO -> if(result=="found") "От остановки до парты тянется мокрый след. В руке всё ещё синий карандаш." else souvenir
        PHONE -> if(result=="photo") "В отражении узнаю собственный локоть. До этого кадра я был уверен, что держал камеру обеими руками." else souvenir
        CASE -> if(result=="unboxed") "На карандаше из кейса вырезаны две буквы. Ставлю его поперёк доски. Теперь мой ход." else souvenir
        CAT -> if(result=="portrait") "На обороте кошачьего портрета дата нашего первого сентября. Котёнок тогда ещё не родился." else souvenir
        TAPE -> if(result=="answer") "Юлик повторил «А то!» с такой важностью, что я чуть не уронил наушники." else souvenir
    }
}

object Crossroads {
    internal const val NOTES="sudo.desk.notes"
    internal const val OUTCOME="sudo.outcome"
    internal fun item(place:String) = when(place) {
        "radio","station","rain","wagon","blue","aki","north" -> ObjectOnDesk.RADIO
        "green","hill","yard","nurse","pool","shore" -> ObjectOnDesk.CAT
        "theatre","gym","hall","sunset","red" -> ObjectOnDesk.TAPE
        "photo","phone","plan","rin" -> ObjectOnDesk.PHONE
        "server","lockers","shop","lobby","end" -> ObjectOnDesk.CASE
        else -> ObjectOnDesk.BOARD
    }
    fun label(place:String)=item(place).label
    fun open(from:Activity,episode:String,place:String,hidden:Int=0) {
        from.startActivity(Intent(from,DeskActivity::class.java).putExtra("episode",episode)
            .putExtra("place",place).putExtra("hidden",hidden and 7))
    }
    internal fun game(from:Activity,objectOnDesk:ObjectOnDesk)=
        Intent().setClassName(from,objectOnDesk.target).putExtra("sudo.desk",true)
    fun north(from:Activity,mode:String,request:Int) {
        from.startActivityForResult(game(from,ObjectOnDesk.RADIO).putExtra("sudo.sever",mode),request)
    }
    internal fun record(from:Context,item:ObjectOnDesk,result:String,opponent:String):String {
        val note=item.memory(result,opponent)
        val prefs=from.getSharedPreferences(NOTES,Context.MODE_PRIVATE)
        // Do not lose a completed encounter by backing out on a later visit.
        val edit=prefs.edit()
        if(result.isNotEmpty() || !prefs.contains(item.name))edit.putString(item.name,note)
        if(item==ObjectOnDesk.BOARD && opponent in listOf("mio","aki","rin","yuna") && result in listOf("win","draw","loss"))
            edit.putString("match.$opponent",result)
        edit.apply()
        return note
    }
    /** Only the last result with this character, in her perspective. No user text or other saves. */
    fun match(from:Context,id:String):String? = when(from.getSharedPreferences(NOTES,Context.MODE_PRIVATE).getString("match.$id",null)) {
        "win" -> "В вашей последней шахматной партии победил твой друг, ты проиграла."
        "loss" -> "В вашей последней шахматной партии ты выиграла у своего друга."
        "draw" -> "Последняя шахматная партия с другом закончилась вничью."
        else -> null
    }
    fun forgetMatch(from:Context,id:String) {
        from.getSharedPreferences(NOTES,Context.MODE_PRIVATE).edit().remove("match.$id").apply()
    }
    fun northReturn(from:Context,mode:String,data:Intent?) {
        val completed=data?.getStringExtra(OUTCOME)=="found"
        record(from,ObjectOnDesk.RADIO,if(completed)"found" else "","")
        if(completed)from.getSharedPreferences(NOTES,Context.MODE_PRIVATE).edit().putBoolean("chair.$mode",true).apply()
    }
    fun found(from:Context,mode:String)=from.getSharedPreferences(NOTES,Context.MODE_PRIVATE).getBoolean("chair.$mode",false)
}
