package dev.wintr.explore;

import android.content.*;
import android.os.*;
import java.util.ArrayList;
import org.json.*;

/** Only talks to Wintr One's private LocalMind service. */
public final class Mind {
    public interface Events { void send(String type, Object... values); }
    private final Events events;
    private final android.app.Activity owner;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private long generation;
    private Remote remote;
    private final Runnable timeout=()->{if(remote!=null)remote.fail("LocalMind не ответил вовремя. Проверь выбранную модель.");};

    public Mind(android.app.Activity owner, Events events){this.owner=owner;this.events=events;}
    public void state(){
        SharedPreferences p=owner.getSharedPreferences("models",Context.MODE_PRIVATE);
        boolean file=!p.getBoolean("nanoAllowed",true)||"FILE".equals(p.getString("mode",""));
        String model=file?(p.contains("modelId")?"Модель на устройстве":"Выбрать модель"):"Gemini Nano";
        events.send("mind","mode","service","model",model);
    }
    public void configure(){owner.startActivity(new Intent(owner,com.localmind.chat.MainActivity.class));}
    public void cancel(){
        generation++;
        if(remote!=null)remote.stop(true);
    }
    private void reply(long token,int id,String text,boolean done,boolean error){
        if(token!=generation||owner.isDestroyed())return;
        if(done&&text.trim().isEmpty()){text="Модель вернула пустой ответ. Проверь шаблон чата.";error=true;}
        events.send("response","id",id,"text",text,"error",error,"done",done);
        if(done){if(remote!=null)remote.stop(false);generation++;}
    }
    public void ask(JSONObject data)throws JSONException{ask(data,5000);}
    // The LocalMind service accepts 12,000 characters per turn. Leave room
    // for the engine report after the 8,000-character mode instruction.
    public void askCoach(JSONObject data)throws JSONException{
        if(data.getJSONArray("turns").length()!=1)throw new JSONException("Количество реплик");
        ask(data,12000);
    }
    private void ask(JSONObject data,int maxChars)throws JSONException{
        cancel();int id=data.getInt("id");final long token=generation;
        JSONArray list=data.getJSONArray("turns");
        if(list.length()>7||list.length()%2==0)throw new JSONException("Количество реплик");
        ArrayList<String> turns=new ArrayList<>();
        for(int i=0;i<list.length();i++){
            String t=list.getString(i);
            if(t.isEmpty()||t.length()>maxChars)throw new JSONException("Длина запроса");turns.add(t);
        }
        remote=new Remote(token,id,turns);
        remote.start();
    }
    private final class Remote implements ServiceConnection {
        final long token;final int id;final ArrayList<String> turns;
        final Messenger client;
        Messenger service;boolean bound;
        Remote(long token,int id,ArrayList<String> t){
            this.token=token;this.id=id;turns=t;
            client=new Messenger(new Handler(Looper.getMainLooper(),m->{
                if(generation!=token||remote!=this)return true;
                String text=m.getData().getString("text","");
                if(m.what>=3&&m.what<=5){waitReply();reply(token,id,text,m.what!=3,m.what==5);}
                else fail("Версия LocalMind несовместима");return true;
            }));
        }
        void start(){
            try{
                bound=owner.bindService(new Intent(owner,com.localmind.chat.BrowserChatService.class),this,Context.BIND_AUTO_CREATE);
                if(bound)ui.postDelayed(timeout,20000);else fail("Не удалось запустить LocalMind");
            }catch(SecurityException ex){fail("Нет разрешения для этой версии LocalMind");}
        }
        void waitReply(){ui.removeCallbacks(timeout);ui.postDelayed(timeout,300000);}
        void fail(String error){if(this==remote)reply(token,id,error,true,true);}
        public void onServiceConnected(ComponentName n,IBinder binder){
            if(this!=remote)return;
            service=new Messenger(binder);
            Message m=Message.obtain(null,1);m.replyTo=client;
            m.getData().putStringArrayList("turns",turns);
            try{service.send(m);waitReply();}catch(RemoteException e){fail("Сервис LocalMind недоступен");}
        }
        public void onServiceDisconnected(ComponentName n){fail("Соединение с LocalMind прервалось");}
        public void onNullBinding(ComponentName n){fail("Сервис не готов");}
        public void onBindingDied(ComponentName n){fail("Запусти LocalMind ещё раз");}
        void stop(boolean cancel){
            ui.removeCallbacks(timeout);
            if(cancel&&service!=null)try{Message m=Message.obtain(null,2);m.replyTo=client;service.send(m);}catch(RemoteException ignored){}
            if(bound)owner.unbindService(this);
            bound=false;remote=null;
        }
    }
}
