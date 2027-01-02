const assert=require('node:assert/strict');
const V=require('../app/src/main/assets/rustfish/variant');
function position(pieces,rights=[]){
 const s=V.start();s.b.fill('');Object.assign(s.b,pieces);s.rights=rights;return s
}
function play(s,i,j,promote){
 const m=V.legal(s).find(x=>x.i===i&&x.j===j&&x.promote===promote);
 assert(m,JSON.stringify({i,j,promote}));return V.move(s,m)
}
const s=V.start();
assert.equal(V.legal(s).length,28);
assert.equal(V.legal(s).reduce((a,m)=>a+V.legal(V.move(s,m)).length,0),784);
assert.equal(play(s,72,53).b[53],'A');
assert.equal(play(s,77,56).b[56],'C');
const center=position({5:'k',75:'K',44:'C'});
assert.equal(play(center,44,40).b[40],'C');
center.b[44]='A';
assert.equal(play(center,44,22).b[22],'A');
assert(!V.legal(center).some(x=>x.i===44&&x.j===40));
const castle=position({5:'k',70:'R',75:'K',79:'R'},[70,79]);
assert.equal(play(castle,75,78).b[77],'R');
assert.equal(play(castle,75,72).b[73],'R');
castle.b[6]='r';assert(!V.legal(castle).some(x=>x.j===78&&x.i===75));
const ep=position({5:'k',75:'K',64:'P',43:'p'});
const taken=play(play(ep,64,44),43,54);
assert.equal(taken.b[44],'');assert.equal(taken.b[54],'p');
const prom=position({5:'k',75:'K',10:'P'});
assert.equal(V.legal(prom).filter(m=>m.promote).length,6);
assert.equal(play(prom,10,0,'C').b[0],'C');
for(const [queen,outcome] of [[61,'Мат'],[51,'Пат']]){
 const last=position({70:'K',52:'k',[queen]:'q'});
 assert(V.result(last,V.legal(last),[]).startsWith(outcome))
}
assert.equal(V.result(s,V.legal(s),['a','b','a','b','a']),'Ничья');
console.log('Rules OK');
