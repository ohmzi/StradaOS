// The volume pop-up, as in VolumeView.java: the cabin of the climate pop-up (ClimaView, Wheel) with sound in place of air.
// Blue is quiet, orange is loud, gray is muted. It goes over everything and leaves by itself. N.vol is the level, out of TOP;
// sound.js makes the song follow it. turnTo() turns the knob there step by step, as a hand would.
const TOP=30,volume=(()=>{
 const CW=1240,CH=430,CX=620,STAY=2200,IN=320,OUT=240,PULSE=420,CLICK=115;
 const COLD=[47,143,255],MILD=[220,232,248],PEACH=[255,227,200],WARM=[255,143,63],INK=[244,246,250],SOFT=[141,150,165],OFF=[82,90,103],WHITE=[255,255,255];
 const tint=w=>{const q=Math.min(1,Math.abs(w))**.7;return w<0?mix(MILD,COLD,q):mix(mix(MILD,PEACH,Math.min(1,w*8)),WARM,q)};
 const bow=(x,end,mid)=>mid+(end-mid)*((x-CX)/400)**2;                                     // a line of the dash, higher in the middle
 const path=f=>{const p=new Path2D;f(p);return p},curve=(x0,x1,end,mid,d=10)=>path(p=>{for(let x=x0;x<=x1;x+=d)x===x0?p.moveTo(x,bow(x,end,mid)):p.lineTo(x,bow(x,end,mid))});
 const band=(x0,x1,e0,m0,e1,m1)=>path(p=>{for(let x=x0;x<=x1;x+=10)p.lineTo(x,bow(x,e0,m0));for(let x=x1;x>=x0;x-=10)p.lineTo(x,bow(x,e1,m1));p.closePath()});
 const shape=(...a)=>path(p=>{p.moveTo(a[0],a[1]);for(let i=2;i<a.length;i+=6)p.bezierCurveTo(...a.slice(i,i+6));p.closePath()});
 const box=(x,y,w,h,r)=>path(p=>p.roundRect(x,y,w,h,r)),oval=d=>path(p=>p.ellipse(0,0,91+d,75+d,0,0,7));

 // ---- the cabin, drawn once: the glass and the dash behind the sound, the screen and the wheel in front of it
 const Z=1.5;let back,front;
 const fill=(g,p,c)=>{g.fillStyle=c;g.fill(p)},edge=(g,p,c,w)=>{g.strokeStyle=c;g.lineWidth=w;g.stroke(p)};
 const shadow=(g,p,c,r,y=0,w=0)=>{g.save();g.shadowColor=c;g.shadowBlur=r*1.2*Z;g.shadowOffsetX=4000*Z;g.shadowOffsetY=y*Z;g.translate(-4000,0);if(w)edge(g,p,'#000',w);else fill(g,p,'#000');g.restore()};
 const layer=f=>{const c=off(CW*Z,CH*Z),g=c.getContext('2d');g.scale(Z,Z);g.lineCap=g.lineJoin='round';f(g);return c};
 function cabin(){
  back=layer(g=>{
   const glass=path(p=>{p.moveTo(236,176);p.bezierCurveTo(268,120,304,70,342,34);p.quadraticCurveTo(CX,16,898,34);p.bezierCurveTo(936,70,972,120,1004,176);p.closePath()});
   fill(g,glass,lg(g,0,24,0,176,'rgba(201,219,245,0)','rgba(201,219,245,.06)','rgba(201,219,245,.22)'));
   g.save();g.clip(glass);fill(g,path(p=>{p.moveTo(715,10);p.lineTo(865,10);p.lineTo(705,190);p.lineTo(515,190);p.closePath()}),lg(g,590,0,800,70,'rgba(255,255,255,0)','rgba(255,255,255,.05)','rgba(255,255,255,0)'));g.restore();
   for(const d of[-1,1]){const a=x=>path(p=>{p.moveTo(CX+392*d+x,182);p.bezierCurveTo(CX+356*d+x,122,CX+318*d+x,70,CX+276*d+x,32)});
    edge(g,a(0),lg(g,0,30,0,182,'rgba(52,59,70,0)','rgba(52,59,70,.9)','#424a57'),11);edge(g,a(-5*d),lg(g,0,30,0,182,'rgba(255,255,255,0)','rgba(255,255,255,.4)'),1.4)}
   shadow(g,band(222,1018,196,172,270,256),'rgba(0,0,0,.55)',18);
   fill(g,band(222,1018,226,211,318,312),lg(g,0,222,0,318,'#252b34','rgba(37,43,52,0)'));fill(g,band(218,1022,182,158,206,188),lg(g,0,158,0,208,'#525c6b','#333a45','#22272f'));
   fill(g,band(218,1022,206,188,213,196),'#06070a');fill(g,band(218,1022,213,196,219,203),lg(g,222,0,1018,0,'#3a424e','#8a95a5','#566070','#8a95a5','#3a424e'));fill(g,band(218,1022,219,203,232,217),lg(g,0,200,0,236,'#3a424e','#272d36'));
   for(const[e,m,c,a,b,w]of[[182,158,'255,255,255',.8,.1,1.7],[213,196,'255,255,255',.6,.08,1],[232,217,'0,0,0',.35,.15,2]])edge(g,curve(218,1022,e,m,12),lg(g,218,0,1022,0,`rgba(${c},${b})`,`rgba(${c},${a})`,`rgba(${c},${a})`,`rgba(${c},${b})`),w);
   const m=g.createLinearGradient(212,0,1028,0);[[0,0],[.15,1],[.85,1],[1,0]].forEach(([p,a])=>m.addColorStop(p,`rgba(0,0,0,${a})`));g.globalCompositeOperation='destination-in';g.fillStyle=m;g.fillRect(0,0,CW,CH)});   // the sides fade away
  front=layer(g=>{
   const s=box(538,170,164,102,13);shadow(g,s,'rgba(0,0,0,.65)',14,9);fill(g,s,'#0a0c10');fill(g,box(542.5,174.5,155,93,9),lg(g,538,170,702,272,'#2b3340','#161b23','#1d242f'));
   edge(g,path(p=>{p.moveTo(604,257);p.lineTo(636,257)}),'rgba(255,255,255,.3)',3.2);edge(g,s,lg(g,0,170,0,272,'rgba(255,255,255,.7)','rgba(255,255,255,.15)'),1.4);
   g.translate(388,262);shadow(g,oval(0),'rgba(0,0,0,.7)',10,8,17);
   for(const d of[-1,1]){g.save();g.scale(d,1);
    fill(g,shape(20,-18,46,-19,66,-19,88,-17,91,-8,91,4,88,13,68,13,50,17,26,28,20,14,18,-6,20,-18),lg(g,0,-20,0,26,'#49525f','#262c35'));
    edge(g,path(p=>{p.moveTo(36,25);p.bezierCurveTo(50,18,66,14,85,14)}),lg(g,34,0,86,0,'#e9eff7','#8793a4'),2.6);
    fill(g,shape(9,26,16,28,20,26,24,22,23,42,25,58,30,72,25,75,19,76,14,77,12,60,11,44,9,26),lg(g,0,24,0,78,'#39414d','#20252d'));
    edge(g,path(p=>{p.moveTo(11.5,40);p.bezierCurveTo(12,52,13,62,15.5,71)}),lg(g,0,34,0,72,'#dce4ee','#7a8696'),2.2);g.restore()}
   edge(g,oval(0),lg(g,0,-82,0,82,'#66707f','#3a424e','#272d36','#323944'),14.5);edge(g,oval(6.4),lg(g,0,-82,0,20,'rgba(255,255,255,.95)','rgba(255,255,255,0)'),1.5);edge(g,oval(-6.8),lg(g,0,-10,0,70,'rgba(255,255,255,0)','rgba(255,255,255,.5)'),1.3);
   const pad=shape(-30,-25,-13,-31,13,-31,30,-25,40,-10,37,16,23,31,10,37,-10,37,-23,31,-37,16,-40,-10,-30,-25);
   shadow(g,pad,'rgba(0,0,0,.5)',6,4);fill(g,pad,lg(g,0,-31,0,37,'#5b6575','#39414d','#272d36'));edge(g,pad,lg(g,0,-31,0,37,'rgba(255,255,255,.7)','rgba(255,255,255,.1)'),1.3);
   edge(g,path(p=>p.arc(0,1,11,0,7)),lg(g,0,-11,0,11,'#fff','#c4cedb','#8c97a8','#e4eaf2'),3)})}

 // ---- the level, and what it shows while it moves
 let part=0,mute=0,wave=0,born=-1e9,rolled=-1e9,old=-1,goal=null,click=0;
 const gone=()=>N.t-N.volAt>=STAY+OUT,share=()=>N.vol/TOP;
 const news=()=>{if(gone()){born=N.t;part=share();mute=N.mute?1:0;old=-1}N.volAt=N.t;N.clima=0};
 const put=v=>{v=cl(Math.round(v),0,TOP);if(v===N.vol&&!N.mute)return;news();if(v!==N.vol){old=N.vol;rolled=N.t;N.vol=v}N.mute=false};
 const reset1=reset;reset=function(){reset1();Object.assign(N,{vol:14,mute:false,volAt:-1e9});goal=null;old=-1;part=share();mute=0;born=rolled=-1e9};
 const advance1=advance;advance=function(dt){advance1(dt);
  if(goal!=null&&N.t>=click){click=N.t+CLICK;if(N.vol===goal)goal=null;else put(N.vol+Math.sign(goal-N.vol))}
  part=to(part,share(),dt,90);mute=to(mute,N.mute?1:0,dt,110);wave+=dt*(.003+.006*part)};

 // ---- the card
 const CONE=new Path2D('M-20-7L-11-7L1-17L1 17L-11 7L-20 7Z'),SLOT=curve(CX+92,CX+372,210,193,20),SKY=path(p=>{p.moveTo(CX,0);p.lineTo(CW,0);for(let x=CW;x>=CX;x-=20)p.lineTo(x,bow(x,182,158)-1);p.closePath()});
 const bar=(g,x,y,w,h)=>{g.beginPath();g.roundRect(x-w/2,y-h,w,h*2,Math.min(h,w/2));g.fill()},half=(g,x,y,rx,ry)=>{g.beginPath();g.ellipse(x,y,rx,ry,0,Math.PI,2*Math.PI);g.stroke()};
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
 function card(g){const since=N.t-N.volAt;if(since>=STAY+OUT)return;if(!back)cabin();
  const i=cl((N.t-born)/IN,0,1),x=i-1,ease=1+2.2*x**3+1.2*x*x,out=cl((since-STAY)/OUT,0,1),all=Math.min(1,i*1.6)*(1-out);if(all<.01)return;
  const s=sheet.getContext('2d'),k=sheet.width/CW,on=1-mute,hue=mix(tint(part*2-1),OFF,mute),pale=mix(mix(hue,WHITE,.62),OFF,mute);
  s.setTransform(k,0,0,k,0,0);s.clearRect(0,0,CW,CH);s.lineCap=s.lineJoin='round';s.globalAlpha=1;
  s.save();const p=box(1,1,CW-2,CH-2,40);s.clip(p);fill(s,p,lg(s,0,0,0,CH,'#1b1f26','#13161b','#0f1114'));
  for(const q of[400,840])blob(s,q,210,330,210,hue,.13*on);
  s.globalAlpha=1-.4*mute;s.drawImage(back,0,0,CW,CH);s.globalAlpha=1;if(on>.02)sound(s,hue,on);s.globalAlpha=1-.3*mute;s.drawImage(front,0,0,CW,CH);s.globalAlpha=1;
  s.save();s.beginPath();s.rect(543,175,154,92);s.clip();for(const q of[566,674])blob(s,q,262,92,74,hue,.55*on);s.restore();
  // the number: the old one leaves upward when it goes up, downward when it goes down
  const r=old<0?1:1-(1-cl((N.t-rolled)/180,0,1))**2,hop=N.vol>=old?46:-46;blob(s,122,178,150,120,hue,.2*on);
  if(r<1)F(s,String(old),122,212-hop*r,104,300,rgb(pale,1-r),'center');F(s,String(N.vol),122,212+hop*(1-r),104,300,rgb(pale,r),'center');F(s,'Volume',122,256,21,500,rgb(SOFT),'center');
  for(let i=0;i<24;i++){const a=(i+.5)/24,n=Math.max(0,1-Math.abs(a-part)*7)*on;s.fillStyle=rgb(mix(OFF,tint(a*2-1),on),.3+.7*n);bar(s,62+a*120,284,3.2,3+7*n)}
  const beat=Math.sin(Math.PI*Math.sqrt(cl(since/PULSE,0,1))),R=CW-122;blob(s,R,178,150,120,hue,.2*on);speaker(s,R-4,178,2.15*(1+.05*beat),mix(pale,INK,mute),5);F(s,N.mute?'Muted':'Sound on',R,256,21,500,rgb(mix(SOFT,INK,mute)),'center');
  // the row below: bars that grow, like the ones of the fan
  speaker(s,300,380,.95,mix(INK,OFF,mute),2.8);blob(s,360+230*part,380,120+230*part,44,hue,.26*on*Math.min(1,part*8));
  for(let i=0;i<20;i++){const q=cl(part*20-i,0,1)*on;s.fillStyle=rgb(mix([46,52,62],mix(hue,WHITE,.25),q));bar(s,356.5+i*24,380,13,3+q*(5+i*.72)*(1+.16*Math.sin(wave-i*.9)))}
  edge(s,path(p=>{p.moveTo(850,360);p.lineTo(850,400)}),'rgba(255,255,255,.14)',1.5);F(s,'MAX '+TOP,915,388,22,500,rgb(OFF),'center');edge(s,p,'rgba(255,255,255,.15)',1.5);s.restore();
  // as big as the climate pop-up, and in the same place
  const z=(.94+.06*ease-.03*out)*1220/CW,w=CW*z,h=CH*z,y=H/2-6+((1-ease)*46+out*14);
  veil(g,W/2,y+14,w*.62,h*.85,.5*all,[0,0,0]);g.globalAlpha=all;g.drawImage(sheet,(W-w)/2,y-h/2,w,h);g.globalAlpha=1;
  if(all>.9)hit((W-w)/2,y-h/2,w,h,()=>{goal=null;N.volAt=Math.min(N.volAt,N.t-STAY)})}
 const sheet=off(CW*Z,CH*Z),draw1=draw;draw=function(){draw1();if(N.wel<0)card(X)};
 return{set(v){goal=null;put(v)},turnTo(v){goal=v;click=0},mute(v){goal=null;if(!!v===N.mute)return;news();N.mute=!!v},
  loud:()=>N.mute?0:(N.vol/14)**2}                                                            // 1 is how the song was mixed
})();
