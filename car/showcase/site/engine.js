// The home screen, drawn on one 1920 x 720 canvas with the same measures, colors and timing as the app.
// features.js adds the panels on top; demo.js holds the feature list, the controls and the touches.
const W=1920,H=720,big=document.getElementById('screen'),X=big.getContext('2d'),off=(w,h)=>{const c=document.createElement('canvas');c.width=w;c.height=h;return c};
const ramp=(t,a,b)=>{const v=cl((t-a)/(b-a),0,1);return v*v*(3-2*v)},lerp=(a,b,t)=>a+(b-a)*t,out3=v=>1-(1-cl(v,0,1))**3,ease5=t=>t*t*t*(t*(t*6-15)+10);
const near=(v,g,dt,ms)=>Math.abs(g-v)<.0008?g:v+(g-v)*(1-Math.exp(-dt/ms));
const land=()=>mixd([20,22,27],[232,235,240]),ink=a=>rgb(mixd([244,246,250],[18,23,31]),a),soft=a=>rgb(mixd([152,162,178],[91,102,117]),a);
const F=(g,s,x,y,z,w,c,al='left')=>{g.font=`${w} ${z}px Roboto,"Helvetica Neue",Arial,sans-serif`;g.textAlign=al;g.fillStyle=c;g.fillText(s,x,y);return g.measureText(s).width};
// icons as pictures, one set for night and one for day
const pic={};for(const[n,d]of Object.entries(I))for(const[k,c]of[['n','#f4f6fa'],['d','#12171f'],['s','#98a2b2'],['x','#0b0d12']]){const i=new Image;i.src='data:image/svg+xml,'+encodeURIComponent(`<svg xmlns="http://www.w3.org/2000/svg" width="96" height="96" viewBox="0 0 24 24" fill="none" stroke="${c}" color="${c}" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round">${d}</svg>`);pic[n+k]=i}
const icon=(g,n,x,y,z,a=1,k)=>{g.globalAlpha=a;g.drawImage(pic[n+(k||(day>.5?'d':'n'))],x-z/2,y-z/2,z,z);g.globalAlpha=1};
const climate=['cold.jpg','warm.jpg'].map(u=>{const i=new Image;i.src=u;return i});

// what the car and the driver are doing
const N={}; // reset() fills it
function reset(){Object.assign(ui,{st:0,li:1,man:true,steer:0,doors:0,rev:false});Object.assign(N,{t:0,doors:0,turn:0,music:0,play:false,seatL:0,seatR:0,sL:0,sR:0,clima:0,warm:0,sum:0,sumAt:0,bar:1,barGoal:1,wel:-1,shown:0,turned:0,yaw:38,side:38,open:[0,0,0,0,0,0],closed:-1e9,lL:0,lR:0,air:1});for(const k of['mph','power','bat','eng','wh','brake','steer','bend'])S[k]=0;S.low=1;day=0;Y=2350;P.p=.32}
const P={p:.32,g:0,e:Array(24).fill(.1)};
let cur3=null,cv3=off(3000,H);
function advance(dt){N.t+=dt;
 ui.steer=cl((hdg(Y+60)-hdg(Y-20))*3.2,-1,1)*(S.mph>1?1:0);step(dt);S.door=[0,0,0,0,0];day=to(day,ui.li?0:1,dt,300);Y+=S.mph*dt*.0042;
 P.g+=dt/1000*(N.play?1:.05);if(N.play)P.p=(P.p+dt/180000)%1;P.e=P.e.map((v,i)=>to(v,N.play?.2+.76*Math.abs(Math.sin(P.g*(2.1+i*.37)+i*1.7)*Math.sin(P.g*3.1+i)):.1,dt,100));
 for(const[a,b,ms]of[['mus','music',260],['cl','clima',170],['w','warm',300],['bar','barGoal',260]])N[a]=to(N[a]||0,N[b],dt,ms);
 N.sL=to(N.sL,N.seatL>0?1:0,dt,160);N.sR=to(N.sR,N.seatR>0?1:0,dt,160);
 const beat=N.t%667<350;N.lL=near(N.lL,beat&&N.turn&1?1:0,dt,45);N.lR=near(N.lR,beat&&N.turn&2?1:0,dt,45);
 // the same steps as CarView.java
 const d=N.doors;if(d!==N.was){const came=d&~(N.was||0),see=came||d;if(!d&&N.was)N.closed=N.t;if(see)N.side=see&5?38:see&10?322:see&16?142:38;N.was=d}
 const any=N.open.some(o=>o>.02);if(d||any||N.t-N.closed<1100){N.shown=Math.min(1,N.shown+dt/180);if(N.shown>=1)N.turned=Math.min(1,N.turned+dt/950)}else{N.turned=Math.max(0,N.turned-dt/850);if(!N.turned)N.shown=Math.max(0,N.shown-dt/260)}
 N.yaw=N.turned?near(N.yaw,N.side,dt,190):N.side;N.open=N.open.map((o,i)=>near(o,d>>i&1&&N.turned>.72?1:0,dt,d>>i&1?230:130))}
