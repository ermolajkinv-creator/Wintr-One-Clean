'use strict';
const $=id=>document.getElementById(id), clamp=(n,lo,hi)=>Math.max(lo,Math.min(n,hi)), rad=Math.PI/180;
function get(k,d){try{let v=JSON.parse(localStorage.getItem('we1.'+k));return v==null?d:v}catch(e){return d}}
function put(k,v){try{localStorage.setItem('we1.'+k,JSON.stringify(v))}catch(e){}}
const firstVisit=!get('visited',false);
const pos=get('pos',{lat:48.86042,lon:2.294083333,name:'Париж',bearing:172,zoom:16,pitch:46});
let template=SNAPSHOT,atlas=null,view=get('view','3D'),styleID=get('theme',2),walking=false,street=null,flat=false,zooming=false;
const themes=[
 {name:'Полночь',land:'#1e3448',sky:'#142837',water:'#11577a',green:'#245849',street:'#526378',minor:'#374a60',edge:'#1b3043',major:'#9f8372',text:'#e6ecfa',shade:'#16283c',house:['#456282','#5f7c9f','#92b4bd','#8acfc7'],sun:'#fff5ed'},
 {name:'Рассвет',land:'#e9e1d6',sky:'#ae735a',water:'#88bfd6',green:'#b3d2ae',street:'#fff9f3',minor:'#faf3e6',edge:'#d8caba',major:'#ffbf88',text:'#2b404b',shade:'#f3ede3',house:['#d4c5bd','#e7c6ae','#efa785','#f09377'],sun:'#fff0df'},
 {name:'Лёд',land:'#dbe9f5',sky:'#4273a5',water:'#71b6dd',green:'#b0dbce',street:'#fff',minor:'#eff7fc',edge:'#bed1e1',major:'#f3cc94',text:'#214568',shade:'#eaf4ff',house:['#adbad4','#94b6d2','#739bc8','#7e91cd'],sun:'#f6faff'}];
