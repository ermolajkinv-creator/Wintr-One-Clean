// 10×8. A = archbishop, C = chancellor. Uppercase plays towards rank 8.
const Variant=(()=>{
 const home='RNABQKBCNR', value={p:100,n:320,b:330,r:500,q:900,a:720,c:810,k:0};
 const side=p=>p && p===p.toUpperCase()?1:-1;
 const square=i=>'abcdefghij'[i%10]+(8-Math.floor(i/10));
 const pos=(x,y)=>x<0||x>=10||y<0||y>=8?-1:y*10+x;
 const straight=[[1,0],[-1,0],[0,1],[0,-1]], diagonal=[[1,1],[1,-1],[-1,1],[-1,-1]];
 const jumps=diagonal.flatMap(([x,y])=>[[x*2,y],[x,y*2]]);
 function start(){
  return {b:[...home.toLowerCase()+'p'.repeat(10)+' '.repeat(40)+'P'.repeat(10)+home].map(p=>p.trim()),turn:1,ep:-1,rights:[0,9,70,79],quiet:0}
 }
 function targets(s,i,attack){
  const b=s.b,p=b[i],t=p.toLowerCase(),d=side(p),x=i%10,y=Math.floor(i/10),out=[];
  function add(j){
   if(j<0)return false;
   if(!b[j]||side(b[j])!==d)out.push(j);
   return !b[j]
  }
  if(t==='p'){
   for(const dx of [-1,1]){
    const j=pos(x+dx,y-d);
    if(j>=0&&(attack||b[j]||j===s.ep))add(j)
   }
   if(!attack&&add(pos(x,y-d))&&y===(d===1?6:1))add(pos(x,y-2*d));
   return out
  }
  if('nac'.includes(t))for(const [dx,dy] of jumps)add(pos(x+dx,y+dy));
  function ray(dirs){
   for(const [dx,dy] of dirs)for(let k=1;k<=10;k++){
    if(!add(pos(x+dx*k,y+dy*k))||t==='k')break
   }
  }
  if('rqck'.includes(t))ray(straight);
  if('bqak'.includes(t))ray(diagonal);
  return out
 }
 function attacked(s,j,d){
  return s.b.some((p,i)=>p&&side(p)===d&&targets(s,i,true).includes(j))
 }
 function check(s){return attacked(s,s.b.indexOf(s.turn===1?'K':'k'),-s.turn)}
 function move(s,m){
  const {i,j,promote}=m,b=s.b.slice(),p=b[i],pawn=p.toLowerCase()==='p',king=p.toLowerCase()==='k';
  if(pawn&&j===s.ep)b[j+s.turn*10]='';
  if(king&&Math.abs(j-i)===3){
   const dir=Math.sign(j-i),r=i+(dir===1?4:-5);
   b[j-dir]=b[r];b[r]=''
  }
  b[j]=promote||p;b[i]='';
  return {b,turn:-s.turn,ep:pawn&&Math.abs(j-i)===20?(i+j)/2:-1,
   rights:s.rights.filter(r=>r!==i&&r!==j&&!(king&&Math.floor(r/10)===Math.floor(i/10))),
   quiet:pawn||s.b[j]?0:s.quiet+1}
 }
 function legal(s){
  const out=[],d=s.turn,king=s.b.indexOf(d===1?'K':'k');
  s.b.forEach((p,i)=>{
   if(!p||side(p)!==d)return;
   const dest=targets(s,i,false);
   if(i===king&&s.rights.length&&!check(s)){
    for(const dir of [-1,1]){
     const r=i+(dir===1?4:-5);
     if(!s.rights.includes(r))continue;
     let ok=true;
     for(let j=i+dir;j!==r;j+=dir)if(s.b[j]||attacked(s,j,-d)&&Math.abs(i-j)<3)ok=false;
     if(ok)dest.push(i+3*dir)
    }
   }
   for(const j of dest){
    const m={i,j};
    if(attacked(move(s,m),i===king?j:king,-d))continue;
    if(p.toLowerCase()==='p'&&(j<10||j>=70)){
     for(const promote of d===1?'QRBNAC':'qrbnac')out.push({i,j,promote})
    }else out.push(m)
   }
  });
  return out
 }
 function key(s){return s.b.map(p=>p||'.').join('')+s.turn+'/'+s.rights+'/'+(s.ep>=0&&legal(s).some(m=>m.j===s.ep&&s.b[m.i].toLowerCase()==='p')?s.ep:-1)}
 function result(s,moves,keys){
  if(!moves.length)return check(s)?'Мат · '+(s.turn===1?'чёрные':'белые')+' победили':'Пат · ничья';
  if(s.quiet>=100||keys.filter(k=>k===keys[keys.length-1]).length>=3)return 'Ничья';
  const rest=s.b.join('').replace(/[kK]/g,'');
  if(!rest||/^[bn]$/i.test(rest))return 'Ничья · мало фигур';
  return ''
 }
 // Two plies with an early cutoff. The classic Rustfish engine expects 64 squares.
 function choose(s,list){
  let best=-Infinity,choice;
  for(const m of list){
   const next=move(s,m),reply=legal(next);
   let score=reply.length?Infinity:check(next)?100000:0;
   for(const r of reply){
    const b=move(next,r).b;
    let v=0;
    for(let i=0;i<80;i++)if(b[i]){
     const t=b[i].toLowerCase(),center=8-Math.abs(i%10-4.5)-Math.abs(Math.floor(i/10)-3.5);
     v+=side(b[i])*s.turn*(value[t]+(t==='k'?0:center*3))
    }
    score=Math.min(score,v);
    if(score+2<best)break
   }
   score+=Math.random()*2;
   if(score>best){best=score;choice=m}
  }
  return choice
 }
 return {start,legal,move,check,key,result,choose,side,square}
})();
if(typeof module!=='undefined')module.exports=Variant;
