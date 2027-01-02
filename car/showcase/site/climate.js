// The climate pop-up, as in ClimaFace.java: it comes when the temperature, the fan, the A/C or the vents change, and leaves by itself.
// The numbers roll, the old one out and the new one in. N.dl and N.dr are the two temperatures, which the home screen shows too.
// turnTo() turns both knobs there degree by degree. The air is the app's own, made by car/clima-air/bake.py: 24 drawings, only their shape; the color goes on here.
const climate=(()=>{
 const{CW,CX,OUT,COLD,MILD,INK,SOFT,OFF,WHITE,GREEN,tint,bow,path,curve,fill,edge,bar,scale,beat,card}=CABIN,STAY=3500,ROLL=220,LOW=60,HIGH=84;
 const warm=v=>cl((v-72)/12,-1,1);                                                          // 60 is blue, 72 neutral, 84 orange
 // ---- the jets of the right side, to the glass, the face and the feet; the left one is their mirror
 const JETS=[[60,360,-128],[92,372,142],[120,330,92]].map(([a,b,reach],n)=>{const mid=CX+(a+b)/2,base=n===0?bow(mid,182,158):n===1?bow(mid,210,193):250,y=Math.min(base,base+reach)-24;
  return{mid,wide:b-a,base,reach,box:[CX-20,y,500,Math.abs(reach)+48],pics:['a','b'].map(k=>{const i=new Image;i.src=`air/air${n}${k}.webp`;return i})}});
 const SLOT=curve(CX+92,CX+372,210,193,20),BLADE=new Path2D('M-5-10C-22-20-28-46-12-60C-2-68 14-62 13-48C12-34 3-24 6-10Z'),tmp=off(400,152),tg=tmp.getContext('2d');
 const CAR={fan:3,ac:true,recirc:false,auto:false,up:false,mid:true,down:false};
 let car={...CAR},see={},dial=[],born=-1e9,at=-1e9,hits={},goal=null,step=230,click=0,air=0,spin=0,pace=0,turn=0,wave=0;
 const gust=i=>car.ac?warm(temp(i)):Math.max(0,warm(temp(i)));                                  // without A/C the air cannot come out cold, only fresh
 const aim=()=>{const b=car.fan>0?1:0;return{fan:car.fan/7,ac:+car.ac,recirc:+car.recirc,auto:+car.auto,block:+!car.recirc,up:car.up*b,mid:car.mid*b,down:car.down*b}},MS={fan:380,up:220,mid:220,down:220,block:170};
 const temp=i=>i?N.dr:N.dl,still=()=>{see=aim();pace=car.fan?.1+.8*car.fan/7:0;dial=[0,1].map(i=>({old:null,at:-1e9,dir:1,warm:warm(temp(i)),air:gust(i)}))};
 const news=()=>{if(N.t-at>=STAY+OUT){born=N.t;if(volume.gone())still()}at=N.t;N.volAt=Math.min(N.volAt,N.t-5e3)};
 const put=(i,v)=>{v=cl(Math.round(v),LOW,HIGH);const was=temp(i);if(v===was)return;news();dial[i].old=was;dial[i].at=N.t;dial[i].dir=v>was?1:-1;N[i?'dr':'dl']=v;hits.temp=N.t};
 const KIND={fan:'fan',ac:'ac',recirc:'recirc',auto:'auto',up:'air',mid:'air',down:'air'};
 const set=o=>{news();for(const k in o)if(car[k]!==o[k]){car[k]=o[k];hits[KIND[k]]=N.t}};
 const close=now=>{goal=null;at=Math.min(at,N.t-STAY-(now?OUT:0))};
 const reset1=reset;reset=function(){reset1();car={...CAR};at=born=-1e9;hits={};goal=null;still()};
 const advance1=advance;advance=function(dt){advance1(dt);
  if(goal&&N.t>=click){click=N.t+step;if(goal.every((v,i)=>v===temp(i)))goal=null;else goal.forEach((v,i)=>put(i,temp(i)+Math.sign(v-temp(i))))}
  N.clima=N.t-at<STAY?1:0;if(N.t-at>=STAY+OUT&&volume.gone())return;
  const to_=aim();for(const k in to_)see[k]=to(see[k],to_[k],dt,MS[k]||150);dial.forEach((d,i)=>{d.warm=to(d.warm,warm(temp(i)),dt,160);if(car.fan)d.air=to(d.air,gust(i),dt,160)});
  pace=to(pace,car.fan?.1+.8*car.fan/7:0,dt,car.fan/7>see.fan?700:1100);spin=(spin+dt*pace)%360;air=(air+dt*(.00022+.0009*see.fan))%1;wave+=dt*(.002+.006*see.fan);if(car.recirc)turn=(turn+dt*.16)%360};

 // ---- the air: this drawing mixed with the next one, then painted
 function jet(g,j,hue,a,side){if(a<.02)return;a=Math.min(1,a);const f=(air+side*.37)%1*24,i=f|0,q=f-i;
  blob(g,j.mid,j.base+j.reach*.42,j.wide*.62,Math.abs(j.reach)*.8,hue,.2*a);g.save();g.translate(0,j.base);g.scale(1,.8+.2*see.fan);g.translate(0,-j.base);
  j.pics.forEach((p,n)=>{if(!p.complete||!p.naturalWidth)return;const w=p.naturalWidth/6,h=p.naturalHeight/4;tg.globalCompositeOperation='source-over';tg.clearRect(0,0,400,152);tg.globalCompositeOperation='lighter';
   for(const[k,v]of[[i%24,1-q],[(i+1)%24,q]]){tg.globalAlpha=v;tg.drawImage(p,k%6*w,(k/6|0)*h,w,h,0,0,w,h)}
   tg.globalAlpha=1;tg.globalCompositeOperation='source-in';tg.fillStyle=rgb(n?mix(hue,WHITE,.45):hue);tg.fillRect(0,0,w,h);g.globalAlpha=a;g.drawImage(tmp,0,0,w,h,...j.box);g.globalAlpha=1});g.restore()}
 const hues=()=>dial.map(d=>tint(d.air));
 function blow(g,all=1){if(see.fan<.005)return;const force=all*(.35+.65*see.fan)*(1+.45*beat(hits.air));
  hues().forEach((hue,d)=>{g.save();if(!d){g.translate(CW,0);g.scale(-1,1)}jet(g,JETS[0],hue,see.up*force*.75,d);jet(g,JETS[2],hue,see.down*force,d);jet(g,JETS[1],hue,see.mid*force,d);
   if(see.mid>.02)edge(g,SLOT,rgb(mix(hue,WHITE,.55),Math.min(1,see.mid*force)),3);g.restore()})}

 // ---- one side: the old number leaves upward when it gets warmer, downward when it gets cooler
 const number=(g,v,x,y,c)=>{const n=String(v),w=measure(g,n,104,300);F(g,n,x-w/2,y,104,300,c);F(g,'°',x+w/2,y,104,300,c)};
 function side(g,i,x,name,hue){const d=dial[i],r=1-(1-cl((N.t-d.at)/ROLL,0,1))**2,hop=46*d.dir,c=mix(hue,WHITE,.62),z=1+.05*beat(hits.temp);
  blob(g,x,178,150,120,hue,.2);g.save();g.translate(x,178);g.scale(z,z);g.translate(-x,-178);if(d.old!=null&&r<1)number(g,d.old,x,212-hop*r,rgb(c,1-r));number(g,temp(i),x,d.old!=null?212+hop*(1-r):212,rgb(c,d.old!=null?r:1));g.restore();
  F(g,name,x,256,21,500,rgb(SOFT),'center');scale(g,x,(d.warm+1)/2,1)}

 // ---- the row below: fan, where the air goes, A/C, recirculation and auto
 const ln=(g,c,w,...p)=>edge(g,path(q=>p.forEach(([x,y,X,Y])=>{q.moveTo(x,y);q.lineTo(X,Y)})),c,w);
 const VENT=path(p=>{p.moveTo(-22,16);p.lineTo(-15,-12);p.quadraticCurveTo(0,-20,15,-12);p.lineTo(22,16);p.quadraticCurveTo(0,8,-22,16);p.closePath()}),SEATED=new Path2D('M12-4L13 9L-2 9L-6 20');
 function outlet(g,kind,ink,hue,a){const n=a*2.5*Math.sin(air*Math.PI*4);ink=rgb(ink);hue=rgb(hue);
  if(!kind){edge(g,VENT,ink,2.8);ln(g,hue,2.8,...[-8.5,0,8.5].map(x=>[x,5-n*.6,x,-8-n*.6]));return}
  g.fillStyle=ink;g.beginPath();g.arc(9,-14,5.5,0,7);g.fill();edge(g,SEATED,ink,4.5);
  if(kind===1)ln(g,hue,2.8,[-22+n,-13,-4+n,-13],[-4+n,-13,-10+n,-18.5],[-4+n,-13,-10+n,-7.5]);else ln(g,hue,2.8,[-17,-6+n,-17,13+n],[-17,13+n,-22.5,7+n],[-17,13+n,-11.5,7+n])}
 function wheel(g,x,y,size){g.save();g.translate(x,y);g.scale(size,size);const metal=mix(OFF,INK,Math.min(1,see.fan*5));
  for(let k=see.fan>.15?3:0;k>=0;k--){g.save();g.rotate((spin-k*(3+7*see.fan))*Math.PI/180);for(let i=0;i<5;i++){fill(g,BLADE,rgb(metal,k?.26-.06*k:1-.2*see.fan));g.rotate(Math.PI*.4)}g.restore()}
  g.fillStyle='#13161b';g.beginPath();g.arc(0,0,13,0,7);g.fill();g.restore()}
 function row(g,hue){const Y0=380,breath=.5+.5*Math.sin(N.t%2400/2400*6.2832),glow=a=>a*(.2+.26*breath),spot=(x,b,f)=>{g.save();g.translate(x,Y0);g.scale(1+.16*b,1+.16*b);f();g.restore()};
  wheel(g,296,Y0,.4*(1+.16*beat(hits.fan)));
  blob(g,340+77*see.fan,Y0,60+90*see.fan,40,hue,.26*Math.min(1,see.fan*4));
  for(let i=0;i<7;i++){let q=cl(see.fan*7-i,0,1);q=q*q*(3-2*q);g.fillStyle=rgb(mix([46,52,62],mix(hue,WHITE,.25),q));bar(g,347.5+i*22,Y0,13,3+q*(5+i*1.7)*(1+.16*Math.sin(wave-i*.9)))}
  ln(g,'rgba(255,255,255,.14)',1.5,[524,360,524,400],[764,360,764,400]);
  ['up','mid','down'].forEach((k,i)=>{const a=see[k];spot(568+i*76,beat(hits.air)*a,()=>{blob(g,0,0,46,46,hue,glow(a));outlet(g,i,mix(OFF,INK,a),mix(OFF,hue,a),a)})});
  const cold=mix(OFF,mix(COLD,WHITE,.25),see.ac);spot(820,beat(hits.ac),()=>{blob(g,14,0,74,50,COLD,glow(see.ac)*1.25);g.rotate(see.ac*6*(breath-.5)*Math.PI/180);for(let i=0;i<6;i++){ln(g,rgb(cold),2.8,[0,0,0,-19],[0,-12,-5.5,-17.5],[0,-12,5.5,-17.5]);g.rotate(Math.PI/3)}});F(g,'A/C',848,388,22,500,rgb(cold));
  spot(928,beat(hits.recirc),()=>{const c=rgb(mix(OFF,mix(GREEN,WHITE,.45),see.recirc));g.save();blob(g,0,0,50,50,GREEN,glow(see.recirc));g.rotate(turn*Math.PI/180);
    for(let i=0;i<2;i++){edge(g,path(p=>p.arc(0,0,15,-1.3614,.6981)),c,2.8);g.save();g.rotate(.6981);g.translate(15,0);ln(g,c,2.8,[0,1,-7,-5],[0,1,6,-6]);g.restore();g.rotate(Math.PI)}g.restore();
    if(see.block>.02){const n=42*see.block-21;ln(g,'#13161b',8,[-21,-21,n,n]);ln(g,rgb(mix(OFF,SOFT,.7)),3,[-21,-21,n,n])}});                                  // off: the air comes from outside, and a line crosses it
  spot(996,beat(hits.auto),()=>{blob(g,0,0,70,46,INK,glow(see.auto)*.8);F(g,'AUTO',0,8,22,500,rgb(mix(OFF,INK,see.auto)),'center')})}
 const show=g=>{const hue=dial.map(d=>tint(d.warm));card(g,{name:'climate',born,since:N.t-at,stay:STAY,hues:hue,on:1,close:()=>close()},{air:s=>blow(s),rest(s){side(s,0,122,'Driver',hue[0]);side(s,1,CW-122,'Passenger',hue[1]);row(s,tint((dial[0].warm+dial[1].warm)/2))}})};
 return{show,close,set,LOW,HIGH,car:()=>car,still,hues,blow,wheel,fan:()=>see.fan,
  put(i,v){goal=null;put(i,v)},
  turnTo(l,r,o,ms=230){if(o)set(o);else news();goal=[l,r];step=ms;click=N.t},
  cool(){this.turnTo(66,66,{fan:5,ac:true,auto:false,recirc:false,up:false,mid:true,down:false},170)},heat(){this.turnTo(75,84,{fan:6,ac:false,auto:true,recirc:true,up:true,mid:false,down:true},170)}}
})();
