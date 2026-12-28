'use strict';
const send=(kind,data={})=>window.Rustfish.request(kind,JSON.stringify(data));
const get=(k,f)=>{
 if(Sudo.memory.has(k))return Sudo.memory.get(k);
 try{const val=JSON.parse(localStorage.getItem('r4.'+k));return val==null?f:val}catch(e){return f}};
function store(k,v){
 if(Sudo.active){Sudo.memory.set(k,v);return true}
 try{localStorage.setItem('r4.'+k,JSON.stringify(v));return true}
 catch(e){notice('Недостаточно места для сохранения');return false}
}
const palettes=[['#eff0d4','#779957','Шалфей'],['#f5dbb3','#ae7655','Орех'],['#deeaff','#6286ac','Лёд'],['#eee5fd','#8979ac','Сирень'],['#ededd8','#779377','Лес'],['#f5e4ce','#cd7958','Терракота'],['#c8d2dd','#59687e','Графит']];
const labels={mate:'Мат',stalemate:'Пат',material:'Ничья по материалу',repetition:'Повторение',fifty:'Правило 50 ходов'};
const startFen='rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1';
let moves=[],legal=[],notation=[],fen='',status='playing',side=0,level=5,flip=false,coords=true,palette=0;
let sound=get('sound',true),motion=get('motion',true),custom=get('bots',[]),player=roster[4],draft,seat=0;
let gen=0,pending=null,selected='',hint='',focus=-1,noticeTimer,gesture,waitingMove=null;
function notice(t){
 $('snack').textContent=t;$('snack').hidden=false;clearTimeout(noticeTimer);
 noticeTimer=setTimeout(()=>$('snack').hidden=true,2600)
}
function sheet(title,body){
 $('caption').textContent=title;$('body').innerHTML=body;
 $('modal').hidden=false;$('sheet').scrollTop=0;document.body.style.overflow='hidden'
}
function dismiss(){if(pending?.op==='probe')abort();$('modal').hidden=true;document.body.style.overflow=''}
function action(k,label,i,cls='primary'){
 return '<button class="'+cls+'" data-do="'+k+'">'+(i?icon(i):'')+esc(label)+'</button>'
}
function row(k,title,sub,visual,active=false){
 return '<button class="row '+(active?'active':'')+'" data-do="'+k+'">'+visual+
 '<div class="grow"><b class="name">'+esc(title)+'</b><small>'+esc(sub)+'</small></div><i>'+icon(active?'check':'right')+'</i></button>'
}
function prefRow(k,title,value,i){return row(k,title,value,'<i>'+icon(i)+'</i>')}
const allBots=()=>custom.concat(roster,Club.rivals,Kotiki.cats);
const pieces='pnbrqk',files='abcdefgh';
const sq=i=>files[i%8]+(8-Math.floor(i/8));
function index(s,reverse=flip){let i=files.indexOf(s[0])+8*(8-Number(s[1]));return reverse?63-i:i}
const pos=i=>'left:'+(i%8)*12.5+'%;top:'+Math.floor(i/8)*12.5+'%;';
const path=p=>'pieces/'+(p===p.toUpperCase()?'w':'b')+p.toLowerCase()+'.svg';
const color=f=>f.split(' ')[1]==='w'?0:1;
function decode(f){
 const board={};let i=0;
 for(const p of f.split(' ')[0])if(p!=='/'){if(+p)i+=Number(p);else board[sq(i++)]=p}
 return board
}
function fenNow(){return focus<0?fen:(focus===0?startFen:report[focus-1].fen)}
function finished(){return !!labels[status]}
function humanTurn(){return side===2||side===color(fen)}
function writable(){return focus<0&&!pending&&!finished()&&humanTurn()&&!!fen}
function persist(){
 if(Sudo.active)return;
 Club.save();
 store('player',player.id);
 send('save',{line:moves.join(' '),level,side,flip,coords,palette})
}
function abort(){gen++;pending=null;send('abort')}
function query(op,extra={}){
 pending={op,id:++gen};
 const engine=op==='snapshot'?'rustfish':activeEngine;
 send('engine',{op,id:gen,line:moves.join(' '),level,engine,address:engine==='torch'?endpoint:'',...extra})
}
function snapshot(){selected=hint='';query('snapshot');if(fen)statusLine()}
function loaded(value){
 const [,f,s,allowed,san]=value.split('|');
 if(!f||!s)throw Error('state');
 const performed=waitingMove,prior=fen;
 pending=null;waitingMove=null;fen=f;status=s;
 legal=allowed?allowed.split(' '):[];notation=san?san.split(' '):[];
 persist();
 if(performed)fx(finished()?'end':s==='check'?'check':san.split(' ').pop().includes('x')?'capture':san.split(' ').pop().startsWith('O-O')?'castle':'move');
 const needsReply=!humanTurn()&&!finished();
 const book=needsReply?Club.opening(player,moves,legal):'';
 if(needsReply&&!book)query('think');
 draw(performed);
 if(performed)afterPly(prior,performed);
 if(book){play(book);return}
 if(performed&&finished()){
  if(Sudo.active)send('sudoResult',{outcome:Sudo.result()});
  Club.complete();archive();
  const version=gen;setTimeout(()=>{if(!School.active()&&!Practice.active()&&version===gen&&focus<0&&$('modal').hidden)outcome()},410)
 }
}
function outcome(){
 sheet('Партия завершена','<h2 class="accent">'+esc(resultText())+'</h2><p>'+esc(result())+' · '+Math.ceil(moves.length/2)+' ходов</p>'+
 (Sudo.active?Sudo.summary():Club.summary()+action('review','Разобрать партию','stats')+(side===2?'':action('talk','Обсудить финал','chat','secondary'))+action('bots','Сыграть ещё','plus','secondary')))
}
function play(m){
 if(!legal.includes(m))return;
 stopTalk();moves.push(m);waitingMove=m;report=[];resetCoach();snapshot()
}
function tryMove(from,to){
 const choices=legal.filter(m=>m.startsWith(from+to));
 if(!choices.length)return false;
 if(choices.length===1)play(choices[0]);
 else sheet('Превращение пешки','<div class="pick">'+choices.map(m=>'<button data-do="promote:'+m+'"><img alt="'+m[4]+'" src="'+path(color(fen)?m[4]:m[4].toUpperCase())+'"></button>').join('')+'</div>');
 return true
}
function tap(s){
 if(!s||!writable())return;
 if(selected&&tryMove(selected,s))return;
 hint='';selected=selected!==s&&legal.some(m=>m.startsWith(s))?s:'';paint();statusLine()
}
function result(){return !finished()?'*':status==='mate'?(color(fen)?'1-0':'0-1'):'½–½'}
function resultText(){
 if(status!=='mate')return labels[status];
 return 'Мат · '+(side===2?(color(fen)?'Белые победили':'Чёрные победили'):humanTurn()?'Победа бота':'Вы победили')
}
function statusLine(){
 Kotiki.showHint();
 $('status').textContent=focus>=0?'Разбор · '+engineName()+(pending?'…':''):pending?(pending.op==='think'?(pending.hint?'Ищу подсказку…':player.name+' думает…'):'Сверяю ход…'):
 finished()?resultText():hint?'Подсказка · '+hint.slice(0,2)+' → '+hint.slice(2,4):
 (status==='check'?'Шах · ':'')+(side===2?(color(fen)?'Ход чёрных':'Ход белых'):'Ваш ход');
 $('counter').textContent=focus>=0?focus+' / '+moves.length:'Ход '+(1+Math.floor(moves.length/2))
}
function seatView(id,who,board){
 const bot=side!==2&&side!==who,active=who===color(fenNow())&&(focus>=0||!finished());
 let captured='',balance=0;
 for(let i=0;i<5;i++){
  const p=pieces[i],own=who?p:p.toUpperCase(),other=who?p.toUpperCase():p;
  const count=v=>Object.values(board).filter(t=>t===v).length;
  const missing=[8,2,2,2,1][i]-count(other);
  for(let n=0;n<missing;n++)captured+='<img src="'+path(other)+'">';
  balance+=(count(own)-count(other))*[1,3,3,5,9][i]
 }
 const name=bot?player.name:side===2?'Игрок '+(who+1):'Вы';
 const avatar=bot?portrait(player):'<span class="face" style="background:'+(who?'#778094':'#dac8a3')+'"><img alt="" src="'+path(who?'k':'K')+'"></span>';
 $(id).className='seat'+(active?' live':'');
 $(id).innerHTML='<button class="row" data-do="'+(bot?'bots':'flip')+'">'+avatar+'<div class="grow"><span class="name">'+esc(name)+'</span><small>'+(who?'Чёрные':'Белые')+(bot?' · ур. '+level+' · '+engineName():'')+'</small></div></button><span class="caps">'+captured+(balance>0?'<strong>+'+balance+'</strong>':'')+'</span>'+(active&&focus<0?'<span class="turn">Ход</span>':'')
}
function arrow(m,reverse=flip){
 let a=index(m.slice(0,2),reverse),b=index(m.slice(2,4),reverse);
 const x=i=>(i%8)*100+50,y=i=>Math.floor(i/8)*100+50;
 const angle=Math.atan2(y(b)-y(a),x(b)-x(a))*180/Math.PI,len=Math.hypot(x(b)-x(a),y(b)-y(a));
 return '<svg viewBox="0 0 800 800"><g transform="translate('+x(a)+' '+y(a)+') rotate('+angle+')" fill="#08a86b" opacity=".85"><path d="M0 -9H'+(len-41)+'v-18L'+len+' 0l-41 27V9H0Z"/></g></svg>'
}
function paint(anim){
 const f=fenNow(),board=decode(f),n=focus>=0?focus:moves.length;
 const last=moves[n-1]||'',check=focus<0?['mate','check'].includes(status):/[+#]$/.test(notation[n-1]||'');
 drawBoard($('board'),{f,board,last,check,anim,reverse:flip,pick:selected,allowed:legal,tip:hint,badgeAt:focus});
 if(get('danger',false)&&focus<0&&!finished()&&humanTurn())highlightThreats(board,color(f));
 seatView('north',flip?0:1,board);seatView('south',flip?1:0,board)
}
// Geometric attacks (including defenders that are pinned). Does not suggest a move.
function highlightThreats(board,turn){
 const own=p=>p&&(p===p.toUpperCase())===(turn===0);
 for(const [from,man] of Object.entries(board)){
  if(own(man))continue;
  const piece=man.toLowerCase(),a=index(from,false);
  for(const [to,target] of Object.entries(board)){
   if(!own(target)||target.toLowerCase()==='k')continue;
   const b=index(to,false),dx=b%8-a%8,dy=(b>>3)-(a>>3);
   let hit=false;
   if(piece==='p')hit=Math.abs(dx)===1&&dy===(turn?-1:1);
   else if(piece==='n')hit=Math.abs(dx*dy)===2;
   else if(piece==='k')hit=Math.max(Math.abs(dx),Math.abs(dy))===1;
   else if((piece!=='b'&&(!dx||!dy))||(piece!=='r'&&Math.abs(dx)===Math.abs(dy))){
    const step=Math.sign(dx)+8*Math.sign(dy);hit=true;
    for(let i=a+step;i!==b;i+=step)if(board[sq(i)]){hit=false;break}
   }
   if(hit)$('board').querySelector('[data-sq="'+to+'"]').classList.add('attacked')
  }
 }
}
function drawBoard(root,{f,board,last,check,anim,reverse,pick,allowed,tip,badgeAt}){
 root.style.setProperty('--light',palettes[palette][0]);root.style.setProperty('--dark',palettes[palette][1]);
 const coordinates=coords||root.id==='studyBoard';
 let html='',men='';
 for(let i=0;i<64;i++){
  const s=sq(reverse?63-i:i),piece=board[s],x=i%8,y=Math.floor(i/8);
  const target=pick&&allowed.find(m=>m.startsWith(pick+s));
  const capture=piece||(target&&board[pick]?.toLowerCase()==='p'&&pick[0]!==s[0]);
  const flags=[(x+y)%2?'dark':'',last.includes(s)?'last':'',pick===s?'chosen':'',tip.includes(s)?'hint':'',target?(capture?'capture':'target'):'',check&&piece===(color(f)?'k':'K')?'check':'',anim&&motion&&last.slice(2,4)===s?'pulse':''].join(' ');
  html+='<div class="sq '+flags+'" data-sq="'+s+'" style="'+pos(i)+'">'+(coordinates&&x===0?'<b>'+s[1]+'</b>':'')+(coordinates&&y===7?'<span>'+s[0]+'</span>':'')+'</div>';
  if(piece){
   const fly=motion&&anim&&s===anim.slice(2,4),j=fly?index(anim.slice(0,2),reverse):i;
   men+='<img class="man'+(fly?' flying':'')+'" data-man="'+s+'" alt="'+piece+' '+s+'" draggable="false" style="'+pos(i)+'--dx:'+((j%8-x)*100)+'%;--dy:'+((Math.floor(j/8)-y)*100)+'%" src="'+path(piece)+'">'
  }
 }
 if(badgeAt>0){
  const row=report[badgeAt-1],badge=grades[row.grade],i=index(last.slice(2,4));
  men+='<div class="mark" style="--tag:'+badge[1]+';left:'+(i%8+1)*12.5+'%;top:'+Math.floor(i/8)*12.5+'%">'+badge[2]+'</div>'
 }
 root.innerHTML=html+men+(tip.length>=4?arrow(tip,reverse):'');
}
function draw(anim){
 if(!fen)return;
 document.body.classList.toggle('reviewing',focus>=0);
 paint(anim);statusLine();
 $('play').hidden=focus>=0;$('review').hidden=focus<0;
 $('sound').innerHTML=icon(sound?'sound':'mute');
 const n=focus<0?notation.length:focus;
 $('strip').innerHTML=notation.map((m,i)=>(i%2===0?'<small>'+(1+i/2)+'.</small>':'')+'<button data-do="at:'+(i+1)+'" class="'+(i===n-1?'now':'')+'" style="color:'+(report[i]?grades[report[i].grade][1]:'inherit')+'">'+esc(m)+'</button>').join('')||'<small>Коснись фигуры или перетащи её</small>';
 const curr=$('strip').querySelector('.now');if(curr){const strip=$('strip');strip.scrollLeft=curr.offsetLeft-strip.offsetLeft-strip.clientWidth/2;strip.scrollTop=curr.offsetTop-strip.offsetTop-strip.clientHeight/2}
 if(focus>=0)showReview();
 showTalk()
}
function where(e,root=$('board'),reverse=flip){
 const b=root.getBoundingClientRect(),x=Math.floor(8*(e.clientX-b.left)/b.width),y=Math.floor(8*(e.clientY-b.top)/b.height);
 return x>=0&&x<8&&y>=0&&y<8?sq(reverse?63-y*8-x:y*8+x):''
}
$('board').onpointerdown=e=>{
 if(!writable()||gesture||e.button!==0)return;
 const s=where(e);gesture={x:e.clientX,y:e.clientY,id:e.pointerId,s,drag:false};
 $('board').setPointerCapture(e.pointerId)
};
$('board').onpointermove=e=>{
 const g=gesture;if(!g||g.id!==e.pointerId||!writable())return;
 if(!g.drag&&Math.hypot(e.clientX-g.x,e.clientY-g.y)>6&&legal.some(m=>m.startsWith(g.s))){
  g.drag=true;selected=g.s;hint='';paint();statusLine()
 }
 if(g.drag){
  const img=$('board').querySelector('[data-man="'+g.s+'"]'),b=$('board').getBoundingClientRect();
  if(img){img.className='man drag';img.style.left=e.clientX-b.left+'px';img.style.top=e.clientY-b.top+'px'}
 }
};
$('board').onpointerup=e=>{
 const g=gesture;if(!g||g.id!==e.pointerId)return;gesture=null;
 if(!writable())return;
 const s=where(e);if(g.drag){paint();if(s&&s!==g.s)tap(s)}else if(s)tap(s)
};
$('board').onpointercancel=()=>{gesture=null;if(fen)paint()};
function bots(){if(Sudo.girl)selectBot(Sudo.girl.id);else Club.lobby()}
function selectBot(id){
 draft=Sudo.girl||allBots().find(b=>b.id===id)||null;
 seat=side===1?1:0;
 const edit=draft&&custom.includes(draft);
 sheet(draft?draft.name:'Игра вдвоём',(draft?Club.profile(draft)+'<h3>Твой цвет</h3><div class="pair seg">'+['Белые','Чёрные','Случайно'].map((k,i)=>action('seat:'+i,k,'',i===seat?'active':'')).join('')+'</div>':'')+
 (moves.length&&!Sudo.active?'<p style="margin-top:14px">Текущая партия останется в истории.</p>':'')+action('new','Начать партию','plus')+
 (draft&&side!==2&&moves.length&&!finished()?action('swap','Сменить бота и продолжить','bot','secondary'):'')+
 (draft&&Number.isInteger(draft.cat)?
  (draft===Kotiki.trainer()?action('coach','Твой тренер · '+draft.name,'star','secondary'):action('train:'+draft.id,'Назначить тренером','star','secondary'))+
  action('cats','Все котики','back','secondary'):'')+
 (edit?prefRow('edit','Изменить бота','Имя, характер, уровень и аватар','pencil')+prefRow('remove','Удалить бота','Удалить из списка','x'):''))
}
function editor(creating){
 draft=creating?{id:'u'+Date.now(),level:4,name:'',photo:'',note:''}:{...draft};
 sheet(creating?'Новый бот':'Изменить бота','<div class="row" id="preview"><span id="avatar">'+portrait(draft)+'</span>'+action('photo','Выбрать фото','photo','secondary')+'<button data-do="clearPhoto" aria-label="Сбросить фото">'+icon('x')+'</button></div>'+
 '<label for="nickname">Имя</label><input id="nickname" maxlength="28" placeholder="Например, Снежок">'+
 '<label for="bio">Описание</label><input id="bio" maxlength="65" placeholder="Короткая подпись в списке">'+
 '<label for="persona">Характер в чате</label><textarea rows="2" id="persona" maxlength="300" placeholder="Например, шути про пешек и объясняй без терминов"></textarea>'+
 '<small>Эту инструкцию получит LocalMind. Имя и фото останутся в игре.</small>'+
 Club.options(draft)+'<label class="spread" for="level">Сила игры <b class="accent" id="lv"></b></label><input type="range" min="1" max="8" step="1" id="level">'+
 '<small>Сложность задаёт силу поиска '+engineName()+'. Фото хранится на устройстве.</small>'+action('saveBot','Сохранить бота','check'));
 $('persona').value=draft.persona||'';
 $('nickname').value=draft.name;$('bio').value=draft.note;$('level').value=draft.level;
 $('level').oninput=()=>{draft.level=+$('level').value;$('lv').textContent=draft.level+' / 8';$('avatar').innerHTML=portrait(draft)};
 $('level').oninput()
}
function saveBot(){
 draft.opening=$('opening').value;
 draft.persona=$('persona').value.trim();
 draft.name=$('nickname').value.trim();draft.note=$('bio').value.trim()||'Мой бот';
 if(!draft.name)return notice('Укажи имя соперника');
 const a=[draft,...custom.filter(b=>b.id!==draft.id)];
 if(store('bots',a)){
  custom=a;
  if(player.id===draft.id){resetTalk();Club.start(false);player=draft;level=draft.level;persist();draw()}
  selectBot(draft.id)
 }
}
function archive(){
 if(Sudo.active||!moves.length)return;
 const x={line:moves.join(' '),side,level,flip,id:player.id,name:side===2?'Игра вдвоём':player.name,stamp:new Date().toLocaleDateString('ru-RU'),result:result()};
 store('history',[x,...get('history',[]).filter(y=>y.line!==x.line||y.id!==x.id)].slice(0,40))
}
function newGame(swap=false){
 if(Sudo.active)send('sudoResult',{outcome:'started'});
 resetTalk();
 if(!swap){archive();moves=[];side=!draft?2:seat===2?Math.floor(Math.random()*2):seat;flip=side===1}
 if(draft){player=draft;level=draft.level}
 Club.start(!swap);
 dismiss();resetCoach();report=[];focus=-1;waitingMove=null;gesture=null;
 fx('new');snapshot()
}
function games(){
 const games=get('history',[]);
 sheet('История партий',(games.length?games.map((x,i)=>row('load:'+i,x.name,x.stamp+' · '+x.result+' · '+x.line.split(' ').length+' полуходов',icon('save'))).join(''):'<p>Здесь появятся последние 40 игр. Партия сохраняется при старте новой.</p>')+
 action('classic','Старые слоты и UCI','gear','secondary'))
}
const engineList={
 rustfish:['Rustfish','0.7.0','RF','#b1f090'],
 stockfish:['Stockfish','19','SF','#8ac3ff'],
 koivisto:['Koivisto','9.0 · NNUE','KO','#5edbd1'],
 ethereal:['Ethereal','14.00 · классическая оценка','ET','#ddaaff'],
 weiss:['Weiss','2.0','WE','#b5ddff'],
 smallbrain:['Smallbrain','7.0.0 · NNUE','SB','#f4ac9f'],
 plentychess:['PlentyChess','8.0.0','PC','#ffc777'],
 reckless:['Reckless','0.9.0','RE','#d3acff'],
 berserk:['Berserk','14','BE','#fea889'],
 obsidian:['Obsidian','16.0','OB','#a4b9d1'],
 viridithas:['Viridithas','20.0.0','VI','#75e6b2'],
 cinder:['Cinder','0.6.1','CI','#ffce97'],
 lc0:['Leela Chess Zero (Lc0)','0.32.1 · нейросеть','L0','#aaa9ff'],
 torch:['Torch','Внешний UCI','T','#ff957c']
};
let activeEngine='rustfish',bundled=[],endpoint='';
function engineName(){return engineList[activeEngine][0]}
function engineMenu(){
 const tile=k=>{
  const [name,ver,mark,color]=engineList[k],local=k!=='torch',available=bundled.includes(k);
  const caption=local?(available?ver:'Нужна сборка ARM64'):(activeEngine===k?endpoint:'Нужен свой UCI-сервис');
  const face='<span class="engineIcon" style="color:'+color+'">'+mark+'</span>';
  return row('chooseEngine:'+k,name,caption,face,k===activeEngine)
 };
 const offline=Object.keys(engineList).filter(k=>k!=='torch');
 const group=(title,keys)=>'<section class="engineGroup"><h3>'+title+'</h3><div class="list engines">'+keys.map(tile).join('')+'</div></section>';
 sheet('Шахматный движок','<p>Для игры с ботами, подсказок и разбора партии.</p>'+
  '<input type="search" id="engineFilter" aria-label="Поиск движка" placeholder="Найти движок" autocomplete="off" spellcheck="false">'+
  group('Офлайн · на телефоне',offline)+group('По локальной сети',['torch'])+
  '<p id="noEngine" role="status" hidden>Движок не найден. Проверь название.</p>'+
  '<p class="explain">При смене движка ходы сохраняются. Оценки партии и ответ тренера будут сброшены.</p>'+
  prefRow('credits','Об авторах и лицензиях','Версии и исходный код','save'));
 $('engineFilter').oninput=e=>{
  const query=e.target.value.trim().toLowerCase();
  for(const section of $('body').querySelectorAll('.engineGroup')){
   for(const button of section.querySelectorAll('button')){
    const key=button.dataset.do.split(':')[1];
    const [name,,mark]=engineList[key];
    button.hidden=![key,name,mark].some(s=>s.toLowerCase().includes(query))
   }
   section.hidden=!section.querySelector('button:not([hidden])')
  }
  $('noEngine').hidden=!!$('body').querySelector('.engineGroup:not([hidden])')
 }
}
function credits(){
 sheet('Движки','<p>Rustfish 0.7.0 отвечает за правила шахмат, запись ходов и присвоение оценок. Остальные программы запускаются отдельно через UCI.</p>'+
  '<h3>Stockfish 19</h3><p>Stockfish developers · GPLv3<br>github.com/official-stockfish/Stockfish</p>'+
  '<h3>Koivisto 9.0</h3><p>Kim Kåhre, Finn Eggers · GPLv3<br>github.com/Luecx/Koivisto</p>'+
  '<h3>Ethereal 14.00</h3><p>Andrew Grant, Alayan, Laldon · GPLv3<br>github.com/AndyGrant/Ethereal</p>'+
  '<h3>Weiss 2.0</h3><p>Terje Kirstihagen · GPLv3<br>github.com/TerjeKir/weiss</p>'+
  '<h3>Smallbrain 7.0.0</h3><p>Disservin · GPLv3<br>github.com/Disservin/Smallbrain</p>'+
  '<h3>PlentyChess 8.0.0</h3><p>Yoshie2000 и участники · GPLv3<br>github.com/Yoshie2000/PlentyChess</p>'+
  '<h3>Reckless 0.9.0</h3><p>Arseniy Surkov, Shahin M. Shahin, Styx · AGPLv3<br>github.com/codedeliveryservice/Reckless</p>'+
  '<h3>Berserk 14</h3><p>Jay Honnold · GPLv3<br>github.com/jhonnold/berserk</p>'+
  '<h3>Obsidian 16.0</h3><p>Gabriele Lombardo · GPLv3<br>github.com/gab8192/Obsidian</p>'+
  '<h3>Viridithas 20.0.0</h3><p>Cosmo Bobak · MIT<br>github.com/cosmobobak/viridithas</p>'+
  '<h3>Cinder 0.6.1</h3><p>Bruno Dutra · GPLv3<br>github.com/brunocodutra/cinder</p>'+
  '<h3>Leela Chess Zero 0.32.1</h3><p>LCZero Authors · GPLv3<br>github.com/LeelaChessZero/lc0</p>'+
  '<p class="explain">Лицензии и ссылки на исходники находятся в assets/rustfish/licenses внутри APK. Torch в комплект не входит.</p>'+
  action('engines','К выбору движка','back','secondary'))
}
function chooseEngine(k){
 if(pending)return notice('Дождись завершения текущего действия');
 if(k==='torch'){
  sheet('Подключить Torch','<p>Нужен свой сервис Torch с текстовым протоколом UCI по TCP. Обычный аккаунт Chess.com такого адреса не даёт.</p>'+
   '<label for="endpoint">Локальный IPv4 и порт</label><input id="endpoint" placeholder="192.168.1.25:5000" maxlength="24" autocomplete="off">'+
   '<p class="explain">Сервис получит ходы партии без шифрования. Используй только доверенную сеть. Проверим имя движка и тестовый ход.</p>'+
   action('connect','Проверить и выбрать','check')+action('engines','Назад','back','secondary'));
  $('endpoint').value=endpoint;return
 }
 if(!bundled.includes(k))return notice('Этот движок доступен на ARM64');
 if(k===activeEngine){settings();return}
 if(k==='rustfish')activate(k,'');else probe(k,'')
}
function probe(k,addr){
 if(pending)return;
 if(k==='torch'){
  const [host,port]=addr.split(':'),a=host.split('.').map(Number);
  if(!/^([0-9]{1,3}\.){3}[0-9]{1,3}:[0-9]{4,5}$/.test(addr)||a.some(n=>n>255)||+port<1024||+port>65535||
    !(a[0]===127||a[0]===10||a[0]===192&&a[1]===168||a[0]===172&&a[1]>=16&&a[1]<32)){
    notice('Нужен локальный IPv4 и порт 1024–65535');return
  }
 }
 sheet(engineList[k][0],'<p>Проверяю связь и тестовый ход…</p>'+action('dismiss','Отмена','x','secondary'));
 query('probe',{engine:k,address:addr,line:''});pending.target=k;pending.addr=addr
}
function activate(k,addr){
 resetTalk();
 const analyzing=focus>=0,at=focus;
 activeEngine=k;
 if(k==='torch'){endpoint=addr;store('endpoint',addr)}
 store('engine',k);
 report=[];focus=-1;hint='';resetCoach();dismiss();draw();
 if(analyzing)startReview(at);
 else if(!humanTurn()&&!finished()){query('think');statusLine()}
 notice('Выбран '+engineName())
}
function settings(){
 sheet('Настройки',prefRow('talkSetup','Чат с ботом','Комментарии и озвучка LocalMind','chat')+prefRow('engines','Шахматный движок',engineName(),'bot')+prefRow('sound','Звук ходов',sound?'Включён':'Выключен',sound?'sound':'mute')+prefRow('motion','Эффекты движения',motion?'Включены':'Выключены','star')+
 prefRow('danger','Фигуры под ударом',get('danger',false)?'Показаны красной рамкой':'Скрыты','shield')+
 prefRow('coords','Координаты',coords?'Показаны':'Скрыты','flip')+
 '<h3>Цвет доски</h3>'+palettes.map((p,i)=>row('palette:'+i,p[2],'','<span class="face" style="background:linear-gradient(45deg,'+p[0]+' 50%,'+p[1]+' 50%)"></span>',i===palette)).join('')+
 prefRow('coach','Тренер LocalMind','Режим, промпт и глубина анализа','stats'))
}
function other(){
 sheet('Партия',prefRow('learn','Уроки','Мат, тактика и тренировка окончаний','book')+prefRow('practice','Тренировка','Задачи и работа над ошибками','target')+(side===2?'':prefRow('talk','Чат с соперником','Задать вопрос или попросить подсказку','chat'))+prefRow('games','История партий','Вернуться к сохранённой игре','save')+
 prefRow('share','Поделиться PGN','Переслать запись ходов','pencil')+
 prefRow('coach','Тренер LocalMind','Режим, промпт и глубина анализа','stats')+
 prefRow('classic','Классическая доска','UCI, FEN, блокнот и прежние слоты','gear'))
}
function share(){
 const tag=player.name.replace(/["\\]/g,''),res=result().replace('½–½','1/2-1/2');
 const tags={Event:'Rustfish',White:side===1?tag:'Player 1',Black:side===0?tag:'Player 2',Result:res};
 send('share',{text:Object.keys(tags).map(k=>'['+k+' "'+tags[k]+'"]').join('\n')+'\n\n'+notation.map((s,i)=>(i%2?'':(1+i/2)+'. ')+s).join(' ')+' '+res})
}
function back(){
 if(Sudo.active)return send('exit');
 if(School.active())return School.back();
 if(Practice.active())return $('modal').hidden?Practice.exit():dismiss();
 if(!$('modal').hidden&&$('modeSearch'))return coach();
 if(!$('modal').hidden&&$('catSearch'))return $('body').querySelector('[data-do="train:none"]')?coach():bots();
 if(!$('modal').hidden&&$('body').querySelector('[data-do="new"]')&&Number.isInteger(draft?.cat))return Kotiki.browser(false);
 if(!$('modal').hidden)dismiss();else if(focus>=0)closeReview();else send('exit')
}
function act(k,v){
 if(Sudo.active&&k==='sudoExit')return send('exit');
 if(School.action(k,v))return;
 if(Practice.action(k,v))return;
 if(pending&&pending.op==='snapshot'&&!['dismiss','back','sound'].includes(k))return;
 switch(k){
 case 'dismiss':dismiss();break;case 'back':back();break;
 case 'engines':engineMenu();break;
 case 'credits':credits();break;
 case 'chooseEngine':chooseEngine(v);break;
 case 'connect':probe('torch',$('endpoint').value.trim());break;
 case 'cats':case 'catCoaches':Kotiki.browser(k==='catCoaches');break;
 case 'train':Kotiki.choose(v);break;
 case 'surprise':Club.surprise();break;
 case 'rematch':draft=player;seat=side===1?0:1;newGame();break;
 case 'bots':bots();break;case 'pick':selectBot(v);break;
 case 'create':case 'edit':editor(k==='create');break;
 case 'clearPhoto':draft.photo='';$('avatar').innerHTML=portrait(draft);break;
 case 'photo':send('photo');break;case 'saveBot':saveBot();break;
 case 'remove':sheet('Удалить бота?',action('confirm','Удалить '+draft.name,'x')+action('bots','Отмена','','secondary'));break;
 case 'confirm':custom=custom.filter(b=>b.id!==draft.id);store('bots',custom);if(draft.id===player.id){resetTalk();Club.start(false);player=roster[level-1];persist();draw()}bots();break;
 case 'seat':seat=+v;document.querySelectorAll('.seg button').forEach((b,i)=>b.classList.toggle('active',i===seat));break;
 case 'new':case 'swap':newGame(k==='swap');break;
 case 'promote':dismiss();play(v);break;
 case 'undo':
  if(Sudo.active&&finished())return outcome();
  if(!moves.length||focus>=0||side===1&&moves.length===1)return notice('Нет хода для отмены');
  Club.assist(2);resetTalk();abort();moves.pop();if(side!==2&&moves.length%2!==side)moves.pop();
  report=[];resetCoach();snapshot();break;
 case 'hint':requestHint(false);break;
 case 'flip':flip=!flip;persist();draw();break;
 case 'options':other();break;case 'settings':settings();break;
 case 'games':games();break;
 case 'load':{
  resetTalk();const x=get('history',[])[+v];archive();Club.start(false);dismiss();side=x.side;level=x.level;flip=x.flip;player=allBots().find(b=>b.id===x.id&&b.level===level)||roster[level-1];moves=x.line.split(' ');report=[];resetCoach();snapshot();break
 }
 case 'share':share();break;
 case 'classic':resetTalk();dismiss();abort();send(k);break;
 case 'sound':sound=!sound;store('sound',sound);draw();if(sound)fx('move');if(!$('modal').hidden)settings();break;
 case 'motion':motion=!motion;store('motion',motion);settings();break;
 case 'danger':store('danger',!get('danger',false));draw();settings();break;
 case 'coords':coords=!coords;persist();draw();settings();break;
 case 'palette':palette=+v;persist();draw();settings();break;
 default:if(!talkAction(k,v))reviewAction(k,v)
 }
}
// A promotion sheet opens on pointerup. Android can dispatch the following
// synthetic click to the new sheet, including a piece the player never chose.
let boardPress=false;
document.addEventListener('pointerdown',e=>{boardPress=!!e.target.closest('#board,#drillBoard,#studyBoard')},true);
document.addEventListener('click',e=>{
 if(boardPress&&e.detail){boardPress=false;return}
 if(e.target===$('modal')){dismiss();return}
 const btn=e.target.closest('button[data-do]');if(btn)act(...btn.dataset.do.split(':'))
});
function receive(type,d){
 if(Practice.receive(type,d))return;
 switch(type){
 case 'init':
  readyGame(d);break;
 case 'back':back();break;
 case 'row':
  if(!pending||pending.id!==d.id)return;
  if(pending.op==='probe'){
   const {target,addr}=pending;
   if(d.text==='engineok '+target){pending=null;activate(target,addr)}
   return
  }
  if(d.text.startsWith('state|'))loaded(d.text);
  else if(d.text.startsWith('bestmove ')){
   const m=d.text.split(' ')[1],ask=pending.hint,explain=pending.explain;pending=null;
   if(!legal.includes(m)){notice('Нет доступного хода');draw();break}
   if(ask){hint=m;selected='';draw();if(explain)explainHint(m)}else play(m)
  }else feedReview(d.text);
  break;
 case 'photo':if($('avatar')&&!$('modal').hidden){draft.photo=d.image;$('avatar').innerHTML=portrait(draft)}break;
 case 'coachModes':receiveModes(d);talkModesReady(d.failed);break;
 case 'mind':refreshModes();model=d.model;talkModel();if($('model'))$('model').textContent=model;break;
 case 'response':if(d.id<0)talkReply(d);else answer(d);break;
 case 'voiceError':
  setVoice(false);
  if(!$('modal').hidden&&$('frequency'))talkSetup();
  notice('Нужен установленный русский голос Android для работы без сети');break;
 case 'problem':
  if(d.id&&d.id!==gen)return;
  if(pending?.op==='probe'){
   const k=pending.target;pending=null;
   sheet(engineList[k][0]+' недоступен','<p>'+esc(d.text)+'</p><p>Выбранный движок не изменён.</p>'+action('engines','К списку движков','back'));return
  }
  if(pending&&pending.op==='review'){report=[];closeReview()}
  else if(pending){pending=null;if(waitingMove)moves.pop();waitingMove=null;if(fen)draw()}
  sheet(engineName(),'<p>'+esc(d.text)+'</p>'+action('engines','Выбрать движок','bot','secondary')+action('bots','Новая партия','plus')+action('classic','Классическая доска','gear','secondary'));break
 }
}
function readyGame(d){
 if(School.active())School.close();
 if(Practice.active())Practice.exit();
 resetTalk();
 bundled=['rustfish',...(d.engines||[])];
 const saved=get('engine','rustfish');
 endpoint=get('endpoint','');
 activeEngine=(bundled.includes(saved)||(saved==='torch'&&endpoint))?saved:'rustfish';
 moves=d.line?d.line.split(' '):[];
 side=d.side;level=d.level;flip=d.flip;palette=d.palette;coords=d.coords;
 if(Sudo.enter(d.sudoOpponent))return;
 player=allBots().find(b=>b.id===get('player','')&&b.level===level)||roster[level-1];
 Club.restore();report=[];focus=-1;resetCoach();snapshot()
}
