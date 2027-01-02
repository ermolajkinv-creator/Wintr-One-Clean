package dev.rustfish.three;
import android.app.Activity;
import android.os.Bundle;
import android.webkit.*;
public final class Game extends Activity {
    private WebView board;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(0xff10171e);
        getWindow().setNavigationBarColor(0xff10171e);
        board = new WebView(this);
        board.setBackgroundColor(0xff10171e);
        WebSettings settings = board.getSettings();
        settings.setAllowContentAccess(false);
        settings.setAllowFileAccess(false);
        settings.setBlockNetworkLoads(true);
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        board.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView w,WebResourceRequest r) {
                String path = r.getUrl().getPath();
                if ("game.invalid".equals(r.getUrl().getAuthority())
                        && "https".equals(r.getUrl().getScheme()) && path != null
                        && path.matches("/(index[.]html|three[.]css|(three|variant)[.]js|pieces/[wb][pnbrqk][.]svg)")) {
                    String mime = path.endsWith(".js") ? "application/javascript" :
                        path.endsWith(".css") ? "text/css" :
                        path.endsWith(".svg") ? "image/svg+xml" : "text/html";
                    try {
                        return new WebResourceResponse(mime, "utf-8", getAssets().open(path.substring(1)));
                    } catch (java.io.IOException ignored) {}
                }
                return new WebResourceResponse("text/plain", "utf-8", null);
            }
            @Override public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r) { return true; }
        });
        setContentView(board);
        board.loadUrl("https://game.invalid/index.html");
    }
    @Override public void onBackPressed() {
        board.evaluateJavascript("window.Three && Three.back()", new ValueCallback<String>() {
            public void onReceiveValue(String v) { if (!"true".equals(v)) finish(); }
        });
    }
}
