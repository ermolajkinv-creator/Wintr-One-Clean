'use strict';
const $=id=>document.getElementById(id);
const esc=s=>String(s).replace(/[&<>"']/g,x=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[x]));
function icon(k){
 const paths={
 target:'M21 12a9 9 0 1 1-9-9m4 9a4 4 0 1 1-4-4m0 4 6-6m0 0V3l3-2v3l-3 2 3 .3 2-3',
 list:'M8 5h13M8 12h13M8 19h13M3 5h.2M3 12h.2M3 19h.2',
 chat:'M9 19l-5 3v-6a9 9 0 1 1 5 3ZM8 10.5h.2m3.8 0h.2m3.8 0h.2',
 send:'M4 20L20 12 4 4 7 12zM7 12h13',
 stop:'M6 6h12v12H6z',
 back:'M19 12H4m7-7-7 7 7 7',x:'M5 5l14 14m0-14L5 19',plus:'M4 12h16M12 4v16',
 left:'M15 5l-7 7 7 7',right:'M9 5l7 7-7 7',undo:'M9 4l-6 6 6 6M4 10h10q7 0 7 9',
 bulb:'M9 17c0-3-4-4-4-9a7 7 0 0 1 14 0c0 5-4 6-4 9zM10 21h4',
 flip:'M3 9a9 9 0 0 1 16-3l1 2m0-5v5h-5M21 15A9 9 0 0 1 5 18l-1-2m0 5v-5h5',
 bot:'M5 7h14q2 0 2 2v9q0 2-2 2H5q-2 0-2-2V9q0-2 2-2M12 7V3m-1 0h2M8 12v2m8-2v2m-6 3h4',
 settings:'M3 6h9m5 0h4M3 12h3m5 0h10M3 18h10m5 0h3M17 6a2.5 2.5 0 1 1-5 0 2.5 2.5 0 1 1 5 0M11 12a2.5 2.5 0 1 1-5 0 2.5 2.5 0 1 1 5 0M18 18a2.5 2.5 0 1 1-5 0 2.5 2.5 0 1 1 5 0',
 more:'M4 12h.2m7.7 0h.2m7.7 0h.2',stats:'M4 20V10m6 10V4m6 16v-7m5 7V8',star:'M12 2q2 9 10 10-8 1-10 10Q11 14 2 12q9-2 10-10Z',
 sound:'M3 9h4l5-5v16l-5-5H3zM16 8q4 4 0 8m3-11q6 7 0 14',
 mute:'M3 9h4l5-5v16l-5-5H3zM16 9l6 6m0-6-6 6',
 human:'M17 8A5 5 0 1 1 7 8a5 5 0 0 1 10 0M3 21a9 7 0 0 1 18 0',
 save:'M5 3h14v18l-7-5-7 5z',gear:'M4 4h16v16H4zM8 8l4 4-4 4m5 0h4',
 check:'M4 12l5 5L20 6',pencil:'M4 16L17 3l4 4L8 20l-5 1zM14 6l4 4',
 photo:'M3 5h18v14H3zM3 17l6-6 4 4 3-3 5 5M16 8h.1'
 };
 return '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="'+(k==='more'?4:1.9)+'" stroke-linecap="round" stroke-linejoin="round"><path d="'+paths[k]+'"/></svg>'
}
document.querySelectorAll('[data-i]').forEach(n=>n.innerHTML=icon(n.dataset.i));
const roster=[
 ['Плюш','Медвежонок, учится ходить','#b5ddad','#b67748'],
 ['Тиша','Кот, играет с риском','#ffd29d','#e47544'],
 ['Сова','Замечает размены','#c6bcfa','#736296'],
 ['Буран','Белый медведь','#9ccfee','#fbf7f1'],
 ['Лис','Любит комбинации','#ffd2a9','#e86936'],
 ['Граф','Кот, клубный игрок','#a3dabf','#494955'],
 ['Филин','Высматривает ошибки','#f4bd99','#895136'],
 ['Полюс','Сильнейший Rustfish','#a7b6ff','#242b40']
].map(([name,note,bg,fur],i)=>({id:'r'+i,name,note,bg,fur,level:i+1}))
function portrait(bot){
 if(bot.photo&&/^data:image\/jpeg;base64,[A-Za-z0-9+/=]+$/.test(bot.photo))return '<span class="face"><img src="'+bot.photo+'" alt=""></span>';
 const base=roster[bot.level-1]||roster[0],{bg,fur}=base;
 const bear=[1,4].includes(base.level),owl=[3,7].includes(base.level);
 let ears=bear?'<circle cx="15" cy="21" r="10"/><circle cx="49" cy="21" r="10"/>':'<path d="M8 31L6 7L27 19H37L58 7L56 31Z"/>';
 if(base.level===5)ears='<path d="M12 32L4 2L27 17H37L60 2L52 32Z"/><path fill="#582c20" d="M4 2L16 10L8 16ZM60 2L48 10L56 16Z"/>';
 const face=owl?'<g fill="#fbe8bf"><circle cx="21" cy="32" r="12"/><circle cx="43" cy="32" r="12"/></g><path fill="#f69747" d="M26 40h12l-6 9z"/>':
 '<path d="M8 32q14-7 24 11 10-18 24-11Q49 59 32 59T8 32" fill="#ffefdb"/><path d="M26 40q6-3 12 0l-6 6Z" fill="#292638"/><path stroke="#292638" stroke-width="2" fill="none" d="M27 48q4 2 5-3 2 5 6 3"/>';
 return '<span class="face"><svg viewBox="0 0 64 64"><path fill="'+bg+'" d="M0 0h64v64H0z"/><path d="M6 67Q32 17 58 67" fill="#273447"/><g fill="'+fur+'">'+ears+'<ellipse cx="32" cy="35" rx="25" ry="23"/></g>'+face+
 [21,43].map(x=>'<circle cx="'+x+'" cy="32" r="'+(owl?7:4)+'" fill="#1d1928"/><circle cx="'+(x+1)+'" cy="30" r="1.5" fill="#fff"/>').join('')+'</svg></span>'
}
let audio;
function unlock(){
 try{if(!audio)audio=new (window.AudioContext||window.webkitAudioContext)();if(audio.state==='suspended')audio.resume()}catch(e){}
}
document.addEventListener('pointerdown',unlock,{passive:true});
function fx(kind){
 if(!audio||!sound)return;
 function note(freq,delay,duration,gain,type){
  const at=audio.currentTime+delay,osc=audio.createOscillator(),amp=audio.createGain();
  osc.type=type||'sine';osc.frequency.setValueAtTime(freq,at);osc.frequency.exponentialRampToValueAtTime(freq*(duration<.12?.45:.997),at+duration);
  amp.gain.setValueAtTime(.0001,at);amp.gain.exponentialRampToValueAtTime(gain,at+.004);amp.gain.exponentialRampToValueAtTime(.0001,at+duration);
  osc.connect(amp);amp.connect(audio.destination);osc.start(at);osc.stop(at+duration+.01)
 }
 if(kind==='end'||kind==='new'){(kind==='end'?[392,494,587,784]:[440,659]).forEach((f,i)=>note(f,i*.087,.32,.115));return}
 note(kind==='capture'?250:410,0,.088,.27,'triangle');note(1080,.003,.038,.084);
 if(kind==='capture'||kind==='castle')note(320,.067,.095,.23,'triangle');
 if(kind==='check')note(784,.09,.26,.12)
}
