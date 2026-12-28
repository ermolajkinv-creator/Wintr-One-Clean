package com.localmind.chat
import android.content.Context
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class MainActivity : android.app.Activity()
data class Turn(val user:Boolean,val text:String)
class ReplyObserver(val active:()->Boolean, val partial:(String)->Unit)
enum class Mode { NANO, PREVIEW, FILE }

class ChatInference {
    companion object {
        @JvmField var available=false
        @JvmField var fail=false
        @JvmField var delayMs=20L
        @JvmField var releaseCount=0
        @JvmField var nanoStatus=FeatureStatus.UNAVAILABLE
        @JvmField var downloadFails=false
        @JvmField var downloads=0
        @JvmField var opened=0
        @JvmField var closed=0
        @JvmField val engines=mutableListOf<Mode>()
        @JvmField val nanoSessions=mutableListOf<String>()
        @JvmField val history=mutableListOf<List<Turn>>()
        @JvmField val prompts=mutableListOf<String>()
        @JvmField val questions=mutableListOf<String>()
        @JvmStatic fun reset(){
            available=false; fail=false; delayMs=20L; releaseCount=0
            nanoStatus=FeatureStatus.UNAVAILABLE; downloadFails=false
            downloads=0; opened=0; closed=0; engines.clear(); nanoSessions.clear()
            history.clear();prompts.clear();questions.clear()
        }
        fun get(context:Context)=ChatInference()
    }
    fun modelFile()=if(available) File("model.litertlm") else null
    class NanoClient {
        private var done=false
        init { opened++ }
        suspend fun checkStatus():Int {
            check(!done)
            delay(10)
            return nanoStatus
        }
        fun download():Flow<DownloadStatus> = flow {
            check(!done && nanoStatus==FeatureStatus.DOWNLOADABLE)
            downloads++
            emit(DownloadStatus.DownloadProgress(5L*1024*1024))
            delay(20)
            if(downloadFails) emit(DownloadStatus.DownloadFailed(IllegalStateException("Нет сети")))
            else {
                nanoStatus=FeatureStatus.AVAILABLE
                emit(DownloadStatus.DownloadCompleted)
            }
        }
        fun close() { check(!done); done=true; closed++ }
    }
    fun nanoClient(mode:Mode):NanoClient {
        check(mode==Mode.NANO)
        return NanoClient()
    }
    suspend fun askNano(mode:Mode,session:String,previous:List<Turn>,prompt:String,instruction:String?,shortReply:ReplyObserver?=null):String {
        check(mode==Mode.NANO && session.isNotBlank())
        engines.add(mode)
        nanoSessions.add(session)
        prompts.add(instruction.orEmpty())
        questions.add(prompt)
        history.add(previous.toList())
        delay(delayMs)
        check(nanoStatus==FeatureStatus.AVAILABLE && !fail) { "AICore недоступен" }
        check(shortReply != null && shortReply.active())
        shortReply.partial("Ответ Nano")
        return "Ответ Nano "+questions.size
    }
    suspend fun askLocal(previous:List<Turn>,question:String,system:String,observer:ReplyObserver,waitForEngine:Boolean,requireGpu:Boolean):String {
        check(!waitForEngine && requireGpu){"Wrong GPU policy"}
        engines.add(Mode.FILE)
        prompts.add(system)
        questions.add(question)
        history.add(previous.toList())
        observer.partial("Контрольный")
        delay(delayMs)
        if(fail) throw IllegalStateException("Нет GPU")
        val response="Контрольный ответ "+questions.size
        check(observer.active())
        observer.partial(response)
        return response
    }
    fun release(){releaseCount++}
}
