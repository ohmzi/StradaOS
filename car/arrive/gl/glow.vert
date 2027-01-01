attribute vec4 aPos; uniform mat4 uVP; uniform vec3 uRight, uUp, uAt; uniform vec2 uSize; varying vec2 vQ;
void main() { vQ = aPos.xy; gl_Position = uVP * vec4(uAt + uRight * vQ.x * uSize.x + uUp * vQ.y * uSize.y, 1.0); }
