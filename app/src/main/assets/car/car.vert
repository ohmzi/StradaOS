attribute vec3 aPos; attribute float aSec; attribute vec4 aNor;                       // the 4th: how open to the light
uniform mat4 uVP, uModel; uniform float uShrink, uFlip;
varying vec3 vP, vN, vW; varying float vS, vO;
void main() {
  vec3 p = aPos * vec3(3.2767, 3.2767 * uFlip, 3.2767); vO = aNor.w; vec3 n = aNor.xyz * vec3(1.0, uFlip, 1.0);
  vP = p; p -= n * uShrink;
  vS = aSec * 3.2767; vN = mat3(uModel[0].xyz, uModel[1].xyz, uModel[2].xyz) * n;
  vec4 w = uModel * vec4(p, 1.0); vW = w.xyz; gl_Position = uVP * w;
  gl_Position.z = min(gl_Position.z, 0.9999 * gl_Position.w);                          // the light on the road runs on past the far end of the view: do not cut it off in a straight line
  if (uShrink > 0.0 && vS < 0.395) gl_Position = vec4(2.0, 2.0, 2.0, 1.0);            // a handle has no inner side: marked 0.39, it is left out of a door's lining
}
