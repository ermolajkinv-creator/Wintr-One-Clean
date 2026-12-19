'use strict';
// Local image-based rendering. One metre in this scene is one world unit.
// Intersect the horizontal rays of a panorama with nearby building outlines.
// Distances smooth over street corners where the source has no second view.
function wallDistances(cx,cz,edges){
 const count=512, r=new Float32Array(count).fill(160), tau=Math.PI*2;
 for(const [a,b] of edges){
  const x=a[0]-cx,z=a[1]-cz,u=b[0]-a[0],v=b[1]-a[1];
  if(Math.abs(x)>160+Math.abs(u)||Math.abs(z)>160+Math.abs(v))continue;
  const start=Math.atan2(z,x),angle=Math.atan2(x*v-z*u,x*(x+u)+z*(z+v));
  const l=Math.min(start,start+angle)*count/tau,h=Math.max(start,start+angle)*count/tau;
  for(let i=Math.ceil(l);i<=h;i++){
   const k=(i+count)%count,theta=i*tau/count;
   const d=(x*v-z*u)/(Math.cos(theta)*v-Math.sin(theta)*u);
   if(d>.15)r[k]=Math.min(r[k],Math.max(14,d))
  }
 }
 const smooth=new Float32Array(count);
 for(let i=0;i<count;i++){
  let inv=0;
  for(let j=-10;j<=10;j++)inv+=(11-Math.abs(j))/r[(i+j+count)%count];
  smooth[i]=121/inv
 }
 return (x,z)=>smooth[(Math.round(Math.atan2(z,x)*count/tau)+count)%count]
}
function buildCapture(f,img,position,walls){
 const T=THREE;
 const {x,z}=position;
 const range=wallDistances(x,z,walls);
 const geometry=new T.SphereGeometry(1,256,144);
 // Rotate the observed rays into true north before assigning depths.
 geometry.scale(-1,1,1);
 geometry.applyMatrix4(new T.Matrix4().makeRotationFromEuler(new T.Euler(-f.roll*rad,0,f.pitch*rad)));
 geometry.rotateY((-90-f.heading+(f.rank?36:0))*rad);
 const p=geometry.getAttribute('position'),tint=new Float32Array(4*p.count).fill(1);
 const height=1.72;
 for(let i=0;i<p.count;i++){
  const dx=p.getX(i),dy=p.getY(i),dz=p.getZ(i),h=Math.max(.0001,Math.hypot(dx,dz));
  const wall=range(dx,dz), sky=clamp((dy-.26)/.6,0,1);
  // Project downwards onto the street, outwards onto the block, upwards onto sky.
  const length=Math.min(560,wall/h+sky*sky*340,dy<0?-height/dy:Infinity);
  p.setXYZ(i,dx*length,Math.max(-height,dy*length),dz*length);
  // Hide the tripod / capture vehicle immediately under the original camera.
  tint[4*i+3]=clamp((dy+.93)/.22,0,1)
 }
 geometry.setAttribute('color',new T.BufferAttribute(tint,4));
 const texture=new T.Texture(img);texture.colorSpace=T.SRGBColorSpace;
 texture.minFilter=T.LinearFilter;texture.generateMipmaps=false;texture.needsUpdate=true;
 const material=new T.MeshBasicMaterial({map:texture,fog:false,side:T.DoubleSide,vertexColors:true,
  transparent:true,depthTest:false,depthWrite:false,opacity:0});
 material.forceSinglePass=true;
 const mesh=new T.Mesh(geometry,material);
 mesh.position.set(x,height,z);mesh.renderOrder=10;
 return {mesh,f,dispose(){geometry.dispose();texture.dispose();material.dispose()}}
}

