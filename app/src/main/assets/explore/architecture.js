'use strict';
// Local interpretation of the Resurrection Church in Tezino. Form and colours
// reference A. Savin's street/aerial photos, dimensions are approximate.
const churchLocation={lat:57.19598,lon:41.90394};
const vichugaStart={lat:57.195478,lon:41.904793,bearing:316,name:'Вичуга',zoom:16.5};
function redChurch(out,x,z,tone,masonry){
 const pi=Math.PI,tau=2*pi;
 const brick=tone('#a44c37'),light=tone('#c77859'),burnt=tone('#783329'),shadow=tone('#452c2d');
 const glass=tone('#2b3542'),roof=tone('#9a4544'),trim=tone('#f6d5aa'),stone=tone('#9c9284');
 const gold=tone('#ffd46a'),sun=tone('#fff1af'),brass=tone('#b77825');
 function v(p,c){
  const part=(c===brick||c===burnt||c===light)?masonry:out;
  part.point([x+p[0]-.066*p[1],z+p[1]+.066*p[0]],p[2],c)
 }
 function face(a,b,c,d,col){v(a,col);v(b,col);v(c,col);v(c,col);v(d,col);v(a,col)}
 function slab(a,b,h,w,d,l,col){
  const k=[a-w/2,b-d/2,h],m=[a+w/2,b-d/2,h],n=[a+w/2,b+d/2,h],p=[a-w/2,b+d/2,h];
  const base=[k,m,n,p],top=base.map(t=>[t[0],t[1],h+l]);
  for(let i=0;i<4;i++){let j=(i+1)%4;face(base[i],base[j],top[j],top[i],col)}
  face(...top,col)
 }
 function tier(a,b,h,r,top,l,c,sides=20){
  const p=(u,r,y)=>[a+Math.cos(u)*r,b+Math.sin(u)*r,y];
  for(let i=0;i<sides;i++){
   let u=tau*(i-.5)/sides,w=tau*(i+.5)/sides;
   face(p(u,r,h),p(w,r,h),p(w,top,h+l),p(u,top,h+l),c)
  }
 }
 function arch(a,b,rotation,w,h,foot,c,rim){
  const cs=Math.cos(rotation),sn=Math.sin(rotation);
  const p=(u,y,v)=>[a+u*cs-v*sn,b+v*cs+u*sn,foot+y];
  const r=w/2,t=h-r;
  face(p(-r,0,0),p(r,0,0),p(r,t,0),p(-r,t,0),c);
  for(const s of [-1,1])face(p(r*s,0,.03),p(r*s*1.14,0,.03),p(r*s*1.14,t,.03),p(r*s,t,.03),rim);
  const arc=(i,f,y)=>p(Math.cos(i*pi/10)*r*f,t+Math.sin(i*pi/10)*r*f,y);
  for(let i=0;i<10;i++){
   v(p(0,t,0),c);v(arc(i,1,0),c);v(arc(i+1,1,0),c);
   face(arc(i,1,.03),arc(i+1,1,.03),arc(i+1,1.14,.03),arc(i,1.14,.03),rim)
  }
 }
 function bulb(a,b,h,r){
  const profile=[[0,.67,brass],[.18,.92,gold],[.52,1,gold],[.86,.90,sun],[1.17,.54,gold],[1.48,.13,gold],[1.73,.025,brass]];
  for(let i=1;i<profile.length;i++){
   const prev=profile[i-1],cur=profile[i];tier(a,b,h+r*prev[0],r*prev[1],r*cur[1],r*(cur[0]-prev[0]),cur[2],28)
  }
  slab(a,b,h+r*1.61,.12,.12,r*.88,gold);
  for(const u of [.37,.60])slab(a,b,h+(1.62+u)*r,r*(u>.5?.34:.60),.13,.14,gold)
 }
 function drum(a,b,h,r,l){
  tier(a,b,h,r,r,l,brick,16);
  for(let i=0;i<8;i++){
   const t=i*pi/4;
   arch(a-r*Math.sin(t),b+r*Math.cos(t),t,r*.32,l*.65,h+l*.14,glass,light)
  }
  for(const y of [.04,.87,.94])tier(a,b,h+y*l,r*1.05,r*1.07,.24,light,16);
  tier(a,b,h+l,r*1.15,r*.83,.64,burnt,16);bulb(a,b,h+l+.64,r*1.09)
 }
 // Front wall with an open gate opposite the south entrance.
 const iron=tone('#32383d');
 for(let i=-6;i<=4;i++){
  const u=5.5+i*5;
  slab(u,18,-1,.54,.54,3.2,brick);
  slab(u,18,2.2,.71,.71,.18,stone);
  if(i===-1||i===4)continue;
  slab(u+2.5,18,-1,5,.3,1.4,burnt);
  for(const h of [.59,1.68])slab(u+2.5,18,h,5,.08,.08,iron);
  for(let j=1;j<16;j++)slab(u+j*.3125,18,.4,.05,.05,1.57,iron)
 }
 slab(-4,0,-1.15,55,34,1.26,stone);
 slab(3,0,.1,25,24,17.4,brick);
 for(let i=-1;i<=1;i++){
  const a=3+i*8;
  for(let j=0;j<14;j++){
   const p=(k,b)=>[a+4.18*Math.cos(pi*k/14),b,17.45+4.3*Math.sin(pi*k/14)];
   face(p(j,-12.3),p(j+1,-12.3),p(j+1,12.3),p(j,12.3),roof)
  }
  for(const s of [-1,1]){
   arch(a,12.12*s,s===1?0:pi,7.66,5.1,16.5,brick,trim);
   for(const dx of [-1,0,1])arch(a+dx*1.64,12.22*s,s===1?0:pi,1,5.6,10.5,glass,light);
   for(const dx of [-1,1])slab(a+dx*3.8,12.1*s,0,.56,.65,17.8,burnt);
   if(i===0){
    arch(a,12.18*s,s===1?0:pi,5.4,9,.2,light,burnt);
    arch(a,12.25*s,s===1?0:pi,3.8,7.8,.2,shadow,trim);
    slab(a,12.65*s,.1,6,2,.48,stone)
   }else for(const dx of [-1,1])arch(a+dx*1.28,12.12*s,s===1?0:pi,1.25,4.6,2.25,glass,burnt)
  }
  const b=i*7.7;
  tier(15,b,0,4.02,4.02,11.8,brick);tier(15,b,11.8,4.2,4.2,.35,light);tier(15,b,12.15,4.2,.2,4,roof);
  for(const angle of [-.65,0,.65])arch(15+4.04*Math.cos(angle),b+4.04*Math.sin(angle),angle-pi/2,1.03,5.4,3.7,glass,light)
 }
 for(const h of [.9,9.3,17])slab(3,0,h,25.6,24.6,.33,light);
 for(const a of [-5,11])for(const b of [-7.75,7.75])drum(a,b,20.35,2.85,6.1);
 drum(3,0,20,4.55,9.2);
 slab(-13.5,0,.1,9,10,10.6,brick);slab(-13.5,0,10.7,9,10,1,roof);
 const a=-23;
 slab(a,0,0,10.8,10.8,22,brick);
 for(let i=0;i<4;i++){
  let t=i*pi/2;
  for(const dx of [-2,2])arch(a+dx*Math.cos(t)-5.46*Math.sin(t),dx*Math.sin(t)+5.46*Math.cos(t),t,1.62,8,11,glass,light);
  arch(a-5.49*Math.sin(t),5.49*Math.cos(t),t,4,8.5,.3,shadow,light)
 }
 for(const h of [1,9.8,20.5,21.3])slab(a,0,h,11.4,11.4,.42,light);
 for(const [h,r,l] of [[22,5.4,8.4],[30.4,4.25,9.5],[39.9,3.1,8.5],[48.4,2.25,7.3]]){
  tier(a,0,h,r,r,l,brick,8);
  for(let i=0;i<8;i++){
   const t=i*pi/4;
   arch(a-r*.94*Math.sin(t),r*.94*Math.cos(t),t,r*.43,l*.75,h+.6,shadow,light)
  }
  tier(a,0,h+l-.5,r*1.12,r*1.12,.5,light,8);
  tier(a,0,h+l,r*1.12,r*.69,1.5,burnt,8)
 }
 bulb(a,0,56.6,2.92)
}

