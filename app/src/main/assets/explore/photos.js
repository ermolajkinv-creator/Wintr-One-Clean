'use strict';
// The geographic heading is the ray through the centre of an equirectangular frame.
const globe=$('sphere');
const demoPoint={lat:48.86042,lon:2.294083333,bearing:172,name:'Париж'};
const photoHosts=['panoramax.osm.tw','nl.panoramax.xyz','images.panoramax.osm.be','panoramax.openstreetmap.es','panoramax.ign.fr','panoramax.openstreetmap.fr','panoramax-storage-public-fast.s3.gra.perf.cloud.ovh.net'];
const catalogue='https://api.panoramax.xyz/api/';
const photoCities=[
 {
  "name": "Токио",
  "id": "9cb667de-032e-4e11-be6e-47e78d66538c",
  "collection": "ae6feabd-19ae-498b-9a01-5cddb18ab69a",
  "lat": 35.66791556,
  "lon": 139.69161667,
  "bearing": 234
 },
 {
  "name": "Амстердам",
  "id": "8507deb2-050f-4261-9b4a-eca7d0e199c2",
  "collection": "06c75d2c-6b51-4cdd-bb67-05dcbb5a128d",
  "lat": 52.37011,
  "lon": 4.889809,
  "bearing": 0
 },
 {
  "name": "Мадрид",
  "id": "93325738-6d39-4d9d-b121-299290b8a4cc",
  "collection": "e3e45224-8f40-4e57-950c-cd1a4264b237",
  "lat": 40.4195341,
  "lon": -3.7112773,
  "bearing": 242
 },
 {
  "name": "Брюссель",
  "id": "233f5f69-bddb-43a7-9e09-80d4105d27cd",
  "collection": "4303bbcc-ced8-4e4f-87a3-e51cd2df2eea",
  "lat": 50.8464843,
  "lon": 4.3527615,
  "bearing": 230
 },
 {
  "name": "Ницца",
  "id": "d4c16b16-25d7-4cfa-8510-6339b330e37a",
  "collection": "5ed81c06-25f0-4f0a-b676-0af74388281f",
  "lat": 43.69567776,
  "lon": 7.27000415,
  "bearing": 82
 },
 {
  "name": "Лион",
  "id": "4f9db967-814d-40ea-a550-f823a63171d4",
  "collection": "b365587c-61cb-4745-ad5f-690cdb516fe6",
  "lat": 45.75762,
  "lon": 4.83187,
  "bearing": 112
 },
 {
  "name": "Страсбург",
  "id": "62f8483b-6b97-4c36-9e7f-a4b53baf90c5",
  "collection": "d681f0fa-cfcd-4ac1-add1-d0703bd3046c",
  "lat": 48.583249,
  "lon": 7.749879,
  "bearing": 49
 },
 {
  "name": "Марсель",
  "id": "22b0ae2d-be16-4a05-8495-4cca01bc1bd7",
  "collection": "8b16db5a-9e4f-4d00-8201-af23b7b85bb4",
  "lat": 43.295152,
  "lon": 5.374114,
  "bearing": 141
 }
];
let parisFrames=null,photoEnabled=get('photoSkin',true);
function photoOptions(message=''){
 present('Улицы с фотосъёмкой','photos',
 (message?'<p>'+esc(message)+'</p>':'')+
 item('wallTrips','Фасады Вичуги','Дворец культуры и музеи · офлайн','city','mint')+
 (street&&!googleSession?item('selectWall','Свой фасад','Наведи центр экрана на стену до открытия меню','layers','blue'):'')+
 item('nearest','Идти отсюда','Свободно · фото появится при наличии съёмки','pin','mint')+
 item('site:pano','Google Street View','В выбранной точке · сайт Google','walk','blue')+
 item('site:street','Панорамы Яндекса','В выбранной точке · сайт Яндекса','walk','orange')+
 '<div class="subtitle">Улицы с панорамами</div>'+
 item('paris','Париж · у Сены','10 панорам без интернета','city','mint')+
 photoCities.map((v,i)=>item('photoCity:'+i,v.name,'Съёмка 360° · онлайн','city',i%2?'orange':'blue')).join('')+
 '<small>Онлайн-сервисы получают координаты виртуальной точки. У каждого своя зона покрытия.</small>'+
 item('free','Гулять в 3D','В выбранном месте','layers'))
}
async function jsonWithTimeout(url){
 const abort=window.AbortController?new AbortController():null;
 let timeout;
 try{
  const r=await Promise.race([fetch(url,{signal:abort?abort.signal:undefined,credentials:'omit'}),
   new Promise((_,no)=>{timeout=setTimeout(()=>{if(abort)abort.abort();no(Error('Время ожидания истекло'))},11000)})]);
  if(!r.ok)throw Error('Карта временно недоступна');
  return await r.json()
 }finally{clearTimeout(timeout)}
}
function decodePhoto(f){
 const p=f.properties||{},angle=p['pers:interior_orientation']||{},coords=(f.geometry||{}).coordinates;
 if(!f.assets||!coords||!Number.isFinite(coords[0])||!Number.isFinite(coords[1])||Number(angle.field_of_view)!==360||Math.abs(coords[0])>180||Math.abs(coords[1])>85.05)return null;
 if(![f.collection,f.id].every(x=>/^[a-f0-9-]{36}$/.test(x)))return null;
 const images=[];
 for(const a of [f.assets.hd,f.assets.sd]){
  if(!a)continue;
  try{
   const u=new URL(a.href);
   if(u.protocol==='https:'&&photoHosts.includes(u.hostname))images.push(u.href)
  }catch(_){}
 }
 if(!images.length)return null;
 const links={};
 for(const rel of ['prev','next']){
  const ref=(f.links||[]).find(l=>l.rel===rel);
  if(!ref)continue;
  const id=ref.href.split('/').pop();
  if(/^[a-f0-9-]{36}$/.test(id))links[rel]=id
 }
 return {id:f.id,collection:f.collection,lon:+coords[0],lat:+coords[1],heading:+p['view:azimuth']||0,roll:+p["pers:roll"]||0,pitch:+p["pers:pitch"]||0,
  date:String(p.datetime||'').slice(0,10),author:p['geovisio:producer']||'Panoramax',license:p.license||'',src:images[0],sd:images[1],links}
}
function fetchFrame(url){
 return new Promise((ok,fail)=>{
  const image=new Image();
  image.crossOrigin='anonymous';
  const timer=setTimeout(()=>{image.src='';fail(Error('Нет ответа от сервиса снимков'))},14000);
  image.onload=()=>{clearTimeout(timer);if(Math.abs(image.width/image.height-2)<.03)ok(image);else fail(Error('Снимок без полного обзора'))};
  image.onerror=()=>{clearTimeout(timer);fail(Error('Не удалось загрузить фото'))};image.src=url
 })
}
async function loadFrame(f){
 try{return await fetchFrame(f.src)}catch(e){if(f.sd)return fetchFrame(f.sd);throw e}
}
async function walkHere(place,enable=false){
 if(googleSession)toggleWalk();
 if(enable){photoEnabled=true;put('photoSkin',true)}
 closeSheet();if(external)leave();
 if(place){jump(place);if(flat&&!walking)pos.bearing=place.bearing||0}
 if(!walking)await toggleWalk();
 else if(enable&&!place)restoreStreet()
}
function captureInfo(){
 const f=street&&(street.capture()||street.wallCredit());
 if(!f)return;
 present('Фотопроекция','credits','<p>© '+esc(f.author)+' · '+esc(f.date)+'<br>Panoramax · '+esc(f.license)+'</p><p>'+coords(f)+' · точка съёмки. Фотография спроецирована на трёхмерную сцену. Глубина приближённая.</p>'+
  item('source','Открыть источник','Panoramax','external')+(f.license==='CC-BY-SA-4.0'?item('license','CC BY-SA 4.0','Условия использования','external'):''))
 actions.source=()=>call('credit',{id:f.id})
}
Object.assign(actions,{
 photoCity:i=>walkHere(photoCities[+i],true),photos:()=>photoOptions(),nearest:()=>walkHere(null,true),
 paris:()=>walkHere(demoPoint,true),free:()=>walkHere(),
 texture:()=>{if(googleSession)toggleWalk();photoEnabled=!photoEnabled;put('photoSkin',photoEnabled);closeSheet();if(walking)restoreStreet()},
 copyright:captureInfo,license:()=>call('license')
});
window.addEventListener('load',()=>{
 if(!panel&&!external&&!walking&&(firstVisit||!get('walk16',false)||get('resumeWalk',false)))toggleWalk();
 put('walk16',true)
});
