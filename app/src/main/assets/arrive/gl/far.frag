precision highp float; varying vec3 vR; uniform sampler2D uFar; uniform vec4 uSpan; uniform float uAlpha;      // uSpan: azimuth of its middle, half its width, its top and its foot, in radians
void main() { vec3 r = normalize(vR); float a = atan(r.x, r.y) - uSpan.x, e = asin(r.z); vec2 uv = vec2(0.5 + 0.5 * a / uSpan.y, (uSpan.z - e) / (uSpan.z - uSpan.w)); uv.y = clamp(uv.y, 0.004, 0.996);
  gl_FragColor = vec4(texture2D(uFar, uv).rgb, 1.0) * uAlpha; }
