package com.localmind.chat

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

internal data class ChatRule(val id: String, val name: String, val text: String)

internal class ChatRules(private val prefs: SharedPreferences) {
    companion object {
        fun templates(context: Context) =
            ChatRules(context.getSharedPreferences("prompt_templates", Context.MODE_PRIVATE))
    }

    var saved by mutableStateOf(read())
        private set

    fun save(id: String?, name: String, text: String): ChatRule {
        val rule = ChatRule(id ?: UUID.randomUUID().toString(), name.trim(), text.trim())
        require(rule.name.isNotEmpty() && rule.text.isNotEmpty())
        write(listOf(rule) + saved.filterNot { it.id == rule.id })
        return rule
    }

    fun remove(id: String) = write(saved.filterNot { it.id == id })

    private fun read(): List<ChatRule> {
        val array = JSONArray(prefs.getString("rules", null) ?: "[]")
        return List(array.length()) { index ->
            val item = array.getJSONObject(index)
            ChatRule(item.getString("id"), item.getString("name"), item.getString("text"))
        }
    }

    private fun write(rules: List<ChatRule>) {
        val array = JSONArray()
        rules.forEach { rule ->
            array.put(JSONObject().put("id", rule.id).put("name", rule.name).put("text", rule.text))
        }
        prefs.edit().putString("rules", array.toString()).apply()
        saved = rules
    }
}
