package dev.sever.polarnight;

import android.app.Activity;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Build;
import android.view.View;
import android.view.WindowManager;
import android.webkit.WebSettings;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebResourceRequest;

public final class Game extends Activity {
    private WebView panel;
    private Bridge bridge;
    private String sudoMode = "";

    String sudoMode() { return sudoMode; }

    void foundInSudo() {
        if (!sudoMode.isEmpty())
            setResult(RESULT_OK, new Intent().putExtra("sudo.outcome", "found"));
    }
    void musicEvent(boolean ok){
        if(panel!=null)panel.evaluateJavascript("window.musicEvent && window.musicEvent("+ok+")",null);
    }
    @Override protected void onActivityResult(int request,int result,android.content.Intent data){
        super.onActivityResult(request,result,data);
        if(request==71&&result==RESULT_OK&&data!=null)bridge.selected(data.getData());
    }
    private void fullscreen(){
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_LAYOUT_STABLE|
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_FULLSCREEN|
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
    }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        String trip = getIntent().getStringExtra("sudo.sever");
        if ("visit".equals(trip) || "empty".equals(trip) || "echo".equals(trip))
            sudoMode = trip;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        fullscreen();
        panel = new WebView(this);
        panel.setBackgroundColor(Color.rgb(6,17,37));
        panel.setOverScrollMode(View.OVER_SCROLL_NEVER);
        panel.setVerticalScrollBarEnabled(false);
        WebSettings s=panel.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setBlockNetworkLoads(true);
        s.setAllowContentAccess(false);
        s.setAllowFileAccess(false);
        s.setUserAgentString(s.getUserAgentString()+" SeverApp");
        panel.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){ return true; }
        });
        panel.setWebChromeClient(new WebChromeClient());
        bridge=new Bridge(this);panel.addJavascriptInterface(bridge,"North");
        setContentView(panel);
        panel.loadUrl("file:///android_asset/Sever.html");
    }
    @Override public void onWindowFocusChanged(boolean focus){
        super.onWindowFocusChanged(focus);if(focus)fullscreen();
    }
    @Override public void onPause(){
        if(bridge!=null)bridge.pause(true);
        if(panel!=null){ panel.evaluateJavascript("if(window.ready && !paused)setPause(true)",null); panel.onPause(); }
        super.onPause();
    }
    @Override public void onResume(){
        super.onResume();if(bridge!=null)bridge.pause(false);if(panel!=null){ panel.onResume(); fullscreen(); }
    }
    private boolean leaving;
    public void beforeLeaving(Runnable done){
        if(leaving)return;
        leaving=true;
        if(panel==null){done.run();return;}
        // Wait for the WebView's save hook, but allow exit even after a WebGL crash.
        java.util.concurrent.atomic.AtomicBoolean sent=new java.util.concurrent.atomic.AtomicBoolean();
        Runnable once=()->{if(sent.compareAndSet(false,true))done.run();};
        panel.postDelayed(once,750);
        panel.evaluateJavascript("window.saveWintr && window.saveWintr()",result->once.run());
    }
    @Override public void onBackPressed(){
        if (!sudoMode.isEmpty()) { finish(); return; }
        if(panel!=null)panel.evaluateJavascript("if(window.backSever)backSever()",null);
    }
    @Override public void onDestroy(){
        if(bridge!=null)bridge.destroy();
        if(panel!=null){panel.destroy();panel=null;}super.onDestroy();
    }
}
