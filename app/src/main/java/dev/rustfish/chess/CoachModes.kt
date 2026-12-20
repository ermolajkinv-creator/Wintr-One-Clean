package dev.rustfish.chess

import android.content.Context
import com.localmind.chat.ChatRule
import com.localmind.chat.ChatRules
import com.localmind.chat.chatModes
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Only the chess WebView can request the modes. Chat history and chat-wide rules stay private. */
internal object CoachModes {
    @JvmStatic
    @Throws(JSONException::class)
    fun read(context: Context): JSONArray = encode(ChatRules.templates(context).saved)

    fun encode(saved: List<ChatRule>): JSONArray {
        val own = saved.mapTo(mutableSetOf()) { it.id }
        return JSONArray().apply {
            for (mode in chatModes(saved)) {
                put(JSONObject().apply {
                    put("id", mode.id)
                    put("title", mode.title)
                    put("command", mode.command)
                    put("instruction", mode.instruction)
                    put("custom", mode.id in own)
                })
            }
        }
    }
}
