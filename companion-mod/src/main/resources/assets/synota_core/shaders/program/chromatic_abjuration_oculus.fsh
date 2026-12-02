#version 330 core

uniform sampler2D DiffuseSampler;
uniform vec3 CameraPosition;
uniform vec3 BlockPosition;

uniform float iTime;
uniform float StrikeActive;
uniform float StrikeRadius;

in vec2 texCoord;
in float viewHeight;
in float viewWidth;

out vec4 fragColor;

vec2 rotate(vec2 p, float r) {
    return mat2(cos(r), -sin(r), sin(r), cos(r)) * p;
}

void main() {
    vec3 original = texture(DiffuseSampler, texCoord).rgb;
    if (StrikeActive < 0.5) {
        fragColor = vec4(original, 1.0);
        return;
    }

    float frameTimeCounter = max(iTime - 37., 0.);
    vec2 one_pixel = vec2(1. / max(viewWidth, 1.0), 1. / max(viewHeight, 1.0));
    vec2 rotated_pixel = rotate(one_pixel, -frameTimeCounter);

    float radius = max(StrikeRadius, 0.0001);
    float denom = max(distance(CameraPosition, BlockPosition) - radius + 25., 4.0);
    float scale = clamp((-pow((frameTimeCounter - 0.84) * 8., 2.) + 50.) * 25. / denom, 0., 45.);
    float ca_red = texture(DiffuseSampler, clamp(texCoord + rotated_pixel * scale, 0.0, 1.0)).r;
    rotated_pixel = rotate(rotated_pixel, 2.09439510239);
    float ca_green = texture(DiffuseSampler, clamp(texCoord + (rotated_pixel - one_pixel) * scale, 0.0, 1.0)).g;
    rotated_pixel = rotate(rotated_pixel, 2.09439510239);
    float ca_blue = texture(DiffuseSampler, clamp(texCoord + (rotated_pixel - one_pixel) * scale, 0.0, 1.0)).b;

    fragColor = vec4(mix(original, vec3(ca_red, ca_green, ca_blue), clamp(2. * length(texCoord - vec2(0.5)), 0.0, 1.0)), 1.0);
}
