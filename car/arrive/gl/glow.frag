precision highp float; varying vec2 vQ; uniform vec3 uGlow; uniform float uKind;
void main() { float d = length(vQ), a = uKind < 0.5 ? 0.55 * exp(-d * d * 16.0) + 0.45 * pow(max(0.0, 1.0 - d), 3.0) : exp(-vQ.y * vQ.y * 60.0 / (0.03 + 0.10 * (1.0 - abs(vQ.x)))) * pow(max(0.0, 1.0 - abs(vQ.x)), 2.2); gl_FragColor = vec4(uGlow * a, 0.0); }
