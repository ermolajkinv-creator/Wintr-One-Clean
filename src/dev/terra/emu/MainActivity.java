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
    private final StringBuilder logs=new StringBuilder();
    private final Handler ui=new Handler(Looper.getMainLooper());
    private File library;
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
        if(b!=null && b.containsKey("picking"))picking=Kind.valueOf(b.getString("picking"));
        home();
    }
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);if(picking!=null)b.putString("picking",picking.name());}
    @Override protected void onStart(){super.onStart();visible=true;if(session!=null)session.background(false);}
    @Override protected void onStop(){visible=false;if(session!=null)session.background(true);super.onStop();}
    @Override protected void onDestroy(){
        if(session!=null)session.stop();if(job!=null)job.interrupt();ui.removeCallbacksAndMessages(null);super.onDestroy();
    }
    @Override public void onConfigurationChanged(Configuration c){
        super.onConfigurationChanged(c);
        if(session==null&&job==null){if(screen.equals("new"))choose();else if(screen.equals("details"))details(current);else home();}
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
        }else add(top,secondary("‹",this::home),dp(44),dp(44),0,0);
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
        put(text,txt("Запуск из образа",13,0xffbbd0c8,440),5);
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
            put(empty,sub("Добавь Android ARM64, Android-x86 или OpenHarmony."),7);
            put(empty,button("Где взять образ?",CONTROL,MINT,this::images),14);place(empty,13);
        }
        for(Machine m:all)place(entry(m.name,m.type()+"   ·   "+m.memory+" МБ",
            m.kind==Kind.OH?LILAC:m.isArm64()?ICE:MINT,m.kind==Kind.OH?"OH":m.isArm64()?"A64":"x86",()->details(m)),10);
        place(title("Инструменты"),23);
        place(entry("Проверка запуска","CPU, экран и клавиатура без ОС",LILAC,"▶",this::demo),12);
        place(entry("Образы систем","Android ARM64, x86 и OpenHarmony",ICE,"ISO",this::images),9);
    }
    private void guide(){
        new AlertDialog.Builder(this).setTitle("TerraEmu 0.2")
        .setMessage("Для начала запусти проверку и нажми Enter. Для Android ARM64 открой «Создать» → «Android ARM64». Скачай ZIP и выбери его без распаковки. Для Android-x86 используй ISO.\n\nARM64 использует KVM только при доступе к /dev/kvm. На большинстве телефонов работает программный режим TCG. Игры с 3D и загрузка Android могут идти медленно.\n\nМашина ставится на паузу в фоне. Выключай гостевую систему перед выходом. Используй доверенные образы. Сеть и общие папки отключены.")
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
    private void images(){
        String[] options={"Android 6.0 ARM64  ·  242 МиБ","Android-x86 4.4-r5  ·  441 МиБ","Android-x86 9.0-r2  ·  921 МиБ","OpenHarmony  ·  документация"};
        new AlertDialog.Builder(this).setTitle("Образы систем")
            .setItems(options,(dialog,i)->{
                if(i==0){androidArm();return;}
                if(i==3){go(Machine.OH_INFO);return;}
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
        place(entry("Android ARM64","Android 6.0 · ZIP из Android SDK",ICE,"A64",this::androidArm),12);
        place(entry("Android-x86","Загрузочный ISO · Live или установка",MINT,"ISO",()->pick(Kind.ISO)),12);
        place(entry("Диск x86-64","Raw IMG с загрузчиком BIOS",MINT,"x86",()->pick(Kind.X86)),10);
        place(entry("Диск ARM64","UEFI · плата virt · VirtIO · KVM или TCG",ICE,"A64",()->pick(Kind.ARM)),10);
        place(title("OpenHarmony"),24);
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
        if(request!=51||result!=RESULT_OK||picking==null||data==null||data.getData()==null)return;
        Uri uri=data.getData();Kind type=picking;picking=null;
        if(!"content".equals(uri.getScheme())){toast("Нужен файл из хранилища");return;}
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
        int[] values=ram?(m.kind==Kind.SDK64?new int[]{1024,1536,2048,3072}:Machine.RAM):new int[]{1,2,3,4};
        int selected=-1;String[] labels=new String[values.length];
        for(int i=0;i<values.length;i++){
            labels[i]=values[i]+(ram?" МБ":" vCPU");
            if(values[i]==(ram?m.memory:m.cores))selected=i;
        }
        new AlertDialog.Builder(this).setTitle(ram?"Память машины":"Число ядер")
            .setSingleChoiceItems(labels,selected,(d,i)->{d.dismiss();if(ram)m.memory=values[i];else m.cores=values[i];saveDetails(m);})
            .setNegativeButton("Назад",null).show();
    }
    private void details(Machine m){
        base("details","Машина");current=m;
        LinearLayout banner=panel();
        put(banner,txt(m.type(),13,m.kind==Kind.OH?LILAC:MINT,610),0);
        put(banner,txt(m.name,23,INK,720),8);
        put(banner,primary("▶   Запустить",()->{
            ActivityManager.MemoryInfo info=new ActivityManager.MemoryInfo();
            getSystemService(ActivityManager.class).getMemoryInfo(info);
            if(info.availMem>0&&info.availMem<(m.memory+400L)*1048576)
                new AlertDialog.Builder(this).setTitle("Мало свободной памяти")
                    .setMessage("Android может закрыть машину. Освободи память или выбери меньший объём ОЗУ.")
                    .setNegativeButton("Назад",null).setPositiveButton("Запустить",(d,i)->launch(m)).show();
            else launch(m);
        }),18);place(banner,22);
        if(m.kind==Kind.OH)place(sub("Профиль ARMv7 · 4 vCPU · 1024 МБ. Для управления используй консоль."),18);
        else{
            place(title("Ресурсы"),22);
            LinearLayout res=row();
            stretch(res,secondary(m.memory+" МБ ОЗУ",()->number(m,true)),0);
            stretch(res,secondary(m.cores+" vCPU",()->number(m,false)),10);place(res,12);
            if(m.isArm64()){
                boolean k=Session.hasKvm();
                place(entry("Ускорение",m.accelerate?(k?"KVM с резервным TCG":"Авто · доступен только TCG"):"Только TCG",ICE,"A64",()->{m.accelerate=!m.accelerate;saveDetails(m);}),12);
            }else place(sub("Программная эмуляция TCG. Начни с 2 ядер и 1536 МБ. Большее число ядер может усилить нагрев."),13);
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
        if(m.kind==Kind.SDK64){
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
        if(session!=null)exitVM();
        else if(job!=null)cancelImport();
        else if(!"home".equals(screen))home();
        else super.onBackPressed();
    }
    private final Runnable refreshLog=()->{
        synchronized(logs){logPending=false;if(journal!=null&&console.getVisibility()==View.VISIBLE)journal.setText(logs.toString());}
        if(console!=null)console.post(()->{if(console!=null)console.fullScroll(View.FOCUS_DOWN);});
    };
    private void sendText(){
        Session s=session;if(s==null)return;
        boolean serial=s.vm.kind==Kind.OH;
        edit(serial?"Команда консоли":"Текст · латиница и цифры","",line->{
            if(serial)s.text(line);
            else if(line.matches("[ -~]{1,512}"))for(char c:line.toCharArray())s.key(c);
            else toast("Поддерживается до 512 символов ASCII");
        });
    }
    @Override public boolean onKeyDown(int code,KeyEvent e){
        if(session!=null&&session.vm.kind!=Kind.OH&&code!=KeyEvent.KEYCODE_BACK){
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
    private void launch(Machine vm){
        current=vm;screen="vm";window.removeAllViews();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        boolean serial=vm.kind==Kind.OH;
        LinearLayout body=box(false);window.addView(body,new FrameLayout.LayoutParams(F,F));
        LinearLayout top=row();top.setPadding(dp(12),dp(5),dp(6),dp(5));
        liveStatus=txt("Запуск…",13,MINT,650);stretch(top,liveStatus,0);
        toggle=secondary("Пауза",()->{if(session!=null)toggle.setText(session.pause()?"Дальше":"Пауза");});
        add(top,toggle,W,dp(44),4,0);
        add(top,button("Стоп",0xff412722,RED,this::exitVM),W,dp(44),6,0);put(body,top,0);
        FrameLayout viewport=new FrameLayout(this);viewport.setBackgroundColor(Color.BLACK);
        add(body,viewport,F,0,0,1);
        Screen display=new Screen();viewport.addView(display,new FrameLayout.LayoutParams(F,F));
        console=new ScrollView(this);journal=txt("",12,MINT,450);journal.setTypeface(Typeface.MONOSPACE);
        journal.setPadding(dp(10),dp(10),dp(10),dp(10));journal.setTextIsSelectable(true);
        console.addView(journal);console.setBackgroundColor(BG);console.setVisibility(serial?View.VISIBLE:View.GONE);
        viewport.addView(console,new FrameLayout.LayoutParams(F,F));
        HorizontalScrollView strip=new HorizontalScrollView(this);strip.setHorizontalScrollBarEnabled(false);
        LinearLayout keys=row();keys.setPadding(0,dp(6),dp(6),dp(6));strip.addView(keys);put(body,strip,0);
        if(!serial){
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
        if(!serial)tool(keys,"Журнал / экран",()->{
            console.setVisibility(console.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE);refreshLog.run();
        });
        if(vm.kind!=Kind.SDK64)tool(keys,"Питание",()->{if(session!=null)session.command("system_powerdown");});
        synchronized(logs){logs.setLength(0);logs.append(vm.name).append(" · ").append(vm.type()).append("\n");logPending=false;}
        session=new Session(this,vm,new Session.Listener(){
            public void frame(int w,int h,byte[] pixels){display.update(w,h,pixels);}
            public void log(String text){
                synchronized(logs){
                    logs.append(text);if(logs.length()>16384)logs.delete(0,logs.length()-16384);
                    if(!logPending){logPending=true;ui.postDelayed(refreshLog,160);}
                }
            }
            public void state(String label){ui.post(()->{if(current==vm&&session!=null)liveStatus.setText(label);});}
            public void done(String reason){ui.post(()->{
                if(isDestroyed())return;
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
        Screen(){super(MainActivity.this);setContentDescription("Экран виртуальной машины");}
        synchronized void update(int w,int h,byte[] pixels){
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
            if(bitmap==null){
                paint.setColor(DIM);paint.setTextAlign(Paint.Align.CENTER);paint.setTextSize(dp(14));
                c.drawText("Подключаю экран…",getWidth()/2f,getHeight()/2f,paint);return;
            }
            float w=bitmap.getWidth(),h=bitmap.getHeight(),k=Math.min(getWidth()/w,getHeight()/h);
            float x=(getWidth()-w*k)*.5f,y=(getHeight()-h*k)*.5f;area.set(x,y,x+w*k,y+h*k);
            c.drawBitmap(bitmap,null,area,paint);
        }
        @Override public synchronized boolean onTouchEvent(MotionEvent e){
            if(session==null||area.isEmpty()||bitmap==null)return false;
            int action=e.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN){
                if(!area.contains(e.getX(),e.getY()))return false;finger=e.getPointerId(0);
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
