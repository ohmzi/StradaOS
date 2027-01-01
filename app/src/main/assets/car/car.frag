precision highp float;
// WHEEL_F, SPLIT, HIGH and the other names in capitals are this car's measures: they come from its fit.json and go in front of this file
#ifndef REFLECT
#define REFLECT 1.0
#endif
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
#ifdef LAYERS
// The sedan's lamps are worked out here, point by point, so they stay sharp at any size. p = metres round the corner and up. HEAD_*, TAIL_*: their lines, from shape.py
float sg(vec2 p, vec2 a, vec2 b) { vec2 e = b - a, w = p - a; return length(w - e * clamp(dot(w, e) / dot(e, e), 0.0, 1.0)); }
void pe(vec2 p, vec2 a, vec2 b, inout float d, inout float s) {                 // one side of a closed outline
  vec2 e = b - a, w = p - a, q = w - e * clamp(dot(w, e) / dot(e, e), 0.0, 1.0); d = min(d, dot(q, q));
  bvec3 k = bvec3(p.y >= a.y, p.y < b.y, e.x * w.y > e.y * w.x); if (all(k) || !any(k)) s = -s; }
float cov(float d, float px) { return clamp(0.5 - d / px, 0.0, 1.0); }          // how much of this dot is inside
float line(float d, float w, float px) { return cov(d - max(w, px * 0.5), px) * min(1.0, 2.0 * w / px); }
float footprint(vec2 p) {
#ifdef GL_OES_standard_derivatives
  return max(0.0006, 0.75 * length(fwidth(p)));
#else
  return 0.004;
#endif
}
// glass cut to points: each side of the cell leans its own way and shows another piece of the room
vec3 cut(vec2 q, vec3 N, vec3 V, vec3 T, vec3 B, float lean, float e) {
  return mix(sky(reflect(-V, normalize(N + lean * T * sign(q.x)))), sky(reflect(-V, normalize(N + lean * B * sign(q.y)))), smoothstep(-e, e, abs(q.y) - abs(q.x))); }
void across(vec3 N, float way, out vec3 T, out vec3 B) { B = normalize(vec3(0.0, 0.0, 1.0) - N * N.z); T = cross(B, N) * way * (vP.y > 0.0 ? 1.0 : -1.0); }
vec2 sink(vec3 N, vec3 V, vec3 T, vec3 B) { return clamp(vec2(dot(V, T), dot(V, B)) / max(0.40, dot(V, N)), -1.2, 1.2); }     // where a thing below the glass appears