const hdg=y=>{const a=wp(0,y),b=wp(0,y+30);return Math.atan2(b[0]-a[0],b[1]-a[1])};

// ---- layers
const MZ=.6,mc=off(2230,650),mg=mc.getContext('2d');
function ground(g){const Q=1/900,yc=430,my=505;map(mg,mc.width,mc.height,mc.width/2,my,1.05*MZ*1.25,1500);g.imageSmoothingEnabled=true;
 // tilt: each screen row shows a wider or narrower strip of the flat map
 for(let y=0;y<H;y+=3){const u=yc-y,k=1-u*Q,d=u/k,d2=(u-3)/(1-(u-3)*Q),sw=Math.min(mc.width,W*MZ/k);g.drawImage(mc,(mc.width-sw)/2,my-d*MZ,sw,Math.max(.5,(d-d2)*MZ),0,y,W,3.6)}
 g.fillStyle=lg(g,0,0,0,150,rgb(land(),1),rgb(land(),0));g.fillRect(0,0,W,150)}
const veil=(g,x,y,rx,ry,a,c=land())=>{if(a<.01)return;g.save();g.translate(x,y);g.scale(rx,ry);const q=g.createRadialGradient(0,0,0,0,0,1);[[0,1],[.45,.86],[.75,.34],[1,0]].forEach(([p,k])=>q.addColorStop(p,rgb(c,a*k)));g.fillStyle=q;g.fillRect(-1,-1,2,2);g.restore()};
const AMB=[255,176,46];
function flat(g,a){if(a<.01)return;g.save();g.globalAlpha=a;const y=S.steer*.05;car(g,372,396,452,{yaw:y});g.translate(372,396);g.rotate(-Math.PI/2+y);g.scale(.452,.452);g.translate(-500,0);
 for(const[d,l]of[[-1,N.lL],[1,N.lR]])if(l>.02){blob(g,948,128*d,120,95,[255,154,31],.95*l);blob(g,28,116*d,120,95,[255,154,31],.95*l);g.lineCap='round';g.lineWidth=13;g.strokeStyle=rgb([255,180,60],l);g.beginPath();g.moveTo(905,142*d);g.lineTo(955,118*d);g.moveTo(22,98*d);g.lineTo(40,126*d);g.stroke()}g.restore()}
