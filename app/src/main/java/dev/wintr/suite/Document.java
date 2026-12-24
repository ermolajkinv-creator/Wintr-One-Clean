package dev.wintr.suite;
import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.*;
import android.widget.*;
import android.view.*;
public final class Document extends Activity {
    private WebView web;
    private ValueCallback<Uri[]> choose;
    protected void onCreate(Bundle b){
        super.onCreate(b);
        LinearLayout l=new LinearLayout(this);l.setOrientation(1);
        getWindow().getDecorView().setSystemUiVisibility(1792);
        l.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
        TextView bar=new TextView(this);bar.setText("   ‹    "+getIntent().getStringExtra("label"));bar.setTextSize(18);bar.setTextColor(Home.LILAC);bar.setGravity(16);bar.setOnClickListener(v->finish());
        l.addView(bar,-1,Math.round(52*getResources().getDisplayMetrics().density));web=new WebView(this);
        l.addView(web,new LinearLayout.LayoutParams(-1,0,1));setContentView(l);
        WebSettings settings=web.getSettings();settings.setJavaScriptEnabled(true);settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);settings.setAllowContentAccess(false);settings.setBlockNetworkLoads(true);
        web.setWebChromeClient(new WebChromeClient(){
            public boolean onShowFileChooser(WebView w,ValueCallback<Uri[]> cb,FileChooserParams params){
                if(choose!=null)choose.onReceiveValue(null);choose=cb;
                try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),44);}
                catch(ActivityNotFoundException e){choose.onReceiveValue(null);choose=null;}
                return true;
            }
        });
        web.setWebViewClient(new WebViewClient(){
            @Override public void onPageFinished(WebView w,String url){
                if("file:///android_asset/Android-Modules-Catalog.html".equals(url) && url.equals(w.getUrl())){
                    w.evaluateJavascript("(function(){var el=document.createElement('link');"+
                        "el.rel='stylesheet';el.href='typography/controls.css';document.head.appendChild(el)})()",null);
                }
            }
            public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){
                Uri u=r.getUrl();
                if(r.isForMainFrame()&&"https".equals(u.getScheme()))try{startActivity(new Intent(Intent.ACTION_VIEW,u));}catch(ActivityNotFoundException ignored){}
                return true;
            }
        });
        web.loadUrl("file:///android_asset/"+("Wintru.html".equals(getIntent().getStringExtra("file"))?"Wintru.html":"Android-Modules-Catalog.html"));
    }
    protected void onActivityResult(int request,int result,Intent i){
        super.onActivityResult(request,result,i);
        if(request==44&&choose!=null){choose.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result,i));choose=null;}
    }
    protected void onDestroy(){if(choose!=null)choose.onReceiveValue(null);web.destroy();super.onDestroy();}
}
