varying vec2 vQ; varying vec4 vK;
void main() {                                                                   // smoke: lit by the lamps over it and by the car's own
  float r = length(vQ); if (r > 1.0) discard;
  float an = vK.y * 3.1 + vK.x * vK.y * 1.2, c = cos(an), s = sin(an); vec2 q = vec2(vQ.x * c - vQ.y * s, vQ.x * s + vQ.y * c);
  float n = texture2D(uSoft, q * 0.19 + vK.y * 7.3).r * 0.65 + texture2D(uSoft, q * 0.47 - vK.y * 3.1).r * 0.35;
  float body = smoothstep(1.0, 0.10, r + (0.5 - n) * 1.5), a = body * smoothstep(0.0, 0.07, vK.x) * pow(1.0 - vK.x, 1.35) * 0.46; a *= smoothstep(-0.02, 0.30, vW.z);
  vec3 E = lamps(vW.xy) * 0.85 * (0.75 + 0.45 * vQ.y) + beams(vW, vec3(0.0, 0.0, 1.0), 1.0) * 0.55; vec3 col = show(E * (0.55 + 0.35 * n));
  a *= gone(vW.xy); gl_FragColor = vec4(col, 1.0) * a;
}