const R3=Math.PI/180;
function solid(g,p){if(!cur3||p.a<.01)return;cur3({yaw:p.yaw*R3,pitch:p.pitch*R3,dist:14,zoom:28*p.len/(4.88*H),light:p.light,turn:p.turn||[N.lL,N.lR],dim:p.dim,sweep:p.sweep,night:p.night==null?1-day:p.night,doors:p.open?p.open.slice(0,4):[0,0,0,0],trunk:p.open?p.open[4]:0,hood:p.open?p.open[5]:0,col:N.col});g.globalAlpha=p.a;g.drawImage(cv3,p.cx-1500,p.cy-360);g.globalAlpha=1}
const DOOR=d=>d&16?'Trunk open':d&32?'Hood open':d===1?'Driver door open':d===2?'Passenger door open':d===4?'Rear left door open':d===8?'Rear right door open':d?'Doors open':'';
function left(g,a=1){const t=ease5(N.turned),ajar=N.doors!==0||N.shown>.3,c=ajar?AMB:S.glow,tone=rgb(mix(c,day>.5?[0,0,0]:[255,255,255],day>.5?.45:.45),a);
 veil(g,250,380,540,540,.95*a);blob(g,372+84*t,416,300,340,c,.22*a);
 flat(g,(1-N.shown)*a);
 if(N.shown>0)solid(g,{yaw:lerp(180,N.yaw,t),pitch:90-71*t,len:452+120*t,cx:372+84*t,cy:396-24*t,light:S.low,open:N.open,a:N.shown*a});
 g.globalAlpha=a;F(g,String(Math.round(S.mph)),36,266,148,300,ink());F(g,'mph',42,300,28,400,soft());g.beginPath();g.arc(50,350,7,0,7);g.fillStyle=rgb(c);g.fill();
 let y=388,l='';for(const q of(DOOR(N.doors)||NAME[S.st]).split(' ')){if(l&&(l+' '+q).length>12){F(g,l,42,y,28,500,tone);y+=34;l=q}else l=l?l+' '+q:q}F(g,l,42,y,28,500,tone);
 F(g,'538 mi',42,536,28,500,ink());F(g,'Range',42,562,19,400,soft());g.globalAlpha=1}
const DOCK=['radio','bt','cam','web','file','set','apps'];
function seat(g,x,y,lv,a,flip){if(a<.02)return;g.save();g.translate(x,y);g.globalAlpha=a;if(flip){g.translate(40,0);g.scale(-1,1)}g.lineCap=g.lineJoin='round';g.lineWidth=2.4;g.strokeStyle=ink();g.stroke(new Path2D('M8 7C6 7 5 9 5.6 11L10.5 30C11 32 12.500 33 14.500 33L29 33C32.500 33 32.500 28 29 28L18.500 28C16.600 28 15.800 27 15.300 25.200L11 9.400C10.600 7.800 9.600 7 8 7Z'));
 for(let i=0;i<3;i++){const lit=i<lv,q=19+i*5.6,d=Math.sin((N.t/2000-i*.18)*6.283);g.beginPath();g.moveTo(q,23);g.bezierCurveTo(q-3.4-d,19,q+3.4+d,15,q,10.5);g.strokeStyle=lit?rgb([255,122,47],.8+.2*d):ink(.2);g.stroke()}g.restore()}
function chrome(g,a=1){g.globalAlpha=a;const tw=F(g,'6:12 PM',28,46,40,500,ink());F(g,'Thursday, December 31',28+tw+16,46,19,400,soft());g.globalAlpha=1;
 F(g,'Go to…',W/2+14,42,18,500,ink(a),'center');g.globalAlpha=a;g.beginPath();g.moveTo(918,28);g.lineTo(925,44);g.lineTo(918,40);g.lineTo(911,44);g.closePath();g.fillStyle='#fe3211';g.fill();g.globalAlpha=1;
 const s=(1-N.bar)*62;icon(g,'wifi',1622-s,36,26,a,'s');icon(g,'bt',1664-s,36,24,a,'s');icon(g,'cloud',1708-s,36,28,a);F(g,'34°F',1730-s,43,19,500,ink(a));F(g,'Clear',1782-s,43,17,400,soft(a));
 g.globalAlpha=a;g.beginPath();g.arc(1871,38,23,0,7);g.fillStyle=rgb(mixd([38,41,49],[255,255,255]));g.fill();icon(g,'set',1871,38,26,a);if(N.bar<.98){g.globalAlpha=a*(1-N.bar);g.beginPath();g.arc(1812,38,23,0,7);g.fill();icon(g,'apps',1812,38,26,a*(1-N.bar))}g.globalAlpha=1;
 DOCK.forEach((n,i)=>icon(g,n,643+i*105.7,668+60*(1-N.bar),42,a*N.bar));
 g.globalAlpha=a;icon(g,'fan',58,668,32,a,'s');F(g,'72°',88,678,29,400,ink(a));F(g,'72°',W-42,678,29,400,ink(a),'right');seat(g,168,648,N.seatL,N.sL*a);seat(g,W-152,648,N.seatR,N.sR*a,true);g.globalAlpha=1;
 F(g,'Sample map',W/2,610-0,12,400,soft(.6*a),'center')}
