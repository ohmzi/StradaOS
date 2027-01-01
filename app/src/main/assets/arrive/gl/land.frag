void main() {                                                                   // sand and rock
  float a = gone(vW.xy); if (a < 0.004) discard;
  vec3 N = normalize(vN), V = uEye - vW; float far = length(V); V /= far; float near = 1.0 - smoothstep(22.0, 70.0, far);
  vec3 g = texture2D(uTile, vW.xy / 3.0).rgb, g2 = texture2D(uTile, vW.yx / 8.7 + 0.3).rgb; vec2 side = abs(N.x) > abs(N.y) ? vec2(vW.y, vW.z * 1.3) : vec2(vW.x, vW.z * 1.3);
  float wall = smoothstep(0.30, 0.55, 1.0 - N.z); vec3 r = mix(texture2D(uRock, vW.xy / 4.0).rgb, texture2D(uRock, side / 3.2).rgb, wall);
  float soft = texture2D(uSoft, vW.xy / 9.0).r, rocky = smoothstep(0.30, 0.62, vC.a + 0.55 * (soft - 0.5) + 0.25 * (g.r - 0.5));
  vec3 d = mix(vec3((g.gb - 0.5) * 0.75 + (g2.gb - 0.5) * 0.45, 0.0), vec3((r.gb - 0.5) * 1.7, 0.0), rocky) * near; vec3 T = normalize(vec3(N.z, 0.0, -N.x) + 1e-4), B = cross(N, T); N = normalize(N + T * d.x + B * d.y);
  vec3 base = vC.rgb * mix(0.80 + 0.42 * (g.r - 0.5) + 0.35 * (g2.r - 0.5) + 0.34 * soft, 0.52 + 0.95 * r.r, rocky);
  float sun = vL * shadow(vW), un = under(vW); vec3 E = SUNLIGHT * max(0.0, dot(N, SUN)) * sun + (SKYLIGHT * (0.55 + 0.45 * N.z) + vec3(0.20, 0.10, 0.05) * (1.0 - N.z)) * vE * un;
  vec2 q = local(vW.xy); float behind = -q.x - 2.2; if (behind > 0.0) E += vec3(0.9, 0.04, 0.03) * uLamps.y * exp(-q.y * q.y * 0.9) * exp(-behind * 1.3) * 0.5;
  gl_FragColor = vec4(show(air(base * E, far)), 1.0) * a;
}
