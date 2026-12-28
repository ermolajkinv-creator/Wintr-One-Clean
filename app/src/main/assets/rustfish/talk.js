'use strict';
// The review coach uses positive IDs. Live messages use negative IDs and the
// same private LocalMind service. A reply is only valid for its original board.
const personalities=[
 'Ты робкий медвежонок. Радуйся открытиям и объясняй как другу-новичку.',
 'Ты озорной кот. Шути о риске и отмечай неожиданные ходы.',
 'Ты внимательная сова. Спокойно объясняй размены, считай фигуры.',
 'Ты невозмутимый белый медведь. Говори коротко о защите и безопасности короля.',
 'Ты хитрый лис. Подмечай комбинации и с юмором признавай удачные трюки соперника.',
 'Ты учтивый кот, завсегдатай шахматного клуба. Хвали точность и объясняй планы.',
 'Ты наблюдательный филин. Задавай наводящие вопросы о том, что изменилось после хода.',
 'Ты лаконичный мастер. Спокойно и точно отмечай угрозы. Уважай соперника.'
];
const talkFrequency={quiet:'По запросу',moments:'События',all:'Каждый ход'};
let frequency=get('talkFrequency','moments'),voiceOn=get('talkVoice',false);
let talkLog=[],live=null,talkId=0,talkTimer,roundEvents=[],lastRound='',talkError='',inputDraft='';
const hasRival=()=>side!==2&&focus<0;
const inChat=()=>!$('modal').hidden&&!!$('thread');
const turnName=()=>notation.length?Math.ceil(notation.length/2)+(notation.length%2?'. ':'… ')+notation[notation.length-1]:'Начало';
const pieceName={p:'пешка',n:'конь',b:'слон',r:'ладья',q:'ферзь',k:'король'};
function describe(m,f){
 const map=decode(f),from=m.slice(0,2),to=m.slice(2,4),p=map[from]?.toLowerCase();
 const ep=p==='p'&&to===f.split(' ')[3]&&!map[to]&&from[0]!==to[0];
 const victim=ep?'p':map[to]?.toLowerCase();
 const castle=p==='k'&&Math.abs(files.indexOf(from[0])-files.indexOf(to[0]))===2;
 let text=pieceName[p]+' '+from+' → '+to;
 if(ep)text+=' · взятие на проходе (en passant), снята пешка '+to[0]+from[1];
 else if(victim)text+=' · взятие ('+pieceName[victim]+')';
 if(castle)text+=' · рокировка';
 if(m[4])text+=' · превращение ('+pieceName[m[4]]+')';
 return {text,ep,special:!!(victim||castle||m[4])}
}
function addLine(role,text,tag=turnName()){
 talkLog.push({role,text,tag});
 if(talkLog.length>28)talkLog.shift()
}
function lastAnswer(){
 for(let i=talkLog.length-1;i>=0;i--)if(talkLog[i].role==='bot')return talkLog[i].text;
 return ''
}
function stopTalk(){
 clearTimeout(talkTimer);
 if(live?.sent)send('stop');
 live=null;
 if(voiceOn)send('hush');
}
function resetTalk(){
 stopTalk();talkLog=[];roundEvents=[];lastRound='';talkError='';inputDraft=''
}
function talkModel(){
 if(live&&live.model!==model)stopTalk();
 talkError='';
 if(modeId&&!modesReady)send('coachModes');
 if($('talkModel'))$('talkModel').textContent=model;
 showTalk()
}
function talkModesReady(failed){
 if(live&&!live.sent){
  if(failed)return talkReply({id:live.id,error:true,done:true,text:'Не удалось загрузить режим LocalMind.'});
  launchTalk()
 }
 if($('talkMode'))$('talkMode').textContent=currentMode()?.title||'Характер соперника'
}
function rememberEvent(prior,m){
 const event=describe(m,prior);
 event.who=color(prior)===side?'Игрок':'Бот';
 event.tag=turnName();
 event.special=event.special||status==='check';
 event.text=event.who+' · '+event.tag+' · '+event.text+(status==='check'?' · шах':'');
 roundEvents.push(event)
}
function afterPly(prior,m){
 if(!hasRival())return;
 rememberEvent(prior,m);
 if(!humanTurn()&&!finished())return;
 const events=roundEvents;roundEvents=[];
 lastRound=events.map(t=>t.text).join('\n');
 if(Sudo.girl)return Sudo.comment();
 if(frequency==='quiet')return;
 const ep=events.find(t=>t.ep);
 const target=fen.split(' ')[3];
 const chance=finished()||target==='-'?null:legal.find(m=>m.slice(2,4)===target&&describe(m,fen).ep);
 if(ep)addLine('fact',ep.text.replace(' · '+ep.tag,''),ep.tag);
 else if(chance)addLine('fact','Можно взять на проходе! '+chance.slice(0,2)+' → '+chance.slice(2)+'. Только сейчас.');
 if(frequency==='moments'&&!finished()&&moves.length>2&&!chance&&!events.some(t=>t.special))return;
 if(talkError||running||live){showTalk();return}
 const prompt=finished()?'Прокомментируй итог партии с уважением к сопернику.':
  ep?'Отреагируй на взятие на проходе и объясни, почему это было возможно.':
  chance?'Подскажи, почему сейчас доступно взятие на проходе '+chance+'.':
  'Коротко отреагируй на последний обмен ходами. Не подсказывай следующий ход без просьбы.';
 const at=fen;
 showTalk();
 talkTimer=setTimeout(()=>{
  if(at===fen&&hasRival()&&!pending&&!live&&!running&&frequency!=='quiet'&&!document.hidden)
   askRival('auto',prompt)
 },260)
}
function askRival(kind,question,facts=''){
 if(!hasRival()||!fen)return;
 if(pending)return notice('Дождись хода соперника');
 if(running)return notice('Тренер ещё разбирает партию');
 stopTalk();
 talkError='';
 if(kind!=='auto')addLine('you',question);
 if(kind==='hint')addLine('fact',facts,engineName());
 live={kind,question,facts,id:--talkId,at:fen,model,text:'',sent:false};
 showTalk();
 if(modeId&&!modesReady)send('coachModes');
 else launchTalk()
}
function launchTalk(){
 const chat=live;
 if(!chat||chat.sent)return;
 const persona=player.persona||Club.theme(player)?.persona||personalities[player.level-1];
 const recent=notation.map((m,i)=>(i%2?'':(i/2+1)+'. ')+m).slice(-16).join(' ');
 const history=chat.kind!=='question'?'':talkLog.slice(0,-1)
  .filter(t=>t.role!=='fact').slice(-4).map(t=>(t.role==='you'?'Игрок':'Бот')+': '+t.text.slice(0,220)).join('\n');
 const rules=currentMode()?.instruction||'';
 chat.instructions=[
  'Ты играешь в шахматы за '+(side===0?'чёрных':'белых')+'. Собеседник играет за '+(side===0?'белых':'чёрных')+'. Говори от первого лица.',
  persona, rules,
  'Ответь по-русски, на ты, без разметки, в 1–3 коротких предложениях. Не выдумывай ходы, оценки или результат. Если дан совет движка, объясни именно его. Не выдавай варианты за сыгранные ходы.'
 ].filter(Boolean).join('\n');
 // Keep advice focused on the move. Old SAN can refer to captured pieces.
 const text=chat.kind==='hint'?[
  chat.instructions,
  engineName()+' предлагает ход '+hint+' игроку. '+chat.facts,
  'Объясни игроку смысл именно этой подсказки. Опирайся только на эти сведения. Не добавляй других ходов или полей.'
 ].join('\n'):[
  chat.instructions,
  history?'Предыдущие реплики (могут относиться к старым позициям)\n'+history:'',
  'Последние ходы SAN: '+(recent||'начальная позиция'),
  'Текущая позиция FEN: '+fen,
  finished()?'Итог с точки зрения игрока: '+resultText()+' '+result():'Сейчас ходят '+(color(fen)?'чёрные':'белые')+(status==='check'?', шах.':'.'),
  lastRound,chat.facts,chat.question
 ].filter(Boolean).join('\n');
 chat.sent=true;
 send('ask',{id:chat.id,turns:[text]})
}
// Small language models sometimes echo the position or loop over the same line.
// Never read the prompt back to the player. Keep the engine's hint visible.
function cleanReply(raw,instructions=''){
 if(/последние ходы SAN:|текущая позиция FEN:/i.test(raw))return '';
 const lines=[];
 for(const line of raw.trim().split(/\n+/)){
  if(line.length>=40&&instructions.includes(line.slice(0,40)))return '';
  if(lines.length&&line.trim()===lines[lines.length-1])break;
  lines.push(line.trim())
 }
 return lines.join('\n')
}
function talkReply(d){
 if(!live||d.id!==live.id||live.at!==fen||!hasRival())return;
 live.text=d.error?d.text:cleanReply(d.text||'',live.instructions);
 if(d.done){
  const done=live;live=null;
  if(done.kind==='auto'&&Club.theme(player)&&(d.error||!done.text)){
   if(talkLog.at(-1)?.role!=='fact'||talkLog.at(-1)?.tag!==turnName())
    addLine('bot',Club.reply(),'Реплика бота');
   talkError='';showTalk();return
  }
  const extraSquare=done.kind==='hint'&&done.text?.match(/[a-h][1-8]/gi)?.some(s=>!done.facts.includes(s.toLowerCase()));
  if(!d.error&&extraSquare)talkError='В ответе модели появились другие поля. Проверь подсказку движка на доске.';
  else if(!d.error&&d.text?.trim()&&!done.text)talkError='LocalMind повторил запрос. Попробуй другую модель.';
  else if(d.error||!done.text)talkError=done.text||'LocalMind не ответил. Выбери модель в настройках чата.';
  else{
   addLine('bot',done.text.trim());
   if(voiceOn&&!document.hidden)send('speak',{text:done.text.trim()})
  }
 }
 showTalk()
}
let rivalHint=false;
function requestHint(chat){
 if(!writable())return notice(finished()?'Партия завершена':'Подожди ответа движка');
 stopTalk();
 if(chat)dismiss();
 rivalHint=chat;
 Club.assist(1);query('think',{level:6});pending.hint=true;pending.explain=hasRival()&&(chat||(!Kotiki.trainer()&&frequency!=='quiet'));
 statusLine();showTalk()
}
function hintFacts(m){
 const from=m.slice(0,2),to=m.slice(2,4),board=decode(fen),p=board[from].toLowerCase();
 const info=describe(m,fen),facts=[info.text+'.'];
 if(status==='check')facts.push('Так ты выходишь из-под шаха.');
 if(info.ep)facts.push('Это взятие доступно только сейчас.');
 else if(p==='k'&&Math.abs(files.indexOf(from[0])-files.indexOf(to[0]))===2)
  facts.push('Король уходит из центра, а ладья подключается к игре.');
 else if(m[4])facts.push('Пешка дошла до последней горизонтали.');
 else if('nb'.includes(p)&&from[1]===(color(fen)?'8':'1')&&from[1]!==to[1])
  facts.push('Ты развиваешь фигуру, выводя её с начальной горизонтали.');
 if(p==='p'&&/^[de][45]$/.test(to))facts.push('Так ты занимаешь центр пешкой.');
 return facts.join(' ')
}
function explainHint(m){
 if(!running)askRival('hint','Почему стоит так пойти?',hintFacts(m))
}
function setVoice(value){
 voiceOn=value;store('talkVoice',value);
 if(!value)send('hush');
 else if(lastAnswer())send('speak',{text:lastAnswer()});
 else send('speak',{text:'Озвучка включена. Твой ход!' });
 showTalk()
}
function showTalk(){
 const visible=hasRival()&&!!fen;
 $('openTalk').hidden=!visible;
 const bubble=$('bubble');
 bubble.hidden=!visible;
 document.body.classList.toggle('withRival',visible);
 if(!visible)return;
 const last=talkLog[talkLog.length-1];
 const fact=last?.role==='fact';
 const preview=live?.text||live&&(fact?last.text:'LocalMind думает…')||
  talkError&&(fact?last.text:'Открыть настройки LocalMind')||
  (last&&last.role!=='you'?last.text:'Спроси меня о позиции');
 const source=live?.text?'LocalMind':fact?last.tag:talkError?'Нет ответа':last?.role==='bot'?(['Приветствие','Реплика бота','SUDO'].includes(last.tag)?last.tag:'LocalMind'):'Чат';
 bubble.innerHTML=portrait(player)+'<div class="grow"><div class="byline"><b>'+esc(player.name)+'</b><small>'+esc(source)+'</small></div><div class="snippet">'+esc(preview)+'</div></div><i>'+icon('chat')+'</i>';
 if(inChat())renderThread()
}
function openChat(){
 if(!hasRival())return;
 if(running)resetCoach();
 sheet('Чат с соперником','<div id="chatHeader">'+portrait(player)+'<div class="grow"><b class="name">'+esc(player.name)+'</b><small id="talkModel">'+esc(model)+'</small></div>'+
  '<button data-do="voice" id="voiceBtn" aria-label="Озвучка"></button><button data-do="talkSetup" aria-label="Настройки чата">'+icon('settings')+'</button></div>'+
  '<div id="thread" role="log" aria-live="polite"></div>'+
  '<div id="quick"><button data-do="chatHint">'+icon('bulb')+'Подскажи</button><button data-do="explain">'+icon('star')+'Объясни ход</button></div>'+
  '<form id="compose"><input aria-label="Вопрос сопернику" maxlength="360" placeholder="Напиши сопернику…" autocomplete="off" enterkeyhint="send" id="question">'+
  '<button class="primary" type="submit" aria-label="Отправить" id="submitTalk">'+icon('send')+'</button></form>');
 $('question').value=inputDraft;
 $('question').oninput=e=>{inputDraft=e.target.value};
 $('compose').onsubmit=e=>{
  e.preventDefault();
  if(live){stopTalk();showTalk();return}
  const text=inputDraft.trim();
  if(!text||pending||running)return;
  inputDraft='';$('question').value='';askRival('question',text)
 };
 renderThread()
}
function renderThread(){
 const list=$('thread'),atEnd=list.scrollHeight-list.clientHeight-list.scrollTop<35;
 let html=talkLog.map(t=>'<div class="msg '+t.role+'"><small>'+esc(t.tag)+'</small>'+esc(t.text)+'</div>').join('');
 if(!html&&!live)html='<div class="welcome">'+portrait(player)+'<b>'+esc(player.name)+'</b><p>Спроси про замысел хода, попроси совет или просто поболтай.</p><small>Отвечает LocalMind на устройстве</small></div>';
 if(live)html+='<div class="msg bot"><small>LocalMind</small>'+esc(live.text||'Думаю…')+'</div>';
 if(talkError)html+='<div class="msg error">'+esc(talkError)+action('model','Открыть LocalMind','star','secondary')+'</div>';
 list.innerHTML=html;
 if(atEnd||!live?.text)list.scrollTop=list.scrollHeight;
 $('voiceBtn').innerHTML=icon(voiceOn?'sound':'mute');$('voiceBtn').setAttribute('aria-pressed',String(voiceOn));
 $('submitTalk').innerHTML=icon(live?'stop':'send');
 $('submitTalk').setAttribute('aria-label',live?'Остановить':'Отправить');
 $('submitTalk').disabled=!live&&!!(pending||running);
 $('quick').querySelector('[data-do="chatHint"]').disabled=!writable()||running;
 $('quick').querySelector('[data-do="explain"]').disabled=!moves.length||!!pending||running;
 $('question').placeholder=pending?'Соперник думает…':live?'Пишу ответ…':'Напиши сопернику…'
}
function talkSetup(){
 const tabs=Object.keys(talkFrequency).map(k=>action('frequency:'+k,talkFrequency[k],'',frequency===k?'active':'')).join('');
 sheet('Чат с ботом','<h3>Когда комментировать партию</h3><div class="pair seg" id="frequency">'+tabs+'</div>'+
 '<p class="explain">«События» — начало партии, взятия, шахи, рокировка, превращение и итог. «Каждый ход» — после каждого ответа бота. Вопросы в чате доступны всегда.</p>'+
 prefRow('voice','Озвучка ответов',voiceOn?'Включена · русский голос Android':'Выключена',voiceOn?'sound':'mute')+
 '<button class="row" data-do="model">'+icon('star')+'<div class="grow"><b>Модель LocalMind</b><small id="talkModel">'+esc(model)+'</small></div>'+icon('right')+'</button>'+
 '<button class="row" data-do="coach">'+icon('settings')+'<div class="grow"><b>Режим тренера</b><small id="talkMode">'+esc(currentMode()?.title||'Характер соперника')+'</small></div>'+icon('right')+'</button>'+
 '<p class="explain">В чате действует выбранный режим LocalMind. Для своего бота можно задать характер в редакторе. Модель видит позицию и последние реплики. Она может ошибиться. Стрелку рисует шахматный движок.</p>'+
 (hasRival()?action('talk','Вернуться в чат','chat')+action('clearChat','Очистить чат','x','secondary'):''));
 if(modeId&&!modesReady)send('coachModes')
}
function talkAction(k,v){
 switch(k){
 case 'talk':openChat();break;
 case 'talkSetup':talkSetup();break;
 case 'voice':setVoice(!voiceOn);if(!inChat())talkSetup();break;
 case 'frequency':
  frequency=v;store('talkFrequency',v);
  if(live?.kind==='auto'||v==='quiet')stopTalk();
  showTalk();talkSetup();break;
 case 'clearChat':resetTalk();showTalk();openChat();break;
 case 'chatHint':requestHint(true);break;
 case 'explain':askRival('explain','Объясни, зачем был сделан ход '+turnName()+'.');break;
 default:return false
 }
 return true
}
