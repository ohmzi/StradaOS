varying vec3 vK;                                                                // when it was made, across it, how strong
void main() {                                                                   // rubber on the ground: there once the tyre has passed
  float n = texture2D(uWide, vW.xy / 3.1).g, x = abs(vK.y), a = vK.z * smoothstep(0.0, 0.05, uTime - vK.x) * smoothstep(1.0, 0.72, x) * (0.72 + 0.28 * smoothstep(0.15, 0.45, x)) * smoothstep(0.10, 0.50, n + 0.25);
  gl_FragColor = vec4(0.0, 0.0, 0.0, a * 0.78 * gone(vW.xy));
}
