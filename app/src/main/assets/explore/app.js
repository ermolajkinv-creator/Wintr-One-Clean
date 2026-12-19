'use strict';
const shapes={
 search:'M18 10a8 8 0 1 1-16 0 8 8 0 1 1 16 0M16 16l6 6',pin:'M12 22c-2-2-8-7-8-13a8 8 0 1 1 16 0c0 6-6 11-8 13M15 9a3 3 0 1 1-6 0 3 3 0 1 1 6 0',
 layers:'M2 7l10-5 10 5-10 5ZM2 12l10 5 10-5M2 17l10 5 10-5',star:'M12 2l3 6 7 1-5 5 1 7-6-3-6 3 1-7-5-5 7-1Z',
 spark:'M10 4q.6 8 8 9-7.4.8-8 9-.7-8.2-8-9 7.3-1 8-9ZM19 2v6m-3-3h6M19 17v4m-2-2h4',
 music:'M9 18V5l12-3v13M9 18a3.5 3 0 1 1-7 0 3.5 3 0 0 1 7 0M21 15a3.5 3 0 1 1-7 0 3.5 3 0 0 1 7 0M9 9l12-3',
 walk:'M16 4a2 2 0 1 1-4 0 2 2 0 0 1 4 0M6 13l1-4 5-2 2 4 4 2M12 7l-2 7 4 2 2 6M10 14l-2 5-4 2',
 next:'M9 5l7 7-7 7',back:'M15 5l-7 7 7 7',up:'M5 15l7-7 7 7',plus:'M4 12h16M12 4v16',minus:'M4 12h16',x:'M5 5l14 14M19 5 5 19',undo:'M10 4 4 10l6 6M4 10h10a6 6 0 0 1 0 12',
 check:'M4 12l5 5L20 6',external:'M12 5H5v14h14v-7M14 3h7v7M21 3 10 14',
 city:'M2 21V10h7M9 21V3h8v18M17 8h5v13M2 21h20M12 7h2M12 11h2M12 15h2M5 14h1M5 17h1',
 send:'M3 3l19 9-19 9 3-9ZM6 12h16',copy:'M9 9h12v12H9zM5 16H3V3h13v2',play:'M6 3v18l15-9Z',pause:'M7 4v16M17 4v16',skip:'M5 5v14l11-7zM20 5v14',prev:'M19 5v14L8 12zM4 5v14',mic:'M9 5a3 3 0 0 1 6 0v7a3 3 0 0 1-6 0ZM5 11v1a7 7 0 0 0 14 0v-1M12 19v3',folder:'M2 6a2 2 0 0 1 2-2h6l2 3h8q2 0 2 2v9q0 2-2 2H4q-2 0-2-2Z',clock:'M12 3a9 9 0 1 1 0 18 9 9 0 0 1 0-18M12 7v5l4 2',link:'M4 12h16M14 6l6 6-6 6'};
