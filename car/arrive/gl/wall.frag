void main() {                                                                   // the shops: their picture already holds their light
  vec2 uv = vec2((vW.x + 46.0) / 102.0, 1.0 - vW.z / 9.0); vec3 t = texture2D(uShops, uv).rgb; float roof = smoothstep(0.376, 0.380, uv.y);
  vec3 c = -log(1.0 - min(t * t, 0.985)) / 1.35; c += (beams(vW, vec3(0.0, -1.0, 0.0), 0.0) * 0.10 + vec3(0.005, 0.004, 0.004)) * roof;
  gl_FragColor = vec4(show(c) * mix(smoothstep(0.02, 0.14, uv.y), 1.0, roof), roof) * gone(vW.xy);           // over the roof only the glow of the signs
}
