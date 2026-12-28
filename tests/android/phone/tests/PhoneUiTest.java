package com.localmind.chat;
import android.content.*;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import android.os.*;
import android.provider.*;
import java.util.concurrent.TimeUnit;
import java.io.*;
import java.util.*;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.android.controller.*;
import org.junit.*;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,qualifiers="w340dp-h650dp-port-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PhoneUiTest {
    ActivityController<PhoneActivity> ctrl;
    PhoneActivity a;
    View root;
    void start(String prompt) {
        var ctx=RuntimeEnvironment.getApplication();
        ctrl=Robolectric.buildActivity(PhoneActivity.class,new Intent(ctx,PhoneActivity.class).putExtra("prompt",prompt)).setup();
        a=ctrl.get();root=a.getWindow().getDecorView();
        pump();
    }
    void pump(){Shadows.shadowOf(Looper.getMainLooper()).idleFor(80,TimeUnit.MILLISECONDS);}
    void collect(View v,List<TextView> out){
        if(v.getVisibility()!=View.VISIBLE)return;
        if(v instanceof TextView)out.add((TextView)v);
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)collect(g.getChildAt(i),out);}
    }
    List<TextView> texts(){var l=new ArrayList<TextView>();collect(root,l);return l;}
    TextView find(String part){
        for(TextView v:texts())if(v.getText().toString().contains(part))return v;
        return null;
    }
    TextView waitText(String part)throws Exception{
        for(int i=0;i<80;i++){pump();TextView v=find(part);if(v!=null)return v;Thread.sleep(20);}
        for(TextView v:texts())System.err.println(v.getText().toString());
        throw new AssertionError("Missing "+part);
    }
    void tap(String name)throws Exception{waitText(name).performClick();pump();}
    void shot(String name)throws Exception{
        pump();var image=Bitmap.createBitmap(root.getWidth(),root.getHeight(),Bitmap.Config.ARGB_8888);root.draw(new Canvas(image));
        File file=new File(System.getProperty("shots"),name+".png");file.getParentFile().mkdirs();
        try(FileOutputStream s=new FileOutputStream(file)){image.compress(Bitmap.CompressFormat.PNG,95,s);}
        image.recycle();
    }
    @After public void cleanup(){TerraAssistant.calls=0;if(ctrl!=null)ctrl.pause().stop().destroy();}
    @Test @Config(sdk=36,qualifiers="w660dp-h570dp-land-xhdpi")
    public void wifi()throws Exception{
        start("Открой Wi-Fi");tap("Без модели");waitText("Изменения выберешь");
        shot("phone-fold");assertNull(Shadows.shadowOf(a).getNextStartedActivity());tap("Открыть");
        assertEquals(Settings.ACTION_WIFI_SETTINGS,Shadows.shadowOf(a).getNextStartedActivity().getAction());
    }
    @Test public void modelCannotInventTarget()throws Exception{
        TerraAssistant.answer="MAP|Токио";
        start("Покажи где Ярославль");tap("С ИИ");waitText("Не понял");
        assertNull(Shadows.shadowOf(a).getNextStartedActivity());assertNull(find("Открыть карты"));
    }
    @Test public void alarm()throws Exception{
        start("Разбуди меня в 07:30");tap("Без модели");waitText("Перейти в Часы");
        assertNull(Shadows.shadowOf(a).getNextStartedActivity());
        tap("Перейти в Часы");Intent i=Shadows.shadowOf(a).getNextStartedActivity();assertEquals(AlarmClock.ACTION_SET_ALARM,i.getAction());
        assertEquals(7,i.getIntExtra(AlarmClock.EXTRA_HOUR,-1));assertEquals(30,i.getIntExtra(AlarmClock.EXTRA_MINUTES,-1));
        assertFalse(i.getBooleanExtra(AlarmClock.EXTRA_SKIP_UI,true));
    }
    @Test public void menu()throws Exception{
        start("");shot("phone-menu");tap("Таймер на 7 минут");tap("Без модели");waitText("Перейти в Часы");
        assertNull(Shadows.shadowOf(a).getNextStartedActivity());
        tap("Перейти в Часы");Intent i=Shadows.shadowOf(a).getNextStartedActivity();assertEquals(AlarmClock.ACTION_SET_TIMER,i.getAction());
        assertEquals(420,i.getIntExtra(AlarmClock.EXTRA_LENGTH,-1));assertFalse(i.getBooleanExtra(AlarmClock.EXTRA_SKIP_UI,true));
    }
    @Test @Config(qualifiers="w390dp-h820dp-port-xhdpi") public void plan()throws Exception{
        start("Громкость 40%\nТаймер на 12 минут");tap("Без модели");waitText("Перейти в Часы");shot("phone-preview");
        assertNull(Shadows.shadowOf(a).getNextStartedActivity());tap("Применить");
        assertNull(Shadows.shadowOf(a).getNextStartedActivity());tap("Перейти в Часы");
        assertEquals(720,Shadows.shadowOf(a).getNextStartedActivity().getIntExtra(AlarmClock.EXTRA_LENGTH,0));
    }
    @Test public void stale()throws Exception{
        start("Открой Wi-Fi");tap("Без модели");TextView old=waitText("Открыть");
        ((EditText)find("Открой Wi-Fi")).setText("Открой камеру");
        old.performClick();assertNull(Shadows.shadowOf(a).getNextStartedActivity());
    }
    @Test public void model()throws Exception{
        TerraAssistant.answer="MAP|Ярославль";
        start("Глянь, в какой стороне Ярославль");tap("С ИИ");waitText("Открыть карты");shot("phone-map");
        assertEquals(1,TerraAssistant.calls);assertNull(Shadows.shadowOf(a).getNextStartedActivity());tap("Открыть карты");
        assertEquals("geo",Shadows.shadowOf(a).getNextStartedActivity().getData().getScheme());
    }
    @Test public void smsDraft()throws Exception{
        start("СМС +7 (999) 123-45-67: привет");tap("Без модели");tap("Открыть черновик");
        Intent i=Shadows.shadowOf(a).getNextStartedActivity();assertEquals(Intent.ACTION_SENDTO,i.getAction());
        assertEquals("smsto",i.getScheme());assertEquals("+79991234567",i.getData().getSchemeSpecificPart());
        assertEquals("привет",i.getStringExtra("sms_body"));
    }
}
