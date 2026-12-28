@file:Suppress("DEPRECATION")
package com.localmind.chat

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.webkit.*
import android.widget.*
import java.io.ByteArrayInputStream
import java.io.File
import java.util.Base64

/** Private web playground. No Android bridge or permissions are exposed to the page. */
class TerraPreview : Activity() {
    private var browser: WebView? = null
    private var logs = 0
    private lateinit var console: TextView
    private lateinit var output: ScrollView
    private fun dp(v: Int) = (resources.displayMetrics.density * v).toInt()
    private fun log(message: String) {
        if (logs++ >= 160 || console.length() > 32000) return
        console.append(message.take(1200) + "\n")
        output.post { output.fullScroll(View.FOCUS_DOWN) }
    }
    private fun button(label: String, click: () -> Unit) = TextView(this).apply {
        text = label
        setTextColor(0xff91e6c6.toInt())
        typeface = Typeface.DEFAULT_BOLD
        setPadding(dp(13), 0, dp(13), 0)
        minHeight = dp(48)
        gravity = Gravity.CENTER
        isFocusable = true
        setOnClickListener { click() }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val night = 0xff0f1923.toInt()
        window.statusBarColor = night
        window.navigationBarColor = night
        window.decorView.systemUiVisibility = 0
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            setBackgroundColor(night)
        }
        setContentView(root)
        val project = intent.getStringExtra("project").orEmpty()
        val name = intent.getStringExtra("file").orEmpty()
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        bar.addView(button("‹ Код") { finish() })
        bar.addView(TextView(this).apply {
            text = name
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        bar.addView(button("Заново") { logs = 0; console.text = ""; browser?.reload() })
        root.addView(bar, -1, -2)
        val frame = FrameLayout(this)
        root.addView(frame, LinearLayout.LayoutParams(-1, 0, 3f))
        val tools = LinearLayout(this)
        val toggle = button("Консоль  ▾") {}
        toggle.setOnClickListener {
            val hide = output.visibility == View.VISIBLE
            output.visibility = if (hide) View.GONE else View.VISIBLE
            toggle.text = if (hide) "Консоль  ▴" else "Консоль  ▾"
        }
        tools.addView(toggle)
        tools.addView(TextView(this).apply {
            text = "Без сети"
            gravity = Gravity.CENTER_VERTICAL
            setTextColor(0xffa0b5c5.toInt())
        }, LinearLayout.LayoutParams(0, -1, 1f))
        tools.addView(button("Очистить") { logs = 0; console.text = "" })
        root.addView(tools, -1, -2)
        console = TextView(this).apply {
            typeface = Typeface.MONOSPACE
            setPadding(dp(12), dp(2), dp(12), dp(14))
            setTextIsSelectable(true)
            setTextColor(0xffd5e5f1.toInt())
            textSize = 13f
        }
        output = ScrollView(this).apply { addView(console, -1, -2) }
        root.addView(output, LinearLayout.LayoutParams(-1, 0, 1f))
        try {
            val store = TerraProjects(File(filesDir, "terracode"))
            val files = store.files(project).filter { it.substringAfterLast('.').lowercase() in listOf("css", "js") }
                .associateWith { store.read(project, it) }
            val html = TerraPage.render(name, store.read(project, name), files)
            val web = WebView(this)
            browser = web
            web.settings.apply {
                allowFileAccess = false
                allowContentAccess = false
                blockNetworkLoads = true
                allowFileAccessFromFileURLs = false
                allowUniversalAccessFromFileURLs = false
                domStorageEnabled = false
                javaScriptCanOpenWindowsAutomatically = false
                setSupportMultipleWindows(true)
                setGeolocationEnabled(false)
                javaScriptEnabled = true
            }
            web.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true
                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                    if (request.url.scheme == "data") return null
                    return WebResourceResponse("text/plain", "UTF-8", 403, "Offline", emptyMap(), ByteArrayInputStream(byteArrayOf()))
                }
                override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                    frame.removeView(view)
                    browser = null
                    view.destroy()
                    log("Процесс WebView остановился. Вернись к коду и запусти проект ещё раз.")
                    return true
                }
            }
            web.webChromeClient = object : WebChromeClient() {
                override fun onConsoleMessage(msg: ConsoleMessage): Boolean {
                    val level = msg.messageLevel().name
                    log("$level  ·  ${msg.lineNumber()}   ${msg.message()}")
                    return true
                }
                override fun onPermissionRequest(request: PermissionRequest) = request.deny()
                override fun onJsAlert(v: WebView, url: String, msg: String, result: JsResult): Boolean {
                    log(msg); result.confirm(); return true
                }
            }
            frame.addView(web, -1, -1)
            log("› $name")
            web.loadData(Base64.getEncoder().encodeToString(html.toByteArray()), "text/html", "base64")
        } catch (e: Exception) {
            log(e.message ?: "Не удалось открыть WebView.")
        }
    }

    override fun onPause() { browser?.onPause(); super.onPause() }
    override fun onResume() { super.onResume(); browser?.onResume() }
    override fun onDestroy() {
        browser?.let { view ->
            (view.parent as? FrameLayout)?.removeView(view)
            view.stopLoading()
            view.destroy()
        }
        browser = null
        super.onDestroy()
    }
}
