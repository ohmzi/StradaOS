precision highp float;
// WHEEL_F, SPLIT, HIGH and the other names in capitals are this car's measures: they come from its fit.json and go in front of this file
// Made in four shares, so that each dot pays only for what may be there (see split.py). With none of these names it does everything:
//   PLAIN  skin that lies in one drawing, with no edge and no lamp: nothing is cut out, and what is behind it can be skipped
//   CUT    the edges of the skin, and the inside of a panel
//   REST   wheels, cabin, mirrors, shadow, light on the ground, glow
#if defined(PLAIN) || defined(CUT) || defined(REST)
#define NOLAMPS
#endif
#ifndef REFLECT
#define REFLECT 1.0
#endif
varying vec3 vP, vN, vW; varying float vS;
uniform sampler2D uPaint, uTrim;
#ifdef SUV
uniform sampler2D uRelief; uniform highp mat4 uModel; varying float vO;            // small depth, drawn: how steep it is, and how dark in there. vO: how open to the light
#endif
uniform vec3 uEye, uCol, uGlow; uniform vec4 uDoors; uniform vec3 uLids; uniform float uKind, uPart, uLight, uBrake, uNight, uAlpha, uFlip, uDim, uSweep; uniform vec2 uTurn;
// uKind: 0 skin, 1 moving panel, 2 inside of a panel, 3 wheel, 4 cabin, 5 mirror, 6 shadow
vec4 pick(vec2 a, vec2 b, vec2 c, vec2 d, vec4 k, sampler2D t) { vec2 s = 1.0 / vec2(2048.0, 1740.0); return texture2D(t, a*s)*k.x + texture2D(t, b*s)*k.y + texture2D(t, c*s)*k.z + texture2D(t, d*s)*k.w; }
#ifdef WORLD
// Only for the arrival (car/arrive): the car stands in a place, not in the studio. uWorld: 1 in the place, 0 back in the studio. uRoom: what is round it
uniform float uWorld; uniform mat4 uToWorld; uniform sampler2D uRoom; uniform vec3 uAmb, uKey, uKeyCol, uFloor;
vec3 place(vec3 r) { vec3 w = mat3(uToWorld[0].xyz, uToWorld[1].xyz, uToWorld[2].xyz) * r; vec2 q = w.xy / (1.0 + abs(w.z)) * 0.5; vec3 t = texture2D(uRoom, vec2(0.5 + q.x, 0.5 - q.y)).rgb; t = t * t * 2.2; return w.z > 0.0 ? t : mix(t * 0.5, uFloor, smoothstep(0.0, -0.25, w.z)); }
vec3 worldly(vec3 N) { return uAmb * (0.72 + 0.55 * N.z) + uKeyCol * max(0.0, dot(N, uKey)); }
#define LIT wl *
#else
#define LIT
#endif
vec3 sky(vec3 r) {                                                            // a dark studio: floor, bright horizon, long soft boxes
#ifdef WORLD
  if (uWorld > 0.999) return place(r);
#endif
  float h = r.z + 0.05 * r.x; vec3 c = mix(vec3(0.020,0.022,0.027), vec3(0.10,0.11,0.125), smoothstep(-0.9, -0.05, h));
  c = mix(c, vec3(0.78,0.83,0.90), smoothstep(-0.03, 0.05, h)); c = mix(c, vec3(0.30,0.34,0.40), smoothstep(0.05, 0.42, h));
  float box = smoothstep(0.50, 0.56, h) * smoothstep(0.90, 0.82, h) * smoothstep(0.75, 0.60, abs(r.y + 0.10)); c += vec3(1.05,1.08,1.12) * box;
  c += vec3(0.35) * smoothstep(0.93, 1.0, h);
#ifdef WORLD
  if (uWorld > 0.001) return mix(c * mix(1.0, 0.80, uNight), place(r), uWorld);
#endif
  return c * mix(1.0, 0.80, uNight);
}
// the welcome: in the dark only a passing light draws the edges. uDim 1 = everything lit, uSweep = where that light is (x)
vec3 stage(vec3 c, vec3 N, vec3 V) {
  if (uDim > 0.999) return c;
  float e = pow(1.0 - max(0.0, dot(N, V)), 2.2), b = exp(-pow((vW.x - uSweep) / 0.75, 2.0));
  return c * uDim + (1.0 - uDim) * vec3(0.72,0.82,1.0) * (0.10 * e + b * (0.55 * e + 0.16 * smoothstep(0.55, 1.0, N.z)));
}
// The lamps are worked out here, point by point, so they stay sharp at any size. p = metres along the lamp and up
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

