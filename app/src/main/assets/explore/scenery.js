'use strict';
// Radiance RGBE scanlines from the three local 1024 x 512 CC0 environment maps.
// Tone map once, then use an ordinary 8-bit texture even on WebGL 1.
function readSky(data,style){
 const bytes=new Uint8Array(data),w=1024,h=512;
 let i=0,line=0;
 while(i<bytes.length&&line<4)if(bytes[i++]===10)line++;
 const rgba=new Uint8Array(w*h*4),scan=new Uint8Array(4*w);
 const exposure=[2.6,.9,1.1][style];
 for(let y=0;y<h;y++){
  if(bytes[i++]!==2||bytes[i++]!==2||bytes[i++]!==4||bytes[i++]!==0)throw Error('sky format');
  for(let k=0;k<4*w;){
   const code=bytes[i++],len=code>128?code-128:code;
   if(!len||len+k>w*4)throw Error('sky row');
   if(code>128)scan.fill(bytes[i++],k,k+len);
   else{scan.set(bytes.subarray(i,i+len),k);i+=len}
   k+=len
  }
  for(let x=0;x<w;x++){
   const j=4*((h-1-y)*w+x),scale=exposure*Math.pow(2,scan[3*w+x]-136);
   for(let c=0;c<3;c++){
    const f=scan[c*w+x]*scale;
    rgba[j+c]=255*Math.pow(f/(f+.66),.48)
   }
   rgba[j+3]=255
  }
 }
 const tex=new THREE.DataTexture(rgba,w,h);
 tex.colorSpace=THREE.SRGBColorSpace;tex.magFilter=tex.minFilter=THREE.LinearFilter;
 tex.needsUpdate=true;
 return tex
}

