attribute vec3 aPos; uniform mat4 uVP; uniform float uFlip; void main() { gl_Position = uVP * vec4(aPos * vec3(3.2767, 3.2767 * uFlip, 3.2767), 1.0); }
