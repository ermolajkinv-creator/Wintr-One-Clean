package dev.iamwinter
import dev.wintr.suite.R

import okhttp3.*
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.parser.Parser
import java.net.*
import java.util.concurrent.TimeUnit

fun String.enc():String=URLEncoder.encode(this,"UTF-8")
fun JSONObject.s(key:String,default:String="")=optString(key,default).trim()
fun JSONArray.rows()=(0 until length()).mapNotNull{optJSONObject(it)}
fun lang(q:String)=if(q.any{it in 'А'..'я' || it=='ё' || it=='Ё'})"ru" else "en"
fun publicAddress(ip:InetAddress):Boolean {
    if(ip.isLoopbackAddress || ip.isSiteLocalAddress || ip.isLinkLocalAddress ||
        ip.isAnyLocalAddress || ip.isMulticastAddress)return false
    val b=ip.address.map{it.toInt() and 255}
    if(b.size==16) return b[0] in 32..63 && !(b[0]==32 && (b[1]==2 || b[1]==1 && b[2] in 0..1))
    return b[0] in 1..223 && !(b[0]==100 && b[1] in 64..127) &&
        !(b[0]==198 && b[1] in 18..19) && !(b[0]==192 && b[1]==0)
}

object Internet {
    // Check the addresses that OkHttp actually connects to. No second resolution, proxies, or automatic redirects.
    private val http=OkHttpClient.Builder().proxy(Proxy.NO_PROXY)
        .dns(object:Dns {
            override fun lookup(hostname:String):List<InetAddress> =
                Dns.SYSTEM.lookup(hostname).filter(::publicAddress).ifEmpty{throw UnknownHostException("Not a public endpoint")}
        }).followRedirects(false).followSslRedirects(false).callTimeout(8,TimeUnit.SECONDS)
        .connectTimeout(4,TimeUnit.SECONDS).readTimeout(5,TimeUnit.SECONDS).build()
    // Honor the system proxy only for the built-in providers. Arbitrary pages
    // must use the DNS-checked client directly, including after redirects.
    private val providers=http.newBuilder().dns(Dns.SYSTEM).proxy(null).proxySelector(ProxySelector.getDefault()).build()
    fun stop()=http.dispatcher.cancelAll()

