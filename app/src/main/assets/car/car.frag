precision highp float;
// WHEEL_F, SPLIT, HIGH and the other names in capitals are this car's measures: they come from its fit.json and go in front of this file
varying vec3 vP, vN, vW; varying float vS;
uniform sampler2D uPaint, uTrim;
#ifdef LAMP_F
uniform sampler2D uLamps;                                                     // lamps drawn in detail: above their colour, below what lights up
#endif
uniform vec3 uEye, uCol, uGlow; uniform vec4 uDoors; uniform vec3 uLids; uniform float uKind, uPart, uLight, uBrake, uNight, uAlpha, uFlip, uDim, uSweep; uniform vec2 uTurn;
// uKind: 0 skin, 1 moving panel, 2 inside of a panel, 3 wheel, 4 cabin, 5 mirror, 6 shadow
vec4 pick(vec2 a, vec2 b, vec2 c, vec2 d, vec4 k, sampler2D t) { vec2 s = 1.0 / vec2(2048.0, 1740.0); return texture2D(t, a*s)*k.x + texture2D(t, b*s)*k.y + texture2D(t, c*s)*k.z + texture2D(t, d*s)*k.w; }
vec3 sky(vec3 r) {                                                            // a dark studio: floor, bright horizon, long soft boxes
  float h = r.z + 0.05 * r.x; vec3 c = mix(vec3(0.020,0.022,0.027), vec3(0.10,0.11,0.125), smoothstep(-0.9, -0.05, h));
  c = mix(c, vec3(0.78,0.83,0.90), smoothstep(-0.03, 0.05, h)); c = mix(c, vec3(0.30,0.34,0.40), smoothstep(0.05, 0.42, h));
  float box = smoothstep(0.50, 0.56, h) * smoothstep(0.90, 0.82, h) * smoothstep(0.75, 0.60, abs(r.y + 0.10)); c += vec3(1.05,1.08,1.12) * box;
  c += vec3(0.35) * smoothstep(0.93, 1.0, h);
  return c * mix(1.0, 0.80, uNight);
}
// the welcome: in the dark only a passing light draws the edges. uDim 1 = everything lit, uSweep = where that light is (x)
vec3 stage(vec3 c, vec3 N, vec3 V) {
  if (uDim > 0.999) return c;
  float e = pow(1.0 - max(0.0, dot(N, V)), 2.2), b = exp(-pow((vW.x - uSweep) / 0.75, 2.0));
  return c * uDim + (1.0 - uDim) * vec3(0.72,0.82,1.0) * (0.10 * e + b * (0.55 * e + 0.16 * smoothstep(0.55, 1.0, N.z)));
}
void main() {
  if (uKind > 7.5) { float d = length(vP.yz); vec3 g = uGlow * (0.55 * exp(-d * d * 14.0) + 0.45 * pow(max(0.0, 1.0 - d), 2.5)); gl_FragColor = vec4(g, 0.75 * max(g.r, g.b)) * uAlpha; return; }       // glow of a lamp
  if (uKind > 6.5) {                                                            // pools of light: white ahead, red behind
    float y = abs(vW.y), f0 = vW.x - POOL.x, r0 = POOL.y - vW.x; vec3 a = vec3(0.0);
    if (f0 > 0.0) { float e0 = (y - 0.70 - 0.05 * f0) / (0.34 + 0.24 * f0); a = vec3(1.0,0.97,0.90) * exp(-e0 * e0) * smoothstep(0.0, 0.9, f0) * exp(-f0 * 0.75) * 0.50 * uLight; }
    else if (r0 > 0.0) { float e1 = (y - 0.62) / 0.60; a = vec3(1.0,0.06,0.07) * exp(-e1 * e1) * smoothstep(0.0, 0.8, r0) * exp(-r0 * 1.7) * 0.60 * max(uLight * 0.8, uBrake); }
    a *= mix(0.35, 1.0, uNight); gl_FragColor = vec4(a, 0.9 * max(a.r, a.b)) * uAlpha; return;
  }
  if (uKind > 5.5) { vec2 q = vP.xy / vec2(2.95, 1.42); float d = dot(q, q); gl_FragColor = vec4(uGlow * 0.0, 1.0) * (SHADOW * pow(max(0.0, 1.0 - d), 1.4)) * uAlpha; return; }
  vec3 N = normalize(vN), V = normalize(uEye - vW); bool back = gl_FrontFacing != (uFlip > 0.0); if (back) N = -N;
  float ay = abs(vP.y), plastic = 0.0; vec4 paint = vec4(0.0), trim = vec4(0.0); float top = 0.0; vec3 lampC = vec3(0.0), lampE = vec3(0.0);
  if (uKind < 2.5) {
    top = step(0.70, vS); float fr = mix(step(SPLIT.x, vP.x), step(SPLIT.y, vP.x), top), re = mix(step(vP.x, SPLIT.z), step(vP.x, SPLIT.w), top);
    vec4 k = vec4((1.0-top)*(1.0-fr)*(1.0-re), top*(1.0-fr)*(1.0-re), fr, re);
    vec2 a = vec2((vP.x+2.56)*400.0, 620.0-vP.z*HIGH.x), b = vec2((vP.x+2.56)*400.0, 650.0+ay*400.0);
    vec2 c = vec2(10.0+atan(ay, max(0.05, vP.x-1.3))*700.0, 1700.0-vP.z*HIGH.y), d = vec2(1034.0+atan(ay, max(0.05, -1.3-vP.x))*700.0, 1700.0-vP.z*HIGH.z);
    paint = pick(a, b, c, d, k, uPaint); trim = pick(a, b, c, d, k, uTrim);
    float r = min(length(vP.xz - WHEEL_F), length(vP.xz - WHEEL_R));
    if (ay > 0.55 && r < ARCH.x && vP.z < ARCH.y) discard;
#ifdef LAMP_F
    vec2 lq = mix((vec2((d.x - 1034.0) / 700.0, vP.z) - LAMP_R.xy) * LAMP_R.zw, (vec2((c.x - 10.0) / 700.0, vP.z) - LAMP_F.xy) * LAMP_F.zw, step(0.0, vP.x));
    vec2 lc = clamp(lq, 0.004, 0.996), lt = vec2((lc.x + step(vP.x, 0.0)) * 0.5, (1.0 - lc.y) * 0.5); lampC = texture2D(uLamps, lt).rgb; lampE = texture2D(uLamps, lt + vec2(0.0, 0.5)).rgb;
    lampE *= (k.z + k.w) * step(distance(lc, lq), 0.0001);
#endif
#ifdef SUV
    plastic = max(smoothstep(0.515, 0.500, r), smoothstep(0.50, 0.46, vP.z) * (1.0 - k.z * smoothstep(0.350, 0.362, vP.z) * step(ay, 0.74)));       // bare black plastic: sills, arches, lower bumpers
#endif
    float side = k.x, id = 0.0;                                                  // which moving panel this point belongs to
    if (side > 0.5) id = trim.g > 0.5 ? (vP.y > 0.0 ? 1.0 : 2.0) : trim.b > 0.5 ? (vP.y > 0.0 ? 3.0 : 4.0) : 0.0;
    else if (k.y > 0.5 && trim.g > 0.5) id = 5.0; else if (k.y + k.w > 0.5 && trim.b > 0.5) id = 6.0;
    if (uKind > 0.5) { if (abs(id - uPart) > 0.1) discard; }
    else {
      float o = id < 0.5 ? 0.0 : id < 1.5 ? uDoors.x : id < 2.5 ? uDoors.y : id < 3.5 ? uDoors.z : id < 4.5 ? uDoors.w : id < 5.5 ? uLids.x : uLids.y;
      if (o > 0.002) discard;
    }
  }
  vec3 R = reflect(-V, N); float f = pow(1.0 - max(0.0, dot(N, V)), 4.0), up = N.z * 0.5 + 0.5;
  vec3 L = normalize(vec3(0.35, 0.25, 0.9)); float dif = max(0.0, dot(N, L)); vec3 c; float al = 1.0;
  if (uKind < 0.5 && back) c = vec3(0.012,0.013,0.016);
  else if (uKind > 1.5 && uKind < 2.5) { c = mix(vec3(0.10,0.11,0.13), vec3(0.19,0.20,0.23), up); if (paint.r > 0.5) c = vec3(0.10,0.12,0.15);
    if (uPart > 4.5) {                                                           // under the hood lid and the trunk lid: pressed ribs
      vec2 q = uPart < 5.5 ? HOOD_Q : TRUNK_Q; float ed = max(abs(q.x), q.y);
      float rib = min(min(abs(ed - 0.86) * 0.5, abs(q.y - 0.30 - 0.32 * q.x) * 0.5), 1.0); c *= mix(1.45, 0.72, smoothstep(0.03, 0.07, rib)); } }
  else if (uKind > 2.5 && uKind < 3.5) {
    float r = length(vP.xz); vec3 sk = sky(R);
    if (vS < 0.15) { c = vec3(0.030) + 0.045 * dif + 0.05 * f; c *= 1.0 - 0.45 * smoothstep(0.0035, 0.0, abs(r - 0.306)) ; if (abs(vP.y) < 0.095) c *= 0.75 + 0.25 * step(0.25, fract(vP.y * 26.0));
#ifdef SUV
      c = c * 1.25 + vec3(0.016,0.017,0.019) + vec3(0.05) * smoothstep(0.016, 0.0, abs(r - 0.335)) * f;
#endif
    }
    else if (vS < 0.40) c = vec3(0.016,0.017,0.019) + 0.03 * sk;                                      // deep and dark
    else if (vS < 0.55) c = vec3(0.40,0.415,0.435) * (0.35 + 0.65 * dif) + sk * 0.62;                  // machined face
    else if (vS < 0.70) c = vec3(0.060,0.063,0.070) + sk * 0.10;                                      // painted flank
    else if (vS < 0.85) c = (vec3(0.20) + 0.18 * dif) * (0.85 + 0.15 * sin(r * 900.0));               // brake disc
    else c = r > 0.026 ? vec3(0.45) + 0.3 * sk : vec3(0.035) + 0.1 * sk;
  } else if (uKind > 3.5 && uKind < 4.5) {
    c = mix(vec3(0.075,0.08,0.09), vec3(0.24,0.25,0.28), up * 0.6 + dif * 0.4); vec3 k = sky(R); float li = 0.35 + 0.65 * dif;
    if (vS > 0.975) c = vec3(1.25,1.18,1.0);
    else if (vS > 0.925) c = vec3(0.92,0.70,0.08) * li;
    else if (vS > 0.875) c = vec3(0.10,0.36,0.85) * li;
    else if (vS > 0.825) c = (vec3(0.125,0.130,0.142) + 0.030 * (fract(sin(dot(floor(vP * 300.0), vec3(12.9, 78.2, 37.7))) * 43758.5) - 0.5)) * (0.45 + 0.75 * dif) + vec3(0.10,0.085,0.05) * exp(-6.0 * length(vP - TRUNK_LAMP));
    else if (vS > 0.775) c = vec3(0.075,0.078,0.086) * li + k * 0.12;
    else if (vS > 0.725) c = vec3(0.75,0.06,0.07) * li;
    else if (vS > 0.65) c = vec3(1.0,0.40,0.03) * li + k * 0.08;
    else if (vS > 0.55) c = vec3(0.42,0.435,0.455) * li + k * 0.38;
    else if (vS > 0.3) c = vec3(0.014,0.015,0.018) * (0.6 + dif) + k * 0.035;
  } else {
    float ao = mix(0.42, 1.0, smoothstep(0.14, 0.66, vP.z)); if (uKind > 4.5) {                                                           // mirrors: painted cap, black below, a light strip and the glass
      float my = ay - MIRROR.x, mz = vP.z - MIRROR.y, cut = 0.985 + 0.02 * (my - 0.90), tn = vP.y > 0.0 ? uTurn.x : uTurn.y; vec3 bl = vec3(0.022,0.024,0.028) + sky(R) * (0.06 + 0.40 * f), mb;
      if (N.x < -0.80 && my > 0.925) { gl_FragColor = vec4(stage(mix(vec3(0.10,0.13,0.17), vec3(0.46,0.53,0.62), smoothstep(0.95, 1.07, mz)) + 0.20 * sky(R), N, V), 1.0) * uAlpha; return; }
      if (mz < cut) { gl_FragColor = vec4(stage(bl, N, V), 1.0) * uAlpha; return; }
      if (mz < cut + 0.0075 && my > 0.95) { gl_FragColor = vec4(mix(vec3(0.20,0.18,0.16) * uDim, vec3(1.40,0.66,0.09), tn), 1.0) * uAlpha; return; } }     // mirrors: black below
    float face = max(0.0, dot(N, V)), flop = pow(face, 2.2);                     // metallic: bright where it faces you, deep at the edges
    float fl = fract(sin(dot(floor(vP * 260.0), vec3(12.99, 78.23, 37.72))) * 43758.55);
    vec3 pearl = mix(uCol * vec3(0.86,0.90,1.02), uCol, flop) * (0.30 + 0.62 * flop) + uCol * (0.34 * dif + 0.26 * up * up);
    c = (pearl + uCol * 0.10 * (fl - 0.5) * flop) * ao + sky(R) * (0.17 + 0.70 * f) * mix(0.5, 1.0, ao);
    if (uKind < 1.5) {
      vec3 g = mix(vec3(0.020,0.024,0.031), vec3(0.060,0.070,0.085), smoothstep(GLASS.x, GLASS.y, vP.z)) + sky(R) * (0.13 + 0.70 * f); c = mix(c, g, paint.r);
      c = mix(c, vec3(0.022,0.025,0.030) + sky(R) * 0.05, paint.g * (1.0 - paint.r * 0.6));
#ifdef SUV
      vec3 satin = vec3(0.088,0.093,0.102) * (0.55 + 0.75 * up + 0.35 * dif) + sky(R) * (0.085 + 0.30 * f) + vec3(0.10,0.11,0.12) * pow(1.0 - face, 3.0); c = mix(c, satin, paint.g * plastic);
      if (top > 0.5 && vP.z > 1.45) c = mix(c, mix(vec3(0.045,0.068,0.092), vec3(0.16,0.21,0.26), smoothstep(-0.45, 0.25, vP.x + 0.35 * ay)) + sky(R) * (0.10 + 0.6 * f), paint.r * step(vP.x, 0.2));       // the glass of the sunroof
#endif
      c = mix(c, vec3(0.30,0.31,0.33) + sky(R) * 0.75, trim.r);
      c = stage(c, N, V);
      if (vP.x > 0.0) c = mix(c, mix(mix(vec3(0.46,0.49,0.54) * uDim, vec3(1.30), uLight), mix(vec3(0.50,0.22,0.04) * uDim, vec3(1.35,0.62,0.08), vP.y > 0.0 ? uTurn.x : uTurn.y), trim.r), paint.b); else c = mix(c, mix(vec3(0.42,0.035,0.045) * uDim, vec3(1.0,0.10,0.12), max(uLight * 0.75, uBrake)), paint.b);
#ifdef LAMP_F
      float tn = vP.y > 0.0 ? uTurn.x : uTurn.y; vec3 lens = lampC * lampC * (0.75 + 0.45 * dif) * uDim + sky(R) * (0.05 + 0.50 * f) * uDim;
      lens = vP.x > 0.0 ? mix(lens, vec3(1.35,1.36,1.38), lampE.r * uLight) : mix(lens, vec3(1.25,0.13,0.14) * (0.55 + 0.75 * lampC.r), lampE.r * max(uLight * 0.75, uBrake));
      c = mix(c, mix(lens, vec3(1.38,0.66,0.08), lampE.g * tn), lampE.b);
#endif
      if (TAIL_TURN) c = mix(c, vec3(1.30,0.58,0.07), smoothstep(0.15, 0.40, trim.r) * (vP.y > 0.0 ? uTurn.x : uTurn.y));
    }
  }
  c = pow(max(c, 0.0), vec3(0.92));
  if (uKind > 3.5 && uKind < 4.5) c *= uDim; else if (uKind > 1.5) c = stage(c, N, V);       // the inside stays dark
  gl_FragColor = vec4(c, 1.0) * al * uAlpha;
}