// Only this layer knows about capture positions. It never writes to the player's
// position or interrupts input. Movement and the base map also run while offline.
function projectionLayer(scene,origin,render,walls,relative,photoWalls){
 let active=true,loading=false,nextTry=0,query=null,frames=[],front=null,old=null,start=0,lastCredit='';
 let wallCredit=null;
 const city=photoCities.find(c=>dist(c,origin)<3);
 const line=$('byline'),credit=$('credits');
 const context=()=>front&&front.mesh.visible?front.f:null;
 function byline(f){
  const key=f?f.id:'';
  if(key===lastCredit)return;
  lastCredit=key;line.hidden=!f;
  line.textContent=f?'© '+f.author+' · Panoramax · '+f.license:'';
  credit.classList.toggle('paired',!!f)
 }
 function drop(layer){if(layer){scene.remove(layer.mesh);layer.dispose()}}
 async function catalogueNear(at){
  if(dist(at,demoPoint)<57){
   parisFrames=parisFrames||await jsonWithTimeout('paris/route.json');
   if(parisFrames.some(v=>dist(v,at)<10))return parisFrames
  }
  if(city&&dist(city,at)<5){
   const f=decodePhoto(await jsonWithTimeout(catalogue+'collections/'+city.collection+'/items/'+city.id));
   if(f)return [f]
  }
  const dy=44/111320,dx=dy/Math.cos(at.lat*rad);
  const box=[Math.max(-180,at.lon-dx),at.lat-dy,Math.min(180,at.lon+dx),at.lat+dy].map(x=>x.toFixed(7)).join(',');
  const data=await jsonWithTimeout(catalogue+'search?bbox='+box+'&limit=90');
  return data.features.map(decodePhoto).filter(Boolean)
 }
 async function request(now){
  if(!active||loading||now<nextTry||old||speed>1&&motion)return;
  const at={lat:pos.lat,lon:pos.lon};
  if(front&&dist(front.f,at)<7.5)return;
  loading=true;
  try{
   if(!query||dist(query,at)>24||(city&&frames.length===1&&dist(query,at)>7)){
    query=at;
    frames=await catalogueNear(at)
   }
   if(!active)return;
   const f=frames.filter(v=>dist(v,at)<(front?5:9)).sort((a,b)=>dist(a,at)-dist(b,at))[0];
   if(!f||front&&front.f.id===f.id)return;
   nextTry=now+1200;
   const image=await loadFrame(f);
   if(!active||dist(f,pos)>10)return;
   const layer=buildCapture(f,image,relative(f),walls);
   old=front;front=layer;start=performance.now();
   if(old)old.mesh.renderOrder=9;
   scene.add(front.mesh);render()
  }catch(_){
   // Do not repeatedly query a failing endpoint on each animation frame.
   nextTry=performance.now()+12000;query=null
  }finally{loading=false}
 }
 function update(enabled,elevation){
  if(!active)return;
  for(const v of [front,old])if(v){
   const p=v.mesh.position;p.y=1.72+elevation(p.x,p.z);v.mesh.visible=enabled
  }
  if(!enabled){photoWalls.show(null,0);wallCredit=null;byline(null);return}
  const now=performance.now();
  if(!front||dist(front.f,pos)>7.5)request(now);
  if(!front)return;
  const weight=v=>{const t=clamp((15-dist(pos,v.f))/8,0,1);return t*t*(3-2*t)};
  const t=clamp((now-start)/(old?1450:620),0,1),blend=t*t*(3-2*t);
  const opacity=weight(front);
  front.mesh.visible=opacity>.001;
  front.mesh.material.opacity=opacity*blend;
  if(old){
   old.mesh.material.opacity=weight(old)*(1-blend)/(1.00001-opacity*blend);
   if(t>=1){drop(old);old=null}
  }
  const f=context();
  const strength=clamp((72-dist(front.f,pos))/20,0,1)*(1-opacity);
  wallCredit=photoWalls.show(strength>.001?front:null,strength)?front.f:null;
  byline(f||wallCredit);
  if(t<1)render()
 }
 return {update,capture:context,wallCredit:()=>wallCredit,close(){
  active=false;drop(front);drop(old);front=old=null;byline(null)
 }}
}
