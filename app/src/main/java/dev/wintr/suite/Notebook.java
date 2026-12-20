package dev.wintr.suite;

import android.app.*;
import android.content.*;
import android.os.Bundle;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.io.*;
import android.net.Uri;
import java.nio.charset.StandardCharsets;
import static dev.wintr.suite.Home.*;

/** Small, local notes. We never read window contents, clipboard or web history. */
public final class Notebook extends Desk {
    private SharedPreferences data;
    private EditText search;
    private LinearLayout items;
    private TextView count,restore;
    private Runnable undo;
    private int shown=40;
    private static final int EXPORT_JSON=51,EXPORT_MD=52,IMPORT=53;
    private boolean pinnedOnly=false;
    private void files(){
        new AlertDialog.Builder(this).setTitle("Мои заметки")
            .setItems(new String[]{"Сохранить копию · JSON","Экспорт для чтения · Markdown","Добавить из копии · JSON"},
            (dialog,index)->{
                try{
                    if(index==2){
                        startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                            .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),IMPORT);
                    }else{
                        if(data.getAll().isEmpty()){toast("Сначала создай заметку");return;}
                        Intent create=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                            .setType(index==0?"application/json":"text/markdown")
                            .putExtra(Intent.EXTRA_TITLE,"Wintr Notes"+(index==0?".json":".md"));
                        startActivityForResult(create,index==0?EXPORT_JSON:EXPORT_MD);
                    }
                }catch(ActivityNotFoundException e){toast("Установи приложение для выбора файлов");}
            }).setNegativeButton("Отмена",null).show();
    }
    @Override protected void onActivityResult(int request,int result,Intent intent){
        super.onActivityResult(request,result,intent);
        if(request<EXPORT_JSON||request>IMPORT||result!=RESULT_OK||intent==null||intent.getData()==null)return;
        Uri uri=intent.getData();
        if(!"content".equals(uri.getScheme())){toast("Нужен файл из хранилища Android");return;}
        io.execute(()->{
            try{
                if(request==IMPORT){
                    List<NotebookBackup.Entry> incoming;
                    try(InputStream in=getContentResolver().openInputStream(uri)){
                        if(in==null)throw new IOException();
                        incoming=NotebookBackup.read(in);
                    }
                    runOnUiThread(()->{
                        if(isDestroyed()||isFinishing())return;
                        new AlertDialog.Builder(this).setTitle("Записей в файле · "+incoming.size())
                        .setMessage("Твои заметки сохранятся. Повторы с тем же текстом и источником будут пропущены.")
                        .setNegativeButton("Отмена",null).setPositiveButton("Добавить",(dialog,i)->{
                            int count=NotebookBackup.merge(data,incoming);
                            refresh();toast("Добавлено · "+count);
                        }).show();
                    });
                }else{
                    List<NotebookBackup.Entry> entries=NotebookBackup.snapshot(data.getAll());
                    ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                    try(Writer writer=new OutputStreamWriter(bytes,StandardCharsets.UTF_8)){
                        NotebookBackup.export(entries,writer,request==EXPORT_MD);
                    }
                    if(request==EXPORT_JSON&&bytes.size()>NotebookBackup.MAX_BYTES)throw new IOException();
                    try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){
                        if(out==null)throw new IOException();
                        bytes.writeTo(out);
                    }
                    runOnUiThread(()->toast("Сохранено заметок · "+entries.size()));
                }
            }catch(IOException|RuntimeException e){
                runOnUiThread(()->toast(request==IMPORT?"Не удалось прочитать копию Wintr Notes · JSON до 16 МБ":"Не удалось записать файл"));
            }
        });
    }

    private static SharedPreferences notes(Context c){return c.getSharedPreferences("one.notes",MODE_PRIVATE);}
    @Override public void onCreate(Bundle b){
        super.onCreate(b);openPage("Блокнот",LEMON);data=notes(this);
        button("＋   Новая заметка",true,()->edit(this,"",null,this::refresh));
        search=input("Найти по тексту или приложению",false);
        LinearLayout filters=new LinearLayout(this);filters.setGravity(Gravity.CENTER_VERTICAL);
        TextView star=btn("☆   Только важные",false,()->{});
        star.setOnClickListener(v->{
            shown=40;pinnedOnly=!pinnedOnly;star.setText(pinnedOnly?"★   Важные":"☆   Только важные");
            star.setTextColor(pinnedOnly?LEMON:LIGHT);refresh();
        });
        filters.addView(star,new LinearLayout.LayoutParams(0,-2,1));
        filters.addView(new Space(this),d(8),1);
        filters.addView(btn("Файлы  •••",false,this::files));page.addView(filters);
        space(10);
        restore=btn("Заметка удалена   ·   Вернуть",false,()->{
            if(undo!=null){undo.run();undo=null;restore.setVisibility(View.GONE);refresh();}
        });
        restore.setVisibility(View.GONE);page.addView(restore,-1,-2);
        space(12);count=note("");items=group();page.addView(items,-1,-2);
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int before,int after){}
            public void afterTextChanged(Editable s){}
            public void onTextChanged(CharSequence s,int start,int before,int after){shown=40;refresh();}
        });
    }
    @Override protected void onResume(){super.onResume();refresh();}
    static String source(String key){return key.isEmpty()?"Блокнот":WintrDock.title(key);}
    public static void capture(Activity a,String value){
        String origin=a instanceof Home?"":a.getClass().getName();
        if(value.length()>12000){
            Toast.makeText(a,"Слишком длинная запись. Скопируй фрагмент до 12 000 знаков.",Toast.LENGTH_LONG).show();
            return;
        }
        edit(a,origin,null,()->{},value);
    }
    static void edit(Activity a,String origin,String id,Runnable done){
        edit(a,origin,id,done,"");
    }
    static void edit(Activity a,String origin,String id,Runnable done,String initial){
        SharedPreferences store=notes(a);
        EditText field=new EditText(a);
        field.setHint("Запиши идею, ссылку или позицию…");field.setGravity(Gravity.TOP|Gravity.START);
        field.setMinLines(4);field.setMaxLines(10);field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(12000)});
        if(initial.length()>12000){Toast.makeText(a,"Сократи запись до 12 000 знаков",Toast.LENGTH_LONG).show();return;}
        field.setText(id==null?initial:store.getString("text/"+id,""));field.setSelection(field.length());
        int space=Math.round(20*a.getResources().getDisplayMetrics().density);
        FrameLayout inset=new FrameLayout(a);inset.setPadding(space,space/2,space,0);inset.addView(field);
        AlertDialog dlg=new AlertDialog.Builder(a).setTitle(source(origin))
            .setView(inset).setPositiveButton("Сохранить",null)
            .setNegativeButton("Отмена",null).create();
        dlg.setOnShowListener(x->dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String text=field.getText().toString().trim();
            if(text.isEmpty()){field.setError("Напиши текст");return;}
            String key=id==null?UUID.randomUUID().toString():id;
            store.edit().putString("text/"+key,text).putLong("time/"+key,System.currentTimeMillis())
                .putString("origin/"+key,origin).apply();
            dlg.dismiss();done.run();
            Toast.makeText(a,"Сохранено в блокноте",Toast.LENGTH_SHORT).show();
        }));
        field.requestFocus();
        dlg.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE|WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        dlg.show();
    }
    private void refresh(){
        items.removeAllViews();
        String q=search.getText().toString().trim().toLowerCase(Locale.ROOT);
        ArrayList<String> order=new ArrayList<>();
        for(String key:data.getAll().keySet())if(key.startsWith("text/")){
            String id=key.substring(5);
            if(pinnedOnly&&!data.getBoolean("star/"+id,false))continue;
            String all=source(data.getString("origin/"+id,""))+" "+data.getString(key,"");
            if(all.toLowerCase(Locale.ROOT).contains(q))order.add(id);
        }
        order.sort(Comparator.comparing((String id)->!data.getBoolean("star/"+id,false))
            .thenComparing((String id)->-data.getLong("time/"+id,0)));
        count.setText(order.isEmpty()?(q.isEmpty()&&!pinnedOnly?"Зажми W в игре или приложении и выбери «Быстрая заметка». Твои записи останутся на этом устройстве.":"Заметок не найдено"):"Заметок · "+order.size());
        for(int pos=0;pos<Math.min(order.size(),shown);pos++){
            String id=order.get(pos);
            String key=data.getString("origin/"+id,""),text=data.getString("text/"+id,"");
            boolean pinned=data.getBoolean("star/"+id,false);
            LinearLayout card=group();card.setPadding(d(15),d(13),d(15),d(10));card.setBackground(bg(CARD));
            String date=android.text.format.DateFormat.format("dd.MM.yyyy  HH:mm",data.getLong("time/"+id,0)).toString();
            TextView subtitle=txt((pinned?"★   ":"")+source(key)+"    ·    "+date,13,LEMON,true);
            card.addView(subtitle);
            TextView view=txt(text,17,LIGHT,false);view.setMaxLines(5);view.setEllipsize(TextUtils.TruncateAt.END);
            view.setPadding(0,d(9),0,d(3));card.addView(view);
            card.setOnClickListener(v->edit(this,key,id,this::refresh));
            TextView actions=txt("Действия   •••",14,LILAC,true);actions.setMinHeight(d(44));
            actions.setOnClickListener(v->actions(id,key,text,pinned));card.addView(actions);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=d(12);
            items.addView(card,lp);
        }
        if(order.size()>shown)items.addView(btn("Ещё заметки  ·  "+(order.size()-shown),false,()->{
            shown+=40;refresh();
        }),-1,-2);
    }
    private void actions(String id,String key,String text,boolean pinned){
        new AlertDialog.Builder(this).setTitle(source(key)).setItems(new String[]{
            "Изменить",pinned?"Открепить":"Закрепить","Копировать","Поделиться","Удалить"
        },(dialog,item)->{
            switch(item){
                case 0:edit(this,key,id,this::refresh);break;
                case 1:data.edit().putBoolean("star/"+id,!pinned).apply();refresh();break;
                case 2:getSystemService(android.content.ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Wintr One",text));toast("Скопировано");break;
                case 3:startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,text),"Поделиться"));break;
                case 4:new AlertDialog.Builder(this).setTitle("Удалить заметку?").setNegativeButton("Отмена",null)
                    .setPositiveButton("Удалить",(d,w)->{
                        long time=data.getLong("time/"+id,0);
                        undo=()->{
                            if(!data.contains("text/"+id))
                                data.edit().putString("text/"+id,text).putString("origin/"+id,key)
                                    .putBoolean("star/"+id,pinned).putLong("time/"+id,time).apply();
                        };
                        restore.setVisibility(View.VISIBLE);
                        data.edit().remove("text/"+id).remove("origin/"+id).remove("star/"+id).remove("time/"+id).apply();
                        refresh();
                        restore.post(()->restore.requestRectangleOnScreen(
                            new android.graphics.Rect(0,0,restore.getWidth(),restore.getHeight())));
                    }).show();break;
            }
        }).show();
    }
}
