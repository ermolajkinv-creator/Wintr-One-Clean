package dev.terra.emu;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import static org.junit.Assert.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,qualifiers="w392dp-h823dp-xhdpi")
public class TerraEmuTest {
    TextView find(View v,String part){
        if(v instanceof TextView && ((TextView)v).getText().toString().contains(part))return (TextView)v;
        if(v instanceof ViewGroup){
            ViewGroup group=(ViewGroup)v;
            for(int i=0;i<group.getChildCount();i++){
                TextView found=find(group.getChildAt(i),part);
                if(found!=null)return found;
            }
        }
        return null;
    }
    void capture(Activity a,String name) throws Exception {
        View v=a.findViewById(android.R.id.content);
        shadowOf(Looper.getMainLooper()).idle();
        v.measure(View.MeasureSpec.makeMeasureSpec(784,View.MeasureSpec.EXACTLY),
                  View.MeasureSpec.makeMeasureSpec(1646,View.MeasureSpec.EXACTLY));
        v.layout(0,0,784,1646);
        Bitmap bmp=Bitmap.createBitmap(784,1646,Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(bmp));
        File dir=new File(System.getProperty("shots"));dir.mkdirs();
        try(FileOutputStream file=new FileOutputStream(new File(dir,name+".png"))){
            bmp.compress(Bitmap.CompressFormat.PNG,100,file);
        }
    }
    @Test public void libraryAndFilePicker()throws Exception{
        try(var controller=Robolectric.buildActivity(MainActivity.class).setup()){
            MainActivity a=controller.get();
            View root=a.findViewById(android.R.id.content);
            capture(a,"home");
            assertNotNull(find(root,"Проверка запуска"));
            find(root,"Создать").performClick();
            capture(a,"new");
            assertNotNull(find(root,"ARM Virt"));
            ((View)find(root,"Android-x86").getParent().getParent()).performClick();
            Intent i=shadowOf(a).getNextStartedActivity();
            assertEquals(Intent.ACTION_OPEN_DOCUMENT,i.getAction());
            a.onBackPressed();assertNotNull(find(root,"Мои машины"));
        }
    }
    @Test public void imageCatalogue(){
        try(var controller=Robolectric.buildActivity(MainActivity.class).setup()){
            MainActivity a=controller.get();
            find(a.findViewById(android.R.id.content),"Где взять образ?").performClick();
            AlertDialog d=ShadowAlertDialog.getLatestAlertDialog();
            d.getListView().performItemClick(null,1,1);
            ShadowAlertDialog.getLatestAlertDialog().getButton(-1).performClick();
            shadowOf(Looper.getMainLooper()).idle();
            assertEquals(Machine.KITKAT,shadowOf(a).getNextStartedActivity().getDataString());
        }
    }
    @Test public void sdkImportAndLink(){
        try(var controller=Robolectric.buildActivity(MainActivity.class).setup()){
            MainActivity a=controller.get();
            View root=a.findViewById(android.R.id.content);
            find(root,"Создать").performClick();
            View row=(View)find(root,"Android ARM64").getParent().getParent();
            row.performClick();
            AlertDialog info=ShadowAlertDialog.getLatestAlertDialog();
            String message=shadowOf(info).getMessage().toString();
            assertTrue(message.contains(ArmAndroid.ZIP));
            assertTrue(message.contains("\n\n"));
            info.getButton(-2).performClick();
            shadowOf(Looper.getMainLooper()).idle();
            assertEquals(ArmAndroid.URL,shadowOf(a).getNextStartedActivity().getDataString());
            row.performClick();
            ShadowAlertDialog.getLatestAlertDialog().getButton(-1).performClick();
            shadowOf(Looper.getMainLooper()).idle();
            assertEquals(Intent.ACTION_OPEN_DOCUMENT,shadowOf(a).getNextStartedActivity().getAction());
        }
    }
    @Test public void sdkProfile()throws Exception{
        File guest=new File(RuntimeEnvironment.getApplication().getFilesDir(),"guests/android");guest.mkdirs();
        new Machine(guest,Machine.Kind.SDK64,"ARM test").save();
        try(var controller=Robolectric.buildActivity(MainActivity.class).setup()){
            MainActivity a=controller.get();
            View root=a.findViewById(android.R.id.content);
            ((View)find(root,"ARM test").getParent().getParent()).performClick();
            assertNotNull(find(root,"Ускорение"));
            capture(a,"android-arm64");
            ((View)find(root,"480 × 800").getParent().getParent()).performClick();
            assertNotNull(find(root,"600 × 1024"));
            assertFalse(Machine.load(guest).light);
            find(root,"1536 МБ ОЗУ").performClick();
            assertEquals(4,ShadowAlertDialog.getLatestAlertDialog().getListView().getCount());
        }
    }
    @Test public void harmonySetup()throws Exception{
        try(var controller=Robolectric.buildActivity(MainActivity.class).setup()){
            MainActivity a=controller.get();
            View root=a.findViewById(android.R.id.content);
            find(root,"Создать").performClick();
            ((View)find(root,"Телефон ARM64").getParent().getParent()).performClick();
            assertNotNull(find(root,"Установить и запустить"));
            assertNotNull(find(root,"SHA-256"));
            assertNull(shadowOf(a).getNextStartedActivity());
            capture(a,"harmony");
            find(root,"Открыть готовый архив").performClick();
            assertEquals(Intent.ACTION_OPEN_DOCUMENT,shadowOf(a).getNextStartedActivity().getAction());
        }
    }
    @Test public void harmonyResume()throws Exception{
        File library=new File(RuntimeEnvironment.getApplication().getFilesDir(),"guests");library.mkdirs();
        try(RandomAccessFile r=new RandomAccessFile(new File(library,HarmonyInstaller.PART),"rw")){r.setLength(1<<24);}
        try(var controller=Robolectric.buildActivity(MainActivity.class).setup()){
            MainActivity a=controller.get();
            View root=a.findViewById(android.R.id.content);
            ((View)find(root,"Продолжить установку").getParent().getParent()).performClick();
            assertNotNull(find(root,"Сохранено 16"));
            assertNotNull(find(root,"Продолжить установку"));
            find(root,"Удалить загрузку").performClick();
            assertEquals(0,HarmonyInstaller.cached(library));
        }
    }
    @Test public void harmonyResources()throws Exception{
        File guest=new File(RuntimeEnvironment.getApplication().getFilesDir(),"guests/"+HarmonyInstaller.DIR);
        guest.mkdirs();new Machine(guest,Machine.Kind.OH64,"Phone").save();
        try(var controller=Robolectric.buildActivity(MainActivity.class).setup()){
            MainActivity a=controller.get();
            View root=a.findViewById(android.R.id.content);
            find(root,"Создать").performClick();
            ((View)find(root,"Телефон ARM64").getParent().getParent()).performClick();
            assertNotNull(find(root,"Подобрать настройки"));
            assertNull(find(root,"Установить и запустить"));
            ((View)find(root,"540 × 960").getParent().getParent()).performClick();
            assertFalse(Machine.load(guest).light);
            find(root,"Подобрать настройки").performClick();
            assertTrue(Machine.load(guest).light);
            capture(a,"harmony-profile");
        }
    }
    @Test public void openProfile()throws Exception{
        File guest=new File(RuntimeEnvironment.getApplication().getFilesDir(),"guests/test");guest.mkdirs();
        Machine m=new Machine(guest,Machine.Kind.ISO,"Android 9.0");
        m.file("kernel").createNewFile();m.file("initrd.img").createNewFile();m.save();
        try(var controller=Robolectric.buildActivity(MainActivity.class).setup()){
            MainActivity a=controller.get();
            View root=a.findViewById(android.R.id.content);
            ((View)find(root,"Android 9.0").getParent().getParent()).performClick();
            assertNotNull(find(root,"Запустить"));
            assertNotNull(find(root,"Быстрый старт"));
            assertNotNull(find(root,"800 × 600"));
            ((View)find(root,"800 × 600").getParent().getParent()).performClick();
            assertFalse(Machine.load(guest).light);
            ((View)find(root,"1024 × 768").getParent().getParent()).performClick();
            assertTrue(Machine.load(guest).light);
            capture(a,"profile");
            find(root,"1536 МБ ОЗУ").performClick();
            AlertDialog dialog=ShadowAlertDialog.getLatestAlertDialog();
            dialog.getListView().performItemClick(null,3,3);
            assertEquals(2048,Machine.load(guest).memory);
            a.onBackPressed();assertNotNull(find(root,"Мои машины"));
        }
    }
}