const wrap=x=>((x+180)%360+360)%360-180;
const tx=(lon,n)=>n*(lon+180)/360,ty=(lat,n)=>n*(1-Math.asinh(Math.tan(lat*rad))/Math.PI)/2;
const unlat=(y,n)=>Math.atan(Math.sinh(Math.PI*(1-2*y/n)))/rad;
const pathOf=(z,x,y)=>'tiles/'+z+'_'+x+'_'+y+'.pbf';
function tileURL(z,x,y){const n=2**z;x=((x%n)+n)%n;let file=pathOf(z,x,y);return LOCAL_TILES.includes(file)?new URL(file,location.href).href:template.replace('{z}',z).replace('{x}',x).replace('{y}',y)}
function updateTiles(){return fetch('https://tiles.openfreemap.org/planet').then(r=>r.json()).then(j=>{
  if(/^https:\/\/tiles\.openfreemap\.org\/planet\/[a-zA-Z0-9_-]+\/\{z\}\/\{x\}\/\{y\}\.pbf$/.test(j.tiles[0]))template=j.tiles[0]
}).catch(()=>{})}
const net=updateTiles();
function makeStyle(){
 const t=themes[styleID],base=new URL('.',location.href).href, building=['coalesce',['get','render_height'],6];
 let layers=[{id:'skybase',type:'background',paint:{'background-color':t.land}}];
 function add(id,layer,type,p,extra){layers.push(Object.assign({id,source:'ofm','source-layer':layer,type,paint:p},extra||{}))}
 const scale=(...vals)=>['interpolate',['linear'],['zoom'],...vals];
 const group=(...values)=>['in',['get','class'],['literal',values]];
 add('forest','landcover','fill',{'fill-color':t.green,'fill-opacity':0.82});
 add('parks','landuse','fill',{'fill-color':t.green},{filter:group('park','cemetery','grass','garden','wood','forest','recreation_ground','village_green','golf_course')});
 add('sea','water','fill',{'fill-color':t.water});
 add('rivers','waterway','line',{'line-color':t.water,'line-width':scale(8,.5,16,5)});
 add('border','boundary','line',{'line-color':t.text,'line-width':1,'line-opacity':.4,'line-dasharray':[4,3]},{filter:['<=',['get','admin_level'],4]});
 for(const [id,color,width,filter] of [['lane',t.minor,2,group('track','path','pedestrian','service','cycleway','footway')],['street',t.street,5,group('minor','secondary','tertiary','residential','unclassified','living_street')],['avenue',t.major,7,group('primary','motorway','trunk')]]){
  add(id,'transportation','line',{'line-color':color,'line-width':scale(5,.25,12,width*.28,16,width,20,width*11),'line-opacity':['case',['==',['get','brunnel'],'tunnel'],.4,1]},{filter,layout:{'line-join':'round','line-cap':'round'}})
 }
 add('blocks','building','fill',{'fill-color':t.house[0],'fill-opacity':.82,'fill-outline-color':t.edge},{minzoom:13});
 if(view==='3D')add('towers','building','fill-extrusion',{'fill-extrusion-height':building,'fill-extrusion-base':['coalesce',['get','render_min_height'],0],'fill-extrusion-opacity':.98,'fill-extrusion-color':['interpolate',['linear'],building,4,t.house[0],26,t.house[1],95,t.house[2],240,t.house[3]]},{minzoom:14,filter:['!',['has','hide_3d']]});
 function labels(layer,from,size,extra,filter){
  add(layer+'-names',layer,'symbol',{'text-color':t.text,'text-halo-color':t.shade,'text-halo-width':1.4},{minzoom:from,filter:filter||['has','name'],layout:Object.assign({'text-size':size,'text-font':['Noto Sans Regular'],'text-field':['coalesce',['get','name:ru'],['get','name'],['get','name:en']],'text-max-width':10,'text-padding':5},extra||{})})
 }
 labels('place',0,scale(3,12,10,15,16,17),{'symbol-sort-key':['coalesce',['get','rank'],9]},['all',['has','name'],['any',group('city','town','country','continent'),['<=',['get','rank'],5]]]);
 labels('transportation_name',12,scale(12,10,17,13),{'symbol-placement':'line','symbol-spacing':300,'text-pitch-alignment':'viewport'});
 labels('poi',16.4,11,{'symbol-sort-key':['coalesce',['get','rank'],9],'text-padding':18},['all',['has','name'],['<=',['get','rank'],6]]);
 return {version:8,glyphs:base+'font/{fontstack}/{range}.pbf',light:{anchor:'viewport',position:[1.4,200,40],color:t.sun,intensity:.44},sources:{ofm:{type:'vector',tiles:[template],minzoom:0,maxzoom:14}},layers};
}
function moveAtlas(){
 if(walking)return;
 if(flat){drawFlat();return}
 if(atlas)atlas.jumpTo({center:[pos.lon,pos.lat],bearing:pos.bearing,zoom:pos.zoom,pitch:view==='3D'?pos.pitch:0})
}
let lastErr=0;
function mapError(){
 if(pos.zoom>=14&&LOCAL_TILES.includes(pathOf(14,Math.floor(tx(pos.lon,16384)),Math.floor(ty(pos.lat,16384)))))return;
 if(!panel&&!external&&Date.now()-lastErr>15000){lastErr=Date.now();toast('Не все участки загрузились. Проверь интернет или открой город с отметкой «В APK».')}}