// A vector-tile feature can contain a whole neighbourhood. Keep inner rings
// with their own exterior and decide all finishes per footprint.
function footprints(rings){
 const groups=[];let winding=0;
 for(const ring of rings){
  if(ring.length<4)continue;
  let area=0;
  for(let i=1;i<ring.length;i++)area+=ring[i-1][0]*ring[i][1]-ring[i][0]*ring[i-1][1];
  if(Math.abs(area)<1)continue;
  if(!winding)winding=Math.sign(area);
  if(winding===Math.sign(area))groups.push([ring.slice(0,-1)]);
  else groups[groups.length-1].push(ring.slice(0,-1))
 }
 return groups
}
function roofFrame(r){
 let longest=0,dx=0,dz=0,x=0,z=0;
 for(let i=0;i<r.length;i++){
  const a=r[i],b=r[(i+1)%r.length],l=Math.hypot(a[0]-b[0],a[1]-b[1]);
  if(l>longest){longest=l;dx=(a[0]-b[0])/l;dz=(a[1]-b[1])/l}
  x+=a[0];z+=a[1]
 }
 x/=r.length;z/=r.length;
 const radius=Math.max(...r.map(p=>Math.hypot(p[0]-x,p[1]-z)));
 let half=0,rect=r.length===4&&longest>=4&&longest<36;
 if(rect){
  for(const a of r){
   const u=(a[0]-x)*dx+(a[1]-z)*dz,v=(a[1]-z)*dx-(a[0]-x)*dz;
   if(Math.abs(Math.abs(u)-longest/2)>.65)rect=false;
   half=Math.max(half,Math.abs(v))
  }
 }
 return {x,z,radius,rect:rect&&half>=1.8&&half<10,dx,dz,half,longest}
}
function cottageRoof(out,box,eave,seed,tone){
 const {x,z,dx,dz,half,longest}=box;
 const w=longest*.5+.34,d=half+.31,r=eave+Math.min(3,d*(.43+.08*(seed%3)));
 const roof=tone(['#5e7779','#915042','#596373','#647873','#906057','#49615d','#776960'][seed%7]);
 const fascia=tone('#cfc3aa'),dark=tone('#3f3431');
 const p=(u,v)=>[x+dx*u-dz*v,z+dz*u+dx*v];
 const ridge=w-Math.min(w*.75,d*.84);
 function face(a,h,b,j,c,k,col){out.point(a,h,col);out.point(b,j,col);out.point(c,k,col)}
 for(const s of [-1,1]){
  const a=p(-w,s*d),b=p(w,s*d),c=p(ridge,0),q=p(-ridge,0);
  face(a,eave,b,eave,c,r,roof);face(a,eave,c,r,q,r,roof);
  face(p(s*w,-d),eave,p(s*w,d),eave,p(s*ridge,0),r,roof);
  for(const [a,b] of [[p(-w,s*d),p(w,s*d)],[p(s*w,-d),p(s*w,d)]]){
   out.wall(a,b,eave-.29,eave-.13,dark);
   out.wall(a,b,eave-.13,eave+.025,fascia)
  }
 }
 if(seed%4!==1){
  const u=ridge*.45,v=half*.36;
  const ring=[p(u,v),p(u+.52,v),p(u+.52,v+.49),p(u,v+.49)];
  for(let i=0;i<4;i++){
   const a=ring[i],b=ring[(i+1)%4];
   out.wall(a,b,eave,r+.6,tone('#854e3d'));out.wall(a,b,r+.6,r+.75,dark)
  }
  out.quad(...ring,r+.75,dark)
 }
}
