package dev.terra.emu;
import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.*;
import java.io.*;
import static dev.terra.emu.Machine.Kind;

public final class MainActivity extends Activity {
    static final int BG=0xff101314, PANEL=0xff1d2123, CONTROL=0xff2a3032, INK=0xfff1f5f2, DIM=0xffb1bdb9;
    static final int MINT=0xffbef59b, LILAC=0xffcabaff, ICE=0xff9edbff, PINE=0xff1b3423, RED=0xffffaca4;
    static final int W=-2,F=-1;
    private LinearLayout page;
    private FrameLayout window;
    private Kind picking;
    private Machine current;
    private Session session;
    private Thread job;
    private boolean logPending,visible;
    private TextView liveStatus,journal;
    private ScrollView console;
    private Button toggle;
    private Screen liveDisplay;
    private boolean immersive,capturing;
    private View tools,header;
    private final Runnable adapt=this::adaptDisplay;
    private final StringBuilder logs=new StringBuilder();
    private final Handler ui=new Handler(Looper.getMainLooper());
    private File library;
    private AndroidGuest choice=AndroidGuest.get(17);
    private String screen="home";
    private int dp(float x){return Math.round(x*getResources().getDisplayMetrics().density);}
    private LinearLayout box(boolean row){
        LinearLayout l=new LinearLayout(this);l.setOrientation(row?0:1);
        l.setGravity(row?Gravity.CENTER_VERTICAL:Gravity.START);return l;
    }
    private GradientDrawable shape(int color,int radius){
        GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));return g;
    }
    private void hit(View v,int color,int r,Runnable run){
        v.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x24ffffff),shape(color,r),null));
        v.setOnClickListener(x->run.run());
    }
    private TextView txt(String s,int size,int color,int weight){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setTypeface(Typeface.create(Typeface.DEFAULT,weight,false));
        t.setIncludeFontPadding(false);t.setLineSpacing(dp(2),1);if(size>=22)t.setLetterSpacing(-.024f);return t;
    }
    private TextView title(String s){return txt(s,19,INK,690);}
    private TextView sub(String s){return txt(s,14,DIM,440);}
    private Button button(String text,int bg,int color,Runnable run){
        Button b=new Button(this);b.setAllCaps(false);b.setText(text);b.setTextSize(15);b.setLetterSpacing(0);
        b.setMinWidth(0);b.setMinimumWidth(0);b.setStateListAnimator(null);
        b.setPadding(dp(13),dp(10),dp(13),dp(10));b.setTextColor(color);b.setGravity(Gravity.CENTER);
        b.setTypeface(Typeface.create(Typeface.DEFAULT,650,false));hit(b,bg,16,run);return b;
    }
    private Button primary(String t,Runnable r){return button(t,MINT,PINE,r);}
    private Button secondary(String t,Runnable r){return button(t,CONTROL,INK,r);}
    private void add(LinearLayout p,View child,int width,int height,int before,int weight){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(width,height,weight);
        if(p.getOrientation()==0)lp.leftMargin=dp(before);else lp.topMargin=dp(before);
        p.addView(child,lp);
    }
    private void put(LinearLayout p,View child,int margin){add(p,child,F,W,margin,0);}
    private void place(View child,int gap){put(page,child,gap);}
    private void stretch(LinearLayout p,View child,int before){add(p,child,0,W,before,1);}
    private LinearLayout row(){return box(true);}
    private LinearLayout panel(){
        LinearLayout l=box(false);l.setPadding(dp(17),dp(16),dp(17),dp(16));l.setBackground(shape(PANEL,22));return l;
    }
    private void toast(String msg){Toast.makeText(this,msg,Toast.LENGTH_SHORT).show();}
    private void msg(String heading,String message){new AlertDialog.Builder(this).setTitle(heading).setMessage(message).setPositiveButton("Понятно",null).show();}
    private void go(String u){
        try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(u)));}
        catch(ActivityNotFoundException e){msg("Ссылка",u);}
    }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(false);
        window=new FrameLayout(this);window.setBackgroundColor(BG);
        if(Build.VERSION.SDK_INT>=30)window.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
        setContentView(window);library=new File(getFilesDir(),"guests");library.mkdirs();
        if(b!=null)choice=AndroidGuest.get(b.getInt("androidVersion",17),b.getBoolean("androidSdk"));
        if(b!=null && b.containsKey("picking"))picking=Kind.valueOf(b.getString("picking"));
        home();
    }
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putInt("androidVersion",choice.version);b.putBoolean("androidSdk",!choice.desktop());if(picking!=null)b.putString("picking",picking.name());}
    @Override protected void onStart(){super.onStart();visible=true;if(session!=null)session.background(false);}
    @Override protected void onStop(){cancelFingers();visible=false;if(session!=null)session.background(true);super.onStop();}
    @Override protected void onDestroy(){
        if(session!=null)session.stop();if(job!=null)job.interrupt();ui.removeCallbacksAndMessages(null);super.onDestroy();
    }
    @Override public void onConfigurationChanged(Configuration c){
        super.onConfigurationChanged(c);
        if(session!=null){cancelFingers();queueDisplayUpdate();}
        if(session==null&&job==null){if(screen.equals("new"))choose();else if(screen.equals("details"))details(current);else if(screen.equals("harmony"))harmony();
            else if(screen.equals("android"))androidVersions();else if(screen.equals("release"))androidPage(choice);else home();}
    }
    private void base(String where,String label){
        screen=where;window.removeAllViews();
        ScrollView scroll=new ScrollView(this);scroll.setVerticalScrollBarEnabled(false);
        int width=getResources().getConfiguration().screenWidthDp>682?dp(660):F;
        window.addView(scroll,new FrameLayout.LayoutParams(width,F,Gravity.CENTER_HORIZONTAL));
        page=box(false);page.setPadding(dp(18),dp(12),dp(18),dp(30));scroll.addView(page,new ScrollView.LayoutParams(F,W));
        LinearLayout top=row();
        if(screen.equals("home")){
            ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.logo);add(top,logo,dp(39),dp(39),0,0);
        }else add(top,secondary("‹",this::onBackPressed),dp(44),dp(44),0,0);
        stretch(top,txt(label,22,INK,710),11);
        add(top,button("?",PANEL,DIM,this::guide),dp(44),dp(44),6,0);place(top,0);
    }
    private LinearLayout entry(String a,String b,int hue,String code,Runnable onClick){
        LinearLayout r=row();r.setPadding(dp(14),dp(15),dp(13),dp(15));
        TextView icon=txt(code,15,hue,780);icon.setGravity(Gravity.CENTER);icon.setBackground(shape((hue&0xffffff)|0x18000000,16));add(r,icon,dp(48),dp(48),0,0);
        LinearLayout content=box(false);put(content,txt(a,16,INK,680),0);
        put(content,txt(b,13,DIM,450),5);stretch(r,content,13);
        add(r,txt("›",24,DIM,450),W,W,8,0);hit(r,PANEL,20,onClick);return r;
    }
    private void home(){
        current=null;base("home","TerraEmu");
        FrameLayout feature=new FrameLayout(this);
        GradientDrawable backdrop=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff223f36,0xff193130,0xff17302f});
        backdrop.setCornerRadius(dp(26));feature.setBackground(backdrop);feature.setClipToOutline(true);
        feature.addView(new Layers(),new FrameLayout.LayoutParams(dp(145),dp(171),Gravity.END|Gravity.CENTER_VERTICAL));
        LinearLayout text=box(false);text.setPadding(dp(18),dp(19),0,dp(18));
        TextView badge=txt("ARM64   /   "+(Session.hasKvm()?"KVM + TCG":"TCG"),11,MINT,720);
        badge.setLetterSpacing(.06f);put(text,badge,0);
        put(text,txt("Новая машина",getResources().getConfiguration().screenWidthDp>=366?23:19,INK,715),11);
        put(text,txt("Android и OpenHarmony",13,0xffbbd0c8,440),5);
        add(text,primary("＋  Создать",this::choose),dp(139),dp(48),20,0);
        FrameLayout.LayoutParams hero=new FrameLayout.LayoutParams(F,W);hero.rightMargin=dp(127);feature.addView(text,hero);place(feature,21);
        LinearLayout meta=row();stretch(meta,sub("Свободно на устройстве"),0);
        add(meta,txt(String.format(Locale.getDefault(),"%.1f ГБ",library.getUsableSpace()/(double)Machine.GIB),14,INK,650),W,W,8,0);place(meta,14);
        place(title("Мои машины"),24);
        List<Machine> all=new ArrayList<>();File[] files=library.listFiles();
        if(files!=null)for(File f:files)if(f.isDirectory()){
            if(f.getName().startsWith(".")){
                if(f.getName().matches("[.][a-f0-9-]{36}")&&System.currentTimeMillis()-f.lastModified()>86400000L)erase(f);
                continue;
            }
            try{all.add(Machine.load(f));}catch(Exception ignored){}
        }
        all.sort((a,b)->Long.compare(b.created,a.created));
        if(all.isEmpty()){
            LinearLayout empty=panel();put(empty,txt("Пока нет образов",16,INK,650),0);
            put(empty,sub("Выбери Android 10–17 в каталоге или добавь свой образ."),7);
            put(empty,button("Где взять образ?",CONTROL,MINT,this::images),14);place(empty,13);
        }
        for(AndroidGuest[] set:new AndroidGuest[][]{AndroidGuest.ALL,AndroidGuest.EXTRA})
        for(AndroidGuest g:set)if(g.cached(library)>0&&!g.target(library).exists())
            place(entry("Продолжить установку",g.name()+(g.desktop()?" · ":" · SDK · ")+g.cached(library)/1048576+" МиБ загружено",MINT,""+g.version,()->androidPage(g)),10);
        if(HarmonyInstaller.cached(library)>0&&!new File(library,HarmonyInstaller.DIR).exists())
            place(entry("Продолжить установку","OpenHarmony · ARM64",LILAC,"OH",this::harmony),10);
        for(Machine m:all)place(entry(m.name,m.type()+"   ·   "+m.memory+" МБ",
            (m.kind==Kind.OH||m.kind==Kind.OH64)?LILAC:m.isArm64()?ICE:MINT,(m.kind==Kind.OH||m.kind==Kind.OH64)?"OH":m.isArm64()?"A64":"x86",()->details(m)),10);
        place(title("Инструменты"),23);
        place(entry("Проверка запуска","CPU, экран и клавиатура без ОС",LILAC,"▶",this::demo),12);
        place(entry("Образы систем","Android ARM64, x86 и OpenHarmony",ICE,"ISO",this::images),9);
    }
    private void guide(){
        new AlertDialog.Builder(this).setTitle("TerraEmu 0.5")
        .setMessage("Для Android 10–17 открой «Создать» → «Android 10–17» и выбери версию. У всех версий есть графический профиль. В настройках машины можно выбрать форму экрана Fold и режим ввода. В полноэкранном режиме верни панели кнопкой «Назад». Для OpenHarmony выбери «Создать» → «Телефон ARM64» → «Установить и запустить». Для Android 6.0 открой «Создать» → «Android ARM64». Скачай ZIP и выбери его без распаковки. Для Android-x86 используй ISO.\n\nARM64 использует KVM только при доступе к /dev/kvm. На большинстве телефонов работает программный режим TCG. Игры с 3D и загрузка Android могут идти медленно.\n\nМашина ставится на паузу в фоне. Выключай гостевую систему перед выходом. Используй доверенные образы. Сеть доступна установщику. В гостевых системах сеть и общие папки отключены.")
        .setNeutralButton("Лицензии",(d,w)->licences()).setPositiveButton("OK",null).show();
    }
    private void licences(){
        try(BufferedReader in=new BufferedReader(new InputStreamReader(getAssets().open("LICENSES.txt")))){
            StringBuilder t=new StringBuilder();String s;while((s=in.readLine())!=null)t.append(s).append('\n');
            msg("Компоненты и лицензии",t.toString());
        }catch(IOException e){toast(e.toString());}
    }
    private void androidArm(){
        new AlertDialog.Builder(this).setTitle("Android 6.0 · ARM64")
            .setMessage("Подходит только образ Android SDK для API 23, ревизия 7.\n\n"+ArmAndroid.ZIP+
                "  ·  242 МиБ\n\nОзнакомься с условиями SDK. Скачай ZIP в браузере и выбери его здесь без распаковки. Оставь около 3 ГиБ с запасом на данные.\n\nСистема устарела. Сеть выключена. Не вводи личные данные.")
            .setNeutralButton("Условия",(d,w)->go("https://developer.android.com/studio/terms"))
            .setNegativeButton("Скачать ZIP",(d,w)->go(ArmAndroid.URL))
            .setPositiveButton("Выбрать ZIP",(d,w)->browse(Kind.SDK64)).show();
    }
    private void androidVersions(){
        base("android","Версии Android");
        place(title("LineageOS · ARM64"),21);
        place(sub("Рабочий стол · экспериментальные сборки"),5);
        for(AndroidGuest g:AndroidGuest.ALL){
            if(g.version==14){
                place(title("Android для ПК · x86-64"),23);
                place(sub("С графикой · программная эмуляция, запуск медленнее"),5);
            }
            boolean installed=g.target(library).exists();
            long saved=g.cached(library);
            String state=installed?"Открыть":saved>0?"Продолжить":g.bytes/1048576+" МиБ";
            String detail=g.build().split(" · ")[0];
            LinearLayout item=entry(g.name(),detail+"  ·  "+state,g.pc()?ICE:MINT,""+g.version,()->androidPage(g));
            item.setPadding(dp(13),dp(7),dp(13),dp(7));
            place(item,8);
        }
    }
    private void consoleOption(AndroidGuest g){
        if(!g.desktop())return;
        AndroidGuest sdk=AndroidGuest.get(g.version,true);
        String action=sdk.target(library).exists()?"Открыть консоль SDK":"Запуск без графики";
        place(entry(action,"Отдельная машина · SDK "+sdk.api()+" · "+sdk.bytes/1048576+" МиБ",ICE,">_",()->androidPage(sdk)),18);
    }
    private void androidPage(AndroidGuest g){
        choice=g;
        if(g.target(library).exists()){
            try{details(Machine.load(g.target(library)));}
            catch(Exception e){msg("Не удалось открыть "+g.name(),"Проверь данные машины. Файлы сохранены.");}
            return;
        }
        base("release",g.name()+(g.desktop()?"":" · SDK"));
        long stored=g.cached(library);
        LinearLayout banner=panel();
        put(banner,txt(g.desktop()?"ЭКРАН   /   "+g.architecture():"КОНСОЛЬ   /   ARM64",12,g.desktop()?MINT:ICE,700),0);
        put(banner,txt(g.build(),25,INK,720),8);
        put(banner,sub(g.pc()?(g.version==14?"Неофициальная сборка из Internet Archive. Авторство и безопасность не подтверждены. ":"Сборка с SourceForge. ")+
            "Для телефонов ARM64 используется эмуляция ПК. Запуск с ISO и отдельным диском данных.":g.desktop()?"Сборка сообщества jqssun с GitHub. Экспериментальный запуск с сенсорным управлением.":"Образ Google для отладки. Доступна командная строка. Рабочий стол и приложения с графикой недоступны."),9);
        if(stored>0)put(banner,sub("Сохранено "+stored/1048576+" из "+g.bytes/1048576+" МиБ"),10);
        put(banner,primary(stored>0?"Продолжить установку":"Установить и запустить",()->{
            if(g.pc()&&g.version==14)new AlertDialog.Builder(this).setTitle("Неофициальный образ")
                .setMessage("Это архивная сборка Bliss OS 17.2 от стороннего автора. Используй её только для тестов без личных данных.")
                .setNegativeButton("Отмена",null).setNeutralButton("Источник",(d,i)->go(g.source))
                .setPositiveButton("Скачать",(d,i)->installImage(null,g)).show();
            else if(g.desktop())installImage(null,g);
            else new AlertDialog.Builder(this).setTitle("Условия Android SDK")
                .setMessage("Перед загрузкой образа Google ознакомься с условиями Android SDK. Продолжай, если принимаешь их.")
                .setNegativeButton("Отмена",null).setNeutralButton("Условия",(d,i)->go(g.source))
                .setPositiveButton("Принимаю",(d,i)->installImage(null,g)).show();
        }),16);
        place(banner,20);
        place(title("Перед установкой"),23);
        place(sub(String.format(Locale.getDefault(),"Загрузка %d МиБ. Для установки нужно %.1f ГиБ. Сейчас свободно %.1f ГиБ.",
            g.bytes/1048576,Math.ceil(10.0*(g.space-stored)/Machine.GIB)/10,library.getUsableSpace()/(double)Machine.GIB)),10);
        place(sub("TerraEmu проверит SHA-256, распакует образ и подберёт ресурсы. Данные каждой версии хранятся отдельно и могут занять дополнительное место."),11);
        place(sub("Первый запуск без KVM может занять больше 10 минут. У гостевой системы нет сети. Используй её для тестов без личных данных."),11);
        place(secondary(g.pc()?"Источник ISO":g.desktop()?"О сборке на GitHub":"Условия Android SDK",()->go(g.source)),18);
        place(secondary(g.pc()?"Открыть готовый ISO":"Открыть готовый ZIP",()->browse(Kind.ANDROID)),9);
        TextView file=sub(g.filename);file.setTextIsSelectable(true);place(file,10);
        consoleOption(g);
        if(stored>0)place(button("Удалить загрузку",PANEL,RED,()->{
            if(g.discard(library))androidPage(g);else toast("Не удалось удалить загрузку");
        }),11);
    }
    private void harmony(){
        File folder=new File(library,HarmonyInstaller.DIR);
        if(folder.exists()){
            try{details(Machine.load(folder));}
            catch(Exception e){msg("Не удалось открыть OpenHarmony","Проверь данные машины. Файлы сохранены.");}
            return;
        }
        base("harmony","OpenHarmony");
        long stored=HarmonyInstaller.cached(library);
        LinearLayout banner=panel();
        put(banner,txt("PHONE   /   ARM64",12,LILAC,700),0);
        put(banner,txt("OpenHarmony",25,INK,720),8);
        put(banner,sub("Сборка сообщества harmony-contrib · "+OpenHarmony.VERSION+". Образ загрузится с GitHub."),7);
        put(banner,primary(stored>0?"Продолжить установку":"Установить и запустить",()->installHarmony(null)),18);
        if(stored>0)put(banner,sub("Сохранено "+stored/1048576+" из "+OpenHarmony.BYTES/1048576+" МиБ"),10);
        place(banner,22);
        place(title("Автоматическая настройка"),23);
        place(sub("TerraEmu проверит SHA-256, распакует систему и подберёт память и ядра. При загрузке запросит русский язык."),9);
        place(sub(String.format(Locale.getDefault(),"Загрузка 1,14 ГБ. Нужно %.1f ГиБ свободного места с учётом распаковки. Сейчас доступно %.1f ГиБ.",
            (HarmonyInstaller.RESERVE+OpenHarmony.BYTES-stored)/(double)Machine.GIB,library.getUsableSpace()/(double)Machine.GIB)),12);
        place(sub("Без KVM загрузка может занять больше 10 минут или остановиться. У гостевой системы нет сети. Используй её для тестов без личных данных."),12);
        place(secondary("Открыть готовый архив .tar.gz",()->browse(Kind.OH64)),20);
        place(secondary("О сборке на GitHub",()->go(OpenHarmony.RELEASE)),9);
        if(stored>0)place(button("Удалить загрузку",PANEL,RED,()->{
            if(HarmonyInstaller.discard(library))harmony();else toast("Не удалось удалить загрузку");
        }),9);
    }
    private void installHarmony(Uri local){installImage(local,null);}
    private void installImage(Uri local,AndroidGuest guest){
        if(job!=null||session!=null)return;
        base("install","Установка");page.getChildAt(0).setVisibility(View.GONE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        LinearLayout box=panel();
        put(box,txt(guest==null?"OpenHarmony · ARM64":guest.name()+" · "+guest.architecture(),20,INK,700),0);
        TextView step=txt("Подготовка…",15,LILAC,600),amount=sub("Проверяю свободное место");
        put(box,step,20);
        ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        bar.setIndeterminate(true);bar.setProgressTintList(android.content.res.ColorStateList.valueOf(LILAC));
        put(box,bar,12);put(box,amount,8);place(box,26);
        place(sub("Оставь TerraEmu открытым. После установки система запустится сама. При обрыве связи можно вернуться сюда и продолжить загрузку."),16);
        Button pause=secondary(local==null?"Приостановить":"Отменить",this::cancelImport);
        pause.setOnClickListener(v->{pause.setEnabled(false);pause.setText("Остановка…");cancelImport();});
        place(pause,22);
        ActivityManager.MemoryInfo info=new ActivityManager.MemoryInfo();
        getSystemService(ActivityManager.class).getMemoryInfo(info);
        job=new Thread(()->{
            long[] last={-1000};
            OpenHarmony.Status progress=(label,n,total)->{
                long now=SystemClock.uptimeMillis();
                if(now-last[0]<220&&n!=total)return;
                last[0]=now;
                ui.post(()->{
                    int percent=(int)(n*100/total);
                    step.setText(label);
                    bar.setIndeterminate(false);bar.setProgress(percent);
                    amount.setText(percent+" %    ·    "+n/1048576+" из "+total/1048576+" МиБ");
                });
            };
            try(InputStream s=local==null?null:getContentResolver().openInputStream(local);
                InputStream template=guest!=null&&(!guest.desktop()||guest.pc())?getAssets().open("fw/userdata.blocks.gz"):null){
                if(local!=null&&s==null)throw new IOException("Не удалось прочитать файл");
                int cores=Runtime.getRuntime().availableProcessors();
                Machine ready=guest==null?new HarmonyInstaller(library,progress).install(s,info.totalMem,info.availMem,cores)
                    :guest.install(library,s,template,info.totalMem,info.availMem,cores,progress);
                ui.post(()->{
                    job=null;
                    if(isDestroyed())return;
                    getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                    if(visible)startChecked(ready);else details(ready);
                });
            }catch(Exception e){
                boolean paused=Thread.currentThread().isInterrupted();
                ui.post(()->{
                    job=null;
                    if(isDestroyed())return;
                    getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                    if(guest==null)harmony();else androidPage(guest);
                    if(!paused)msg("Установка остановлена",e.getMessage()==null?"Проверь интернет и свободное место.":e.getMessage());
                });
            }
        },"image-install");job.start();
    }

    private void images(){
        String[] options={"Android 6.0 ARM64  ·  242 МиБ","Android-x86 4.4-r5  ·  441 МиБ","Android-x86 9.0-r2  ·  921 МиБ","OpenHarmony Phone  ·  1,14 ГБ","Android 10–17  ·  ARM64 и x86-64"};
        new AlertDialog.Builder(this).setTitle("Образы систем")
            .setItems(options,(dialog,i)->{
                if(i==4){androidVersions();return;}
                if(i==0){androidArm();return;}
                if(i==3){harmony();return;}
                new AlertDialog.Builder(this).setTitle(options[i])
                    .setMessage("Это устаревшая система для офлайн-теста. Не вводи пароли и личные данные.\n\nСкачай ISO в браузере, затем выбери «Создать» → «Android-x86». Приложение сохранит отдельную копию файла.")
                    .setPositiveButton("Скачать ISO",(d,w)->go(i==1?Machine.KITKAT:Machine.ANDROID))
                    .setNeutralButton("О релизе",(d,w)->go(i==1?"https://www.android-x86.org/releases/releasenote-4-4-r5.html":Machine.RELEASE))
                    .setNegativeButton("Назад",(d,w)->images()).show();
            }).setNegativeButton("Закрыть",null).show();
    }
    private void choose(){
        base("new","Новая машина");
        place(sub("Файлы копируются в хранилище TerraEmu. Исходный образ остаётся без изменений."),21);
        place(title("Android"),23);
        place(entry("Android 10–17","С экраном · автоустановка",MINT,"OS",this::androidVersions),12);
        place(entry("Android ARM64","Android 6.0 · ZIP из Android SDK",ICE,"A64",this::androidArm),12);
        place(entry("Android-x86","Загрузочный ISO · Live или установка",MINT,"ISO",()->pick(Kind.ISO)),12);
        place(entry("Диск x86-64","Raw IMG с загрузчиком BIOS",MINT,"x86",()->pick(Kind.X86)),10);
        place(entry("Диск ARM64","UEFI · плата virt · VirtIO · KVM или TCG",ICE,"A64",()->pick(Kind.ARM)),10);
        place(title("OpenHarmony"),24);
        place(entry("Телефон ARM64","Автоустановка · графический интерфейс",LILAC,"OH",this::harmony),12);
        place(entry("ARM Virt · консоль","qemu-arm-linux-headless · ZIP",LILAC,"OH",()->pick(Kind.OH)),12);
        place(sub("Не подходят отдельные system.img и boot.img, GSI без загрузчика, прошивки конкретных телефонов и образы HarmonyOS для Huawei."),21);
        place(secondary("Где взять образ?",this::images),15);
    }
    private void pick(Kind k){
        if(k==Kind.OH)new AlertDialog.Builder(this).setTitle("Комплект OpenHarmony")
            .setMessage("Создай ZIP из шести файлов сборки qemu-arm-linux-headless.\n\n"+String.join("\n",Machine.OH_FILES)+"\n\nЗдесь доступна последовательная консоль без графической оболочки.")
            .setPositiveButton("Выбрать ZIP",(d,w)->browse(k)).setNegativeButton("Назад",null).show();
        else browse(k);
    }
    private void browse(Kind k){
        picking=k;
        try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),51);}
        catch(ActivityNotFoundException e){toast("Установи системный файловый менеджер");}
    }
    @Override public void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request!=51||picking==null)return;
        Kind type=picking;picking=null;
        if(result!=RESULT_OK||data==null||data.getData()==null)return;
        Uri uri=data.getData();
        if(!"content".equals(uri.getScheme())){toast("Нужен файл из хранилища");return;}
        if(type==Kind.ANDROID){installImage(uri,choice);return;}
        if(type==Kind.OH64){installHarmony(uri);return;}
        String id=UUID.randomUUID().toString();
        File tmp=new File(library,"."+id),target=new File(library,id);
        String label=type==Kind.OH?"OpenHarmony":type==Kind.SDK64?"Android 6":type==Kind.ARM?"Диск ARM64":"Android-x86";
        Machine vm=new Machine(tmp,type,label+" · "+id.substring(0,4).toUpperCase(Locale.ROOT));
        base("import","Импорт");page.getChildAt(0).setVisibility(View.GONE);
        place(title("Импорт образа"),25);place(sub(vm.name),8);
        ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);bar.setIndeterminate(true);place(bar,22);
        TextView status=txt("Открываю файл…",15,INK,530);place(status,15);
        place(secondary("Отменить",this::cancelImport),22);
        job=new Thread(()->{
            try{
                if(!tmp.mkdir())throw new IOException("Недоступно хранилище");
                try(InputStream s=getContentResolver().openInputStream(uri)){
                    if(s==null)throw new IOException("Не удалось открыть файл");
                    long[] last={0};
                    vm.importFrom(s,n->{long now=SystemClock.uptimeMillis();if(now-last[0]>200){
                        last[0]=now;ui.post(()->{
                            if(type==Kind.SDK64){
                                int percent=(int)(n*100/ArmAndroid.EXPANDED);
                                bar.setIndeterminate(false);bar.setProgress(percent);
                                status.setText(percent==100?"Проверяю образ…":"Распаковка  ·  "+percent+" %");
                            }else status.setText("Скопировано "+n/1048576+" МиБ");
                        });
                    }});
                }
                if(Thread.interrupted()||!tmp.renameTo(target))throw new IOException("Импорт прерван");
                Machine ready=Machine.load(target);
                ui.post(()->{job=null;if(!isDestroyed())details(ready);});
            }catch(Exception e){
                erase(tmp);ui.post(()->{job=null;if(!isDestroyed()){home();msg("Импорт остановлен",String.valueOf(e.getMessage()));}});
            }
        },"import");job.start();
    }
    private void cancelImport(){if(job!=null)job.interrupt();}
    private static void erase(File dir){File[] files=dir.listFiles();if(files!=null)for(File f:files)f.delete();dir.delete();}

    private void saveDetails(Machine m){
        try{m.save();details(m);}catch(IOException e){msg("Не удалось сохранить",e.toString());}
    }
    private void edit(String title,String original,java.util.function.Consumer<String> ok){
        EditText text=new EditText(this);text.setSingleLine(true);text.setText(original);text.selectAll();
        text.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        FrameLayout holder=new FrameLayout(this);holder.setPadding(dp(20),dp(10),dp(20),0);holder.addView(text);
        AlertDialog d=new AlertDialog.Builder(this).setTitle(title).setView(holder)
            .setPositiveButton("ОК",(a,w)->ok.accept(text.getText().toString())).setNegativeButton("Отмена",null).create();
        text.setOnEditorActionListener((v,action,e)->{d.getButton(-1).performClick();return true;});
        d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);d.show();text.requestFocus();
    }
    private void number(Machine m,boolean ram){
        int[] values=m.kind==Kind.ANDROID?
            (!ram?new int[]{2,3,4}:m.android==10&&m.androidSdk?new int[]{2048}:new int[]{2048,2560,3072}):
            m.kind==Kind.OH64?(ram?new int[]{2048,3072,4096}:new int[]{2,3,4}):ram?(m.kind==Kind.SDK64?new int[]{1024,1536,2048,3072}:Machine.RAM):new int[]{1,2,3,4};
        int selected=-1;String[] labels=new String[values.length];
        for(int i=0;i<values.length;i++){
            labels[i]=values[i]+(ram?" МБ":" vCPU");
            if(values[i]==(ram?m.memory:m.cores))selected=i;
        }
        new AlertDialog.Builder(this).setTitle(ram?"Память машины":"Число ядер")
            .setSingleChoiceItems(labels,selected,(d,i)->{d.dismiss();if(ram)m.memory=values[i];else m.cores=values[i];saveDetails(m);})
            .setNegativeButton("Назад",null).show();
    }
    private void startChecked(Machine m){
        ActivityManager.MemoryInfo info=new ActivityManager.MemoryInfo();
        getSystemService(ActivityManager.class).getMemoryInfo(info);
        if(info.availMem>0&&info.availMem<(m.memory+400L)*1048576)
            new AlertDialog.Builder(this).setTitle("Мало свободной памяти")
                .setMessage("Android может закрыть машину. Освободи память или выбери меньший объём ОЗУ.")
                .setNegativeButton("Назад",(d,i)->details(m)).setPositiveButton("Запустить",(d,i)->launch(m))
                .setOnCancelListener(d->details(m)).show();
        else launch(m);
    }
    private void details(Machine m){
        base("details","Машина");current=m;
        LinearLayout banner=panel();
        put(banner,txt(m.type(),13,(m.kind==Kind.OH||m.kind==Kind.OH64)?LILAC:MINT,610),0);
        put(banner,txt(m.name,23,INK,720),8);
        put(banner,primary("▶   Запустить",()->startChecked(m)),18);place(banner,22);
        if(m.kind==Kind.ANDROID&&m.androidSdk){
            AndroidGuest desktop=AndroidGuest.get(m.android);
            boolean installed=desktop.target(library).isDirectory();
            place(entry(installed?"Открыть рабочий стол":"Установить с рабочим столом",
                desktop.build()+" · отдельная машина, данные SDK сохранятся",
                MINT,"▣",()->androidPage(desktop)),14);
        }
        if(m.kind==Kind.OH)place(sub("Профиль ARMv7 · 4 vCPU · 1024 МБ. Для управления используй консоль."),18);
        else{
            place(title("Ресурсы"),22);
            LinearLayout res=row();
            stretch(res,secondary(m.memory+" МБ ОЗУ",()->number(m,true)),0);
            stretch(res,secondary(m.cores+" vCPU",()->number(m,false)),10);place(res,12);
            if(m.isArm64()){
                boolean k=Session.hasKvm();
                place(entry("Ускорение",m.accelerate?(k?"KVM с резервным TCG":"Авто · доступен только TCG"):"Только TCG",ICE,"A64",()->{m.accelerate=!m.accelerate;saveDetails(m);}),12);
            }else if(m.androidDisplay())place(sub("Эмуляция x86-64 на ARM64 · без аппаратного ускорения."),13);
            else place(sub("Программная эмуляция TCG. Начни с 2 ядер и 1536 МБ. Большее число ядер может усилить нагрев."),13);
        }
        if(m.kind==Kind.ISO){
            String[] options={"Быстрый старт Live","Меню ISO и установка","С виртуального диска"};
            boolean fast=m.file("kernel").isFile()&&m.file("initrd.img").isFile();
            int idx=m.diskBoot?2:m.live&&fast?0:1;
            place(title("Загрузка"),23);
            place(entry(options[idx],"Виртуальный диск · до 8 ГиБ",MINT,"ISO",()->{
                int offset=fast?0:1;
                new AlertDialog.Builder(this).setTitle("Способ запуска")
                .setSingleChoiceItems(Arrays.copyOfRange(options,offset,3),idx-offset,(d,i)->{
                    d.dismiss();m.live=i+offset==0;m.diskBoot=i+offset==2;saveDetails(m);
                }).setNegativeButton("Назад",null).show();
            }),12);
            place(sub(new String[]{"Live не сохраняет данные Android. Для установки открой меню ISO.",
                "В установщике выбери виртуальный диск sda. После установки переключись на загрузку с диска.",
                "Для загрузки на диске должна быть установлена система с загрузчиком BIOS."}[idx]),12);
        }
        if(m.kind==Kind.ANDROID){
            AndroidGuest g=m.androidGuest();
            if(g.desktop()){
                place(title("Экран и касания"),22);
                m.autoForm=windowForm();
                place(entry(GuestScreen.LABELS[m.form],"Телефон, Fold или альбомный формат",ICE,"▣",
                    ()->pickForm(m,false)),12);
                place(entry((m.light?"Лёгкий · ":"Чёткий · ")+GuestScreen.label(m.displayMode(),m.light),
                    "Разрешение VirtIO при запуске",MINT,"LCD",()->{m.light=!m.light;saveDetails(m);}),10);
                place(entry(m.multiTouch?"Мультитач":"USB-планшет",m.multiTouch?
                    "До пяти пальцев · нажми для смены режима":"Один указатель · для старых ядер",ICE,"MT",
                    ()->{m.multiTouch=!m.multiTouch;saveDetails(m);}),10);
            }
            if(g.desktop())place(entry(m.slowClock?"TCG · совместимость":"TCG · быстрый режим",
                m.slowClock?"Больше времени для служб Android. При KVM не используется.":"Если Android перезапускается, включи совместимость.",
                ICE,"TCG",()->{m.slowClock=!m.slowClock;saveDetails(m);}),10);
            place(secondary("Подобрать настройки заново",()->{
                ActivityManager.MemoryInfo info=new ActivityManager.MemoryInfo();
                getSystemService(ActivityManager.class).getMemoryInfo(info);
                g.tune(m,info.totalMem,info.availMem,Runtime.getRuntime().availableProcessors());
                m.accelerate=true;saveDetails(m);
            }),12);
            consoleOption(g);
            place(sub(g.desktop()?"Первый запуск может занять больше 10 минут. Данные сохраняются на виртуальном диске.":
                "Только консоль. После загрузки нажми «Версия» или отправь команду через «Ввести команду»."),14);
        }else if(m.kind==Kind.OH64){
            place(entry(m.light?"Лёгкий · 540 × 960":"Чёткий · 720 × 1280",
                "Экран OpenHarmony · VirtIO",LILAC,"LCD",()->{m.light=!m.light;saveDetails(m);}),15);
            place(secondary("Подобрать настройки заново",()->{
                ActivityManager.MemoryInfo info=new ActivityManager.MemoryInfo();
                getSystemService(ActivityManager.class).getMemoryInfo(info);
                OpenHarmony.tune(m,info.totalMem,info.availMem,Runtime.getRuntime().availableProcessors());
                m.accelerate=true;saveDetails(m);
            }),12);
            place(sub("Сборка "+OpenHarmony.VERSION+" · Данные гостя сохраняются. Первый запуск может занять несколько минут."),14);
        }else if(m.kind==Kind.SDK64){
            place(entry(m.light?"Лёгкий · 480 × 800":"Чёткий · 600 × 1024",
                "Экран Android · сенсорный ввод",ICE,"LCD",()->{m.light=!m.light;saveDetails(m);}),16);
            place(sub("Данные сохраняются на диске 2 ГиБ. Первый запуск занимает несколько минут. Для завершения нажми «Выключить» и подтверди действие в Android."),15);
        }else if((m.kind==Kind.ISO&&m.live&&!m.diskBoot)||m.kind==Kind.ARM){
            place(entry(m.light?"Лёгкий · 800 × 600":"Чёткий · 1024 × 768",
                m.kind==Kind.ISO?"Разрешение для Live":"Начальное разрешение VirtIO",ICE,"LCD",()->{
                m.light=!m.light;saveDetails(m);
            }),16);
        }
        place(secondary("Переименовать",()->edit("Название машины",m.name,s->{
            if(s.trim().isEmpty()||s.length()>48){toast("От 1 до 48 символов");return;}m.name=s.trim();saveDetails(m);
        })),24);
        place(button("Удалить машину",PANEL,RED,()->new AlertDialog.Builder(this).setTitle("Удалить "+m.name+"?")
            .setMessage("Все данные виртуального диска и копия образа в TerraEmu будут удалены. Исходный файл сохранится.")
            .setNegativeButton("Отмена",null).setPositiveButton("Удалить",(d,i)->{
                erase(m.root);home();if(m.root.exists())toast("Некоторые файлы не удалены");
            }).show()),10);
    }
    private void demo(){
        Machine test=new Machine(new File(getCacheDir(),"demo"),Kind.DEMO,"Проверка");
        test.root.mkdirs();launch(test);
    }
    private void exitVM(){
        Session s=session;if(s==null)return;
        if(s.vm.kind==Kind.DEMO){s.stop();return;}
        new AlertDialog.Builder(this).setTitle("Остановить машину?")
            .setMessage("Принудительная остановка может повредить виртуальный диск. Сначала выключи систему через её меню или отправь сигнал питания.")
            .setPositiveButton("Остановить",(d,w)->s.stop())
            .setNeutralButton(s.vm.kind==Kind.SDK64?"Выключить":"Питание",
                (d,w)->s.command(s.vm.kind==Kind.SDK64?"sendkey f3 1600":"system_powerdown"))
            .setNegativeButton("Назад",null).show();
    }
    @Override public void onBackPressed(){
        if(session!=null&&immersive)full(false);
        else if(session!=null)exitVM();
        else if(job!=null)cancelImport();
        else if(screen.equals("release"))androidVersions();
        else if(screen.equals("android"))choose();
        else if(!"home".equals(screen))home();
        else super.onBackPressed();
    }
    private final Runnable refreshLog=()->{
        synchronized(logs){logPending=false;if(journal!=null&&console.getVisibility()==View.VISIBLE)journal.setText(logs.toString());}
        if(console!=null)console.post(()->{if(console!=null)console.fullScroll(View.FOCUS_DOWN);});
    };
    private void sendText(){
        Session s=session;if(s==null)return;
        boolean serial=s.vm.isConsole();
        edit(serial?"Команда консоли":"Текст · латиница и цифры","",line->{
            if(serial)s.text(line);
            else if(line.matches("[ -~]{1,512}"))for(char c:line.toCharArray())s.key(c);
            else toast("Поддерживается до 512 символов ASCII");
        });
    }
    @Override public boolean onKeyDown(int code,KeyEvent e){
        if(session!=null&&!session.vm.isConsole()&&code!=KeyEvent.KEYCODE_BACK){
            int symbol;
            switch(code){
                case KeyEvent.KEYCODE_ENTER:symbol=0xff0d;break;
                case KeyEvent.KEYCODE_ESCAPE:symbol=0xff1b;break;
                case KeyEvent.KEYCODE_DEL:symbol=0xff08;break;
                case KeyEvent.KEYCODE_TAB:symbol=0xff09;break;
                case KeyEvent.KEYCODE_DPAD_LEFT:symbol=0xff51;break;
                case KeyEvent.KEYCODE_DPAD_UP:symbol=0xff52;break;
                case KeyEvent.KEYCODE_DPAD_RIGHT:symbol=0xff53;break;
                case KeyEvent.KEYCODE_DPAD_DOWN:symbol=0xff54;break;
                default:symbol=e.getUnicodeChar();if(symbol<32||symbol>126)return super.onKeyDown(code,e);
            }
            session.key(symbol);return true;
        }
        return super.onKeyDown(code,e);
    }
    private void tool(LinearLayout bar,String label,Runnable task){add(bar,secondary(label,task),W,dp(48),6,0);}
    private int windowForm(){
        int width=window.getWidth(),height=window.getHeight();
        Configuration config=getResources().getConfiguration();
        return width>0&&height>0?GuestScreen.choose(width,height):
            GuestScreen.choose(config.screenWidthDp,config.screenHeightDp);
    }
    private void cancelFingers(){if(liveDisplay!=null)liveDisplay.release();}
    private void queueDisplayUpdate(){ui.removeCallbacks(adapt);ui.postDelayed(adapt,350);}
    private void adaptDisplay(){
        if(session==null||!session.vm.androidDisplay())return;
        Machine vm=session.vm;
        if(vm.form==GuestScreen.AUTO&&vm.autoForm!=windowForm()){
            vm.autoForm=windowForm();resizeDisplay(vm);
        }
    }
    private void resizeDisplay(Machine vm){
        if(session==null||session.vm!=vm)return;
        cancelFingers();
        int[] resolution=GuestScreen.size(vm.displayMode(),vm.light);
        session.resize(resolution[0],resolution[1]);
    }
    private void pickForm(Machine vm,boolean running){
        String[] items=GuestScreen.LABELS.clone();
        for(int i=1;i<items.length;i++)items[i]+="   ·   "+GuestScreen.label(i,vm.light);
        new AlertDialog.Builder(this).setTitle("Форма экрана").setSingleChoiceItems(items,vm.form,(d,i)->{
            d.dismiss();vm.form=i;vm.autoForm=windowForm();
            if(!running){saveDetails(vm);return;}
            if(session==null||vm!=session.vm)return;
            resizeDisplay(vm);
            try{vm.save();toast("Если размер не изменился, перезапусти гостевую систему");}
            catch(IOException e){toast("Не удалось запомнить размер");}
        }).setNegativeButton("Отмена",null).show();
    }
    private void full(boolean enable){
        cancelFingers();immersive=enable;
        if(header!=null)header.setVisibility(enable?View.GONE:View.VISIBLE);
        if(tools!=null)tools.setVisibility(enable?View.GONE:View.VISIBLE);
        if(Build.VERSION.SDK_INT>=30){
            WindowInsetsController c=getWindow().getInsetsController();
            if(c!=null){
                c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                if(enable)c.hide(WindowInsets.Type.systemBars());else c.show(WindowInsets.Type.systemBars());
            }
        }else getWindow().getDecorView().setSystemUiVisibility(enable?
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION:0);
        if(enable)toast("Нажми «Назад», чтобы вернуть панели");
    }
    private void takeShot(){
        if(capturing||liveDisplay==null)return;
        Bitmap image=liveDisplay.snapshot();
        if(image==null){toast("Ещё нет изображения");return;}
        capturing=true;
        String title=current.androidDisplay()?"Android-"+current.android:"TerraEmu";
        new Thread(()->{
            boolean ok=false;
            try{GuestShot.write(getContentResolver(),image,title);ok=true;}
            catch(IOException|RuntimeException ignored){}
            finally{image.recycle();}
            boolean saved=ok;
            ui.post(()->{capturing=false;if(!isDestroyed())toast(saved?"Сохранено в Pictures/TerraEmu":"Не удалось записать снимок");});
        },"guest-png").start();
    }
    private void launch(Machine vm){
        vm.autoForm=windowForm();current=vm;screen="vm";window.removeAllViews();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        boolean serial=vm.isConsole();
        LinearLayout body=box(false);window.addView(body,new FrameLayout.LayoutParams(F,F));
        LinearLayout top=row();top.setPadding(dp(12),dp(5),dp(6),dp(5));
        liveStatus=txt("Запуск…",13,MINT,650);stretch(top,liveStatus,0);
        toggle=secondary("Пауза",()->{cancelFingers();if(session!=null)toggle.setText(session.pause()?"Дальше":"Пауза");});
        add(top,toggle,W,dp(44),4,0);
        add(top,button("Стоп",0xff412722,RED,this::exitVM),W,dp(44),6,0);put(body,top,0);
        FrameLayout viewport=new FrameLayout(this);viewport.setBackgroundColor(Color.BLACK);
        add(body,viewport,F,0,0,1);
        Screen display=new Screen();liveDisplay=display;viewport.addView(display,new FrameLayout.LayoutParams(F,F));
        console=new ScrollView(this);journal=txt("",12,MINT,450);journal.setTypeface(Typeface.MONOSPACE);
        journal.setPadding(dp(10),dp(10),dp(10),dp(10));journal.setTextIsSelectable(true);
        console.addView(journal);console.setBackgroundColor(BG);console.setVisibility(serial?View.VISIBLE:View.GONE);
        viewport.addView(console,new FrameLayout.LayoutParams(F,F));
        HorizontalScrollView strip=new HorizontalScrollView(this);strip.setHorizontalScrollBarEnabled(false);
        LinearLayout keys=row();keys.setPadding(0,dp(6),dp(6),dp(6));strip.addView(keys);put(body,strip,0);
        header=top;tools=strip;
        if(!serial){
            tool(keys,"На весь экран",()->full(true));
            tool(keys,"Скриншот",this::takeShot);
            if(vm.androidDisplay())tool(keys,"Формат",()->pickForm(vm,true));
            if(vm.kind==Kind.OH64||vm.kind==Kind.ANDROID){
                tool(keys,"Журнал / экран",()->{
                    cancelFingers();console.setVisibility(console.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE);refreshLog.run();
                });
                tool(keys,"Разбудить",()->{if(session!=null)session.key(0x20);});
            }
            if(vm.kind==Kind.ANDROID){
                tool(keys,"Назад",()->{if(session!=null)session.key(0xff1b);});
                tool(keys,"Домой",()->{if(session!=null)session.command("sendkey home");});
            }
            if(vm.kind==Kind.SDK64){
                String[] names={"Назад","Домой","Недавние","Меню","Питание","Выключить"};
                String[] codes={"esc","f1","f2","f4","f3","f3 1600"};
                for(int i=0;i<names.length;i++){
                    String code=codes[i];
                    tool(keys,names[i],()->{if(session!=null)session.command("sendkey "+code);});
                }
            }
            String[] labels={"Enter","Esc","←","↑","↓","→","⌫","Пробел","Tab"};
            int[] syms={0xff0d,0xff1b,0xff51,0xff52,0xff54,0xff53,0xff08,32,0xff09};
            for(int i=0;i<syms.length;i++){int key=syms[i];tool(keys,labels[i],()->{if(session!=null)session.key(key);});}
        }
        tool(keys,serial?"Ввести команду":"Текст",this::sendText);
        if(serial&&vm.kind==Kind.ANDROID){
            tool(keys,"Версия",()->{if(session!=null)session.text("getprop ro.build.version.release");});
            tool(keys,"Устройство",()->{if(session!=null)session.text("uname -a");});
            tool(keys,"Память",()->{if(session!=null)session.text("df -h /data");});
        }
        if(!serial&&vm.kind!=Kind.OH64&&vm.kind!=Kind.ANDROID)tool(keys,"Журнал / экран",()->{
            console.setVisibility(console.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE);refreshLog.run();
        });
        if(vm.kind!=Kind.SDK64)tool(keys,"Питание",()->{if(session!=null)session.command("system_powerdown");});
        synchronized(logs){logs.setLength(0);logs.append(vm.name).append(" · ").append(vm.type()).append("\n");logPending=false;}
        session=new Session(this,vm,new Session.Listener(){
            public void frame(int w,int h,byte[] pixels){display.update(w,h,pixels);}
            public void log(String text){
                display.bootLog(text);
                synchronized(logs){
                    logs.append(text);if(logs.length()>16384)logs.delete(0,logs.length()-16384);
                    if(!logPending){logPending=true;ui.postDelayed(refreshLog,160);}
                }
            }
            public void state(String label){ui.post(()->{if(current==vm&&session!=null)liveStatus.setText(label);});}
            public void done(String reason){ui.post(()->{
                if(isDestroyed())return;
                if(immersive)full(false);
                ui.removeCallbacks(adapt);header=null;tools=null;liveDisplay=null;
                session=null;ui.removeCallbacks(refreshLog);console=null;journal=null;
                getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                if(vm.kind==Kind.DEMO)home();else details(vm);
                if(!reason.isEmpty())msg("Машина остановлена",reason);
            });}
        });
        refreshLog.run();session.background(!visible);session.start();
    }
    final class Screen extends View {
        private final Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);
        private final RectF area=new RectF();
        private Bitmap bitmap;
        private int finger=-1;
        private final TouchStream contacts=new TouchStream();
        private int drawnW,drawnH;
        private final long started=SystemClock.uptimeMillis();
        private volatile int bootStage;
        private volatile int packages;
        private final boolean androidBoot=current!=null&&current.kind==Kind.ANDROID&&!current.isConsole();
        private final String system=androidBoot?"Android "+current.android:"OpenHarmony";
        private final boolean pcBoot=androidBoot&&current.androidGuest().pc();
        private volatile boolean waiting=androidBoot||(current!=null&&current.kind==Kind.OH64);
        private volatile boolean restarted;
        void bootLog(String line){
            if(!waiting)return;
            if(pcBoot){
                if(line.contains("found at")||line.contains("Bliss"))bootStage=3;
                else if(line.contains("Detecting Android"))bootStage=Math.max(2,bootStage);
                else bootStage=Math.max(1,bootStage);
                return;
            }
            if(androidBoot){
                if(line.contains("zygote' (pid")&&line.contains("received SIG"))restarted=true;
                if(line.contains("sys.boot_completed=1")||line.contains("service 'bootanim' (pid")&&line.contains("exited with status 0")){
                    waiting=false;postInvalidate();return;
                }
                if(line.contains("starting service 'bootanim'")){bootStage=4;restarted=false;}
                else if(line.contains("starting service 'zygote'"))bootStage=Math.max(bootStage,3);
                else if(line.contains("init:")||line.contains("apexd:"))bootStage=Math.max(bootStage,2);
                else if(bootStage==0)bootStage=1;
                return;
            }
            if(line.contains("SetBundleQuota:")&&line.contains("path=/data/app/")){
                packages++;bootStage=4;
            }else if(line.contains("SAMGR:")||line.contains("SAFWK:"))bootStage=Math.max(3,bootStage);
            else if(line.contains("[Init]")||line.contains("F2FS"))bootStage=Math.max(2,bootStage);
            else if(bootStage==0)bootStage=1;
        }
        private void bootStatus(Canvas c){
            long seconds=(SystemClock.uptimeMillis()-started)/1000;
            int x=getWidth()/2,y=getHeight()/2;
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setColor(androidBoot?MINT:LILAC);paint.setTextSize(dp(21));c.drawText(system,x,y-dp(25),paint);
            paint.setColor(INK);paint.setTextSize(dp(14));
            String stage=bootStage==0?"Подключение экрана":bootStage==1?"Запуск ядра":
                bootStage==2?"Инициализация системы":bootStage==3?"Запуск системных служб":
                androidBoot?"Запуск интерфейса":"Настройка приложений · "+packages;
            if(restarted)stage="Перезапуск служб Android";
            c.drawText(stage,x,y+dp(4),paint);
            paint.setTextSize(dp(12));paint.setColor(DIM);
            c.drawText(String.format(Locale.ROOT,"%d:%02d   ·   Журнал доступен внизу",seconds/60,seconds%60),x,y+dp(30),paint);
            if(androidBoot||seconds>90)c.drawText("Коснись экрана, чтобы скрыть статус",x,y+dp(54),paint);
            postInvalidateDelayed(1000);
        }
        Screen(){super(MainActivity.this);setContentDescription("Экран виртуальной машины");}
        synchronized Bitmap snapshot(){
            return bitmap==null?null:bitmap.copy(Bitmap.Config.ARGB_8888,false);
        }
        @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
            release();area.setEmpty();queueDisplayUpdate();
        }
        @Override public void onWindowFocusChanged(boolean focused){
            super.onWindowFocusChanged(focused);if(!focused)release();
        }
        void release(){
            String cancel=contacts.cancel();
            if(session!=null){
                session.contacts(cancel,false);
                if(finger>=0)session.touch(0,0,1);
            }
            finger=-1;
        }
        synchronized void update(int w,int h,byte[] pixels){
            if(waiting&&androidBoot&&h>=640&&(pcBoot||bootStage>=2)){
                // BIOS and kernel text use two colours. Switch as soon as graphics appear.
                int first=0;
                for(int i=0;i<pixels.length;i+=34){
                    int color=(pixels[i]&255)|((pixels[i+1]&255)<<8);
                    if(color==0)continue;
                    if(first==0)first=color;
                    else if(first!=color){waiting=false;break;}
                }
            }else if(waiting&&!androidBoot&&bootStage>=1){
                int bright=0;
                for(int i=1;i<pixels.length;i+=154)
                    if(((pixels[i]&0xff)>32||(pixels[i-1]&31)>8)&&++bright>=40){waiting=false;break;}
            }
            if(bitmap==null||bitmap.getWidth()!=w||bitmap.getHeight()!=h)bitmap=Bitmap.createBitmap(w,h,Bitmap.Config.RGB_565);
            java.nio.ByteBuffer buf=java.nio.ByteBuffer.wrap(pixels);
            if(bitmap.getRowBytes()!=w*2){
                int stride=bitmap.getRowBytes();
                buf=java.nio.ByteBuffer.allocate(bitmap.getByteCount());
                for(int y=0;y<h;y++){buf.position(y*stride);buf.put(pixels,y*w*2,w*2);}buf.rewind();
            }
            bitmap.copyPixelsFromBuffer(buf);postInvalidateOnAnimation();
        }
        @Override protected synchronized void onDraw(Canvas c){
            if(waiting){bootStatus(c);return;}
            if(bitmap==null){
                paint.setColor(DIM);paint.setTextAlign(Paint.Align.CENTER);paint.setTextSize(dp(14));
                c.drawText("Подключаю экран…",getWidth()/2f,getHeight()/2f,paint);return;
            }
            if(drawnW!=bitmap.getWidth()||drawnH!=bitmap.getHeight()){
                release();drawnW=bitmap.getWidth();drawnH=bitmap.getHeight();
            }
            float w=drawnW,h=drawnH,k=Math.min(getWidth()/w,getHeight()/h);
            float x=(getWidth()-w*k)*.5f,y=(getHeight()-h*k)*.5f;area.set(x,y,x+w*k,y+h*k);
            c.drawBitmap(bitmap,null,area,paint);
        }
        @Override public synchronized boolean onTouchEvent(MotionEvent e){
            if(waiting&&e.getActionMasked()==MotionEvent.ACTION_DOWN){
                waiting=false;invalidate();return true;
            }
            if(session==null||area.isEmpty()||bitmap==null)return false;
            int action=e.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN){
                if(!area.contains(e.getX(),e.getY()))return false;finger=e.getPointerId(0);
            }
            if(current.androidDisplay()&&current.multiTouch){
                finger=-1;
                if(action==MotionEvent.ACTION_CANCEL){release();return true;}
                int index=e.getActionIndex(),id=e.getPointerId(index);
                boolean moved=false;
                for(int i=0;i<e.getPointerCount();i++){
                    moved|=contacts.position(e.getPointerId(i),TouchStream.axis(e.getX(i),area.left,area.width()),
                        TouchStream.axis(e.getY(i),area.top,area.height()));
                }
                if(action==MotionEvent.ACTION_DOWN||action==MotionEvent.ACTION_POINTER_DOWN){
                    if(area.contains(e.getX(index),e.getY(index)))
                        session.contacts(contacts.down(id,TouchStream.axis(e.getX(index),area.left,area.width()),
                            TouchStream.axis(e.getY(index),area.top,area.height())),false);
                }else if(action==MotionEvent.ACTION_MOVE)session.contacts(contacts.move(),true);
                else if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_POINTER_UP){
                    if(moved)session.contacts(contacts.move(),true);
                    session.contacts(contacts.up(id),false);
                }
                return true;
            }
            if(finger<0)return true;
            int idx=e.findPointerIndex(finger);
            if(idx<0||action==MotionEvent.ACTION_CANCEL){session.touch(0,0,1);finger=-1;return true;}
            if(action==MotionEvent.ACTION_POINTER_DOWN)return true;
            if(action==MotionEvent.ACTION_POINTER_UP&&e.getActionIndex()!=idx)return true;
            int x=(int)((e.getX(idx)-area.left)*bitmap.getWidth()/area.width());
            int y=(int)((e.getY(idx)-area.top)*bitmap.getHeight()/area.height());
            boolean up=action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_POINTER_UP;
            session.touch(x,y,up?1:action==MotionEvent.ACTION_DOWN?0:2);
            if(up)finger=-1;return true;
        }
    }
    final class Layers extends View {
        Layers(){super(MainActivity.this);}
        @Override protected void onDraw(Canvas canvas){
            canvas.scale(getWidth()/145f,getHeight()/171f);
            canvas.translate(76,85);
            Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(.8f);p.setColor(0x295ab79d);
            for(int i=0;i<5;i++)canvas.drawCircle(0,0,52+i*12,p);
            p.setStyle(Paint.Style.FILL);p.setColor(MINT);canvas.drawCircle(-45,-51,2.1f,p);
            canvas.drawCircle(47,47,1.3f,p);p.setColor(ICE);canvas.drawCircle(32,-55,1.6f,p);
            canvas.scale(.93f,.93f);p.setStrokeJoin(Paint.Join.ROUND);
            Path tile=new Path();tile.moveTo(-54,0);tile.lineTo(0,-29);tile.lineTo(54,0);tile.lineTo(0,29);tile.close();
            for(int i=2;i>=0;i--){
                canvas.save();canvas.translate(0,(i-1)*21);
                p.setStyle(Paint.Style.FILL);p.setColor(new int[]{0xff3f8655,0xff20776e,0xff174f4c}[i]);p.setShader(null);
                for(int j=6;j>=1;j--){canvas.save();canvas.translate(0,j);canvas.drawPath(tile,p);canvas.restore();}
                p.setShader(new LinearGradient(-39,-30,39,23,new int[]{0xffe6ffba,0xff7ee8b7,0xff3c9f96}[i],new int[]{0xff8ce6a0,0xff43ab92,0xff27655f}[i],Shader.TileMode.CLAMP));
                canvas.drawPath(tile,p);p.setShader(null);p.setStyle(Paint.Style.STROKE);p.setColor(0x94c9ffe1);
                canvas.drawPath(tile,p);canvas.restore();
            }
            p.setStyle(Paint.Style.FILL);p.setColor(0xff174a36);Path arrow=new Path();
            arrow.moveTo(-10,-31);arrow.lineTo(17,-21);arrow.lineTo(-10,-11);arrow.close();canvas.drawPath(arrow,p);
        }
    }
}
