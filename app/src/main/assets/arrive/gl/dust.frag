varying vec2 vQ; varying vec4 vK;
void main() {                                                                   // dust in the sun
  float r = length(vQ); if (r > 1.0) discard;
  float an = vK.y * 3.1 + vK.x * vK.y * 1.2, c = cos(an), s = sin(an); vec2 q = vec2(vQ.x * c - vQ.y * s, vQ.x * s + vQ.y * c);
  float n = texture2D(uSoft, q * 0.19 + vK.y * 7.3).r * 0.65 + texture2D(uSoft, q * 0.47 - vK.y * 3.1).r * 0.35;
  float body = smoothstep(1.0, 0.10, r + (0.5 - n) * 1.5), a = body * smoothstep(0.0, 0.08, vK.x) * pow(1.0 - vK.x, 1.4) * 0.50;
  vec3 E = SUNLIGHT * (0.42 + 0.30 * clamp(-vQ.x * 0.7 + vQ.y * 0.7, -1.0, 1.0)) + SKYLIGHT * 0.5; a *= gone(vW.xy); gl_FragColor = vec4(show(vec3(0.62, 0.36, 0.215) * E * (0.80 + 0.45 * n)), 1.0) * a;
}
