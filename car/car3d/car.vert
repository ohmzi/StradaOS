attribute vec3 aPos; attribute float aSec; attribute vec3 aNor;
uniform mat4 uVP, uModel; uniform float uShrink, uFlip;
varying vec3 vP, vN, vW; varying float vS;
void main() {
  vec3 p = aPos * vec3(3.2767, 3.2767 * uFlip, 3.2767); vec3 n = aNor * vec3(1.0, uFlip, 1.0);
  vP = p; p -= n * uShrink;
  vS = aSec * 3.2767; vN = mat3(uModel[0].xyz, uModel[1].xyz, uModel[2].xyz) * n;
  vec4 w = uModel * vec4(p, 1.0); vW = w.xyz; gl_Position = uVP * w;
}
