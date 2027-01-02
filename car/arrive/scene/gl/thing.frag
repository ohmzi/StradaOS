void main() {                                                                   // posts, kerbs and the cars that were there
  vec3 N = normalize(vN), V = normalize(uEye - vW), base = vC.rgb; float glass = 0.0; if (vE > 0.3 && vE < 0.97) { glass = smoothstep(0.66, 0.74, vE); base = mix(base, vec3(0.010, 0.012, 0.015), glass); } if (dot(N, V) < 0.0 && vE < 0.1) N = -N;
  if (vE > 0.97) { gl_FragColor = vec4(1.0, 0.93, 0.80, 1.0) * gone(vW.xy); return; }
  vec3 E = lamps(vW.xy) * (0.42 + 0.58 * max(0.0, N.z)) * smoothstep(8.6, 7.0, vW.z) + beams(vW, N, 0.0) + vec3(0.02, 0.03, 0.05);
  E += vec3(0.55, 0.42, 0.36) * max(0.0, N.y) * smoothstep(10.0, 33.0, vW.y); if (vE > 0.15 && vE < 0.97) E *= 0.62 * mix(0.28, 1.0, smoothstep(0.10, 0.85, vW.z)); vec3 c = base * E;
  if (vE > 0.3) { vec3 R = reflect(-V, N); float f = 0.05 + 0.95 * pow(1.0 - max(0.0, dot(N, V)), 5.0); vec3 s = mix(vec3(0.010, 0.014, 0.022), vec3(0.06, 0.07, 0.11), smoothstep(-0.1, 0.5, R.z)) + vec3(0.9, 0.62, 0.36) * smoothstep(0.90, 0.99, R.z) + vec3(0.16, 0.10, 0.08) * exp(-abs(R.z) * 9.0); c += s * f * (glass > 0.5 ? 1.5 : 0.9); }
  c = mix(c, vec3(0.055, 0.042, 0.042), 0.55 * smoothstep(14.0, 62.0, length(uEye - vW))); gl_FragColor = vec4(show(c), 1.0) * gone(vW.xy);
}
