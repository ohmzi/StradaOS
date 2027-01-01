{
const $=i=>document.getElementById(i),cv=$('screen'),still=matchMedia('(prefers-reduced-motion:reduce)').matches;let prev=0,seen=true,touched=false;
const EMBED=document.body.classList.contains('embed'),HOME_URL=document.querySelector('link[rel=canonical]').href;
$('groups').innerHTML=F18.map(([t,l])=>`<div class="group"><h3><b>${t}</b><span>${l.length} to try</span></h3><div class="tiles${l.length%2?' odd':''}" style="--n:${l.length}">${l.map(f=>`<button data-id="${f.id}"><img src="thumb/${f.id}.jpg" alt="" loading="lazy"><span>${f.name}</span><small>${f.text.split('. ')[0].replace(/\.$/,'')}</small></button>`).join('')}</div></div>`).join('');
// ---- controls of the chosen feature; paint() keeps them true to what the screen shows
let paints=[];
function build(){const box=$('controls');box.textContent='';paints=[];let row=null;const el=(t,p,c)=>{const e=document.createElement(t);if(c)e.className=c;p.append(e);return e};
 if(feature.id==='drive'&&!EMBED){const d=el('div',box,'now'),h=el('h3',d),p=el('p',d),b=el('button',d,'act');let was;b.onclick=()=>{setTour(false);choose(was[3])};paints.push(()=>{const s=stopAt(N.t);if(s===was)return;was=s;h.textContent=s[0];p.textContent=s[2]||'';b.textContent='Try '+ALL.find(f=>f.id===s[3]).name.toLowerCase()});return}
 feature.controls.forEach((c,i)=>{
  if(c.k==='act'||c.k==='tog'){if(!row)row=el('div',box,'row');const b=el('button',row,c.k==='act'?'act':'');b.textContent=c.label;b.onclick=()=>{stopAuto();c.k==='act'?c.run():c.set(!c.get());paint()};if(c.k==='tog')paints.push(()=>b.setAttribute('aria-pressed',c.get()));return}
  row=null;const d=el('div',box),l=el('div',d,'lab'),n=el('span',l);n.textContent=c.label;n.id='l'+i;
  if(c.k==='num'){const o=el('output',l),r=el('input',d);r.type='range';r.id='r'+i;r.min=c.min;r.max=c.max;r.step=c.step;r.setAttribute('aria-labelledby',n.id);r.oninput=()=>{stopAuto();c.set(+r.value);paint()};paints.push(()=>{const v=c.get();if(document.activeElement!==r||auto.length||+r.value===v||!r.matches(':active'))r.value=v;o.textContent=c.show(+r.value);r.style.setProperty('--p',(r.value-c.min)/(c.max-c.min)*100+'%')});return}
  const g=el('div',d,'row');g.setAttribute('role','group');g.setAttribute('aria-labelledby',n.id);c.opts.forEach(([t,v])=>{const b=el('button',g);b.textContent=t;b.onclick=()=>{stopAuto();c.set(v);paint()};paints.push(()=>b.setAttribute('aria-pressed',c.get()===v))})})}
function paint(){paints.forEach(f=>f())}
function choose(id,o={}){hold(false);open_(id,o.quiet);document.body.classList.toggle('riding',feature.id==='drive');$('name').textContent=feature.name;$('text').textContent=feature.text;$('note').textContent=feature.note;build();paint();$('more').href=HOME_URL+'#'+feature.id;document.querySelectorAll('.tiles button').forEach(b=>b.setAttribute('aria-pressed',b.dataset.id===feature.id));if(still||o.quiet){while(N.t<feature.still)advance(20);stopAuto();for(let i=0;i<3;i++)draw();paint()}if(o.hash!==false)try{history.replaceState(null,'','#'+feature.id)}catch(e){}}
window.choose=choose;
// ---- the whole drive as a strip: its speed, colored by what moves the car. Every stop gets the same width
let held=false;const hold=v=>{held=v;$('hold').textContent=v?'Play':'Pause'};
const RIDE=ALL.find(f=>f.id==='drive'),STOPS=DRIVE.length,stopAt=t=>DRIVE.findLast(d=>d[1]<=t+20)||DRIVE[0],end=i=>i+1<STOPS?DRIVE[i+1][1]:RIDE.len,
 toX=t=>{t=cl(t,0,RIDE.len);const i=DRIVE.indexOf(stopAt(t-20));return(i+(t-DRIVE[i][1])/(end(i)-DRIVE[i][1]))/STOPS},toT=x=>{const q=cl(x,0,.9999)*STOPS,i=q|0;return DRIVE[i][1]+(q-i)*(end(i)-DRIVE[i][1])};
function ride(t){setTour(false);touched=true;if(feature.id!=='drive')choose('drive');if(t<N.t||!auto.length){open_('drive');hold(false)}while(N.t<t)advance(20);draw();follow();paint()}
function strip(){const id=feature.id,p=[],C=['#8b91b5','#4da3ff','#ffb02e','#ff9a4a','#ff9a4a','#35e08f'];open_('drive');for(let t=0;t<=RIDE.len;t+=200){while(N.t<t)advance(20);p.push([toX(t)*1300,62-S.mph*1.35,S.st])}
 let out='',a=0;for(let i=1;i<=p.length;i++)if(i===p.length||p[i][2]!==p[a][2]){const q=p.slice(a,i+1),l=q.map(v=>v[0].toFixed(1)+' '+v[1].toFixed(1)).join('L'),c=C[p[a][2]];out+=`<path d="M${q[0][0].toFixed(1)} 64L${l}L${q[q.length-1][0].toFixed(1)} 64Z" fill="${c}" opacity=".3"/><path d="M${l}" fill="none" stroke="${c}" stroke-width="2.5" vector-effect="non-scaling-stroke"/>`;a=i}
 $('chart').insertAdjacentHTML('afterbegin',`<svg viewBox="0 0 1300 64" preserveAspectRatio="none" aria-hidden="true">${out}</svg>`);open_(id)}
if(!EMBED)$('demo').textContent='Start over';
$('stops').innerHTML=DRIVE.map(d=>`<button data-t="${d[1]}">${d[0]}</button>`).join('');$('stops').onclick=e=>{const b=e.target.closest('button');if(b)ride(+b.dataset.t+20)};
let lit=null;function follow(){const on=feature.id==='drive',s=on?stopAt(N.t):null;$('head').style.left=(on?toX(N.t)*100:0)+'%';$('clock').textContent=on?N.clock:'';if(s===lit)return;lit=s;[...$('stops').children].forEach((b,i)=>{if(DRIVE[i]===s){b.setAttribute('aria-current','step');const t=$('trip');if(t.scrollWidth>t.clientWidth)t.scrollTo({left:b.offsetLeft-t.clientWidth/2+b.offsetWidth/2,behavior:still?'auto':'smooth'})}else b.removeAttribute('aria-current')})}
{const c=$('chart'),go=e=>{const r=c.getBoundingClientRect();want=toT((e.clientX-r.left)/r.width);if(!due){due=true;requestAnimationFrame(()=>{due=false;ride(want)})}};let want=0,due=false,down=false;c.onpointerdown=e=>{down=e.pointerType!=='touch';if(down)c.setPointerCapture(e.pointerId);go(e)};c.onpointermove=e=>{if(down)go(e)};c.onpointerup=c.onpointercancel=()=>down=false}
// ---- what the demo is reading, for the part that explains where it comes from
const LIVE=[['Doors','From the car',()=>DOOR(N.doors)||'All closed'],['Headlights','From the car',()=>ui.li>0?'On':'Off'],['Cabin','From the car',()=>Math.round(N.dl)+'°'],['Range','From the car',()=>Math.round(N.miles)+' mi'],['Speed','GPS',()=>Math.round(S.mph)+' mph'],['What moves it','Worked out',()=>NAME[S.st]],['Speed limit','Map',()=>N.limit?N.limit+(N.kind==='ca'?' km/h':' mph'):'No sign'],['Battery level','OBD adapter',()=>N.soc>=0?Math.round(N.soc)+'%':'Not connected']];
$('live').innerHTML=LIVE.map(l=>`<div><dt>${l[0]}</dt><dd></dd><small>${l[1]}</small></div>`).join('');const cells=[...$('live').querySelectorAll('dd')];
function live(){cells.forEach((c,i)=>{const v=LIVE[i][2]();if(c.textContent!==v){c.textContent=v;if(!still&&c.animate)c.parentNode.animate([{borderTopColor:'#fff'},{borderTopColor:'#1d1230'}],1200)}})}
// ---- the tour: one feature after another until somebody touches something
let tour=!still;const setTour=v=>{tour=v&&!still;$('tour').textContent=tour?'Pause the tour':'Play them all'};
// tiles come alive under the pointer
if(!still)for(const b of document.querySelectorAll('.tiles button')){const i=b.querySelector('img'),a=`thumb/${b.dataset.id}.jpg`;b.onpointerenter=e=>{if(e.pointerType==='mouse')i.src=`thumb/${b.dataset.id}.webp`};b.onpointerleave=()=>i.src=a;b.onfocus=()=>{if(b.matches(':focus-visible'))i.src=`thumb/${b.dataset.id}.webp`};b.onblur=()=>i.src=a}
const at=d=>choose(ALL[(ALL.indexOf(feature)+d+ALL.length)%ALL.length].id);
$('groups').onclick=e=>{const b=e.target.closest('button');if(b){setTour(false);choose(b.dataset.id);$('top').scrollIntoView({behavior:still?'auto':'smooth'})}};
$('hold').onclick=()=>{setTour(false);if(feature.id==='drive'&&N.t>=feature.len)choose('drive');else hold(!held)};
$('demo').onclick=()=>{touched=false;setTour(false);choose(feature.id)};$('prev').onclick=()=>{setTour(false);at(-1)};$('next').onclick=()=>{setTour(false);at(1)};$('tour').onclick=()=>{setTour(!tour);if(tour)choose(feature.id)};for(const t of['pointerdown','keydown']){$('controls').addEventListener(t,()=>setTour(false));for(const i of['controls','screen'])$(i).addEventListener(t,()=>{touched=true})}
const big_=v=>document.body.classList.toggle('big',v),cover=()=>{if(EMBED)open(HOME_URL+'#'+feature.id,'_blank','noopener');else big_(true)};
$('full').onclick=()=>{const f=$('frame');if(!f.requestFullscreen)return cover();f.requestFullscreen().then(()=>{const o=screen.orientation;if(o&&o.lock)o.lock('landscape').catch(()=>{})},cover)};
$('small').onclick=()=>big_(false);addEventListener('keydown',e=>{if(e.key==='Escape')big_(false)});
addEventListener('hashchange',()=>{const id=location.hash.slice(1);if(ALL.some(f=>f.id===id)&&id!==feature.id){setTour(false);choose(id);if(!EMBED)$('top').scrollIntoView()}});
// ---- sound: browsers allow it only after a press. The first press starts the drive over, so you hear it from the welcome on
let ear=null,hear=false;$('sound').onclick=()=>{const first=!ear,b=$('sound');if(first){if(navigator.audioSession)navigator.audioSession.type='playback';ear=new(window.AudioContext||webkitAudioContext);ear.car=carSound(ear)}hear=!hear;if(hear)ear.resume();b.classList.toggle('muted',!hear);b.lastChild.textContent=hear?'Mute':'Turn on sound';if(first&&feature.id==='drive')choose('drive',{hash:false})};
document.addEventListener('visibilitychange',()=>{if(ear)document.hidden?ear.suspend():ear.resume()});
// ---- fingers on the screen
const spot=e=>{const r=cv.getBoundingClientRect();if(r.height>r.width)return[(e.clientY-r.top)/r.height*W,(r.right-e.clientX)/r.width*H];return[(e.clientX-r.left)/r.width*W,(e.clientY-r.top)/r.height*H]},under=(x,y)=>{for(let i=HITS.length-1;i>=0;i--){const h=HITS[i];if(x>=h[0]&&x<=h[0]+h[2]&&y>=h[1]&&y<=h[1]+h[3])return h[4]}},onLine=(x,y)=>N.line&&N.replay&&y>N.line[2]&&x>N.line[0]-20&&x<N.line[1]+20,seek=x=>{N.rq=cl((x-N.line[0])/(N.line[1]-N.line[0]),0,1);N.rfin=0};
cv.onpointerdown=e=>{setTour(false);const[x,y]=spot(e);if(onLine(x,y)){stopAuto();N.drag=true;try{cv.setPointerCapture(e.pointerId)}catch(q){}seek(x);paint()}};
cv.onpointermove=e=>{const[x,y]=spot(e);if(N.drag&&N.line)seek(x);cv.classList.toggle('hand',!!(under(x,y)||onLine(x,y)))};
cv.onpointerup=cv.onpointercancel=()=>{if(N.drag){N.drag=false;N.skip=true}};
cv.onclick=e=>{if(N.skip){N.skip=false;return}const[x,y]=spot(e),f=under(x,y);stopAuto();touch(x,y);if(f)f();paint();if(still){for(let i=0;i<40;i++)advance(20);draw()}};
cv.onkeydown=e=>{if(e.key==='ArrowRight'){setTour(false);at(1)}else if(e.key==='ArrowLeft')at(-1);else return;e.preventDefault()};
const size=()=>{const w=Math.min(1920,Math.max(960,Math.round(cv.clientWidth*Math.min(2,devicePixelRatio||1))));if(Math.abs(big.width-w)>20){big.width=w;big.height=Math.round(w*.375);if(window.ready)draw()}};const ro=new ResizeObserver(size);ro.observe(cv);
if(EMBED&&parent!==window)new ResizeObserver(()=>parent.postMessage({stradaos:'height',height:document.body.offsetHeight},'*')).observe(document.body);
let near=false,handy=false;const io=new IntersectionObserver(l=>{for(const e of l){const v=e.isIntersecting;if(e.target===$('frame'))seen=v;else if(e.target===$('controls'))handy=v;else near=v}});for(const i of['frame','controls','live'])io.observe($(i));   // handy: on a phone the controls can be in view without the screen
const road=EMBED?null:roadView($('road'));
// on a touch screen there is no pointer to bring a tile alive: it plays while it is in view
if(!still&&!EMBED&&matchMedia('(hover:none)').matches){const tv=new IntersectionObserver(l=>{for(const e of l)e.target.src=`thumb/${e.target.parentNode.dataset.id}.${e.isIntersecting?'webp':'jpg'}`},{threshold:.7});document.querySelectorAll('.tiles img').forEach(i=>tv.observe(i))}
let tick=0;const loop=n=>{const dt=prev?Math.min(60,n-prev):16;prev=n;if((seen||handy||near&&!EMBED)&&!still){STEP=dt;if(!held)for(let d=dt;d>0;d-=20)advance(Math.min(20,d));if(seen)draw();if(road){road(held?0:S.mph,dt);follow()}$('bar').style.transform=`scaleX(${tour||feature.id==='drive'?Math.min(1,N.t/feature.len):0})`;if(tour&&N.t>feature.len&&!document.hidden)at(1);else if(EMBED&&!touched&&N.t>feature.len)choose(feature.id,{hash:false});if(++tick%6===0){paint();if(near)live();const g=(N.doors?N.red>.5?[255,72,56]:AMB:N.replay||N.year||N.trips?[90,110,150]:S.glow).map(Math.round);$('glow').style.setProperty('--g',g.join(' '))}}if(ear)ear.car.frame(ear.currentTime+.01,hear&&(seen||handy)&&!held);requestAnimationFrame(loop)};
(async()=>{choose(location.hash.slice(1)||'drive',{hash:false});try{cur3=await car3d(cv3,'')}catch(e){console.error(e)}await Promise.all([...Object.values(pic),...climate].map(i=>i.decode().catch(()=>{})));$('load').remove();
 await Promise.race([Promise.all([300,400,500].map(w=>document.fonts.load(w+' 40px Roboto'))),new Promise(r=>setTimeout(r,4000))]).catch(()=>{});window.ready=true;if(window.REC)return;if(!EMBED)strip();setTour(tour&&!location.hash&&!EMBED);choose(feature.id,{hash:false,quiet:still});if(!EMBED){follow();live();road(0,0)}requestAnimationFrame(loop)})();
}
