'use strict';
// Each exercise is a legal line from the initial position. Only Rustfish snapshots
// validate moves. Practice has no path to the live game's save or chat handlers.
const Practice=(()=>{
 const lessons=[
  ['Взятие на проходе','Забери пешку, которая только что прошла два поля.','e2e4 a7a6 e4e5 d7d5','e5d6','С e5 на d6. Пешка d5 снимается с доски. Такой ход возможен только сразу после двойного шага.'],
  ['Ответ чёрных','Теперь возьми на проходе за чёрных.','a2a3 d7d5 a3a4 d5d4 e2e4','d4e3','Пешка идёт по диагонали на e3 и снимает белую пешку с e4.'],
  ['Превращение','Забери ладью и преврати пешку в ферзя.','a2a4 h7h5 a4a5 h5h4 a5a6 h4h3 a6b7 h3g2','b7a8q','Взяли ладью на a8. При достижении последней горизонтали фигуру выбираешь ты.'],
  ['Короткая рокировка','Укрой короля на королевском фланге. Ходи королём.','e2e4 e7e5 g1f3 b8c6 f1c4 f8c5','e1g1','Король ушёл на g1, ладья с h1 встала на f1.'],
  ['Длинная рокировка','Проведи рокировку на ферзевый фланг.','d2d4 d7d5 b1c3 g8f6 c1f4 e7e6 d1d2 f8e7','e1c1','Король теперь на c1, ладья — на d1. Король не пересёк ни одного атакованного поля.'],
  ['Защита от шаха','Закрой шах ферзя конём, выводя его к центру.','d2d4 c7c5 d4d5 d8a5','b1c3','Конь на c3 перекрывает диагональ a5–e1 и контролирует d5 и e4.'],
  ['Развитие с темпом','Развей коня с нападением на ферзя.','e2e4 d7d5 e4d5 d8d5','b1c3','Теперь ферзю придётся считаться с угрозой, а у белых уже развита фигура.'],
  ['Вилка на краю','Одним прыжком коня напади на ферзя и ладью.','e2e4 e7e5 g1f3 b8c6 f1c4 g8f6 f3g5 d7d5 e4d5 f6d5','g5f7','Конь бьёт d8 и h8. Король может забрать коня, но тогда выйдет на f7 под атаку.'],
  ['Ловушка Легаля','Ферзь потерян. Дай шах слоном по слабому полю у короля.','e2e4 e7e5 g1f3 d7d6 f1c4 c8g4 b1c3 g7g6 f3e5 g4d1','c4f7','Конь e5 поддерживает слона на f7. После отхода короля последует мат.'],
  ['Мат Легаля','Заверши атаку матом в один ход.','e2e4 e7e5 g1f3 d7d6 f1c4 c8g4 b1c3 g7g6 f3e5 g4d1 c4f7 e8e7','c3d5','Два коня и слон отрезали королю все пути. Потеря ферзя оказалась частью комбинации.'],
  ['Детский мат','Поставь мат за белых одним ходом.','e2e4 c7c5 f1c4 e7e5 d1f3 b7b5','f3f7','Ферзь бьёт f7 под защитой слона c4. Чёрному королю некуда уйти.'],
  ['Мат по диагонали','Белые ослабили диагональ к королю. Поставь мат за чёрных.','f2f3 e7e5 g2g4','d8h4','Ферзь атакует по диагонали h4–e1. Ни закрыться, ни отойти король не может.']
 ].map(([title,prompt,line,move,note],id)=>({title,prompt,line,move,note,id}));
 const ranks=['blunder','mistake','inaccuracy'];
 const key='lessonsV1';
 const rating=get(key,{});
 let session=null, pointer=null;
 const active=()=>session!==null;
 const progress=()=>lessons.filter(q=>rating[q.id]===2).length;
 const losses=()=>report.map((r,i)=>({r,i})).filter(({r,i})=>(side===2||i%2===side)&&
  ranks.includes(r.grade)&&r.best!==moves[i]&&/^[a-h][1-8][a-h][1-8][qrbn]?$/.test(r.best)).sort((a,b)=>(b.r.before-b.r.after)-(a.r.before-a.r.after));
 const moveNo=i=>Math.floor(i/2+1)+(i%2?'…':'.');
 function reviewSet(){
  return losses().map(({r,i})=>({line:moves.slice(0,i).join(' '),move:r.best,title:'Ход '+moveNo(i),
   prompt:'Найди ход, который выбрал '+engineName()+' в этой позиции.',
   note:'В партии — '+r.san+'. Оценка изменилась с '+score(r.before)+' до '+score(r.after)+'. В разборе движок предпочёл '+r.bestSan+'.',at:i+1}))
 }
 function overview(){
  if(!report.length||report.length!==moves.length||pending)return;
  const bad=losses();
  let grid='<div class="gradeGrid"><b>Качество ходов</b><b>Белые</b><b>Чёрные</b>';
  for(const [k,[name,tint,badge]] of Object.entries(grades)){
   const count=c=>report.filter((r,i)=>i%2===c&&r.grade===k).length;
   if(!count(0)&&!count(1))continue;
   grid+='<span><strong style="color:'+tint+'">'+badge+'</strong>'+name+'</span><b>'+count(0)+'</b><b>'+count(1)+'</b>'
  }
  grid+='</div>';
  const items=bad.map(({r,i})=>row('inspect:'+i,moveNo(i)+' '+r.san,grades[r.grade][0]+' · '+score(r.before)+' → '+score(r.after),
   '<span class="gradeChip" style="color:'+grades[r.grade][1]+'">'+grades[r.grade][2]+'</span>')).join('');
  sheet('Итоги партии',grid+'<h3>'+(side===2?'Ошибки обеих сторон':'Твои ошибки')+' · '+bad.length+'</h3>'+
   (bad.length?action('mistakes','Переиграть позиции · '+bad.length,'target')+'<div class="mistakes">'+items+'</div>':
    '<p>По оценке движка здесь нет позиций для исправления.</p>'+action('practice','Открыть задачи','target'))+
   '<small>Сначала показаны наибольшие потери оценки. Движок может пропустить другой сильный ход.</small>')
 }
 function menu(){
  const again=lessons.filter(q=>rating[q.id]===1);
  const own=report.length===moves.length?losses():[];
  let list='';
  lessons.forEach((q,i)=>{
   if(i%3===0)list+='<h3>'+['Особые ходы','Король в безопасности','Темп и тактика','Мат в один ход'][i/3]+'</h3>';
   const result=rating[q.id];
   list+=row('lesson:'+i,q.title,result===2?'Решено без подсказки':result===1?'Стоит повторить':q.line.split(' ').length%2?'Ход чёрных':'Ход белых',
    '<span class="lessonNumber '+(result===2?'passed':'')+'">'+(result===2?icon('check'):String(i+1).padStart(2,'0'))+'</span>')
  });
  const primary=progress()===lessons.length?'Решить ещё раз':progress()||again.length?'Продолжить':'Начать тренировку';
  sheet('Тренировка','<div class="practiceHero"><div class="spread"><b>С первой попытки</b><b>'+progress()+' / '+lessons.length+'</b></div>'+
   '<div class="track"><div style="width:'+100*progress()/lessons.length+'%"></div></div></div>'+
   action('course',primary,'target')+action('learn','Уроки и эндшпили','book','secondary')+(again.length?action('repeat','Повторить трудные · '+again.length,'undo','secondary'):'')+
   (own.length?action('mistakes','Ошибки в партии · '+own.length,'stats','secondary'):
    !active()&&moves.length&&focus<0?action('analyseForPractice','Разобрать мою партию','stats','secondary'):'')+list);
 }
 function start(deck){
  if(!deck.length||pending||running)return notice('Дождись завершения анализа');
  if(session?.waiting)abort();
  stopTalk();dismiss();gesture=pointer=null;
  document.body.classList.add('practicing');$('practice').hidden=false;
  session={deck,perfect:0,rounds:0,skippedN:0};
  open(0);
 }
 function request(line,ending){
  session.waiting={id:++gen,ending};
  send('engine',{id:gen,op:'snapshot',engine:'rustfish',level,line})
 }
 function open(i){
  const q=session.deck[i];
  Object.assign(session,{i,q,missed:false,skipped:false,solved:false,selected:'',tip:'',msg:'',allowed:[],f:'',last:q.line.split(' ').pop(),reverse:!!q.line&&q.line.split(' ').length%2===1});
  $('drillBoard').innerHTML='';$('drillTitle').textContent=q.at?'Работа над ошибками':'Тренировка';
  $('drillPanel').textContent='Расставляю фигуры…';
  request(q.line,false);
 }
 function exit(){
  if(session?.waiting)abort();
  pointer=session=null;dismiss();$('practice').hidden=true;
  document.body.classList.remove('practicing');draw()
 }
 function paintDrill(anim){
  const x=session;
  if(!x?.f)return;
  drawBoard($('drillBoard'),{f:x.f,board:decode(x.f),last:x.last,check:x.check,anim,reverse:x.reverse,
   pick:x.selected,allowed:x.allowed,tip:x.tip,badgeAt:0})
 }
 function panel(){
  const x=session,q=x.q;
  const tag=x.solved?(x.skipped?'Пропущено':x.missed?'Решено':'С первой попытки'):x.reverse?'Ход чёрных':'Ход белых';
  $('drillPanel').innerHTML='<div class="spread"><span class="drillTag">'+tag+'</span><small>'+(x.i+1)+' / '+x.deck.length+'</small></div>'+
   '<h2>'+esc(x.solved?x.san+(x.skipped?' · Ответ':' · Верно'):q.title)+'</h2>'+
   '<p aria-live="polite" class="'+(x.msg?'feedback':'')+'">'+esc(x.solved?q.note:x.msg||q.prompt)+'</p>'+
   '<div class="drillActions">'+(x.solved?action('endDrill',q.at?'В разбор':'К партии','back','secondary')+
    action('advance',x.i+1===x.deck.length?'Итоги':'Дальше','right'):
    (x.tip.length===4?action('hideClue','Скрыть ход','bulb','secondary'):action('clue',x.tip?'Показать ход':'Подсказка','bulb','secondary'))+action('pass','Пропустить','right','secondary'))+'</div>';
 }
 function receive(type,d){
  if(!session||!['row','problem'].includes(type))return false;
  const x=session;
  if(!x.waiting||d.id!==x.waiting.id&&!(type==='problem'&&!d.id))return true;
  if(type==='problem'){exit();notice('Не удалось проверить позицию');return true}
  if(!d.text.startsWith('state|'))return true;
  const [,f,status,allowed,san]=d.text.split('|');
  const end=x.waiting.ending;
  x.waiting=null;x.f=f;x.check=['check','mate'].includes(status);
  x.allowed=end?[]:(allowed||'').split(' ');
  if(!end&&!x.allowed.includes(x.q.move)){exit();notice('Вариант недоступен для этой позиции');return true}
  if(end){
   x.solved=true;x.san=san.split(' ').pop();x.rounds++;x.last=x.q.move;
   if(x.skipped)x.skippedN++;else if(!x.missed)x.perfect++;
   if(!x.q.at){rating[x.q.id]=Math.max(rating[x.q.id]||0,x.missed?1:2);store(key,rating)}
   fx(x.skipped?'move':'end')
  }
  paintDrill(end?x.last:null);panel();return true
 }
 function attempt(m){
  const x=session;
  if(x.waiting||x.solved||!x.allowed.includes(m))return;
  x.selected='';
  if(m!==x.q.move){
   x.missed=true;
   x.msg=x.q.at?'Ход допустим, но движок выбрал другой. Попробуй ещё раз.':'Ход возможен. Попробуй ещё раз. '+x.q.prompt;
   paintDrill();panel();return
  }
  x.tip='';request((x.q.line+' '+m).trim(),true)
 }
 function pick(s){
  const x=session;
  if(!x||!s||x.waiting||x.solved)return;
  const choices=x.allowed.filter(m=>x.selected&&m.startsWith(x.selected+s));
  if(choices.length===1)return attempt(choices[0]);
  if(choices.length>1)return sheet('Выбери фигуру','<div class="pick">'+choices.map(m=>'<button data-do="upgrade:'+m+'"><img alt="'+m[4]+'" src="'+path(x.reverse?m[4]:m[4].toUpperCase())+'"></button>').join('')+'</div>');
  x.selected=x.selected!==s&&x.allowed.some(m=>m.startsWith(s))?s:'';paintDrill()
 }
 function next(){
  const x=session;
  if(x.i+1<x.deck.length)return open(x.i+1);
  sheet('Итоги тренировки','<div class="practiceHero"><b>С первой попытки · '+x.perfect+' из '+x.rounds+'</b><p>С подсказкой или после ошибки · '+(x.rounds-x.perfect-x.skippedN)+'</p><p>Пропущено · '+x.skippedN+'</p></div>'+
   action('restartDrill','Повторить серию','undo')+action('practice','Все задачи','list','secondary')+action('endDrill','Вернуться','back','secondary'))
 }
 function handle(k,v){
  if(!active()&&!['practice','analysis','inspect','lesson','course','repeat','mistakes','analyseForPractice'].includes(k))return false;
  if(!active()&&(pending||running||!fen)){notice('Дождись ответа движка');return true}
  const x=session;
  switch(k){
   case 'analysis':overview();break;
   case 'inspect':dismiss();focus=Number(v)+1;draw();break;
   case 'practice':menu();break;
   case 'analyseForPractice':startReview(0);break;
   case 'course':{const rest=lessons.filter(q=>rating[q.id]!==2);start(rest.length?rest:lessons);break}
   case 'repeat':start(lessons.filter(q=>rating[q.id]===1));break;
   case 'lesson':start(lessons.slice(+v));break;
   case 'mistakes':start(reviewSet());break;
   case 'restartDrill':start(x.deck);break;
   case 'endDrill':exit();break;
   case 'clue':
    if(x.waiting||x.solved)break;
    x.missed=true;x.selected='';x.tip=x.q.move.slice(0,x.tip?4:2);
    x.msg=x.tip.length===2?'Обрати внимание на поле '+x.tip+'. '+x.q.prompt:'Сыграй '+x.q.move.slice(0,2)+' → '+x.q.move.slice(2,4)+({q:' с превращением в ферзя',n:' с превращением в коня',b:' с превращением в слона',r:' с превращением в ладью'}[x.q.move[4]]||'');
    paintDrill();panel();break;
   case 'hideClue':x.tip=x.msg='';paintDrill();panel();break;
   case 'pass':
    if(x.waiting||x.solved)break;
    x.missed=x.skipped=true;attempt(x.q.move);break;
   case 'upgrade':dismiss();attempt(v);break;
   case 'advance':if(x.solved)next();break;
   case 'dismiss':case 'back':return false;
  }
  return true
 }
 const root=$('drillBoard');
 root.onpointerdown=e=>{
  if(!session||session.waiting||session.solved||pointer||e.button!==0)return;
  pointer={id:e.pointerId,x:e.clientX,y:e.clientY,from:where(e,root,session.reverse)};
  root.setPointerCapture(e.pointerId)
 };
 root.onpointermove=e=>{
  if(pointer?.id!==e.pointerId||!session)return;
  if(!pointer.drag&&Math.hypot(e.clientX-pointer.x,e.clientY-pointer.y)>6&&session.allowed.some(m=>m.startsWith(pointer.from))){
   pointer.drag=true;session.selected=pointer.from;paintDrill()
  }
  if(pointer.drag){
   const el=root.querySelector('[data-man="'+pointer.from+'"]'),bounds=root.getBoundingClientRect();
   if(el){el.className='man drag';el.style.left=e.clientX-bounds.left+'px';el.style.top=e.clientY-bounds.top+'px'}
  }
 };
 root.onpointerup=e=>{
  if(pointer?.id!==e.pointerId||!session)return;
  const dest=where(e,root,session.reverse),p=pointer;pointer=null;
  if(p.drag)paintDrill();
  if(!p.drag||dest!==p.from)pick(dest)
 };
 root.onpointercancel=()=>{pointer=null;paintDrill()};
 return {action:handle,active,exit,receive};
})();