function renderStyle(){if(flat)drawFlat();else if(atlas){atlas.setStyle(makeStyle(),{diff:false});moveAtlas()}}
function initAtlas(){
 try{
 if(!window.maplibregl||!window.structuredClone||!document.createElement('canvas').getContext('webgl2'))throw Error('WebGL2');
 atlas=new maplibregl.Map({container:'atlas',style:makeStyle(),zoom:pos.zoom,maxZoom:20,minZoom:1.2,center:[pos.lon,pos.lat],bearing:pos.bearing,pitch:view==='3D'?pos.pitch:0,maxPitch:72,attributionControl:false,pixelRatio:Math.min(devicePixelRatio,1.8),fadeDuration:0,maxTileCacheSize:62,transformRequest:(url,type)=>{
  if(url.startsWith('https://tiles.openfreemap.org/planet/')){
    const tile=url.match(/\/(\d+)\/(\d+)\/(\d+)\.pbf/);
    if(tile)return {url:tileURL(+tile[1],+tile[2],+tile[3])}
  }
  if(url.includes('/font/')){
   let code=url.split('/').pop();
   return {url:/^(0-255|256-511|512-767|7424-7679|768-1023|1024-1279|8192-8447)\.pbf$/.test(code)?new URL('fonts/'+code,location.href).href:'https://tiles.openfreemap.org/fonts/Noto%20Sans%20Regular/'+code}
  }return {url}
 }});
 atlas.on('error',e=>{if(e.sourceId==='ofm')mapError();else console.warn(e.error&&e.error.message)});
 atlas.on('move',()=>{
  if(walking||external)return;
  const c=atlas.getCenter(); pos.lat=clamp(c.lat,-85.05,85.05);pos.lon=wrap(c.lng);pos.bearing=atlas.getBearing();pos.zoom=atlas.getZoom();if(view==='3D')pos.pitch=atlas.getPitch();display()
 });
 atlas.on('click',e=>point(e.lngLat.lat,wrap(e.lngLat.lng)));
 atlas.on('moveend',()=>put('pos',pos));atlas.on('webglcontextlost',()=>toast('Восстанавливаю 3D…'));
 }catch(e){fallback()}
}
const storeTiles=new Map();
function readVector(z,x,y){
 const url=tileURL(z,x,y);
 if(storeTiles.has(url))return storeTiles.get(url);
 const p=fetch(url,window.AbortController&&url.startsWith('https://tiles.openfreemap.org/')?{signal:deadline(10500)}:{}).then(r=>{if(!r.ok)throw Error('tile '+r.status);return r.arrayBuffer()}).then(b=>VT.read(new Uint8Array(b))).catch(e=>{storeTiles.delete(url);throw e});
 storeTiles.set(url,p);if(storeTiles.size>20)storeTiles.delete(storeTiles.keys().next().value);return p
}
// On WebViews with no WebGL2 the same vector tiles are rendered into a 2D canvas.
const flats=new Map();
function paintTile(layers,t){
 const cv=document.createElement('canvas');cv.width=cv.height=768;const c=cv.getContext('2d');c.fillStyle=t.land;c.fillRect(0,0,768,768);
 for(const id of ['landcover','park','water','waterway','transportation','building','boundary','place']){
 const l=layers[id];if(!l)continue;
 for(let i=0;i<l.length;i++){
  const f=l.feature(i),g=f.loadGeometry(),r=768/f.extent;
  if(f.type===1){const p=g[0][0];c.fillStyle=t.text;c.font='bold 15px sans-serif';c.fillText(f.properties['name:ru']||f.properties.name||'',p.x*r,p.y*r);continue}
  c.beginPath();for(const line of g){for(let j=0;j<line.length;j++)c[j?'lineTo':'moveTo'](line[j].x*r,line[j].y*r)}
  const color=id.startsWith('water')?t.water:id==='building'?t.house[0]:id==='transportation'||id==='boundary'?t.street:t.green;
  if(f.type===3){c.fillStyle=color;c.fill('evenodd')}else{c.lineWidth=id==='transportation'?1.8:1;c.strokeStyle=color;c.stroke()}
 }
 }return cv
}
function drawFlat(){
 const canvas=$('flat'),w=innerWidth,h=innerHeight,t=themes[styleID];
 const z=Math.min(14,Math.floor(pos.zoom)),n=2**z,sz=512*2**(pos.zoom-z),cx=tx(pos.lon,n),cy=ty(pos.lat,n);
 canvas.style.backgroundColor=t.land;
 const seen=new Set();
 for(let y=Math.max(0,Math.floor(cy-h/sz/2));y<=Math.min(n-1,cy+h/sz/2);y++)for(let x=Math.floor(cx-w/sz/2);x<=cx+w/sz/2;x++){
  let k=[styleID,z,x,y].join(':'),cv=flats.get(k);
  if(!cv && styleID===0 && LOCAL_PREVIEWS.includes(pathOf(z,x,y))){
   cv=new Image();cv.alt='';cv.src=pathOf(z,x,y).replace('.pbf','.webp');flats.set(k,cv);
  }
  if(cv){
   seen.add(cv);if(!cv.parentElement)canvas.appendChild(cv);
   cv.style.cssText='display:block;position:absolute;pointer-events:none;left:'+Math.round((x-cx)*sz+w/2)+'px;top:'+Math.round((y-cy)*sz+h/2)+'px;width:'+(Math.ceil(sz)+1)+'px;height:'+(Math.ceil(sz)+1)+'px'
  }else if(!flats.has(k)){
   flats.set(k,null);
   readVector(z,x,y).then(l=>{
    if(flats.size>25)flats.delete(flats.keys().next().value);
    const img=new Image();img.alt='';img.src=paintTile(l,t).toDataURL();flats.set(k,img);
    if(flat&&!walking)drawFlat()
   }).catch(e=>{console.error('vector failure '+e.message);flats.delete(k);mapError()})
  }
 }
 for(const v of Array.from(canvas.children))if(!seen.has(v))v.remove()
}
function fallback(){
 flat=true;pos.bearing=0;display();$('atlas').hidden=true;$('flat').hidden=false;$('view').hidden=true;
 let start=null;
 const c=$('flat');c.onpointerdown=e=>{c.setPointerCapture(e.pointerId);start=[e.clientX,e.clientY,tx(pos.lon,1),ty(pos.lat,1)]};
 c.onpointermove=e=>{if(!start)return;let s=512*2**pos.zoom;pos.lon=wrap(360*(start[2]+(start[0]-e.clientX)/s)-180);pos.lat=clamp(unlat(start[3]+(start[1]-e.clientY)/s,1),-85,85);drawFlat();display()};
 let click=false;
 c.onpointerup=e=>{click=start&&Math.hypot(start[0]-e.clientX,start[1]-e.clientY)<5;start=null};
 c.onclick=e=>{if(click){let s=512*2**pos.zoom;point(unlat(ty(pos.lat,1)+(e.clientY-innerHeight/2)/s,1),wrap(pos.lon+360*(e.clientX-innerWidth/2)/s))}click=false};
 c.onpointercancel=()=>{start=null;click=false};
 window.addEventListener('resize',drawFlat);drawFlat();if(!firstVisit)toast('Режим 2D для этого WebView')
}

