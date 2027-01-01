// What you hear. Every sound is made here, from noise and plain tones; there are no recordings.
// frame() looks at what the car is doing (N, S, ui) and plays what changed since the last look, so the sound follows
// the drive, the tour and your own taps alike. t is the time of the audio clock, so a whole drive can also be rendered at once.
function carSound(ctx,to_=ctx.destination){
 const gain=(v,to)=>{const g=ctx.createGain();g.gain.value=v;if(to)g.connect(to);return g},filt=(type,f,q,to)=>{const b=ctx.createBiquadFilter();b.type=type;b.frequency.value=f;b.Q.value=q;b.connect(to);return b};
 const limit=ctx.createDynamicsCompressor();limit.threshold.value=-12;limit.ratio.value=6;limit.attack.value=.003;limit.release.value=.18;limit.connect(gain(.82,to_));
 const out=gain(0,limit),fx=gain(1,out),tune=gain(0,out);
 const buf=(s,f)=>{const n=Math.ceil(s*ctx.sampleRate),b=ctx.createBuffer(1,n,ctx.sampleRate),d=b.getChannelData(0);for(let i=0;i<n;i++)d[i]=f(i/ctx.sampleRate,i);return b};
 const NOISE=buf(4,()=>Math.random()*2-1),loop=(b,to)=>{const s=ctx.createBufferSource();s.buffer=b;s.loop=true;s.connect(to);s.start(0,Math.random()*b.duration);return s};
 // a little room around the chimes and the music
 const room=ctx.createConvolver();room.buffer=buf(.9,t=>(Math.random()*2-1)*Math.exp(-t*6.5)*.5);const wet=gain(.22,out);room.connect(wet);tune.connect(room);

 // ---- sounds that go on: [level, color] are moved by frame()
 const bed=(type,f,q)=>{const g=gain(0,fx),b=filt(type,f,q,g);loop(NOISE,b);return{g:g.gain,f:b.frequency}};
 const road=bed('lowpass',200,.4),tires=bed('bandpass',420,.6),wind=bed('bandpass',900,.4),rush=bed('bandpass',650,.5),fan=bed('bandpass',520,.5),pads=bed('bandpass',2600,1.2),outside=bed('lowpass',700,.3);
 const tone=(type,f,to)=>{const o=ctx.createOscillator();o.type=type;o.frequency.value=f;o.connect(to);o.start();return o.frequency};
 const eng=gain(0,fx),engF=filt('lowpass',260,.8,eng),e1=tone('sawtooth',40,engF),e2=tone('triangle',80,engF),e3=tone('sawtooth',60.6,engF);     // the gas engine
 const mot=gain(0,fx),m1=tone('sine',200,mot),m2=tone('sine',402,gain(.35,mot));                                                          // the electric motor
 const bugs=gain(0,fx);loop(buf(1.9,t=>{const k=t<.62?t%.062/.062:t>.95&&t<1.4?(t-.95)%.064/.064:-1;return k<0||k>.55?0:Math.sin(Math.PI*k/.55)*Math.sin(6.2832*4300*t)*.5}),bugs);   // a warm evening outside
 const last=new Map,move=(p,v,t,ms=90)=>{const w=last.get(p);if(w!=null&&Math.abs(v-w)<=Math.abs(w)*.004+1e-5)return;last.set(p,v);p.setTargetAtTime(v,t,ms/1000)};

 // ---- sounds that happen once
 const side=(x,to=fx)=>{const p=ctx.createStereoPanner();p.pan.value=x;p.connect(to);return p};
 const env=(t,v,a,d,to)=>{const g=gain(0,to);g.gain.setValueAtTime(0,t);g.gain.linearRampToValueAtTime(v,t+a);g.gain.exponentialRampToValueAtTime(v*.001,t+a+d);return g};
 const puff=(t,v,a,d,type,f,q,to=fx,f2)=>{const s=ctx.createBufferSource(),b=filt(type,f,q,env(t,v,a,d,to));if(f2){b.frequency.setValueAtTime(f,t);b.frequency.exponentialRampToValueAtTime(f2,t+a+d)}s.buffer=NOISE;s.connect(b);s.start(t,Math.random()*3);s.stop(t+a+d+.02)};
 const note=(t,f,v,d,{to=fx,type='sine',a=.006,f2,echo}={})=>{const o=ctx.createOscillator(),g=env(t,v,a,d,to);o.type=type;o.frequency.setValueAtTime(f,t);if(f2)o.frequency.exponentialRampToValueAtTime(f2,t+d*.7);o.connect(g);if(echo)g.connect(room);o.start(t);o.stop(t+a+d+.02)};
 const click=(t,v,f,to)=>{puff(t,v,.0008,.014,'bandpass',f,2.2,to);note(t,f*.42,v*.3,.02,{to,a:.001})};
 const bell=(t,f,v,d)=>{note(t,f,v,d,{echo:1});note(t,f*2,v*.22,d*.5,{echo:1});note(t,f*3.01,v*.07,d*.25)};
 const beep=(t,f,v,d)=>{for(const[k,w]of[[1,1],[2,.28],[3,.1]]){const g=gain(0,fx),o=ctx.createOscillator();g.gain.setValueAtTime(0,t);g.gain.linearRampToValueAtTime(v*w,t+.008);g.gain.setValueAtTime(v*w,t+d);g.gain.linearRampToValueAtTime(0,t+d+.05);o.frequency.value=f*k;o.connect(g);g.connect(room);o.start(t);o.stop(t+d+.07)}};
 const SIDE=[-.55,.55,-.7,.7,0,0];
 const opens=(t,i)=>{const p=side(SIDE[i]);
  if(i>3){puff(t,.5,.002,.05,'bandpass',900,1,p);note(t,120,.5,.1,{to:p,f2:70,a:.002});click(t+.05,.3,1900,p);puff(t+.08,.1,.3,.55,'bandpass',700,.8,p,1500);return}                 // trunk, hood: the lock lets go, the struts lift
  click(t,.95,2100,p);click(t+.05,1.1,1350,p);note(t+.05,170,.7,.11,{to:p,f2:95,a:.002});puff(t+.05,.5,.002,.05,'bandpass',800,1,p);puff(t+.07,.4,.1,.45,'lowpass',900,.5,p,350)};
 const shuts=(t,i)=>{const p=side(SIDE[i]),b=i>3?1.1:1;
  note(t,i>3?105:128,.95*b,.24,{to:p,f2:46,a:.002});note(t,i>3?205:236,.34*b,.1,{to:p,f2:120,a:.002});puff(t,.95*b,.002,.11,'lowpass',620,.7,p,180);puff(t,.3,.001,.045,'bandpass',1500,.9,p);click(t+.028,.42,2000,p);puff(t+.05,.06,.01,.16,'bandpass',420,1.5,p)};
 const tick=(t,on)=>{const p=side(-.15);click(t,on?.85:.65,on?2650:1900,p);puff(t,.24,.001,.03,'bandpass',on?760:560,3,p)};
 const unlock=(t,k)=>{for(const x of[-.5,.5])click(t+(x>0?.012:0),.34*k,1500,side(x));note(t,150,.36*k,.07,{f2:90,a:.002})};
 const start=t=>{click(t,.4,1500);note(t,90,.05,1.5,{f2:420,a:.5});puff(t+.05,.06,.5,.9,'bandpass',500,1,fx,1600);[[0,392],[.13,523.25],[.26,659.25],[.42,783.99]].forEach(([d,f])=>bell(t+.1+d,f,.13,1.5))};
 const warn=t=>beep(t,880,.12,.16),alarm=t=>{for(const d of[0,.17,.34])beep(t+d,1175,.15,.085)},closed=t=>{bell(t,659.25,.13,.7);bell(t+.13,987.77,.13,1)},sum=t=>[523.25,659.25,783.99,1046.5].forEach((f,i)=>bell(t+i*.12,f,.11,1.3));
 const ahead=t=>bell(t,783.99,.09,.7),turn=t=>{bell(t,783.99,.1,.45);bell(t+.14,1046.5,.1,.9)};                                            // guidance: a turn is coming, turn here
 const tap=t=>{note(t,1150,.09,.05,{f2:820,a:.002});click(t,.06,2400)};

 // ---- the song on the player: four chords at an easy pace, made up for this page
 const BEAT=60/78/2,CH=[[45,57,60,64,67],[41,57,60,64,65],[48,55,60,64,67],[43,55,59,62,69]],LEAD=[72,0,76,0,79,0,76,74,0,72,0,69,0,72,0,0,67,0,72,0,76,0,74,72,0,71,0,67,0,69,71,0],hz=m=>440*2**((m-69)/12),warm=filt('lowpass',1900,.3,tune);let step=0,at=0;
 function song(t){if(at<t-.3)at=t+.05;while(at<t+.14){const q=step%64,c=CH[(q>>3)%4],k=q%8,w=at+(k%2?.045:0);
   if(k===0){c.slice(1).forEach((m,i)=>note(w+i*.018,hz(m),.085,2.3,{to:warm,type:'triangle',a:.05}));}
   if(k===0||k===3||k===5)note(w,hz(c[0]),.3,.5,{to:warm,a:.01});
   if(k===0||k===4)note(w,k?185:95,k?.07:.34,k?.07:.16,{to:tune,f2:k?120:42,a:.002});if(k===4)puff(w,.11,.001,.11,'bandpass',1700,.7,tune);puff(w,k%2?.035:.022,.001,.035,'highpass',7000,.5,tune);
   const l=LEAD[step%32];if(l&&q>=16)note(w,hz(l),.1,.55,{to:warm,a:.012});else if(k===2||k===6)note(w,hz(c[1+(step>>1)%4]+12),.06,.5,{to:warm,a:.008});
   at+=BEAT;step++}}

 // ---- one look at the car
 let was=null,rang=-1e9,t0=-1e9;const DING=1500;
 const look=()=>({t:N.t,open:N.open.slice(),turn:N.turn&&N.t%667<350?1:0,wel:N.wel,ta:N.ta,typed:N.typed|0,warn:N.warn,fine:N.fineAt,guide:N.guide,far:N.guide?N.turnY-Y:1e9,sum:N.sumAt,lamp:ui.li>0,seat:N.seatL+N.seatR*4,hot:N.hot>.5,next:N.next,cl:N.clima});
 return{out,once:{opens,shuts,unlock,start,tap,warn,alarm,closed,sum,ahead,turn},frame(t,on){
  const n=look(),same=was&&n.t>=was.t&&n.t-was.t<400,w=was;was=n;move(out.gain,on?.9:0,t,on?60:35);if(!on)return;
  const v=S.mph,k=cl(v/55,0,1.3),go=cl(v/4,0,1),dash=N.wel>=0&&N.wel<1750,door=Math.max(...n.open.slice(0,4)),any=Math.max(door,n.open[4]*.6);
  move(road.g,(.05*go+.5*k**.9),t);move(road.f,130+v*5.5,t);move(tires.g,.26*k**1.25,t);move(tires.f,300+v*6,t);move(wind.g,.085*k**2,t);move(wind.f,700+v*12,t);
  move(rush.g,door*.42*Math.min(1,v/22),t);move(rush.f,480+v*14,t);move(fan.g,.022*climate.car().fan*(N.cl||0)+(dash?0:.006),t,160);move(outside.g,.05*any*(1-go*.6),t,140);move(bugs.gain,.022*any*(1-go),t,140);
  move(pads.g,.03*S.brake*cl((16-v)/12,0,1)*go,t);
  const load=S.eng*go;move(eng.gain,.05*load,t,160);const rpm=34+v*.42+(S.bat>.5?6:0);move(e1,rpm,t,200);move(e2,rpm*2,t,200);move(e3,rpm*1.505,t,200);move(engF.frequency,190+v*4,t,200);
  move(mot.gain,go*(.012*S.bat+.02*S.brake)*(1-.5*S.eng),t,120);move(m1,150+v*13,t,60);move(m2,(150+v*13)*2.01,t,60);
  const plays=N.play&&!N.replay&&!N.year;move(tune.gain,plays?(n.warn===2?.16:.42)*volume.loud():0,t,plays?N.t-N.volAt<600?70:220:120);if(plays)song(t);
  if(!same)return;
  n.open.forEach((o,i)=>{const b=w.open[i],up=N.doors>>i&1;if(up&&b<.03&&o>=.03)opens(t,i);if(!up&&b>=.16&&o<.16)shuts(t,i)});
  if(n.turn!==w.turn)tick(t,n.turn);
  if(n.wel>=0||w.wel>=0){const p=m=>w.wel<m&&n.wel>=m;if(p(250))unlock(t,1);if(p(800))unlock(t,.8);if(p(1750))start(t)}
  if(n.ta!==w.ta&&n.ta>0)tap(t);if(n.typed>w.typed)click(t,.09,2900+300*(n.typed%3));
  if(n.warn>w.warn||n.warn===2&&n.t-rang>=DING){rang=n.t;n.warn===2?alarm(t):warn(t)}
  if(n.fine!==w.fine&&n.fine>0)closed(t);
  if(n.guide&&!w.guide){bell(t+.12,587.33,.1,.5);bell(t+.24,880,.1,.8)}
  if(n.guide&&w.guide){const p=m=>w.far>m&&n.far<=m;if(p(160))ahead(t);if(p(60))turn(t)}
  if(n.sum!==w.sum&&n.sum>0)sum(t+.1);
  if(n.lamp!==w.lamp){click(t,.4,1700);click(t+.03,.25,2300)}
  if(n.seat!==w.seat||n.cl>w.cl&&n.ta===w.ta)note(t,980,.08,.09);
  if(n.hot&&!w.hot){beep(t,988,.11,.1);beep(t+.2,988,.11,.1)}if(n.next&&!w.next)beep(t,784,.09,.14)}}}
