{
const $=i=>document.getElementById(i),cv=$('screen'),still=matchMedia('(prefers-reduced-motion:reduce)').matches;let prev=0,seen=true,touched=false;
const EMBED=document.body.classList.contains('embed'),HOME_URL=document.querySelector('link[rel=canonical]').href;
$('groups').innerHTML=F18.map(([t,l])=>`<div class="group"><h3>${t}</h3><div class="tiles" style="--n:${l.length}">${l.map(f=>`<button data-id="${f.id}"><img src="thumb/${f.id}.jpg" alt="" loading="lazy"><span>${f.name}</span><small>${f.text.split('. ')[0].replace(/\.$/,'')}</small></button>`).join('')}</div></div>`).join('');
// ---- controls of the chosen feature; paint() keeps them true to what the screen shows
let paints=[];
function build(){const box=$('controls');box.textContent='';paints=[];let row=null;const el=(t,p,c)=>{const e=document.createElement(t);if(c)e.className=c;p.append(e);return e};
 feature.controls.forEach((c,i)=>{
  if(c.k==='act'||c.k==='tog'){if(!row)row=el('div',box,'row');const b=el('button',row,c.k==='act'?'act':'');b.textContent=c.label;b.onclick=()=>{stopAuto();c.k==='act'?c.run():c.set(!c.get());paint()};if(c.k==='tog')paints.push(()=>b.setAttribute('aria-pressed',c.get()));return}
  row=null;const d=el('div',box),l=el('div',d,'lab'),n=el('span',l);n.textContent=c.label;n.id='l'+i;
  if(c.k==='num'){const o=el('output',l),r=el('input',d);r.type='range';r.id='r'+i;r.min=c.min;r.max=c.max;r.step=c.step;r.setAttribute('aria-labelledby',n.id);r.oninput=()=>{stopAuto();c.set(+r.value);paint()};paints.push(()=>{const v=c.get();if(document.activeElement!==r||auto.length||+r.value===v||!r.matches(':active'))r.value=v;o.textContent=c.show(+r.value);r.style.setProperty('--p',(r.value-c.min)/(c.max-c.min)*100+'%')});return}
  const g=el('div',d,'row');g.setAttribute('role','group');g.setAttribute('aria-labelledby',n.id);c.opts.forEach(([t,v])=>{const b=el('button',g);b.textContent=t;b.onclick=()=>{stopAuto();c.set(v);paint()};paints.push(()=>b.setAttribute('aria-pressed',c.get()===v))})})}
function paint(){paints.forEach(f=>f())}
function choose(id,o={}){open_(id,o.quiet);$('name').textContent=feature.name;$('text').textContent=feature.text;$('note').textContent=feature.note;build();paint();snippets();document.querySelectorAll('.tiles button').forEach(b=>b.setAttribute('aria-pressed',b.dataset.id===feature.id));if(still||o.quiet){while(N.t<feature.still)advance(20);stopAuto();for(let i=0;i<3;i++)draw();paint()}if(o.hash!==false)try{history.replaceState(null,'','#'+feature.id)}catch(e){}}
window.choose=choose;
// ---- the two snippets, for the feature on the screen
function snippets(){const{id,name}=feature;$('which').textContent=name;$('md').textContent=`[![${name}](${HOME_URL}previews/${id}.webp)](${HOME_URL}#${id})`;$('tag').textContent=`<script src="${HOME_URL}embed.js" async></`+`script>\n<stradaos-demo feature="${id}" controls></stradaos-demo>`;$('more').href=HOME_URL+'#'+id}
document.querySelectorAll('[data-copy]').forEach(b=>b.onclick=async()=>{const c=$(b.dataset.copy);try{await navigator.clipboard.writeText(c.textContent);b.textContent='Copied'}catch(e){getSelection().selectAllChildren(c);b.textContent='Selected'}setTimeout(()=>b.textContent='Copy',1600)});
// ---- the tour: one feature after another until somebody touches something
let tour=!still;const setTour=v=>{tour=v&&!still;$('tour').textContent=tour?'Pause the tour':'Play them all'};
// tiles come alive under the pointer
if(!still)for(const b of document.querySelectorAll('.tiles button')){const i=b.querySelector('img'),a=`thumb/${b.dataset.id}.jpg`;b.onpointerenter=e=>{if(e.pointerType==='mouse')i.src=`thumb/${b.dataset.id}.webp`};b.onpointerleave=()=>i.src=a;b.onfocus=()=>{if(b.matches(':focus-visible'))i.src=`thumb/${b.dataset.id}.webp`};b.onblur=()=>i.src=a}
const at=d=>choose(ALL[(ALL.indexOf(feature)+d+ALL.length)%ALL.length].id);
$('groups').onclick=e=>{const b=e.target.closest('button');if(b){setTour(false);choose(b.dataset.id);$('top').scrollIntoView({behavior:still?'auto':'smooth'})}};
$('demo').onclick=()=>{touched=false;setTour(false);choose(feature.id)};$('prev').onclick=()=>{setTour(false);at(-1)};$('next').onclick=()=>{setTour(false);at(1)};$('tour').onclick=()=>{setTour(!tour);if(tour)choose(feature.id)};for(const t of['pointerdown','keydown']){$('controls').addEventListener(t,()=>setTour(false));for(const i of['controls','screen'])$(i).addEventListener(t,()=>{touched=true})}
const big_=v=>document.body.classList.toggle('big',v),cover=()=>{if(EMBED)open(HOME_URL+'#'+feature.id,'_blank','noopener');else big_(true)};
$('full').onclick=()=>{const f=$('frame');if(!f.requestFullscreen)return cover();f.requestFullscreen().then(()=>{const o=screen.orientation;if(o&&o.lock)o.lock('landscape').catch(()=>{})},cover)};
$('small').onclick=()=>big_(false);addEventListener('keydown',e=>{if(e.key==='Escape')big_(false)});
addEventListener('hashchange',()=>{const id=location.hash.slice(1);if(ALL.some(f=>f.id===id)&&id!==feature.id){setTour(false);choose(id);if(!EMBED)$('top').scrollIntoView()}});
// ---- fingers on the screen
const spot=e=>{const r=cv.getBoundingClientRect();if(r.height>r.width)return[(e.clientY-r.top)/r.height*W,(r.right-e.clientX)/r.width*H];return[(e.clientX-r.left)/r.width*W,(e.clientY-r.top)/r.height*H]},under=(x,y)=>{for(let i=HITS.length-1;i>=0;i--){const h=HITS[i];if(x>=h[0]&&x<=h[0]+h[2]&&y>=h[1]&&y<=h[1]+h[3])return h[4]}},onLine=(x,y)=>N.line&&N.replay&&y>N.line[2]&&x>N.line[0]-20&&x<N.line[1]+20,seek=x=>{N.rq=cl((x-N.line[0])/(N.line[1]-N.line[0]),0,1);N.rfin=0};
cv.onpointerdown=e=>{setTour(false);const[x,y]=spot(e);if(onLine(x,y)){stopAuto();N.drag=true;try{cv.setPointerCapture(e.pointerId)}catch(q){}seek(x);paint()}};
cv.onpointermove=e=>{const[x,y]=spot(e);if(N.drag&&N.line)seek(x);cv.classList.toggle('hand',!!(under(x,y)||onLine(x,y)))};
cv.onpointerup=cv.onpointercancel=()=>{if(N.drag){N.drag=false;N.skip=true}};
cv.onclick=e=>{if(N.skip){N.skip=false;return}const[x,y]=spot(e),f=under(x,y);stopAuto();touch(x,y);if(f)f();paint();if(still){for(let i=0;i<40;i++)advance(20);draw()}};
cv.onkeydown=e=>{if(e.key==='ArrowRight'){setTour(false);at(1)}else if(e.key==='ArrowLeft')at(-1);else return;e.preventDefault()};
const size=()=>{const w=Math.min(1920,Math.max(960,Math.round(cv.clientWidth*Math.min(2,devicePixelRatio||1))));if(Math.abs(big.width-w)>20){big.width=w;big.height=Math.round(w*.375);if(window.ready)draw()}};const ro=new ResizeObserver(size);ro.observe(cv);
if(EMBED&&parent!==window)new ResizeObserver(()=>parent.postMessage({stradaos:'height',height:document.body.offsetHeight},'*')).observe(document.body);
const io=new IntersectionObserver(l=>{seen=l[0].isIntersecting});io.observe($('frame'));
let tick=0;const loop=n=>{const dt=prev?Math.min(60,n-prev):16;prev=n;if(seen&&!still){STEP=dt;for(let d=dt;d>0;d-=20)advance(Math.min(20,d));draw();$('bar').style.transform=`scaleX(${tour||feature.id==='drive'?Math.min(1,N.t/feature.len):0})`;if(tour&&N.t>feature.len&&!document.hidden)at(1);else if(EMBED&&!touched&&N.t>feature.len)choose(feature.id,{hash:false});if(++tick%6===0){paint();const g=(N.doors?N.red>.5?[255,72,56]:AMB:N.replay||N.year||N.trips?[90,110,150]:S.glow).map(Math.round);$('glow').style.setProperty('--g',g.join(' '))}}requestAnimationFrame(loop)};
(async()=>{choose(location.hash.slice(1)||'drive',{hash:false});try{cur3=await car3d(cv3,'')}catch(e){console.error(e)}await Promise.all([...Object.values(pic),...climate].map(i=>i.decode().catch(()=>{})));$('load').remove();
 await Promise.race([Promise.all([300,400,500].map(w=>document.fonts.load(w+' 40px Roboto'))),new Promise(r=>setTimeout(r,4000))]).catch(()=>{});window.ready=true;if(window.REC)return;setTour(tour&&!location.hash&&!EMBED);choose(feature.id,{hash:false,quiet:still});requestAnimationFrame(loop)})();
}