function icon(key){return '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.85" stroke-linecap="round" stroke-linejoin="round"><path d="'+shapes[key]+'"/></svg>'}
const esc=s=>String(s).replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;').replace(/"/g,'&quot;');
document.querySelectorAll('[data-i]').forEach(i=>i.innerHTML=icon(i.dataset.i));
const bridge=window.Winter,call=(type,data={})=>{if(bridge)bridge.request(type,JSON.stringify(data))};
let googleSession=null,providerQuery='';
let stride=0,goal=null,walkingRequest=0,panel='',external='',undo=get('undo',[]),favs=get('favs',[]),speed=0,keys={},axis=[0,0],stepTime=0,motion=0,timer,saveTimer,liveQuery=0;
const destinations=[
 ['Нью-Йорк','Брайант-парк · США',40.754178,-73.984594,29,'new york manhattan nyc сша'],
 ['Москва','Красная площадь · Россия',55.75395,37.62073,150,'moscow россия кремль'],
 ['Париж','Марсово поле · Франция',48.85694,2.29622,317,'paris france эйфелева башня'],
 ['Токио','Перекрёсток Сибуя · Япония',35.65952,139.70055,322,'tokyo japan shibuya'],
 ['Санкт-Петербург','Дворцовая площадь · Россия',59.93916,30.31591,4,'petersburg питер спб'],
 ['Сеул','Кванхвамун · Корея',37.5726,126.9768,0,'seoul korea'],
 ['Дубай','Бурдж-Халифа · ОАЭ',25.19544,55.27256,28,'dubai'],
 ['Лондон','Вестминстер · Великобритания',51.5008,-.12334,259,'london england'],
 ['Сидней','Оперный театр · Австралия',-33.85859,151.21437,15,'sydney australia'],
 ['Стамбул','Султанахмет · Турция',41.00604,28.97835,49,'istanbul'],
 ['Рим','Колизей · Италия',41.89056,12.49011,104,'roma rome'],
 ['Рио-де-Жанейро','Копакабана · Бразилия',-22.97623,-43.18893,55,'rio brazil'],
 ['Каир','Пирамиды Гизы · Египет',29.9776,31.13546,270,'cairo egypt'],
 ['Сингапур','Марина-Бэй',1.2864,103.85475,107,'singapore'],
 ['Барселона','Саграда Фамилия · Испания',41.40275,2.17595,310,'barcelona'],
 ['Кейптаун','Набережная · ЮАР',-33.90561,18.42218,153,'cape town'],
 ['Владивосток','Золотой мост · Россия',43.11237,131.8995,126,'vladivostok'],
 ['Буэнос-Айрес','Обелиск · Аргентина',-34.60385,-58.3814,182,'buenos aires']
].map(([name,note,lat,lon,bearing,keywords],i)=>({name,lat,lon,bearing,note:note+(i<4?' · В APK':''),keywords}));
function toast(msg){clearTimeout(timer);$('toast').hidden=false;$('toast').textContent=msg;timer=setTimeout(()=>$('toast').hidden=true,3600)}
const coords=p=>p.lat.toFixed(5)+', '+p.lon.toFixed(5);
const dist=(a,b)=>Math.hypot((a.lat-b.lat)*111320,wrap(a.lon-b.lon)*111320*Math.cos(a.lat*rad));
const favorite=()=>favs.findIndex(f=>dist(pos,f)<15);
function display(){
 if(!pos.anchor)pos.anchor={lat:pos.lat,lon:pos.lon};
 if(dist(pos,pos.anchor)>15000){
  let near=destinations.find(a=>dist(a,pos)<12000);
  pos.name=near?near.name:'Точка на карте';pos.anchor=near||{lat:pos.lat,lon:pos.lon}
 }
 $('name').textContent=pos.name;$('position').textContent=coords(pos);
 $('needle').style.transform='rotate('+(-pos.bearing)+'deg)';
 $('view').textContent=view;$('star').classList.toggle('saved',favorite()>=0);
 $('undo').hidden=!undo.length;$('marker').hidden=walking;
 $('view').hidden=walking||flat;$('right').querySelector('.zoom').hidden=walking;
 const ground=walking;
 $('stick').hidden=!ground;$('speed').hidden=!walking;$('mini').hidden=!walking||!!googleSession;
 $('credits').hidden=!!googleSession||!!external;
 const credit='© OpenStreetMap · OpenFreeMap'+(walking?' · Mapzen':'');
 if($('credits').textContent!==credit)$('credits').textContent=credit;
 $('photos').hidden=!!googleSession;
 $('altitude').hidden=!walking;
 $('googleButton').classList.toggle('active',!!googleSession);
 $('tip').hidden=ground||!!external;
 $('player').classList.toggle('overhead',!ground);
 $('dir').style.transform='rotate('+pos.bearing+'deg)';
 const label=ground?'Карта':'Гулять в 3D';
 if($('walk').textContent!==label)$('walk').innerHTML=icon(ground?'layers':'walk')+label;
 clearTimeout(saveTimer);saveTimer=setTimeout(()=>put('pos',pos),320)
}
function move(){
 display();if(walking&&street)street.render();else moveAtlas()
}
function restoreStreet(){
 if(street){street.close();street=null}
 if(walking)try{street=streetCamera();street.eye(1.72)}catch(e){console.warn(e);walking=false;$('street').hidden=true;toast('Устройство не поддерживает 3D-прогулку. Обнови Android System WebView.')}
}
async function toggleWalk(){
 stop();
 const ticket=++walkingRequest;

 if(!walking){
  try{await load3D()}catch(e){toast('Не удалось запустить 3D');return}
  if(ticket!==walkingRequest||panel||external)return
 }
 walking=!walking;$('street').hidden=!walking;restoreStreet();put('resumeWalk',walking);
 if(flat&&!walking)pos.bearing=0;
 move();
 if(walking&&!get('walkIntro16',false)){
  toast('Коснись земли или веди джойстик. Свайпом осмотрись вокруг.');put('walkIntro16',true)
 }
}
function jump(p,backward=false){
 if(!isFinite(p.lat)||!isFinite(p.lon)||Math.abs(p.lat)>85.05||Math.abs(p.lon)>180)return toast('Допустимая широта от −85,05 до 85,05°, долгота от −180 до 180°');
 ++walkingRequest;
 if(!backward&&dist(pos,p)>1)undo.unshift({...pos});
 undo=undo.slice(0,20);put('undo',undo);stop();closeSheet();if(external)leave();
 Object.assign(pos,{lat:p.lat,lon:p.lon,name:p.name||'Моя точка',bearing:flat&&!walking?0:(p.bearing||0),zoom:p.zoom||15.75,pitch:p.pitch||59,anchor:{lat:p.lat,lon:p.lon}});
 if(googleSession)googleSession.recenter();else if(walking)restoreStreet();move();put('pos',pos)
}
function present(title,kind,html){
 clearTimeout(timer);$('toast').hidden=true;
 ++walkingRequest;
 stop();panel=kind;$('title').textContent=title;$('content').innerHTML=html;$('content').scrollTop=0;
 $('sheet').hidden=$('shade').hidden=false;$('sheet').classList.toggle('chat',kind==='chat');
 if(external)call('hideSite')
}
function closeSheet(){rememberDraft();liveQuery++;panel='';$('sheet').hidden=$('shade').hidden=true;$('content').innerHTML='';if(external)resizeSite()}
function back(){if(panel)closeSheet();else if(external)leave();else if(walking)toggleWalk();else call('exit')}
window.back=back;window.stopWinter=stop;$('shade').onclick=closeSheet;
function item(action,label,note='',ic='pin',color='',right='next'){
 return '<button class="item" data-a="'+action+'"><div class="tile '+color+'">'+icon(ic)+'</div><div class="words"><b>'+esc(label)+'</b><small>'+esc(note)+'</small></div>'+icon(right)+'</button>'
}
let results=[],tab=0;
function list(arr){
 results=arr;$('results').innerHTML=arr.length?arr.map((p,i)=>item('go:'+i,p.name,p.note||coords(p),tab===1?'star':tab===2?'clock':'city',['mint','orange','blue','pink'][i%4],'link')).join(''):'<p>'+(tab===1?'Нажми звезду рядом с названием места, чтобы сохранить точку.':tab===2?'Здесь появятся предыдущие точки.':'Нажми поиск, чтобы найти адрес в интернете.')+'</p>'
}
async function local(q){
 const token=++liveQuery;
 if(tab===3){
  $('results').innerHTML='<p>Ищу объекты на карте…</p>';
  const items=await nearby({...pos});
  if(liveQuery===token){
   list(items.filter(p=>p.name.toLowerCase().includes(q.trim().toLowerCase())));
   if(!items.length)$('results').innerHTML='<p>Рядом нет подписанных объектов или тайл недоступен. Попробуй другую точку.</p>'
  }
  return
 }
 q=q.trim().toLowerCase();const pool=tab===1?favs:tab===2?undo:destinations;
 let arr=pool.filter(p=>[p.name,p.note,p.keywords].join(' ').toLowerCase().includes(q));
 if($('vcard'))$('vcard').hidden=!!q;
 if(tab===0&&q){
  const words=q.replace(/[,.-]/g,' ').replace(/ё/g,'е').split(/\s+/).filter(w=>w&&!['вичуга','вичуге','vichuga','ул','улица','г'].includes(w));
  if(/^(вичуг[ае]?|vichuga)$/.test(q))arr.unshift({...vichugaStart,note:'Ивановская область · в APK',freeWalk:true});
  if(words.length&&words.join('').length>1){
   const choices=vichugaIndex.filter(([name])=>words.every(w=>name.toLowerCase().replace(/ё/g,'е').includes(w))).slice(0,20);
   for(const [name,lat,lon,isPoi] of choices)arr.push({name,lat,lon,note:'Вичуга · '+(isPoi?'место':'улица')+' · в APK',freeWalk:true})
  }
 }
 const m=q.match(/^([+-]?\d+(?:\.\d+)?)\s*[,;\s]\s*([+-]?\d+(?:\.\d+)?)$/);
 if(m)arr.unshift({lat:+m[1],lon:+m[2],name:'По координатам'});list(arr)
}
function vichuga(){
 present('Вичуга','vichuga','<p>Ивановская область · бесплатная 3D-прогулка. Улицы, здания и рельеф доступны без интернета.</p>'+
 item('wallTrips','Настоящие фасады','Дворец культуры и два музея','layers','blue')+
 item('vwalk:0','Красная церковь','Тезино · модель храма и колокольни','city','mint')+
 item('vwalk:1','Вокзал','Центральная улица','pin','blue')+
 item('vwalk:2','Площадь Коновалова','В центре города','pin','orange')+
 item('vwalk:3','Музейный квартал','Краеведческий и художественный музеи','walk','mint')+
 item('vfind','Найти улицу','Поиск по карте Вичуги без интернета','search','blue')+
 '<small>Геометрия основана на данных OpenStreetMap. Детали фасадов и форма крыш воссозданы приблизительно.</small>')
}
const vstarts=[vichugaStart,
 {lat:57.219896,lon:41.924051,bearing:4,name:'Вичуга · вокзал'},
 {lat:57.21332,lon:41.93885,bearing:282,name:'Вичуга · площадь Коновалова'},
 {lat:57.21201,lon:41.92828,bearing:28,name:'Вичуга · музеи'}];
