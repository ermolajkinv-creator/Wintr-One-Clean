'use strict';
// The stick moves in the direction of view. A ground tap instead sets a world-space
// destination, so looking around does not turn the route while travelling there.
let finger=null;
function advance(east,north){
 const lat=clamp(pos.lat+north/111320,-85.05,85.05);
 pos.lon=wrap(pos.lon+east/(111320*Math.cos((pos.lat+lat)*.5*rad)));
 pos.lat=lat;stride+=Math.hypot(east,north)
}
function march(east,north){
 if(!walking||panel||!isFinite(east+north)||Math.hypot(east,north)<.15)return;
 stop();
 goal={east,north};
 $('walkSpot').hidden=false;
 if(street)street.mark(east,north);
 start()
}
function step(t){
 const dt=clamp((t-stepTime)/1000,0,.1);stepTime=t;
 let x=axis[0]+(+!!keys.d)-(+!!keys.a),y=axis[1]+(+!!keys.w)-(+!!keys.s);
 const norm=Math.hypot(x,y);
 motion=0;
 if(external||panel||(!goal&&norm<.05))return;
 const a=pos.bearing*rad;
 // 3D is continuous even at the boundary of the source tiles.
 const length=[1.8,7.2,36,180][speed]*dt;
 if(goal){
  const d=Math.hypot(goal.east,goal.north);
  const ratio=Math.min(1,length/d);
  const east=goal.east*ratio,north=goal.north*ratio;
  advance(east,north);goal.east-=east;goal.north-=north;
  $('walkSpot').textContent='Иду · '+Math.ceil(d)+' м   ×';
  if(ratio===1){move();stop();return}
 }else{
  const f=length/Math.max(1,norm);
  advance((x*Math.cos(a)+y*Math.sin(a))*f,(y*Math.cos(a)-x*Math.sin(a))*f)
 }
 move()
 if(goal||axis[2]||Object.keys(keys).length)motion=requestAnimationFrame(step)
}
function start(){if(!motion&&!panel&&!external){stepTime=performance.now();motion=requestAnimationFrame(step)}}
function stop(){
 keys={};finger=null;axis=[0,0];goal=null;
 $('walkSpot').hidden=true;$('knob').style.transform='';
 cancelAnimationFrame(motion);motion=0;
 if(street){street.mark();street.render()}put('pos',pos)
}
const stick=$('stick');
function joy(e){
 const r=stick.getBoundingClientRect(),x=e.clientX-r.left-r.width/2,y=e.clientY-r.top-r.height/2;
 const l=Math.max(r.width*.31,Math.hypot(x,y));
 axis=[x/l,-y/l,1];
 $('knob').style.transform='translate('+x*28/l+'px,'+y*28/l+'px)';start()
}
stick.onpointerdown=e=>{
 if(finger!==null)return;
 stop();finger=e.pointerId;stick.setPointerCapture(finger);joy(e)
};
stick.onpointermove=e=>{if(finger===e.pointerId)joy(e)};
stick.onlostpointercapture=stick.onpointerup=stick.onpointercancel=e=>{if(finger===e.pointerId)stop()};
window.addEventListener('keydown',e=>{
 if(e.key==='Escape')back();
 if(!panel&&!external&&/^[wasd]$/i.test(e.key)){
  if(goal)stop();
  keys[e.key.toLowerCase()]=true;start()
 }
});
window.addEventListener('keyup',e=>{
 delete keys[e.key.toLowerCase()];
 if(!goal&&!Object.keys(keys).length&&finger===null)stop()
});
window.addEventListener('blur',stop);
document.addEventListener('visibilitychange',()=>{if(document.hidden)stop()});
