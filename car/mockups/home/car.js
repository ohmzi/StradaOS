// The car seen from above and its short sample drive (same drawing as the card mock-ups)
const BLUE=[77,163,255],GREEN=[53,224,143],AMBER=[255,154,74],GREY=[111,120,134];
const NAME=['Stopped','Battery is driving','Engine and battery','Engine drives','Engine drives and charges','Braking charges'];
const rgb=(c,a=1)=>`rgba(${c.map(Math.round)},${a})`,mix=(a,b,q)=>a.map((x,i)=>x+(b[i]-x)*q),to=(v,g,dt,ms)=>v+(g-v)*(1-Math.exp(-dt/ms)),cl=(x,a,b)=>Math.max(a,Math.min(b,x));
const ui={st:-1,li:1,steer:0,man:false,doors:0,rev:false};
const S={mph:0,power:0,bat:0,eng:0,wh:0,brake:0,low:1,high:0,steer:0,rev:0,cB:BLUE,cW:BLUE,glow:GREY,flow:0,roll:0,road:0,door:[0,0,0,0,0],st:0,bend:0};
// ---- the car: 1000 long, nose at x=1000, y=0 down the middle (same outline as the app)
const sym=a=>{const p=new Path2D();p.moveTo(a[0],a[1]);for(let i=2;i<a.length;i+=6)p.bezierCurveTo(...a.slice(i,i+6));for(let i=a.length-6;i>=2;i-=6)p.bezierCurveTo(a[i+2],-a[i+3],a[i],-a[i+1],a[i-2],-a[i-1]);p.closePath();return p};
const cur=(d,a)=>{const p=new Path2D();p.moveTo(a[0],a[1]*d);p.bezierCurveTo(a[2],a[3]*d,a[4],a[5]*d,a[6],a[7]*d);return p};
const BODY=sym([8,0,8,-60,10,-108,24,-138,38,-166,76,-177,132,-182,260,-190,420,-191,560,-190,700,-189,800,-189,868,-178,930,-167,966,-134,982,-90,992,-58,996,-28,996,0]);
const WIND=sym([600,0,600,-50,603,-92,612,-122,650,-134,690,-146,722,-152,742,-100,748,-50,748,0]),REAR=sym([172,0,172,-50,176,-100,192,-144,226,-136,258,-128,286,-120,296,-84,299,-44,299,0]),ROOF=sym([304,0,304,-44,301,-84,292,-120,390,-130,510,-130,606,-122,598,-92,595,-50,595,0]);
const SIDE=d=>{const p=new Path2D(),a=[304,-130,400,-134,500,-134,600,-130,640,-140,676,-150,706,-160,560,-172,360,-172,212,-154,246,-146,276,-138,304,-130];p.moveTo(a[0],a[1]*d);for(let i=2;i<a.length;i+=6)p.bezierCurveTo(a[i],a[i+1]*d,a[i+2],a[i+3]*d,a[i+4],a[i+5]*d);return p},SD=[SIDE(-1),SIDE(1)];
const HL=[-1,1].map(d=>cur(d,[912,-156,944,-146,966,-122,976,-92])),TL=[-1,1].map(d=>cur(d,[18,-84,18,-118,28,-144,58,-160]));
const lg=(g,x,y,X,Y,...c)=>{const q=g.createLinearGradient(x,y,X,Y);c.forEach((k,i)=>q.addColorStop(i/(c.length-1),k));return q};
const blob=(g,x,y,rx,ry,c,a)=>{if(a<.01)return;g.save();g.translate(x,y);g.scale(rx,ry);const q=g.createRadialGradient(0,0,0,0,0,1);q.addColorStop(0,rgb(c,a));q.addColorStop(.35,rgb(c,a*.45));q.addColorStop(.7,rgb(c,a*.1));q.addColorStop(1,rgb(c,0));g.fillStyle=q;g.fillRect(-1,-1,2,2);g.restore()};
const LINES={bat:[[430,0],[734,0]],eng:[[866,0],[806,0]]};
function pt(p,q){if(p.length===2)return[p[0][0]+(p[1][0]-p[0][0])*q,p[0][1]+(p[1][1]-p[0][1])*q];const r=1-q,b=[r*r*r,3*r*r*q,3*r*q*q,q*q*q];return[0,1].map(k=>p.reduce((s,c,i)=>s+c[k]*b[i],0))}
function stream(g,p,c,a,back,n){const seg=(f,t)=>{g.beginPath();for(let i=0;i<=8;i++){const q=pt(p,f+(t-f)*i/8);i?g.lineTo(...q):g.moveTo(...q)}g.stroke()};
 g.lineCap='round';g.strokeStyle='rgba(8,10,14,.7)';g.lineWidth=17;seg(0,1);g.strokeStyle='rgba(174,183,198,.28)';g.lineWidth=3;seg(0,1);if(a<.02)return;
 for(const[w,o]of[[46,.09],[27,.2],[12,.6]]){g.lineWidth=w;g.strokeStyle=rgb(c,o*a);seg(0,1)}
 for(let i=0;i<n+1;i++){let q=(i+S.flow*2%1)/n;const f=q-.55/n;for(let j=0;j<3;j++){let A=cl(f+(q-f)*j/3,0,1),B=cl(q,0,1);if(B-A<.01)continue;if(back)[A,B]=[1-B,1-A];g.lineWidth=4+j*2.6;g.strokeStyle=rgb(mix(c,[255,255,255],.35+.3*j),(.35+.3*j)*a);seg(A,B)}}}
