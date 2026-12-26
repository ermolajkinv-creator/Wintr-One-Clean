'use strict';
// K+R vs K and K+Q vs K. The active piece type is solved lazily, offline.
// Index = white king, piece, black king (6 bits each), plus the side to move.
const Endgame=(()=>{
 const file=s=>s&7, rank=s=>s>>3;
 const cell=s=>'abcdefgh'[file(s)]+(rank(s)+1);
 const parse=t=>(t.charCodeAt(0)-97)+8*(+t[1]-1);
 const near=(a,b)=>Math.max(Math.abs(file(a)-file(b)),Math.abs(rank(a)-rank(b)))<=1;
 const board=Array.from({length:64},(_,i)=>i);
 const adj=board.map(a=>board.filter(b=>a!==b&&near(a,b)));
 const key=(w,r,b)=>(w<<12)|(r<<6)|b;
 const N=1<<18, tables={};

 function makeTable(piece){
  const rays=board.map(a=>board.filter(b=>a!==b&&(file(a)===file(b)||rank(a)===rank(b)||
   (piece==='Q'&&Math.abs(rank(a)-rank(b))===Math.abs(file(a)-file(b))))));
  // Cache line-of-sight for every pair of squares and single blocker.
  const sight=new Uint8Array(N);
  for(const a of board)for(const b of rays[a]){
   const step=8*Math.sign(rank(b)-rank(a))+Math.sign(file(b)-file(a));
   sight.fill(1,key(a,b,0),key(a,b,0)+64);
   for(let i=a+step;i!==b;i+=step)sight[key(a,b,i)]=0;
  }
  const attacks=(a,b,w)=>sight[key(a,b,w)];
  const dist=new Int8Array(N*2).fill(-1);
  function solve(){
   const left=new Uint8Array(N), queue=new Uint32Array(2*N);
   let end=0;
   // Checkmates are distance 0. Stalemate and capturing the piece stay draws.
   for(const w of board)for(const r of board)if(r!==w)for(const b of board)if(!near(b,w)&&b!==r){
    let n=0;
    for(const a of adj[b])if(!near(w,a)&&(a===r||!attacks(r,a,w)))n++;
    const i=key(w,r,b);
    left[i]=n;
    if(!n&&attacks(r,b,w)){dist[i+N]=0;queue[end++]=i+N}
   }
   // White needs one winning child. Black must be lost after every reply.
   for(let k=0;k<end;k++){
    const i=queue[k],w=i>>12&63,r=i>>6&63,b=i&63,d=dist[i]+1;
    if(i>=N){
     for(const a of adj[w])if(a!==r&&!near(a,b)&&!attacks(r,b,a)){
      const j=key(a,r,b);if(dist[j]<0){dist[j]=d;queue[end++]=j}
     }
     for(const a of rays[r])if(a!==w&&a!==b&&attacks(r,a,w)&&attacks(r,a,b)&&!attacks(a,b,w)){
      const j=key(w,a,b);if(dist[j]<0){dist[j]=d;queue[end++]=j}
     }
    }else{
     for(const a of adj[b])if(a!==r&&!near(a,w)){
      const j=key(w,r,a);
      if(--left[j]===0){dist[j+N]=d;queue[end++]=j+N}
     }
    }
   }
  }
  solve();
  const value=(p,black=false)=>p[1]<0?-1:dist[key(...p)+(black?N:0)];
  function moves([w,r,b]){
   const out=[];
   for(const a of adj[w])if(a!==r&&!near(a,b))out.push([a,r,b]);
   for(const a of rays[r])if(a!==w&&a!==b&&attacks(r,a,w)&&attacks(r,a,b))out.push([w,a,b]);
   return out;
  }
  function replies([w,r,b]){
   const out=[];
   for(const a of adj[b])if(!near(w,a)&&(a===r||!attacks(r,a,w)))out.push([w,a===r?-1:r,a]);
   return out;
  }
  const best=p=>moves(p).find(q=>value(q,true)===value(p)-1);
  const score=q=>value(q)<0?100:value(q);
  const defend=p=>replies(p).sort((a,b)=>score(b)-score(a))[0];
  const random=()=>{
   let p;
   do{p=board.slice(0,3).map(()=>Math.floor(Math.random()*64))}while(value(p)<5);
   return p
  };
  return {value,moves,replies,best,defend,random,check:([w,r,b])=>r>=0&&!!attacks(r,b,w)}
 }
 function move(p,q){
  const i=p[0]!==q[0]?0:p[2]!==q[2]?2:1;
  return cell(p[i])+cell(q[i])
 }
 function render([w,r,b],piece){
  const pos={[cell(w)]:'K',[cell(b)]:'k'};
  if(r>=0)pos[cell(r)]=piece;
  return pos;
 }
 const covered=([w,r,b])=>adj[b].filter(a=>a!==r&&near(w,a)).map(cell);
 return {table:piece=>tables[piece]||(tables[piece]=makeTable(piece)),cell,parse,near,move,render,covered}
})();
