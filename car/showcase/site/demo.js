// What each feature shows by itself (script), what you can change (controls), and what the buttons on the screen do.
let auto=[],feature=null;                           // auto: [when, what] still to play
const stopAuto=()=>{auto=[]};
const HOME={road:'Turn right onto Mill Road',then:'Then  Harbor Avenue',eta:'8:06 AM',rest:'24 min · 11 mi'};
function search(q='401 cedar'){N.offer=0;N.panel=0;N.stop=0;N.typed=0;N.want=q;N.find=1;N.foundAt=N.t+1e9}
function pick(i){N.at=i;const d=N.places[i][2];if(d>10&&N.miles-d<30&&!N.google){N.find=0;N.panel=1;N.pt=0;N.stop=0;N.sp=0}else N.find=2}
function closeSearch(){N.find=0;N.panel=0}
function guide(info){N.offer=0;N.find=0;N.panel=0;N.info=info;N.turnY=Math.ceil((Y+700)/650)*650;N.guide=1;N.plan=N.google?0:1;if(!ui.st)ui.st=1;N.v=31}
function startGuide(stop){const p=N.places[N.panel?1:N.at||0],m=p[3]+(stop?6:0),t=N.now+m,h=m>59?`${m/60|0} h ${m%60} min`:`${m} min`;guide({road:'Turn right onto Mill Road',then:stop?`Fuel stop in ${best()} mi`:'Then  Harbor Avenue',eta:`${t/60|0}:${String(t%60).padStart(2,'0')} PM`,rest:`${h} · ${p[2]+(stop?1:0)} mi`})}
function goWork(){guide(HOME)}
function endGuide(){N.guide=0;N.plan=0}
function openReplay(){N.sum=0;N.sumAt=0;N.doors=0;N.rq=0;N.rfin=0;N.rplay=true;N.replay=1}
function openYear(){N.yc=0;N.yawY=24;N.year=1}
function next(){ui.st=(ui.st+1)%6;N.v=null}
const drive=(st=1,v=null)=>{ui.st=st;N.v=v;if(v==null)S.mph=[0,16,38,48,46,24][st]};
const door=b=>{N.doors^=b};

