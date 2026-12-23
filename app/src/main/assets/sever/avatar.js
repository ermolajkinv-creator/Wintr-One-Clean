'use strict'
// Metres, facing -Z. A single indexed skin and material per explorer, including the face and gear.
const Expedition=(()=>{
 const T=THREE
 const options=[
  ['Куртка',['#c2542d','#13797f','#285885','#7c3454','#c3b39a','#5a6852','#292e3a']],
  ['Брюки',['#222936','#3d4e54','#68655d','#474253','#252325']],
  ['Тон кожи',['#e9b698','#cc906d','#a96b4a','#754733','#53372e']],
  ['Шапка',['#282b36','#dd7939','#2b6879','#d5c7a2','#794252']],
  ['Лицо',['Открыто','Очки','Балаклава','Маска и очки']],
  ['Силуэт',['Обычный','Узкий','Широкий']],
  ['Рюкзак',['Графит','Олива','Песок','Без рюкзака']],
  ['Полосы',['#e7d5ad','#8de5cc','#ff713f','#a8c7f5','#454957']]
 ]
 function encode(a){return options.reduceRight((n,o,i)=>n*o[1].length+a[i],0)}
 function decode(n){return options.map(o=>{const m=o[1].length,v=n%m;n=Math.floor(n/m);return v})}
 const count=options.reduce((n,o)=>n*o[1].length,1)
 function valid(n){return Number.isInteger(n)&&n>=0&&n<count}
 const standard=encode([0,0,1,0,3,0,0,0])
 function create(id=standard,lite=false){
  const cfg=decode(id),[shell,pants,skin,hat,,, ,trim]=options.map((o,i)=>o[1][cfg[i]])
  const pack=['#313640','#666448','#a28360',null][cfg[6]],goggles=cfg[4]&1,mask=cfg[4]&2
  const root=new T.Group(),bones=[],pos=[],col=[],ix=[],weights=[],ids=[],rgb=new T.Color()
  const geo=new T.BufferGeometry(),mat=new T.MeshStandardMaterial({vertexColors:true,roughness:.8,metalness:.035,side:T.DoubleSide})
  const body=new T.SkinnedMesh(geo,mat)
  const wide=[1,.899,1.105][cfg[5]],boot='#201f23',dark='#161f2b',rubber='#343541',zip='#89939c'
  root.add(body)
  function joint(parent,x,y,z=0){
   const b=new T.Bone()
   b.position.set(x,y,z);parent.add(b);b.index=bones.length;bones.push(b);return b
  }
  const hips=joint(body,0,.935),spine=joint(hips,0,.102),head=joint(spine,0,.50)
  function vertex(b,x,y,z,color,light=1){
   rgb.set(color).multiplyScalar(light)
   col.push(rgb.r,rgb.g,rgb.b);pos.push(x,y,z)
   ids.push(b.index,0,0,0);weights.push(1,0,0,0)
  }
  // Loft cross-sections [height, x radius, z radius, z offset, x offset, shading].
  function shape(b,color,rings,n=16,square=1){
   const base=pos.length/3, power=x=>Math.sign(x)*Math.pow(Math.abs(x),square)
   if(lite)n=8
   for(const [j,[y,w,d,z=0,x=0,k=1]] of rings.entries()){
    for(let i=0;i<n;i++){
     let a=2*Math.PI*i/n
     vertex(b,x+w*power(Math.cos(a)),y,z+d*power(Math.sin(a)),color,k)
     if(j){
      const p=base+j*n+i,q=base+j*n+(i+1)%n
      ix.push(p-n,p,q,q,q-n,p-n)
     }
    }
   }
   const top=base+(rings.length-1)*n
   for(let i=1;i<n-1;i++)ix.push(base,base+i,base+i+1,top,top+i+1,top+i)
  }
  function block(b,color,x,y,z,w,h,d){
   shape(b,color,[[y-h/2,w/2,d/2,z,x,.72],[y+h/2,w/2,d/2,z,x]],8,.18)
  }
  function round(b,color,x,y,z,w,h,d,n=12){
   shape(b,color,[-.995,-.82,-.5,0,.5,.82,.995].map(t=>[y+t*h,w*Math.sqrt(1-t*t),d*Math.sqrt(1-t*t),z,x,.92+.08*t]),n)
  }
  const legs=[],arms=[]
  for(let s of [-1,1]){
   const thigh=joint(hips,s*.103,0),shin=joint(thigh,0,-.418),foot=joint(shin,0,-.408)
   const arm=joint(spine,.223*s*wide,.393),elbow=joint(arm,0,-.309),hand=joint(elbow,0,-.258)
   legs.push({thigh,shin,foot,s});arms.push({arm,elbow,hand,s})
   const x=.103*s
   shape(thigh,pants,[[.442,.079,.086,-.007,x,.72],[.48,.094,.1,-.002,x],[.525,.096,.115,-.009,x],[.562,.093,.106,0,x,.79],[.589,.099,.108,-.009,x],[.67,.108,.115,0,x],[.78,.114,.125,0,x],[.93,.117,.127,.006,x,.75],[.98,.09,.11,0,x,.53]],14,.84)
   shape(shin,pants,[[.174,.083,.086,.01,x,.6],[.21,.1,.098,.003,x],[.235,.088,.09,.01,x,.77],[.27,.094,.095,.013,x],[.36,.096,.101,.017,x],[.432,.087,.085,.003,x,.76],[.465,.098,.094,.003,x],[.506,.098,.115,-.007,x],[.55,.09,.103,0,x],[.575,.076,.084,0,x]],14,.81)
   if(!lite){
    block(thigh,pants,s*.203,.692,.006,.034,.143,.137)
    block(thigh,dark,s*.216,.742,.006,.022,.043,.143)
    block(thigh,trim,s*.229,.744,-.028,.004,.014,.028)
    shape(shin,dark,[[.427,.088,.069,-.033,x,.68],[.512,.095,.076,-.049,x],[.549,.082,.068,-.042,x]],10,.69)
   }
   shape(foot,boot,[[.029,.087,.155,-.046,x],[.074,.089,.159,-.048,x],[.109,.085,.141,-.035,x],[.155,.079,.096,0,x],[.229,.088,.09,.004,x]],14,.64)
   shape(foot,rubber,[[.003,.086,.155,-.042,x],[.026,.092,.166,-.044,x],[.049,.091,.164,-.044,x]],14,.58)
   if(!lite)for(let k=0;k<4;k++)block(foot,k===3?trim:zip,x,.117+k*.019,-.164+k*.019,.092,.008,.02)
   const u=s*.223*wide
   shape(arm,shell,[[1.032,.073,.08,0,u,.64],[1.09,.096,.09,.011,u],[1.125,.091,.083,0,u,.78],[1.16,.101,.098,.01,u],[1.25,.104,.096,.007,u],[1.272,.1,.095,.003,u,.72],[1.292,.104,.105,0,u],[1.371,.111,.113,0,u],[1.428,.106,.113,0,u],[1.474,.088,.1,0,u-s*.008],[1.507,.05,.058,0,u-s*.03]],16)
   shape(elbow,shell,[[.838,.063,.062,0,u,.5],[.875,.081,.078,.002,u],[.909,.075,.071,0,u,.77],[.938,.091,.088,.009,u],[1.015,.096,.097,.012,u],[1.054,.086,.085,.01,u,.78],[1.09,.096,.088,.012,u],[1.151,.081,.082,.015,u,.77],[1.174,.057,.063,.015,u]],14)
   block(elbow,dark,u,.856,0,.138,.07,.131)
   if(!lite){
    shape(arm,trim,[[1.263,.105,.1,.004,u],[1.284,.106,.106,.004,u]])
    block(arm,dark,u+.101*s,1.351,0,.027,.077,.077)
    block(arm,trim,u+.117*s,1.359,0,.007,.013,.046)
    block(arm,trim,u+.117*s,1.344,.007,.007,.021,.012)
   }
   round(hand,boot,u,.784,-.01,.052,.11,.057)
   round(hand,rubber,u-s*.032,.79,-.062,.025,.052,.023)
   if(!lite)for(let k=0;k<4;k++)round(hand,dark,u,.735+Math.abs(k-1)*.008,-.052+k*.027,.038,.058,.016,8)
  }
  shape(hips,pants,[[.838,.192,.117],[.92,.221,.142],[1.021,.18,.112]],16,.79)
  const torso=[[.877,.224,.15,0,0,.57],[.89,.242,.163],[.923,.243,.165],[.947,.235,.159,0,0,.81],[.978,.244,.16],[1.052,.228,.151],[1.063,.222,.145,0,0,.73],[1.084,.229,.151],[1.178,.226,.149],[1.19,.218,.14,0,0,.78],[1.203,.23,.151],[1.293,.247,.165],[1.321,.243,.164,0,0,.66],[1.344,.255,.17],[1.419,.253,.148],[1.473,.228,.136],[1.517,.123,.114]]
  shape(spine,shell,torso.map(([y,w,...r])=>[y,w*wide,...r]),20,.79)
  shape(spine,dark,torso.map(([y,,d])=>[y,.017,.007,-d]),8,.36)
  if(!lite){
   shape(spine,zip,torso.map(([y,,d])=>[y,.003,.003,-d-.008]),6)
   block(spine,dark,.124*wide,1.357,-.153,.103,.071,.019)
   block(spine,trim,.124*wide,1.367,-.164,.061,.009,.006)
   block(spine,trim,.102*wide,1.353,-.164,.016,.018,.006)
   for(let s of [-1,1]){
    shape(spine,dark,[[.992,.009,.011,-.102,s*.191*wide],[1.068,.011,.01,-.127,s*.143*wide],[1.144,.011,.01,-.141,s*.099*wide]],8)
    block(spine,zip,s*.099*wide,1.122,-.153,.009,.045,.009)
   }
  }
  if(pack){
   shape(spine,pack,[[.981,.136,.075,.187],[1.017,.202,.1,.198],[1.379,.196,.1,.191],[1.452,.164,.079,.178]],16,.49)
   block(spine,dark,0,1.217,.297,.305,.315,.048)
   block(spine,pack,0,1.207,.311,.285,.28,.058)
   block(spine,trim,0,1.282,.343,.215,.014,.005)
   for(let s of [-1,1]){
    shape(spine,dark,[[1.029,.024,.016,-.025,s*.221*wide],[1.255,.031,.015,-.132,s*.178*wide],[1.4,.032,.017,-.143,s*.148*wide],[1.489,.036,.053,-.061,s*.15*wide],[1.502,.033,.1,.035,s*.15*wide]],10,.51)
    block(spine,rubber,s*.164*wide,1.33,-.148,.073,.061,.022)
    block(spine,zip,s*.164*wide,1.329,-.164,.048,.009,.007)
    block(spine,dark,s*.115,1.17,.343,.027,.243,.01)
    block(spine,zip,s*.115,1.158,.35,.04,.034,.012)
   }
  }
  // Quilted hood and rib-knit collar.
  round(spine,shell,0,1.483,.104,.198,.107,.157,16)
  shape(spine,dark,[[1.42,.155,.14],[1.486,.173,.162],[1.512,.164,.143],[1.545,.151,.146],[1.586,.145,.138]],20)
  round(head,skin,0,1.661,.016,.093,.119,.1,20)
  if(!lite){
   const base=pos.length/3
   for(const [x,y,z] of polarFace[0]){
    const lips=Math.abs(x)<2390&&y< -2960&&y> -4970
    const light=1-.27*Math.exp(-Math.pow((Math.abs(x)-3100)/1690,2)-Math.pow((y-2515)/850,2))
    vertex(head,-x*.0000127,1.656+y*.0000129,-.04-z*.0000129,lips?'#99534a':skin,light)
   }
   for(let i of polarFace[1])ix.push(base+i)
   for(let s of [-1,1]){
    round(head,skin,s*.093,1.661,-.001,.018,.036,.022)
    round(head,'#e1cfbe',s*.04,1.689,-.084,.016,.0052,.007)
    round(head,'#322822',s*.04,1.689,-.09,.0055,.0054,.003)
    round(head,'#443531',s*.04,1.703,-.088,.023,.004,.005)
   }
  }
  if(mask)shape(head,'#242a36',[[1.51,.112,.105,-.006],[1.569,.12,.124,-.01],[1.619,.113,.132,-.016],[1.669,.102,.136,-.015]],20)
  if(goggles){
   shape(head,dark,[[1.674,.119,.126],[1.71,.119,.126]],20)
   shape(head,boot,[[1.65,.079,.027,-.105],[1.676,.117,.04,-.098],[1.719,.114,.043,-.092],[1.731,.083,.034,-.094]],20,.74)
   shape(head,'#335d74',[[1.66,.08,.028,-.111,0,.15],[1.68,.106,.04,-.104,0,.51],[1.69,.107,.041,-.104,0,1.3],[1.713,.103,.04,-.101,0,2.4],[1.722,.079,.038,-.101]],20)
   if(!lite)for(let s of [-1,1])block(head,trim,s*.116,1.691,-.026,.008,.022,.052)
  }
  shape(head,hat,[[1.711,.113,.119],[1.74,.117,.125],[1.771,.117,.126],[1.802,.102,.104,.006],[1.834,.077,.087,.013],[1.854,.021,.027,.029]],24)
  shape(head,hat,[[1.706,.115,.129],[1.713,.125,.134],[1.755,.124,.135],[1.766,.12,.132]],24)
  block(head,dark,0,1.738,-.135,.045,.033,.008)
  block(head,trim,0,1.741,-.141,.03,.006,.003)
  block(head,trim,-.002,1.731,-.141,.006,.018,.003)
  geo.setAttribute('position',new T.Float32BufferAttribute(pos,3))
  geo.setAttribute('color',new T.Float32BufferAttribute(col,3))
  geo.setAttribute('skinIndex',new T.Uint16BufferAttribute(ids,4))
  geo.setAttribute('skinWeight',new T.Float32BufferAttribute(weights,4))
  geo.setIndex(ix);geo.computeVertexNormals()
  body.bind(new T.Skeleton(bones))
  body.boundingSphere=new T.Sphere(new T.Vector3(0,1,0),1.63)
  root.release=()=>{geo.dispose();mat.dispose();body.skeleton.dispose();root.removeFromParent()}
  root.outfit=id;root.lite=lite
  const rig={hips,spine,head,legs,arms}
  root.pose=(time,stride,phase,dance,style=0)=>{
   hips.position.set(0,.935+.004*Math.sin(2.6*time)+stride*.035*Math.abs(Math.sin(phase)),0)
   hips.rotation.set(0,0,0)
   spine.rotation.set(-.026-.113*stride,.13*stride*Math.sin(phase),.027*stride*Math.cos(phase))
   head.rotation.set(.019+.015*Math.sin(time*1.7),-.074*Math.sin(time*.85),0)
   for(const {thigh,shin,foot,s} of legs){
    const lift=Math.max(0,-s*Math.cos(phase))*stride
    thigh.rotation.set(.06+.55*stride*s*Math.sin(phase)+.33*lift,0,s*.029)
    shin.rotation.x=-.114-.96*lift
    foot.rotation.set(.054+.35*lift,0,0)
   }
   for(const {arm,elbow,hand,s} of arms){
    arm.rotation.set(-.19-.53*stride*s*Math.sin(phase),0,s*(.184+.013*Math.sin(2.6*time)))
    elbow.rotation.x=.34+.43*stride
    hand.rotation.x=-.09
   }
   if(dance>=0)(style===1?terranova:wardance)(rig,dance)
  }
  root.pose(0,0,0,-1)
  return root
 }
 function light(scene){
  scene.add(new T.HemisphereLight(0xd0e5ff,0xa7b0ce,1.38))
  const key=new T.DirectionalLight(0xffe6c6,2.05),edge=new T.DirectionalLight(0x91cdfd,2.28)
  key.position.set(-3,6,-5);edge.position.set(4,3,3)
  scene.add(key,edge)
 }
 return {options,create,encode,decode,valid,standard,light}
})()
