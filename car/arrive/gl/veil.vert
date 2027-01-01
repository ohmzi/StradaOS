attribute vec4 aPos; varying vec2 vQ; void main() { vQ = aPos.xy; gl_Position = vec4(aPos.xy, 0.0, 1.0); }
