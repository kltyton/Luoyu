#version 330
#moj_import <luoyu:surface/block_rain_view.glsl>
layout(std140) uniform CanopyPose {
    vec4 Crown;
    vec4 RotationWet;
};
in vec3 Folded;
in vec3 Halfway;
in vec3 Unfurled;
in vec3 SurfaceUv;
out vec3 position;
out vec3 radial;
out vec2 uv;
flat out float wet;
flat out float part;
flat out float opening;

void main() {
    float t = Crown.w;
    // Exact hinge keys at closed, mid-stroke and locked. The midpoint bows out
    // while the runner is still travelling up the shaft.
    vec3 local = mix(Folded, Unfurled, t)
        + (Halfway - 0.5 * (Folded + Unfurled)) * (4.0 * t * (1.0 - t));
    local.xz = mat2(RotationWet.x,RotationWet.y,-RotationWet.y,RotationWet.x) * local.xz;
    radial = local;
    position = local + Crown.xyz;
    uv = SurfaceUv.xy;
    part = SurfaceUv.z;
    opening = t;
    wet = RotationWet.z;
    gl_Position = RainLocalToClip * vec4(position, 1.0);
}