vec3 tailLamp(vec3 c, vec2 p, vec3 N, vec3 V, float turn, float px) {
  float d = 9.0, s = 1.0; TAIL_EDGE(p, d, s); d = s * sqrt(d); float in_ = cov(d, px), on = max(uLight * 0.85, uBrake), spill = clamp(1.0 - d / 0.055, 0.0, 1.0);
  c += vec3(0.52,0.012,0.016) * on * spill * spill * spill; if (in_ < 0.004) return c;                  // lit, it reddens the paint round it
  vec3 T, B; across(N, -1.0, T, B); vec2 v = sink(N, V, T, B), m = p - 0.007 * v, h = p - 0.020 * v; vec3 R = reflect(-V, N); float f = pow(1.0 - max(0.0, dot(N, V)), 4.0), off = mix(uDim, 1.0, on);
  float side = TAIL_SIDE(p), wing = step(0.0, side), seam = TAIL_SEAM(p), brow = TAIL_BROW(p.x), ed = -d;
  // the deep red chamber at the outside, a fine line in it; the lower arm on the lid is brighter
  vec3 o = mix(mix(vec3(0.34,0.018,0.026), vec3(0.50,0.028,0.036), smoothstep(0.742, 0.760, p.y)), mix(vec3(0.15,0.007,0.014), vec3(0.42,0.026,0.034), smoothstep(0.785, 0.885, m.y)), wing) * off;
  // the ribbon: a wide band of red light that bends round the window and runs along the foot. u: 0 its outer edge, 1 its inner
  float a = 9.0, b = 9.0, e = 9.0, q = 1.0; TAIL_RIBBON(m, a, b, e, q); a = sqrt(a); b = sqrt(b); e = sqrt(e); float u = a / (a + b), wide = a + b, rib = cov(q * min(min(a, b), e), px) * wing;
  o += vec3(0.30,0.006,0.010) * on * exp(-a / 0.022) * wing;
  float thin = line(TAIL_THIN(m), 0.0021, px) * wing; o = mix(o, mix(vec3(0.56,0.042,0.048) * off, vec3(1.02,0.085,0.080), on), thin * 0.85);
  float tone = u < 0.5 ? mix(0.74, 1.04, smoothstep(0.0, 0.40, u)) : mix(0.60, 1.02, smoothstep(0.50, 0.84, u)), lips = max(line(abs(u - 0.5) * wide, 0.0011, px), max(line(a, 0.0019, px), line(b, 0.0024, px)));
  float hot = exp(-pow((u - 0.25) / 0.13, 2.0)) + exp(-pow((u - 0.77) / 0.13, 2.0));
  o = mix(o, mix(vec3(0.70,0.046,0.054) * tone * off + vec3(0.17,0.035,0.035) * lips * off, vec3(1.00,0.070,0.064) * (0.80 + 0.20 * tone) + vec3(0.26,0.25,0.20) * hot * (0.70 + 0.60 * uBrake), on), rib);
  float arm = TAIL_ARM(m), al = line(arm, 0.0068, px) * (1.0 - wing), hook = line(TAIL_HOOK(m), 0.0036, px) * (1.0 - wing), at = sqrt(max(0.0, 1.0 - pow(min(1.0, arm / 0.0068), 2.0)));
  o += vec3(0.30,0.006,0.010) * on * exp(-arm / 0.014) * (1.0 - wing);
  o = mix(o, mix(vec3(0.74,0.060,0.062) * (0.72 + 0.34 * at) * off, vec3(1.02,0.085,0.076) + vec3(0.26,0.26,0.21) * at * (0.70 + 0.60 * uBrake), on), max(al, hook));
  // the brake row along the top: a cup for each lamp, a bright line under them
  float n = fract(m.x / 0.0335) - 0.5, far = clamp(0.0335 / px * 0.20 - 0.4, 0.0, 1.0), y = (m.y - 0.8955) / max(0.004, TAIL_BROW(m.x) - 0.8955), row = cov(0.8955 - p.y, px) * cov(p.x - 0.853, px);
  float cup = mix(0.95, 0.84 + 0.24 * smoothstep(0.0, 0.6, y) - 0.20 * exp(-pow((n + 0.12) / 0.13, 2.0)) * smoothstep(0.80, 0.15, y) + 0.16 * exp(-pow((n - 0.16) / 0.12, 2.0)) * smoothstep(1.0, 0.2, y), far), led = mix(0.55, exp(-n * n / 0.030) * exp(-pow((y - 0.45) / 0.40, 2.0)), far);
  o = mix(o, vec3(0.66,0.040,0.048) * cup * off + vec3(0.14,0.004,0.006) * on + uBrake * (vec3(0.42,0.040,0.034) + vec3(0.50,0.24,0.18) * led), row);
  o = mix(o, mix(vec3(0.84,0.085,0.085) * off, vec3(1.05,0.10,0.09), on), line(abs(m.y - 0.8925), 0.0020, px) * cov(p.x - 0.853, px) * 0.85);
  // over the brow: smoked glass, then the slanted facet that catches the sky
  vec3 tilt = sky(reflect(-V, normalize(N + 0.42 * B))); float lum = dot(tilt, vec3(0.33));
  o = mix(o, mix(vec3(0.120,0.014,0.020) + 0.07 * tilt, vec3(0.66,0.050,0.060) * (0.74 + 0.36 * lum) + 0.06 * tilt, smoothstep(0.790, 0.885, p.x)) * off + vec3(0.16,0.004,0.006) * on, cov(brow - p.y, px));
  o *= 1.0 - 0.30 * line(abs(p.y - brow), 0.0013, px);
  // the clear windows: reverse lamp on the lid, indicator on the wing, each in a silver frame
  float w1 = 9.0, t1 = 1.0, w2 = 9.0, t2 = 1.0; TAIL_LID(p, w1, t1); TAIL_WING(p, w2, t2); float w = wing > 0.5 ? t2 * sqrt(w2) : t1 * sqrt(w1), near = TAIL_SIDE(h); turn *= mix(0.10, 1.0, wing);
  float ry = mix(0.5, abs(fract(h.y / 0.0078) - 0.5) * 2.0, clamp(0.0078 / px * 0.30 - 0.3, 0.0, 1.0)), rx = abs(fract(h.x / 0.0190 + 0.15 * ry) - 0.5) * 2.0;      // flutes across, broken up by soft uprights
  vec3 room = sky(normalize(reflect(-V, normalize(N + B * (0.22 + 0.45 * (ry - 0.5)))))), clear;
  if (wing > 0.5) {
    float box = smoothstep(0.046, 0.040, near + 0.0016 * ry), bulb = length((h - vec2(0.7060, 0.860)) * vec2(1.0, 0.80));
    clear = mix((vec3(0.36,0.37,0.38) + 0.40 * room) * (0.66 + 0.34 * ry) * (0.90 + 0.14 * rx), vec3(0.090,0.082,0.084) * (0.85 + 0.35 * ry) + 0.07 * room, box);
    clear = mix(clear, vec3(0.62,0.28,0.09) * (0.70 + 0.35 * ry), 0.75 * smoothstep(0.018, 0.006, bulb));
  } else {
    float prism = smoothstep(0.010, 0.016, -near) * smoothstep(0.080, 0.074, -near), bar = abs(fract(near / 0.0210) - 0.5) * 2.0, deep = smoothstep(0.074, 0.110, -near) * smoothstep(0.235, 0.190, -near);
    clear = mix((vec3(0.20,0.205,0.21) + 0.30 * room) * (0.70 + 0.30 * ry) * (1.0 - 0.45 * deep), vec3(0.34,0.35,0.36) * (0.45 + 0.85 * smoothstep(0.15, 0.75, bar)) + 0.36 * room, prism);
  }
  clear *= mix(uDim, 1.0, turn) * (0.70 + 0.30 * smoothstep(0.0, 0.010, -w)); clear = mix(clear, vec3(1.42,0.64,0.08) * (0.74 + 0.36 * ry), turn) + vec3(0.20,0.008,0.010) * on * smoothstep(0.022, 0.0, -w);
  clear = mix(clear, (vec3(0.42,0.43,0.45) + 0.45 * sky(reflect(-V, normalize(N + 0.8 * B)))) * uDim, 0.85 * line(abs(w + 0.0034), 0.0017, px));
  o = mix(o, clear, cov(w, px)); o *= 1.0 - 0.65 * line(abs(w), 0.0013, px);
  // the gap between lid and wing: two black lips, and the dark between them
  o *= 1.0 - 0.45 * smoothstep(0.024, 0.009, seam); o = mix(o, vec3(0.016,0.014,0.016) + 0.05 * sky(R) * uDim, line(seam, 0.0090, px)); o *= 1.0 - 0.85 * line(seam, 0.0021, px);
  o *= 1.0 - 0.80 * smoothstep(0.0062, 0.0015, ed);                                                    // dark where the glass meets the body
  o += sky(R) * (0.030 + 0.40 * f) * uDim * (1.0 - 0.6 * on);                                          // smooth glass over all of it
  return mix(c, o, in_);
}

