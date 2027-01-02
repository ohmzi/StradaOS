// What the climate and the volume pop-ups share, as in ClimaFace.java and Wheel.java: the colors, the cabin seen from the seats,
// and how a card comes in and leaves. Each layer of the cabin is drawn once.
const CABIN=(()=>{
 const CW=1240,CH=430,CX=620,IN=320,OUT=240;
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

 const bar=(g,x,y,w,h)=>{g.beginPath();g.roundRect(x-w/2,y-h,w,h*2,Math.min(h,w/2));g.fill()};
 // a row of 24 marks from cold to hot, or quiet to loud, that swell where it is now
 const scale=(g,x,at,on)=>{for(let i=0;i<24;i++){const a=(i+.5)/24,n=Math.max(0,1-Math.abs(a-at)*7)*on;g.fillStyle=rgb(mix(OFF,tint(a*2-1),on),.3+.7*n);bar(g,x-60+a*120,284,3.2,3+7*n)}};
 const beat=(at,ms=420)=>{const q=(N.t-at)/ms;return q>=0&&q<1?Math.sin(Math.PI*Math.sqrt(q)):0};                                       // 0, 1, 0 just after a change

 // ---- the card: panel, dash, paint.air(g) between the dash and the wheel, paint.rest(g) on top
 // One pop-up for the climate and the volume: when the other one moves while it is open, the cabin stays and what
 // is on it fades to the new one. The numbers sit in the same place, so the old ones are almost gone when the new ones come
 const[sheet,top,was,wasTop]=[0,0,0,0].map(()=>off(CW*Z,CH*Z)),SWAP=420,soft=q=>(q=cl(q,0,1))*q*(3-2*q);let who='',seenAt=-1e9,swapAt=-1e9,joined=null;
 function card(g,{name,born,since,stay,hues,on,glow=on,close},paint){if(since>=stay+OUT)return;if(!back)cabin();
  if(name!==who){if(N.t>=seenAt&&N.t-seenAt<150){for(const[a,b]of[[was,sheet],[wasTop,top]]){const w=a.getContext('2d');w.clearRect(0,0,a.width,a.height);w.drawImage(b,0,0)}swapAt=N.t;joined=born}who=name}
  seenAt=N.t;const q=(N.t-swapAt)/SWAP,i=joined===born?1:cl((N.t-born)/IN,0,1),x=i-1,ease=1+2.2*x**3+1.2*x*x,out=cl((since-stay)/OUT,0,1),all=Math.min(1,i*1.6)*(1-out);if(all<.01)return;
  const s=sheet.getContext('2d');s.setTransform(Z,0,0,Z,0,0);s.clearRect(0,0,CW,CH);s.lineCap=s.lineJoin='round';s.globalAlpha=1;
  s.save();const p=box(1,1,CW-2,CH-2,40);s.clip(p);fill(s,p,lg(s,0,0,0,CH,'#1b1f26','#13161b','#0f1114'));
  hues.forEach((h,i)=>blob(s,i?840:400,210,330,210,h,.13*glow));
  s.globalAlpha=.6+.4*on;s.drawImage(back,0,0,CW,CH);s.globalAlpha=1;if(on>.02)paint.air(s);s.globalAlpha=.7+.3*on;s.drawImage(front,0,0,CW,CH);s.globalAlpha=1;
  s.save();s.beginPath();s.rect(543,175,154,92);s.clip();hues.forEach((h,i)=>blob(s,i?674:566,262,92,74,h,.55*glow));s.restore();                // the screen in the cabin reflects it
  edge(s,p,'rgba(255,255,255,.15)',1.5);s.restore();
  const o=top.getContext('2d');o.setTransform(Z,0,0,Z,0,0);o.clearRect(0,0,CW,CH);o.lineCap=o.lineJoin='round';o.globalAlpha=1;o.save();o.clip(p);paint.rest(o);o.restore();
  const z=(.94+.06*ease-.03*out)*1220/CW,w=CW*z,h=CH*z,y=H/2-6+((1-ease)*46+out*14);
  veil(g,W/2,y+14,w*.62,h*.85,.5*all,[0,0,0]);const put=(i,a)=>{if(a>.005){g.globalAlpha=all*a;g.drawImage(i,(W-w)/2,y-h/2,w,h)}};
  if(q>=0&&q<1){put(was,1);put(sheet,soft(q));put(wasTop,soft(1-q/.62));put(top,soft((q-.38)/.62))}else{put(sheet,1);put(top,1)}g.globalAlpha=1;if(all>.9)hit((W-w)/2,y-h/2,w,h,close)}
 return{CW,CH,CX,IN,OUT,COLD,MILD,INK,SOFT,OFF,WHITE,GREEN:[53,224,143],tint,bow,path,curve,box,fill,edge,bar,scale,beat,card}
})();
