// Preview of the car with the same mesh, drawings and shaders the app uses. pose = {yaw, pitch, doors:[4], hood, trunk, ...}
const OUTDIR = new URLSearchParams(location.search).get('car') || 'out/';
const M = {
  mul(a,b){const r=new Float32Array(16);for(let c=0;c<4;c++)for(let i=0;i<4;i++){let s=0;for(let k=0;k<4;k++)s+=a[k*4+i]*b[c*4+k];r[c*4+i]=s}return r},
  id(){return new Float32Array([1,0,0,0,0,1,0,0,0,0,1,0,0,0,0,1])},
  tr(x,y,z){const m=M.id();m[12]=x;m[13]=y;m[14]=z;return m},
  rot(ax,ay,az,t){const l=Math.hypot(ax,ay,az),x=ax/l,y=ay/l,z=az/l,c=Math.cos(t),s=Math.sin(t),d=1-c;return new Float32Array([x*x*d+c,y*x*d+z*s,z*x*d-y*s,0,x*y*d-z*s,y*y*d+c,z*y*d+x*s,0,x*z*d+y*s,y*z*d-x*s,z*z*d+c,0,0,0,0,1])},
  about(p,r){return M.mul(M.tr(...p),M.mul(r,M.tr(-p[0],-p[1],-p[2])))}
};
async function car(canvas, base, dir = OUTDIR) {
  const gl = canvas.getContext('webgl', {alpha:true, premultipliedAlpha:true, antialias:true, preserveDrawingBuffer:true}); const fine = gl.getExtension('OES_standard_derivatives') ? '#extension GL_OES_standard_derivatives : enable\n' : '';
  const [vs, fs, bin, a, b, fit] = await Promise.all([fetch(base+'car.vert').then(r=>r.text()), fetch(base+'car.frag').then(r=>r.text()), fetch(base+dir+'car.bin').then(r=>r.arrayBuffer()), img(base+dir+'paint.png'), img(base+dir+'trim.png'), fetch(base+dir+'fit.json').then(r=>r.json())]), relief = fit.shader.includes('SUV') ? [await img(base+dir+'relief.png')] : [];
  function img(u){return new Promise(r=>{const i=new Image;i.onload=()=>r(i);i.src=u})}
  // four shares of car.frag, as in CarView.java: what each triangle needs and no more (split.py put them in groups)
  const NAMES = ['uVP','uModel','uShrink','uEye','uCol','uDoors','uLids','uKind','uPart','uLight','uBrake','uNight','uAlpha','uGlow','uFlip','uTurn','uDim','uSweep','uDrawn'];
  const share = name => { const pr = gl.createProgram(); for (const [t,s] of [[gl.VERTEX_SHADER,vs],[gl.FRAGMENT_SHADER,fine+fs.replace('\n','\n'+(name?'#define '+name+'\n':'')+fit.shader)]]) { const h=gl.createShader(t); gl.shaderSource(h,s); gl.compileShader(h); if(!gl.getShaderParameter(h,gl.COMPILE_STATUS)) throw Error(gl.getShaderInfoLog(h)); gl.attachShader(pr,h); }
    ['aPos','aSec','aNor'].forEach((n,i)=>gl.bindAttribLocation(pr,i,n)); gl.linkProgram(pr); gl.useProgram(pr); const u={}; NAMES.forEach(n=>u[n]=gl.getUniformLocation(pr,n)); ['uPaint','uTrim','uRelief'].forEach((n,i)=>gl.uniform1i(gl.getUniformLocation(pr,n),i)); return {pr,u}; };
  const ALL = {plain:share('PLAIN'), cut:share('CUT'), rest:share('REST'), lamp:share('')}; let u;
  const dv = new DataView(bin), np = dv.getUint32(0,true), nv = dv.getUint32(4,true), ni = dv.getUint32(8,true), P = {}; let o = 12;
  for (let i=0;i<np;i++,o+=16) { let n=''; for (let k=0;k<8;k++) { const c=dv.getUint8(o+k); if(c) n+=String.fromCharCode(c); } P[n]=[dv.getUint32(o+8,true), dv.getUint32(o+12,true)]; }
  const FULL = [P, groups('+')], LIGHT = [P, groups('-')]; if (LIGHT[1].b) { LIGHT[0] = {...P}; for (const n in P) if (n[0]=='-' && P[n.slice(1)]) LIGHT[0][n.slice(1)] = P[n]; } else LIGHT[1] = FULL[1];     // the lighter copy, for while it moves (lighter.py): p.moving
  function groups(sign) { const G = {}; for (const n in P) if (n[0]==sign && !P[n.slice(1)]) { const g=G[n[1]]=G[n[1]]||{plain:[]}; if (n[2]=='E') g.edge=P[n]; else if (n[2]=='L') g.lamp=P[n]; else g.plain.push({panel:+n[2], at:'stab'.indexOf(n[3]), range:P[n]}); } return G; }
  gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer()); gl.bufferData(gl.ARRAY_BUFFER, new Uint8Array(bin,o,nv*16), gl.STATIC_DRAW);
  gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, gl.createBuffer()); gl.bufferData(gl.ELEMENT_ARRAY_BUFFER, new Uint8Array(bin,o+nv*16,ni*2), gl.STATIC_DRAW);
  gl.vertexAttribPointer(0,3,gl.SHORT,true,16,0); gl.vertexAttribPointer(1,1,gl.SHORT,true,16,6); gl.vertexAttribPointer(2,4,gl.SHORT,true,16,8); [0,1,2].forEach(i=>gl.enableVertexAttribArray(i));
  [a,b,...relief].forEach((im,i)=>{ gl.activeTexture(gl.TEXTURE0+i); gl.bindTexture(gl.TEXTURE_2D, gl.createTexture());
    const c=document.createElement('canvas'); c.width=c.height=2048; c.getContext('2d').drawImage(im,0,0,2048,2048); gl.texImage2D(gl.TEXTURE_2D,0,gl.RGB,gl.RGB,gl.UNSIGNED_BYTE,c); gl.generateMipmap(gl.TEXTURE_2D);
    gl.texParameteri(gl.TEXTURE_2D,gl.TEXTURE_MIN_FILTER,gl.LINEAR_MIPMAP_LINEAR); for (const w of [gl.TEXTURE_WRAP_S,gl.TEXTURE_WRAP_T]) gl.texParameteri(gl.TEXTURE_2D,w,gl.CLAMP_TO_EDGE); });
  gl.enable(gl.DEPTH_TEST); gl.enable(gl.BLEND); gl.blendFunc(gl.ONE,gl.ONE_MINUS_SRC_ALPHA);
  return function draw(p) {
    const [P, G] = p.moving ? LIGHT : FULL;
    const W=canvas.width,H=canvas.height; gl.viewport(0,0,W,H); gl.clearColor(0,0,0,0); gl.clear(gl.COLOR_BUFFER_BIT|gl.DEPTH_BUFFER_BIT);
    const cp=Math.cos(p.pitch), sp=Math.sin(p.pitch), cy=Math.cos(p.yaw), sy=Math.sin(p.yaw), D=p.dist||13, t=[p.tx||0,p.ty||0,p.tz==null?.62:p.tz];
    const f=[cp*cy,cp*sy,sp], r=[-sy,cy,0], up=[-sp*cy,-sp*sy,cp], eye=[t[0]+f[0]*D,t[1]+f[1]*D,t[2]+f[2]*D], k=p.zoom||4.6, n=D-4, q=D+4, dot=(a,b)=>a[0]*b[0]+a[1]*b[1]+a[2]*b[2];
    const view=new Float32Array([r[0],up[0],f[0],0,r[1],up[1],f[1],0,r[2],up[2],f[2],0,-dot(r,eye),-dot(up,eye),-dot(f,eye),1]);
    const proj=new Float32Array([k*H/W,0,0,0,0,k,0,0,0,0,-(q+n)/(q-n),-1,0,0,-2*q*n/(q-n),0]);
    const d=p.doors||[0,0,0,0], hood=p.hood||0, trunk=p.trunk||0, tn=p.turn||[0,0], st=p.steer||0, sp2=p.spin||0, one=M.id(), vp=M.mul(proj,view), only=n=>!p.only||p.only.includes(n);
    const use=s=>{ u=s.u; gl.useProgram(s.pr); gl.uniformMatrix4fv(u.uVP,false,vp); gl.uniform3fv(u.uEye,eye); gl.uniform3fv(u.uCol,p.col||[.30,.34,.40]); gl.uniform3f(u.uGlow,0,0,0); gl.uniform1f(u.uAlpha,1); gl.uniform1f(u.uDim,p.dim==null?1:p.dim); gl.uniform1f(u.uSweep,p.sweep||0);
      gl.uniform4fv(u.uDoors,d); gl.uniform3f(u.uLids,hood,trunk,0); gl.uniform1f(u.uLight,p.light||0); gl.uniform1f(u.uBrake,p.brake||0); gl.uniform1f(u.uNight,p.night||0); gl.uniform2f(u.uTurn,tn[0],tn[1]); };
    const draw3=([s,c],kind,model,shrink=0,id=0,flip=1)=>{ gl.uniform1f(u.uFlip,flip); gl.uniform1f(u.uKind,kind); gl.uniform1f(u.uPart,id); gl.uniform1f(u.uShrink,shrink); gl.uniformMatrix4fv(u.uModel,false,model||one); gl.drawElements(gl.TRIANGLES,c,gl.UNSIGNED_SHORT,s*2); };
    const go=(part,kind,model,shrink,id,flip)=>{ if (only(part)) draw3(P[part],kind,model,shrink,id,flip); };
    const HF=fit.front, HB=fit.rear, lid=([x,z,deg],o)=>M.about([x,0,z],M.rot(0,1,0,deg*Math.PI/180*o)), mf=[], skins=[['body',0,one,1],['body',0,one,-1]];
    [[1,0],[-1,1]].forEach(([s,i])=>{ mf[i]=M.about([HF[0],HF[1]*s,HF[2]],M.rot(-.03,0,1,-s*1.15*d[i]));
      if (d[i]>.002) skins.push(['front',1+i,mf[i],s]); if (d[i+2]>.002) skins.push(['rear',3+i,M.about([HB[0],HB[1]*s,HB[2]],M.rot(-.03,0,1,-s*1.15*d[i+2])),s]);
      if (hood>.002) skins.push(['hood',5,lid(fit.hood,hood),s]); if (trunk>.002) skins.push(['trunk',6,lid(fit.trunk,trunk),s]); });
    const away=(panel,s)=>(panel==1?d[s>0?0:1]:panel==3?d[s>0?2:3]:panel==5?hood:panel==6?trunk:0)>.002;      // this piece of the body is open: its own piece draws it
    gl.disable(gl.BLEND);
    use(ALL.plain); for (const [n,id,m,s] of skins) if (only(n)) for (const g of G[n[0]].plain) if (id||!away(g.panel,s)) { gl.uniform4f(u.uDrawn,g.at==0?1:0,g.at==1?1:0,g.at==2?1:0,g.at==3?1:0); draw3(g.range,id?1:0,m,0,id,s); }
    use(ALL.cut); for (const [n,id,m,s] of skins) if (only(n)) { const g=G[n[0]]; if (id) { for (const g2 of g.plain) draw3(g2.range,2,m,.048,id,s); for (let i=1;i<9;i++) { draw3(g.edge,2,m,.006*i,id,s); if (g.lamp) draw3(g.lamp,2,m,.006*i,id,s); } } draw3(g.edge,id?1:0,m,0,id,s); }
    use(ALL.lamp); for (const [n,id,m,s] of skins) if (only(n)&&G[n[0]].lamp) draw3(G[n[0]].lamp,id?1:0,m,0,id,s);
    use(ALL.rest); go('mirror',5,mf[0],0,0,1); go('mirror',5,mf[1],0,0,-1);
    go('seats',4); go('cabin',4); go('wells',4); if (hood>.002) go('bay',4); if (trunk>.002) go('boot',4); go('steer',4); if (P.rails) go('rails',3);
    for (const [x,y,z] of fit.wheels.flatMap(([x,y,z])=>[[x,y,z],[x,-y,z]])) { let m=M.mul(M.tr(x,y,z), M.mul(M.rot(0,0,1,(x>0?st:0)+(y<0?Math.PI:0)), M.rot(0,1,0,y<0?-sp2:sp2))); go('wheel',3,m); }
    gl.enable(gl.BLEND); gl.depthMask(false); go('ground',6); go('ground',6,null,0,0,-1); const big=new Float32Array([3,0,0,0,0,3,0,0,0,0,1,0,0,0,0,1]); go('beam',7,big); go('beam',7,big,0,0,-1);
    // lamp glow: squares that face the camera
    const halo=(x,y,z,dx,dy,size,c,a)=>{ const l=Math.max(0,(f[0]*dx+f[1]*dy)/Math.hypot(dx,dy)); a*=Math.min(1,l*2.5); if(a<.01) return; const o=.12; gl.uniform3f(u.uGlow,c[0]*a,c[1]*a,c[2]*a);
      go('halo',8,new Float32Array([f[0]*size,f[1]*size,f[2]*size,0,r[0]*size,r[1]*size,r[2]*size,0,up[0]*size,up[1]*size,up[2]*size,0,x+f[0]*o,y+f[1]*o,z+f[2]*o,1])); };
    for (const s of [1,-1]) for (const [x,y,z,dx,dy,size,a,k] of fit.halos)
      halo(x,y*s,z,dx,dy*s,size,[[1,.97,.92],[1,.08,.08],[1,.50,.06]][k],a*(k<2?p.light||0:tn[s>0?0:1]));
    gl.depthMask(true);
  };
}
