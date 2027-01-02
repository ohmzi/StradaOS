attribute vec4 aPos; uniform vec2 uView; uniform vec4 uLens; varying vec2 vU;                 // uView: azimuth and height of the camera's gaze (radians). uLens: half the picture's width and height as slopes, and where its middle is
varying vec3 vR;
void main() { vec2 q = aPos.xy; gl_Position = vec4(q, 0.999, 1.0); vec2 s = (q - uLens.zw) * uLens.xy; float c = cos(uView.y), d = sin(uView.y);
  vec3 r = vec3(s.x, c - s.y * d, d + s.y * c); float a = cos(uView.x), b = sin(uView.x); vR = vec3(r.x * a + r.y * b, -r.x * b + r.y * a, r.z); vU = q; }
