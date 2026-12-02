#version 330 core
#define STEPS 500
#define MIN_DIST 0.001
#define MAX_DIST 250.

uniform sampler2D DiffuseSampler;
uniform sampler2D DepthSampler;
uniform mat4 InverseTransformMatrix;
uniform mat4 ModelViewMat;
uniform vec3 CameraPosition;

uniform float IsBlockHit;
uniform vec3 BlockPosition;
uniform float SelectionActive;

const vec3 red = 2. * vec3(0.878, 0.427, 0.427);
const vec3 green = 2. * vec3(0.13, 0.65, 0.23);
const vec3 blue = 2. * vec3(0.62, 0.93, 0.93);

vec2 scale = vec2(0.);

uniform float iTime;
uniform float StrikeRadius;

uniform vec3  u_MarkerInnerColor;
uniform float u_MarkerInnerAlpha;

uniform vec3  u_MarkerOuterColor;
uniform float u_MarkerOuterAlpha;

in vec2 texCoord;
in float viewHeight;
in float viewWidth;

out vec4 fragColor;

float pcg_hash(uint seed) {
    uint state = seed * 747796405u + 2891336453u;
    uint word = ((state >> ((state >> 28u) + 4u)) ^ state) * 277803737u;
    return float((word >> 22u) ^ word) / 2147483647.;
}

float sDist(vec3 p) {
    p = abs(p) - vec3(0.51);
    const float e = 0.02;
    vec3 q = abs(p + e) - e;
    return min(min(
            length(max(vec3(p.x, q.y, q.z), 0.0)) + min(max(p.x, max(q.y, q.z)), 0.0),
            length(max(vec3(q.x, p.y, q.z), 0.0)) + min(max(q.x, max(p.y, q.z)), 0.0)),
        length(max(vec3(q.x, q.y, p.z), 0.0)) + min(max(q.x, max(q.y, p.z)), 0.0));
}

float sdBox(vec2 p, vec2 s) {
    p = abs(p) - s * scale;
    return length(max(p, 0.)) + min(max(p.x, p.y), 0.);
}

vec4 computeUiLayer(float dist) {
    vec3 col = green;
    vec3 overlay = mix(col, col / 2., smoothstep(0.01, 0., dist));
    float safeDist = max(abs(dist), 0.0005);
    float threshold = 0.25 * step(0., -dist) + step(0., dist) * 0.004 / safeDist;
    threshold = clamp(threshold, 0., 1.);

    float scan_lines = 1. + max(sin(20. * (texCoord.y) + 0.5 * iTime) - sin(80. * (texCoord.y) + 3. * iTime), 0.) / 2.;
    overlay *= scan_lines;

    float glitch = 1. + 0.2 * pcg_hash(uint(round((texCoord.x + texCoord.y * viewHeight) * viewWidth) + round(iTime * viewWidth * viewHeight)));
    overlay *= glitch;

    float alpha = clamp(threshold * SelectionActive, 0., 1.);
    return vec4(overlay, alpha);
}

vec2 raycast(vec3 point, vec3 dir) {
    float traveled = 0.;
    int close_steps = 0;
    for (int i = 0; i < STEPS; i++) {
        float safe = sDist(point);
        if (safe <= MIN_DIST || traveled >= MAX_DIST) {
            break;
        }
        traveled += safe;
        point += dir * safe;
        if (safe <= 0.01) {
            close_steps += 1;
        }
    }
    return vec2(traveled, float(close_steps));
}

vec3 worldPos(vec3 point) {
    vec3 ndc = point * 2.0 - 1.0;
    vec4 homPos = InverseTransformMatrix * vec4(ndc, 1.0);
    float w = abs(homPos.w) < 0.00001 ? 0.00001 : homPos.w;
    vec3 viewPos = homPos.xyz / w;
    return (inverse(ModelViewMat) * vec4(viewPos, 1.)).xyz + CameraPosition;
}

