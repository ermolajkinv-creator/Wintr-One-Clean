'use strict';
// Stable wall identity: endpoints in the zoom-14 OpenMapTiles integer grid.
// Ring exteriors run clockwise in screen space. A viewer outside sees b at left.
const wallSites=[
 {lat:57.213751,lon:41.939013,bearing:283,name:'Дворец культуры',zoom:17,title:'Дворец культуры',year:2008},
 {lat:57.212169,lon:41.927199,bearing:8,name:'Краеведческий музей',zoom:17,title:'Краеведческий музей',year:2007},
 {lat:57.21175,lon:41.929104,bearing:6,name:'Художественный музей',zoom:17,title:'Художественный музей',year:2008}
];
const builtWalls={
 '41372293,20486033/41372312,20486118':{site:0,file:'portico',uv:[[0,169],[699,207],[699,493],[0,481]],roof:[360,19]},
 '41372011,20486184/41371993,20486099':{site:0,file:'west',uv:[[276,148],[778,256],[778,443],[273,444]]},
 '41370268,20486576/41370217,20486569':{site:1,file:'history',uv:[[61,232],[447,127],[439,467],[54,415]]},
 '41370273,20486537/41370268,20486576':{site:1,file:'history',uv:[[447,127],[572,223],[565,451],[439,467]]},
 '41370650,20486647/41370558,20486641':{site:2,file:'art',uv:[[134,220],[465,188],[465,300],[134,297]]},
 '41370558,20486641/41370560,20486611':{site:2,file:'art',uv:[[557,216],[463,200],[463,299],[557,295]]},
 '41370565,20486538/41370656,20486545':{site:2,file:'art',uv:[[134,220],[465,188],[465,300],[134,297]]}
};
const wallPhotos=new Map();
let wallTarget=null,wallDB=null;
// Keep indexed photos on device. Only load image bytes near the current scene.
function storeWalls(){
 if(!wallDB)wallDB=new Promise((ok,no)=>{
  const req=indexedDB.open('winter-walls',1);
  req.onupgradeneeded=()=>req.result.createObjectStore('photos');
  req.onerror=()=>no(req.error);
  req.onsuccess=()=>ok(req.result)
 });
 return wallDB
}
async function wallOp(method,key,value){
 const db=await storeWalls();
 return new Promise((ok,no)=>{
  const tx=db.transaction('photos',method==='getAllKeys'||method==='get'?'readonly':'readwrite'),st=tx.objectStore('photos');
  const r=method==='getAllKeys'?st.getAllKeys():method==='put'?st.put(value,key):st[method](key);
  tx.oncomplete=()=>ok(r.result);tx.onabort=()=>no(tx.error)
 })
}
const wallsLoaded=wallOp('getAllKeys').then(keys=>{keys.forEach(k=>wallPhotos.set(k,true));return true}).catch(()=>false);
function facadeLayer(scene,origin,metres,render,night){
 const T=THREE;
 let faces=[],items=[],textures=new Map(),sequence=0,live=true,ready=false;
 wallsLoaded.then(()=>{if(live&&wallPhotos.size&&ready)update()});
 let projected=null,source=null;
 function detach(){
  if(projected){
   scene.remove(projected);projected.geometry.dispose();projected.material.dispose()
  }
  projected=source=null
 }
 function show(capture,amount){
  if(source!==capture){
   detach();
   if(capture&&ready){
    source=capture;projected=projectedFronts(faces,capture);
    if(projected)scene.add(projected)
   }
  }
  if(projected){
   projected.material.opacity=amount;projected.visible=amount>.001;
   return projected.visible
  }
  return false
 }
 function clear(){
  detach();
  ++sequence;
  for(const item of items){scene.remove(item);item.geometry.dispose();item.material.dispose()}
  for(const tex of textures.values())tex.dispose();
  textures.clear();items=[]
 }
 function register(a,b,low,high,level){
  const grid=p=>[Math.round((origin.x+p[0]/metres)*4096),Math.round((origin.y+p[1]/metres)*4096)].join(',');
  const key=grid(a)+'/'+grid(b);
  faces.push({key,a,b,low:level+low,high:level+high});
  return !!builtWalls[key]||wallPhotos.has(key)
 }
 function pick(camera){
  const d=camera.getWorldDirection(new T.Vector3()),pos=camera.position;
  let hit=null,max=100;
  for(const f of faces){
   const {a,b}=f,dx=b[0]-a[0],dz=b[1]-a[1],x=a[0]-pos.x,z=a[1]-pos.z;
   const cross=d.x*dz-d.z*dx;
   if(cross>=-.00001)continue;
   const t=(x*dz-z*dx)/cross,u=(x*d.z-z*d.x)/cross;
   if(t<.35||t>max||u<0||u>1||pos.y+t*d.y<f.low-.5||pos.y+t*d.y>f.high+.5)continue;
   max=t;hit={key:f.key,distance:Math.round(t),width:Math.hypot(dx,dz),height:f.high-f.low}
  }
  return hit
 }
 function mesh(f,src,im,tex){
  const {a,b,low,high}=f,points=[],uv=[];
  const dx=b[0]-a[0],dz=b[1]-a[1],len=Math.hypot(dx,dz);
  if(len<.1)return;
  // Interpolate the four selected corners over a subdivided wall to avoid
  // a diagonal crease and preserve sloping cornices in oblique street photos.
  const blend=(a,b,t)=>a*(1-t)+b*t;
  const [ul,ur,lr,ll]=src.uv;
  function vertex(u,v,pixel){
   points.push(blend(b[0],a[0],u)+.055*dz/len,blend(high,low,v),blend(b[1],a[1],u)-.055*dx/len);
   const p=i=>pixel?pixel[i]:blend(blend(ul[i],ur[i],u),blend(ll[i],lr[i],u),v);
   uv.push(p(0)/im.width,1-p(1)/im.height)
  }
  const n=10;
  for(let i=0;i<n;i++)for(let j=0;j<n;j++){
   const u=i/n,v=j/n,r=(i+1)/n,s=(j+1)/n;
   vertex(u,v);vertex(u,s);vertex(r,s);vertex(r,s);vertex(r,v);vertex(u,v)
  }
  if(src.roof){
   vertex(.07,0,[47,114]);vertex(.51,-.39,src.roof);vertex(.92,0,[640,151]);
   vertex(.07,0,[47,114]);vertex(.92,0,[640,151]);vertex(.92,.048,[635,194]);
   vertex(.92,.048,[635,194]);vertex(.07,.048,[56,165]);vertex(.07,0,[47,114])
  }
  const geometry=new T.BufferGeometry();
  geometry.setAttribute('position',new T.Float32BufferAttribute(points,3));
  geometry.setAttribute('uv',new T.Float32BufferAttribute(uv,2));
  const mat=new T.MeshBasicMaterial({map:tex,color:night?0x71819e:0xffffff,side:T.DoubleSide,polygonOffset:true,polygonOffsetFactor:-1,polygonOffsetUnits:-1});
  const obj=new T.Mesh(geometry,mat);obj.name='wall:'+f.key;
  items.push(obj);scene.add(obj);render()
 }
 async function update(){
  clear();ready=true;const stamp=sequence;
  const used=new Set();
  for(const f of faces){
   if(used.has(f.key)||(!builtWalls[f.key]&&!wallPhotos.has(f.key)))continue;
   used.add(f.key);
   const src=wallPhotos.has(f.key)?await wallOp('get',f.key).catch(()=>null):builtWalls[f.key];
   if(stamp!==sequence||!live)return;
   if(!src)continue;
   const im=new Image();
   im.onload=()=>{
    if(!live||sequence!==stamp)return;
    const tex=new T.Texture(im);tex.colorSpace=T.SRGBColorSpace;tex.anisotropy=4;tex.needsUpdate=true;
    textures.set(f.key,tex);mesh(f,src,im,tex)
   };
   im.src=src.image||'facades/'+src.file+'.jpg'
  }
 }
 return {show,begin(){faces=[]},register,update,pick,count:()=>items.length,close(){live=false;clear();faces=[]}}
}
function wallTrips(){
 present('Фасады Вичуги','walls','<p>Прогулка у трёх зданий с фотографиями на стенах. Фотографии 2007–2008 годов, детали могли измениться.</p>'+
 wallSites.map((p,i)=>item('facadeTrip:'+i,p.title,'Снимок '+p.year+' года · в APK','city','mint')).join('')+
 '<small>© Иван Матершев · Wikimedia Commons · CC BY 3.0. Фрагменты фотографий наложены на приближённую геометрию. Остальные стены могут быть типовыми.</small>')
}
function selectWall(){
 if(!street||googleSession){toast('Открой свободную прогулку на уровне улицы');return}
 const t=street.pickWall();
 if(!t){closeSheet();toast('Направь центр экрана на стену дома снаружи и снова нажми «Фото»');return}
 wallTarget=t;
 const caption=wallPhotos.has(t.key)?'Моя фотография':builtWalls[t.key]?'Фото · Иван Матершев':'Типовая стена';
 present('Свой фасад','wall','<p>'+caption+' · '+t.distance+' м от тебя<br>Размер стены около '+Math.round(t.width)+' × '+Math.round(t.height)+' м.</p>'+
 '<p>Выбери снимок именно этой стены. Укажи её четыре угла. Фото останется в приложении на этом устройстве.</p>'+
 item('wallChoose','Выбрать из галереи','Для любой улицы на открытой карте','layers','mint')+
 (wallPhotos.has(t.key)?item('wallForget','Убрать моё фото','Восстановить исходную стену','undo','orange'):''))
}
function editWall(image){
 if(!wallTarget||panel!=='wall'||!image.startsWith('data:image/jpeg;base64,'))return;
 const t=wallTarget;
 present('Четыре угла стены','wallEdit','<p>Перетащи зелёные точки к углам фасада. Оставь небо и дорогу снаружи.</p><canvas id="wallEdit"></canvas><button id="wallApply" class="action">Применить к стене</button>');
 const canvas=$('wallEdit'),img=new Image(),q=[[.06,.08],[.94,.08],[.94,.92],[.06,.92]];
 let drag=-1;
 img.onload=()=>{
  canvas.width=img.width;canvas.height=img.height;
  const ctx=canvas.getContext('2d');
  function paint(){
   const size=10*img.width/Math.max(1,canvas.clientWidth);
   ctx.drawImage(img,0,0);ctx.lineWidth=size*.28;ctx.strokeStyle='#b9ff82';
   ctx.beginPath();q.forEach(([x,y])=>ctx.lineTo(x*img.width,y*img.height));ctx.closePath();ctx.stroke();
   q.forEach(([x,y])=>{ctx.beginPath();ctx.arc(x*img.width,y*img.height,size,0,2*Math.PI);ctx.fillStyle='#19273b';ctx.fill();ctx.stroke()})
  }
  function point(e){
   const r=canvas.getBoundingClientRect();
   return [clamp((e.clientX-r.left)/r.width,0,1),clamp((e.clientY-r.top)/r.height,0,1)]
  }
  canvas.onpointerdown=e=>{
   const [x,y]=point(e),ds=q.map(p=>Math.hypot(x-p[0],y-p[1]));
   drag=ds.indexOf(Math.min(...ds));canvas.setPointerCapture(e.pointerId)
  };
  canvas.onpointermove=e=>{if(drag>=0){q[drag]=point(e);paint()}};
  canvas.onpointercancel=canvas.onpointerup=()=>{drag=-1};
  $('wallApply').onclick=()=>{
   for(let i=0;i<4;i++){
    const a=q[i],b=q[(i+1)%4],c=q[(i+2)%4];
    if((b[0]-a[0])*(c[1]-a[1])-(b[1]-a[1])*(c[0]-a[0])<.003)return toast('Проверь порядок углов')
   }
   changeWall(t.key,{image,uv:q.map(([x,y])=>[x*img.width,y*img.height])})
  };
  paint()
 };
 img.src=image
}
async function changeWall(key,data){
 try{
  await wallOp(data?'put':'delete',key,data);
  if(data)wallPhotos.set(key,true);else wallPhotos.delete(key);
  closeSheet();if(street)street.rebuildWalls();
  toast(data?'Фотография закреплена на стене':'Фотография убрана')
 }catch(e){toast('Не удалось записать фото. Проверь свободное место')}
}
Object.assign(actions,{
 wallTrips,facadeTrip:i=>walkHere(wallSites[+i]),selectWall,
 wallChoose:()=>call('wallPhoto'),wallForget:()=>changeWall(wallTarget.key,null)
});