vec3 headLamp(vec3 c, vec2 p, vec3 N, vec3 V, float turn, float px) {
  float d = 9.0, s = 1.0; HEAD_EDGE(p, d, s); d = s * sqrt(d); float in_ = cov(d, px); if (in_ < 0.004) return c;
  vec3 T, B; across(N, 1.0, T, B); vec2 v = sink(N, V, T, B), m = p - 0.010 * v, h = p - 0.020 * v; float f = pow(1.0 - max(0.0, dot(N, V)), 4.0);
  float lo = HEAD_LOW(h.x), hi = HEAD_HIGH(h.x), y = (h.y - lo) / (hi - lo), x = HEAD_U(h.x);
  // a silver bowl, darker at the back, never black
  vec3 o = vec3(0.115,0.122,0.135) * (0.70 + 0.75 * smoothstep(0.15, 0.95, y)) + 0.16 * sky(reflect(-V, normalize(N + B * (0.9 - 1.5 * y))));
  // a row of cut crystal: leaning cells that melt into each other, with a clear bright edge between two
  float bow = 2.0 * y - 1.0, u = (x - 0.060 - 0.035 * y + 0.016 * bow * bow) / 0.128, n = floor(u), q = fract(u), first = step(u, 1.0);
  float body = smoothstep(0.23, 0.30, y) * smoothstep(0.90, 0.83, y) * smoothstep(0.0, 0.08, u) * smoothstep(6.0, 5.92, u);
  float soft = 0.04 + px / 0.022; vec2 k = vec2(q * 2.0 - 1.0, (y - 0.565) / 0.305); vec3 g = cut(k, N, V, T, B, 0.55, soft), g2 = cut(k.yx * vec2(1.0, -1.0) + 0.35 * k, N, V, T, B, 0.95, soft);
  float core = exp(-dot(k * vec2(1.0, 0.85), k * vec2(1.0, 0.85)) * 2.2), wall = exp(-min(q, 1.0 - q) * 0.128 * HEAD_LONG / 0.0042), facet = exp(-abs(abs(k.x) - abs(k.y)) * 9.0);
  vec3 ice = vec3(0.155,0.170,0.190) + 0.44 * g + 0.20 * g2 + vec3(0.13,0.145,0.16) * facet + vec3(0.30,0.33,0.37) * wall;
  ice *= 0.86 + 0.22 * y; ice *= mix(uDim, 1.0, uLight);
  ice = mix(ice, ice * 0.95 + vec3(0.17,0.18,0.20) + vec3(0.40,0.40,0.385) * core + 0.16 * wall, uLight);      // lit from inside: the cuts still show
  o *= mix(uDim, 1.0, uLight); o += vec3(0.30,0.32,0.35) * uLight * smoothstep(0.0, 0.5, y) * 0.8; o = mix(o, ice, body);
  // amber at the outer corner
  float am = smoothstep(0.868, 0.880, x - 0.05 * y) * cov(d + 0.010, 0.004), ar = abs(fract(h.y / 0.011) - 0.5) * 2.0; ar = mix(0.5, ar, clamp(0.011 / px * 0.35 - 0.3, 0.0, 1.0));
  o = mix(o, mix(vec3(0.62,0.25,0.035) * (0.70 + 0.45 * ar) * uDim, vec3(1.50,0.70,0.10) * (0.85 + 0.25 * ar), turn), am);
  // daytime light: a frosted tube along the foot that turns up before the amber
  float tube = HEAD_GUIDE(m), tl = line(tube, 0.0072, px), tt = sqrt(max(0.0, 1.0 - pow(min(1.0, tube / 0.0072), 2.0)));
  o += vec3(0.45,0.47,0.50) * uLight * exp(-max(0.0, tube - 0.007) / 0.012) * 0.6;
  o = mix(o, mix((vec3(0.46,0.48,0.52) * (0.62 + 0.45 * tt) + 0.10 * sky(reflect(-V, N))) * uDim, vec3(1.35,1.36,1.38), uLight), tl);
  o = mix(o, vec3(0.030,0.032,0.036), 0.85 * line(abs(d), 0.0030, px));                // a slim dark seal round it
  o += sky(reflect(-V, N)) * (0.045 + 0.45 * f) * uDim;
  return mix(c, o, in_);
}
#endif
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
  vec3 lampAt = vec3(0.0); float lampPx = 0.004, ay = abs(vP.y), plastic = 0.0; vec4 paint = vec4(0.0), trim = vec4(0.0); float top = 0.0; vec3 lampC = vec3(0.0), lampE = vec3(0.0);
  if (uKind < 2.5) {
    top = step(0.70, vS); float fr = mix(step(SPLIT.x, vP.x), step(SPLIT.y, vP.x), top), re = mix(step(vP.x, SPLIT.z), step(vP.x, SPLIT.w), top);
    vec4 k = vec4((1.0-top)*(1.0-fr)*(1.0-re), top*(1.0-fr)*(1.0-re), fr, re);
    vec2 a = vec2((vP.x+2.56)*400.0, 620.0-vP.z*HIGH.x), b = vec2((vP.x+2.56)*400.0, 650.0+ay*400.0);
    vec2 c = vec2(10.0+atan(ay, max(0.05, vP.x-1.3))*700.0, 1700.0-vP.z*HIGH.y), d = vec2(1034.0+atan(ay, max(0.05, -1.3-vP.x))*700.0, 1700.0-vP.z*HIGH.z);
    paint = pick(a, b, c, d, k, uPaint); trim = pick(a, b, c, d, k, uTrim);
    float r = min(length(vP.xz - WHEEL_F), length(vP.xz - WHEEL_R));
    if (ay > 0.55 && r < ARCH.x && vP.z < ARCH.y) discard;
#ifdef LAYERS
    { bool ahead = vP.x > 0.0; vec2 l = vec2((ahead ? c.x - 10.0 : d.x - 1034.0) / 700.0 * 1.15, vP.z); lampPx = footprint(l);                       // measured everywhere: a slope needs its neighbours too
      lampAt = vec3(l, ahead ? (vP.x > SPLIT.x ? HEAD_BOX(l.x, l.y) : 0.0) : (vP.x < SPLIT.z ? TAIL_BOX(l.x, l.y) : 0.0)); if (!ahead) lampAt.x = -l.x; }
#endif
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
#ifdef PLATE
      if (vP.x < SPLIT.z) c = mix(c, vec3(0.47,0.48,0.50) * (0.62 + 0.38 * dif + 0.25 * up) + 0.08 * sky(R), cov(max(ay - PLATE.x, abs(vP.z - PLATE.y) - PLATE.z), lampPx));      // number plate: matt, no text
#endif
      c = stage(c, N, V);
      if (vP.x > 0.0) c = mix(c, mix(mix(vec3(0.46,0.49,0.54) * uDim, vec3(1.30), uLight), mix(vec3(0.50,0.22,0.04) * uDim, vec3(1.35,0.62,0.08), vP.y > 0.0 ? uTurn.x : uTurn.y), trim.r), paint.b); else c = mix(c, mix(vec3(0.42,0.035,0.045) * uDim, vec3(1.0,0.10,0.12), max(uLight * 0.75, uBrake) * REFLECT), paint.b);
#ifdef LAYERS
      if (lampAt.z > 0.5) c = lampAt.x > 0.0 ? headLamp(c, lampAt.xy, N, V, vP.y > 0.0 ? uTurn.x : uTurn.y, lampPx) : tailLamp(c, vec2(-lampAt.x, lampAt.y), N, V, vP.y > 0.0 ? uTurn.x : uTurn.y, lampPx);
#endif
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
