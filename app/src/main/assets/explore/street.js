'use strict';
// A separate metre-scale scene, assembled from the OpenMapTiles layers around the traveller.
// East is +X, south +Z. GPU resources live only while walking.
let threePromise;
function load3D(){
 if(!threePromise)threePromise=new Promise((ok,no)=>{const s=document.createElement('script');s.src='vendor/three.min.js';s.onload=ok;s.onerror=no;document.head.appendChild(s)});
 return threePromise
}
function streetCamera(){
 const T=THREE,host=$('street'),renderer=new T.WebGLRenderer({antialias:devicePixelRatio<2,alpha:true}),scene=new T.Scene(),camera=new T.PerspectiveCamera(73,1,.12,850);
 const el=renderer.domElement;
 // Older Android WebViews sometimes fail to composite a WebGL surface over a View.
 const legacy=flat&&!window.structuredClone, image=legacy?new Image():null;
 if(legacy){image.alt='';image.style.cssText='position:absolute;width:100%;height:100%;left:0;top:0;pointer-events:none';host.appendChild(image);el.style.opacity='0.01'}
 renderer.setPixelRatio(Math.min(1.45,devicePixelRatio));host.appendChild(el);
 const night=styleID===0,t=themes[styleID];
 const rand=i=>{const a=Math.sin(i*12.764+20.1)*10270;return a-Math.floor(a)};
 const ground=new T.MeshLambertMaterial({vertexColors:true,side:T.DoubleSide});
 const world=scenery(scene,styleID,render,rand);
 const floorGeo=new T.PlaneGeometry(2000,2000);
 const texCoord=floorGeo.attributes.uv;
 for(let i=0;i<texCoord.count;i++)texCoord.setXY(i,texCoord.getX(i)*500,texCoord.getY(i)*500);
 floorGeo.setAttribute('color',new T.Float32BufferAttribute(new Array(12).fill(.94),3));
 const floor=new T.Mesh(floorGeo,world.grass);floor.rotation.x=-Math.PI/2;floor.receiveShadow=true;scene.add(floor);
 const light=new T.DirectionalLight(styleID===1?0xffcd94:night?0xb5c6e8:0xfff2d9,night?.85:2.4);
 light.position.set(-65,98,52);
 scene.add(new T.HemisphereLight(night?0x869bbf:0xe9f3ff,night?0x546388:0xb8a797,night?.96:1.75),light,light.target);
 if(!legacy&&!night){
  renderer.shadowMap.enabled=true;renderer.shadowMap.type=T.PCFShadowMap;
  renderer.shadowMap.autoUpdate=false;light.castShadow=true;light.shadow.mapSize.set(1024,1024);
  Object.assign(light.shadow.camera,{left:-76,right:76,bottom:-76,top:76,near:1,far:530});
  light.shadow.camera.updateProjectionMatrix();light.shadow.bias=-.00015;light.shadow.normalBias=.055
 }
 const sky=[['#101938','#425477','#ae7c7f'],['#83b1e0','#ffd8a9','#ffcead'],['#568cd5','#aaceee','#dceefa']][styleID];
 scene.fog=new T.FogExp2(sky[2],.0025);host.style.background='linear-gradient('+sky[0]+', '+sky[1]+' 30%, '+sky[2]+' 50%)';
 const origin={x:tx(pos.lon,16384),y:ty(pos.lat,16384)};
 const metres=40075016.68*Math.cos(pos.lat*rad)/16384;
 const relative=(p=pos)=>({x:wrap(p.lon-(origin.x/16384*360-180))*16384/360*metres,z:(ty(p.lat,16384)-origin.y)*metres});
 let tilt=dist(pos,demoPoint)<3&&photoEnabled ? .40 : .065,active=true,meshes=[],last=null,cycle=0,frame=0,drag=null,eye=1.72;
 const marker=new T.Mesh(new T.RingGeometry(.35,.47,36),new T.MeshBasicMaterial({color:0xbaff88,side:T.DoubleSide}));
 marker.rotation.x=-Math.PI*.5;marker.visible=false;scene.add(marker);
 function mark(east,north){
  marker.visible=Number.isFinite(east);
  const a=relative();
  if(marker.visible)marker.position.set(a.x+east,.137,a.z-north);
  render()
 }
 const streets=[],walls=[],mini=$('miniCanvas').getContext('2d');
 const inset=legacy?new Image():null;
 if(inset){
  inset.alt='';inset.style.cssText='position:absolute;left:0;top:0;width:100%;height:100%';
  $('mini').insertBefore(inset,$('dir'))
 }
 const area=document.createElement('canvas');area.width=area.height=1024;
 const plan=area.getContext('2d');
 let centre=null,streetTitle='',loading=true,retry=0;
 function guide(a){
  if(!centre)return;
  mini.fillStyle='#20384a';mini.fillRect(0,0,216,216);
  mini.drawImage(area,512+a.x-centre.x-84,512+a.z-centre.z-84,168,168,0,0,216,216);
  if(marker.visible){
   mini.fillStyle='#bdff7a';mini.beginPath();
   mini.arc(108+(marker.position.x-a.x)*216/168,108+(marker.position.z-a.z)*216/168,6,0,Math.PI*2);mini.fill()
  }
  if(inset)inset.src=mini.canvas.toDataURL();
  let best=36*36;streetTitle='';
  for(const [x,z,dx,dz,d,name] of streets){
   const f=clamp(((a.x-x)*dx+(a.z-z)*dz)/d,0,1);
   const r=(x+f*dx-a.x)**2+(z+f*dz-a.z)**2;
   if(r<best){best=r;streetTitle=name}
  }
  $('position').textContent=streetTitle||coords(pos)
 }
 const palette=new Map();
 const layer=photoEnabled?projectionLayer(scene,{...pos},render,walls,relative):null;
 let shadowAt=null;
 function tone(hex){if(!palette.has(hex))palette.set(hex,new T.Color(hex));return palette.get(hex)}
 function batch(mat){
  let points=[],colors=[],uv=[];
  const point=(p,h,col,u=0,v=0)=>{points.push(p[0],h,p[1]);colors.push(col.r,col.g,col.b);if(mat.userData.scale)uv.push(p[0]/mat.userData.scale,-p[1]/mat.userData.scale);else if(mat.map)uv.push(u,v)};
  function tri(a,b,c,h,col){point(a,h,col);point(b,h,col);point(c,h,col)}
  function quad(a,b,c,d,h,col){tri(a,b,c,h,col);tri(c,d,a,h,col)}
  function wall(a,b,lo,hi,col){
   let u=Math.max(1,Math.round(Math.hypot(a[0]-b[0],a[1]-b[1])/3.5))/4,v=Math.max(1,Math.round((hi-lo)/3.35))/4;
   if(mat===world.tree)u=v=1;
   point(a,lo,col);point(a,hi,col,0,v);point(b,hi,col,u,v);
   point(b,hi,col,u,v);point(b,lo,col,u,0);point(a,lo,col)
  }
  return {point,tri,quad,wall,finish:()=>{
   if(!points.length)return;
   let geo=new T.BufferGeometry();geo.setAttribute('position',new T.Float32BufferAttribute(points,3));geo.setAttribute('color',new T.Float32BufferAttribute(colors,3));if(uv.length)geo.setAttribute('uv',new T.Float32BufferAttribute(uv,2));
   geo.computeVertexNormals();let mesh=new T.Mesh(geo,mat);mesh.receiveShadow=true;mesh.castShadow=[world.tree,world.loft,world.tower].includes(mat);meshes.push(mesh);scene.add(mesh)
  }}
 }
 function build(data,center){
  const surface=batch(ground),brick=batch(world.loft),glass=batch(world.tower),crowns=batch(world.tree);
  const roads=batch(world.asphalt),paving=batch(world.sidewalk),park=batch(world.grass);
  const white=tone('#ffffff');
  walls.length=0;
  streets.length=0;centre=center;
  plan.setTransform(1,0,0,1,512-center.x,512-center.z);
  plan.fillStyle='#263e50';plan.fillRect(center.x-512,center.z-512,1024,1024);
  plan.lineJoin=plan.lineCap='round';
  function paint(rings,color,width=0){
   plan.beginPath();
   for(const ring of rings){
    if(!ring.length)continue;
    plan.moveTo(...ring[0]);for(let i=1;i<ring.length;i++)plan.lineTo(...ring[i])
   }
   if(width){plan.lineWidth=width;plan.strokeStyle=color;plan.stroke()}
   else{plan.fillStyle=color;plan.fill('evenodd')}
  }
  function polygon(group,h,col,plane=surface){
    const verts=[].concat(...group),holes=[];for(let i=1,n=group[0].length;i<group.length;i++){holes.push(n);n+=group[i].length}
    for(const k of VT.earcut([].concat(...verts),holes))plane.point(verts[k],h,col)
  }
  function strip(a,b,w,h,col,plane=surface){
    const dx=b[0]-a[0],dy=b[1]-a[1],l=Math.hypot(dx,dy);if(l<.01)return;
    const rx=-dy*w/l,rz=dx*w/l;plane.quad([a[0]+rx,a[1]+rz],[b[0]+rx,b[1]+rz],[b[0]-rx,b[1]-rz],[a[0]-rx,a[1]-rz],h,col)
  }
  function lamp(x,z,dx,dz){
   const a=[x,z],b=[x+dx,z+dz];
   surface.wall([x-.087,z],[x+.087,z],0,5.5,tone('#4b5462'));
   surface.wall([x,z-.087],[x,z+.087],0,5.5,tone('#454f5e'));
   surface.wall(a,b,5.4,5.51,tone('#576573'));
   surface.quad([b[0]-.37,b[1]-.23],[b[0]+.37,b[1]-.23],[b[0]+.37,b[1]+.23],[b[0]-.37,b[1]+.23],5.38,tone('#fff2cd'))
  }
  function tree(x,z){
   const height=6+rand(x+z)*4;
   for(let j=0;j<3;j++){
    const a=rand(z)*3+j*Math.PI/3,dx=Math.sin(a)*height*.44,dz=Math.cos(a)*height*.44;
    crowns.wall([x-dx,z-dz],[x+dx,z+dz],0,height,white)
   }
  }
  function plant(ring){
   // Deterministic positions in wooded areas, stable as map tiles are replaced.
   const xs=ring.map(p=>p[0]),zs=ring.map(p=>p[1]),step=17;
   const left=Math.max(center.x-200,Math.min(...xs)),right=Math.min(center.x+200,Math.max(...xs));
   const top=Math.max(center.z-200,Math.min(...zs)),bottom=Math.min(center.z+200,Math.max(...zs));
   for(let i=Math.ceil(left/step);i<=right/step;i++)for(let j=Math.ceil(top/step);j<=bottom/step;j++){
    const x=i*step+rand(i*17+j)*9,z=j*step+rand(i-j*17)*9;
    let inside=false;
    for(let k=0,l=ring.length-1;k<ring.length;l=k++){
     const a=ring[k],b=ring[l];
     if((a[1]>z)!==(b[1]>z)&&x<(b[0]-a[0])*(z-a[1])/(b[1]-a[1])+a[0])inside=!inside
    }
    if(inside)tree(x,z)
   }
  }
  const towerX=(tx(2.29450,16384)-origin.x)*metres,towerZ=(ty(48.85826,16384)-origin.y)*metres;
  const paris=Math.hypot(center.x-towerX,center.z-towerZ)<625;
  if(paris)parisTower(surface,towerX,towerZ,tone);
  for(const entry of data){
   if(!entry)continue;
   const [layers,ox,oy]=entry;
   for(const id of ['landcover','landuse','park','water','waterway','transportation','transportation_name','building']){
    const l=layers[id];if(!l)continue;
    for(let k=0;k<l.length;k++){
     const f=l.feature(k),p=f.properties,unit=metres/f.extent;
     if(p.brunnel==='tunnel'||p.hide_3d||f.type===1)continue;
     if(id==='landuse'&&!['park','grass','garden','forest','wood','recreation_ground','village_green'].includes(p.class))continue;
     let box=f.bbox();
     if(ox+box[0]*unit>center.x+570||ox+box[2]*unit<center.x-570||oy+box[1]*unit>center.z+570||oy+box[3]*unit<center.z-570)continue;
     if(paris&&id==='building'&&p.colour==='#706550'&&
       Math.hypot(ox+unit*(box[0]+box[2])*.5-towerX,oy+unit*(box[1]+box[3])*.5-towerZ)<6)continue;
     const rings=f.loadGeometry().map(r=>r.map(a=>[ox+a.x*unit,oy+a.y*unit]));
     if(id==='transportation_name'){
      const name=p['name:ru']||p.name;
      if(name)for(const r of rings)for(let i=1;i<r.length;i++){
       const [x,z]=r[i-1],dx=r[i][0]-x,dz=r[i][1]-z;
       if(dx||dz)streets.push([x,z,dx,dz,dx*dx+dz*dz,String(name)])
      }
      continue
     }
     if(id==='waterway'&&f.type===2){
      paint(rings,'#2b83b6',4);
      for(const line of rings)for(let i=1;i<line.length;i++)strip(line[i-1],line[i],2,.034,tone(t.water));
      continue
     }
     if(id==='transportation'&&f.type===2){
       if(p.class==='transit'||p.subclass==='subway')continue;
       const w=({motorway:8,primary:7,secondary:6,tertiary:5,minor:4,service:2.3,path:.9,footway:1,cycleway:1.3,rail:1.5})[p.class]||2;
       paint(rings,w>=4?'#96adc0':'#658397',Math.max(1.5,w*1.55));
       for(const line of rings)for(let i=1;i<line.length;i++){
        const a=line[i-1],b=line[i];
        strip(a,b,w+1,.043,white,paving);strip(a,b,w,.056,white,w<2.1?paving:roads);
        if(w>=4){
          let len=Math.hypot(b[0]-a[0],b[1]-a[1]);
          const along=(at,side)=>[a[0]+((b[0]-a[0])*at-(b[1]-a[1])*side)/len,a[1]+((b[1]-a[1])*at+(b[0]-a[0])*side)/len];
          for(let j=2;j<len-2;j+=8)strip(along(j,0),along(j+3,0),.083,.070,tone('#fac980'));
          if(Math.hypot(a[0]-center.x,a[1]-center.z)<315&&len>8){
           for(const side of [-1,1]){
            strip(along(0,side*(w-.38)),along(len,side*(w-.38)),.075,.068,tone('#d8dfe3'));
            for(let j=8;j<len-8;j+=31){
             const c=along(j,(w+.75)*side),b=along(j,(w-.7)*side);
             lamp(...c,b[0]-c[0],b[1]-c[1]);
             if(j<len-16)tree(...along(j+8,(w+1.3)*side))
            }
           }
           if(len>55)for(let j=0;j<Math.floor(w*1.8);j++){
            const offset=j-w+.92;
            strip(along(4,offset),along(7,offset),.27,.079,tone(night?'#8092a7':'#ced4d8'))
           }
          }
        }
       }continue
     }
     if(f.type!==3)continue;
     const house=id==='building',high=house?clamp(+p.render_height||6,2,670):id==='water'?.04:id==='transportation'?.053:.02;
     paint(rings,house?'#49647a':id==='water'?'#20769b':id==='transportation'?'#637e93':'#326351');
     // A feature can straddle two vector tiles. Keep its finishes consistent
     // across the seam and use an explicit facade colour when mapped.
     const finish=house&&Number.isSafeInteger(f.id)?Math.abs(f.id):k;
     const mapped=house&&/^#[a-f0-9]{6}$/i.test(p.colour||'')?p.colour:null;
     const col=house?tone(t.house[finish%4]):id==='water'?tone(night?t.water:'#377085'):white;
     const plane=house||id==='water'?surface:id==='transportation'?paving:park;
     const facade=high>26?glass:brick;
     let group=[],sign;
     for(let r of rings){
       if(r.length<4)continue;
       r.pop();let s=0;for(let i=0;i<r.length;i++){let a=r[i],b=r[(i+1)%r.length];s+=a[0]*b[1]-a[1]*b[0]}
       if(sign===undefined)sign=Math.sign(s);
       if(group.length&&Math.sign(s)===sign){polygon(group,high,col,plane);group=[]}group.push(r);
       if(id==='landcover'&&['wood','forest','scrub'].includes(p.class))plant(r);
       if(house)for(let i=0;i<r.length;i++){
        const a=r[i],b=r[(i+1)%r.length],lo=+p.render_min_height||0;
        if(lo<2)walls.push([a,b]);
        facade.wall(a,b,lo,high,tone(mapped||['#fff9ee','#a7bacd','#efd1bb','#d0e6ea','#c09377','#8da4bf'][finish%6]));
        const dx=b[0]-a[0],dz=b[1]-a[1],l=Math.hypot(dx,dz);
        if(lo===0&&l>6&&high>4&&Math.hypot(a[0]-center.x,a[1]-center.z)<200){
         const at=f=>[a[0]+f*dx+.045*dz/l,a[1]+f*dz-.045*dx/l];
         surface.wall(at(0),at(1),0,.38,tone('#394352'));
         surface.wall(at(0),at(1),3.12,3.55,tone(['#45665c','#b57956','#41495a','#994d4a'][finish%4]));
         surface.wall(at(.5-1.25/l),at(.5+1.25/l),0,3.05,tone('#1f2c3b'));
         surface.wall(at(.5-.05/l),at(.5+.05/l),0,3.05,tone('#94afbb'))
        }
       }
     }if(group.length)polygon(group,high,col,plane)
    }
   }
  }
  for(const m of meshes){scene.remove(m);m.geometry.dispose()}meshes=[];for(const part of [surface,brick,glass,crowns,roads,paving,park])part.finish();shadowAt=null
 }
 function refresh(center){
  last=center;let stamp=++cycle,items=[];
  const x=origin.x+center.x/metres,y=origin.y+center.z/metres,r=570/metres;
  for(let ix=Math.floor(x-r);ix<=x+r;ix++)for(let iy=Math.max(0,Math.floor(y-r));iy<=Math.min(16383,y+r);iy++){
    items.push(readVector(14,ix,iy).then(l=>[l,(ix-origin.x)*metres,(iy-origin.y)*metres]).catch(()=>null))
  }
  loading=true;
  const results=new Array(items.length);
  let count=0,updates=0;
  function paintLoaded(){
   if(!active||stamp!==cycle)return;
   try{build(results,center);render()}catch(e){console.error(e);toast('Не удалось построить улицу')}
  }
  // Draw tiles as they arrive, even if a neighbour is missing or slow.
  items.forEach((job,i)=>job.then(entry=>{
   if(!active||stamp!==cycle)return;
   results[i]=entry;count++;
   if(entry){
    clearTimeout(updates);
    updates=setTimeout(paintLoaded,45)
   }
   if(count===items.length){
    loading=false;
    if(!results.some(Boolean)){
     mapError();
     if(!panel&&!(layer&&layer.capture()))toast('Нет карты этого места. Проверь интернет или выбери район с отметкой «В APK».');
     clearTimeout(retry);retry=setTimeout(()=>{if(active&&stamp===cycle){last=null;render()}},15000)
    }
   }
  }))
 }
 function render(){
  if(!active||frame)return;frame=(legacy?setTimeout:requestAnimationFrame)(()=>{
    frame=0;if(!active)return;
    const a=relative();
    if(!last||Math.hypot(last.x-a.x,last.z-a.z)>205)refresh(a);
    guide(a);camera.position.set(a.x,eye+Math.sin(stride*4.7)*.034,a.z);camera.rotation.order='YXZ';camera.rotation.set(tilt,-pos.bearing*rad,0,'YXZ');
    floor.position.set(Math.round(a.x/4)*4,0,Math.round(a.z/4)*4);
    world.dome.position.copy(camera.position);
    if(light.castShadow&&(!shadowAt||Math.hypot(a.x-shadowAt.x,a.z-shadowAt.z)>32)){
     light.position.set(a.x-130,196,a.z+104);light.target.position.set(a.x,0,a.z);
     renderer.shadowMap.needsUpdate=true;shadowAt=a
    }
    if(layer)layer.update();
    marker.renderOrder=12;marker.material.transparent=true;marker.material.depthTest=false;
    renderer.render(scene,camera);
    if(legacy){image.src=el.toDataURL('image/png');}
  })
 }
 function resize(){camera.aspect=innerWidth/innerHeight;camera.updateProjectionMatrix();renderer.setSize(innerWidth,innerHeight);render()}
 el.onpointerdown=e=>{
  if(drag){
   if(!drag.pinch){
    drag.pinch={id:e.pointerId,x:e.clientX,y:e.clientY};drag.distance=Infinity;
    el.setPointerCapture(e.pointerId)
   }
   return
  }
  drag={id:e.pointerId,x:e.clientX,y:e.clientY,distance:0};el.setPointerCapture(e.pointerId)
 };
 el.onpointermove=e=>{
  if(!drag)return;
  if(drag.pinch){
   const b=drag.pinch,d=()=>Math.hypot(drag.x-b.x,drag.y-b.y),old=d();
   const touch=e.pointerId===b.id?b:drag;
   touch.x=e.clientX;touch.y=e.clientY;
   camera.fov=clamp(camera.fov+(old-d())*.20,35,94);
   camera.updateProjectionMatrix();render();return
  }
  if(drag.id!==e.pointerId)return;
  const dx=e.clientX-drag.x,dy=e.clientY-drag.y;
  drag.distance+=Math.hypot(dx,dy);drag.x=e.clientX;drag.y=e.clientY;
  pos.bearing=wrap(pos.bearing+dx*.23);tilt=clamp(tilt-dy*.004,-1.15,1.3);display();render()
 };
 el.onpointerup=e=>{
  if(!drag)return;
  if(drag.pinch){drag=null;return}
  if(drag.id!==e.pointerId)return;
  const tap=drag.distance<7;drag=null;
  if(!tap||finger!==null)return;
  const line=new T.Raycaster();
  line.setFromCamera({x:e.clientX/innerWidth*2-1,y:1-e.clientY/innerHeight*2},camera);
  const d=line.ray.direction;
  if(d.y>=-.008)return toast('Коснись дороги или земли под ногами');
  const scale=Math.min(100/Math.hypot(d.x,d.z),-eye/d.y);
  march(scale*d.x,-scale*d.z)
 };
 el.onlostpointercapture=el.onpointercancel=e=>{if(drag&&(drag.id===e.pointerId||drag.pinch&&drag.pinch.id===e.pointerId))drag=null};
 window.addEventListener('resize',resize);resize();
 return {render,mark,capture:()=>layer&&layer.capture(),ready:()=>!!centre,eye:v=>{eye=v;render()},close:()=>{active=false;if(inset)inset.remove();clearTimeout(retry);marker.material.dispose();marker.geometry.dispose();window.removeEventListener('resize',resize);if(legacy)clearTimeout(frame);else cancelAnimationFrame(frame);meshes.forEach(m=>m.geometry.dispose());floor.geometry.dispose();if(layer)layer.close();world.close();if(light.shadow.map)light.shadow.map.dispose();ground.dispose();renderer.dispose();renderer.forceContextLoss();el.remove();if(image)image.remove()}}
}
