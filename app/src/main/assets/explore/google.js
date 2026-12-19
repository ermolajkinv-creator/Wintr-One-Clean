'use strict';
// URLs and Street View remain independent of billable Google Map Tiles.
function googleHub(){
 const saved=get('myPlace',null);
 present('Google Maps','google',
  '<p>'+esc(pos.name)+' · '+coords(pos)+'</p>'+
  (googleSession?item('mainmap','Завершить сеанс 3D','Вернуться к карте и забыть ключ','back','mint'):
   item('photoreal','Прогулка в Google 3D','Объёмная съёмка · нужен ключ Map Tiles API','walk','mint'))+
  (!googleSession?item('free','Начать прогулку без ключа','По карте OpenStreetMap · модели домов','walk','mint'):'')+
  item('mapsPano','Street View','Посмотреть фасады в Google Maps на телефоне','external','blue')+
  item('site:satellite','Спутник','Увидеть квартал сверху','layers','blue')+
  item('findHome','Найти адрес','Введи город, улицу и номер дома','search','orange')+
  (saved?item('myPlace',saved.name,'Мой город · '+coords(saved),'city','mint'):'')+
  item('saveHome',saved?'Изменить точку «Мой город»':'Запомнить как «Мой город»','Сохранить текущую точку на устройстве','star','orange')+
  '<p>Google получает выбранную точку при открытии карты. Съёмка улиц и объёмная съёмка доступны в разных местах.</p>')
}
function geoPrompt(){
 if(googleSession)return closeSheet();
 present('Прогулка в Google 3D','photoreal',
  '<form id="geoForm" autocomplete="off">'+
  '<p>'+esc(pos.name)+' · '+coords(pos)+'</p>'+
  '<p>Джойстик двигает камеру плавно. Детали домов зависят от покрытия и даты съёмки Google. Лучше выбрать точку на улице.</p>'+
  '<p class="geoWarn">Нужен свой ключ Google Map Tiles API с биллингом. Возможны списания. Ограничь ключ этим API и настрой квоты.</p>'+
  '<input type="password" id="tileKey" aria-label="Ключ Map Tiles API" placeholder="Ключ Map Tiles API" autocomplete="off" autocapitalize="off" spellcheck="false" maxlength="128" required>'+
  '<button class="connect" type="submit">Подключить Google 3D</button>'+
  '<small>Ключ используется для запросов к Google до выхода из режима. На диск его не сохраняем.</small>'+
  '<button type="button" class="links" data-a="tilesHelp">Как получить ключ</button></form>'+
  item('mapsPano','Фасады в Street View','Без ключа · панорамы','pin','blue')+
  item('free','Гулять без ключа','Модели OpenStreetMap · приближённые фасады','walk','mint'));
 $('geoForm').onsubmit=e=>{
  e.preventDefault();
  const field=$('tileKey'),key=field.value.trim();
  if(!/^[A-Za-z0-9_-]{20,128}$/.test(key))return toast('Проверь формат ключа Map Tiles API');
  field.value='';startGeo(key)
 }
}
Object.assign(actions,{
 googleHub,photoreal:geoPrompt,tilesHelp:()=>call('tilesHelp'),
 googleSearch:()=>{
  const q=$('query').value.trim();
  if(!q){$('query').focus();return toast('Введи город или адрес')}
  site('search',q)
 },
 findHome:()=>{places();$('query').focus()},
 geoHere:()=>{jump(target);geoPrompt()},
 mapsPano:()=>{if(!bridge)return toast('Google Maps доступен в APK');
  closeSheet();call('mapsApp',{type:'pano',lat:pos.lat,lon:pos.lon,bearing:pos.bearing})},
 saveHome:()=>{put('myPlace',{name:pos.name,lat:pos.lat,lon:pos.lon,bearing:pos.bearing});closeSheet();toast('Точка «Мой город» сохранена')},
 myPlace:()=>jump(get('myPlace',pos)),altitude:()=>{if(googleSession)googleSession.raise()}
});
let enginePromise;
function loadCesium(){
 if(!enginePromise)enginePromise=new Promise((resolve,reject)=>{
  window.CESIUM_BASE_URL=new URL('vendor/cesium/',location.href).href;
  const s=document.createElement('script');
  s.src=window.CESIUM_BASE_URL+'Cesium.js';
  s.onload=()=>window.Cesium?resolve(window.Cesium):reject();
  s.onerror=reject;document.head.appendChild(s)
 }).catch(e=>{enginePromise=null;throw e});
 return enginePromise
}
function geoProblem(reason){
 if(googleSession)toggleWalk();
 present('Google 3D недоступен','geoProblem','<p>'+esc(reason)+'</p>'+
  item('mapsPano','Открыть Street View','Проверить съёмку этой улицы','external','blue')+
  item('free','Гулять без ключа','Приближённые модели по карте','walk','mint')+
  item('photoreal','Повторить подключение','Ввести ключ заново','city','orange'))
}
async function startGeo(key){
 closeSheet();if(external)leave();if(walking)toggleWalk();
 const ticket=++walkingRequest;
 const cancelled=()=>ticket!==walkingRequest||panel||external||walking;
 toast('Запускаю 3D…');
 let C;
 try{C=await loadCesium()}catch(e){if(!cancelled())geoProblem('Для 3D нужен современный Android System WebView.');return}
 if(cancelled())return;
 const host=$('geoScene');
 host.hidden=$('geoCredits').hidden=false;
 let widget;
 try{
  widget=new C.CesiumWidget(host,{globe:false,baseLayer:false,skyBox:false,
   skyAtmosphere:false,sun:false,moon:false,scene3DOnly:true,msaaSamples:1,
   showRenderLoopErrors:false,creditContainer:$('geoSources'),requestRenderMode:true,
   maximumRenderTimeChange:Infinity,useBrowserRecommendedResolution:true});
  if(!widget.scene.sampleHeightSupported)throw new Error('Depth unavailable');
  street=googleSession=googleCamera(C,widget);
 }catch(e){
  if(widget&&!widget.isDestroyed())widget.destroy();
  host.textContent=$('geoSources').textContent='';host.hidden=$('geoCredits').hidden=true;
  geoProblem('Для этой сцены нужен WebGL 2 с буфером глубины. Обнови Android System WebView.');return
 }
 const session=googleSession;
 stop();walking=true;document.body.classList.add('geo');
 put('resumeWalk',false);display();session.recenter();
 const timeout=setTimeout(()=>{if(session===googleSession)geoProblem('Сервер Google не ответил. Проверь подключение.')},25000);
 try{
  const tiles=await C.Cesium3DTileset.fromUrl('https://tile.googleapis.com/v1/3dtiles/root.json?key='+encodeURIComponent(key),{
   showCreditsOnScreen:true,maximumScreenSpaceError:7,cacheBytes:72*1024*1024,
   maximumCacheOverflowBytes:32*1024*1024,enableCollision:false});
  if(session!==googleSession){tiles.destroy();return}
  session.attach(tiles)
 }catch(e){
  if(session===googleSession)geoProblem('Не удалось открыть карту. Проверь сеть, ключ, квоту и доступ к Photorealistic 3D Tiles.')
 }finally{clearTimeout(timeout)}
}

