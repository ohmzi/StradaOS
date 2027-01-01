attribute vec4 aPos, aNor, aCol; uniform mat4 uVP; uniform vec3 uRight, uUp, uToEye; uniform float uTime; uniform vec4 uWind;
varying vec2 vQ; varying vec3 vW; varying vec4 vK;                               // vK: how old it is (0..1), its seed, its size, how high its middle is
void main() {
  float age = uTime - aPos.w * 16.0, life = aCol.w * 4.0, k = age / life, seed = aNor.w; vQ = aCol.xy * 2.0 - 1.0;
  if (k <= 0.0 || k >= 1.0) { gl_Position = vec4(2.0, 2.0, 2.0, 1.0); vW = vec3(0.0); vK = vec4(0.0); return; }
  float d = (1.0 - exp(-2.6 * age)) / 2.6, size = aCol.z * 4.0 * (0.30 + 0.95 * sqrt(k)); vec3 v = aNor.xyz * 6.0;
  vec3 c = aPos.xyz * 128.0 + vec3(v.xy * d, v.z * age * (1.0 - 0.3 * k)) + uWind.xyz * age * age; c.z = max(c.z, size * 0.38);
  vW = c + (uRight * vQ.x + uUp * vQ.y) * size; vK = vec4(k, seed, size, c.z); gl_Position = uVP * vec4(vW - uToEye * size * 0.35, 1.0);
}