function tyre(g,x,y,rot,lit){g.save();g.translate(x,y);g.rotate(rot);g.beginPath();g.roundRect(-62,-21,124,42,13);g.fillStyle='#0a0c10';g.fill();g.lineWidth=3.4;g.strokeStyle=rgb(mix([89,97,111],S.cW,lit),.75);g.save();g.clip();for(let q=-70+S.roll%15;q<70;q+=15){g.beginPath();g.moveTo(q,-13);g.lineTo(q,13);g.stroke()}g.restore();g.lineWidth=2.4;g.strokeStyle=rgb(mix([125,134,148],S.cW,lit),.95);g.beginPath();g.roundRect(-62,-21,124,42,13);g.stroke();g.restore()}
function car(g,cx,cy,len,opt={}){const k=len/1000;g.save();g.translate(cx,cy);g.rotate(-Math.PI/2+(opt.yaw||0));g.scale(k,k);g.translate(-500,0);
 // light thrown on the road
 for(const d of[-1,1]){const L=S.low+S.high*.8,R=420+S.high*380;if(L>.02){g.save();g.translate(962,124*d);g.rotate(S.steer*.25);g.scale(1,d);const q=g.createRadialGradient(0,0,10,0,0,R);q.addColorStop(0,`rgba(222,234,255,${.50*L})`);q.addColorStop(.35,`rgba(214,228,255,${.20*L})`);q.addColorStop(1,'rgba(214,228,255,0)');g.fillStyle=q;for(let i=0;i<16;i++){const w=.05+i*.024;g.globalAlpha=.115;g.beginPath();g.moveTo(-10,-6-i);g.arc(0,0,R,-w-.07,w);g.lineTo(-10,6+i*.7);g.fill()}g.restore()}
  if(S.rev>.02){blob(g,-70,118*d,130,90,[235,240,255],.55*S.rev)}}
 blob(g,500,10,640,300,[0,0,0],.75);
 for(const d of[-1,1]){g.fillStyle=lg(g,0,-226*d,0,-184*d,d<0?'#7b8494':'#4a5260','#2a2f39');const p=new Path2D(),a=[676,-184,668,-196,656,-212,658,-220,660,-227,676,-226,688,-219,700,-212,710,-198,716,-184];p.moveTo(a[0],a[1]*d);for(let i=2;i<a.length;i+=6)p.bezierCurveTo(a[i],a[i+1]*d,a[i+2],a[i+3]*d,a[i+4],a[i+5]*d);g.fill(p)}
 // open doors, trunk
 [[640,-186,-1,-1],[640,186,1,-1],[440,-188,-1,-1],[440,188,1,-1]].forEach(([x,y,d],i)=>{const o=S.door[i];if(o<.02)return;g.save();g.translate(x,y);g.rotate(-d*o*1.0);const len=i<2?-178:-158;g.beginPath();g.roundRect(len,-7,-len,14,6);g.fillStyle='#59636f';g.fill();g.lineWidth=2.4;g.strokeStyle='#ffb457';g.stroke();g.restore();blob(g,x-80,y+d*60,120,80,[255,180,87],.25*o)});
 g.fillStyle=lg(g,0,-190,0,190,'#8a94a5','#434b59','#2d3440','#2a303b','#2e343f','#3a414e','#5a6373');g.fill(BODY);g.fillStyle=lg(g,0,0,1000,0,'rgba(8,10,14,.42)','rgba(8,10,14,0)','rgba(8,10,14,0)','rgba(8,10,14,0)','rgba(8,10,14,.36)');g.fill(BODY);
 g.lineCap='round';for(const d of[-1,1]){g.lineWidth=2;g.strokeStyle='rgba(255,255,255,.28)';g.stroke(cur(d,[742,-112,820,-112,910,-96,972,-62]));g.strokeStyle='rgba(0,0,0,.42)';g.lineWidth=2.6;for(const a of[[728,-160,800,-164,880,-156,934,-128],[178,-150,130,-152,80,-146,44,-126],[44,-126,34,-90,31,-40,31,0],[684,-188,690,-176,694,-168,700,-161],[452,-190,452,-180,452,-172,452,-166],[268,-189,256,-178,244,-166,236,-156]])g.stroke(cur(d,a))}
 g.fillStyle=lg(g,600,-150,748,150,'#242b37','#0c0f14','#0c0f14','#1a202a');g.fill(WIND);g.fillStyle=lg(g,172,-140,299,140,'#242b37','#0c0f14','#1a202a');g.fill(REAR);SD.forEach(p=>{g.fillStyle='#10141a';g.fill(p)});
 g.fillStyle=lg(g,0,-130,0,130,'#4a5260','#2a303b','#20252e','#262b35','#343a46');g.fill(ROOF);g.lineWidth=1.8;g.strokeStyle='rgba(255,255,255,.2)';[ROOF,WIND,REAR].forEach(p=>g.stroke(p));
 if(S.door[4]>.02){g.lineWidth=5;g.strokeStyle=rgb([255,180,87],S.door[4]);g.beginPath();g.moveTo(170,-140);g.bezierCurveTo(60,-150,20,-120,20,0);g.bezierCurveTo(20,120,60,150,170,140);g.stroke();blob(g,90,0,130,170,[255,180,87],.4*S.door[4])}
 g.lineWidth=2.8;g.strokeStyle=lg(g,0,-190,0,190,'rgba(255,255,255,.95)','rgba(255,255,255,.38)','rgba(255,255,255,.35)','rgba(255,255,255,.7)');g.stroke(BODY);
 // lamps
 const on=Math.max(S.low,S.high);HL.forEach((p,i)=>{const d=i?1:-1;blob(g,952,130*d,90,70,[207,224,255],.75*on);g.lineWidth=9;g.strokeStyle=rgb(mix([86,95,110],[255,255,255],on),1);g.stroke(p)});
 const tail=Math.max(.35*S.low,S.brake);TL.forEach((p,i)=>{const d=i?1:-1;blob(g,24,122*d,110,86,[255,43,58],.9*tail);g.lineWidth=9;g.strokeStyle=rgb(mix([92,38,46],[255,64,76],cl(tail*1.6,0,1)),1);g.stroke(p)});
 // drivetrain
 for(const d of[-1,1]){blob(g,800,172*d,130,84,S.cW,.55*S.wh);tyre(g,800,174*d,S.steer*.62,S.wh);tyre(g,190,174*d,0,0)}
 const br=S.st===5,wb=br;stream(g,LINES.bat,S.cB,S.bat,br||S.st===4,4);for(const d of[-1,1])stream(g,[[770,34*d],[770,78*d],[800,84*d],[800,146*d]],S.cW,S.wh,wb,2);stream(g,LINES.eng,AMBER,S.eng,false,1);
 blob(g,362,0,180,180,S.cB,.6*S.bat);g.beginPath();g.roundRect(294,-94,136,188,18);g.fillStyle='#101319';g.fill();g.lineWidth=4;g.strokeStyle=rgb(mix([125,134,148],S.cB,S.bat));g.stroke();
 for(let i=0;i<8;i++){const b=.5+.5*Math.sin((S.flow*2+(br||S.st===4?i:-i)*.09)*6.283);g.beginPath();g.roundRect(308,-80+i*20.4,108,14.5,5);g.fillStyle=rgb(mix([43,49,60],S.cB,S.bat*(.18+.34*b)));g.fill()}
 blob(g,912,0,140,160,AMBER,.62*S.eng);g.beginPath();g.roundRect(864,-80,94,160,18);g.fillStyle='#101319';g.fill();g.strokeStyle=rgb(mix([125,134,148],AMBER,S.eng));g.stroke();
 for(let i=0;i<4;i++){const b=Math.sin((S.flow*5+(i===1||i===2?.5:0))*6.283)*S.eng;g.beginPath();g.arc(911,-55+i*36.6,10+2.8*b,0,7);g.fillStyle=rgb(mix([74,82,96],AMBER,S.eng*(.6+.35*b)));g.fill()}
 blob(g,770,0,115,115,S.cW,.7*S.wh);g.beginPath();g.arc(770,0,40,0,7);g.fillStyle='#101319';g.fill();g.strokeStyle=rgb(mix([125,134,148],S.cW,S.wh));g.stroke();g.save();g.translate(770,0);g.rotate(S.road/60*(br?-1:1));g.lineWidth=5.5;g.strokeStyle=rgb(mix([89,97,111],S.cW,S.wh));for(let i=0;i<6;i++){g.rotate(Math.PI/3);g.beginPath();g.moveTo(0,13);g.lineTo(0,26);g.stroke()}g.restore();
 g.restore()}