// Keep one tileset for the whole walk and for teleports. Only use the rendered
// surface to position the camera. Never export heights or imagery.
function googleCamera(C,widget){
 const scene=widget.scene,host=$('geoScene'),control=scene.screenSpaceCameraController;
 control.enableInputs=false;control.enableCollisionDetection=false;
 scene.backgroundColor=C.Color.fromCssColorString('#9ec3df');
 scene.camera.frustum.near=.12;
 const heights=[1.72,6,25,90,350];
 let level=0,tilt=-9,ground=0,alt=8200,phase=0,drag=null,dead=false,tileset=null;
 let sampleAfter=0,sampleAgain=0,settle=0,failure=0,waiting=0,frame=0,last=0;
 const credits=$('geoCredits');
 const layout=()=>document.body.style.setProperty('--creditHeight',credits.offsetHeight+'px');
 const observer=window.ResizeObserver?new ResizeObserver(layout):null;
 if(observer)observer.observe(credits);
 layout();
 function fail(){
  if(!dead&&!failure)failure=setTimeout(()=>{
   if(!dead)geoProblem('Нет доступной 3D-поверхности. Проверь покрытие Google, соединение и квоту.')
  },0)
 }
 function render(){
  if(dead)return;
  scene.camera.setView({
   destination:C.Cartesian3.fromDegrees(pos.lon,pos.lat,alt),
   orientation:{heading:pos.bearing*rad,pitch:(phase===3?tilt:-89.98)*rad,roll:0}
  });
  scene.requestRender()
 }
 function smooth(t){
  frame=0;if(dead||phase!==3)return;
  const dt=clamp(t-last,8,90);last=t;
  const desired=ground+heights[level];
  alt+=(desired-alt)*(1-Math.exp(-dt/155));
  if(Math.abs(desired-alt)<.02)alt=desired;
  else frame=requestAnimationFrame(smooth);
  render()
 }
 function follow(){
  if(!frame&&Math.abs(ground+heights[level]-alt)>.02){
   last=performance.now();frame=requestAnimationFrame(smooth)
  }
 }
 function triggerSample(){
  if(dead)return;
  sampleAfter=0;scene.requestRender()
 }
 function retry(ms){
  clearTimeout(sampleAgain);sampleAgain=setTimeout(triggerSample,ms)
 }
 function probe(){
  if(dead||!tileset||performance.now()<sampleAfter)return;
  const t=performance.now();
  sampleAfter=t+(phase===3?210:180);
  let h;
  try{
   h=scene.sampleHeight(C.Cartographic.fromDegrees(pos.lon,pos.lat));
   if(!Number.isFinite(h)&&phase!==3&&scene.pickPositionSupported){
    const p=scene.pickPosition(new C.Cartesian2(host.clientWidth/2,host.clientHeight/2));
    if(p)h=C.Cartographic.fromCartesian(p).height
   }
  }catch(e){if(phase!==3)retry(350);return}
  if(!Number.isFinite(h)||h< -1000||h>9000){if(phase!==3)retry(350);return}
  if(phase===3){
   // Ignore a roof while walking right beside a facade.
   if(h-ground<Math.max(3,heights[level]*.5)){ground=h;follow()}
   return
  }
  ground=h;
  if(phase<2){
   phase++;alt=ground+(phase===1?310:36);settle=t+500;
   render();retry(550);return
  }
  if(t<settle||(!tileset.tilesLoaded&&t-settle<1700)){retry(300);return}
  clearTimeout(waiting);phase=3;alt=ground+heights[level];render();
  toast('Веди джойстик, осматривайся свайпом. Для вида сверху нажми высоту.')
 }
 function recenter(){
  clearTimeout(sampleAgain);clearTimeout(waiting);cancelAnimationFrame(frame);frame=0;
  phase=0;sampleAfter=0;level=0;alt=8200;tilt=-9;drag=null;
  $('altitude').textContent='1,7 м';render();
  if(tileset)waiting=setTimeout(fail,28000);
  toast('Загружаю объёмную карту Google…')
 }
 function attach(tiles){
  tileset=scene.primitives.add(tiles);
  tiles.allTilesLoaded.addEventListener(()=>{if(!dead&&phase!==3)retry(200)});
  waiting=setTimeout(fail,28000);triggerSample()
 }
 // The tile event itself fires during draw. Defer the next depth read.
 scene.postRender.addEventListener(probe);
 scene.renderError.addEventListener(fail);
 host.onpointerdown=e=>{
  if(drag||phase!==3)return;
  host.setPointerCapture(e.pointerId);
  drag={id:e.pointerId,x:e.clientX,y:e.clientY,bearing:pos.bearing,pitch:tilt,travel:0}
 };
 host.onpointermove=e=>{
  if(!drag||e.pointerId!==drag.id)return;
  const dx=e.clientX-drag.x,dy=e.clientY-drag.y;
  drag.travel=Math.max(drag.travel,Math.hypot(dx,dy));
  if(drag.travel<5)return;
  pos.bearing=(drag.bearing+dx*.23+360)%360;
  tilt=clamp(drag.pitch-dy*.2,-89,79);move()
 };
 host.onpointerup=e=>{
  if(!drag||e.pointerId!==drag.id)return;
  const tap=drag.travel<5;drag=null;
  if(!tap)return;
  const rect=host.getBoundingClientRect();
  const ray=scene.camera.getPickRay(new C.Cartesian2(e.clientX-rect.left,e.clientY-rect.top));
  if(!ray)return;
  const inv=C.Matrix4.inverseTransformation(C.Transforms.eastNorthUpToFixedFrame(scene.camera.positionWC),new C.Matrix4());
  const v=C.Matrix4.multiplyByPointAsVector(inv,ray.direction,new C.Cartesian3());
  if(v.z>=-.015)return toast('Коснись земли, чтобы идти');
  const scale=Math.min(100,-heights[level]/v.z);
  march(v.x*scale,v.y*scale)
 };
 host.onpointercancel=host.onlostpointercapture=e=>{if(drag&&drag.id===e.pointerId)drag=null};
 return {render,attach,recenter,mark(){},capture(){return null},
  raise(){
   if(phase!==3)return toast('Загружаю поверхность…');
   level=(level+1)%heights.length;tilt=level?(-25-level*12):-9;
   $('altitude').textContent=(level?heights[level]:'1,7')+' м';follow();render()
  },
  close(){
   dead=true;clearTimeout(waiting);clearTimeout(failure);clearTimeout(sampleAgain);
   cancelAnimationFrame(frame);if(observer)observer.disconnect();
   host.onpointerdown=host.onpointermove=host.onpointerup=host.onpointercancel=host.onlostpointercapture=null;
   scene.postRender.removeEventListener(probe);scene.renderError.removeEventListener(fail);
   widget.destroy();host.textContent=$('geoSources').textContent='';
   host.hidden=credits.hidden=true;document.body.classList.remove('geo');googleSession=null
  }
 }
}
