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
        capture(a,name,784,1646);
    }
    void capture(Activity a,String name,int width,int height) throws Exception {
        View v=a.findViewById(android.R.id.content);
        shadowOf(Looper.getMainLooper()).idle();
        v.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),
                  View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY));
        v.layout(0,0,width,height);
        Bitmap bmp=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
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
    void clickRow(View root,String label){
        ((View)find(root,label).getParent().getParent()).performClick();
    }
    @Test public void androidVersions()throws Exception{
        try(var controller=Robolectric.buildActivity(MainActivity.class).setup()){
            MainActivity a=controller.get();
            View root=a.findViewById(android.R.id.content);
            find(root,"Создать").performClick();
            clickRow(root,"Android 10–17");
            capture(a,"versions");
            for(int version=17;version>=10;version--){
                AndroidGuest g=AndroidGuest.get(version);
                clickRow(root,g.name());
                assertNotNull(find(root,g.filename));
                assertNotNull(find(root,g.desktop()?"ЭКРАН":"КОНСОЛЬ"));
                if(version==17){
                    capture(a,"android17");
                    find(root,"О сборке на GitHub").performClick();
                    assertEquals(g.source,shadowOf(a).getNextStartedActivity().getDataString());
                    find(root,"Открыть готовый ZIP").performClick();
                    assertEquals(Intent.ACTION_OPEN_DOCUMENT,shadowOf(a).getNextStartedActivity().getAction());
                    a.onActivityResult(51,Activity.RESULT_CANCELED,null);
                }
                if(version<=14){
                    assertNotNull(find(root,"x86-64"));
                    find(root,"Открыть готовый ISO").performClick();
                    assertEquals(Intent.ACTION_OPEN_DOCUMENT,shadowOf(a).getNextStartedActivity().getAction());
                    a.onActivityResult(51,Activity.RESULT_CANCELED,null);
                }
                if(version==14){
                    find(root,"Установить и запустить").performClick();
                    AlertDialog d=ShadowAlertDialog.getLatestAlertDialog();
                    assertEquals("Скачать",d.getButton(-1).getText().toString());
                    d.getButton(-2).performClick();
                }
                a.onBackPressed();
                assertNotNull(find(root,"Версии Android"));
            }
            a.onBackPressed();
            assertNotNull(find(root,"Новая машина"));
        }
    }
    @Test public void androidResumeAndStorage()throws Exception{
        File lib=new File(RuntimeEnvironment.getApplication().getFilesDir(),"guests");lib.mkdirs();
        AndroidGuest g=AndroidGuest.get(16);
        try(RandomAccessFile r=new RandomAccessFile(g.part(lib),"rw")){r.setLength(8L<<20);}
        try(var controller=Robolectric.buildActivity(MainActivity.class).setup()){
            MainActivity a=controller.get();
            View root=a.findViewById(android.R.id.content);
            clickRow(root,"Продолжить установку");
            assertNotNull(find(root,"Сохранено 8"));
            find(root,"Удалить загрузку").performClick();
            assertFalse(g.part(lib).exists());
            File folder=g.target(lib);folder.mkdirs();
            Machine m=new Machine(folder,Machine.Kind.ANDROID,"Android 16");
            g.tune(m,6*Machine.GIB,3*Machine.GIB,8);m.save();
            a.onBackPressed();clickRow(root,"Android 16");
            assertNotNull(find(root,"Запустить"));
            clickRow(root,"Лёгкий · ");
            assertNotNull(find(root,"Чёткий · "));
            assertFalse(Machine.load(folder).light);
            clickRow(root,"TCG · быстрый режим");
            assertNotNull(find(root,"TCG · совместимость"));
            assertTrue(Machine.load(folder).slowClock);
            clickRow(root,"Мультитач");
            assertFalse(Machine.load(folder).multiTouch);
            clickRow(root,"Авто · по окну");
            AlertDialog form=ShadowAlertDialog.getLatestAlertDialog();
            form.getListView().performItemClick(null,GuestScreen.INNER,GuestScreen.INNER);
            assertEquals(GuestScreen.INNER,Machine.load(folder).form);
            assertNotNull(find(root,"1280 × 1440"));
            clickRow(root,"USB-планшет");
            assertTrue(Machine.load(folder).multiTouch);
            capture(a,"fold");
        }
    }
    @Test @Config(sdk=35) public void galleryPublishesOnlyCompletePng()throws Exception{
        Context context=RuntimeEnvironment.getApplication();
        File file=new File(context.getCacheDir(),"guest-frame.png");
        class Gallery extends ContentProvider {
            ContentValues inserted;
            boolean published,deleted,reject;
            public boolean onCreate(){return true;}
            public String getType(Uri uri){return "image/png";}
            public android.database.Cursor query(Uri u,String[] p,String w,String[] a,String o){return null;}
            public Uri insert(Uri u,ContentValues v){
                inserted=new ContentValues(v);return ContentUris.withAppendedId(u,43);
            }
            public ParcelFileDescriptor openFile(Uri u,String mode)throws FileNotFoundException{
                return ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_CREATE|
                    ParcelFileDescriptor.MODE_WRITE_ONLY|ParcelFileDescriptor.MODE_TRUNCATE);
            }
            public int update(Uri u,ContentValues v,String w,String[] a){
                if(reject)return 0;
                published=file.length()>0&&v.getAsInteger("is_pending")==0;
                return 1;
            }
            public int delete(Uri u,String w,String[] a){deleted=true;return 1;}
        }
        Gallery provider=new Gallery();
        ProviderInfo info=new ProviderInfo();info.authority="media";
        provider.attachInfo(context,info);
        ShadowContentResolver.registerProviderInternal("media",provider);
        Bitmap frame=Bitmap.createBitmap(64,72,Bitmap.Config.ARGB_8888);
        frame.eraseColor(Color.BLUE);
        GuestShot.write(context.getContentResolver(),frame,"Android-17");
        assertEquals("Pictures/TerraEmu",provider.inserted.getAsString("relative_path"));
        assertEquals("image/png",provider.inserted.getAsString("mime_type"));
        assertEquals(1,provider.inserted.getAsInteger("is_pending").intValue());
        assertTrue(provider.published);assertFalse(provider.deleted);
        assertEquals(Color.BLUE,BitmapFactory.decodeFile(file.getPath()).getPixel(0,0));
        provider.reject=true;
        try{GuestShot.write(context.getContentResolver(),frame,"Android-17");fail();}
        catch(IOException expected){assertTrue(provider.deleted);}
    }
    @Test public void screenshotIsGuestFrame()throws Exception{
        try(var controller=Robolectric.buildActivity(MainActivity.class).setup()){
            MainActivity a=controller.get();
            MainActivity.Screen v=a.new Screen();
            assertNull(v.snapshot());
            v.update(3,2,new byte[]{0,(byte)248,0,0,0,0,0,0,0,0,31,0});
            Bitmap b=v.snapshot();
            v.update(2,2,new byte[8]);
            assertEquals(3,b.getWidth());
            assertEquals(2,b.getHeight());
            assertEquals(Color.RED,b.getPixel(0,0));
            assertEquals(Color.BLUE,b.getPixel(2,1));
            File file=new File(System.getProperty("shots"),"frame.png");
            file.getParentFile().mkdirs();
            try(FileOutputStream dst=new FileOutputStream(file)){assertTrue(b.compress(Bitmap.CompressFormat.PNG,100,dst));}
            assertEquals(3,BitmapFactory.decodeFile(file.getPath()).getWidth());
        }
    }
    @Test @Config(qualifiers="w742dp-h812dp-xhdpi")
    public void unfoldedLibrary()throws Exception{
        try(var controller=Robolectric.buildActivity(MainActivity.class).setup()){
            MainActivity a=controller.get();
            View root=a.findViewById(android.R.id.content);
            find(root,"Создать").performClick();clickRow(root,"Android 10–17");
            assertNotNull(find(root,"Android 10"));
            assertNull(find(root,"Только консоль"));
            assertNotNull(find(root,"Android 17"));
            assertNotNull(find(root,"Bliss OS 17.2"));
            capture(a,"unfolded",1484,1624);
        }
    }
    @Test public void oldConsoleKeepsItsDisk()throws Exception{
        File lib=new File(RuntimeEnvironment.getApplication().getFilesDir(),"guests");
        AndroidGuest old=AndroidGuest.get(12,true);
        File folder=old.target(lib);
        assertTrue(folder.mkdirs());
        Machine vm=new Machine(folder,Machine.Kind.ANDROID,"Android 12");
        old.tune(vm,6*Machine.GIB,3*Machine.GIB,8);vm.save();
        File disk=vm.file("data.img");
        try(FileOutputStream file=new FileOutputStream(disk)){file.write(23);}
        try(var controller=Robolectric.buildActivity(MainActivity.class).setup()){
            MainActivity a=controller.get();
            View root=a.findViewById(android.R.id.content);
            clickRow(root,"Android 12");
            clickRow(root,"Установить с рабочим столом");
            assertNotNull(find(root,"Bliss OS 15.9.2"));
            assertNotNull(find(root,"Открыть готовый ISO"));
            assertTrue(Machine.load(folder).isConsole());
            assertEquals(1L,disk.length());
        }
    }
    @Test public void androidSdkFallback()throws Exception{
        try(var controller=Robolectric.buildActivity(MainActivity.class).setup()){
            MainActivity a=controller.get();
            View root=a.findViewById(android.R.id.content);
            find(root,"Создать").performClick();
            clickRow(root,"Android 10–17");
            for(int version=10;version<=17;version++){
                clickRow(root,"Android "+version);
                clickRow(root,"Запуск без графики");
                assertNotNull(find(root,"КОНСОЛЬ"));
                assertNotNull(find(root,AndroidGuest.get(version,true).filename));
                find(root,"Открыть готовый ZIP").performClick();
                assertEquals(Intent.ACTION_OPEN_DOCUMENT,shadowOf(a).getNextStartedActivity().getAction());
                a.onActivityResult(51,Activity.RESULT_CANCELED,null);
                a.onBackPressed();
            }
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
