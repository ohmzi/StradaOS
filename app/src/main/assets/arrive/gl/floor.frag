float cov(float d, float px) { return clamp(0.5 - d / px, 0.0, 1.0); }
float line(float d, float w, float px) { return cov(d - max(w, px * 0.5), px) * min(1.0, 2.0 * w / px); }
float within(float v, float a, float b, float px) { return cov(a - v, px) * cov(v - b, px); }
void main() {
  vec2 p = vW.xy; float a = gone(p); if (a < 0.004) discard;
  vec3 V = uEye - vW; float far = length(V); V /= far; vec2 px = max(vec2(0.002), fwidth(p));
  vec3 t = texture2D(uTile, p / 4.0).rgb, t2 = texture2D(uTile, p.yx / 11.3 + 0.37).rgb, w = texture2D(uWide, p / 32.0).rgb; float w2 = texture2D(uWide, p.yx / 7.1 + 0.21).g;
  float pool = smoothstep(0.545, 0.64, w.r + 0.10 * (t2.r - 0.5)), damp = smoothstep(0.38, 0.58, w.r);
  // what it is made of
  float grey = 0.050 + 0.050 * (t.r - 0.5) + 0.030 * (t2.r - 0.5); grey *= 0.72 + 0.62 * w.g; grey *= 1.0 - 0.62 * w.b;
  float lane = line(abs(fract((p.x - 1.375) / 2.75 + 0.5) - 0.5) * 2.75, 0.052, px.x) * max(within(p.y, -2.75, 8.15, px.y), within(p.y, 15.0, 25.8, px.y));
  lane = max(lane, max(line(abs(p.y - 2.70), 0.052, px.y), line(abs(p.y - 20.4), 0.052, px.y)));
  lane *= smoothstep(0.20, 0.52, w2 + 0.45 * (t.r - 0.5) + 0.16) * (1.0 - 0.8 * w.b); vec3 base = mix(vec3(grey) * vec3(0.96, 0.98, 1.05), vec3(0.44, 0.43, 0.39), lane * 0.86);
  base *= 1.0 - 0.42 * damp;
  // its light
  vec2 q = local(p), h = abs(q) - vec2(2.05, 0.62); float d = length(max(h, 0.0)) + min(0.0, max(h.x, h.y)); float under = mix(0.05, 1.0, smoothstep(-0.10, 0.62, d)) * mix(0.62, 1.0, smoothstep(0.3, 2.2, d));
  float flat_ = 1.0 - clamp(far / 60.0, 0.0, 0.7); vec3 N = normalize(vec3((t.gb - 0.5) * mix(0.55, 0.018, pool) * flat_ + (t2.gb - 0.5) * 0.16 * (1.0 - pool) * flat_, 1.0));
  vec3 E = lamps(p) * under + beams(vW, N, 0.0); vec3 c = base * E;
  // the water on it
  float f = pow(1.0 - clamp(dot(N, V), 0.0, 1.0), 5.0); f = (0.03 + 0.97 * f) * mix(0.10, 1.0, max(pool, 0.55 * damp));
  vec3 R = reflect(-V, N); R.z = abs(R.z); vec3 s = vec3(0.022, 0.034, 0.060) + vec3(0.07, 0.045, 0.035) * exp(-R.z * 9.0);
  if (R.y > 0.02) { float k = (34.0 - p.y) / R.y; vec2 at = vec2(p.x + R.x * k, R.z * k); vec2 uv = vec2((at.x + 46.0) / 102.0, 1.0 - at.y / 9.0);
    if (uv.y > 0.0 && uv.x > 0.0 && uv.x < 1.0) { vec3 m = texture2D(uShops, uv, mix(3.6, 0.6, pool)).rgb; s = mix(s, m * m * 1.25, smoothstep(0.0, 0.30, uv.y)); } }
  float tight = mix(70.0, 900.0, pool);
  for (int i = 0; i < 5; i++) { vec2 l = i == 0 ? vec2(-11.0, 2.7) : i == 1 ? vec2(19.0, 2.7) : i == 2 ? vec2(-26.0, 20.4) : i == 3 ? vec2(4.0, 20.4) : vec2(34.0, 20.4);
    vec3 L = normalize(vec3(l, 8.1) - vW), H = normalize(L + V); s += vec3(1.0, 0.72, 0.42) * pow(max(0.0, dot(N, H)), tight) * mix(1.6, 14.0, pool); }
  s *= mix(0.25, 1.0, under);
  vec2 uv = gl_FragCoord.xy / uScreen + N.xy * vec2(0.05, 0.16) * mix(1.0, 0.35, pool); vec4 m = vec4(0.0);
  m += texture2D(uMirror, uv) * 0.4; m += texture2D(uMirror, uv + vec2(0.0, -0.008) * mix(1.6, 0.2, pool)) * 0.3; m += texture2D(uMirror, uv + vec2(0.0, 0.010) * mix(1.6, 0.2, pool)) * 0.3;
  s = s * (1.0 - m.a) + m.rgb * m.rgb * 1.5;
  c = c * (1.0 - f) + s * f;
  c = mix(c, vec3(0.055, 0.042, 0.042), 0.55 * smoothstep(14.0, 62.0, far));
  gl_FragColor = vec4(show(c), 1.0) * a;
}
