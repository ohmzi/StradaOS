void main() {                                                                   // stones, plants and cactus
  float a = gone(vW.xy); if (a < 0.004) discard;
  vec3 N = normalize(vN), V = uEye - vW; float far = length(V); V /= far; if (!gl_FrontFacing && vC.a < 0.1) N = -N; if (vC.a < 0.1) N = normalize(N + vec3(0.0, 0.0, 0.5));
  vec2 side = abs(N.x) > abs(N.y) ? vec2(vW.y, vW.z * 1.3) : vec2(vW.x, vW.z * 1.3); vec3 r = mix(texture2D(uRock, vW.xy / 2.6).rgb, texture2D(uRock, side / 2.6).rgb, smoothstep(0.25, 0.6, 1.0 - abs(N.z)));
  vec3 T = normalize(vec3(N.z, 0.0, -N.x) + 1e-4), B = cross(N, T); N = normalize(N + (T * (r.g - 0.5) + B * (r.b - 0.5)) * 1.5 * smoothstep(0.5, 0.9, vC.a) * (1.0 - smoothstep(22.0, 70.0, far)));
  vec3 base = vC.rgb * mix(1.0, 0.52 + 0.95 * r.r, smoothstep(0.5, 0.9, vC.a)), E = SUNLIGHT * max(0.0, dot(N, SUN)) * shadow(vW) + (SKYLIGHT * (0.55 + 0.45 * N.z) + vec3(0.30, 0.15, 0.08) * (1.0 - N.z)) * vE;
  gl_FragColor = vec4(show(air(base * E, far)), 1.0) * a;
}
