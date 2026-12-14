layout(std140) uniform BlockRainView {
    mat4 RainLocalToClip;
    vec4 RainEye;          // relative camera and partial tick
    vec4 RainProjectionZ;
    vec4 RainClock;        // tick duration in seconds, simulation time, reserved, zero-to-one depth
    vec4 RainLighting;     // daylight, linear target, fade radius, one-pixel width at unit depth
};
const vec3 lfxRainFaceNormal[6] = vec3[6](vec3(0.0, -1.0, 0.0), vec3(0.0, 1.0, 0.0),
    vec3(0.0, 0.0, -1.0), vec3(0.0, 0.0, 1.0), vec3(-1.0, 0.0, 0.0), vec3(1.0, 0.0, 0.0));