function scenery(scene,style,render,rand){
 const T=THREE,night=style===0,materials=[],textures=[];
 let active=true;
 const dome=new T.Mesh(new T.SphereGeometry(780,64,32),new T.MeshBasicMaterial({side:T.BackSide,fog:false,depthWrite:false}));
 dome.scale.x=-1;dome.visible=false;dome.renderOrder=-2;scene.add(dome);
 const file=['qwantani_night_puresky','qwantani_dusk_1_puresky','kloofendal_48d_partly_cloudy_puresky'][style];
 fetch('materials/'+file+'.hdr').then(r=>r.arrayBuffer()).then(buf=>{
  if(!active)return;
  const sky=readSky(buf,style);textures.push(sky);dome.material.map=sky;
  dome.material.needsUpdate=true;dome.visible=true;render()
 }).catch(()=>{}); // The colour gradient remains available.
 function canvas(w,h){
  const c=document.createElement('canvas');c.width=w;c.height=h;return c.getContext('2d')
 }
 function texture(image){
  const t=new T.CanvasTexture(image);t.wrapS=t.wrapT=T.RepeatWrapping;
  t.colorSpace=T.SRGBColorSpace;t.anisotropy=4;textures.push(t);return t
 }
 function material(options){
  const m=new T.MeshLambertMaterial({side:T.DoubleSide,vertexColors:true,...options});materials.push(m);return m
 }
 function load(file,done){
  const img=new Image();
  img.onload=()=>{if(active){done(img);render()}};
  img.src='materials/'+file+'.jpg'
 }
 function paving(file,scale,fallback){
  const mat=material({color:fallback});
  mat.userData.scale=scale;
  load(file,img=>{
   mat.map=texture(img);
   mat.color.set(file==='grass_ground'?0xcaffc1:0xffffff);
   mat.needsUpdate=true
  });
  return mat
 }
 const asphalt=paving('asphalt_02',5,0x67696b),grass=paving('grass_ground',4,0x58874b);
 const masonry=material({});
 masonry.userData.masonry=true;
 load('brick_wall_001',img=>{
  const c=canvas(512,512);c.fillStyle='#fff';c.fillRect(0,0,512,512);
  c.globalAlpha=.48;c.drawImage(img,0,0,512,512);
  masonry.map=texture(c.canvas);masonry.needsUpdate=true;render()
 });
 const sidewalk=paving('rectangular_paving',4.5,0x9d9a95);
 function cladding(file,glass){
  const c=canvas(1024,1024),map=texture(c.canvas);
  const draw=img=>{
   c.fillStyle='#bcb8b4';c.fillRect(0,0,1024,1024);
   if(img)for(let y=0;y<2;y++)for(let x=0;x<2;x++)c.drawImage(img,512*x,512*y,512,512);
   for(let i=0;i<16;i++){
    c.save();c.translate(i%4*256,Math.floor(i/4)*256);
    const lit=night&&rand(i)<.32;
    const x=glass?4:45,y=glass?4:34,w=256-2*x,h=glass?212:160;
    const g=c.createLinearGradient(0,y,0,y+h);
    g.addColorStop(0,lit?'#fffbd9':night?'#44556c':'#a7c7d7');
    g.addColorStop(.52,lit?'#fdda8c':night?'#32384b':'#597384');
    g.addColorStop(1,lit?'#d89d63':night?'#101b33':'#304554');
    c.fillStyle='#131b25';c.fillRect(x-4,y-4,w+8,h+8);
    c.fillStyle=g;c.fillRect(x,y,w,h);
    c.fillStyle='#16282e70';
    for(let n=0;n<8;n++){
     const a=rand(i*89+n),dy=h*(.24+.52*a);
     c.fillRect(x+n*w/8,y+dy,w/8+.6,h-dy)
    }
    if(rand(i+33)>.53){
     const shade=rand(i+27)*h*.64+6;
     c.fillStyle='#e2d9bf9f';c.fillRect(x,y,w,shade);
     c.fillStyle='#534d5055';for(let j=1;j<shade;j+=5)c.fillRect(x,y+j,w,2)
    }
    c.fillStyle=glass?'#324250':'#dbcfc1';
    for(let n=1;n<3;n++)c.fillRect(x+w*n/3-3,y,6,h);
    c.fillRect(x,y+h*.29,w,6);
    c.fillStyle='#14191b91';c.fillRect(x,y,w,12);c.fillRect(x,y,10,h);
    c.fillStyle='#10152455';c.fillRect(x-9,y+h+9,w+18,12);
    c.fillStyle=glass?'#253848':'#ccc6b8';c.fillRect(x-9,y+h+4,w+18,6);
    c.fillStyle='#1d172240';c.fillRect(0,0,256,7);c.restore()
   }
   map.needsUpdate=true
  };
  draw(null);load(file,draw);
  return material({map})
 }
 // A cutout canopy is shared by all crossed tree crowns. Draw its fine
 // branches and leaf clusters once, never during the animation loop.
 function crown(){
  const c=canvas(512,512);
  let seed=25;
  function branch(x,y,angle,length,level){
   const endX=x+Math.sin(angle)*length,endY=y-Math.cos(angle)*length;
   c.strokeStyle=level>3?'#44392f':'#615642';
   c.lineWidth=.85+level*level*.51;c.beginPath();c.moveTo(x,y);c.lineTo(endX,endY);c.stroke();
   if(level>0){
    for(let j=-1;j<2;j++)branch(endX,endY,angle*.78+j*(.34+rand(seed++)*.58)+(rand(seed++)-.5)*.54,length*(.63+rand(seed++)*.17),level-1)
   }else{
    const bright=clamp(1-endY/390+(rand(seed++)-.5)*.45,0,1);
    for(let j=0;j<45;j++){
     const a=rand(seed++)*Math.PI*2,r=rand(seed++)*23;
     const l=12+bright*26+rand(seed++)*11;
     c.fillStyle='hsl('+(77+rand(seed++)*21)+',38%,'+l+'%)';
     c.beginPath();c.ellipse(endX+Math.cos(a)*r,endY+Math.sin(a)*r,3+rand(seed++)*5,2+rand(seed++)*4,a,0,Math.PI*2);c.fill()
    }
   }
  }
  branch(256,520,0,135,6);
  const tex=texture(c.canvas);tex.wrapT=tex.wrapS=T.ClampToEdgeWrapping;
  return material({map:tex,alphaTest:.42})
 }
 return {dome,masonry,grass,sidewalk,asphalt,tree:crown(),loft:cladding('brick_wall_001',false),
  tower:cladding('concrete_tile_facade',true),
  close(){active=false;dome.geometry.dispose();dome.material.dispose();textures.forEach(t=>t.dispose());materials.forEach(m=>m.dispose())}}
}

