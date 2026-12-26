'use strict';
// The academy owns a separate board. It never writes to the game, engine or review.
const School=(()=>{
 const root=$('academy'), board=$('studyBoard');
 const chapters=Curriculum.map((group,i)=>({...group,list:group.list.map(([id,title,goal,clue,why,setup])=>
  ({id,title,goal,clue,why,setup,piece:group.icon,chapter:i}))}));
 const all=chapters.flatMap(g=>g.list);
 const state=get('schoolV1',{scores:{},stars:[],missed:[],last:'',day:''});
 const save=()=>store('schoolV1',state);
 let stamp,daily;
 const active=()=>!root.hidden;
 const finished=q=>state.scores[q.id]>0;
 const name=q=>chapters[q.chapter]?.name||'Свободная практика';
 const starred=q=>state.stars.includes(q.id);
 const btn=(code,text,svg='',cl='secondary')=>action('study'+code,text,svg,cl);
 const tool=(code,label,svg,on=false)=>'<button data-do="study'+code+'" aria-label="'+label+'" title="'+label+'" class="'+(on?'lit':'')+'">'+icon(svg)+'</button>';
 const art=(p,color)=>'<span class="pieceTile" style="--tile:'+color+'"><img alt="" src="'+path(p)+'"></span>';
 let s=null,filter='all',timer=null,gesture=null,areas=get('zones',true),scroll=0;
 function clear(){
  clearTimeout(timer);gesture=s=null;board.innerHTML='';$('teacher').innerHTML=''
 }
 function close(){
  clear();root.hidden=true;document.body.classList.remove('learning');draw()
 }
 function back(){
  if(s)catalog();else close()
 }
 function open(){
  if(pending||running||!fen){notice('Дождись ответа движка');return}
  if(Practice.active())Practice.exit();
  stopTalk();dismiss();root.hidden=false;document.body.classList.add('learning');
  filter='all';scroll=0;catalog()
 }
 function catalog(){
  const day=new Date();
  stamp=Date.UTC(day.getFullYear(),day.getMonth(),day.getDate())/86400000;
  daily=all[stamp%all.length];
  clear();$('library').hidden=false;$('classroom').hidden=true;
  $('schoolTitle').textContent='Уроки';
  const n=all.filter(finished).length, last=all.find(q=>q.id===state.last);
  const next=last&&!finished(last)?last:all.find(q=>!finished(q))||all[0];
  const cards=chapters.map((group,i)=>{
   const list=group.list.filter(q=>filter==='all'||(filter==='star'?starred(q):state.missed.includes(q.id)));
   if(!list.length)return '';
   return '<section class="chapter"><div class="spread">'+art(group.icon,group.color)+
    '<h2>'+group.name+'</h2><small>'+group.list.filter(finished).length+' / '+group.list.length+'</small></div>'+
    list.map(q=>'<div class="exercise"><button data-do="studyGo:'+q.id+'">'+
     '<span class="ordinal '+(finished(q)?'done':'')+'">'+(finished(q)?icon('check'):group.list.indexOf(q)+1)+'</span>'+
     '<span>'+q.title+'<small>'+(state.missed.includes(q.id)?'Повторить':state.scores[q.id]===2?'Без подсказки':finished(q)?'Пройдено':q.setup?'С ответами соперника':SchoolPositions[q.id].fen.includes(' b ')?'Ход чёрных':'Ход белых')+'</small></span></button>'+
     tool('Save:'+q.id,starred(q)?'Убрать из избранного':'В избранное','save',starred(q))+'</div>').join('')+'</section>'
  }).join('');
  $('schoolInfo').textContent=n+' из '+all.length;
  $('library').innerHTML='<div class="studyHero"><div><small>'+name(next)+'</small><h2>'+next.title+'</h2>'+
   '<div class="meter"><i style="width:'+100*n/all.length+'%"></i></div>'+
   btn('Go:'+next.id,n===all.length?'Пройти заново':state.last?'Продолжить':'Начать урок','right','primary')+'</div>'+
   '<div class="studyArt"><img src="'+path('K')+'" alt=""><img src="'+path(next.piece)+'" alt=""></div></div>'+
   '<div class="daily">'+row('studyGo:'+daily.id,'Задача дня',daily.title,'<i>'+icon('target')+'</i>',state.day===stamp)+'</div>'+
   '<div class="sandbox">'+btn('Free:R','Ладья','dice')+btn('Free:Q','Ферзь','dice')+btn('Tasks','Задачи','list')+'</div>'+
   '<div class="filters">'+[['all','Все'],['star','Избранное'],['hard','Повторить']].map(([key,title])=>
     '<button data-do="studyFilter:'+key+'" class="'+(key===filter?'current':'')+'">'+title+'</button>').join('')+'</div>'+
   '<div class="course">'+(cards||'<p>'+(filter==='star'?'Нажми на закладку рядом с уроком, чтобы сохранить его здесь.':'Сюда попадут задания, где понадобилась подсказка или ещё одна попытка.')+'</p>')+'</div>';
  root.scrollTop=scroll
 }
 function start(q,again){
  if(!$('library').hidden)scroll=root.scrollTop;
  const previous=again?s:null;
  clear();
  $('library').hidden=true;$('classroom').hidden=false;root.scrollTop=0;
  $('schoolTitle').textContent=name(q);
  s={q,pick:'',tip:'',msg:'',last:'',turns:[],missed:!!previous?.missed&&!previous.done,reverse:!!previous?.reverse,thinking:false,done:false,win:false};
  if(!q.free){state.last=q.id;save()}
  if(q.setup){
   s.engine=Endgame.table(q.piece);
   s.p=previous?.initial||(q.free?s.engine.random():q.setup.split(' ').map(Endgame.parse));
   s.initial=s.p;
  }else{
   const pos=SchoolPositions[q.id];
   s.f=pos.fen;s.reverse=color(s.f)===1;s.check=pos.checked
  }
  paint()
 }
 function random(piece){
  start({free:true,piece,setup:'random',title:piece==='R'?'Мат ладьёй':'Мат ферзём',
   goal:'Поставь мат с этой позиции. Сужай пространство, подводи короля и следи за патом.',
   why:'Ты поставил мат в свободной игре. Попробуй другую расстановку.'})
 }
 function recordMistake(){
  s.missed=true;
  if(!s.q.free&&!state.missed.includes(s.q.id)){state.missed.push(s.q.id);save()}
 }
 function finish(win,text){
  const q=s.q;
  s.done=true;s.win=win;s.msg=text;s.thinking=false;
  if(!win)recordMistake();
  if(win&&!q.free){
   state.scores[q.id]=Math.max(state.scores[q.id]||0,s.missed?1:2);
   if(!s.missed)state.missed=state.missed.filter(id=>id!==q.id);
   if(q===daily)state.day=stamp;
   save()
  }
  fx(win?'end':'move');paint(s.last)
 }
 function options(){
  if(!s||s.done||s.thinking)return [];
  return s.engine?s.engine.moves(s.p).map(q=>Endgame.move(s.p,q)):SchoolPositions[s.q.id].legal
 }
 function drawStudy(anim){
  const {q,p,engine,pick,last,reverse,tip}=s;
  const f=engine?'8/8/8/8/8/8/8/8 '+(s.thinking||s.win?'b':'w'):s.f;
  const diagram=engine?Endgame.render(p,q.piece):decode(f);
  drawBoard(board,{f,board:diagram,last,check:engine?engine.check(p):s.check,anim,reverse,pick,allowed:options(),tip,badgeAt:0});
  if(areas&&engine)for(const a of Endgame.covered(p))board.querySelector('[data-sq="'+a+'"]').classList.add('covered');
 }
 function paint(anim){
  const {q,p,engine,done,win,thinking,turns}=s;
  drawStudy(anim);
  const title=done?(win?(engine?'Мат!':'Верно!'):'Ничья'):q.title;
  const status=done?(win?'Выполнено':'Ещё попытка'):thinking?'Ход чёрных':!engine&&color(s.f)?'Ход чёрных':'Ход белых';
  $('schoolInfo').textContent=q.free?'':(all.indexOf(q)+1)+' / '+all.length;
  const footer=tool('Again','Сначала','restart')+(engine?tool('Undo','Отменить ход','undo')+tool('Zones','Поля под защитой короля','shield',areas):'')+
    tool('Flip','Повернуть доску','flip')+(q.free?tool('Free:'+q.piece,'Случайная позиция','dice'):tool('Save:'+q.id,'Закладка','save',starred(q)));
  const control=done?btn('Again','Ещё раз','restart')+btn(win?'Next':'Undo',win?(q.free?'Другая позиция':q===all.at(-1)?'К урокам':'Дальше'):'Отменить ход',win?'right':'undo','primary'):
    btn('Guide','Правило','book')+btn('Hint',s.tip.length===2?'Показать ход':s.tip?'Скрыть':'Подсказка','bulb','primary');
  $('teacher').innerHTML='<div class="spread"><span class="drillTag">'+status+'</span><small>'+
    (engine?'Твоих ходов · '+turns.length:'Задача в один ход')+'</small></div>'+
    '<h2>'+esc(title)+'</h2><p aria-live="polite" class="'+(s.bad&&!win?'warn':'')+'">'+esc(s.msg||q.goal)+'</p>'+
    '<div class="drillActions">'+control+'</div><div class="studyTools">'+footer+'</div>';
  if(engine&&!turns.length)$('teacher').querySelector('[data-do=studyUndo]').disabled=true;
  if(thinking)$('teacher').querySelectorAll('.drillActions button').forEach(b=>b.disabled=true)
 }
 function undo(){
  if(!s.engine||!s.turns.length)return;
  clearTimeout(timer);const prior=s.turns.pop();
  Object.assign(s,prior,{tip:'',pick:'',thinking:false,done:false,win:false,bad:false,msg:prior.advice||''});paint()
 }
 function attempt(m){
  const {q,p,engine}=s;
  s.pick=s.tip='';s.bad=false;
  if(!engine){
   const result=SchoolPositions[q.id].answers[m];
   if(!result){
    recordMistake();s.bad=true;
    s.msg='Ход допустим, но цель другая. '+q.clue;
    return paint()
   }
   s.last=m;s.f=result[0];s.check=['mate','check'].includes(result[1]);
   return finish(true,q.why)
  }
  const next=engine.moves(p).find(a=>Endgame.move(p,a)===m);
  if(!next)return;
  s.turns.push({p,last:s.last,advice:s.advice});s.p=next;s.last=m;
  const reply=engine.defend(next);
  if(!reply){
   if(engine.check(next)){
    const perfect=s.turns.length*2-1===engine.value(s.initial);
    const example=q.id!=='kiss'||m==='e7g7';
    return finish(true,q.free||(perfect&&example)?q.why:
     'Король под шахом, и ему некуда отойти. '+(q.piece==='R'?'Ладья и король закрыли все выходы.':'Ферзь и король закрыли все выходы.'))
   }
   s.msg='Пат. Ходов у соперника нет, но шаха тоже нет. Оставь ему выход или дай шах.';
   return finish(false,s.msg)
  }
  s.thinking=true;s.msg=engine.check(next)?'Шах! Чёрный король ищет выход.':'Соперник выбирает ответ.';
  fx(engine.check(next)?'check':'move');paint(m);
  timer=setTimeout(()=>{
   s.thinking=false;s.last=Endgame.move(next,reply);s.p=reply;
   if(reply[1]<0)return finish(false,'Чёрный король забрал фигуру. Держи её подальше от него или под защитой своего короля.');
   if(s.turns.length>=50)return finish(false,'Прошло 50 ходов без взятия. Попробуй сократить путь к мату.');
   if(s.turns.filter(t=>t.p.every((a,i)=>reply[i]===a)).length>=2)return finish(false,'Позиция повторилась трижды. Попробуй другой план.');
   const left=engine.value(reply);
   s.advice=s.msg=left===1?'Мат в один ход! Найди шах, после которого королю некуда идти.':
    Endgame.near(reply[1],reply[2])&&!Endgame.near(reply[0],reply[1])?'Твоя фигура под ударом. Уведи её или защити королём.':
    left>=engine.value(p)?'Путь к мату стал длиннее. Можно продолжить или отменить ход.':'Сужай пространство. Подводи короля, пока соперник не сможет отступить дальше.';
   fx('move');paint(s.last)
  },motion?440:100)
 }
 function guide(){
  s.bad=false;s.tip=s.pick='';
  s.msg=s.engine?(s.q.piece==='R'?'Отрежь ряд ладьёй. Поставь королей напротив через клетку и дай шах сбоку. Зелёные точки отмечают закрытые твоим королём поля.':
   'Ферзь отрезает ряды и диагонали. Подведи короля и не закрывай последнюю клетку без шаха. Зелёные точки показывают защиту короля.'):SchoolRules[s.q.id];
  if(s.engine)areas=true;
  paint()
 }
 function hint(){
  const {q,p,engine}=s;
  s.bad=false;s.pick='';
  if(s.tip.length===4){s.tip='';s.msg=s.advice||'';return paint()}
  recordMistake();
  const next=engine?.best(p);
  const move=engine?Endgame.move(p,next):Object.keys(SchoolPositions[q.id].answers)[0];
  const from=move.slice(0,2),to=move.slice(2);
  if(!s.tip){
   s.tip=from;
   s.msg='Обрати внимание на поле '+from+'. '+(!engine?q.clue:
    engine.value(p)===1?'Нужен решающий шах.':next[0]!==p[0]?'Сыграй королём. Помоги своей фигуре закрыть пути отхода.':
    engine.check(next)?'Дай шах, чтобы оттеснить короля.':'Переставь фигуру и сохрани контроль над доской.');
  }else{
   s.tip=move;s.pick=from;
   s.msg=from+' → '+to+'. '+(!q.free&&!s.turns.length?q.clue:engine.value(p)===1?'Этот ход ставит мат.':
    next[0]!==p[0]?'Король помогает ограничить соперника.':'Это один из кратчайших путей к мату.')
  }
  paint()
 }
 function pick(a){
  if(!s||!a||s.thinking||s.done)return;
  const legal=options(),m=s.pick+a;
  if(legal.includes(m))return attempt(m);
  if(legal.some(m=>m.startsWith(a))){
   s.pick=s.pick===a&&s.tip.length!==4?'':a;s.bad=false;
   if(s.tip&&!s.tip.startsWith(a)){s.tip='';s.msg=s.advice||''}
   return paint()
  }
  if(s.pick){
   s.bad=true;
   s.msg=s.engine&&s.pick===Endgame.cell(s.p[0])&&Endgame.near(Endgame.parse(a),s.p[2])?
    'Короли не могут стоять вплотную. Между ними нужна хотя бы одна клетка.':
    'Так ходить нельзя. Выбери одно из отмеченных полей.';
   return paint()
  }
  s.msg='Сначала нажми на свою фигуру, затем на поле с точкой.';paint()
 }
 function handle(k,v){
  if(k==='learn'){open();return true}
  if(!active())return false;
  gesture=null;
  switch(k){
   case 'back':case 'schoolBack':back();break;
   case 'schoolClose':close();break;
   case 'studyTasks':close();Practice.action('practice');break;
   case 'studyGo':start(all.find(q=>q.id===v));break;
   case 'studyFree':random(v);break;
   case 'studyFilter':filter=v;scroll=root.scrollTop;catalog();break;
   case 'studySave':
    state.stars=state.stars.includes(v)?state.stars.filter(a=>a!==v):[...state.stars,v];
    save();
    if(s)paint();else{scroll=root.scrollTop;catalog()}
    break;
   case 'studyNext':{
    if(s.q.free)random(s.q.piece);
    else if(s.q===all.at(-1))catalog();
    else start(all[all.indexOf(s.q)+1]);
    break
   }
   case 'studyAgain':start(s.q,true);break;
   case 'studyUndo':undo();break;
   case 'studyZones':areas=!areas;store('zones',areas);paint();break;
   case 'studyFlip':s.reverse=!s.reverse;paint();break;
   case 'studyHint':if(!s.thinking&&!s.done)hint();break;
   case 'studyGuide':if(!s.thinking&&!s.done)guide();break
  }
  return true
 }
 board.onpointerdown=e=>{
  if(!s||s.thinking||s.done||gesture||e.button!==0)return;
  gesture={id:e.pointerId,x:e.clientX,y:e.clientY,from:where(e,board,s.reverse)};
  board.setPointerCapture(e.pointerId)
 };
 board.onpointermove=e=>{
  const g=gesture;
  if(!g||g.id!==e.pointerId||!s)return;
  if(!g.drag&&Math.hypot(e.clientX-g.x,e.clientY-g.y)>6&&options().some(m=>m.startsWith(g.from))){
   g.drag=true;s.pick=g.from;drawStudy()
  }
  if(g.drag){
   const el=board.querySelector('[data-man="'+g.from+'"]'),box=board.getBoundingClientRect();
   if(el){el.className='man drag';el.style.left=e.clientX-box.left+'px';el.style.top=e.clientY-box.top+'px'}
  }
 };
 board.onpointerup=e=>{
  const g=gesture;if(!s||!g||g.id!==e.pointerId)return;
  gesture=null;
  const dest=where(e,board,s.reverse);
  if(g.drag)drawStudy();
  if(!g.drag||dest!==g.from)pick(dest)
 };
 board.onpointercancel=()=>{gesture=null;if(s)drawStudy()};
 return {action:handle,active,close,back}
})();