// controls: seg = one of several, tog = on or off, num = a slider, act = a button
const seg=(label,opts,get,set)=>({k:'seg',label,opts,get,set}),tog=(label,get,set)=>({k:'tog',label,get,set}),slide=(label,min,max,step,get,set,show)=>({k:'num',label,min,max,step,get,set,show}),act=(label,run)=>({k:'act',label,run});
const speed=(max=80)=>slide('Speed',0,max,1,()=>Math.round(N.v??S.mph),v=>{N.v=v;if(v&&!ui.st)ui.st=1;if(!v)ui.st=0},v=>v+' mph');
const COLORS=[['Gray',[.335,.345,.362]],['White',[.80,.81,.82]],['Black',[.05,.054,.062]],['Silver',[.56,.575,.59]],['Red',[.5,.035,.055]],['Blue',[.055,.13,.30]]];
const WAITS='Waiting for a recording from the car. The animation is ready; the signal is not found yet.';
// ---- one whole drive, from getting in to the mpg of the trip: [name, when it starts, what you see, the feature to try]. Times in milliseconds
const ROUTE=MILES.toFixed(1),DRIVE=[['Welcome',0,'Start the car. It winks, lights up and greets you.','welcome'],['Get in',6400,'Your door opens, so the car on the screen opens it too.','doors'],['Destination',11700,'Search for Home, pick it, and the route is on your home screen.','search'],['Climate',18500,'Change the temperature and the dash appears, with the air moving.','climate'],['Drive',26900,'Battery, engine, or both. The lines show what moves the car.','power'],['Volume',36600,'Turn it up and the dash shows it, with sound in place of air. The music follows.','volume'],['Stop',47000,'Braking sends energy back to the battery.','power'],['Door opens',51500,'Somebody gets in, and a rear door stays open.','doors'],['Door alert',54600,'You pull away with it open. Amber first, then red and a chime past 10 mph.','doorwarn'],['Stop and close',61500,'Pull over, close it, and the alert clears.','doorwarn'],['Drive on',67600,'Back on the route, with the music still playing.','music'],['Trunk',79400,'Home. Open the trunk and the car turns to show it.','doors'],['Drive summary',82900,'Distance, mpg, time, and how much ran on battery.','arrival'],['Mpg details',92000,'This drive beside your other trips.','trips']];
// how much of the way is done at each moment; the clock, the range and the time left follow it
const WAY=[[27000,0],[47000,.52],[51000,.56],[54600,.56],[64500,.62],[67600,.62],[78500,1]];
function way(t){let i=0;while(i<WAY.length-2&&WAY[i+1][0]<t)i++;const[a,p]=WAY[i],[b,q]=WAY[i+1];return p+(q-p)*cl((t-a)/(b-a),0,1)}
function along(){const p=way(N.t),m=340+Math.floor(MIN*p+.001),left=Math.max(1,Math.ceil(MIN*(1-p)));N.clock=`${m/60|0}:${String(m%60).padStart(2,'0')} PM`;N.miles=538-MILES*p;if(N.info)N.info.rest=`${left} min · ${(MILES*(1-p)).toFixed(1)} mi`}
function jump(t){document.getElementById('frame').scrollIntoView({block:'nearest',behavior:'smooth'});open_('drive');while(N.t<t)advance(20);if(window.ready)draw()}
const F18=[
 ['On the road',[
  {id:'drive',crop:[0,0,1240],name:'A full drive',text:'Get in, pick a place, warm up, and go. Somebody gets in on the way and leaves a door open. Then home: trunk, drive summary and mpg.',note:'A made-up drive of 32 minutes, shown in under two minutes. Pick a moment to jump to it.',
   start(){N.now=340;N.clock='5:40 PM';N.places=[['Home',`Maple Lane  ·  ${ROUTE} mi  ·  Local map`,+ROUTE,MIN],['Homestead Park','Park  ·  6.2 mi  ·  Local map',6.2,15],['Home & Garden Center','Store  ·  3.8 mi  ·  Local map',3.8,10]];N.wel=0},
   script:[[6500,()=>N.doors=1],[9300,()=>N.doors=0],
    [11700,()=>{touch(960,43);search('home')}],[14500,()=>{touch(1000,262);pick(0)}],
    [16700,()=>{touch(990,488);startGuide();Object.assign(N.info,{road:'Turn right onto Maple Lane',then:'Then  Home'});N.turnY=Math.ceil((Y+4000)/650)*650;ui.st=0;N.v=0}],
    [18500,()=>{touch(88,668);climate.turnTo(66,66,{fan:4})}],[21000,()=>climate.turnTo(75,82,{fan:6,ac:false,auto:true,mid:false,up:true,down:true},200)],[25900,()=>climate.close()],
    [26300,()=>N.turn=1],[27000,()=>{ui.st=1;N.v=17;N.limit=35}],[28900,()=>N.turn=0],[29800,()=>{ui.st=2;N.v=34.6}],[30800,()=>{N.play=true;N.music=1}],[33400,()=>ui.st=4],[36400,()=>ui.st=1],[36900,()=>volume.turnTo(25)],[39900,()=>volume.turnTo(8)],[42800,()=>volume.turnTo(14)],
    [46300,()=>N.turn=2],[47000,()=>{ui.st=5;N.v=0}],[50300,()=>N.turn=0],[51000,()=>ui.st=0],[51600,()=>N.doors=4],
    [54600,()=>{ui.st=1;N.v=7}],[57400,()=>N.v=17],[61000,()=>N.turn=2],[61500,()=>{ui.st=5;N.v=0}],[65000,()=>N.turn=0],[65100,()=>{ui.st=0}],[65400,()=>{N.doors=0;N.fineAt=N.t}],
    [67000,()=>N.turn=1],[67600,()=>{ui.st=2;N.v=35}],[69600,()=>N.turn=0],[71000,()=>ui.st=1],[74000,()=>N.turn=2],[74600,()=>{ui.st=5;N.v=0}],[76800,()=>{endGuide();N.limit=0}],[77700,()=>N.turn=0],[78700,()=>{ui.st=0;N.music=0;N.play=false}],
    [79400,()=>N.doors=16],[82900,()=>N.doors=17],[83600,()=>{N.sum=1;N.sumAt=N.t}],[92000,()=>{touch(1700,143);N.trips=1}]],
   step:along,cuts:[[2600,4200],[7600,8800],[13200,14400],[18800,20200],[21400,23600],[32600,34000],[37200,39400],[41000,42200],[52600,53800],[58600,60400],[65600,66600],[80600,81800],[85200,87000],[92600,94000]],still:53400,len:101000,
   controls:[seg('Moment',DRIVE,()=>DRIVE.findLast(d=>d[1]<=N.t+20)[1],jump)]},
  {id:'power',crop:[0,90,860],name:'Power flow',text:'See what moves the car: battery, engine, or both. Energy runs along the lines, and braking sends it back.',note:'Worked out from the economy gauge, speed and motion. Honda does not share it, so it is an estimate.',
   start(){drive(0)},script:[[500,()=>ui.st=1],[3200,()=>ui.st=2],[6000,()=>ui.st=4],[8800,()=>ui.st=5],[11200,()=>ui.st=1]],still:7600,len:12000,
   controls:[seg('What the car is doing',['Stopped','Battery','Both','Engine','Drives + charges','Braking'].map((n,i)=>[n,i]),()=>ui.st,v=>{ui.st=v;N.v=null})]},
  {id:'limit',crop:[0,100,640],name:'Speed limit',text:'The sign sits beside your speed. Go over and both turn red. It also warns before the limit drops.',note:'Works offline in Pennsylvania, New Jersey, New York and Ontario. Roads with no limit on record show no sign.',
   start(){drive(1,43);S.mph=N.vs=43;N.limit=45},script:[[1800,()=>N.v=54],[5600,()=>N.v=42],[7000,()=>N.next=35],[9200,()=>{N.limit=35;N.next=0;N.v=34}]],still:4600,len:11000,
   controls:[speed(),seg('Road',[['25','us25'],['45','us45'],['65','us65'],['Ontario 80','ca80'],['No data','0']],()=>N.limit?N.kind+N.limit:'0',v=>{if(v==='0')N.limit=0;else{N.kind=v.slice(0,2);N.limit=+v.slice(2)}N.next=0}),tog('Lower limit ahead',()=>!!N.next,v=>{N.next=v?(N.kind==='ca'?50:20):0})]},
  {id:'doorwarn',crop:[0,0,1240],name:'Door warning',text:'Start moving with a door open and the car turns to show which one. Past 10 mph it goes red and chimes.',note:'It ignores small GPS jumps while parked. An open trunk stays amber.',
   start(){},script:[[600,()=>N.doors=4],[3000,()=>{ui.st=1;N.v=6}],[6200,()=>N.v=16],[10200,()=>{N.v=0;ui.st=0}],[12400,()=>N.doors=0]],still:8600,len:15500,
   controls:[seg('Open',[['Driver',1],['Passenger',2],['Rear left',4],['Rear right',8],['Trunk',16],['All closed',0]],()=>N.doors,v=>N.doors=v),speed(40)]},
  {id:'battery',crop:[0,120,860],name:'Real battery level',text:'With a Bluetooth OBD adapter, the battery in the car fills to its real level.',note:'Needs an adapter. Without one the launcher shows no number, never a guess.',
   start(){drive(1);N.soc=64},script:[[1500,()=>{ui.st=5}],[2000,()=>N.socTo=78],[6500,()=>{ui.st=1;N.socTo=15}]],still:5200,len:12000,
   controls:[tog('Adapter connected',()=>N.soc>=0,v=>{N.soc=v?64:-1;N.socTo=null}),slide('Battery',0,100,1,()=>Math.max(0,Math.round(N.soc)),v=>{N.soc=v;N.socTo=null},v=>v+'%')]}]],
 ['The car',[
  {id:'doors',crop:[0,100,900],name:'Doors, trunk and hood',text:'Open something and the flat car turns into a 3D car, faces that side and opens it.',note:'Driver door, rear left door and trunk are confirmed on the car. The others still need a check.',
   start(){},script:[[600,()=>N.doors=1],[3600,()=>N.doors=0],[4400,()=>N.doors=16],[7600,()=>N.doors=0],[8400,()=>N.doors=32],[11600,()=>N.doors=0]],still:3200,len:13500,
   controls:[['Driver door',1],['Passenger door',2],['Rear left',4],['Rear right',8],['Trunk',16],['Hood',32]].map(([n,b])=>tog(n,()=>!!(N.doors&b),()=>door(b)))},
  {id:'lights',crop:[0,0,860],name:'Lights and signals',text:'Headlights on, and the screen goes dark. Off, and it turns light. Turn signals blink on the flat car and the 3D one.',note:'Headlights work today. Turn signals: '+WAITS.toLowerCase(),wait:true,
   start(){drive(1)},script:[[900,()=>N.turn=1],[3600,()=>N.turn=2],[6200,()=>N.turn=3],[8600,()=>{N.turn=0;ui.li=0}],[11800,()=>ui.li=1]],still:1500,len:13000,
   controls:[tog('Headlights',()=>ui.li>0,v=>ui.li=v?1:0),seg('Signals',[['Off',0],['Left',1],['Right',2],['Hazards',3]],()=>N.turn,v=>N.turn=v)]},
  {id:'seats',crop:[0,430,500],name:'Heated seats',text:'A small seat beside each temperature, with one to three waves for the level. It is gone when off.',note:'Animation only. Checked on the car: its CAN box does not send seat heat, so the icons stay hidden there.',wait:true,
   start(){drive(1)},script:[[700,()=>N.seatL=1],[1900,()=>N.seatL=2],[3100,()=>N.seatL=3],[4600,()=>N.seatR=2]],still:6000,len:8500,
   controls:[seg('Driver',[['Off',0],['1',1],['2',2],['3',3]],()=>N.seatL,v=>N.seatL=v),seg('Passenger',[['Off',0],['1',1],['2',2],['3',3]],()=>N.seatR,v=>N.seatR=v)]},
  {id:'climate',crop:[340,110,1060],name:'Climate pop-up',text:'Change the temperature, fan or mode and the dash appears for a few seconds, with the air moving.',note:'Drawn live, as on the stereo. On the screen, tap the temperature at the bottom left to cool down, or the one at the right to warm up.',
   start(){drive(1)},script:[[800,()=>climate.turnTo(66,66,{fan:5})],[4200,()=>climate.turnTo(75,84,{fan:7,ac:false,auto:true,mid:false,up:true,down:true},210)],[9600,()=>climate.turnTo(70,72,{fan:3,ac:true,auto:false,mid:true,up:false,down:false},210)]],still:7600,len:16500,
   controls:[slide('Driver',climate.LOW,climate.HIGH,1,()=>N.dl,v=>climate.put(0,v),v=>v+'°'),slide('Passenger',climate.LOW,climate.HIGH,1,()=>N.dr,v=>climate.put(1,v),v=>v+'°'),slide('Fan',0,7,1,()=>climate.car().fan,v=>climate.set({fan:v}),v=>v||'Off'),
    ...[['Glass','up'],['Face','mid'],['Feet','down'],['A/C','ac'],['Recirculate','recirc'],['Auto','auto']].map(([n,k])=>tog(n,()=>climate.car()[k],v=>climate.set({[k]:v})))]}]],
 ['Finding your way',[
  {id:'search',crop:[500,0,1060],name:'Search and guidance',text:'Tap the bar or the mic, pick a place, and follow the turns on your home screen. Works offline with a downloaded map.',note:'Google Maps can guide too. Its turns show here in the same design; only Google can draw its route line.',
   start(){},script:[[900,()=>search('401 cedar')],[4300,()=>pick(0)],[7000,()=>startGuide()]],still:9800,len:14500,
   controls:[act('Search a place',()=>search()),act('Start guidance',()=>{N.at=0;startGuide()}),act('End',()=>endGuide()),seg('Guide',[['StradaOS',false],['Google Maps',true]],()=>N.google,v=>{N.google=v;if(N.guide)N.plan=v?0:1})]},
  {id:'smart',crop:[560,0,860],name:'Smart destinations',text:'It learns where you go and when. On a weekday morning, Work is already there. One tap starts.',note:'Learned on the stereo and kept there. It needs three similar trips first.',
   start(){N.clock='7:42 AM'},script:[[900,()=>N.offer=1],[5200,()=>{touch(1156,126);goWork()}]],still:3200,len:12500,
   controls:[tog('Suggest a place',()=>!!N.offer,v=>{N.offer=v?1:0;if(v)endGuide()}),act('Go',()=>goWork()),act('End',()=>endGuide())]},
  {id:'fuel',crop:[760,0,1160],name:'Can I make it?',text:'Every route is checked against the range your car reports. If it is tight, it offers a gas station on the way.',note:'Move the range and watch the plan change.',
   start(){N.miles=41},script:[[700,()=>{N.panel=1;N.pt=0}],[6000,()=>{touch(960,538);N.stop=1}],[10500,()=>startGuide(1)]],still:3800,len:15000,
   controls:[slide('Range left',8,150,1,()=>Math.round(N.miles),v=>{N.miles=v;N.stop=0;if(!N.panel&&!N.guide){N.panel=1;N.pt=0}},v=>v+' mi'),act('Check a 52 mile route',()=>{endGuide();N.stop=0;N.pt=0;N.panel=1})]}]],
 ['Looking back',[
  {id:'arrival',crop:[640,0,1240],name:'Arrival summary',text:'Park, open your door, and your drive is there: distance, mpg, time and how much ran on battery.',note:'The replay never starts by itself. Tap Watch drive if you want it.',
   start(){drive(5);S.mph=20},script:[[1000,()=>{ui.st=0}],[2600,()=>{N.doors=1}],[3200,()=>{N.sum=1;N.sumAt=N.t}]],still:6200,len:10500,
   controls:[act('Arrive again',()=>{N.replay=0;ui.st=0;N.doors=1;N.sum=1;N.sumAt=N.t}),act('Watch drive',()=>openReplay()),act('Close',()=>{N.sum=0;N.doors=0})]},
  {id:'replay',crop:[330,0,1280],name:'Drive replay',text:'Your route draws itself on the map. The color says what moved the car. Drag the speed line to jump.',note:'Routes stay on the stereo, outside the cloud backup, and delete themselves after 90 days.',
   start(){openReplay()},script:[],still:8200,len:15500,
   controls:[act('Play from the start',()=>openReplay()),slide('Moment',0,100,1,()=>Math.round(N.rq*100),v=>{N.replay=1;N.rq=v/100;N.rplay=false},v=>clock(v/100))]},
  {id:'trips',crop:[0,0,1280],name:'Trip computer',text:'This drive, since refuel, two trips you reset, the month and everything. Each drive can be watched again.',note:'It reads the car’s own trip data and spots a refuel by itself.',
   start(){},script:[[500,()=>N.trips=1]],still:3000,len:5000,
   controls:[tog('Show it',()=>!!N.trips,v=>N.trips=v?1:0)]},
  {id:'year',crop:[640,0,1280],name:'Year in review',text:'Five short pages with your 3D car turning beside them. Tap the right side to go on.',note:'Offered at the end of December. It counts from the day the trip computer was installed.',
   start(){openYear()},script:[],still:LEG+3300,len:LEG*5,
   controls:[seg('Page',[['Miles',0],['Mpg',1],['Battery',2],['Longest',3],['Totals',4]],()=>N.yc/LEG|0,v=>{N.year=1;N.yc=v*LEG})]}]],
 ['Music and looks',[
  {id:'music',crop:[1240,95,680],name:'Music',text:'The player shows only while something plays. If an app hides the song name, you get a ribbon of light.',note:'Radio, Bluetooth, YouTube Music, Spotify or CarPlay: whatever the stereo shares.',
   start(){drive(1);N.song=true},script:[[600,()=>{N.play=true;N.music=1}],[5200,()=>N.music=0],[6300,()=>{N.song=false;N.music=1}]],still:3400,len:11500,
   controls:[seg('Playing',[['A song','song'],['No name','rib'],['Nothing','off']],()=>N.music?N.song?'song':'rib':'off',v=>{if(v==='off'){N.music=0;N.play=false}else{N.song=v==='song';N.play=true;N.music=1}}),tog('Play',()=>N.play,v=>N.play=v)]},
  {id:'volume',crop:[340,110,1060],name:'Volume',text:'Turn the knob and the dash appears, with the sound over the air that is blowing now. Louder makes bigger waves, and gray is muted.',note:'It takes the place of the stereo’s own volume pop-up. Not tried in a car yet.',
   start(){drive(1);N.play=true;N.music=1;climate.set({fan:5,ac:false,mid:true,down:true});N.dl=75;N.dr=82;climate.close(true)},script:[[900,()=>volume.turnTo(26)],[4000,()=>{climate.set({fan:0});climate.close(true);volume.turnTo(6)}],[7600,()=>volume.mute(1)],[9300,()=>volume.mute(0)],[9900,()=>volume.turnTo(14)]],still:3300,len:13500,
   controls:[slide('Volume',0,TOP,1,()=>N.vol,v=>volume.set(v),v=>v+' of '+TOP),tog('Mute',()=>N.mute,v=>volume.mute(v)),seg('Climate',[['Cool',0],['Warm',1],['Off',2]],()=>climate.car().fan?+(N.dl>72):2,v=>volume.air(v)),tog('Play',()=>N.play,v=>{N.play=v;N.music=v?1:0})]},
  {id:'welcome',crop:[640,0,1280],name:'Welcome',text:'Start the car: it winks, lights up, greets you, and settles onto the home screen.',note:'Up to six seconds. Touch it to skip.',
   start(){N.wel=0},script:[[6400,()=>ui.st=1]],still:3400,len:8500,
   controls:[act('Start the car',()=>{ui.st=0;N.wel=0})]},
  {id:'yours',crop:[0,100,900],name:'Make it yours',text:'Pick your car’s color, and keep or hide the app bar.',note:'The 3D car is a sedan, drawn from scratch.',
   start(){N.doors=1},script:COLORS.concat([COLORS[0]]).map((c,i)=>[2600+i*1300,()=>N.col=c[1]]),still:5600,len:12500,
   controls:[seg('Color',COLORS,()=>N.col,v=>{N.col=v;if(!N.doors)N.doors=1}),tog('App bar',()=>N.barGoal>.5,v=>N.barGoal=v?1:0),tog('Show in 3D',()=>!!N.doors,v=>N.doors=v?1:0)]}]]];
const ALL=F18.flatMap(g=>g[1]);
function open_(id,quiet){feature=ALL.find(f=>f.id===id)||ALL[0];N.col=COLORS[0][1];reset();N.was=0;N.so=1;feature.start();auto=quiet?[]:feature.script.slice().sort((a,b)=>a[0]-b[0]).map(x=>x.slice());return feature}
const advance1=advance;advance=function(dt){advance1(dt);while(auto.length&&N.t>=auto[0][0])auto.shift()[1]();if(feature.step)feature.step();if(N.socTo!=null&&N.soc>=0)N.soc=N.soc+(N.socTo-N.soc)*(1-Math.exp(-dt/1800))};