function music(g,a){if(a<.01)return;g.save();g.globalAlpha=1;veil(g,1700,370,500,530,.95*a);blob(g,1694,270,420,360,[255,110,90],.24*a);g.translate(48*(1-a),0);g.globalAlpha=a;const x=1692;
 g.save();g.beginPath();g.roundRect(x-94,121,188,188,30);g.clip();g.fillStyle=lg(g,x-94,121,x+94,309,'#ff7a5a','#5a3cbe');g.fillRect(x-94,121,188,188);for(let i=0;i<5;i++){const q=P.g*.4+i*1.3;g.beginPath();g.arc(x+45*Math.cos(q),225+38*Math.sin(q*1.3),68-i*10,0,7);g.fillStyle=i%2?'rgba(90,60,190,.5)':'rgba(255,255,255,.16)';g.fill()}g.restore();
 const ring=new Path2D;ring.roundRect(x-103,112,206,206,38);g.lineWidth=4;g.strokeStyle=ink(.16);g.stroke(ring);g.strokeStyle='#fe5a3c';g.setLineDash([760*P.p,2000]);g.lineDashOffset=0;g.stroke(ring);g.setLineDash([]);
 F(g,'Night Harbor',x,356,28,500,ink(),'center');F(g,'Paper Lanterns',x,388,20,400,soft(),'center');
 for(let i=0;i<24;i++){const v=Math.max(6,P.e[i]*43);g.beginPath();g.roundRect(x-144+i*12,428-v/2,6,v,3);g.fillStyle=rgb(mix([255,110,90],day>.5?[20,20,30]:[255,255,255],.35));g.fill()}
 const m=Math.round(215*P.p);F(g,`${Math.floor(m/60)}:${String(m%60).padStart(2,'0')}  /  3:35`,x,472,16,400,soft(),'center');icon(g,'prev',x-108,535,40,a);icon(g,'next',x+108,535,40,a);g.globalAlpha=a;g.beginPath();g.arc(x,535,43,0,7);g.fillStyle=ink();g.fill();icon(g,N.play?'pause':'play',x,535,42,a,day>.5?'n':'x');g.restore()}
function summary(g){const t=N.t-N.sumAt;if(!N.sumAt)return;N.so=N.sum?1:Math.max(0,(N.so??1)-.06*STEP/16);const o=N.so;if(o<=0)return;
 g.save();const c=land(),a=out3(t/450)*o,q=lg(g,700,0,900,0,rgb(c,0),rgb(c,.97*a));sc.clearRect(0,0,W,H);sc.fillStyle=q;sc.fillRect(0,0,W,H);sc.globalCompositeOperation='destination-in';sc.fillStyle=(()=>{const z=sc.createLinearGradient(0,40,0,640);z.addColorStop(0,'#0000');z.addColorStop(.13,'#000');z.addColorStop(.9,'#000');z.addColorStop(1,'#0000');return z})();sc.fillRect(0,0,W,H);sc.globalCompositeOperation='source-over';g.drawImage(sm,0,0);
 g.translate(850,0);const A=(d,w)=>out3((t-d)/w)*o,a0=A(120,500);F(g,'You arrived',0,150+14*(1-a0),52,300,ink(a0));F(g,'Thu, Dec 31  ·  5:40 – 6:12 PM',3,190+14*(1-a0),22,400,soft(a0));F(g,'All drives  ›',960,150,22,500,soft(a0),'right');
 const n=[A(300,1000),A(420,1000),A(540,1000)];[[(MILES*n[0]).toFixed(1),'mi','Distance'],[(53.5*n[1]).toFixed(1),'mpg','Average'],[String(Math.round(32*n[2])),'min','Driving time']].forEach(([v,k,l],i)=>{const e=Math.min(1,n[i]*2)*o,r=18*(1-n[i]),w=F(g,v,i*350,296+r,88,300,ink(e));F(g,k,i*350+w+10,296+r,28,400,soft(e));F(g,l,i*350+4,336+r,22,400,soft(e))});
 const gr=A(700,1000),col=day>.5?['#2f7fe0','#f08a24','#22a565']:['#4da3ff','#ff9a4a','#35e08f'],sh=SHARE.map(v=>v/100);let x=0;g.fillStyle=ink(.1*o);g.beginPath();g.roundRect(0,392,960,16,8);g.fill();g.save();g.beginPath();g.rect(0,388,960*gr,24);g.clip();g.globalAlpha=o;sh.forEach((v,i)=>{const w=v*960;g.beginPath();g.roundRect(x,392,w-(i<2?6:0),16,8);g.fillStyle=col[i];g.fill();x+=w});g.restore();
 ['Battery','Engine','Charging'].forEach((l,i)=>{const e=A(900+120*i,500);g.globalAlpha=e;g.beginPath();g.arc(i*350+8,454,7,0,7);g.fillStyle=col[i];g.fill();g.globalAlpha=1;const w=F(g,Math.round(sh[i]*100*gr)+'%',i*350+26,464,32,500,ink(e));F(g,l,i*350+36+w,464,22,400,soft(e))});
 F(g,`Your best drive this month  ·  ${(MILES/53.5).toFixed(2)} gal of gas`,2,556,25,500,rgb(day>.5?[27,127,78]:[53,224,143],A(1500,500)));g.restore()}