// Extract names and distances directly from the visible area's public map data.
// No chat contents are sent to the tile server.
async function nearby(where){
 const n=16384,cx=tx(where.lon,n),cy=ty(where.lat,n);
 const edge=Math.min(.48,400*n/(40075016.68*Math.cos(where.lat*rad)));
 const jobs=[];
 for(let x=Math.floor(cx-edge);x<=cx+edge;x++)for(let y=Math.max(0,Math.floor(cy-edge));y<=Math.min(n-1,cy+edge);y++){
  jobs.push(readVector(14,x,y).then(l=>{
   const spots=[],poi=l.poi;
   if(poi)for(let i=0;i<poi.length;i++){
    const f=poi.feature(i),p=f.properties;
    if(f.type!==1||!p.name||/^(bus|railway|parking|atm|bicycle|entrance|toilets)$/.test(p.class))continue;
    const a=f.loadGeometry()[0][0],lon=wrap((x+a.x/f.extent)*360/n-180),lat=unlat(y+a.y/f.extent,n);
    const d=Math.round(dist(where,{lon,lat}));
    if(d>900)continue;
    const name=String(p['name:ru']||p.name).replace(/[\r\n]/g,' ').slice(0,72);
    spots.push({name,lon,lat,d,interest:/museum|attraction|theatre|art|library|monument|garden|viewpoint|gallery|park/.test((p.class||'')+' '+(p.subclass||'')),note:d+' м · '+(p.subclass||p.class||'OSM')})
   }return spots
  }).catch(()=>[]))
 }
 const sorted=[].concat(...await Promise.all(jobs)).sort((a,b)=>a.d-b.d),seen=new Set();
 return sorted.filter(p=>{if(seen.has(p.name))return false;seen.add(p.name);return true}).slice(0,70)
}
