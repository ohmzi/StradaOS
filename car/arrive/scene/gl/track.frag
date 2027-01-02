varying vec3 vK; varying vec3 vT;
void main() {                                                                   // the print of the tyres: pressed down, with blocks
  float x = vK.y, b = step(0.30, fract(vT.x * 4.0 / 0.085 + abs(x) * 1.1)) * step(0.14, abs(abs(x) - 0.42)), edge = smoothstep(1.0, 0.80, abs(x)); float a = vK.z * smoothstep(0.0, 0.05, uTime - vK.x) * edge * (0.25 + 0.30 * b) * (1.0 - smoothstep(18.0, 40.0, length(uEye - vW)));
  gl_FragColor = vec4(0.0, 0.0, 0.0, a * gone(vW.xy));
}