// The open steel structure at Champ de Mars cannot be represented by
// extruding its four building footprints. Build beams in a local square frame.
function parisTower(out,x,z,tone){
 const c=Math.cos(.672),s=Math.sin(.672);
 const iron=tone('#685345'),rail=tone('#392f2a'),lit=tone('#957a61');
 function v(a,h,b){return new THREE.Vector3(x+a*c-b*s,h,z+a*s+b*c)}
 function vertex(p,color){out.point([p.x,p.z],p.y,color)}
 function bar(a,b,width,color=iron){
  const u=b.clone().sub(a).normalize(),p=new THREE.Vector3(0,1,0);
  if(Math.abs(u.y)>.9)p.set(1,0,0);
  p.cross(u).normalize().multiplyScalar(width/2);
  const q=u.clone().cross(p);
  for(const d of [p,q]){
   const A=a.clone().add(d),B=b.clone().add(d),C=b.clone().sub(d),D=a.clone().sub(d);
   for(const w of [A,B,C,A,C,D])vertex(w,color)
  }
 }
 for(const i of [-1,1])for(const j of [-1,1]){
  const levels=[[0,51,10],[14,45,9],[30,39,8],[44,34,7],[57,29,6],[76,23,5.5],[96,18,5],[115,13.2,4.7],[142,9.3,4.3],[170,6.6,3.8],[204,5,3.4],[244,4,3.2],[276,3.6,3.1]];
  for(let k=1;k<levels.length;k++){
   const [h1,r1,w1]=levels[k-1],[h2,r2,w2]=levels[k];
   const count=Math.ceil((h2-h1)/6);
   for(let side=0;side<4;side++){
    function corner(n,h,r,w){
     return v(i*(r+([1,1,-1,-1][n%4]*w)),h,j*(r+([1,-1,-1,1][n%4]*w)))
    }
    const a=corner(side,h1,r1,w1),b=corner(side,h2,r2,w2);
    const d=corner(side+1,h1,r1,w1),e=corner(side+1,h2,r2,w2);
    bar(a,b,w1*.18,rail);
    for(let n=0;n<count;n++){
     const l=a.clone().lerp(b,n/count),r=d.clone().lerp(e,n/count);
     bar(l,r,.39);bar(l,d.clone().lerp(e,(n+1)/count),.34,lit);bar(r,a.clone().lerp(b,(n+1)/count),.33,rail)
    }
   }
  }
 }
 for(let side=0;side<4;side++){
  const p=(a,h,b)=>[v(a,h,b),v(b,h,-a),v(-a,h,-b),v(-b,h,a)][side];
  for(let j=0;j<20;j++){
   const a=j/10-1,b=a+.1,y=f=>53-22*f*f;
   bar(p(40*a,y(a),34),p(40*b,y(b),34),2.6,rail);
   bar(p(a*40,y(a),34),p(b*40,57,34),.6)
  }
  for(const [w,h,d] of [[37,57,4.2],[20,115,5],[9,277,8],[6,287,8],[4,295,5]]){
   bar(p(-w,h,w),p(w,h,w),d,rail);
   bar(p(-w,h+d*.4,w),p(w,h+d*.4,w),1,lit);
   bar(p(-w,h+d*.6,w),p(w,h+d*.6,w),.57,rail)
  }
 }
 bar(v(0,277,0),v(0,309,0),4,rail);bar(v(0,309,0),v(0,330,0),1.6,lit)
}