function places(n=0){
 tab=n;present('Куда отправимся?','places','<form id="searchform" class="row"><input id="query" type="search" placeholder="Город, адрес или 55.75, 37.62" maxlength="160" autocomplete="off"><button type="submit" class="action" aria-label="Искать">'+icon('search')+'</button></form><div class="googleSearch"><button data-a="googleSearch">Искать в Google Maps '+icon('next')+'</button></div><div class="tabs">'+['Мир' ,'Избранное','История','Рядом'].map((x,i)=>'<button data-a="tab:'+i+'" class="'+(tab===i?'chosen':'')+'">'+x+'</button>').join('')+'</div><div id="results"></div><small>Поиск по адресу через Photon · © OpenStreetMap</small>');
 if(tab===0)$('results').insertAdjacentHTML('beforebegin','<button id="vcard" data-a="vichuga"><span>'+icon('city')+'</span><b>Вичуга<small>Офлайн · город в 3D</small></b>'+icon('next')+'</button>');
 local('');$('query').oninput=e=>local(e.target.value);
 $('searchform').onsubmit=async e=>{
  e.preventDefault();let q=$('query').value.trim();if(!q)return;
  if(results.length&&(/^[+\-\d.\s,;]+$/.test(q)||results[0].name.toLowerCase()===q.toLowerCase()))return actions.go(0);
  const token=++liveQuery;$('query').blur();$('results').innerHTML='<p>Ищу на карте…</p>';
  try{
   let r=await fetch('https://photon.komoot.io/api/?q='+encodeURIComponent(q)+'&limit=8',{signal:deadline(10500)});
   if(!r.ok)throw Error();let j=await r.json();if(token!==liveQuery)return;
   let arr=j.features.map(f=>{let p=f.properties;return {name:p.name||p.street||q,note:[p.housenumber,p.city,p.country].filter(Boolean).join(' · '),lat:f.geometry.coordinates[1],lon:f.geometry.coordinates[0]}});
   if(arr.length)list(arr);else $('results').innerHTML='<p>Такое место не найдено. Попробуй другое название или координаты.</p>'
  }catch(e){if(token===liveQuery){local(q);toast('Поиск по адресу недоступен. Можно ввести координаты.')}}
 }
}
function deadline(ms){if(!window.AbortController)return undefined;let a=new AbortController();setTimeout(()=>a.abort(),ms);return a.signal}
let target;
function point(lat,lon){
 if(walking||panel||external)return;
 if(!isFinite(lat)||Math.abs(lat)>85.05)return toast('Выбери точку ближе к экватору');
 const close=destinations.find(p=>dist(p,{lat,lon})<10000);
 target={lat,lon,name:close?close.name:'Точка на карте',bearing:pos.bearing,zoom:Math.max(pos.zoom,16),pitch:pos.pitch};
 present(target.name,'point','<p>'+coords(target)+' · '+(dist(pos,target)/1000).toFixed(2)+' км от центра</p>'+
  item('land','Идти отсюда','3D от первого лица · без ключа','walk','mint')+
  item('geoHere','Google 3D','Свободная ходьба · нужен ключ','city','blue')+
  item('googleHere','Google Street View','В этой точке','pin','blue')+
  item('yandexHere','Панорамы Яндекса','В этой точке','pin','orange')+
  item('jump','Телепортироваться','Перенести центр карты сюда','send')+
  item('pinpoint','В избранное','Сохранить с названием','star','orange'))
}
function save(p){
 target={...p};present('Сохранить место','pin','<p>'+coords(p)+'</p><form class="row" id="pinform"><input maxlength="55" id="pinname" value="'+esc(p.name)+'" required><button class="action">Сохранить</button></form>');
 $('pinform').onsubmit=e=>{e.preventDefault();const name=$('pinname').value.trim();if(!name)return;favs.unshift({...target,name});put('favs',favs);display();closeSheet();toast('Место сохранено')}
}
const providers={google:'Google Карты',pano:'Google Street View',yandex:'Яндекс Карты',street:'Панорамы Яндекса'};
function maps(){
 present('Карты и вид','maps','<div class="cards">'+themes.map((t,i)=>'<button data-a="theme:'+i+'" class="'+(i===styleID?'chosen':'')+'" style="--land:'+t.land+';--sky:'+t.water+'">'+t.name+'</button>').join('')+'</div>'+
 item('vichuga','Вичуга · без интернета','Город и рельеф в APK','city','mint')+
 item('free','Свободная прогулка','Бесплатно · рельеф и здания без ключа','walk','mint',walking&&!googleSession?'check':'next')+
 item('googleHub','Google Maps','Фотореалистичная 3D-съёмка, спутник, улицы','city','blue',googleSession?'check':'next')+
 item('photos','Улицы с фотосъёмкой','Париж, Токио и другие города','city','blue')+
 item('texture','Фотопроекция Panoramax',photoEnabled?'Включена · касание отключит загрузку':'Выключена · коснись, чтобы включить','layers','orange',photoEnabled?'check':'next')+
 item('mainmap','Карта мира','Вид сверху · OpenFreeMap','layers','mint',external||walking?'next':'check')+
 '<div class="subtitle">Открыть в этой точке</div>'+Object.entries(providers).map(([k,v],i)=>item('site:'+k,v,['Карта и спутник','Панорамы улиц','Карта и спутник','Панорамы улиц'][i],i%2?'walk':'pin',i<2?'blue':'orange',external===k?'check':'next')).join('')+
 '<small>Сайты карт получают выбранные координаты. Панорамы и 3D зависят от покрытия. Если сайт недоступен, нажми ↗.</small><button class="links" data-a="about">Данные и лицензии</button>')
}
function resizeSite(){
 if(!external||panel)return;
 const r=$('webport').getBoundingClientRect();call('siteRect',{left:r.left/innerWidth,top:r.top/innerHeight,w:r.width/innerWidth,h:r.height/innerHeight})
}
function site(k,query){
 closeSheet();if(!bridge)return toast('Просмотр внешних карт доступен в APK');
 if(walking)toggleWalk();
 providerQuery=query||'';external=k;display();$('providerName').textContent=providers[k]||'Google Maps';$('provider').hidden=false;$('player').hidden=$('credits').hidden=true;
 call('site',{type:k,query,lat:pos.lat,lon:pos.lon,bearing:pos.bearing});resizeSite()
}
function syncMapCenter(d){
 if(dist(pos,d)<1)return;
 pos.lat=d.lat;pos.lon=d.lon;display();
}
function leave(){providerQuery='';external='';call('leave');$('provider').hidden=true;$('player').hidden=$('credits').hidden=false;move()}
window.addEventListener('resize',resizeSite);
function about(){present('WinterExplore','about','<p>Выбери точку на карте и нажми «Идти отсюда». Веди джойстик или коснись земли. Свайпом меняй направление взгляда, кнопкой ×1 меняй скорость.</p><p>Дома и дороги построены по карте. Вблизи камеры съёмки панорама проецируется на приближённую геометрию, вдали видна модель с типовыми фасадами. Возможны искажения. В «Картах» фотопроекцию можно выключить.</p><p>Виртуальные координаты используются для загрузки участков карты и фотографий. Объекты проходимы, рельеф приближённый (Mapzen Terrain Tiles, AWS). При недоступности высот остаётся плоская карта. Это не навигатор. Материалы и небо © Poly Haven · CC0.</p><p>© OpenStreetMap contributors · ODbL 1.0. Векторные данные OpenFreeMap и схема OpenMapTiles. Поиск Photon от komoot. Музыка Wintr Wave.</p>'+item('osm','OpenStreetMap','Авторы данных и лицензия','external')+item('info','Компоненты','Лицензии открытого ПО','folder'))}
const actions={
 close:closeSheet,places:()=>places(),tab:i=>places(+i),go:i=>results[i].freeWalk?walkHere(results[i]):jump(results[i]),vichuga,
 vwalk:i=>walkHere(vstarts[i]),vfind:()=>{places();$('query').value='Вичуга ';local('Вичуга ');$('query').focus()},jump:()=>jump(target),land:()=>{jump(target);toggleWalk()},pinpoint:()=>save(target),undo:()=>{if(undo.length)jump(undo.shift(),true)},
 save:()=>{let i=favorite();if(i<0)save(pos);else{favs.splice(i,1);put('favs',favs);display();toast('Убрано из избранного')}},
 view:()=>{view=view==='3D'?'2D':'3D';if(view==='3D')pos.pitch=59;put('view',view);renderStyle();display()},theme:i=>{styleID=+i;put('theme',styleID);closeSheet();if(external)leave();if(googleSession)toggleWalk();else if(walking)restoreStreet();renderStyle()},
 speed:()=>{speed=(speed+1)%4;$('speed').textContent='×'+[1,4,20,100][speed]},walk:()=>toggleWalk(),googleHere:()=>{jump(target);site('pano')},yandexHere:()=>{jump(target);site('street')},cancelGoal:()=>stop(),north:()=>{pos.bearing=0;move()},
 in:()=>{pos.zoom=Math.min(20,pos.zoom+1);move()},out:()=>{pos.zoom=Math.max(1.2,pos.zoom-1);move()},maps,site,leave,mainmap:()=>{closeSheet();if(walking)toggleWalk();leave()},take:()=>call('take'),launch:()=>call('launch'),about,osm:()=>call('osm'),info:()=>call('info')
};
document.addEventListener('click',e=>{const b=e.target.closest('button[data-a]');if(!b)return;const [k,v]=b.dataset.a.split(':');if(Object.prototype.hasOwnProperty.call(actions,k))actions[k](v)});
$('star').innerHTML=icon('star');display();initAtlas();put('visited',true);
