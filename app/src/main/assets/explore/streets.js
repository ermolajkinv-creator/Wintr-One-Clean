'use strict';
// Join by full road name, not by an index into a particular tile export.
function cityWords(text){
 return text.toLowerCase().replace(/ё/g,'е').replace(/(\d+)\s*-?\s*(я|й|го|ая|ый)(?=$|[^а-я])/g,'$1 ')
  .split(/[^а-яa-z0-9]+/).filter(w=>w&&!['вичуга','вичуге','vichuga','г','ивановская','область'].includes(w))
  .map(w=>w==='ул'?'улица':w==='пер'?'переулок':w)
}
const cityNames=(()=>{
 const roads=new Map(),catalog=[];
 function add(code,name,lat,lon,source,other='',street=true){
  const key=cityWords(name).filter(w=>w!=='улица'&&w!=='переулок').join(' ')||name;
  const letter=/^\d/.test(key)?'0–9':key[0].toUpperCase();
  const labels=[name,other].filter(Boolean).map(cityWords);
  const local=Number.isFinite(lat)&&Number.isFinite(lon);
  const note=source||(local?'Прогулка в 3D':'Поиск на карте');
  catalog.push({code,name,other,lat,lon,letter,key,labels,local,street,note})
 }
 for(const [name,lat,lon,poi] of vichugaIndex){
  if(poi||!/(улица|переулок)/i.test(name))add('',name,lat,lon,poi?'Место':'На карте','',false);
  else roads.set(name,[lat,lon])
 }
 for(const [code,name,ref,lon,label] of cityDirectory){
  if(typeof ref==='string'){
   const point=roads.get(ref);
   if(point)roads.delete(ref);
   add(code,name,point?.[0],point?.[1],'',ref===name?'':ref)
  }else add(code,name,ref,lon,label)
 }
 for(const [name,[lat,lon]] of roads)add('',name,lat,lon,'');
 const order=new Intl.Collator('ru',{numeric:true});
 return catalog.sort((a,b)=>order.compare(a.key,b.key))
})();
const cityStreets=cityNames.filter(o=>o.street);
function cityMatches(q,items){
 const words=cityWords(q);
 if(!words.length)return items;
 function match(o){
  return o.labels.some(tokens=>words.every(w=>tokens.some(t=>
   /^\d+$/.test(w)||w==='улица'||w==='переулок'?t===w:t.includes(w))))
 }
 // Exact names first, so that «Новая» precedes «Большая Новая».
 const key=words.filter(w=>w!=='улица'&&w!=='переулок').join(' ');
 return items.filter(match).sort((a,b)=>Number(b.key===key)-Number(a.key===key))
}
function cityPlace(o){
 return {name:o.name,lat:o.lat,lon:o.lon,note:'Вичуга · '+o.note,freeWalk:o.local,lookup:!o.local}
}
function openCityPlace(p){
 if(p.lookup)return site('search','Ивановская область, Вичуга, '+p.name);
 if(p.freeWalk)return walkHere(p);
 return jump(p)
}
function streetBrowser(){
 ++liveQuery;
 const tabs=[['Все',cityStreets],['С точкой',cityStreets.filter(o=>o.local)],['КЛАДР',cityStreets.filter(o=>o.code)]];
 present('Улицы Вичуги','streets','<div id="streetTools">'+
  '<div class="row"><input id="streetInput" aria-label="Улица или переулок" type="search" autocomplete="off" maxlength="96" placeholder="Улица или переулок"></div>'+
  '<div id="streetTabs">'+tabs.map(([title,items],i)=>'<button data-a="streetsTab:'+i+'">'+title+' <b>'+items.length+'</b></button>').join('')+'</div>'+
  '<div id="letters"></div></div><div id="streetRows"></div>'+
  '<p>КЛАДР · г. Вичуга, Ивановская область. Дополнения из OpenStreetMap и MapData. Точки показывают участок улицы или ближайший ориентир. Поиск без точки откроет Google Maps через интернет.</p>');
 let filter=0;
 const input=$('streetInput');
 function render(){
  const rows=cityMatches(input.value,tabs[filter][1]),letters=[];
  const html=rows.map((o,i)=>{
   let head='';
   if(letters[letters.length-1]!==o.letter){
    head='<h3 id="streetGroup'+letters.length+'">'+o.letter+'</h3>';
    letters.push(o.letter)
   }
   const note=o.local?(o.other?'На карте · '+o.other:o.note):'Нет точки · искать в Google Maps';
   return head+'<button class="streetRow" data-a="streetGo:'+i+'"><span><b>'+esc(o.name)+'</b><small>'+esc(note)+'</small></span>'+
    icon(o.local?'walk':'external')+'</button>'
  }).join('');
  $('streetRows').innerHTML=html||'<p>Совпадений нет. Попробуй часть названия или выбери «Все».</p>';
  $('letters').innerHTML=letters.map((l,i)=>'<button data-a="streetLetter:'+i+'">'+l+'</button>').join('');
  $('letters').hidden=letters.length<2;
  $('letters').scrollLeft=0;
  [...$('streetTabs').children].forEach((b,i)=>b.setAttribute('aria-pressed',String(i===filter)));
  $('content').scrollTop=0;
  actions.streetGo=i=>openCityPlace(cityPlace(rows[i]));
 }
 actions.streetLetter=i=>{
  input.blur();
  $('content').scrollTop+=$('streetGroup'+i).getBoundingClientRect().top-$('streetTools').getBoundingClientRect().bottom
 };
 actions.streetsTab=i=>{filter=+i;render()};
 input.oninput=render;render()
}
