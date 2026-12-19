'use strict';
// AWS Terrain Tiles, Terrarium elevation encoding. Keep a small window of
// undecimated height samples, smoothing trees and buildings from the DEM.
const terrainTiles=new Map();
function readHeightTile(x,y){
 x=(x+4096)%4096;
 const key='terrain/12_'+x+'_'+y+'.png';
 if(terrainTiles.has(key))return terrainTiles.get(key);
 const pending=(async()=>{
  const url=BUNDLED_RELIEF.includes(key)?key:'https://s3.amazonaws.com/elevation-tiles-prod/terrarium/12/'+x+'/'+y+'.png';
  const r=await fetch(url,{credentials:'omit',signal:deadline(6500)});
  if(!r.ok)throw Error('No relief');
  const img=new Image(),src=URL.createObjectURL(await r.blob());
  try{
   await new Promise((ok,no)=>{img.onload=ok;img.onerror=no;img.src=src});
   if(img.width!==256||img.height!==256)throw Error('Bad height field');
   const c=document.createElement('canvas');c.width=c.height=256;
   const ctx=c.getContext('2d');ctx.drawImage(img,0,0);
   const p=ctx.getImageData(0,0,256,256).data,a=new Float32Array(65536);
   for(let i=0;i<a.length;i++)a[i]=p[4*i]*256+p[4*i+1]+p[4*i+2]/256-32768;
   return a
  }finally{URL.revokeObjectURL(src)}
 })().catch(()=>{terrainTiles.delete(key);return null});
 terrainTiles.set(key,pending);
 if(terrainTiles.size>12)terrainTiles.delete(terrainTiles.keys().next().value);
 return pending
}
async function reliefAt(origin,metres,center){
 const tiles=new Map(),jobs=[],scale=64/metres;
 const x0=origin.x*64-.5,y0=origin.y*64-.5,step=64;
 const cx=x0+center.x*scale,cy=y0+center.z*scale,r=920*scale+4;
 for(let y=Math.max(0,Math.floor((cy-r)/256));y<=Math.min(4095,Math.floor((cy+r)/256));y++){
  for(let x=Math.floor((cx-r)/256);x<=Math.floor((cx+r)/256);x++){
   jobs.push(readHeightTile(x,y).then(grid=>{if(grid)tiles.set(y*4096+x,grid)}))
  }
 }
 await Promise.all(jobs);
 if(!tiles.has(Math.floor(cy/256)*4096+Math.floor(cx/256)))return null;
 function sample(x,y){
  let sum=0,w=0;
  for(let i=Math.ceil(x-3);i<x+3;i++)for(let j=Math.ceil(y-3);j<y+3;j++){
   const grid=tiles.get(Math.floor(j/256)*4096+Math.floor(i/256));if(!grid)continue;
   const f=(3-Math.abs(x-i))*(3-Math.abs(y-j));
   sum+=grid[(j&255)*256+(i&255)]*f;w+=f
  }
  return w?sum/w:null
 }
 const base=sample(cx,cy),u0=Math.floor(center.x/step)-14,v0=Math.floor(center.z/step)-14;
 if(base==null)return null;
 const n=30,h=new Float32Array(n*n);
 for(let j=0;j<n;j++)for(let i=0;i<n;i++){
  const a=sample(x0+(u0+i)*step*scale,y0+(v0+j)*step*scale);
  h[j*n+i]=a==null?0:a-base
 }
 return (x,z)=>{
  const u=clamp(x/step-u0,0,n-1.0001),v=clamp(z/step-v0,0,n-1.0001);
  const a=Math.floor(u),b=Math.floor(v),i=a+b*n;
  const dx=u-a,dz=v-b;
  return (h[i]*(1-dx)+h[i+1]*dx)*(1-dz)+(h[i+n]*(1-dx)+h[i+n+1]*dx)*dz
 }
}
