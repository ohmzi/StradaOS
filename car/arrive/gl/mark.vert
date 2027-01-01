attribute vec4 aPos, aNor, aCol; uniform mat4 uVP; varying vec3 vW, vK, vT;
void main() { vW = aPos.xyz * 128.0; vT = aCol.rgb; vK = vec3(aPos.w * 16.0, aNor.w, aCol.w); gl_Position = uVP * vec4(vW, 1.0); }
