precision highp float;
varying vec3 vW, vN; varying vec4 vC; varying float vE;
uniform sampler2D uTile, uWide, uSoft, uLight, uShops, uMirror, uShade;
uniform vec3 uEye; uniform vec4 uCar, uLamps, uFade; uniform vec2 uScreen; uniform float uTime;
// uCar: where the car is, and the cosine and sine of its heading. uLamps: head, tail, left, right. uFade: middle, how far the scene still reaches, its soft edge
vec3 show(vec3 c) { return sqrt(1.0 - exp(-1.35 * max(c, 0.0))); }
vec2 local(vec2 p) { vec2 d = p - uCar.xy; return vec2(d.x * uCar.z + d.y * uCar.w, -d.x * uCar.w + d.y * uCar.z); }      // metres ahead of the car, and to its left
// what the car's own lamps give a point that faces N
vec3 beams(vec3 p, vec3 N, float soft) {
  vec2 q = local(p.xy); vec2 n = vec2(N.x * uCar.z + N.y * uCar.w, -N.x * uCar.w + N.y * uCar.z); vec3 c = vec3(0.0);
  float s = q.y > 0.0 ? 1.0 : -1.0; vec3 d = vec3(q.x - 2.15, q.y - s * 0.66, p.z - 0.66); float l = length(d); d /= l;
  if (d.x > 0.0) {
    float a = d.y / max(0.05, d.x), cone = exp(-a * a * 6.5) + 0.20 * exp(-a * a * 0.9), cut = smoothstep(0.050, -0.030, d.z) * 0.94 + 0.06;
    float face = clamp(-(d.x * n.x + d.y * n.y + d.z * N.z), 0.0, 1.0);
    c += vec3(1.0, 0.965, 0.90) * uLamps.x * cone * cut * mix(face + 0.16, 0.60, soft) * 64.0 / (7.0 + l * l * 0.55);
  }
  d = vec3(-q.x - 2.30, q.y - s * 0.62, p.z - 0.85); l = length(d); d /= l;
  if (d.x > -0.1) { float face = clamp(-(d.x * -n.x + d.y * n.y + d.z * N.z), 0.0, 1.0); c += vec3(1.0, 0.045, 0.035) * uLamps.y * smoothstep(-0.1, 0.5, d.x) * mix(face, 0.45, soft) * 3.4 / (0.35 + l * l); }
  return c;
}
vec3 lamps(vec2 p) { vec3 t = texture2D(uLight, vec2((p.x + 60.0) / 128.0, (42.0 - p.y) / 72.0)).rgb; return t * t * 2.0; }
float gone(vec2 p) { if (uFade.z > 50.0) return 1.0; float n = texture2D(uSoft, p / 17.0).r * 0.7 + texture2D(uSoft, p.yx / 6.1).r * 0.3 - 0.5; return 1.0 - smoothstep(uFade.z - uFade.w, uFade.z, length(p - uFade.xy) + n * uFade.w * 1.5); }
