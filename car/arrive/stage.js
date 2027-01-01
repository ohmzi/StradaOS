// The arrival in a browser, drawn with the same files, shaders and steps as the app (ArrivalStage.java). stage(canvas, {...}) gives draw(t, pose)
const X = {
  mul(a, b) { const r = new Float32Array(16); for (let c = 0; c < 4; c++) for (let i = 0; i < 4; i++) { let s = 0; for (let k = 0; k < 4; k++) s += a[k*4+i]*b[c*4+k]; r[c*4+i] = s } return r },
  id() { return new Float32Array([1,0,0,0,0,1,0,0,0,0,1,0,0,0,0,1]) },
  tr(x, y, z) { const m = X.id(); m[12] = x; m[13] = y; m[14] = z; return m },
  scale(x, y, z) { const m = X.id(); m[0] = x; m[5] = y; m[10] = z; return m },
  rot(ax, ay, az, t) { const l = Math.hypot(ax,ay,az), x = ax/l, y = ay/l, z = az/l, c = Math.cos(t), s = Math.sin(t), d = 1-c; return new Float32Array([x*x*d+c,y*x*d+z*s,z*x*d-y*s,0,x*y*d-z*s,y*y*d+c,z*y*d+x*s,0,x*z*d+y*s,y*z*d-x*s,z*z*d+c,0,0,0,0,1]) },
  rigid(m) { const r = X.id(); for (let i = 0; i < 3; i++) for (let j = 0; j < 3; j++) r[j*4+i] = m[i*4+j]; for (let i = 0; i < 3; i++) r[12+i] = -(m[i*4]*m[12] + m[i*4+1]*m[13] + m[i*4+2]*m[14]); return r },   // the way back from a move that only turns and shifts
  at(m, p, w = 1) { return [0,1,2].map(i => m[i]*p[0] + m[4+i]*p[1] + m[8+i]*p[2] + m[12+i]*w) }
};
const COLS = 'x y z heading pitch roll heave wFL wFR wRL wRR steer sFL sFR sRL sRR light brake left right tx ty tz yaw cpitch dist home world fade ambR ambG ambB keyX keyY keyZ keyR keyG keyB'.split(' ');
// What the car's own shader (car.frag) needs to know about the place it is in. uWorld 0 leaves it as it was: a studio
const CAR_WORLD = `uniform float uWorld; uniform mat4 uToWorld; uniform sampler2D uRoom; uniform vec3 uAmb, uKey, uKeyCol, uFloor;
vec3 place(vec3 r) { vec3 w = mat3(uToWorld[0].xyz, uToWorld[1].xyz, uToWorld[2].xyz) * r; vec2 q = w.xy / (1.0 + abs(w.z)) * 0.5; vec3 t = texture2D(uRoom, vec2(0.5 + q.x, 0.5 - q.y)).rgb; t = t * t * 2.2; return w.z > 0.0 ? t : mix(t * 0.5, uFloor, smoothstep(0.0, -0.25, w.z)); }
vec3 worldly(vec3 N) { return uAmb * (0.72 + 0.55 * N.z) + uKeyCol * max(0.0, dot(N, uKey)); }
`;
function worldCar(fs) {
  const put = (a, b) => { if (!fs.includes(a)) throw Error('car.frag has changed: ' + a); fs = fs.replace(a, b) };
  put('vec3 sky(vec3 r) {', CAR_WORLD + 'vec3 sky(vec3 r) {\n  if (uWorld > 0.999) return place(r);');
  put('return c * mix(1.0, 0.80, uNight);', 'c *= mix(1.0, 0.80, uNight); return uWorld > 0.001 ? mix(c, place(r), uWorld) : c;');
  put('float dif = max(0.0, dot(N, L)); vec3 c;', 'float dif = max(0.0, dot(N, L)); vec3 wl = uWorld > 0.001 ? mix(vec3(1.0), worldly(N), uWorld) : vec3(1.0); vec3 c;');
  put('+ uCol * (0.34 * dif + 0.26 * up * up);', '+ uCol * (0.34 * dif + 0.26 * up * up); pearl *= wl;');
  put('sky(R) * (0.17 + 0.70 * f)', 'sky(R) * (mix(0.17, 0.34, uWorld) + 0.70 * f)');
  put('uCol * 0.10 * (fl - 0.5) * flop', 'uCol * 0.10 * (1.0 - 0.8 * uWorld) * (fl - 0.5) * flop');
  if (fs.includes('vec3 satin = vec3(0.088,0.093,0.102)')) put('vec3 satin = vec3(0.088,0.093,0.102)', 'vec3 satin = wl * vec3(0.088,0.093,0.102)');
  put('if (uKind > 3.5 && uKind < 4.5) c *= uDim;', 'if (uKind > 1.5 && uKind < 4.5) c *= mix(vec3(1.0), wl, 0.85); if (uKind > 3.5 && uKind < 4.5) c *= uDim;');
  return fs;
}
async function stage(canvas, {scene, car, color = [.335,.345,.362], mark = '', len = 452, cx = 372, cy = 396}) {
  const gl = canvas.getContext('webgl', {alpha: true, premultipliedAlpha: true, antialias: true, preserveDrawingBuffer: true}); gl.getExtension('OES_standard_derivatives'); const FINE = '#extension GL_OES_standard_derivatives : enable\n';
  const text = u => fetch(u).then(r => { if (!r.ok) throw Error(u); return r.text() }), bytes = u => fetch(u).then(r => r.arrayBuffer()), img = u => new Promise((r, e) => { const i = new Image; i.onload = () => r(i); i.onerror = () => e(Error(u)); i.src = u });
  const build = (vs, fs, at) => { const p = gl.createProgram(); for (const [t, s] of [[gl.VERTEX_SHADER, vs], [gl.FRAGMENT_SHADER, fs]]) { const h = gl.createShader(t); gl.shaderSource(h, s); gl.compileShader(h); if (!gl.getShaderParameter(h, gl.COMPILE_STATUS)) throw Error(gl.getShaderInfoLog(h) + s.slice(0, 200)); gl.attachShader(p, h) } at.forEach((n, i) => gl.bindAttribLocation(p, i, n)); gl.linkProgram(p); if (!gl.getProgramParameter(p, gl.LINK_STATUS)) throw Error(gl.getProgramInfoLog(p)); const u = {}, n = gl.getProgramParameter(p, gl.ACTIVE_UNIFORMS); for (let i = 0; i < n; i++) { const k = gl.getActiveUniform(p, i).name.replace('[0]', ''); u[k] = gl.getUniformLocation(p, k) } return {p, u} };
  const texture = (i, o = {}) => { const t = gl.createTexture(); gl.bindTexture(gl.TEXTURE_2D, t); gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGB, gl.RGB, gl.UNSIGNED_BYTE, i); const pow = n => (n & (n-1)) === 0, mip = pow(i.width) && pow(i.height); if (mip) gl.generateMipmap(gl.TEXTURE_2D); gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, mip ? gl.LINEAR_MIPMAP_LINEAR : gl.LINEAR); for (const w of [gl.TEXTURE_WRAP_S, gl.TEXTURE_WRAP_T]) gl.texParameteri(gl.TEXTURE_2D, w, o.repeat ? gl.REPEAT : gl.CLAMP_TO_EDGE); return t };
  const square = (i, w, h) => { const c = document.createElement('canvas'); c.width = w; c.height = h; c.getContext('2d').drawImage(i, 0, 0, w, h); return c };
  const target = (w, h, depth) => { const t = gl.createTexture(), f = gl.createFramebuffer(); gl.bindTexture(gl.TEXTURE_2D, t); gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, w, h, 0, gl.RGBA, gl.UNSIGNED_BYTE, null); gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.LINEAR); for (const k of [gl.TEXTURE_WRAP_S, gl.TEXTURE_WRAP_T]) gl.texParameteri(gl.TEXTURE_2D, k, gl.CLAMP_TO_EDGE);
    gl.bindFramebuffer(gl.FRAMEBUFFER, f); gl.framebufferTexture2D(gl.FRAMEBUFFER, gl.COLOR_ATTACHMENT0, gl.TEXTURE_2D, t, 0); if (depth) { const r = gl.createRenderbuffer(); gl.bindRenderbuffer(gl.RENDERBUFFER, r); gl.renderbufferStorage(gl.RENDERBUFFER, gl.DEPTH_COMPONENT16, w, h); gl.framebufferRenderbuffer(gl.FRAMEBUFFER, gl.DEPTH_ATTACHMENT, gl.RENDERBUFFER, r) } gl.bindFramebuffer(gl.FRAMEBUFFER, null); return {t, f, w, h} };
  const AT = ['aPos', 'aNor', 'aCol'], G = {}; for (const n of ['far.vert', 'far.frag', 'puff.vert', 'mark.vert', 'shade.vert', 'shade.frag', scene.light, 'glow.vert', 'glow.frag', 'veil.vert', 'veil.frag', ...scene.shaders]) G[n] = await text('gl/' + n);
  const P = {}; for (const [n, v, f] of [['far','far.vert','far.frag'], ['glow','glow.vert','glow.frag'], ['veil','veil.vert','veil.frag'], ['shade','shade.vert','shade.frag'], ...scene.programs]) P[n] = build(G[v], /^(far|glow|veil|shade)$/.test(n) ? G[f] : FINE + G[scene.light] + G[f], AT);
  // the scene
  const sb = await bytes(scene.dir + 'scene.bin'), sv = new DataView(sb), SP = {}; { let o = 12; for (let i = 0, n = sv.getUint32(0, true); i < n; i++, o += 24) { let s = ''; for (let k = 0; k < 8; k++) { const c = sv.getUint8(o+k); if (c) s += String.fromCharCode(c) } SP[s] = [0,4,8,12].map(k => sv.getUint32(o+8+k, true)) }
    var sBuf = gl.createBuffer(), sIdx = gl.createBuffer(); const nv = sv.getUint32(4, true); gl.bindBuffer(gl.ARRAY_BUFFER, sBuf); gl.bufferData(gl.ARRAY_BUFFER, new Uint8Array(sb, o, nv*16), gl.STATIC_DRAW); gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, sIdx); gl.bufferData(gl.ELEMENT_ARRAY_BUFFER, new Uint8Array(sb, o + nv*16), gl.STATIC_DRAW) }
  const quad = gl.createBuffer(); gl.bindBuffer(gl.ARRAY_BUFFER, quad); gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1,-1,1,-1,-1,1,1,1]), gl.STATIC_DRAW);
  const T = {}; for (const [k, f, o] of scene.textures) T[k] = texture(o && o.size ? square(await img(scene.dir + f), ...o.size) : await img(scene.dir + f), o);
  const tr = new Float32Array(await bytes(scene.dir + 'track.bin')), FR = tr.length / COLS.length;
  const pose = t => { const f = Math.max(0, Math.min(FR - 1.001, t*60)), i = Math.floor(f), k = f - i, r = {}; COLS.forEach((c, j) => { const a = tr[i*COLS.length+j], b = tr[(i+1)*COLS.length+j]; r[c] = a + (b-a)*k }); return r };
  // the car
  const base = car.base, [cv, cf, cb, fit, ...art] = await Promise.all([text(base+'car.vert'), text(base+'car.frag'), bytes(base+car.dir+'car.bin'), fetch(base+car.dir+'fit.json').then(r => r.json()), img(base+car.dir+`paint${mark}.png`), img(base+car.dir+`trim${mark}.png`), ...(car.dir ? [img(base+car.dir+'relief.png')] : [])]);
  const C = build(cv, FINE + worldCar(cf).replace('\n', '\n' + fit.shader), ['aPos', 'aSec', 'aNor']), cd = new DataView(cb), CP = {}; { let o = 12; for (let i = 0, n = cd.getUint32(0, true); i < n; i++, o += 16) { let s = ''; for (let k = 0; k < 8; k++) { const c = cd.getUint8(o+k); if (c) s += String.fromCharCode(c) } CP[s] = [cd.getUint32(o+8, true), cd.getUint32(o+12, true)] }
    var cBuf = gl.createBuffer(), cIdx = gl.createBuffer(); const nv = cd.getUint32(4, true); gl.bindBuffer(gl.ARRAY_BUFFER, cBuf); gl.bufferData(gl.ARRAY_BUFFER, new Uint8Array(cb, o, nv*16), gl.STATIC_DRAW); gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, cIdx); gl.bufferData(gl.ELEMENT_ARRAY_BUFFER, new Uint8Array(cb, o + nv*16), gl.STATIC_DRAW) }
  const CT = art.map(i => texture(square(i, 2048, 2048))); for (let i = 0; i < 3; i++) gl.enableVertexAttribArray(i);
  const bind = (unit, t) => { gl.activeTexture(gl.TEXTURE0 + unit); gl.bindTexture(gl.TEXTURE_2D, t) };
  gl.enable(gl.BLEND); gl.blendFunc(gl.ONE, gl.ONE_MINUS_SRC_ALPHA);
  const wheels = (p, f) => [['FL',0,1],['FR',0,-1],['RL',1,1],['RR',1,-1]].forEach(([n, a, s]) => { const [wx, wy, wz] = fit.wheels[a]; f(X.mul(X.mul(X.tr(wx, wy*s, wz + p['w'+n]), X.rot(0,0,1,(a ? 0 : p.steer) + (s < 0 ? Math.PI : 0))), X.rot(0,1,0,s*p['s'+n]))) });
  let sunward = X.id(), mirror, shade = scene.shade ? target(512, 512, false) : null;

  function drawCar(vp, eye, B, p, flip, what) {
    const {p: pr, u} = C; gl.useProgram(pr); gl.bindBuffer(gl.ARRAY_BUFFER, cBuf); gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, cIdx); gl.vertexAttribPointer(0,3,gl.SHORT,true,16,0); gl.vertexAttribPointer(1,1,gl.SHORT,true,16,6); gl.vertexAttribPointer(2,4,gl.SHORT,true,16,8);
    CT.forEach((t, i) => bind(i, t)); bind(3, T.room); gl.uniform1i(u.uPaint, 0); gl.uniform1i(u.uTrim, 1); if (u.uRelief) gl.uniform1i(u.uRelief, 2); gl.uniform1i(u.uRoom, 3);
    const back = X.rigid(B), M = X.mul(vp, B), e = X.at(back, eye), k = X.at(back, [p.keyX, p.keyY, p.keyZ], 0); gl.frontFace(flip ? gl.CW : gl.CCW);
    gl.uniformMatrix4fv(u.uVP, false, M); gl.uniform3fv(u.uEye, e); gl.uniform3fv(u.uCol, color); gl.uniform3f(u.uGlow, 0,0,0); gl.uniform1f(u.uAlpha, 1); gl.uniform1f(u.uDim, 1); gl.uniform1f(u.uSweep, 0); gl.uniform4f(u.uDoors, 0,0,0,0); gl.uniform3f(u.uLids, 0,0,0);
    gl.uniform1f(u.uLight, p.light); gl.uniform1f(u.uBrake, p.brake); gl.uniform1f(u.uNight, 1); gl.uniform2f(u.uTurn, p.left, p.right); gl.uniform1f(u.uWorld, p.world); gl.uniformMatrix4fv(u.uToWorld, false, B); gl.uniform3f(u.uAmb, p.ambR, p.ambG, p.ambB); gl.uniform3fv(u.uKey, k); gl.uniform3f(u.uKeyCol, p.keyR, p.keyG, p.keyB); gl.uniform3fv(u.uFloor, scene.floor);
    const go = (part, kind, m, shrink = 0, id = 0, f = 1) => { gl.uniform1f(u.uFlip, f); gl.uniform1f(u.uKind, kind); gl.uniform1f(u.uPart, id); gl.uniform1f(u.uShrink, shrink); gl.uniformMatrix4fv(u.uModel, false, m || X.id()); const [s, c] = CP[part]; gl.drawElements(gl.TRIANGLES, c, gl.UNSIGNED_SHORT, s*2) };
    if (what !== 'halo') {
      go('body', 0); go('body', 0, null, 0, 0, -1); go('seats', 4); go('cabin', 4); go('wells', 4); go('steer', 4); if (CP.rails) go('rails', 3); go('mirror', 5); go('mirror', 5, null, 0, 0, -1);
      wheels(p, m => go('wheel', 3, m));
    }
    if (what !== 'body') {
      gl.depthMask(false); const l = Math.hypot(e[0], e[1], e[2]), f = e.map(v => v/l); let r = [-f[1], f[0], 0]; const rl = Math.hypot(r[0], r[1]) || 1; r = rl > 1e-3 ? r.map(v => v/rl) : [0,1,0]; const up = [f[1]*r[2]-f[2]*r[1], f[2]*r[0]-f[0]*r[2], f[0]*r[1]-f[1]*r[0]];
      for (const s of [1, -1]) for (const [x, y, z, dx, dy, size, a, k] of fit.halos) { let w = a*(k === 0 ? p.light : k === 1 ? Math.max(p.light, 1.7*p.brake) : s > 0 ? p.left : p.right); const q = Math.max(0, (f[0]*dx + f[1]*dy*s)/Math.hypot(dx, dy)); w *= Math.min(1, 2.5*q); if (w < .01) continue; const c = [[1,.97,.92],[1,.08,.08],[1,.5,.06]][k], z_ = size*(k < 2 ? 1 + .9*q*p.world : 1); gl.uniform3f(u.uGlow, c[0]*w, c[1]*w, c[2]*w);
        go('halo', 8, new Float32Array([f[0]*z_,f[1]*z_,f[2]*z_,0, r[0]*z_,r[1]*z_,r[2]*z_,0, up[0]*z_,up[1]*z_,up[2]*z_,0, x+f[0]*.12, y*s+f[1]*.12, z+f[2]*.12, 1])) }
      gl.depthMask(true);
    }
    gl.frontFace(gl.CCW);
  }

  return Object.assign(function draw(t, over = {}) {
    const W = canvas.width, H = canvas.height, p = {...pose(t), ...over}, U = 720, wide = U*W/H; if (!mirror && scene.mirror) mirror = target(W >> 1, H >> 1, true);
    // the camera
    const cp = Math.cos(p.cpitch), sp = Math.sin(p.cpitch), cy_ = Math.cos(p.yaw), sy = Math.sin(p.yaw), f = [cp*cy_, cp*sy, sp], r = [-sy, cy_, 0], up = [-sp*cy_, -sp*sy, cp], eye = [p.tx + f[0]*p.dist, p.ty + f[1]*p.dist, p.tz + f[2]*p.dist], dot = (a, b) => a[0]*b[0] + a[1]*b[1] + a[2]*b[2];
    const view = new Float32Array([r[0],up[0],f[0],0, r[1],up[1],f[1],0, r[2],up[2],f[2],0, -dot(r,eye),-dot(up,eye),-dot(f,eye),1]), zoom = 28*len/(fit.length*U), n = 2, q = 300, ox = p.home*(2*cx/wide - 1), oy = p.home*(1 - 2*cy/U);
    const proj = new Float32Array([zoom*U/wide,0,0,0, 0,zoom,0,0, -ox,-oy,-(q+n)/(q-n),-1, 0,0,-2*q*n/(q-n),0]), vp = X.mul(proj, view);
    const B = X.mul(X.tr(p.x, p.y, p.z + p.heave), X.mul(X.rot(0,0,1,p.heading), X.mul(X.tr(0,0,.4), X.mul(X.rot(0,1,0,-p.pitch), X.mul(X.rot(1,0,0,p.roll), X.tr(0,0,-.4))))));
    const use = name => { const o = P[name]; gl.useProgram(o.p); const u = o.u; let i = 0; for (const k of ['Tile','Rock','Wide','Soft','Light','Shops','Mirror','Shade','Far']) if (u['u'+k]) { const x = k === 'Mirror' ? mirror.t : k === 'Shade' ? shade.t : T[k.toLowerCase()]; bind(i, x); gl.uniform1i(u['u'+k], i++) }
      const s = (k, ...v) => u[k] && gl['uniform' + v.length + 'f'](u[k], ...v); u.uVP && gl.uniformMatrix4fv(u.uVP, false, vp); s('uEye', ...eye); s('uCar', p.x, p.y, Math.cos(p.heading), Math.sin(p.heading)); s('uLamps', p.light, Math.max(p.light*.38, p.brake*1.25), p.left, p.right); s('uFade', p.x, p.y, p.fade, Math.min(7, .8 + p.fade*.55)); s('uScreen', W, H); s('uTime', t); s('uRight', ...r); s('uUp', ...up); s('uToEye', ...f); s('uWind', ...(scene.wind || [0,0,0]), 0); u.uSunward && gl.uniformMatrix4fv(u.uSunward, false, sunward); s('uAlpha', p.alpha == null ? 1 : p.alpha);
      s('uView', Math.atan2(-f[0], -f[1]), -p.cpitch); s('uLens', wide/U/zoom, 1/zoom, ox, oy); s('uSpan', ...scene.span); return s };
    const part = name => { const [v0, , i0, c] = SP[name]; gl.bindBuffer(gl.ARRAY_BUFFER, sBuf); gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, sIdx); gl.vertexAttribPointer(0,4,gl.SHORT,true,16,v0*16); gl.vertexAttribPointer(1,4,gl.BYTE,true,16,v0*16+8); gl.vertexAttribPointer(2,4,gl.UNSIGNED_BYTE,true,16,v0*16+12); gl.drawElements(gl.TRIANGLES, c, gl.UNSIGNED_SHORT, i0*2) };
    const flat = () => { gl.bindBuffer(gl.ARRAY_BUFFER, quad); gl.vertexAttribPointer(0,2,gl.FLOAT,false,0,0); gl.disableVertexAttribArray(1); gl.disableVertexAttribArray(2); gl.drawArrays(gl.TRIANGLE_STRIP, 0, 4); gl.enableVertexAttribArray(1); gl.enableVertexAttribArray(2) };
    gl.clearColor(0,0,0,0);
    if (scene.shade && p.fade > .1) {                                                         // the car's outline as the sun sees it, 7 m across
      const K = scene.shade, a = Math.atan2(K[1], K[0]), e = Math.asin(K[2]), F = [Math.cos(e)*Math.cos(a), Math.cos(e)*Math.sin(a), Math.sin(e)], R = [-Math.sin(a), Math.cos(a), 0], Q = [-Math.sin(e)*Math.cos(a), -Math.sin(e)*Math.sin(a), Math.cos(e)], at = [p.x, p.y, p.z + .6], k = 1/3.3;
      sunward = new Float32Array([R[0]*k,Q[0]*k,-F[0]*.05,0, R[1]*k,Q[1]*k,-F[1]*.05,0, R[2]*k,Q[2]*k,-F[2]*.05,0, -dot(R,at)*k,-dot(Q,at)*k,dot(F,at)*.05,1]);
      gl.bindFramebuffer(gl.FRAMEBUFFER, shade.f); gl.viewport(0, 0, 512, 512); gl.clear(gl.COLOR_BUFFER_BIT); gl.disable(gl.DEPTH_TEST); gl.disable(gl.BLEND); const {p: pr, u} = P.shade; gl.useProgram(pr); gl.bindBuffer(gl.ARRAY_BUFFER, cBuf); gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, cIdx); gl.disableVertexAttribArray(1); gl.disableVertexAttribArray(2); gl.vertexAttribPointer(0,3,gl.SHORT,true,16,0);
      const cast = (part, m, f = 1) => { gl.uniform1f(u.uFlip, f); gl.uniformMatrix4fv(u.uVP, false, X.mul(sunward, m ? X.mul(B, m) : B)); const [q, c] = CP[part]; gl.drawElements(gl.TRIANGLES, c, gl.UNSIGNED_SHORT, q*2) };
      cast('body'); cast('body', null, -1); cast('mirror'); cast('mirror', null, -1); if (CP.rails) cast('rails'); wheels(p, (m) => cast('wheel', m)); gl.enableVertexAttribArray(1); gl.enableVertexAttribArray(2); gl.enable(gl.BLEND); gl.bindFramebuffer(gl.FRAMEBUFFER, null);
    }
    if (scene.mirror && p.fade > .1) { gl.bindFramebuffer(gl.FRAMEBUFFER, mirror.f); gl.viewport(0, 0, mirror.w, mirror.h); gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT); gl.enable(gl.DEPTH_TEST); drawCar(X.mul(vp, X.scale(1,1,-1)), [eye[0], eye[1], -eye[2]], B, p, true); gl.bindFramebuffer(gl.FRAMEBUFFER, null) }
    gl.viewport(0, 0, W, H); gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT);
    if (p.cpitch < 1.2 && p.fade > .1) { gl.disable(gl.DEPTH_TEST); use('far'); flat(); gl.enable(gl.DEPTH_TEST) } else gl.enable(gl.DEPTH_TEST);
    const glow = (at, size, c, kind = 0) => { const s = use('glow'); s('uAt', ...at); s('uSize', ...size); s('uGlow', ...c); s('uKind', kind); flat() };
    if (p.fade > .01) scene.draw({gl, use, part, glow, p, t, eye, f, SP, marks() { gl.depthMask(false); use('mark'); part('marks'); gl.depthMask(true) }});
    drawCar(vp, eye, B, p, false);
    if (p.fade > .01) { gl.depthMask(false); if (scene.after) scene.after({gl, use, part, glow, p, t, eye, f, B, fit}); use('puff'); part('smoke'); gl.depthMask(true) }
    gl.disable(gl.DEPTH_TEST); const v = use('veil'); v('uDark', Math.max(0, 1 - t/.45)); v('uEdge', (scene.edge || .55)*Math.min(1, Math.max(0, (p.fade - 6)/40))); flat();
  }, {pose, END: (FR - 1)/60});
}
const SCENES = {
  lot: {dir: 'out/lot/', light: 'light.glsl', shaders: ['stage.vert', 'floor.frag', 'wall.frag', 'thing.frag', 'puff.frag', 'mark.frag'], mirror: true, floor: [.055, .048, .045], span: [0, Math.PI/3, 15*Math.PI/180, -Math.PI/180],
    programs: [['floor','stage.vert','floor.frag'], ['wall','stage.vert','wall.frag'], ['thing','stage.vert','thing.frag'], ['puff','puff.vert','puff.frag'], ['mark','mark.vert','mark.frag']],
    textures: [['tile','tile.jpg',{repeat:1,size:[1024,1024]}], ['wide','wide.jpg',{repeat:1}], ['soft','soft.jpg',{repeat:1}], ['light','light.jpg'], ['shops','shops.jpg',{size:[4096,512]}], ['far','far.jpg'], ['room','room.jpg']],
    draw(s) { s.use('wall'); s.part('shops'); s.gl.depthMask(false); s.use('floor'); s.part('floor'); s.marks(); s.use('thing'); s.part('things'); s.part('cars') },
    after(s) { const H = [0,1,2].map(i => s.B[i]); for (const o of [1, -1]) { const at = X.at(s.B, [2.26, .70*o, .66]), e = s.eye.map((v, i) => v - at[i]), l = Math.hypot(...e), k = Math.max(0, (e[0]*H[0] + e[1]*H[1] + e[2]*H[2])/l), a = s.p.light*s.p.world*Math.pow(k, 3.5), n = at.map((v, i) => v + e[i]/l*.35); if (a > .01) { s.glow(n, [1.5,1.5], [.62*a,.60*a,.56*a]); s.glow(n, [4.6,.9], [.20*a,.26*a,.36*a], 1) } }
      for (const [x, y] of [[-11,2.7],[19,2.7],[-26,20.4],[4,20.4],[34,20.4]]) { const d = Math.hypot(x-s.eye[0], y-s.eye[1], 8-s.eye[2]), k = s.p.world*Math.min(1, s.p.fade/20); for (const o of [-1,1]) s.glow([x+o, y, 8.1], [1.7,1.7], [.95*k,.66*k,.36*k]) } }},
  desert: {dir: 'out/desert/', edge: .34, light: 'sun.glsl', shaders: ['sun.vert', 'land.frag', 'stuff.frag', 'dust.frag', 'track.frag', 'chip.vert'], shade: [-.7011, -.5609, .4407], floor: [.42, .22, .12], span: [0, Math.PI/3, 16*Math.PI/180, -2*Math.PI/180], wind: [.10, .04, .05],
    programs: [['land','sun.vert','land.frag'], ['stuff','sun.vert','stuff.frag'], ['chip','chip.vert','stuff.frag'], ['puff','puff.vert','dust.frag'], ['mark','mark.vert','track.frag']],
    textures: [['tile','tile.jpg',{repeat:1}], ['rock','rock.jpg',{repeat:1}], ['soft','soft.jpg',{repeat:1}], ['far','far.jpg'], ['room','room.jpg']],
    draw(s) { s.use('land'); s.part('wide'); s.part('near'); s.use('stuff'); s.part('things'); s.part('plants'); s.use('chip'); s.part('chips'); s.marks() }}
};