// a short drive: seconds, state, speed, steering
const D=[[0,0,0,0],[2,1,9,0],[5,1,18,.7],[7.5,2,30,.15],[10.5,2,44,0],[13,4,47,-.12],[17,4,48,.1],[19,3,49,0],[21,5,40,0],[24,5,18,-.2],[26,1,15,-.8],[29,5,6,-.2],[31,0,0,0],[33,0,0,0]];
let T=0,last=0;
function step(dt){T=(T+dt/1000)%33;let i=0;while(i<D.length-2&&D[i+1][0]<=T)i++;const a=D[i],b=D[i+1],q=cl((T-a[0])/(b[0]-a[0]),0,1),e=q*q*(3-2*q);let st=a[1],v=a[2]+(b[2]-a[2])*e,sr=a[3]+(b[3]-a[3])*e;
 if(ui.st>=0){st=ui.st;v=[0,16,38,48,46,24][st];sr=0}if(ui.rev){st=ui.st===0?0:1;v=st?3:0}if(ui.man)sr=ui.steer;
 S.st=st;const bat=[1,2,4,5].includes(st),eng=[2,3,4].includes(st),grn=st>3;S.mph=ui.st>=0||ui.rev?to(S.mph,v,dt,500):v;S.bat=to(S.bat,+bat,dt,130);S.eng=to(S.eng,+eng,dt,130);S.wh=to(S.wh,+(st>0),dt,130);S.brake=to(S.brake,+(st===5),dt,90);
 S.low=to(S.low,+(ui.li>0),dt,140);S.high=to(S.high,+(ui.li>1),dt,140);S.rev=to(S.rev,+ui.rev,dt,140);S.steer=to(S.steer,sr,dt,160);S.bend=to(S.bend,S.mph>1?sr:0,dt,500);[1,2,4,8,16].forEach((m,j)=>S.door[j]=to(S.door[j],+!!(ui.doors&m),dt,160));
 const q2=1-Math.exp(-dt/110);if(bat)S.cB=mix(S.cB,grn?GREEN:BLUE,q2);S.cW=mix(S.cW,st===5?GREEN:st===3||st===4?AMBER:BLUE,q2);S.glow=mix(S.glow,[GREY,BLUE,AMBER,AMBER,AMBER,GREEN][st],q2);S.power=to(S.power,[0,.22,.72,.4,.34,-.75][st],dt,260);
 const dir=ui.rev?-1:1;S.flow=(S.flow+dt*.00055)%1000;S.roll=(S.roll+S.mph*dt*.0042*dir+1500)%1500;S.road=(S.road+S.mph*dt*.0075*dir+4200)%4200}