void main() {
    vec3 baseScene = texture(DiffuseSampler, texCoord).rgb;
    if (SelectionActive < 0.5) {
        fragColor = vec4(baseScene, 1.0);
        return;
    }

    float depth = clamp(texture(DepthSampler, texCoord).r, 0.0, 1.0);
    if (depth < 0.001) {
        depth = 1.0;
    }
    vec3 start_point = worldPos(vec3(texCoord, 0.0)) - BlockPosition;
    vec3 end_point = worldPos(vec3(texCoord, depth)) - BlockPosition;
    vec3 rayDelta = end_point - start_point;
    float rayLen = length(rayDelta);
    if (rayLen < 0.0001) {
        fragColor = vec4(baseScene, 1.0);
        return;
    }
    vec3 dir = rayDelta / rayLen;

    vec2 hit_result = raycast(start_point, dir);
    vec3 hit_point = start_point + dir * hit_result.x;

    scale = vec2(min(pow(iTime * 1.5, 2.), 1.), pow(clamp(1.5 * iTime - 1., 0., 1.), 2.));

    float threshold = step(sDist(hit_point), MIN_DIST * 2.);
    vec2 uv = texCoord - vec2(0.5);

    threshold *= step(distance(start_point, hit_point), distance(start_point, end_point));

    float coveredByScreen = min(step(abs(uv.x), 0.45 * scale.x), step(abs(uv.y), 0.45 * scale.y)) * IsBlockHit;
    threshold *= coveredByScreen;

    float rotation = 0.2 * iTime;
    mat2 rotationMatrix = mat2(cos(rotation), -sin(rotation), sin(rotation), cos(rotation));

    vec2 AOE = end_point.xz * rotationMatrix;
    float radius = max(StrikeRadius, 0.0001);
    float withinAOE = length(AOE) - radius;
    float indicatorDenom = max(abs(min(abs(withinAOE), min(max(min(sdBox(AOE, vec2(5.5, 0.)), sdBox(AOE, vec2(0., 5.5))), -length(AOE) + 1.5), abs(length(AOE) - 2.5)))), 0.005);
    float indicator = min(0.05 / indicatorDenom, 6.0);

    float safeEndDist = max(abs(sDist(end_point)), 0.005);
    vec3 redContribution = red * min(0.03 / safeEndDist, 2.0) * coveredByScreen;

    vec3 outerBaseRgb = blue * indicator + blue / 5. * step(withinAOE, 0.);
    vec4 outer = vec4(outerBaseRgb, coveredByScreen);
    outer.rgb *= u_MarkerOuterColor;
    outer.a *= u_MarkerOuterAlpha;

    vec3 original = baseScene + redContribution + outer.rgb * outer.a;
    vec3 world = mix(original, red, threshold);

    vec4 innerBase = computeUiLayer(sdBox(uv, vec2(0.45)));
    vec4 inner = vec4(innerBase.rgb * u_MarkerInnerColor, innerBase.a * u_MarkerInnerAlpha);
    float innerAlpha = clamp(inner.a, 0., 1.);
    vec3 overlay = mix(world, inner.rgb, innerAlpha);

    uv.x *= max(viewWidth, viewHeight) / max(min(viewWidth, viewHeight), 1.0);
    uv *= rotationMatrix;
    float crosshair = max(min(sdBox(uv, vec2(0.001, 0.03)), sdBox(uv, vec2(0.03, 0.001))), -sdBox(uv, vec2(0.012)));
    vec4 crossBase = computeUiLayer(crosshair);
    vec4 cross = vec4(crossBase.rgb * u_MarkerInnerColor, crossBase.a * u_MarkerInnerAlpha);
    float crossAlpha = clamp(cross.a, 0., 1.);
    vec3 overlayWithCrosshair = mix(overlay, cross.rgb, crossAlpha);
    overlay = max(overlay, overlayWithCrosshair);

    fragColor = vec4(clamp(overlay, 0.0, 4.0), 1.0);
}
