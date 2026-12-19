package dev.iamwinter
import dev.wintr.suite.R

import java.io.*
import java.net.*
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.*

fun freshKey()=Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(32).also {SecureRandom().nextBytes(it)})

/** One bounded HTTP/1.1 exchange per socket. No implicit public bind, cookies, CORS or GET stream. */
class Transport(private val protocol:Protocol, private val port:Int=PORT):Closeable {
    private val pool=ThreadPoolExecutor(4,4,0,TimeUnit.SECONDS,ArrayBlockingQueue(8))
    private val open=ConcurrentHashMap.newKeySet<Socket>()
    private val listeners=CopyOnWriteArrayList<ServerSocket>()
    @Volatile private var closed=false

    fun listen(ip:String, key:String):Int {
        require(key.length>=32)
        val server=ServerSocket()
        try {
            server.reuseAddress=true
            server.bind(InetSocketAddress(InetAddress.getByName(ip),port),12)
        } catch(e:Exception) {server.close();throw e}
        listeners.add(server)
        val host="$ip:${server.localPort}"
        Thread({
            while (!closed) {
                val s=try { server.accept() } catch (_:IOException) {break}
                open.add(s)
                try {
                    pool.execute {
                        try { s.use { if(!closed) exchange(it,ip,host,key) } }
                        catch (_:Exception) { /* Remote client disconnected. */ }
                        finally {open.remove(s)}
                    }
                } catch (_:RejectedExecutionException) {open.remove(s);s.close()}
            }
        },"iamwinter-accept").start()
        return server.localPort
    }

    override fun close() {
        closed=true
        listeners.forEach{runCatching{it.close()}}
        pool.shutdownNow()
        open.forEach{runCatching{it.close()}}
    }

    private fun exchange(s:Socket,ip:String,host:String,key:String) {
        s.soTimeout=5000
        val input=s.getInputStream().buffered()
        val out=s.getOutputStream()
        fun send(status:String,body:String="",extra:String="") {
            val b=body.toByteArray()
            out.write(("HTTP/1.1 $status\r\nConnection: close\r\nCache-Control: no-store\r\n"+
                "Content-Type: application/json; charset=utf-8\r\n$extra"+"Content-Length: ${b.size}\r\n\r\n").toByteArray())
            out.write(b); out.flush()
        }
        try {
            var budget=16384
            val start=System.nanoTime()
            fun line():String {
                val b=StringBuilder()
                while(--budget>=0){
                    val c=input.read()
                    if(c==13 && input.read()==10) return b.toString()
                    require(c in 32..126 && System.nanoTime()-start<10000000000L)
                    b.append(c.toChar())
                }
                throw IOException()
            }
            val request=line().split(' ')
            require(request.size==3 && request[2] in listOf("HTTP/1.1","HTTP/1.0"))
            if(request[1]!="/mcp")return send("404 Not Found")
            val headers=mutableMapOf<String,String>()
            while(true) {
                val l=line()
                if(l.isEmpty())break
                val field=l.substringBefore(':').lowercase()
                require(':' in l && field.matches(Regex("[a-z0-9_-]+")))
                if (field in setOf("content-length","transfer-encoding","authorization","origin","host"))require(field !in headers)
                headers[field]=l.substringAfter(':').trim()
            }
            val h=headers["host"]?.lowercase()
            if ((h!=host && !(ip==LOCAL && h=="localhost:${s.localPort}")) || "origin" in headers)
                return send("403 Forbidden")
            if(!MessageDigest.isEqual("Bearer $key".toByteArray(), headers["authorization"].orEmpty().toByteArray()))
                return send("401 Unauthorized",extra="WWW-Authenticate: Bearer realm=\"iamwinter\"\r\n")
            if(request[0]!="POST")return send("405 Method Not Allowed",extra="Allow: POST\r\n")
            if(headers["content-type"]?.substringBefore(';')?.trim()?.lowercase()!="application/json")return send("415 Unsupported Media Type")
            headers["mcp-protocol-version"]?.let {if(it !in versions)return send("400 Bad Request")}
            val data=ByteArrayOutputStream()
            fun read(n:Int) {
                require(n>=0 && n<=65536-data.size())
                val bytes=ByteArray(n)
                var pos=0
                while(pos<n){
                    val count=input.read(bytes,pos,n-pos)
                    require(count>0 && System.nanoTime()-start<15000000000L)
                    pos+=count
                }
                data.write(bytes)
            }
            if("transfer-encoding" in headers){
                require("content-length" !in headers && headers["transfer-encoding"].equals("chunked",true))
                while(true){
                    val n=line().substringBefore(';').toInt(16)
                    read(n)
                    require(line().isEmpty())
                    if(n==0)break
                }
            }else{
                val n=headers["content-length"]?.toIntOrNull()?:return send("411 Length Required")
                if(n>65536)return send("413 Payload Too Large")
                read(n)
            }
            if(closed)return
            val raw=data.toString("UTF-8")
            // Bound JSON nesting before passing it to Android's recursive parser.
            var quoted=false; var escaped=false; var depth=0
            for(c in raw){
                if(escaped){ escaped=false;continue }
                if(quoted && c=='\\'){escaped=true;continue}
                if(c=='"')quoted=!quoted
                if(!quoted && (c=='[' || c=='{'))require(++depth<=40)
                if(!quoted && (c==']' || c=='}'))require(--depth>=0)
            }
            val reply=protocol.reply(raw)
            if(reply==null)send("202 Accepted") else send("200 OK",reply.toString())
        } catch (_:Exception){send("400 Bad Request")}
    }
}
