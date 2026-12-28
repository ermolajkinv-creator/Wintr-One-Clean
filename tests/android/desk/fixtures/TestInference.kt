package com.localmind.chat
import android.content.Context
import java.io.File
import kotlinx.coroutines.delay

class MainActivity : android.app.Activity()
data class Turn(val user:Boolean,val text:String)
class ReplyObserver(val active:()->Boolean, val partial:(String)->Unit)
class ChatInference {
    companion object {
        @JvmField var available=false
        @JvmField var fail=false
        @JvmField var delayMs=20L
        @JvmField var releaseCount=0
        @JvmField val history=mutableListOf<List<Turn>>()
        @JvmField val prompts=mutableListOf<String>()
        @JvmField val questions=mutableListOf<String>()
        @JvmStatic fun reset(){
            available=false; fail=false; delayMs=20L; releaseCount=0
            history.clear();prompts.clear();questions.clear()
        }
        fun get(context:Context)=ChatInference()
    }
    fun modelFile()=if(available) File("model.litertlm") else null
    suspend fun askLocal(previous:List<Turn>,question:String,system:String,observer:ReplyObserver,waitForEngine:Boolean,requireGpu:Boolean):String {
        check(!waitForEngine && requireGpu){"Wrong GPU policy"}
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
