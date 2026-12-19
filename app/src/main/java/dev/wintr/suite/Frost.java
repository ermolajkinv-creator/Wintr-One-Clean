package dev.wintr.suite;
import android.os.Bundle;
import android.content.*;
import android.widget.*;
import android.view.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.concurrent.atomic.AtomicInteger;
import static dev.wintr.suite.Home.*;

public final class Frost extends Desk {
    File model;
    TextView report,answer,ask;
    EditText prompt;
    volatile java.lang.Process task;
    volatile boolean busy;
    final AtomicInteger generation=new AtomicInteger();
    void status(int id,String s){runOnUiThread(()->{if(generation.get()==id)report.setText(s);});}
    void active(boolean yes){busy=yes;ask.setText(yes?"Остановить":"Ответить на устройстве");if(yes)getWindow().addFlags(128);else getWindow().clearFlags(128);}
    void halt(){
        generation.incrementAndGet();java.lang.Process proc=task;if(proc!=null)proc.destroyForcibly();active(false);
    }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);openPage("Gemma 4 E4B",LEMON);
        model=new File(getFilesDir(),"gemma-e4b.g4r");
        note("Frost   /   Rust · CPU · Q4\nЭкспериментальный текстовый режим. На телефоне ответ может занять несколько минут.");
        button("Выбрать файл .g4r",false,()->{
            if(busy)return;
            startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),82);
        });
        report=note(model.exists()?"Файл модели на устройстве":"Для импорта нужно около 4,7 ГБ. Конвертер есть в архиве проекта.");
        prompt=input("Короткий вопрос",true);
        prompt.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(1200)});
        ask=btn("Ответить на устройстве",true,this::send);page.addView(ask,-1,-2);space(15);
        answer=txt("",17,LIGHT,false);answer.setTextIsSelectable(true);page.addView(answer);space(18);
        button("В блокнот",false,()->{
            String text=answer.getText().toString().trim();
            if(text.isEmpty())toast("Сначала получи ответ");else Notebook.capture(this,text);
        });
        button("Gemma 4 E4B в LocalMind  ↗",false,()->startActivity(new Intent().setClassName(this,"com.localmind.chat.MainActivity").putExtra("showE4B",true)));
        button("Оригинальная модель Google  ↗",false,()->web("https://huggingface.co/google/gemma-4-E4B-it"));
        button("Удалить импортированную копию",false,()->{
            if(!model.exists()||busy)return;
            new android.app.AlertDialog.Builder(this).setTitle("Удалить копию в Frost?").setMessage("Исходный файл останется на устройстве.")
            .setPositiveButton("Удалить",(dialog,j)->report.setText(model.delete()?"Копия удалена":"Ошибка удаления")).setNegativeButton("Отмена",null).show();
        });
    }
    @Override protected void onActivityResult(int request,int result,Intent i){
        super.onActivityResult(request,result,i);
        if(request!=82||result!=RESULT_OK||i==null||i.getData()==null||busy)return;
        final int id=generation.incrementAndGet();active(true);status(id,"Импорт…");
        io.execute(()->{
            File partial=null;
            try{
                partial=File.createTempFile("frost-",".part",getFilesDir());
                try(InputStream src=getContentResolver().openInputStream(i.getData());FileOutputStream out=new FileOutputStream(partial)){
                    if(src==null)throw new IOException();
                    byte[] buf=new byte[1024*1024];long n=0,last=0;
                    for(int len;(len=src.read(buf))!=-1;){
                        if(id!=generation.get())return;n+=len;if(n>4800000000L)throw new IOException();
                        if(n-last>=64*1024*1024){last=n;status(id,"Скопировано "+n/1048576+" МиБ");}out.write(buf,0,len);
                    }
                }
                if(id!=generation.get())return;
                java.lang.Process p=new ProcessBuilder(binary(this),"check",partial.getPath()).start();task=p;
                if(p.waitFor()!=0)throw new IOException();
                if(id!=generation.get())return;
                Files.move(partial.toPath(),model.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);status(id,"Gemma 4 E4B · готово");
            }catch(Exception e){status(id,"Не удалось импортировать. Проверь место и формат .g4r.");}
            finally{task=null;if(partial!=null)partial.delete();runOnUiThread(()->{if(generation.get()==id)active(false);});}
        });
    }
    void send(){
        if(busy){halt();report.setText("Остановлено");return;}
        String s=prompt.getText().toString().trim();
        if(!model.isFile()){toast("Сначала выбери файл модели");return;}
        if(s.isEmpty()){prompt.requestFocus();return;}
        int id=generation.incrementAndGet();active(true);answer.setText("");status(id,"Загружаю модель…");
        io.execute(()->{
            try{
                if(id!=generation.get())return;
                java.lang.Process proc=new ProcessBuilder(binary(this),"answer",model.getPath(),"64").start();task=proc;
                if(id!=generation.get()){proc.destroyForcibly();return;}
                try(OutputStream o=proc.getOutputStream()){o.write(s.getBytes(StandardCharsets.UTF_8));}
                Thread diagnostics=new Thread(()->{
                    try(BufferedReader err=new BufferedReader(new InputStreamReader(proc.getErrorStream()))){
                        for(String line;(line=err.readLine())!=null;)status(id,line.matches("[0-9]+ / [0-9]+")?"Токены запроса · "+line:line);
                    }catch(IOException ignored){}
                });diagnostics.start();
                try(InputStreamReader in=new InputStreamReader(proc.getInputStream(),StandardCharsets.UTF_8)){
                    char[] buf=new char[256];for(int n;(n=in.read(buf))!=-1;){String piece=new String(buf,0,n);runOnUiThread(()->{if(id==generation.get()){report.setText("Генерация…");answer.append(piece);}});}
                }
                if(proc.waitFor()==0){diagnostics.join();status(id,"Готово · до 64 токенов");}
                else status(id,"Проверь модель и длину запроса");
            }catch(Exception e){status(id,"Не удалось запустить Frost");}
            finally{java.lang.Process p=task;if(p!=null)p.destroy();task=null;runOnUiThread(()->{if(id==generation.get())active(false);});}
        });
    }
    protected void onDestroy(){halt();super.onDestroy();}
}
