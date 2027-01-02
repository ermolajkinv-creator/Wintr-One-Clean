const assert=require('node:assert/strict');
const V=require('../app/src/main/assets/rustfish/variant');
function position(pieces,rights=[]){
 const s=V.start(false);s.b.fill('');Object.assign(s.b,pieces);s.rights=rights;return s
}
function play(s,i,j,promote){
 const m=V.legal(s).find(x=>x.i===i&&x.j===j&&x.promote===promote);
 assert(m,JSON.stringify({i,j,promote}));return V.move(s,m)
}
const s=V.start(false);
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
const expanded=V.start();
const can=(board,i,j)=>V.legal(board).some(m=>m.i===i&&m.j===j);
assert.equal(play(expanded,71,11).b[11],'T');
assert.equal(play(expanded,78,56).b[56],'H');
const exchanged=play(expanded,64,74);
assert.equal(exchanged.b[64],'Q');
assert.equal(exchanged.b[74],'M');
assert.equal(exchanged.quiet,1);
assert(!can(expanded,64,75));
const tower=position({5:'k',75:'K',40:'T',46:'r'});
assert(!can(tower,40,46));
assert(can(tower,40,45));
tower.b[42]='P';
assert(can(tower,40,46));
assert(!can(tower,40,44));
tower.b[44]='p';
assert(!can(tower,40,46));
assert(can(tower,40,44));
const line=position({5:'k',75:'K',15:'t'});
assert(!V.check(line));
line.b[35]='P';assert(V.check(line));
line.b[55]='N';assert(!V.check(line));
assert(!can(line,55,34)); // Removing a second screen exposes our king.
const leap=position({5:'k',75:'K',60:'H',33:'p',24:'n'});
assert(can(leap,60,24));
assert(!can(leap,60,33)&&!can(leap,60,15));
assert.equal(play(leap,60,24).b[33],'p');
assert(V.check(position({5:'k',75:'K',31:'h',64:'p'})));
const exchange=position({5:'k',75:'K',70:'R',71:'M',61:'P'},[70]);
assert(!can(exchange,71,61));
assert.deepEqual(play(exchange,71,70).rights,[]);
prom.powers=true;
assert.equal(V.legal(prom).filter(m=>m.i===10).length,9);
for(const t of 'THM')assert.equal(play(prom,10,0,t).b[0],t);
console.log('Abilities OK');
for(const turn of [1,-1]){
 const from=turn===1?63:13,step=-10*turn;
 const pawn=turn===1?'P':'p',enemy=turn===1?'r':'R';
 const board=position({5:'k',75:'K',[from]:pawn});
 board.turn=turn;
 const one=from+step,two=one+step;
 assert(can(board,from,one)&&can(board,from,two));
 board.b[two]=enemy;
 assert(can(board,from,one)&&!can(board,from,two));
 board.b[two]='';
 board.b[one]=enemy;
 assert(!can(board,from,one)&&!can(board,from,two));
 board.b[one+1]=enemy;
 assert(can(board,from,one+1));
 board.b[one]=pawn;
 assert(!can(board,from,one)&&!can(board,from,two));
 const last=turn===1?3:73;
 const promotion=position({5:'k',75:'K',[last-step]:pawn,[last]:enemy,[last-1]:enemy});
 promotion.turn=turn;
 assert(!can(promotion,last-step,last)&&can(promotion,last-step,last-1));
}
console.log('Pawn captures OK');
