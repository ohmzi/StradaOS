attribute vec4 aPos, aNor, aCol; uniform mat4 uVP; uniform float uTime; varying vec3 vW, vN; varying vec4 vC; varying float vE, vL;
void main() {                                                                   // a small stone in the air: born, thrown, spinning, back on the ground
  float age = uTime - aPos.w * 16.0; vec3 v = aNor.xyz * 6.0, p = aCol.xyz * 2.0 - 1.0; if (age < 0.0 || age > 1.6) { gl_Position = vec4(2.0, 2.0, 2.0, 1.0); return; }
  float stop = v.z / 4.9, t = min(age, stop), w = aNor.w * 14.0 * t, c = cos(w), s = sin(w); p = vec3(p.x * c - p.z * s, p.y, p.x * s + p.z * c);
  vW = aPos.xyz * 128.0 + vec3(v.xy * t, v.z * t - 4.9 * t * t) + p * 2.86 * aCol.w * 0.1 * (1.0 - smoothstep(1.2, 1.6, age)); vN = normalize(p); vC = vec4(0.42, 0.18, 0.10, 0.5); vE = 1.0; vL = 1.0; gl_Position = uVP * vec4(vW, 1.0);
}
