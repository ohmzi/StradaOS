precision highp float;
varying vec3 vW, vN; varying vec4 vC; varying float vE, vL;
uniform sampler2D uTile, uRock, uSoft, uShade, uFar;
uniform vec3 uEye; uniform vec4 uCar, uLamps, uFade; uniform vec2 uScreen; uniform float uTime; uniform mat4 uSunward;
// vL: is the sun on it, vE: how open to the sky
const vec3 SUN = vec3(-0.7011, -0.5609, 0.4407), SUNLIGHT = vec3(2.25, 1.68, 1.10), SKYLIGHT = vec3(0.34, 0.43, 0.60);
vec3 show(vec3 c) { return sqrt(1.0 - exp(-1.35 * max(c, 0.0))); }
vec2 local(vec2 p) { vec2 d = p - uCar.xy; return vec2(d.x * uCar.z + d.y * uCar.w, -d.x * uCar.w + d.y * uCar.z); }
float gone(vec2 p) { if (uFade.z > 50.0) return 1.0; float n = texture2D(uSoft, p / 17.0).r * 0.7 + texture2D(uSoft, p.yx / 6.1).r * 0.3 - 0.5; return 1.0 - smoothstep(uFade.z - uFade.w, uFade.z, length(p - uFade.xy) + n * uFade.w * 1.5); }
// the car's own shadow: its outline as the sun sees it, looked up from the ground
float shadow(vec3 p) { vec4 q = uSunward * vec4(p, 1.0); vec2 u = q.xy * 0.5 + 0.5; if (u.x < 0.01 || u.y < 0.01 || u.x > 0.99 || u.y > 0.99) return 1.0; float e = 0.0035;
  float s = texture2D(uShade, u).a * 0.28 + (texture2D(uShade, u + vec2(e, e)).a + texture2D(uShade, u + vec2(-e, e)).a + texture2D(uShade, u + vec2(e, -e)).a + texture2D(uShade, u + vec2(-e, -e)).a) * 0.18; return 1.0 - s; }
float under(vec3 p) { vec2 q = local(p.xy), h = abs(q) - vec2(1.95, 0.62); float d = length(max(h, 0.0)) + min(0.0, max(h.x, h.y)); return mix(0.10, 1.0, smoothstep(-0.10, 0.75, d)); }
vec3 air(vec3 c, float far) { return mix(c, vec3(0.66, 0.50, 0.39), 0.62 * (1.0 - exp(-far / 190.0))); }
