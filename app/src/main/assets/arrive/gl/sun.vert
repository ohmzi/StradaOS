attribute vec4 aPos, aNor, aCol; uniform mat4 uVP; varying vec3 vW, vN; varying vec4 vC; varying float vE, vL;
void main() { vW = aPos.xyz * 128.0; vL = aPos.w; vN = aNor.xyz; vC = aCol; vE = aNor.w; gl_Position = uVP * vec4(vW, 1.0); }
