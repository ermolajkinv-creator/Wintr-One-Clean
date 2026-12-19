package dev.iamwinter
import dev.wintr.suite.R

import java.math.BigDecimal
import java.math.MathContext
import java.security.MessageDigest
import java.time.*
import java.time.temporal.ChronoUnit
import java.util.UUID

/** Small decimal grammar. Nothing is evaluated as script or passed to the OS. */
class Arithmetic(source:String){
    private val expr=source.replace(',','.').replace('×','*').replace('÷','/').replace('−','-')
    private var i=0
    private val mc=MathContext.DECIMAL128
    private fun take(c:Char):Boolean{
        while(i<expr.length && expr[i].isWhitespace())i++
        if(expr.getOrNull(i)!=c)return false
        i++;return true
    }
    private fun value():BigDecimal {
        val sign=if(take('-'))-1 else {take('+');1}
        val x=if(take('('))sum().also{require(take(')'))} else {
            val a=i
            while(i<expr.length && (expr[i].isDigit()||expr[i]=='.'))i++
            expr.substring(a,i).toBigDecimal(mc)
        }
        return if(sign<0)x.negate() else x
    }
    private fun product():BigDecimal {
        var n=value()
        while(true) n=when {
            take('*')->n.multiply(value(),mc)
            take('/')->n.divide(value(),mc)
            else->return n
        }
    }
    private fun sum():BigDecimal {
        var n=product()
        while(true)n=when{
            take('+')->n.add(product(),mc)
            take('-')->n.subtract(product(),mc)
            else->return n
        }
    }
    fun result():String=try {
        require(expr.length<=160)
        sum().also{require(i==expr.length)}.stripTrailingZeros().toPlainString()
    }catch (_:Exception){throw UserError("Проверьте выражение и деление на ноль")}
}

fun utilityTools()=listOf(
    Tool("calculator","Калькулятор",Group.UTILS,"Десятичные числа, + − × ÷ и скобки.",
        listOf(Arg("expression","Например (12 + 8) / 5",limit=160))){Arithmetic(it.s("expression")).result()},
    Tool("time_now","Мировое время",Group.UTILS,"Дата и время телефона или выбранного часового пояса.",
        listOf(Arg("zone","Например Europe/Moscow или Asia/Tokyo",false))){
        try{ZonedDateTime.now(ZoneId.of(it.s("zone",ZoneId.systemDefault().id))).withNano(0).toString()}
        catch(_:Exception){throw UserError("Нужен часовой пояс IANA, например Europe/Moscow")}
    },
    Tool("days_between","Разница дат",Group.UTILS,"Число дней между датами в формате ГГГГ-ММ-ДД.",
        listOf(Arg("from","Первая дата"),Arg("to","Последняя дата"))){
        try{ChronoUnit.DAYS.between(LocalDate.parse(it.s("from")),LocalDate.parse(it.s("to"))).toString()}
        catch(_:Exception){throw UserError("Введите даты в формате ГГГГ-ММ-ДД")}
    },
    Tool("convert_units","Единицы измерения",Group.UTILS,"Длина (m, km, cm, in, ft, mi), масса (kg, g, lb), данные (GB, GiB, MB, MiB), температура (C, F, K).",
        listOf(Arg("value","Число"),Arg("from","Исходная единица"),Arg("to","Результат в единицах"))){
        val x=it.s("value").replace(',','.').toDoubleOrNull()?.takeIf{n->n.isFinite()}?:throw UserError("Введите число")
        val from=it.s("from").lowercase()
        val to=it.s("to").lowercase()
        val units=listOf(mapOf("m" to 1.0,"km" to 1000.0,"cm" to 0.01,"in" to 0.0254,"ft" to 0.3048,"mi" to 1609.344),
            mapOf("kg" to 1.0,"g" to 0.001,"lb" to 0.45359237), mapOf("gb" to 1e9,"gib" to 1073741824.0,"mb" to 1e6,"mib" to 1048576.0),
            mapOf("c" to 1.0,"k" to 1.0,"f" to 5.0/9))
        val scale=units.find{m->from in m && to in m}?:throw UserError("Проверьте единицы измерения")
        fun offset(u:String)=when(u){"f"->32.0;"k"->273.15;else->0.0}
        val answer=(x-offset(from))*scale.getValue(from)/scale.getValue(to)+offset(to)
        if(!answer.isFinite())throw UserError("Слишком большое число")
        BigDecimal.valueOf(answer).round(MathContext(12)).stripTrailingZeros().toPlainString()+" "+it.s("to")
    },
    Tool("text_stats","Статистика текста",Group.UTILS,"Посчитать символы, слова и строки.",
        listOf(Arg("text","Текст",limit=12000))){
        val t=it.getString("text")
        "Символов ${t.codePointCount(0,t.length)}, слов ${t.trim().split(Regex("\\s+")).size}, строк ${t.lines().size}"
    },
    Tool("sha256","SHA-256",Group.UTILS,"Хеш текста UTF-8 на устройстве.",listOf(Arg("text","Текст",limit=12000))){
        MessageDigest.getInstance("SHA-256").digest(it.getString("text").toByteArray()).joinToString(""){b->"%02x".format(b)}
    },
    Tool("new_uuid","Новый UUID",Group.UTILS,"Случайный идентификатор UUID v4."){UUID.randomUUID().toString()}
)