const sm=off(W,H),sc=sm.getContext('2d');
function clima(g){const a=N.cl||0;if(a<.01)return;const z=.94+.06*a,w=1220*z,h=w*climate[0].height/climate[0].width;g.save();g.globalAlpha=.45*a;g.fillStyle='#000';g.fillRect(0,0,W,H);g.beginPath();g.roundRect((W-w)/2,(H-h)/2-6+30*(1-a),w,h,46*z);g.clip();g.globalAlpha=a;g.drawImage(climate[0],(W-w)/2,(H-h)/2-6+30*(1-a),w,h);g.globalAlpha=a*(N.w||0);g.drawImage(climate[1],(W-w)/2,(H-h)/2-6+30*(1-a),w,h);g.restore()}
// the welcome, same timing as CarWelcome.java
const ON=1750,HOLD=4300,MOVE=1300;
function welcome(g){const t=N.wel,o=ramp(t,0,HOLD),m=ramp(t,HOLD,HOLD+MOVE),wink=Math.max(ramp(t,250,310)-ramp(t,520,640),ramp(t,800,860)-ramp(t,1070,1190)),lamp=t<ON-250?0:t<ON-90?.55*ramp(t,ON-250,ON-150):t<ON?.22:lerp(.22,1,ramp(t,ON,ON+220)),lit=ramp(t,ON-60,ON+1100),b=1-ramp(t,HOLD+120,HOLD+MOVE*.85);
 g.save();g.globalAlpha=b;g.fillStyle='#08090c';g.fillRect(0,0,W,H);g.globalAlpha=b*lit;g.fillStyle=lg(g,0,360,0,720,'#08090c','#14171d','#0a0b0f');g.fillRect(0,360,W,360);g.restore();blob(g,W*.655,396,756,756,[110,139,184],.18*lit*b);
 const a=1-ramp(t,HOLD+MOVE-60,HOLD+MOVE+290);solid(g,{yaw:lerp(lerp(16,37,o),180,m),pitch:lerp(lerp(3.5,9,o),90,m),len:lerp(1080,452,m),cx:lerp(W*.655,372,m),cy:lerp(415,396,m),light:lamp,turn:[wink,wink],dim:lerp(.035,1,lit),sweep:lerp(3.6,-3.8,cl((t-350)/1500,0,1)),night:1,a});
 const w=1-ramp(t,HOLD,HOLD+350),l=(s,y,z,c,k,f)=>{F(g,s,110,y+16*(1-k),z,f,rgb(c,k*w))};l('Good evening',372,72,[242,245,250],ramp(t,ON+50,ON+650),300);l(Math.round(N.miles)+' mi range  ·  34°F',446,25,[174,184,200],ramp(t,ON+550,ON+1150),400);return a}
let STEP=16;
