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
 let elevation=()=>0,fixedLevel=null;
 const floorGeo=new T.PlaneGeometry(1664,1664,208,208);
 const texCoord=floorGeo.attributes.uv;
 for(let i=0;i<texCoord.count;i++)texCoord.setXY(i,texCoord.getX(i)*500,texCoord.getY(i)*500);
 floorGeo.setAttribute('color',new T.Float32BufferAttribute(new Array(floorGeo.attributes.position.count*3).fill(.94),3));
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
 let tilt=dist(pos,demoPoint)<3&&photoEnabled ? .40 : dist(pos,vichugaStart)<4?.32:dist(pos,wallSites[2])<4?.014:.065,active=true,meshes=[],last=null,cycle=0,frame=0,drag=null,eye=1.72;
 const marker=new T.Mesh(new T.RingGeometry(.35,.47,36),new T.MeshBasicMaterial({color:0xbaff88,side:T.DoubleSide}));
 marker.rotation.x=-Math.PI*.5;marker.visible=false;scene.add(marker);
 function mark(east,north){
  marker.visible=Number.isFinite(east);
  const a=relative();
  if(marker.visible)marker.position.set(a.x+east,.137,a.z-north);
  render()
 }
 const photoWalls=facadeLayer(scene,origin,metres,render,night);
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
 const layer=photoEnabled?projectionLayer(scene,{...pos},render,walls,relative,photoWalls):null;
 let shadowAt=null;
 function tone(hex){if(!palette.has(hex))palette.set(hex,new T.Color(hex));return palette.get(hex)}
 function batch(mat){
  let points=[],colors=[],uv=[];
  const point=(p,h,col,u=0,v=0)=>{points.push(p[0],h+(fixedLevel==null?elevation(p[0],p[1]):fixedLevel),p[1]);colors.push(col.r,col.g,col.b);if(mat.userData.masonry)uv.push((p[0]+p[1])/2.3,h/2.3);else if(mat.userData.scale)uv.push(p[0]/mat.userData.scale,-p[1]/mat.userData.scale);else if(mat.map)uv.push(u,v)};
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
   geo.computeVertexNormals();let mesh=new T.Mesh(geo,mat);mesh.receiveShadow=true;mesh.castShadow=[ground,world.masonry,world.tree,world.loft,world.tower].includes(mat);meshes.push(mesh);scene.add(mesh)
  }}
 }
 function build(data,center){
  fixedLevel=null;
  const fx=Math.round(center.x/64)*64,fz=Math.round(center.z/64)*64;
  floor.position.set(fx,-.022,fz);
  const pts=floorGeo.attributes.position;
  for(let i=0;i<pts.count;i++)pts.setZ(i,elevation(fx+pts.getX(i),fz-pts.getY(i)));
  pts.needsUpdate=true;floorGeo.computeVertexNormals();floorGeo.computeBoundingSphere();
  const surface=batch(ground),masonry=batch(world.masonry),brick=batch(world.loft),glass=batch(world.tower),crowns=batch(world.tree);
  const roads=batch(world.asphalt),paving=batch(world.sidewalk),park=batch(world.grass);
  const white=tone('#ffffff');
  walls.length=0;photoWalls.begin();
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
    const rx=-dy*w/l,rz=dx*w/l,n=Math.max(1,Math.min(450,Math.ceil(l/7)));
    for(let i=0;i<n;i++){
     const x=a[0]+dx*i/n,z=a[1]+dy*i/n,u=x+dx/n,v=z+dy/n;
     if(Math.abs(x-center.x)>610||Math.abs(z-center.z)>610)continue;
     plane.quad([x+rx,z+rz],[u+rx,v+rz],[u-rx,v-rz],[x-rx,z-rz],h,col)
    }
  }
  function lamp(x,z,dx,dz){
   const a=[x,z],b=[x+dx,z+dz];
   surface.wall([x-.087,z],[x+.087,z],0,5.5,tone('#4b5462'));
   surface.wall([x,z-.087],[x,z+.087],0,5.5,tone('#454f5e'));
   surface.wall(a,b,5.4,5.51,tone('#576573'));
   surface.quad([b[0]-.37,b[1]-.23],[b[0]+.37,b[1]-.23],[b[0]+.37,b[1]+.23],[b[0]-.37,b[1]+.23],5.38,tone('#fff2cd'))
  }
  const museum=relative(wallSites[2]),historyMuseum=relative(wallSites[1]);
  function tree(x,z,courtyard=false){
   // Keep the walk-up clear of generated trees in front of the museum wings.
   if(z<museum.z && z>museum.z-54&&Math.abs(x-museum.x)<18)return;
   if(z<historyMuseum.z&&z>historyMuseum.z-30&&Math.abs(x-historyMuseum.x)<12)return;
   if(!courtyard&&church&&Math.hypot(x-church.x,z-church.z)<62)return;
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
  const localChurch=relative(churchLocation);
  const church=Math.hypot(center.x-localChurch.x,center.z-localChurch.z)<620?localChurch:null;
  if(church){
   fixedLevel=elevation(church.x,church.z);
   redChurch(surface,church.x,church.z,tone,masonry);
   fixedLevel=null;
   for(const [x,z] of [[-30,15],[-25,15],[-17,14],[-38,6],[-37,-5],[22,-14],[24,-9],[25,3],[29,-3]]){
    tree(x+church.x,z+church.z,true)
   }
  }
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
     if(id==='building'){
      for(const group of footprints(rings)){
       const r=group[0],box=roofFrame(r),{x,z,radius}=box;
       const distance=Math.hypot(x-center.x,z-center.z)-radius;
       if(distance>555)continue;
       paint(group,'#69839c');
       if(church&&Math.abs(z-church.z)<17&&Math.abs(x-church.x+5)<27)continue;
       const seed=Math.abs(Math.imul(Math.round((origin.x+x/metres)*4096),73856093)^Math.imul(Math.round((origin.y+z/metres)*4096),19349663));
       const high=clamp(+p.render_height||6,2,670),lo=clamp(+p.render_min_height||0,0,high-.1);
       const home=high<=9&&group.length===1&&box.rect&&lo===0;
       const facade=high>26?glass:brick;
       const tint=tone(/^#[a-f0-9]{6}$/i.test(p.colour||'')?p.colour:
        ['#fff8e8','#bbcede','#efccb2','#d0e6ea','#d4a080','#acc0b6','#f5e1c4','#dac4c1','#bfc9c9'][seed%9]);
       fixedLevel=elevation(x,z);
       polygon(group,high,tone(['#958c82','#777f88','#999695','#838f88'][seed%4]));
       if(home)cottageRoof(surface,box,high,seed,tone);
       let edge=0;
       for(const ring of group)for(let i=0;i<ring.length;i++){
        const a=ring[i],b=ring[(i+1)%ring.length];
        if(lo<2)walls.push([a,b]);
        const dx=b[0]-a[0],dz=b[1]-a[1],l=Math.hypot(dx,dz);
        if(l<.05)continue;
        const hasPhoto=photoWalls.register(a,b,lo||.18,high,fixedLevel);
        if(!lo)surface.wall(a,b,-Math.max(1.2,radius*.23),.46,tone('#736d66'));
        facade.wall(a,b,lo||.45,high,tint);
        if(hasPhoto){
         // Low stone steps below elevated entrances.
         if(l>20 && l<29 && high===8 && dist(pos,wallSites[0])<230){
          const at=(u,d)=>[a[0]+dx*u+dz*d/l,a[1]+dz*u-dx*d/l];
          for(let n=0;n<12;n++){
           const h=.2-n*.18,d=.2+n*.32;
           surface.quad(at(.23,d-.32),at(.77,d-.32),at(.77,d),at(.23,d),h,tone('#b8aea6'));
           surface.wall(at(.23,d),at(.77,d),h-.18,h,tone('#7f7571'))
          }
         }
         continue
        }
        if(distance>165||lo||high<3.6)continue;
        const at=(u,off=.045)=>[a[0]+u*dx+off*dz/l,a[1]+u*dz-off*dx/l];
        surface.wall(at(0),at(1),.37,.52,tone('#494745'));
        if(!home){
         surface.wall(at(0),at(1),high-.21,high+.11,tone('#636360'));
         if(high>10&&l>6)surface.wall(at(0),at(1),3.12,3.55,tone(['#45665c','#b57956','#41495a','#994d4a'][seed%4]))
        }
        if(l<5||home&&edge++)continue;
        const w=home?.56:1.13,h=home?2.45:3.05;
        const side=home?.28:.5;
        surface.wall(at(side-w/l),at(side+w/l),.1,h,tone(home?'#694034':'#1f2c3b'));
        surface.wall(at(side-.05/l),at(side+.05/l),.1,h,tone('#94afbb'));
        const u=(w+.23)/l;
        surface.quad(at(side-u),at(side+u),at(side+u,1),at(side-u,1),h+.06,tone('#56534f'));
        surface.wall(at(side-u,1),at(side+u,1),h-.05,h+.08,tone('#c8bba1'))
       }
       fixedLevel=null
      }
      continue
     }

     const high=id==='water'?.04:id==='transportation'?.053:.02;
     paint(rings,id==='water'?'#20769b':id==='transportation'?'#637e93':'#326351');
     const col=id==='water'?tone(night?t.water:'#377085'):white;
     const plane=id==='water'?surface:id==='transportation'?paving:park;
     let group=[],sign;
     for(let r of rings){
       if(r.length<4)continue;
       r.pop();let s=0;for(let i=0;i<r.length;i++){let a=r[i],b=r[(i+1)%r.length];s+=a[0]*b[1]-a[1]*b[0]}
       if(sign===undefined)sign=Math.sign(s);
       if(group.length&&Math.sign(s)===sign){polygon(group,high,col,plane);group=[]}group.push(r);
       if(id==='landcover'&&['wood','forest','scrub'].includes(p.class))plant(r);
     }if(group.length)polygon(group,high,col,plane)
    }
   }
  }
  for(const m of meshes){scene.remove(m);m.geometry.dispose()}meshes=[];for(const part of [surface,masonry,brick,glass,crowns,roads,paving,park])part.finish();photoWalls.update();shadowAt=null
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
  reliefAt(origin,metres,center).then(field=>{
   if(!field||!active||stamp!==cycle)return;
   elevation=field;
   if(results.some(Boolean)){clearTimeout(updates);updates=setTimeout(paintLoaded,12)}
  }).catch(()=>{});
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
    const rise=elevation(a.x,a.z);
    guide(a);camera.position.set(a.x,rise+eye+(eye<2?Math.sin(stride*4.7)*.034:0),a.z);camera.rotation.order='YXZ';camera.rotation.set(tilt,-pos.bearing*rad,0,'YXZ');
    if(marker.visible)marker.position.y=.137+elevation(marker.position.x,marker.position.z);
    world.dome.position.copy(camera.position);
    if(light.castShadow&&(!shadowAt||Math.hypot(a.x-shadowAt.x,a.z-shadowAt.z)>32)){
     light.position.set(a.x-130,196+rise,a.z+104);light.target.position.set(a.x,rise,a.z);
     renderer.shadowMap.needsUpdate=true;shadowAt=a
    }
    if(layer)layer.update(eye<2,elevation);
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
  let scale=Math.min(300/Math.hypot(d.x,d.z),-eye/d.y);
  const c=camera.position;
  for(let i=0;i<3;i++)scale=clamp((elevation(c.x+d.x*scale,c.z+d.z*scale)-c.y)/d.y,0,300/Math.hypot(d.x,d.z));
  march(scale*d.x,-scale*d.z)
 };
 el.onlostpointercapture=el.onpointercancel=e=>{if(drag&&(drag.id===e.pointerId||drag.pinch&&drag.pinch.id===e.pointerId))drag=null};
 window.addEventListener('resize',resize);resize();
 function elevationAt(){const a=relative();return elevation(a.x,a.z)}
 let altitude=0;
 function raise(){
  altitude=(altitude+1)%5;eye=[1.72,8,35,110,270][altitude];tilt=[-.055,-.27,-.55,-.84,-1.19][altitude];
  $('altitude').textContent=altitude?eye+' м':'1,7 м';render()
 }
 $('altitude').textContent='1,7 м';
 return {render,mark,raise,pickWall:()=>photoWalls.pick(camera),facadeCount:photoWalls.count,rebuildWalls:()=>{last=null;render()},altitude:()=>eye,ground:elevationAt,wallCredit:()=>layer&&layer.wallCredit(),capture:()=>layer&&layer.capture(),ready:()=>!!centre,eye:v=>{eye=v;render()},close:()=>{active=false;photoWalls.close();if(inset)inset.remove();clearTimeout(retry);marker.material.dispose();marker.geometry.dispose();window.removeEventListener('resize',resize);if(legacy)clearTimeout(frame);else cancelAnimationFrame(frame);meshes.forEach(m=>m.geometry.dispose());floor.geometry.dispose();if(layer)layer.close();world.close();if(light.shadow.map)light.shadow.map.dispose();ground.dispose();renderer.dispose();renderer.forceContextLoss();el.remove();if(image)image.remove()}}
}
