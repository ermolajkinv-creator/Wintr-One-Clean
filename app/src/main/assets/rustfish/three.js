window.Three=(()=>{
 const V=Variant, standalone=document.body.hasAttribute('data-three');
 const root=document.createElement('div');
 root.id='three';root.hidden=true;document.body.append(root);
 const names={a:'Архиепископ',c:'Канцлер',k:'Король',q:'Ферзь',p:'Пешка',n:'Конь',b:'Слон',r:'Ладья'};
 const icons={
  back:'M19 12H5m7-7-7 7 7 7', undo:'M9 5 4 10l5 5M4 10h10a5 5 0 0 1 0 10h-3',
  flip:'M4 10V5h5M4 5l6 6M20 14v5h-5m5 0-6-6M4 19l16-14',
  plus:'M5 12h14M12 5v14',help:'M12 22a10 10 0 1 0 0-20 10 10 0 1 0 0 20M9 9a3 3 0 1 1 4 3l-1 1v1m0 3h.01',
  bot:'M5 7h14q2 0 2 2v9H3V9q0-2 2-2M12 3v4M8 12v1m8-1v1M1 12h2m18 0h2',
  duo:'M8 12a4 4 0 1 0 0-8 4 4 0 1 0 0 8M1 20q0-6 7-6t7 6M15 5q6 3 0 6m2 3q5 1 5 6'
 };
 function icon(k){return '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round"><path d="'+icons[k]+'"/></svg>'}
 function piece(p){
  const t=p.toLowerCase(),w=p!==t;
  if(!'ac'.includes(t))return '<img draggable="false" alt="" src="pieces/'+(w?'w':'b')+t+'.svg">';
  const shape=t==='a'?'M12 37Q19 30 14 25Q7 17 24 3Q41 17 34 25Q29 30 36 37Z':'M12 36L16 22L10 17V6H17V12H21V5H27V12H31V6H38V17L32 22L36 36Z';
  return '<svg viewBox="0 0 48 48" stroke="#101f29" stroke-width="2" stroke-linejoin="round" fill="'+(w?'#fffbeb':'#1c303d')+'"><path d="'+shape+'M11 35H37L41 42H7Z"/><path fill="'+(t==='a'?'#65e0ca':'#ffb74c')+'" d="M15 30L23 22L18 24L16 20L23 15L23 11Q35 15 31 30Z"/><path d="M14 38H34" stroke="'+(w?'#56666a':'#d9e8ea')+'"/></svg>'
 }
 const btn=(k,label)=>'<button data-cmd="'+k+'">'+icon(k)+label+'</button>';
 root.innerHTML='<div class="frame"><div class="top">'+(standalone?'<span class="mark">'+piece('C')+'</span>':btn('back',''))+'<strong>Шахматы <em>3.0</em></strong><small>10 × 8</small>'+btn('help','')+'</div>'+
 '<div class="arena"><div class="seat3"></div><div class="grid3"></div><div class="seat3"></div></div>'+
 '<div class="panel3"><div class="modes">'+btn('bot','С ботом')+btn('duo','Вдвоём')+'</div><div class="summary"><b aria-live="polite"></b><small></small></div><div class="moves3"></div>'+
 '<div class="tools3">'+btn('undo','Назад')+btn('flip','Поворот')+btn('plus','Новая игра')+'</div>'+
 '<div class="legend">'+['A','C'].map((p,i)=>'<button data-cmd="help">'+piece(p)+'<span>'+names[p.toLowerCase()]+'<small>'+['Слон + конь','Ладья + конь'][i]+'</small></span></button>').join('')+'</div></div></div><div class="shade" hidden><div role="dialog" aria-modal="true"></div></div>';
 const el=q=>root.querySelector(q),grid=el('.grid3'),shade=el('.shade'),dlg=el('[role=dialog]');
 el('.top button:last-child').ariaLabel='Правила';
 if(!standalone)el('.top button').ariaLabel='К классическим шахматам';
 let bot=true,flip=false,states,keys,history,s,legal,selected,timer,end,dialog;
 function save(){
  try{localStorage.setItem('rustfish.three.v1',JSON.stringify({bot,flip,history}))}catch{}
 }
 function reset(){
  clearTimeout(timer);selected=-1;s=V.start();states=[s];history=[];keys=[V.key(s)]
 }
 function push(m){
  history.push(m);s=V.move(s,m);states.push(s);keys.push(V.key(s));selected=-1
 }
 function open(){
  reset();
  try{
   const data=JSON.parse(localStorage.getItem('rustfish.three.v1'));
   if(data){
    bot=!!data.bot;flip=!!data.flip;
    for(const step of data.history){
     const m=V.legal(s).find(x=>x.i===step.i&&x.j===step.j&&x.promote===step.promote);
     if(!m)break;
     push(m)
    }
   }
  }catch{reset()}
  root.hidden=false;document.body.classList.add('inThree');closeDialog()
 }
 function back(){
  if(!shade.hidden)return closeDialog();
  if(standalone)return false;
  clearTimeout(timer);root.hidden=true;document.body.classList.remove('inThree');return true
 }
 function paint(){
  const last=history[history.length-1],threat=V.check(s),to=legal.filter(m=>m.i===selected);
  let html='';
  for(let n=0;n<80;n++){
   const i=flip?79-n:n,p=s.b[i],sq=V.square(i),hit=to.some(m=>m.j===i);
   const cls=[(n+Math.floor(n/10))%2?'dark':'light',last&&(last.i===i||last.j===i)?'recent':'',selected===i?'sel':'',
    hit?(p||s.ep===i?'capture':'target'):'',threat&&p===(s.turn===1?'K':'k')?'danger':''].join(' ');
   html+='<button class="'+cls+'" data-square="'+i+'" aria-label="'+sq+(p?' '+names[p.toLowerCase()]+' '+(V.side(p)===1?'белых':'чёрных'):'')+'">'+
    (n%10===0?'<i>'+sq[1]+'</i>':'')+(n>=70?'<u>'+sq[0]+'</u>':'')+(p?piece(p):'')+'</button>'
  }
  grid.innerHTML=html;
  el('.summary b').textContent=end||(threat?'Шах! ':'')+(bot&&s.turn<0?'Бот думает…':s.turn>0?'Ход белых':'Ход чёрных');
  el('.summary small').textContent=selected>=0?names[s.b[selected].toLowerCase()]:'Ход '+(1+Math.floor(history.length/2))
 }
 function draw(){
  clearTimeout(timer);legal=V.legal(s);end=V.result(s,legal,keys);save();paint();
  root.querySelectorAll('.seat3').forEach((seat,index)=>{
   const w=!!index!==flip,active=!end&&w===(s.turn===1);
   seat.innerHTML=piece(w?'K':'k')+'<b>'+(bot?(w?'Вы':'Бот'):(w?'Белые':'Чёрные'))+'</b>'+(bot?'<small>'+(w?'Белые':'Чёрные')+'</small>':'')+'<span></span>';
   seat.classList.toggle('turn',active)
  });
  el('[data-cmd=bot]').classList.toggle('on',bot);el('[data-cmd=duo]').classList.toggle('on',!bot);
  el('[data-cmd=undo]').disabled=!history.length;
  const strip=el('.moves3');
  strip.innerHTML=history.map((m,i)=>(i%2?'':'<small>'+(i/2+1)+'.</small>')+'<span>'+V.square(m.i)+(states[i].b[m.j]?'×':'–')+V.square(m.j)+(m.promote?'='+m.promote.toUpperCase():'')+'</span>').join('')||'Выберите фигуру на доске';
  strip.scrollLeft=strip.scrollWidth;
  if(!end&&bot&&s.turn<0&&shade.hidden)timer=setTimeout(()=>{push(V.choose(s,legal));draw()},340)
 }
 function show(html,confirm){
  clearTimeout(timer);dialog=confirm;shade.hidden=false;
  dlg.innerHTML=html+'<div class="tools3"><button data-cmd="cancel">'+(confirm?'Отмена':'Закрыть')+'</button>'+(confirm?'<button data-cmd="ok">Начать</button>':'')+'</div>'
 }
 function closeDialog(){shade.hidden=true;dialog=null;draw();return true}
 function tap(i){
  if(end||bot&&s.turn<0)return;
  const options=legal.filter(m=>m.i===selected&&m.j===i);
  if(options.length>1){
   show('<h2>Превращение пешки</h2><div class="promote">'+options.map(m=>'<button data-to="'+m.j+'" data-cmd="promote'+m.promote+'" aria-label="'+names[m.promote.toLowerCase()]+'">'+piece(m.promote)+'</button>').join('')+'</div>');
   return
  }
  if(options.length){push(options[0]);draw();return}
  selected=i!==selected&&s.b[i]&&V.side(s.b[i])===s.turn?i:-1;paint()
 }
 root.onclick=e=>{
  const b=e.target.closest('button');
  if(e.target===shade)return closeDialog();
  if(!b||(!shade.hidden&&!shade.contains(b)))return;
  if(b.dataset.square!=null)return tap(+b.dataset.square);
  const k=b.dataset.cmd;
  if(k==='back')return back();
  if(k==='cancel')return closeDialog();
  if(k==='ok'){dialog();return closeDialog()}
  if(k==='help')return show('<h2>Шахматы 3.0</h2><p>Поставьте мат на доске 10×8. Нажмите на фигуру, затем на подсвеченное поле.</p><div class="legend">'+el('.legend').innerHTML+'</div><p>Обе новые фигуры могут перепрыгивать через другие фигуры при ходе конём. Пешка может превратиться и в одну из них.</p><p>При рокировке король идёт на три клетки к ладье. Взятие на проходе действует один ход. Третье повторение позиции или 50 ходов без взятия и хода пешкой дают ничью.</p>');
  if(k.startsWith('promote')){push(legal.find(m=>m.i===selected&&m.j===+b.dataset.to&&m.promote===k.slice(7)));return closeDialog()}
  if(k==='undo'){
   do{states.pop();history.pop();keys.pop();s=states[states.length-1]}while(bot&&s.turn<0);
   selected=-1
  }else if(k==='flip')flip=!flip;
  else{
   if(k!=='plus'&&bot===(k==='bot'))return;
   const restart=()=>{if(k!=='plus')bot=k==='bot';flip=false;reset()};
   if(history.length)return show('<h2>Начать новую игру?</h2><p>Текущая партия завершится.</p>',restart);
   restart()
  }
  draw()
 };
 if(standalone)open();
 return {open,back,active:()=>!root.hidden}
})();