#if defined(LAYERS) && !defined(NOLAMPS)
// The sedan's. HEAD_*, TAIL_*: their lines, from shape.py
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
  vec3 T, B; across(N, 1.0, T, B); vec2 v = sink(N, V, T, B), m = p - 0.008 * v, h = p - 0.017 * v; vec3 R = reflect(-V, N); float f = pow(1.0 - max(0.0, dot(N, V)), 4.0), on = uLight, off = mix(uDim, 1.0, on);
  float lip = HEAD_LIP(p.x), under = HEAD_UNDER(p.x), tip = smoothstep(1.060, 1.110, p.x + 0.5 * (p.y - 0.74));
  // a smoked box behind clear glass: dark, but never a flat black
  float ft = HEAD_FOOT(h.x), hd = HEAD_TOP(h.x), y = (h.y - ft) / (hd - ft);
  vec3 o = (vec3(0.040,0.043,0.050) + 0.075 * sky(reflect(-V, normalize(N + 0.5 * B)))) * (0.75 + 0.5 * smoothstep(0.9, 1.5, y)) * off;
  // the crystal: eight curved blades of clear glass, one behind the other. u counts them from the outside, each ends in a bright rim at its foot
  float e = clamp(1.0 - y, 0.0, 1.0), sweep = 0.022 * e * e + 0.030 * (1.0 - sqrt(max(0.0, 1.0 - pow(e, 4.0) * 0.97))), u = (1.026 - h.x - sweep) / 0.0503, n = floor(u), q = fract(u), fine = px / 0.0503, scoop = y - 0.20 * (1.0 - q) * (1.0 - q);
  float row = smoothstep(-0.02 - 1.5 * px / 0.048, 0.02, scoop) * smoothstep(1.10, 0.96, y) * smoothstep(-0.95, -0.80, u) * smoothstep(8.05, 7.95, u);
  vec3 T2 = normalize(T * (1.0 - 1.6 * q) + 0.35 * B), g1 = sky(reflect(-V, normalize(N + 0.75 * T2))), g2 = sky(reflect(-V, normalize(N + B * (0.9 - 1.5 * y) - 0.4 * T)));
  float ridge = exp(-(1.0 - q) * 0.0503 / (0.0016 + 0.5 * px)), back = exp(-q * 0.0503 / (0.0010 + 0.5 * px)), thread = mix(0.4, pow(0.5 + 0.5 * cos((1.0 - q) * 34.0), 3.0), clamp(0.016 / fine - 0.3, 0.0, 1.0)) * smoothstep(0.42, 0.62, q);
  float rim = exp(-abs(scoop - 0.045) * (hd - ft) / (0.0020 + 0.5 * px)), deep = smoothstep(0.02, 0.75, q);
  vec3 ice = mix(vec3(0.050,0.055,0.064), vec3(0.185,0.198,0.220), deep) + 0.40 * g1 * deep * (0.45 + 0.55 * y) + 0.16 * g2 + vec3(0.20,0.215,0.235) * thread * (0.35 + 0.65 * y) + vec3(0.50,0.53,0.56) * ridge * (0.45 + 0.55 * e) + vec3(0.10) * back + vec3(0.70,0.72,0.74) * rim;
  ice *= off; float glow = exp(-pow((q - 0.58) / 0.30, 2.0)) * smoothstep(-0.1, 0.55, y) * smoothstep(1.25, 0.70, y);
  ice += on * (vec3(0.16,0.17,0.19) + vec3(0.62,0.63,0.62) * glow + vec3(0.30,0.32,0.34) * (ridge + rim));
  o += vec3(0.11,0.12,0.135) * on * smoothstep(0.55, 0.0, abs(y - 0.5) - 0.35);
  o = mix(o, ice, row);
  // the inner end: fins that lie across, an upright bar between them
  vec2 k = vec2((h.x - 0.571) / 0.052, (h.y - 0.6495 - 0.12 * (h.x - 0.571)) / 0.029); float fin = abs(fract(h.y / 0.0094 - 0.12 * k.x) - 0.5) * 2.0; fin = mix(0.45, smoothstep(0.55, 0.95, fin), clamp(0.0094 / px * 0.35 - 0.3, 0.0, 1.0));
  float comb = smoothstep(1.02, 0.80, max(abs(k.x), abs(k.y) * (1.0 + 1.1 * max(0.0, -k.x - 0.2)))) * (1.0 - row) * smoothstep(1.1, -0.2, abs(k.x));
  o = mix(o, ((vec3(0.10,0.108,0.12) + vec3(0.34,0.36,0.385) * fin + 0.16 * g2) + vec3(0.40,0.42,0.45) * line(abs(h.x - 0.589 - 0.10 * (h.y - 0.65)), 0.0028, px)) * off + on * vec3(0.20,0.21,0.23) * (0.5 + fin), comb * 0.9);
  // the clear corner: pale glass, the side marker in it
  vec3 pale = (vec3(0.13,0.138,0.15) + 0.34 * sky(reflect(-V, normalize(N + 0.35 * B)))) * uDim; float corner = smoothstep(1.085, 1.105, p.x + 0.35 * (p.y - 0.72)); o = mix(o, pale, corner * 0.9);
  float w = 9.0, t = 1.0; HEAD_AMBER(m, w, t); w = t * sqrt(w); float flute = abs(fract((m.x + 0.5 * m.y) / 0.0105) - 0.5) * 2.0; flute = mix(0.5, flute, clamp(0.0105 / px * 0.35 - 0.3, 0.0, 1.0));
  o = mix(o, mix((vec3(0.66,0.23,0.030) * (0.70 + 0.50 * flute) + 0.06 * sky(R)) * uDim + vec3(0.20,0.07,0.01) * on, vec3(1.50,0.68,0.09) * (0.85 + 0.25 * flute), turn), cov(w, px)); o = mix(o, vec3(0.75,0.77,0.80) * off, line(abs(w - 0.0016), 0.0016, px) * smoothstep(0.700, 0.735, m.y) * 0.8);
  // daytime light: two slanted bars of fine threads at the outside that run on as a tube along the foot
  float bar = HEAD_BAR(m), tube = HEAD_TUBE(m), bl = line(bar, 0.0108, px) * cov(0.669 - m.y, 0.003) * smoothstep(0.752, 0.738, m.y), tl = line(tube, 0.0060, px), tt = sqrt(max(0.0, 1.0 - pow(min(1.0, tube / 0.0060), 2.0)));
  float comb2 = mix(0.5, abs(fract((m.x - 0.72 * m.y) / 0.0050) - 0.5) * 2.0, clamp(0.0050 / px * 0.35 - 0.3, 0.0, 1.0));
  o += vec3(0.42,0.44,0.47) * on * (exp(-max(0.0, min(tube, bar) - 0.006) / 0.010)) * 0.55;
  o = mix(o, mix((vec3(0.34,0.355,0.385) * (0.60 + 0.50 * tt) + 0.14 * sky(R)) * uDim, vec3(1.35,1.36,1.38), on), tl);
  o = mix(o, mix((vec3(0.44,0.46,0.49) + vec3(0.24,0.25,0.26) * comb2 + 0.20 * g2) * uDim, vec3(1.36,1.37,1.39) - 0.14 * comb2, on), bl);
  // the brow over it: a bright chrome strip, its darker underside, and a shadow below
  vec3 hi = (vec3(0.50,0.515,0.53) + 0.62 * sky(reflect(-V, normalize(N + 0.55 * B)))) * uDim, dusk = (vec3(0.085,0.088,0.092) + 0.34 * sky(reflect(-V, normalize(N - 0.35 * B)))) * uDim;
  o *= 1.0 - 0.55 * smoothstep(0.016, 0.0, under - p.y) * (1.0 - tip);
  o = mix(o, dusk, cov(under - p.y, px) * smoothstep(1.030, 0.960, p.x)); o = mix(o, hi, cov(lip - p.y, px) * (1.0 - cov(1.128 - p.x, px))); o = mix(o, vec3(0.05), line(abs(p.y - lip), 0.0010, px) * (1.0 - tip) * 0.6);
  o = mix(o, vec3(0.026,0.028,0.032), 0.90 * line(abs(d), 0.0026, px));                // a slim dark seal round it
  o += sky(R) * (0.030 + 0.42 * f) * uDim;                                              // smooth glass over all of it
  return mix(c, o, in_);
}
#endif
#if defined(SUV) && !defined(NOLAMPS)
// The SUV's. HL_*, TL_*: their lines, from suv.py. The lamps are boxes with things standing at several depths behind the glass
float shut(float d, float s) { return s * sqrt(d); }
vec3 headSuv(vec3 c, vec2 p, vec3 N, vec3 V, float turn, float px) {
  float d = 9.0, s = 1.0; HL_EDGE(p, d, s); d = shut(d, s); float in_ = cov(d - 0.0045, px); if (in_ < 0.004) return c;
  vec3 T, B; across(N, 1.0, T, B); vec2 v = sink(N, V, T, B), a = p - 0.006 * v, m = p - 0.014 * v, h = p - 0.030 * v; float f = pow(1.0 - max(0.0, dot(N, V)), 4.0), e, t;
  float wall = smoothstep(0.0, 0.022, -d);
  // the back of the box: dark grey steps
  float step_ = abs(fract((h.y + 0.25 * h.x) / 0.0105) - 0.5) * 2.0; step_ = mix(0.5, step_, clamp(0.0105 / px * 0.35 - 0.3, 0.0, 1.0));
  vec3 o = (vec3(0.040,0.044,0.052) + 0.055 * step_ + 0.07 * sky(reflect(-V, normalize(N + B * (1.1 * step_ - 0.3))))) * (0.45 + 0.55 * wall) * mix(uDim, 1.0, uLight);
  o += vec3(0.16,0.17,0.19) * uLight * wall * 0.5;
  // silver bowl of the indicator, cut in facets, and the one under the sweep
  vec2 q = vec2(h.x + 0.35 * h.y, h.y) / vec2(0.021, 0.015); vec2 cell = fract(q) * 2.0 - 1.0; vec3 fac = cut(cell, N, V, T, B, 0.75, 0.05 + px / 0.01); float gem = exp(-dot(cell, cell) * 1.4);
  vec3 bowl = vec3(0.13,0.115,0.10) + 0.62 * fac; bowl = mix(bowl, bowl * vec3(1.15,0.62,0.20) + vec3(0.11,0.045,0.0), 0.55) * uDim; bowl = mix(bowl, vec3(1.45,0.68,0.09) * (0.66 + 0.55 * gem), turn);
  e = 9.0; t = 1.0; HL_BOWL(h, e, t); e = shut(e, t); o = mix(o, bowl * (0.55 + 0.45 * smoothstep(0.0, 0.010, -e)), cov(e, px));
  e = 9.0; t = 1.0; HL_FOOT(m, e, t); e = shut(e, t); vec3 foot = mix((vec3(0.15,0.155,0.165) + 0.55 * fac) * uDim, vec3(1.40,0.66,0.09) * (0.55 + 0.5 * gem), turn * 0.85); o = mix(o, foot, cov(e, px));
  // projector: a bright collar, a dark throat and a glass ball
  vec2 w = (h - HL_EYE) / 0.0330; float l = length(w), ring = smoothstep(1.34, 1.30, l); vec3 rn = normalize(N + (w.x * T + w.y * B) * (l > 1.16 ? 0.9 : -1.2));
  o = mix(o, (vec3(0.10,0.105,0.115) + 0.75 * sky(reflect(-V, rn))) * mix(uDim, 1.0, uLight * 0.6), ring); o = mix(o, vec3(0.010,0.011,0.014), smoothstep(1.10, 1.04, l));
  vec3 ball = normalize(N + 1.05 * (w.x * T + w.y * B)); float rim = smoothstep(0.55, 1.0, l);
  vec3 eye = vec3(0.030,0.036,0.048) + sky(reflect(-V, ball)) * (0.30 + 0.45 * rim) + vec3(0.10,0.13,0.19) * smoothstep(-0.9, 0.9, -w.y) * (1.0 - rim); eye *= mix(1.0, 0.72, smoothstep(0.05, 0.0, abs(w.y + 0.12)) * step(abs(w.x), 0.8)); eye *= uDim;
  eye = mix(eye, mix(vec3(1.10,1.12,1.18), vec3(1.5), smoothstep(0.9, 0.1, l)), uLight); o = mix(o, eye, smoothstep(1.0, 1.0 - px / 0.033 - 0.02, l));
  o += vec3(0.35,0.37,0.42) * uLight * exp(-max(0.0, l - 1.0) * 2.2) * 0.5;
  // light bars: thick frosted pieces in front of all that. They throw a shadow and have a rounded edge
  e = 9.0; t = 1.0; HL_HOOK(m, e, t); e = shut(e, t); float e2 = 9.0, t2 = 1.0; HL_SWEEP(m, e2, t2); e2 = shut(e2, t2); e = min(e, e2);
  float under = 9.0, t3 = 1.0; HL_HOOK(h, under, t3); under = shut(under, t3); o *= 1.0 - 0.55 * smoothstep(0.010, -0.004, under) * (1.0 - uLight);
  float roll = clamp(-e / 0.0065, 0.0, 1.0), tt = sqrt(1.0 - (1.0 - roll) * (1.0 - roll));
  vec3 bar = (vec3(0.50,0.52,0.555) * (0.42 + 0.58 * tt) + 0.30 * sky(reflect(-V, normalize(N + B * (0.9 * (1.0 - tt)))))) * uDim; bar = mix(bar, vec3(1.42,1.44,1.48) * (0.80 + 0.20 * tt), uLight);
  o += vec3(0.42,0.44,0.48) * uLight * exp(-max(0.0, e) / 0.010); o = mix(o, bar, cov(e, px)); o *= 1.0 - 0.45 * line(abs(e), 0.0009, px) * (1.0 - uLight);
  // bright strip along the top, amber at the corner
  float st = HL_STRIP(a), sl = line(st, 0.0042, px); o = mix(o, (vec3(0.20) + 0.95 * sky(reflect(-V, normalize(N + B * 0.55)))) * mix(uDim, 1.0, uLight), sl);
  e = 9.0; t = 1.0; HL_MARK(a, e, t); e = shut(e, t); float ar = abs(fract(a.y / 0.009) - 0.5) * 2.0; o = mix(o, mix(vec3(0.66,0.24,0.030) * (0.65 + 0.45 * ar) * uDim, vec3(1.50,0.70,0.10), turn), cov(e, px));
  // the glass: a dark seal, a lit rim, and the room on top
  o = mix(o, vec3(0.012,0.013,0.016), 0.94 * max(line(abs(d), 0.0028, px), cov(-d, px))); o += sky(reflect(-V, normalize(N + B * 0.8))) * 0.35 * line(abs(d + 0.0055), 0.0012, px) * uDim;
  o += sky(reflect(-V, N)) * (0.055 + 0.55 * f) * uDim; return mix(c, o, in_);
}
vec3 tailSuv(vec3 c, vec2 p, vec3 N, vec3 V, float turn, float px) {
  float d = 9.0, s = 1.0, d2 = 9.0, s2 = 1.0; TL_OUT(p, d, s); d = shut(d, s); TL_IN(p, d2, s2); d2 = shut(d2, s2); bool gate = d2 < d; if (gate) d = d2; float in_ = cov(d - 0.0055, px); if (in_ < 0.004) return c;
  vec3 T, B; across(N, -1.0, T, B); vec2 v = sink(N, V, T, B), m = p - 0.009 * v, h = p - 0.024 * v; float f = pow(1.0 - max(0.0, dot(N, V)), 4.0), on = max(uLight * 0.80, uBrake), e, t; float wall = smoothstep(0.0, 0.020, -d);
  float rib = abs(fract(h.x / 0.0085) - 0.5) * 2.0; rib = mix(0.5, rib, clamp(0.0085 / px * 0.35 - 0.3, 0.0, 1.0));
  vec3 o; float g1;
  if (gate) {                                                                   // smoked glass with two long tubes
    o = vec3(0.020,0.012,0.016) + vec3(0.075,0.006,0.010) * (0.4 + 0.6 * rib) * wall + 0.05 * sky(reflect(-V, normalize(N + T * (rib - 0.5)))); g1 = min(TL_UP(m), TL_DOWN(m));
  } else {                                                                      // red glass round a dark middle, with a C of light
    o = vec3(0.27,0.010,0.018) * (0.55 + 0.55 * wall) * (0.80 + 0.35 * rib) + vec3(0.10,0.004,0.006) * sky(reflect(-V, normalize(N + B * 0.5))); g1 = TL_RING(m);
    e = 9.0; t = 1.0; TL_HEART(h, e, t); e = shut(e, t); o = mix(o, vec3(0.050,0.006,0.010) + vec3(0.10,0.008,0.012) * rib * smoothstep(0.0, 0.02, -e), cov(e, 0.006));
  }
  o *= mix(uDim, 1.0, on); o *= 1.0 - 0.55 * smoothstep(0.016, 0.006, g1) * (1.0 - on);
  float w = gate ? 0.0082 : 0.0074, tt = sqrt(max(0.0, 1.0 - pow(min(1.0, g1 / w), 2.0))), l1 = line(g1, w, px);
  o += vec3(0.34,0.008,0.014) * on * (0.30 + exp(-max(0.0, g1 - w) / 0.011));
  vec3 tube = (vec3(0.56,0.030,0.040) * (0.40 + 0.70 * tt) + 0.16 * sky(reflect(-V, normalize(N + B * (0.8 * (1.0 - tt)))))) * uDim; o = mix(o, mix(tube, vec3(1.20,0.14,0.12) + vec3(0.18,0.20,0.16) * tt * tt * (0.6 + uBrake), min(1.0, on * 1.15)), l1);
  if (!gate) {                                                                  // clear glass at the foot: indicator and reverse
    e = 9.0; t = 1.0; TL_CLEAR(p, e, t); e = shut(e, t); vec2 cell = fract(h / vec2(0.016, 0.014)) * 2.0 - 1.0; vec3 fac = cut(cell, N, V, T, B, 0.7, 0.05 + px / 0.009);
    vec3 cl = (vec3(0.14,0.145,0.155) + 0.62 * fac) * (0.55 + 0.45 * smoothstep(0.0, 0.012, -e)); cl = mix(cl * uDim, vec3(1.45,0.66,0.08) * (0.70 + 0.45 * exp(-dot(cell, cell))), turn); o = mix(o, cl, cov(e, px)); o *= 1.0 - 0.75 * line(abs(e), 0.0016, px);
    float dv = TL_POST(m), pt = sqrt(max(0.0, 1.0 - pow(min(1.0, dv / 0.0062), 2.0))); o = mix(o, (vec3(0.46,0.38,0.40) * (0.45 + 0.6 * pt) + 0.25 * sky(reflect(-V, N))) * mix(uDim, 1.0, on) + vec3(0.55,0.10,0.10) * on, line(dv, 0.0062, px));
  }
  o = mix(o, vec3(0.008,0.006,0.008), 0.94 * max(line(abs(d), 0.0028, px), cov(-d, px))); o += sky(reflect(-V, normalize(N + B * 0.8))) * 0.30 * line(abs(d + 0.0060), 0.0012, px) * uDim;
  o += sky(reflect(-V, N)) * (0.045 + 0.50 * f) * uDim; return mix(c, o, in_);
}
#endif
#ifdef PLAIN
uniform vec4 uDrawn;                                                          // which drawing this piece takes: side, top, ahead, back
#endif
void main() {
#if !defined(PLAIN) && !defined(CUT)
  if (uKind > 7.5) { float d = length(vP.yz); vec3 g = uGlow * (0.55 * exp(-d * d * 14.0) + 0.45 * pow(max(0.0, 1.0 - d), 2.5)); gl_FragColor = vec4(g, 0.75 * max(g.r, g.b)) * uAlpha; return; }       // glow of a lamp
  if (uKind > 6.5) {                                                            // pools of light: white ahead, red behind
    float y = abs(vW.y), f0 = vW.x - POOL.x, r0 = POOL.y - vW.x; vec3 a = vec3(0.0);
    if (f0 > 0.0) { float e0 = (y - 0.70 - 0.05 * f0) / (0.34 + 0.24 * f0); a = vec3(1.0,0.97,0.90) * exp(-e0 * e0) * smoothstep(0.0, 0.9, f0) * exp(-f0 * 0.75) * 0.50 * uLight; }
    else if (r0 > 0.0) { float e1 = (y - 0.62) / 0.60; a = vec3(1.0,0.06,0.07) * exp(-e1 * e1) * smoothstep(0.0, 0.8, r0) * exp(-r0 * 1.7) * 0.60 * max(uLight * 0.8, uBrake); }
    a *= mix(0.35, 1.0, uNight); gl_FragColor = vec4(a, 0.9 * max(a.r, a.b)) * uAlpha; return;
  }
  if (uKind > 5.5) { vec2 q = vP.xy / vec2(2.95, 1.42); float d = dot(q, q); gl_FragColor = vec4(uGlow * 0.0, 1.0) * (SHADOW * pow(max(0.0, 1.0 - d), 1.4)) * uAlpha; return; }
#endif
  vec3 N = normalize(vN), V = normalize(uEye - vW); bool back = gl_FrontFacing != (uFlip > 0.0); if (back) N = -N;
  vec3 lampAt = vec3(0.0); float lampPx = 0.004, ay = abs(vP.y), plastic = 0.0; vec4 paint = vec4(0.0), trim = vec4(0.0); float top = 0.0; vec3 relief = vec3(0.5, 0.5, 1.0), flat_ = N;
#ifndef REST
  if (uKind < 2.5) {
#ifdef PLAIN
    vec4 k = uDrawn; top = k.y;
#else
    top = step(0.70, vS);
#ifdef LAYERS
    { float a = atan(ay, max(0.05, vP.x-1.3)) * 1.15; if (vP.x > 1.72 && a < 1.25) top = step(BROW_Z(a) + 0.0035, vP.z); }      // a clean edge where the drawing from above meets the one from the front
#endif
#ifdef SUV
    float over = clamp((vS - 0.70) / max(0.00001, footprint(vec2(vS, 0.0))) + 0.5, 0.0, 1.0);      // a clean edge where the drawing from above meets the one from the front
#endif
    float fr = mix(step(SPLIT.x, vP.x), step(SPLIT.y, vP.x), top), re = mix(step(vP.x, SPLIT.z), step(vP.x, SPLIT.w), top);
    vec4 k = vec4((1.0-top)*(1.0-fr)*(1.0-re), top*(1.0-fr)*(1.0-re), fr, re);
#endif
    vec2 a = vec2((vP.x+2.56)*400.0, 620.0-vP.z*HIGH.x), b = vec2((vP.x+2.56)*400.0, 650.0+ay*400.0);
    vec2 c = vec2(10.0+atan(ay, max(0.05, vP.x-1.3))*700.0, 1700.0-vP.z*HIGH.y), d = vec2(1034.0+atan(ay, max(0.05, -1.3-vP.x))*700.0, 1700.0-vP.z*HIGH.z);
    paint = pick(a, b, c, d, k, uPaint); trim = pick(a, b, c, d, k, uTrim);
    float r = min(length(vP.xz - WHEEL_F), length(vP.xz - WHEEL_R));
#ifndef PLAIN
    if (ay > 0.55 && r < ARCH.x && vP.z < ARCH.y) discard;
#endif
#ifdef LAYERS
    { bool ahead = vP.x > 0.0; vec2 l = vec2((ahead ? c.x - 10.0 : d.x - 1034.0) / 700.0 * 1.15, vP.z); lampPx = footprint(l);                       // measured everywhere: a slope needs its neighbours too
      lampAt = vec3(l, ahead ? (vP.x > SPLIT.x ? HEAD_BOX(l.x, l.y) : 0.0) : (vP.x < SPLIT.z ? TAIL_BOX(l.x, l.y) : 0.0)); if (!ahead) lampAt.x = -l.x; }
#endif
#ifdef SUV
    lampAt.xy = vec2(vP.x > 0.0 ? HL_AT : TL_AT, vP.z); lampPx = footprint(lampAt.xy); lampAt.z = (k.z + k.w) * (vP.x > 0.0 ? HL_BOX(lampAt.x, lampAt.y) : TL_BOX(lampAt.x, lampAt.y));
    relief = texture2D(uRelief, (a*k.x + b*k.y + c*k.z + d*k.w) / vec2(2048.0, 1740.0)).rgb; vec2 steep = (relief.rg - 0.502) * 3.2; float sd = vP.y > 0.0 ? 1.0 : -1.0; steep *= clamp(1.75 - max(footprint(vP.xz), footprint(vP.xy)) / 0.0032, 0.22, 1.0);      // seen from afar, one bright dot here and there is all that is left of it
    vec3 U = k.x + k.y > 0.5 ? vec3(1.0, 0.0, 0.0) : vP.x > 0.0 ? vec3(-ay, (vP.x - 1.3) * sd, 0.0) : vec3(ay, (-1.3 - vP.x) * sd, 0.0), W = k.y > 0.5 ? vec3(0.0, sd, 0.0) : vec3(0.0, 0.0, -1.0);
    U = mat3(uModel[0].xyz, uModel[1].xyz, uModel[2].xyz) * U; W = mat3(uModel[0].xyz, uModel[1].xyz, uModel[2].xyz) * W; flat_ = N;
    if (!back && uKind < 1.5 && lampAt.z < 0.5) N = normalize(N - steep.x * normalize(U - N * dot(U, N)) - steep.y * normalize(W - N * dot(W, N)));
#endif
#ifdef SUV
    plastic = max(smoothstep(0.515, 0.500, r), smoothstep(0.50, 0.46, vP.z) * (1.0 - k.z * smoothstep(0.350, 0.362, vP.z) * step(ay, 0.74)));       // bare black plastic: sills, arches, lower bumpers
#endif
#ifndef PLAIN
    float side = k.x, id = 0.0;                                                  // which moving panel this point belongs to
    if (side > 0.5) id = trim.g > 0.5 ? (vP.y > 0.0 ? 1.0 : 2.0) : trim.b > 0.5 ? (vP.y > 0.0 ? 3.0 : 4.0) : 0.0;
    else if (k.y > 0.5 && trim.g > 0.5) id = 5.0; else if (k.y + k.w > 0.5 && trim.b > 0.5) id = 6.0;
    if (uKind > 0.5) { if (abs(id - uPart) > 0.1) discard; }
    else {
      float o = id < 0.5 ? 0.0 : id < 1.5 ? uDoors.x : id < 2.5 ? uDoors.y : id < 3.5 ? uDoors.z : id < 4.5 ? uDoors.w : id < 5.5 ? uLids.x : uLids.y;
      if (o > 0.002) discard;
    }
#endif
  }
#endif
  vec3 R = reflect(-V, N); float f = pow(1.0 - max(0.0, dot(N, V)), 4.0), up = N.z * 0.5 + 0.5;
  vec3 L = normalize(vec3(0.35, 0.25, 0.9)); float dif = max(0.0, dot(N, L)); vec3 c; float al = 1.0;
#ifdef WORLD
  vec3 wl = mix(vec3(1.0), worldly(N), uWorld);                                 // the light of the place
#endif
  if (uKind < 0.5 && back) c = vec3(0.012,0.013,0.016);
  else if (uKind > 1.5 && uKind < 2.5) { c = mix(vec3(0.10,0.11,0.13), vec3(0.19,0.20,0.23), up); if (paint.r > 0.5) c = vec3(0.10,0.12,0.15);
    if (uPart > 4.5) {                                                           // under the hood lid and the trunk lid: pressed ribs
      vec2 q = uPart < 5.5 ? HOOD_Q : TRUNK_Q; float ed = max(abs(q.x), q.y);
      float rib = min(min(abs(ed - 0.86) * 0.5, abs(q.y - 0.30 - 0.32 * q.x) * 0.5), 1.0); c *= mix(1.45, 0.72, smoothstep(0.03, 0.07, rib)); } }
#if !defined(PLAIN) && !defined(CUT)
  else if (uKind > 2.5 && uKind < 3.5) {
    float r = length(vP.xz); vec3 sk = sky(R);
    if (vS < 0.15) { c = vec3(0.030) + 0.045 * dif + 0.05 * f; c *= 1.0 - 0.45 * smoothstep(0.0035, 0.0, abs(r - 0.306)) ; if (abs(vP.y) < 0.095) c *= 0.75 + 0.25 * step(0.25, fract(vP.y * 26.0));
#ifdef SUV
      c = c * 1.25 + vec3(0.016,0.017,0.019) + vec3(0.05) * smoothstep(0.016, 0.0, abs(r - 0.335)) * f;
#endif
    }
    else if (vS < 0.40) c = vec3(0.016,0.017,0.019) + 0.03 * sk;                                      // deep and dark
    else if (vS < 0.55) c = vec3(0.40,0.415,0.435) * (0.35 + 0.65 * dif) + sk * 0.62;                  // machined face
#ifdef SUV
    if (vS > 0.45 && vS < 0.55 && abs(r - 0.25) < 0.0295) c = vec3(0.060,0.063,0.070) + sk * 0.22;                 // two colours: bright spokes in a black rim
#endif
    if (vS < 0.55) {} else if (vS < 0.70) c = vec3(0.060,0.063,0.070) + sk * 0.10;                                      // painted flank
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
  }
#endif
  else {
    float ao = mix(0.42, 1.0, smoothstep(0.14, 0.66, vP.z));
#if !defined(PLAIN) && !defined(CUT)
    if (uKind > 4.5) {                                                           // mirrors: painted cap, black below, a light strip and the glass
      float my = ay - MIRROR.x, mz = vP.z - MIRROR.y, cut = 0.985 + 0.02 * (my - 0.90), tn = vP.y > 0.0 ? uTurn.x : uTurn.y; vec3 bl = vec3(0.022,0.024,0.028) + sky(R) * (0.06 + 0.40 * f), mb;
      if (N.x < -0.80 && my > 0.925) { gl_FragColor = vec4(stage(mix(vec3(0.10,0.13,0.17), vec3(0.46,0.53,0.62), smoothstep(0.95, 1.07, mz)) + 0.20 * sky(R), N, V), 1.0) * uAlpha; return; }
      if (mz < cut) { gl_FragColor = vec4(stage(bl, N, V), 1.0) * uAlpha; return; }
      if (mz < cut + 0.0075 && my > 0.95) { gl_FragColor = vec4(mix(vec3(0.20,0.18,0.16) * uDim, vec3(1.40,0.66,0.09), tn), 1.0) * uAlpha; return; } }     // mirrors: black below
#endif
    float face = max(0.0, dot(N, V)), flop = pow(face, 2.2);                     // metallic: bright where it faces you, deep at the edges
    float fl = fract(sin(dot(floor(vP * 260.0), vec3(12.99, 78.23, 37.72))) * 43758.55);
    vec3 pearl = mix(uCol * vec3(0.86,0.90,1.02), uCol, flop) * (0.30 + 0.62 * flop) + uCol * (0.34 * dif + 0.26 * up * up);
#ifdef WORLD
    pearl *= wl;
#endif
    c = (pearl + uCol * 0.10 * (fl - 0.5) * flop) * ao + sky(R) * (0.17 + 0.70 * f) * mix(0.5, 1.0, ao);
#ifdef WORLD
    c += uWorld * (0.17 * sky(R) * mix(0.5, 1.0, ao) - 0.08 * uCol * (fl - 0.5) * flop * ao);      // outdoors: more mirror, finer flakes
#endif
    vec3 room = sky(R);                                                          // what the surface mirrors
#ifdef SUV
    float hole = uKind < 1.5 ? mix(0.30, 1.0, smoothstep(0.15, 0.95, vO)) * relief.b : 1.0;       // less light in the hollows
    if (uKind < 1.5) { c = (pearl * 0.80 + uCol * 0.10 * (fl - 0.5) * flop) * ao * hole + (room * 0.24 + room * room * 0.10 + 0.72 * f * room) * mix(0.5, 1.0, ao) * mix(0.35, 1.0, hole); }      // clear coat
#endif
#ifndef REST
    if (uKind < 1.5) {
      vec3 g = mix(vec3(0.020,0.024,0.031), vec3(0.060,0.070,0.085), smoothstep(GLASS.x, GLASS.y, vP.z)) + room * (0.13 + 0.70 * f); c = mix(c, g, paint.r);
      c = mix(c, vec3(0.022,0.025,0.030) + room * 0.05, paint.g * (1.0 - paint.r * 0.6));
#ifdef SUV
      vec3 satin = LIT vec3(0.088,0.093,0.102) * (0.55 + 0.75 * up + 0.35 * dif) + room * (0.085 + 0.30 * f) + vec3(0.10,0.11,0.12) * pow(1.0 - face, 3.0); c = mix(c, satin, paint.g * plastic); c *= mix(1.0, hole, max(paint.g, paint.r));
      if (top > 0.5 && vP.z > 1.45) c = mix(c, mix(vec3(0.045,0.068,0.092), vec3(0.16,0.21,0.26), smoothstep(-0.45, 0.25, vP.x + 0.55 + 0.35 * ay)) + room * (0.10 + 0.6 * f), paint.r * step(vP.x, 0.08));       // the glass of the sunroof
#endif
      c = mix(c, vec3(0.30,0.31,0.33) + room * 0.75, trim.r);
#ifdef PLATE
      if (vP.x < SPLIT.z) c = mix(c, vec3(0.47,0.48,0.50) * (0.62 + 0.38 * dif + 0.25 * up) + 0.08 * sky(R), cov(max(ay - PLATE.x, abs(vP.z - PLATE.y) - PLATE.z), lampPx));      // number plate: matt, no text
#endif
      c = stage(c, N, V);
#ifdef SUV
      if (vP.x < 0.0)
#endif
      if (vP.x > 0.0) c = mix(c, mix(mix(vec3(0.46,0.49,0.54) * uDim, vec3(1.30), uLight), mix(vec3(0.50,0.22,0.04) * uDim, vec3(1.35,0.62,0.08), vP.y > 0.0 ? uTurn.x : uTurn.y), trim.r), paint.b); else c = mix(c, mix(vec3(0.42,0.035,0.045) * uDim, vec3(1.0,0.10,0.12), max(uLight * 0.75, uBrake) * REFLECT), paint.b);
#if defined(SUV) && !defined(NOLAMPS)
      if (paint.b > 0.01 && vP.x > 1.5) {                                        // the fog lamp: a clear glass over a cut mirror, with a bulb cap in the middle
        vec2 q = vec2((ay - FOG.x) / 0.74, vP.z - FOG.y) / FOG.z; float l = length(q); vec3 T, B; across(N, 1.0, T, B); vec2 cell = fract(q * vec2(2.2, 2.8) + 0.5) * 2.0 - 1.0;
        vec3 m = vec3(0.10,0.105,0.115) + 0.55 * cut(cell, N, V, T, B, 0.9, 0.12) + 0.35 * sky(reflect(-V, normalize(N - 0.9 * (q.x * T + q.y * B)))) * smoothstep(0.25, 0.9, l);
        m = mix(m, vec3(0.16,0.165,0.18) + 0.5 * sky(reflect(-V, normalize(N + 1.6 * (q.x * T + q.y * B)))), smoothstep(0.34, 0.28, l)) * mix(1.0, 0.45, smoothstep(0.86, 1.0, l)) + room * 0.10;
        c = mix(c, mix(m * uDim, vec3(1.35,1.34,1.28) * (0.80 + 0.25 * exp(-l * l * 2.0)), uLight), paint.b); }
#endif
#if defined(LAYERS) && !defined(NOLAMPS)
      if (lampAt.z > 0.5) c = lampAt.x > 0.0 ? headLamp(c, lampAt.xy, N, V, vP.y > 0.0 ? uTurn.x : uTurn.y, lampPx) : tailLamp(c, vec2(-lampAt.x, lampAt.y), N, V, vP.y > 0.0 ? uTurn.x : uTurn.y, lampPx);
#endif
#if defined(SUV) && !defined(NOLAMPS)
      if (lampAt.z > 0.5) c = vP.x > 0.0 ? headSuv(c, lampAt.xy, flat_, V, vP.y > 0.0 ? uTurn.x : uTurn.y, lampPx) : tailSuv(c, lampAt.xy, flat_, V, vP.y > 0.0 ? uTurn.x : uTurn.y, lampPx);
#endif
      if (TAIL_TURN) c = mix(c, vec3(1.30,0.58,0.07), smoothstep(0.15, 0.40, trim.r) * (vP.y > 0.0 ? uTurn.x : uTurn.y));
    }
#endif
  }
  c = pow(max(c, 0.0), vec3(0.92));
#ifdef WORLD
  if (uKind > 1.5 && uKind < 4.5) c *= mix(vec3(1.0), wl, 0.85);
#endif
  if (uKind > 3.5 && uKind < 4.5) c *= uDim; else if (uKind > 1.5) c = stage(c, N, V);       // the inside stays dark
  gl_FragColor = vec4(c, 1.0) * al * uAlpha;
}
