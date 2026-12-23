'use strict'
// 110 BPM, first downbeat at 45 ms. The two cheek poses follow the source clip.
// All positions depend on the song clock so peers can join in the middle.
const terranova=(()=>{
 const {sin,cos,acos,atan2,PI,min,max,hypot}=Math
 const smooth=t=>{t=min(1,max(0,t));return t*t*(3-2*t)}
 const windowAt=(t,a,b,r)=>smooth((t-a)/r)*smooth((b-t)/r)
 const A=.418,B=.408
 return ({hips,spine,head,legs,arms},t)=>{
  const beat=(t-.045)*110/60,phase=PI*beat
  const mix=windowAt(t,0,17.067,.31)
  const paws=windowAt(t,7.23,8.68,.37)+windowAt(t,15.92,17.067,.31)
  const wide=windowAt(beat,4,12,2)+windowAt(beat,20,28,2)
  const sway=sin(phase-.48),pulse=.5+.5*cos(2*phase-.67)
  const bounce=.5-.5*cos(phase)
  const dx=mix*(.071+.024*wide)*sway
  const y=.922-mix*(.013+.069*pulse+.028*paws+.019*wide)
  hips.position.set(dx,y,0)
  spine.rotation.set(-.04-mix*(.08+.07*pulse),mix*.29*cos(phase)*(1-paws),-.12*sway*mix)
  head.rotation.set(.05+mix*(.1-.14*cos(2*phase-.88)),mix*(-.25*cos(phase)+.1*sin(phase*.5)),mix*(.23*sway+.17*paws))
  for(let i=0;i<2;i++){
   const {thigh,shin,foot,s}=legs[i]
   // Solve the knee for a grounded support foot and a free foot tapping forward.
   const tap=mix*max(0,-s*sway)**2*(1-paws)
   const x=s*(.024+.044*mix+.094*wide*tap)-dx
   const down=y-.109-tap*(.082+.091*wide)
   const forward=tap*(.127+.087*wide)
   const roll=atan2(x,down),len=min(A+B,hypot(x,down,forward))
   const bend=acos((len*len-A*A-B*B)/(2*A*B))
   const lift=atan2(forward,hypot(x,down))+atan2(B*sin(bend),A+B*cos(bend))
   thigh.rotation.set(lift,0,roll,'ZXY')
   shin.rotation.x=-bend
   foot.rotation.set(bend-lift-.19*tap,0,-roll,'XYZ')
   const {arm,elbow,hand}=arms[i]
   const reach=.22+.13*s*sway+.1*pulse
   const out=.31+.17*s*cos(phase)+wide*(.54+.43*s*sway)
   const curl=1.48+.38*s*sway+.22*sin(2*phase)
   arm.rotation.set(-.19+mix*(.19+reach*(1-paws)+.69*paws),0,
    s*(.18+mix*(out-.18)+paws*(.46-out)),'ZXY')
   elbow.rotation.x=.34+mix*(curl-.34)+paws*(2.45-curl)
   hand.rotation.x=-.1-mix*(.52+.22*bounce)+.56*paws
  }
 }
})()
