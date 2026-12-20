package dev.wintr.suite;

import android.app.Application;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Independent profile, no dependency on the signing key of the main release. */
public final class DeskApp extends Application implements Home.ModuleHost {
    private static final String FULL="dev.wintr.suite";
    private boolean linked;
    @Override public void onCreate(){
        super.onCreate();
        registerActivityLifecycleCallbacks(new WintrDock());
        checkLink();
    }
    private void checkLink(){
        try{
            linked=getPackageManager().getPackageInfo(FULL,0).getLongVersionCode()>=15;
        }catch(PackageManager.NameNotFoundException missing){linked=false;}
    }
    private boolean local(Home.Item item){
        switch(item.key){
            case "dev.wintr.suite.Notebook":
            case "dev.wintr.suite.Wave":
            case "dev.wintr.suite.SteamDesk":
            case "dev.sever.polarnight.Game":
            case "tools":
            case "Android-Modules-Catalog.html":
            case "Wintru.html":
            case "Wintr-Minimal-16.gmd":return true;
            default:return false;
        }
    }
    @Override public boolean visible(Home.Item item){
        return local(item)||(linked&&item.section!=3&&item.section!=4);
    }
    private Intent suite(){
        return new Intent(Intent.ACTION_MAIN).setClassName(FULL,"dev.wintr.suite.Home");
    }
    @Override public boolean delegate(Home home,Home.Item item){
        if(local(item))return false;
        home.startActivity(suite().setAction("dev.wintr.suite.OPEN").putExtra("module",item.key));
        return true;
    }
    @Override public void banner(Home home,LinearLayout list){
        checkLink();
        TextView bar=home.label(linked?"Desk   /   Открыть полную версию  ↗":"Desk   /   Подключить Wintr One",14,Home.LEMON,true);
        home.pad(bar,14,0);bar.setGravity(Gravity.CENTER_VERTICAL);
        home.clickable(bar,Home.CARD,15,()->{
            if(linked){
                try{home.startActivity(suite());}
                catch(android.content.ActivityNotFoundException missing){home.refresh();}
            }else{
                new android.app.AlertDialog.Builder(home).setTitle("Полная коллекция")
                    .setMessage("Установи рядом Wintr One 1.13 или новее. Desk добавит её модули в каталог. У Блокнота, Wave и игр в Desk отдельные данные. Для переноса записей используй Блокнот → Файлы → JSON.")
                    .setPositiveButton("Проверить", (d,i)->home.refresh()).setNegativeButton("Закрыть",null).show();
            }
        });
        list.addView(bar,-1,home.dp(44));home.gap(list,10);
    }
}
