'use strict';
const grades={
 brilliant:['Блестяще','#51ded2','!!'],best:['Лучший','#a4ec91','★'],good:['Хорошо','#87c9fd','✓'],
 forced:['Единственный','#c4b5ff','1'],inaccuracy:['Неточность','#ffdb71','?!'],
 mistake:['Ошибка','#ff9e59','?'],blunder:['Зевок','#ff787c','??']
};
let report=[],jumpTo=0,depth=get('depth',3),requestedDepth=0,model='Модель LocalMind';
let task=0,queue=[],notes='',running=false,auto=false;
const defaultPrompt='Ты доброжелательный шахматный тренер. По-русски кратко объясни решающий момент, покажи более сильный ход и дай одно упражнение на будущее.';
let promptText=get('prompt',defaultPrompt);
function startReview(n){
 dismiss();
 if(!moves.length)return notice('Сначала сделай хотя бы один ход');
 if(pending&&pending.op!=='review')return notice('Подожди ответа движка');
 if(pending&&pending.op==='review')return;
 selected=hint='';jumpTo=n;
 if(report.length===moves.length&&requestedDepth===depth){focus=n||moves.length;draw();return}
 focus=0;report=[];requestedDepth=depth;
 query('review',{depth});draw()
}
function feedReview(text){
 if(text.startsWith('done|')){
  pending=null;
  if(report.length!==moves.length){closeReview();return notice('Разбор не завершён')}
  focus=jumpTo||report.reduce((worst,r,i)=>r.before-r.after>report[worst].before-report[worst].after?i:worst,0)+1;
  draw();if(auto){auto=false;coach();ask(false)}return
 }
 const [,n,san,grade,before,after,best,bestSan,reply,used,board]=text.split('|');
 report.push({n:+n,san,grade,before:+before,after:+after,best,bestSan,reply,used:+used,fen:board});
 if(+n%4===0||+n===moves.length)$('counter').textContent=n+' / '+moves.length
}
function closeReview(){
 if(pending&&pending.op==='review'){abort();report=[]}
 auto=false;focus=-1;hint='';draw()
}
function score(n){
 if(Math.abs(n)>29900)return (n<0?'−':'')+'М'+Math.ceil((30000-Math.abs(n))/2);
 return (n>0?'+':'')+(n/100).toFixed(2)
}
function showReview(){
 $('graph').innerHTML='';$('advice').innerHTML='';
 if(pending){$('advice').textContent=engineName()+' сравнивает каждый ход с лучшим вариантом…';return}
 $('graph').innerHTML=report.map((r,i)=>{
  const white=(i%2?-1:1)*r.after,h=Math.min(50,5+Math.abs(white)/12);
  return '<button aria-label="Полуход '+(i+1)+'" data-do="at:'+(i+1)+'" class="'+(focus===i+1?'now':'')+'"><b style="height:'+h+'%;top:'+(white>0?50-h:50)+'%;background:'+(white>0?'#dce4ef':'#79889e')+'"></b></button>'
 }).join('');
 const r=report[focus-1];
 if(!r){$('advice').innerHTML='<b>Начальная позиция</b><br>Выбери ход на графике';return}
 const [label,tint]=grades[r.grade],diff=r.best!==moves[focus-1];
 $('advice').innerHTML='<div class="spread"><b style="color:'+tint+'">'+esc(r.san)+' · '+label+'</b><b>'+score(r.before)+' → '+score(r.after)+'</b></div>'+
 '<div class="spread"><small>'+(diff?'Лучше '+esc(r.bestSan):'Совпал с выбором движка')+(r.reply?' · ответ '+esc(r.reply):'')+'</small><small>Гл. '+r.used+'</small></div>';
 // The arrow starts in the position BEFORE this move, displayed on request.
 if(diff){
  const button=document.createElement('button');button.textContent='Показать '+r.bestSan+' на доске';
  button.className='variation';button.dataset.do='variation';$('advice').appendChild(button)
 }
}
function resetCoach(){
 if(running)send('stop');
 task++;queue=[];running=false;auto=false;notes=''
}
function coach(){
 sheet('Тренер LocalMind','<button class="row list" data-do="model">'+icon('star')+'<div class="grow"><b id="model" class="name">'+esc(model)+'</b><small>Выбрать локальную модель</small></div>'+icon('right')+'</button>'+
 '<label for="prompt">Твой промпт</label><textarea rows="4" maxlength="850" id="prompt"></textarea>'+
 '<small>Сохраняется на этом устройстве. Имена и фото ботов не передаются модели.</small>'+
 '<div id="answer" '+(notes||running?'':'hidden')+'></div><div id="askControls"></div>'+
 '<h3>'+(activeEngine==='lc0'?'Лимит узлов':'Глубина поиска')+' · '+engineName()+'</h3><div class="pair seg">'+[3,4].map(n=>action('depth:'+n,(n===3?'Быстро · ':'Глубже · ')+(activeEngine==='rustfish'?n:activeEngine==='lc0'?(n===3?32:96):n===3?6:9),'',depth===n?'active':'')).join('')+'</div>'+
 '<p class="explain">Оценка дана со стороны ходившего. 1,00 ≈ одна пешка. М1 означает мат в один ход. На графике белые сверху. «Блестяще» — оценка жертвы по эвристике. При малой глубине движок может упустить сильное продолжение.</p>'+
 action('defaults','Сбросить промпт','undo','secondary'));
 $('prompt').value=promptText;$('prompt').oninput=()=>{promptText=$('prompt').value;store('prompt',promptText)};
 $('answer').textContent=notes;askControls()
}
function askControls(){
 if(!$('askControls'))return;
 $('askControls').innerHTML=running?action('stopCoach','Остановить','x'):
  action('full','Объяснить партию','star')+(focus>0&&report.length===moves.length&&requestedDepth===depth?action('one','Объяснить ход '+report[focus-1].san,'bulb','secondary'):'')
}
function ask(one){
 if(!moves.length)return notice('Сначала сыграй партию');
 if(pending)return notice('Подожди ответа движка');
 if(report.length!==moves.length||requestedDepth!==depth){
  auto=true;startReview(0);return
 }
 resetCoach();
 const prefix=(promptText.trim()||defaultPrompt)+'\nОценки '+engineName()+', для каждой строки со стороны ходившего, в пешках. М — мат. Порядок: номер и ход, метка, оценка лучшего и сыгранного, лучший ход, возможный ответ. Не выдумывай вариантов.\n';
 let chunk='';
 for(const r of one?[report[focus-1]]:report){
  const line=Math.ceil(r.n/2)+(r.n%2?'.':'...')+r.san+' '+r.grade+' '+score(r.before)+'/'+score(r.after)+' '+r.bestSan+' '+(r.reply||'—')+'\n';
  if(chunk.length+line.length>2850){queue.push(prefix+chunk);chunk=''}
  chunk+=line
 }
 if(one)chunk+='Позиция до хода: '+(focus===1?startFen:report[focus-2].fen);
 else chunk+='Итог партии: '+result();
 queue.push(prefix+chunk);
 running=true;askControls();requestNext()
}
let previous='';
function requestNext(){
 previous=notes+(notes?'\n\n':'');
 const text=queue.shift();
 if($('answer')){$('answer').hidden=false;$('answer').textContent=previous+'LocalMind думает…'}
 send('ask',{id:++task,turns:[text]})
}
function answer(d){
 if(!running||d.id!==task)return;
 notes=previous+d.text;
 if($('answer'))$('answer').textContent=notes;
 if(d.done){
  if(queue.length&&!d.error){requestNext();return}
  running=false;askControls();
  if($('modal').hidden)notice('Открой LocalMind в разборе')
 }
}
function reviewAction(k,v){
 switch(k){
 case 'review':startReview(0);break;
 case 'at':if(focus<0)startReview(+v);else if(!pending){focus=+v;draw()}break;
 case 'prev':case 'next':
  if(!pending){focus=Math.min(report.length,Math.max(0,focus+(k==='prev'?-1:1)));draw();fx('move')}break;
 case 'closeReview':closeReview();break;
 case 'variation':{
  const r=report[focus-1],prev=focus;
  if($('board').querySelector('svg')){paint();$('advice').querySelector('button').textContent='Показать '+r.bestSan+' на доске';return}
  focus--;paint();focus=prev;
  const badge=$('board').querySelector('.mark');if(badge)badge.remove();
  $('board').insertAdjacentHTML('beforeend',arrow(r.best));$('advice').querySelector('button').textContent='Вернуть сыгранный ход';break
 }
 case 'coach':coach();break;
 case 'depth':if(!running){depth=+v;store('depth',depth);coach()}break;
 case 'model':send('model');break;
 case 'defaults':promptText=defaultPrompt;store('prompt',promptText);coach();break;
 case 'one':case 'full':ask(k==='one');break;
 case 'stopCoach':resetCoach();coach();break
 }
}
send('init');
