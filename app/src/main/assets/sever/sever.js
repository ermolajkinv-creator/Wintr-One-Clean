'use strict'
const explorers=(()=>{

 let outfit=Expedition.standard,third=true,local=null,preview=null,angle=-.31
 let start=-1,playing=false,owner=0,muted=false,previewScene,previewCamera,previewRenderer
 const dances=[
  {name:'wardance',duration:15,audio:new Audio('sever/wardance.m4a')},
  {name:'Terranova',duration:17.067,audio:new Audio('sever/terranova.m4a')}
 ]
 for(const d of dances)d.audio.preload='metadata'
 let style=0,track=null,request=0
 // Reserve a 20 second slot per dance in field 27. Older clients ignore unknown times.
 const slot=20000
 const goal=new T.Vector3(),camAim=new T.Vector3(),offset=new T.Vector3()
 function saveLook(){
  try{saveOption('sever.avatar.1',JSON.stringify({outfit,third}))}catch{}
 }
 function soundAt(id,time,index=style){
  const song=dances[index]
  if(muted||time<0||time>=song.duration||document.hidden||paused)id=0
  if(!id||track!==song.audio){
   if(playing){request++;track.pause();playing=false;if(!id)music.sync()}
   owner=0
   if(!id)return
   track=song.audio
  }
  const gain=Number($('volume').value)*.01
  if(track.volume!==gain)track.volume=gain
  if(owner!==id||Math.abs(track.currentTime-time)>.23){
   try{track.currentTime=time}catch{}
  }
  owner=id
  if(!playing){
   const token=++request
   playing=true;music.sync()
   track.play().catch(()=>{
    if(token!==request)return
    owner=0;playing=false;music.sync();muted=true;toast('Не удалось воспроизвести '+song.name)
   })
  }
 }
 function menu(open){
  $('danceList').hidden=!open
  $('dances').setAttribute('aria-expanded',String(open))
 }
 function stop(){
  start=-1;menu(false);score(-1)
  soundAt(0,-1)
 }
 function score(t){
  const node=$('dances')
  const label=t<0?'♫  Танцы':'■  '+Math.ceil(dances[style].duration-t)+' с'
  if(node.textContent!==label)node.textContent=label
  node.classList.toggle('dancing',t>=0)
  document.body.classList.toggle('performing',t>=0)
 }
 function time(){return start<0?-1:(performance.now()-start)*.001}
 function free(){return !(driving||passenger||ride||inBed||rising>0||seat||roofGame)}
 function dance(index=0){
  menu(false)
  if(paused)return
  if(start>=0){stop();if(index===style)return}
  if(!free()){toast('Для танца встаньте на ноги');return}
  style=index
  start=performance.now()
  player.vx=player.vz=0
  score(0);soundAt(myId||-1,0)
 }
 function receive(b,fields){
  b.look=Expedition.valid(fields[26])?fields[26]:Expedition.standard
  const index=Math.floor(fields[27]/slot),ms=fields[27]%slot
  if(!Number.isInteger(ms)||!dances[index]||ms<0||ms>=dances[index].duration*1000){b.start=-1;b.lastMs=-1;return}
  // Correct transit when the two wall clocks agree. Continue between snapshots on monotonic time.
  const skew=Date.now()%10000000-fields[28]
  if(b.style!==index){b.start=-1;b.style=index}
  else if(b.lastDance===fields[28]&&b.lastMs===ms)return
  b.lastDance=fields[28];b.lastMs=ms
  const at=performance.now()-ms-(skew>0&&skew<380?skew:0)
  if(b.start==null||b.start===-1||Math.abs(at-b.start)>155)b.start=at
 }
 function remoteTime(b){
  if(b.start==null||b.start===-1)return -1
  const t=(performance.now()-b.start)*.001
  return t>=0&&t<dances[b.style].duration?t:-1
 }
 function peer(b,d){
  const lite=b.actor&&b.actor.lite?d>16:d>21
  let o=b.actor
  if(!o||o.outfit!==b.look||o.lite!==lite){
   if(o)o.release()
   o=b.actor=Expedition.create(b.look,lite)
   o.visible=false;o.walk=0;scene.add(o)
  }
  const a=o.position,r=hypot(a.x-b.x,a.z-b.z)
  goal.set(b.x,Number.isFinite(b.floor)?b.floor+.012:b.lamp&2?7.04:height(b.x,b.z)+.012,b.z)
  const snap=!o.visible||r>3
  const t=performance.now(),dt=Math.min(.1,(t-(o.last||t))*.001)
  o.last=t
  a.lerp(goal,snap?1:1-Math.exp(-dt*13))
  o.visible=true;o.rotation.y=b.yaw
  if(d<40||!o.drawn||t-o.drawn>125){
   o.walk+=snap?0:Math.min(.6,r*3.6*(1-Math.exp(-dt*13)))
   o.pose(elapsed,Math.min(1,r*2.7),o.walk,remoteTime(b),b.style);o.drawn=t
  }
  return o
 }
 function blockedCar(x,z,b){
  const u=x-b.x,v=z-b.z
  if(abs(u)>4||abs(v)>4)return false
  const c=cos(b.yaw),s=sin(b.yaw)
  return abs(u*c-v*s)<(start>=0?1.52:1.17)&&abs(u*s+v*c)<(start>=0?2.77:2.53)
 }
 function clearance(x,z){
  if(!activeHouse){
   if(!occupied.has(car.id)&&blockedCar(x,z,car))return false
   for(const b of nearCars)if(blockedCar(x,z,b))return false
   for(const b of occupied.values())if(blockedCar(x,z,b))return false
  }
  if(atHome(x,z)){
   for(const o of obstacles)if((x-o.x)**2+(z-o.z)**2<(o.r+.19)**2)return false
  }else if(zone){
   for(const w of zone.walls)if(Math.abs(x-w[0])<w[2]+.16&&Math.abs(z-w[1])<w[3]+.16)return false
  }
  if(activeHouse){
   const h=activeHouse,[u,v]=houseCoordinates(h,x,z)
   if(Math.abs(u)>h.W-.15||Math.abs(v)>h.D-.15)return false
   for(const [a,b,l,m] of checkPlans(h,floorNumber(h)).walls)if(Math.abs(u-a)<l&&Math.abs(v-b)<m)return false
  }
  return true
 }
 function tick(){
  let t=time(),available=free()
  if(t>=0&&(!available||t>=dances[style].duration||hypot(player.vx,player.vz)>.16)){stop();t=-1}
  if($('dances').hidden===available){
   $('dances').hidden=$('perspective').hidden=!available
   if(!available)menu(false)
  }
  if(t>=0)score(t)
  let song=t>=0?(myId||-1):0,sec=t,index=style
  if(!song)for(const b of party.values()){
   const bt=remoteTime(b)
   if(bt>=0&&reach(b)<14&&(!song||b.uid<song)){song=b.uid;sec=bt;index=b.style}
  }
  soundAt(song,sec,index)
  if(local)local.visible=false
  if(!available||(!third&&t<0))return
  const p=player,dancing=t>=0
  const yaw=p.yaw+(dancing?Math.PI:0),pitch=dancing?-.105:between(-1,.21,p.pitch-.17)
  const indoor=!!(activeHouse||indoors())
  let distance=dancing?2.48:indoor?1.67:2.73
  camAim.set(p.x,walkingFloor+(dancing?1.03:1.23),p.z)
  if(indoor)distance=Math.min(distance,2.03)
  const limit=distance
  let best=0,view=yaw
  for(const a of dancing?[0,.83,-.83,1.36,-1.36,1.95,-1.95,2.69,-2.69,Math.PI]:[0]){
   const u=sin(yaw+a)*cos(pitch),v=cos(yaw+a)*cos(pitch)
   let reach=limit
   for(let n=.33;n<limit+.18;n+=.18){
    if(!clearance(p.x+n*u,p.z+n*v)){reach=n-.17;break}
   }
   if(reach>best){best=reach;view=yaw+a}
   if(best>=limit)break
  }
  distance=best
  offset.set(sin(view)*cos(pitch),-sin(pitch),cos(view)*cos(pitch))
  if(distance<.88){
   if(dancing){stop();toast('Для танца отойдите от стены')}
   return
  }
  if(!local||local.outfit!==outfit){
   if(local)local.release()
   local=Expedition.create(outfit);scene.add(local)
  }
  local.visible=true
  local.rotation.y=p.yaw;local.position.set(p.x,walkingFloor+.01,p.z)
  local.pose(elapsed,cameraHeave,wave,t,style)
  camera.position.copy(camAim).addScaledVector(offset,distance)
  camera.lookAt(camAim)
 }
 function changeView(){
  if(start>=0)stop()
  third=!third;saveLook()
  $('perspective').textContent=third?'1P':'3P'
  toast(third?'Вид от третьего лица':'Вид от первого лица')
 }
 function draw(){
  if(!previewRenderer)return
  const canvas=$('fitting'),w=canvas.clientWidth,h=canvas.clientHeight
  if(!w||!h)return
  if(!preview||preview.outfit!==outfit){
   if(preview)preview.release()
   preview=Expedition.create(outfit);previewScene.add(preview)
  }
  preview.rotation.y=angle
  previewCamera.aspect=w/h;previewCamera.updateProjectionMatrix()
  previewRenderer.setSize(w,h,false);previewRenderer.render(previewScene,previewCamera)
 }
 function page(name){
  if(name!=='gear'){
   if(previewRenderer){
    preview.release();preview=null;previewRenderer.dispose();previewRenderer=null
   }
   return
  }
  previewScene=new T.Scene();Expedition.light(previewScene)
  previewCamera=new T.PerspectiveCamera(33,1,.04,10)
  previewCamera.position.set(0,1.19,-3.63);previewCamera.lookAt(0,.935,0)
  previewRenderer=new T.WebGLRenderer({canvas:$('fitting'),alpha:true,antialias:true})
  previewRenderer.setPixelRatio(Math.min(2,devicePixelRatio))
  draw()
 }
 function closet(){
  const cfg=Expedition.decode(outfit)
  Expedition.options.forEach(([label,choices],i)=>{
   const row=document.createElement('div'),name=document.createElement('span')
   row.append(name);name.textContent=label
   const colors=choices[0].startsWith('#')
   const choose=j=>{
    cfg[i]=(j+choices.length)%choices.length
    outfit=Expedition.encode(cfg);saveLook()
    refresh();draw()
   }
   const buttons=[]
   const add=(text,action)=>{
    const node=document.createElement('button')
    node.textContent=text;node.onclick=action;row.append(node);buttons.push(node)
    return node
   }
   if(colors)choices.forEach((c,j)=>{
    const swatch=add('',()=>choose(j))
    swatch.className='swatch';swatch.style.backgroundColor=c
    swatch.setAttribute('aria-label',label+' '+(j+1))
   })
   else{
    add('‹',()=>choose(cfg[i]-1));add('',()=>choose(cfg[i]+1));add('›',()=>choose(cfg[i]+1))
   }
   function refresh(){
    if(colors)buttons.forEach((button,j)=>button.setAttribute('aria-pressed',j===cfg[i]))
    else buttons[1].textContent=choices[cfg[i]]
   }
   refresh();$('choices').append(row)
  })
  const canvas=$('fitting')
  let x=0
  canvas.onpointerdown=e=>{x=e.clientX;canvas.setPointerCapture(e.pointerId)}
  canvas.onpointermove=e=>{if(canvas.hasPointerCapture(e.pointerId)){angle+=(e.clientX-x)*.019;x=e.clientX;draw()}}
  $('turn').onclick=()=>{angle+=Math.PI;draw()}
  addEventListener('resize',draw)
 }
 function init(){
  try{
   const stored=JSON.parse(localStorage.getItem('sever.avatar.1'))
   if(stored&&Expedition.valid(stored.outfit)){outfit=stored.outfit;third=stored.third!==false}
  }catch{}
  if(window.severJourney)third=false
  Expedition.light(scene);closet()
  $('perspective').textContent=third?'1P':'3P'
  $('perspective').onclick=changeView
  $('dances').onclick=()=>start>=0?stop():menu($('danceList').hidden)
  $('wardance').onclick=()=>dance(0)
  $('terranova').onclick=()=>dance(1)
  document.addEventListener('pointerdown',e=>{
   if(!$('danceList').hidden&&!$('actions').contains(e.target))menu(false)
  })
  $('gotoGear').onclick=()=>openPage('gear')
  const canJoin=north&&north.invite
  $('netWorld').hidden=!canJoin
  if(canJoin){
   $('newRoom').onclick=()=>connectPeer('create',north.invite())
   $('enterRoom').onclick=()=>connectPeer('online',$('room').value.toUpperCase().replace(/[\s-]/g,''))
   $('copyRoom').onclick=()=>{north.copyInvite($('room').value);$('copyRoom').textContent='Код скопирован'}
  }
 }
 return {init,tick,stop,dance,peer,receive,page,changeView,mute:v=>{muted=v},
  state:()=>[outfit,start<0?-1:style*slot+Math.round(1000*time()),Date.now()%10000000],
  get active(){return playing}}
})()
