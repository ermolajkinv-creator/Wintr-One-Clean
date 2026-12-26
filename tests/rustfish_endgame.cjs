// Run with Node. All legal positions are checked, including the drawing replies.
'use strict';
const fs = require('node:fs');
const path = require('node:path');
const assert = require('node:assert/strict');
const vm = require('node:vm');
const read = file => fs.readFileSync(path.resolve(__dirname, '../app/src/main/assets/rustfish', file + '.js'), 'utf8');
const {Endgame:E, Curriculum:chapters, SchoolRules:rules, SchoolPositions:tasks} =
  vm.runInNewContext(['endgame','lessons','positions'].map(read).join('\n')+
    '\n;({Endgame,Curriculum,SchoolRules,SchoolPositions})');
for (const chapter of chapters) {
  for (const [id, , , , , setup] of chapter.list) {
    if (!setup) {
      assert(rules[id] && tasks[id].legal.length && Object.keys(tasks[id].answers).length);
      continue;
    }
    const e=E.table(chapter.icon);
    let p=setup.split(' ').map(E.parse), line=[];
    while (p) {
      const q=e.best(p);
      assert(q && e.value(p)>0 && e.value(q,true)===e.value(p)-1);
      const b=e.defend(q);
      line.push(E.move(p,q));
      if (b) {
        assert.equal(e.value(b),e.value(p)-2);
        line.push(E.move(q,b));
      } else {
        assert(e.check(q));
      }
      p=b;
    }
    console.log(id, line.join(' '));
  }
}
for (const piece of ['R','Q']) {
  const e=E.table(piece);
  let white=0, black=0, draws=0, max=0;
  for(let w=0;w<64;w++)for(let r=0;r<64;r++)for(let b=0;b<64;b++) {
    if (w===r || b===r || E.near(b,w)) continue;
    const p=[w,r,b];
    const reply=e.defend(p);
    const v=e.value(p,true);
    if (!reply) assert.equal(v,e.check(p)?0:-1);
    else if (reply[1]===-1) {
      assert.equal(v,-1);
      assert.equal(Object.keys(E.render(reply,piece)).length,2);
    } else {
      assert.equal(v,e.value(reply)+1);
    }
    if (v===-1) draws++;
    black++;
    if (e.check(p)) continue;
    const d=e.value(p);
    assert(d>0 && d%2===1, 'White to play must win');
    const best=e.best(p);
    assert(best && e.value(best,true)===d-1);
    for(const q of e.moves(p)) {
      const next=e.value(q,true);
      assert(next<0||next>=d-1);
    }
    max=Math.max(max,d);
    white++;
  }
  assert.equal((max+1)/2,piece==='R'?16:10);
  console.log('PASS', piece, {white, black, draws, max});
}
