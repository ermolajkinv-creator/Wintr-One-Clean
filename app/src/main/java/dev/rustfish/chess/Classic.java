package dev.rustfish.chess;
import dev.wintr.suite.R;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import java.io.*;

public class Classic extends Activity {
    static final int PAPER=0xfff0f3ee, DIM=0xffa4b7b7, FIRE=0xffff9866, BG=0xff101719, PAD=0xff1d292d;
    final ExecutorService queue=Executors.newSingleThreadExecutor();
    SharedPreferences prefs;
    final ArrayList<String> moves=new ArrayList<>();
    List<String> legal=Collections.emptyList();
    String fen="",status="",hint="",select="";
    int side,depth,epoch;
    String notation="";
    static final String[] LEVELS={"1 · Случайные ходы","2 · Новичок","3 · Любитель","4 · Тактик","5 · Клубный","6 · Опытный","7 · Эксперт","8 · Максимум"};
    boolean flipped,busy,white;
    BoardView board;
    static final int[][] PALETTES={{0xffe6e3d2,0xff648f8a},{0xfff0e2c9,0xffaf7952},{0xffdeeaff,0xff537ab0},{0xffeee5fd,0xff8979ac}};
    int palette;
    boolean coordinates;
    void appearance(){
        String[] options={"Лагуна","Орех","Лёд","Сирень",coordinates?"Скрыть координаты":"Показать координаты","Сохранить FEN в блокнот","Сохранённые партии"};
        options[palette]="✓   "+options[palette];
        new AlertDialog.Builder(this).setTitle("Шахматная доска").setItems(options,(dialog,i)->{
            if(i==6){slots();return;}
            if(i==5){if(!busy&&!fen.isEmpty())dev.wintr.suite.Notebook.capture(this,fen);return;}
            if(i==4)coordinates=!coordinates;else palette=i;
            prefs.edit().putInt("palette",palette).putBoolean("coordinates",coordinates).apply();
            board.invalidate();
        }).setNegativeButton("Закрыть",null).show();
    }
    TextView title,history,above,below,score;
    HorizontalScrollView track;
    int dp(int d){return Math.round(getResources().getDisplayMetrics().density*d);}
    LinearLayout line(boolean col){
        LinearLayout l=new LinearLayout(this);
        l.setOrientation(col?1:0); l.setGravity(Gravity.CENTER_VERTICAL);return l;
    }
    GradientDrawable shape(int color,int r){
        GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(r));return g;
    }
    TextView txt(String s,int size,int color){
        TextView t=new TextView(this);t.setText(s);t.setTextColor(color);t.setTextSize(size);t.setSingleLine();
        t.setTypeface(Typeface.create(t.getResources().getFont(dev.wintr.suite.R.font.terra_family),500,false));return t;
    }
    void fill(LinearLayout l,View v){l.addView(v,new LinearLayout.LayoutParams(0,-2,1));}
    View button(int icon,String label,Runnable job){
        ImageView v=new ImageView(this);v.setImageResource(icon);
        v.setContentDescription(label);v.setPadding(dp(11),dp(11),dp(11),dp(11));v.setColorFilter(PAPER);
        v.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x55ffffff),shape(PAD,14),null));
        v.setOnClickListener(x->job.run());return v;
    }
    void tool(LinearLayout bar,int id,String label,Runnable f){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(48),1);p.setMargins(dp(3),0,dp(3),0);
        bar.addView(button(id,label,f),p);
    }
    public void onCreate(Bundle b){
        super.onCreate(b);
        prefs=getSharedPreferences("rustfish-v2",0);
        String old=prefs.getString("line","");if(!old.isEmpty())Collections.addAll(moves,old.split(" "));
        side=prefs.getInt("side",0); depth=prefs.getInt("skill",Math.min(8,prefs.getInt("depth",3)+2)); flipped=prefs.getBoolean("flip",side==1);
        drawUI();reload();
    }
    public void onConfigurationChanged(android.content.res.Configuration c){super.onConfigurationChanged(c); drawUI();render();history.setText(notation);}
    void drawUI(){
        getWindow().getDecorView().setSystemUiVisibility(1792);
        LinearLayout root=line(true);root.setBackgroundColor(BG);
        root.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft()+dp(12),i.getSystemWindowInsetTop()+dp(4),i.getSystemWindowInsetRight()+dp(12),i.getSystemWindowInsetBottom()+dp(10));return i;});
        LinearLayout bar=line(false);
        ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.logo);bar.addView(logo,dp(41),dp(41));
        palette=prefs.getInt("palette",0);coordinates=prefs.getBoolean("coordinates",true);
        title=txt(" Rustfish  ▾",21,PAPER);title.setOnClickListener(v->appearance());title.setContentDescription("Настроить доску");fill(bar,title);
        TextView start=txt("＋  Партия",15,BG);start.setGravity(17);start.setBackground(shape(FIRE,22));
        start.setOnClickListener(v->newGame());bar.addView(start,dp(114),dp(42));
        root.addView(bar,-1,dp(56));
        boolean wide=getResources().getDisplayMetrics().widthPixels>getResources().getDisplayMetrics().heightPixels;
        LinearLayout area=line(!wide);root.addView(area,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout play=line(true),controls=line(true);play.setGravity(Gravity.CENTER);controls.setGravity(Gravity.CENTER);
        if(wide){area.addView(play,new LinearLayout.LayoutParams(0,-1,1.3f));area.addView(controls,new LinearLayout.LayoutParams(0,-1,1));}
        else {area.addView(play,new LinearLayout.LayoutParams(-1,0,1));area.addView(controls,-1,-2);}
        above=txt("",15,DIM);below=txt("",15,DIM);
        int row=dp(wide?27:40);
        play.addView(above,-1,row);
        board=new BoardView();play.addView(board,new LinearLayout.LayoutParams(-1,0,1));
        play.addView(below,-1,row);
        above.setOnClickListener(v->chooseSkill(-1));below.setOnClickListener(v->chooseSkill(-1));
        score=txt("",16,FIRE);score.setGravity(17);controls.addView(score,-1,dp(36));
        history=txt("",14,PAPER);history.setTextIsSelectable(true);history.setGravity(17);
        track=new HorizontalScrollView(this);track.setBackground(shape(PAD,12));track.setPadding(dp(12),0,dp(12),0);
        track.addView(history,-2,-1);controls.addView(track,-1,dp(42));
        LinearLayout tools=line(false);
        tool(tools,R.drawable.ic_undo,"Отменить ход",this::undo);
        tool(tools,R.drawable.ic_hint,"Подсказка",()->{if(!busy&&inGame())search(true);});
        tool(tools,R.drawable.ic_flip,"Повернуть доску",()->{flipped=!flipped;prefs.edit().putBoolean("flip",flipped).apply();render();});
        tool(tools,R.drawable.ic_bot,"Сложность",()->chooseSkill(-1));
        tool(tools,R.drawable.ic_moves,"Запись партии",this::exportPGN);
        tool(tools,R.drawable.ic_terminal,"UCI и FEN",this::console);
        controls.addView(tools,-1,dp(68));setContentView(root);root.requestApplyInsets();
    }
    void newGame(){
        String[] sides={"За белых","За чёрных","Вдвоём на телефоне","Сохранённые партии","Просмотр по ходам"};
        new AlertDialog.Builder(this).setTitle("Новая партия").setItems(sides,(dialog,i)->{
            if(i==4){replay();return;}
            if(i==3){slots();return;}
            if(i==2){reset(i,depth);return;}
            chooseSkill(i);
        }).setNegativeButton("Отмена",null).show();
    }
    void chooseSkill(int i){
        if(i<0&&side==2){Toast.makeText(this,"В этой партии играют два человека",Toast.LENGTH_SHORT).show();return;}
        new AlertDialog.Builder(this).setTitle("Сложность Rustfish").setSingleChoiceItems(LEVELS,depth-1,(d,j)->{
            d.dismiss();
            if(i>=0)reset(i,j+1);
            else {depth=j+1;prefs.edit().putInt("skill",depth).apply();reload();}
        }).setNegativeButton("Отмена",null).show();
    }
    void exportPGN(){
        if(busy||fen.isEmpty())return;
        String result=inGame()?"*":status.equals("mate")?(white?"0-1":"1-0"):"1/2-1/2";
        String pgn="[Event \"Rustfish\"]\n[White \""+(side==1?"Rustfish":"Player 1")+"\"]\n[Black \""+(side==0?"Rustfish":"Player 2")+"\"]\n[Result \""+result+"\"]\n\n"+notation.trim().replaceAll(" +"," ")+" "+result;
        TextView log=txt(pgn,15,PAPER);log.setTextIsSelectable(true);log.setSingleLine(false);log.setPadding(dp(20),dp(10),dp(20),dp(10));
        ScrollView scroll=new ScrollView(this);scroll.addView(log);
        new AlertDialog.Builder(this).setTitle("Партия · PGN").setView(scroll).setNegativeButton("Закрыть",null)
           .setNeutralButton("Копировать",(d,j)->getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("PGN",pgn)))
           .setPositiveButton("Отправить",(d,j)->startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,pgn),"Поделиться PGN"))).show();
    }
    private void saveSlot(int slot){
        String key="slot/"+slot+"/";
        String seat=side==2?"Двое":(side==0?"Белые":"Чёрные")+" · "+LEVELS[depth-1];
        String date=android.text.format.DateFormat.format("dd.MM.yy  HH:mm",System.currentTimeMillis()).toString();
        prefs.edit().putString(key+"moves",String.join(" ",moves)).putInt(key+"level",depth)
            .putInt(key+"side",side).putBoolean(key+"flip",flipped)
            .putString(key+"title",seat+"   ·   "+date+"\n"+(notation.isEmpty()?"Начало партии":notation.trim().replaceAll(" +"," "))).apply();
    }
    private void backupGame(){
        if(!moves.isEmpty()&&!String.join(" ",moves).equals(prefs.getString("slot/0/moves",null)))saveSlot(0);
    }
    private void slots(){
        String[] names=new String[6];
        for(int i=0;i<names.length;i++){
            String label=prefs.getString("slot/"+i+"/title","");
            if(label.length()>65)label=label.substring(0,63)+"…";
            names[i]=(i==0?"Предыдущая":("№ "+i))+"   ·   "+(label.isEmpty()?(i==0?"Пока нет":"Сохранить сюда"):label.replace("\n","   "));
        }
        new AlertDialog.Builder(this).setTitle("Сохранённые партии").setItems(names,(d,i)->slotActions(i))
            .setNegativeButton("Закрыть",null).show();
    }
    private void slotActions(int slot){
        String key="slot/"+slot+"/";
        boolean saved=prefs.contains(key+"moves");
        if(slot==0&&!saved){Toast.makeText(this,"Здесь останется предыдущая партия после начала новой",Toast.LENGTH_LONG).show();return;}
        AlertDialog.Builder dialog=new AlertDialog.Builder(this).setTitle(slot==0?"Предыдущая партия":"Партия № "+slot)
            .setMessage(prefs.getString(key+"title","Сохранить текущую позицию вместе с историей ходов?"))
            .setNegativeButton("Назад",(d,i)->slots());
        if(saved)dialog.setPositiveButton("Продолжить",(d,i)->{
            // Read the complete snapshot before rotating the automatic backup.
            String line=prefs.getString(key+"moves","");
            int seat=prefs.getInt(key+"side",0),skill=prefs.getInt(key+"level",3);
            boolean reverse=prefs.getBoolean(key+"flip",false);
            backupGame();moves.clear();if(!line.isEmpty())Collections.addAll(moves,line.split(" "));
            side=seat;depth=skill;flipped=reverse;
            prefs.edit().putInt("side",side).putInt("skill",depth).putBoolean("flip",flipped).putString("line",line).apply();
            reload();
        });
        if(slot>0)dialog.setNeutralButton(saved?"Заменить":"Сохранить",(d,i)->{
            Runnable write=()->{
                if(busy){Toast.makeText(this,"Дождись завершения хода",Toast.LENGTH_SHORT).show();return;}
                saveSlot(slot);Toast.makeText(this,"Партия сохранена",Toast.LENGTH_SHORT).show();
            };
            if(saved)new AlertDialog.Builder(this).setTitle("Заменить сохранение № "+slot+"?")
                .setNegativeButton("Отмена",null).setPositiveButton("Заменить",(v,k)->write.run()).show();
            else write.run();
        });
        dialog.show();
    }
    void reset(int i,int level){
        backupGame();
        side=i;depth=level;flipped=side==1;moves.clear();
        prefs.edit().putBoolean("flip",flipped).putInt("side",side).putInt("skill",depth).apply();reload();
    }
    void undo(){
        int n=moves.size();if(n==0||side==1&&n==1)return;
        moves.remove(n-1);
        if(side!=2&&moves.size()>0&&moves.size()%2!=side)moves.remove(moves.size()-1);
        reload();
    }
    boolean inGame(){return status.equals("playing")||status.equals("check");}
    boolean cpu(){return side!=2&&(white?0:1)!=side;}
    interface Result{void accept(String reply);}
    void command(String cmd,Result result){
        commandAt(moves.size(),cmd,result);
    }
    void commandAt(int size,String cmd,Result result){
        final String pre="position startpos moves "+String.join(" ",moves.subList(0,size));
        final int request=epoch;
        queue.execute(()->{
            java.lang.Process p=null;
            try {
                p=new ProcessBuilder(new File(getApplicationInfo().nativeLibraryDir,"librustfish.so").getPath()).redirectErrorStream(true).start();
                try(OutputStream out=p.getOutputStream()){
                    out.write((pre+"\n"+cmd+"\nquit\n").getBytes("UTF-8"));
                }
                StringBuilder data=new StringBuilder();
                try(BufferedReader br=new BufferedReader(new InputStreamReader(p.getInputStream()))){
                    for(String s;(s=br.readLine())!=null;)data.append(s).append('\n');
                }
                if(p.waitFor()!=0 || data.length()==0)throw new IOException(data.toString());
                runOnUiThread(()->{
                    if(request!=epoch||isDestroyed())return;
                    try{result.accept(data.toString().trim());}catch(RuntimeException e){failure(e);}
                });
            }catch(Exception e){runOnUiThread(()->{if(request==epoch&&!isDestroyed())failure(e);});}
            finally{if(p!=null)p.destroy();}
        });
    }
    void failure(Exception e){
        busy=false;status="";score.setText("Ошибка движка");android.util.Log.e("Rustfish","Engine",e);
    }
    void reload(){
        epoch++;select="";hint="";busy=true;render();
        command("snapshot",r->{
            String[] fields=r.substring(r.indexOf("state|")).split("\\|",-1);
            fen=fields[1]; white=fen.split(" ")[1].equals("w");status=fields[2];
            legal=Arrays.asList(fields[3].split(" "));
            String[] san=fields[4].split(" ");StringBuilder sb=new StringBuilder();
            for(int i=0;i<san.length;i++){if(i%2==0)sb.append("  ").append(i/2+1).append(". ");sb.append(san[i]).append("  ");}
            notation=moves.isEmpty()?"":sb.toString();history.setText(moves.size()==0?" Выбери фигуру, затем клетку":sb.toString());track.post(()->track.fullScroll(View.FOCUS_RIGHT));
            prefs.edit().putString("line",String.join(" ",moves)).apply();
            busy=false;render();if(cpu()&&inGame())search(false);
        });
    }
    void search(boolean suggest){
        busy=true;render();command("go level "+(suggest?6:depth),r->{
            String m=r.substring(r.lastIndexOf("bestmove ")+9).trim().split("\\s+")[0];
            if(!legal.contains(m))throw new IllegalStateException(m);
            busy=false;
            if(suggest){hint=m;select="";render();}else play(m);
        });
    }
    void play(String move){moves.add(move);reload();}
    String name(boolean w){return (w?"Белые":"Чёрные")+(side==2?"":((w?0:1)==side?"   ·   Вы":"   ·   "+LEVELS[depth-1]+"  ▾"));}
    void render(){
        above.setText(name(flipped));below.setText(name(!flipped));
        above.setTextColor(flipped==white?PAPER:DIM);below.setTextColor(flipped!=white?PAPER:DIM);
        String s=side==2?(white?"Ход белых":"Ход чёрных"):"Ваш ход";
        switch(status){
            case "check":s="Шах  ·  "+s;break;
            case "mate":s="Мат  ·  Победа "+(white?"чёрных":"белых");break;
            case "stalemate":s="Пат  ·  Ничья";break;
            case "fifty":s="Ничья  ·  50 ходов";break;
            case "material":s="Недостаточно фигур для мата";break;
            case "repetition":s="Ничья  ·  Повторение";break;
        }
        score.setText(busy?"Rustfish думает…":hint.isEmpty()?s:"Подсказка   "+hint);board.invalidate();
    }
    void tap(String sq){
        if(!inGame()||busy||cpu())return;
        if(!select.isEmpty()){
            ArrayList<String> list=new ArrayList<>();
            for(String m:legal)if(m.startsWith(select+sq))list.add(m);
            if(list.size()==1){play(list.get(0));return;}
            if(list.size()>1){
                String base=select+sq;
                new AlertDialog.Builder(this).setTitle("Превращение").setItems(new String[]{"Ферзь","Ладья","Слон","Конь"},(d,i)->play(base+"qrbn".charAt(i))).show();return;
            }
        }
        hint="";boolean valid=false;for(String m:legal)if(m.startsWith(sq))valid=true;
        select=valid&&!select.equals(sq)?sq:"";render();
    }
    void console(){
        LinearLayout pane=line(true);pane.setPadding(dp(20),dp(10),dp(20),0);
        TextView out=txt(fen,14,PAPER);out.setSingleLine(false);out.setTextIsSelectable(true);out.setTypeface(Typeface.MONOSPACE);
        ScrollView scroll=new ScrollView(this);scroll.addView(out);pane.addView(scroll,-1,dp(140));
        EditText input=new EditText(this);input.setSingleLine();input.setHint("uci, d, go perft 3, go depth 4");pane.addView(input);
        Button run=new Button(this);run.setText("Выполнить");pane.addView(run);
        run.setOnClickListener(v->{String q=input.getText().toString().trim();
            if(q.matches("uci|isready|d|snapshot|go level [1-8]|go (perft|depth) [1-4]")){out.setText("…");command(q,out::setText);}
            else out.setText("Команды для текущей позиции\nuci, isready, d, snapshot, go perft 1–4, go depth 1–4, go level 1–8");
        });
        new AlertDialog.Builder(this).setTitle("Rustfish  /  UCI").setView(pane).setNegativeButton("Закрыть",null).setPositiveButton("Копировать FEN",(d,i)->getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("FEN",fen))).show();
    }
    protected void onDestroy(){epoch++;queue.shutdownNow();super.onDestroy();}


    void replay(){
        if(busy||moves.isEmpty()){
            Toast.makeText(this,busy?"Дождись ответа движка":"Сначала сделай ход",Toast.LENGTH_SHORT).show();
            return;
        }
        LinearLayout body=line(true);
        body.setPadding(dp(12),dp(10),dp(12),dp(8));body.setBackgroundColor(BG);
        BoardView preview=new BoardView();
        preview.replayFen=fen;
        preview.setContentDescription("Доска просмотра");
        preview.setClickable(false);
        TextView state=txt("",16,PAPER);state.setGravity(17);
        body.addView(state,-1,dp(38));
        body.addView(preview,-1,Math.min(dp(344),getResources().getDisplayMetrics().heightPixels*49/100));
        LinearLayout row=line(false);
        int count=moves.size();
        String[] played=notation.trim().replaceAll("[0-9]+[.]\\s*","").split("\\s+");
        int[] cursor={count},ticket={0};
        AlertDialog dialog=new AlertDialog.Builder(this).setView(body).create();
        class Stepper {
            void go(int i){
                cursor[0]=Math.max(0,Math.min(i,count));
                int pos=cursor[0],job=++ticket[0];
                String text=pos==0?"Старт":((pos+1)/2)+(pos%2==1?". ":"… ")+(pos<=played.length?played[pos-1]:moves.get(pos-1));
                state.setText(text+"    ·    "+pos+" / "+count);
                if(pos==count){set(pos,fen);return;}
                commandAt(pos,"snapshot",s->{
                    if(job!=ticket[0]||!dialog.isShowing())return;
                    set(pos,s.substring(s.indexOf("state|")).split("\\|",-1)[1]);
                });
            }
            void set(int pos,String f){
                preview.replayFen=f;preview.replayLast=pos==0?"":moves.get(pos-1);
                preview.invalidate();
            }
        }
        Stepper steps=new Stepper();
        String[] labels={"Старт","Назад","Вперёд","Конец","Готово"};
        for(int i=0;i<5;i++){
            int action=i;
            TextView v=txt(labels[i],13,i==4?FIRE:PAPER); v.setGravity(17);v.setPadding(0,0,0,0);
            v.setOnClickListener(x->{
                if(action==4){dialog.dismiss();return;}
                steps.go(action==0?0:action==3?count:cursor[0]+(action==1?-1:1));
            });
            row.addView(v,new LinearLayout.LayoutParams(0,dp(48),1));
        }
        body.addView(row);dialog.show();steps.go(count);
    }

    class BoardView extends View {
        String replayFen,replayLast="";
        final String key="PNBRQKpnbrqk";
        final Drawable[] pieces=new Drawable[12];
        final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
        float tile,x0,y0;
        BoardView(){
            super(Classic.this);setContentDescription("Шахматная доска");setClickable(true);
            int[] ids={R.drawable.wp,R.drawable.wn,R.drawable.wb,R.drawable.wr,R.drawable.wq,R.drawable.wk,R.drawable.bp,R.drawable.bn,R.drawable.bb,R.drawable.br,R.drawable.bq,R.drawable.bk};
            for(int i=0;i<ids.length;i++)pieces[i]=getDrawable(ids[i]);
        }
        String id(int i){int j=flipped?63-i:i;return ""+(char)('a'+j%8)+(char)('8'-j/8);}
        public boolean performClick(){super.performClick();return true;}
        public boolean onTouchEvent(android.view.MotionEvent e){
            if(replayFen!=null)return true;
            int x=(int)Math.floor((e.getX()-x0)/tile),y=(int)Math.floor((e.getY()-y0)/tile);
            if(e.getActionMasked()==1&&x>=0&&y>=0&&x<8&&y<8){performClick();tap(id(8*y+x));}
            return true;
        }
        protected void onDraw(Canvas c){
            tile=Math.min(getWidth(),getHeight())/8f;x0=(getWidth()-8*tile)/2;y0=(getHeight()-8*tile)/2;
            String shown=replayFen==null?fen:replayFen;
            if(shown.isEmpty())return;
            int[] indices=new int[64];Arrays.fill(indices,-1);int n=0;
            for(char k:shown.split(" ")[0].toCharArray()){
                if(k=='/')continue;if(Character.isDigit(k))n+=k-'0';else indices[n++]=key.indexOf(k);
            }
            String highlight=replayFen!=null?replayLast:hint.isEmpty()?(moves.isEmpty()?"":moves.get(moves.size()-1)):hint;
            c.save();c.translate(x0,y0);
            Path clip=new Path();clip.addRoundRect(0,0,tile*8,tile*8,dp(9),dp(9),Path.Direction.CW);c.clipPath(clip);
            for(int i=0;i<64;i++){
                int file=i%8,row=i/8,idx=indices[flipped?63-i:i];float x=file*tile,y=row*tile;
                String sq=id(i);boolean light=(file+row)%2==0;
                int color=PALETTES[palette][light?0:1];
                if(highlight.contains(sq))color=light?0xffffd896:0xffdc9e60;
                if(replayFen==null&&select.equals(sq))color=FIRE;
                if(replayFen==null&&status.equals("check")&&idx==(white?5:11))color=0xffdb6352;
                pen.setColor(color);c.drawRect(x,y,x+tile+0.5f,y+tile+0.5f,pen);
                if(idx>=0){
                    Drawable d=pieces[idx];d.setBounds(Math.round(x+tile*.03f),Math.round(y+tile*.03f),Math.round(x+tile*.97f),Math.round(y+tile*.97f));d.draw(c);
                }
                if(replayFen==null&&!select.isEmpty())for(String m:legal)if(m.startsWith(select+sq)){
                    pen.setColor(0x880f3030);
                    if(idx>=0){pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(tile*.075f);}
                    c.drawCircle(x+tile/2,y+tile/2,tile*(idx>=0?.45f:.135f),pen);pen.setStyle(Paint.Style.FILL);break;
                }
                pen.setTextSize(tile*.20f);pen.setColor(light?0xff406665:0xfff0f3db);pen.setTypeface(Typeface.create(getResources().getFont(dev.wintr.suite.R.font.terra_family),Typeface.BOLD));
                if(coordinates&&file==0)c.drawText(sq.substring(1),x+tile*.05f,y+tile*.21f,pen);
                if(coordinates&&row==7)c.drawText(sq.substring(0,1),x+tile*.8f,y+tile*.94f,pen);
            }
            c.restore();
        }
    }
}