    fun safeUrl(address:String):HttpUrl {
        val u=address.toHttpUrlOrNull()?:throw UserError("Нужна полная ссылка HTTPS")
        if(!u.isHttps || u.port!=443 || u.username.isNotEmpty() || u.password.isNotEmpty() ||
            u.host.endsWith(".local") || u.host=="localhost" || '.' !in u.host || ':' in u.host ||
            u.host.matches(Regex("[0-9.]+")))throw UserError("Разрешены только общедоступные сайты HTTPS")
        return u
    }
    private fun get(address:String, page:Boolean=false):String {
        var url=safeUrl(address)
        val origin=url.host
        repeat(3){
            val req=Request.Builder().url(url).header("User-Agent","iamwinter/1.0 (Android; local MCP client)").build()
            val client=if(page || url.host!=origin)http else providers
            client.newCall(req).execute().use { res ->
                if(res.isRedirect) {
                    val target=res.header("Location")?.let {url.resolve(it)}?:throw UserError("Неверная переадресация")
                    url=safeUrl(target.toString())
                } else {
                    if(!res.isSuccessful || res.code==202) throw UserError("Сайт не выдал данные (HTTP ${res.code})")
                    val body=res.body?:throw UserError("Сайт вернул пустой ответ")
                    val bytes=body.byteStream().use { stream ->
                        val out=java.io.ByteArrayOutputStream()
                        val b=ByteArray(8192)
                        while(true) {
                            val count=stream.read(b)
                            if(count<0)break
                            if(out.size()+count>1_800_000) throw UserError("Страница больше 1,8 МБ")
                            out.write(b,0,count)
                        }
                        out.toByteArray()
                    }
                    return String(bytes,body.contentType()?.charset()?:Charsets.UTF_8)
                }
            }
        }
        throw UserError("Слишком много перенаправлений")
    }
    data class Hit(val title:String,val url:String,val snippet:String) {
        fun show()="${title.take(200)}\n${snippet.take(500)}\n$url"
    }
    fun duck(raw:String)=Jsoup.parse(raw,"https://html.duckduckgo.com").select(".result").mapNotNull{ row->
        if(row.hasClass("result--ad"))return@mapNotNull null
        val link=row.selectFirst(".result__a[href]")?:return@mapNotNull null
        val href=link.absUrl("href").toHttpUrlOrNull()?:return@mapNotNull null
        val url=if(href.host.endsWith(".duckduckgo.com") || href.host=="duckduckgo.com")
            href.queryParameter("uddg")?:return@mapNotNull null else href.toString()
        Hit(link.text(),url,row.selectFirst(".result__snippet")?.text().orEmpty())
    }
    fun mwmbl(raw:String):List<Hit>{
        fun fragments(a:JSONArray?)=a?.rows()?.joinToString(""){it.optString("value")}.orEmpty().trim()
        return JSONArray(raw).rows().map{Hit(fragments(it.optJSONArray("title")),it.s("url"),fragments(it.optJSONArray("extract")))}
    }
    fun wiki(q:String):List<Hit> {
        val site="https://${lang(q)}.wikipedia.org"
        val body=get("$site/w/api.php?action=query&list=search&srsearch=${q.enc()}&format=json")
        return JSONObject(body).getJSONObject("query").getJSONArray("search").rows().map{
            Hit(it.s("title"),"$site/?curid=${it.getLong("pageid")}",Jsoup.parse(it.s("snippet")).text())
        }
    }
    fun report(name:String,results:List<Hit>):String {
        val good=results.filter{it.title.isNotBlank() && it.url.length<=1400 && it.url.toHttpUrlOrNull()!=null}
            .distinctBy{it.url}.take(6)
        if(good.isEmpty())throw UserError("Нет результатов")
        return name+"\n"+good.mapIndexed{i,h->"[${i+1}] ${h.show()}"}.joinToString("\n\n")
    }
    fun search(q:String):String {
        val sources=listOf<Pair<String,()->List<Hit>>>(
            "DuckDuckGo" to { duck(get("https://html.duckduckgo.com/html/?q=${q.enc()}")) },
            "Mwmbl" to { mwmbl(get("https://api.mwmbl.org/search/?s=${q.enc()}")) },
            "Википедия" to { wiki(q) }
        )
        for((name,find) in sources){
            if(Thread.currentThread().isInterrupted)break
            try {return report(name,find())}catch (_:Exception){ /* try next public index */ }
        }
        throw UserError("Нет результатов или поисковики недоступны. Уточните запрос и проверьте сеть.")
    }
    private fun forecast(city:String):String {
        val place=JSONObject(get("https://geocoding-api.open-meteo.com/v1/search?name=${city.enc()}&count=1&language=ru"))
            .optJSONArray("results")?.optJSONObject(0)?:throw UserError("Город не найден. Укажите его в именительном падеже.")
        val url="https://api.open-meteo.com/v1/forecast?latitude=${place.getDouble("latitude")}&longitude=${place.getDouble("longitude")}"+
            "&current=temperature_2m,apparent_temperature,wind_speed_10m,relative_humidity_2m&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max&forecast_days=5&timezone=auto"
        val forecast=JSONObject(get(url))
        val now=forecast.getJSONObject("current");val daily=forecast.getJSONObject("daily")
        return buildString {
            appendLine(listOf("name","admin1","country").map{place.s(it)}.filter{it.isNotBlank()}.joinToString())
            appendLine("${now.s("time")} · ${now.s("temperature_2m")} °C, ощущается как ${now.s("apparent_temperature")} °C")
            appendLine("Влажность ${now.s("relative_humidity_2m")}%, ветер ${now.s("wind_speed_10m")} км/ч")
            for(i in 0..4)appendLine("${daily.getJSONArray("time").get(i)}   ${daily.getJSONArray("temperature_2m_min").get(i)}…${daily.getJSONArray("temperature_2m_max").get(i)} °C, осадки ${daily.getJSONArray("precipitation_probability_max").get(i)}%")
            append("Open-Meteo · GeoNames\n$url")
        }
    }
    private val q=listOf(Arg("query","Запрос"))
    private fun web(id:String,title:String,desc:String,args:List<Arg>,run:(JSONObject)->String)=Tool(id,title,Group.WEB,desc,args,run=run)
    fun tools()=listOf(
        web("web_search","Поиск в интернете","Найти сайты, цитаты и ссылки. Запрос отправляется поисковикам.",q){search(it.s("query"))},
        web("web_read","Чтение страниц","Извлечь текст публичной страницы HTTPS без выполнения скриптов.",
            listOf(Arg("url","Ссылка HTTPS",limit=2048),Arg("offset","Начальный символ, по умолчанию 0",false,8))){
            val url=it.s("url")
            val start=it.s("offset","0").toIntOrNull()?.takeIf{it>=0}?:throw UserError("Неверное смещение")
            val page=Jsoup.parse(get(url,page=true))
            page.select("script,style,footer,nav,aside,form,noscript,svg").remove()
            val text=(page.selectFirst("article,main")?:page.body()).text()
            if(start>=text.length) throw UserError("Нет доступного текста по указанному смещению")
            "${page.title().take(200)}\n$url\n${text.length} знаков, с $start\n"+text.drop(start).take(8500)
        },
        web("news_search","Свежие новости","Новости Google с датами публикации и ссылками.",q){
            val query=it.s("query")
            val region=if(lang(query)=="ru")"hl=ru&gl=RU&ceid=RU:ru" else "hl=en&gl=US&ceid=US:en"
            val rss=get("https://news.google.com/rss/search?q=${query.enc()}&$region")
            report("Google News",Jsoup.parse(rss,"",Parser.xmlParser()).select("item").map {r->
                Hit(r.select("title").text(),r.select("link").text(),r.select("pubDate").text())
            })
        },
        web("wiki_search","Википедия","Найти статьи на русском или английском языке.",q){report("Википедия",wiki(it.s("query")))},
        web("weather","Погода","Текущая погода и прогноз на пять дней по названию города. Геолокация не нужна.",
            listOf(Arg("city","Город, например Вичуга"))){forecast(it.s("city"))},
        web("exchange_rates","Курсы валют","Курсы ЦБ РФ в рублях на указанную источником дату.",emptyList()){
            val url="https://www.cbr-xml-daily.ru/daily_json.js"
            val r=JSONObject(get(url)); val v=r.getJSONObject("Valute")
            r.s("Date")+"\n"+v.keys().asSequence().sorted().joinToString("\n"){k->
                val c=v.getJSONObject(k)
                "${c.s("Nominal")} $k = ${c.s("Value")} RUB"
            }+"\n$url"
        },
        web("github_search","Проекты GitHub","Публичные репозитории и число звёзд.",q){
            val r=JSONObject(get("https://api.github.com/search/repositories?q=${it.s("query").enc()}&per_page=5"))
            report("GitHub",r.getJSONArray("items").rows().map{repo->
                Hit(repo.s("full_name"),repo.s("html_url"),"★ ${repo.s("stargazers_count")} · ${repo.s("description")}")
            })
        }
    )
}
