// The view over the dashboard: dusk, hills, and a road that passes at the speed of the demo car.
function roadView(cv){
 const g=cv.getContext('2d'),back=document.createElement('canvas'),b=back.getContext('2d');let w=0,h=0,hy=0,vx=0,f=0,at=0,was=-1;
 const X=(x,z)=>vx+f*x/z,Yy=z=>hy+f*1.15/z,rnd=s=>{const v=Math.sin(s*127.1)*43758.5;return v-Math.floor(v)};
 const quad=(x0,x1,z0,z1)=>{g.beginPath();g.moveTo(X(x0,z0),Yy(z0));g.lineTo(X(x1,z0),Yy(z0));g.lineTo(X(x1,z1),Yy(z1));g.lineTo(X(x0,z1),Yy(z1));g.fill()};
 function hills(base,amp,seed,c){b.beginPath();b.moveTo(0,h);for(let x=0;x<=w+8;x+=8)b.lineTo(x,base-amp*(.5+.5*Math.sin(x/w*5+seed))-amp*.35*Math.sin(x/w*13+seed*2)-amp*.12*Math.sin(x/w*31+seed*5));b.lineTo(w,h);b.fillStyle=c;b.fill()}
 function scene(){const r=Math.min(2,devicePixelRatio||1);w=cv.clientWidth;h=cv.clientHeight;if(!w||!h)return;cv.width=back.width=w*r;cv.height=back.height=h*r;g.setTransform(r,0,0,r,0,0);b.setTransform(r,0,0,r,0,0);
  hy=h*(w<860?.79:.68);vx=w*(w<700?.62:.7);f=h*1.25;
  let q=b.createLinearGradient(0,0,0,hy);[[0,'#171a45'],[.42,'#3a2a68'],[.72,'#8a3f70'],[.9,'#e06a58'],[1,'#ffab6b']].forEach(s=>q.addColorStop(...s));b.fillStyle=q;b.fillRect(0,0,w,h);
  for(let i=0;i<70;i++){b.globalAlpha=.15+.6*rnd(i+9);b.fillStyle='#fff';const s=.6+rnd(i+40);b.fillRect(rnd(i)*w,rnd(i+300)*hy*.5,s,s)}b.globalAlpha=1;
  b.save();b.translate(vx,hy);b.scale(1,.34);q=b.createRadialGradient(0,0,0,0,0,w*.42);q.addColorStop(0,'#ffe0a6');q.addColorStop(.35,'#ffb87580');q.addColorStop(1,'#ff9a6800');b.fillStyle=q;b.fillRect(-w,-w*2,w*2,w*2);b.restore();
  q=b.createLinearGradient(0,0,w*.62,0);q.addColorStop(0,'#1b1747c8');q.addColorStop(1,'#1b174700');b.fillStyle=q;b.fillRect(0,0,w,hy);
  hills(hy+2,h*.13,1.2,'#5d3468');hills(hy+3,h*.07,3.9,'#2f2350');
  q=b.createLinearGradient(0,hy,0,h);q.addColorStop(0,'#2a1f47');q.addColorStop(1,'#0f1028');b.fillStyle=q;b.fillRect(0,hy,w,h-hy);was=-1}
 new ResizeObserver(()=>{scene();paint(0)}).observe(cv);
 function paint(v){if(!w)return;g.drawImage(back,0,0,w,h);const near=f*1.15/(h-hy)*.8,far=260;
  let q=g.createLinearGradient(0,hy,0,h);q.addColorStop(0,'#3b2a50');q.addColorStop(.35,'#23203f');q.addColorStop(1,'#1b1b36');g.fillStyle=q;quad(-6.2,2.5,near,far);
  // headlights on the road
  g.save();g.beginPath();g.moveTo(X(-6.2,near),Yy(near));g.lineTo(X(2.5,near),Yy(near));g.lineTo(X(2.5,far),Yy(far));g.lineTo(X(-6.2,far),Yy(far));g.clip();q=g.createRadialGradient(X(0,9),h,0,X(0,9),h,h*.62);q.addColorStop(0,'#fff1cf66');q.addColorStop(1,'#fff1cf00');g.fillStyle=q;g.fillRect(0,hy,w,h-hy);g.restore();
  g.fillStyle='#f4ead9b0';quad(1.95,2.08,near,far);g.fillStyle='#f4ead980';quad(-5.6,-5.47,near,far);
  for(let z=12-at%12;z<150;z+=12){const a=Math.max(near,z-12+2),e=a===near?z-12+5:a+3;if(e<=near)continue;g.globalAlpha=Math.min(1,26/a);g.fillStyle='#fff6e2';quad(-1.95,-1.8,a,e)}
  // posts with a reflector on both sides; they stretch a little with speed
  for(let z=30-at%30+150;z>14;z-=30)for(const s of[-7.2,3.6]){const x=X(s,z),y=Yy(z),k=f/z;if(x<-40||x>w+40)continue;g.globalAlpha=Math.min(1,50/z,(z-14)/6);g.fillStyle='#0d0e22';g.fillRect(x-.05*k,y-.95*k,.1*k,.95*k);g.fillStyle=s>0?'#ffd08a':'#ff6a4a';g.fillRect(x-.07*k-(v*.0012*k),y-.9*k,.14*k+v*.0024*k,.16*k)}
  g.globalAlpha=1;
  // the top of the dashboard
  const d=Math.min(34,h*.1);g.beginPath();g.moveTo(0,h);g.lineTo(0,h-d*.25);g.quadraticCurveTo(w*.5,h-d*1.5,w,h-d*.25);g.lineTo(w,h);g.closePath();g.fillStyle='#0b0d1f';g.fill();g.lineWidth=1.5;g.strokeStyle='#ffb98955';g.beginPath();g.moveTo(0,h-d*.25);g.quadraticCurveTo(w*.5,h-d*1.5,w,h-d*.25);g.stroke()}
 return(mph,dt)=>{if(!w)scene();if(mph<.3&&was===0)return;was=mph<.3?0:1;at+=mph*.447*dt/1000;paint(mph)}
}
