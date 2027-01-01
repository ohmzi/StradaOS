// The volume pop-up, as in VolumeView.java: the cabin of the climate pop-up (cabin.js) with sound in place of air.
// Blue is quiet, orange is loud, gray is muted. It goes over everything and leaves by itself. N.vol is the level, out of TOP;
// sound.js makes the song follow it. turnTo() turns the knob there step by step, as a hand would.
const TOP=30,volume=(()=>{
 const{CW,CX,OUT,INK,SOFT,OFF,WHITE,tint,bow,path,curve,edge,bar,scale,beat,card}=CABIN,STAY=2200,CLICK=115;

 // ---- the level, and what it shows while it moves
 let part=0,mute=0,wave=0,born=-1e9,rolled=-1e9,old=-1,goal=null,click=0;
 const gone=()=>N.t-N.volAt>=STAY+OUT,share=()=>N.vol/TOP;
 const news=()=>{if(gone()){born=N.t;part=share();mute=N.mute?1:0;old=-1}N.volAt=N.t;climate.close(true)};
 const put=v=>{v=cl(Math.round(v),0,TOP);if(v===N.vol&&!N.mute)return;news();if(v!==N.vol){old=N.vol;rolled=N.t;N.vol=v}N.mute=false};
 const reset1=reset;reset=function(){reset1();Object.assign(N,{vol:14,mute:false,volAt:-1e9});goal=null;old=-1;part=share();mute=0;born=rolled=-1e9};
 const advance1=advance;advance=function(dt){advance1(dt);
  if(goal!=null&&N.t>=click){click=N.t+CLICK;if(N.vol===goal)goal=null;else put(N.vol+Math.sign(goal-N.vol))}
  part=to(part,share(),dt,90);mute=to(mute,N.mute?1:0,dt,110);wave+=dt*(.003+.006*part)};

 // ---- the card
 const CONE=new Path2D('M-20-7L-11-7L1-17L1 17L-11 7L-20 7Z'),SLOT=curve(CX+92,CX+372,210,193,20),SKY=path(p=>{p.moveTo(CX,0);p.lineTo(CW,0);for(let x=CW;x>=CX;x-=20)p.lineTo(x,bow(x,182,158)-1);p.closePath()});
 const half=(g,x,y,rx,ry)=>{g.beginPath();g.ellipse(x,y,rx,ry,0,Math.PI,2*Math.PI);g.stroke()};
 function speaker(g,x,y,size,c,w){g.save();g.translate(x,y);g.scale(size,size);edge(g,CONE,rgb(c),w/size);
  for(let i=0;i<3;i++){const q=cl(i?(part-.33*i)*20:part*40,0,1),a=(.45+.55*q)*(1-mute);if(a<.01)continue;g.strokeStyle=rgb(mix(OFF,c,q),a);g.beginPath();g.arc(2,0,9+i*7.5,-.838,.838);g.stroke()}
  if(mute>.01)edge(g,path(p=>{p.moveTo(10,-7);p.lineTo(24,7);p.moveTo(24,-7);p.lineTo(10,7)}),rgb(c,mute),w/size);g.restore()}
 // columns of light under the vent and waves over the dash. The left side is the mirror of the right one
 function sound(g,hue,a){const lit=mix(hue,WHITE,.45),fall=lg(g,0,0,0,1,rgb(lit,.95*a),rgb(hue,.45*a),rgb(hue,0));
  for(const d of[-1,1]){g.save();if(d<0){g.translate(CW,0);g.scale(-1,1)}
   blob(g,CX+232,246,180,90,hue,(.1+.22*part)*a);g.fillStyle=fall;
   for(let i=0;i<28;i++){const x=CX+96+i*10.2,e=Math.abs(Math.sin(i*.55+1+wave*.5)*.6+Math.sin(i*1.37-wave)*.4),tall=part<.004?0:(8+95*part*(.35+.65*e))*Math.sin(Math.PI*(i+1.5)/30)**.6;if(tall<1)continue;g.save();g.translate(x,bow(x,216,200)+6);g.scale(1,tall);g.fillRect(-2.6,0,5.2,1);g.restore()}
   if(part>.004){edge(g,SLOT,rgb(hue,.28*a),8);edge(g,SLOT,rgb(mix(hue,WHITE,.55),a),3);g.clip(SKY);
    const n=1+part*4,go=wave/3%1;for(let i=0;i<6;i++){const q=i+go,k=a*.8*Math.min(1,q*2)*cl((n-q)/Math.min(n,2.5),0,1);if(k<.01)continue;g.strokeStyle=rgb(hue,.25*k);g.lineWidth=8;half(g,CX+270,172,20+q*27,14+q*20);g.strokeStyle=rgb(lit,k);g.lineWidth=2.2;half(g,CX+270,172,20+q*27,14+q*20)}}
   g.restore()}}
 function show(g){const on=1-mute,hue=mix(tint(part*2-1),OFF,mute),pale=mix(mix(hue,WHITE,.62),OFF,mute);
  card(g,{born,since:N.t-N.volAt,stay:STAY,hues:[hue,hue],on,close(){goal=null;N.volAt=Math.min(N.volAt,N.t-STAY)}},{air:s=>sound(s,hue,on),rest(s){
   // the number: the old one leaves upward when it goes up, downward when it goes down
   const r=old<0?1:1-(1-cl((N.t-rolled)/180,0,1))**2,hop=N.vol>=old?46:-46;blob(s,122,178,150,120,hue,.2*on);
   if(r<1)F(s,String(old),122,212-hop*r,104,300,rgb(pale,1-r),'center');F(s,String(N.vol),122,212+hop*(1-r),104,300,rgb(pale,r),'center');F(s,'Volume',122,256,21,500,rgb(SOFT),'center');scale(s,122,part,on);
   const R=CW-122;blob(s,R,178,150,120,hue,.2*on);speaker(s,R-4,178,2.15*(1+.05*beat(N.volAt)),mix(pale,INK,mute),5);F(s,N.mute?'Muted':'Sound on',R,256,21,500,rgb(mix(SOFT,INK,mute)),'center');
   // the row below: bars that grow, like the ones of the fan
   speaker(s,300,380,.95,mix(INK,OFF,mute),2.8);blob(s,360+230*part,380,120+230*part,44,hue,.26*on*Math.min(1,part*8));
   for(let i=0;i<20;i++){const q=cl(part*20-i,0,1)*on;s.fillStyle=rgb(mix([46,52,62],mix(hue,WHITE,.25),q));bar(s,356.5+i*24,380,13,3+q*(5+i*.72)*(1+.16*Math.sin(wave-i*.9)))}
   edge(s,path(p=>{p.moveTo(850,360);p.lineTo(850,400)}),'rgba(255,255,255,.14)',1.5);F(s,'MAX '+TOP,915,388,22,500,rgb(OFF),'center')}})}
 const draw1=draw;draw=function(){draw1();if(N.wel<0)show(X)};
 return{set(v){goal=null;put(v)},turnTo(v){goal=v;click=0},mute(v){goal=null;if(!!v===N.mute)return;news();N.mute=!!v},
  loud:()=>N.mute?0:(N.vol/14)**2}                                                            // 1 is how the song was mixed
})();
