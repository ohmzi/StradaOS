attribute vec4 aPos, aNor, aCol;                                                // see mesh.py
uniform mat4 uVP;
varying vec3 vW, vN; varying vec4 vC; varying float vE;
void main() { vW = aPos.xyz * 128.0; vN = aNor.xyz; vC = aCol; vE = aNor.w; gl_Position = uVP * vec4(vW, 1.0); }
