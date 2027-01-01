precision highp float; varying vec2 vQ; uniform float uDark, uEdge;               // black over all of it at the start, and a little at the edges
void main() { vec2 q = vQ * vec2(0.86, 0.80); gl_FragColor = vec4(0.0, 0.0, 0.0, 1.0 - (1.0 - uDark) * (1.0 - uEdge * smoothstep(0.35, 1.25, length(q)))); }