// Project an available Panoramax image onto nearby *visible* street walls.
// Keep the original camera pose: walking around a corner must not make
// the last photo wrap onto the back of a building.
function projectedFronts(faces,capture){
 const T=THREE;
 const {x,z,y}=capture.mesh.position;
 const f=capture.f;
 const rotation=new T.Matrix4().makeRotationFromEuler(new T.Euler(-f.roll*rad,0,f.pitch*rad));
 rotation.premultiply(new T.Matrix4().makeRotationY((-90-f.heading+(f.rank?36:0))*rad)).invert();
 const near=faces.filter(({a,b})=>Math.max(a[0],b[0])>x-55&&Math.min(a[0],b[0])<x+55&&
  Math.max(a[1],b[1])>z-55&&Math.min(a[1],b[1])<z+55);
 const vertices=[],uv=[];
 function visible(dx,dz,wall){
  for(const other of near){
   if(other===wall||other.low>y+.2||other.high<y)continue;
   const {a,b}=other,ax=a[0]-x,az=a[1]-z,ex=b[0]-a[0],ez=b[1]-a[1];
   const k=dx*ez-dz*ex;
   if(Math.abs(k)<1e-6)continue;
   const t=(ax*ez-az*ex)/k,s=(ax*dz-az*dx)/k;
   if(t>.001&&t<.995&&s>=0&&s<=1)return false
  }
  return true
 }
 for(const wall of near){
  const {a,b,low,high,key}=wall;
  if(builtWalls[key]||wallPhotos.has(key)||low>y+1||high-low<1)continue;
  const dx=b[0]-a[0],dz=b[1]-a[1],len=Math.hypot(dx,dz);
  if(len<1.6)continue;
  const front=((x-a[0])*dz-(z-a[1])*dx)/len;
  if(front<2||front>48)continue;
  const count=Math.ceil(len/1.6);
  for(let i=0;i<count;i++){
   const mx=a[0]+dx*(i+.5)/count-x,mz=a[1]+dz*(i+.5)/count-z;
   const range=Math.hypot(mx,mz);
   if(range>48||front/range<.42||!visible(mx,mz,wall))continue;
   const top=Math.min(y+range*1.1,high),rows=Math.ceil((top-low)/1.6);
   const vert=(u,v)=>{
    const px=a[0]+dx*u+.09*dz/len,pz=a[1]+dz*u-.09*dx/len,py=low+(top-low)*v;
    const d=new T.Vector3(px-x,py-y,pz-z).applyMatrix4(rotation).normalize();
    return [px,py,pz,(Math.atan2(d.z,d.x)/(2*Math.PI)+1)%1,.5+Math.asin(d.y)/Math.PI]
   };
   for(let j=0;j<rows;j++){
    const l=i/count,r=(i+1)/count,h=j/rows,t=(j+1)/rows;
    const q=[vert(l,h),vert(r,h),vert(r,t),vert(l,t)];
    const us=q.map(p=>p[3]);
    // Do not interpolate across the longitude seam on NPOT WebGL1 textures.
    if(Math.max(...us)-Math.min(...us)>.5)continue;
    for(const n of [0,1,2,2,3,0]){
     const [a,b,c,u,v]=q[n];vertices.push(a,b,c);uv.push(u,v)
    }
   }
  }
 }
 if(!vertices.length)return null;
 const geometry=new T.BufferGeometry();
 geometry.setAttribute('position',new T.Float32BufferAttribute(vertices,3));
 geometry.setAttribute('uv',new T.Float32BufferAttribute(uv,2));
 const mat=new T.MeshBasicMaterial({map:capture.mesh.material.map,transparent:true,opacity:0,depthWrite:false,side:T.DoubleSide});
 const obj=new T.Mesh(geometry,mat);obj.renderOrder=5;
 return obj
}
