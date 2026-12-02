#version 330 core

in vec4 Position;

uniform mat4 ProjMat;
uniform mat4 ModelViewMat;
uniform vec2 OutSize;

out vec2 texCoord;
out float viewHeight;
out float viewWidth;

void main() {
    vec4 outPos = ProjMat * vec4(Position.xy, 0.0, 1.0);
    gl_Position = vec4(outPos.xy, 0.2, 1.0);

    vec2 safeSize = max(OutSize, vec2(1.0));
    texCoord = Position.xy / safeSize;
    viewHeight = safeSize.y;
    viewWidth = safeSize.x;
}
