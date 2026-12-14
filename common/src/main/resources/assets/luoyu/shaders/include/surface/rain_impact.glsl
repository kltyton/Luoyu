#ifndef LFX_RAIN_IMPACT_GLSL
#define LFX_RAIN_IMPACT_GLSL

// The two sides of each wave have opposite slopes. At a distance widen
// the footprint and reduce contrast, preserving the energy of a thin wave.
vec2 lfxRainWave(float offset, float width, float pixel) {
    float footprint = width + 0.62 * pixel;
    float x = offset / footprint;
    float envelope = max(0.0, 1.0 - x * x);
    float height = envelope * envelope * width / footprint;
    return vec2(height, height * x * 3.4);
}

// One collision, one patch on the water plane. A small cavity collapses
// before the second wave reaches the expanding outer crest.
vec4 lfxRainImpact(vec2 uv, float phase, float energy, float pixel, vec2 axis) {
    float radius = length(uv);
    vec2 radial = uv / max(radius, 0.0001);
    float emergence = smoothstep(0.0, 0.055, phase);
    float early = 1.0 - smoothstep(0.065, 0.24, phase);
    // The local axis is chosen once at impact and remains fixed throughout
    // the lifetime. The short-lived edge of the cavity breaks into uneven jets.
    vec2 dir = vec2(dot(radial, axis), dot(radial, vec2(-axis.y, axis.x)));
    float c2 = dir.x * dir.x - dir.y * dir.y;
    float s2 = 2.0 * dir.x * dir.y;
    float c3 = c2 * dir.x - s2 * dir.y;
    float s3 = s2 * dir.x + c2 * dir.y;
    float c5 = c3 * c2 - s3 * s2;
    float s7 = c5 * s2 + (s3 * c2 + c3 * s2) * c2;
    float peaks = (0.54 * c5 + 0.46 * s7) * early;
    float front = mix(0.46, 0.823, smoothstep(0.0, 0.19, phase));
    front += 0.067 * peaks + (0.018 * c3 + 0.014 * s2) * (1.0 - phase);
    float arc = 0.75 + 0.15 * dir.x + 0.10 * s3 + 0.23 * peaks;
    vec2 outgoing = lfxRainWave(radius - front, mix(0.127, 0.049, emergence), pixel) * arc;
    float delay = smoothstep(0.085, 0.22, phase);
    float echo = 0.12 + 0.016 * s3 + (0.43 + 0.09 * energy) * smoothstep(0.09, 0.78, phase);
    float echoStrength = delay * (0.22 + 0.31 * energy) * (1.0 - smoothstep(0.54, 0.95, phase));
    vec2 rebound = lfxRainWave(radius - echo, 0.064, pixel) * echoStrength * (0.76 - 0.23 * dir.y);
    float cavity = (1.0 - smoothstep(0.0, front, radius)) * early;
    float slope = (outgoing.y + rebound.y - 0.52 * cavity) * (0.55 + energy * 0.45);
    float surface = max(max(outgoing.x, rebound.x), cavity);
    float light = (0.013 + (0.08 + 0.06 * peaks) * early) * outgoing.x + 0.027 * rebound.x - 0.048 * cavity;
    return vec4(radial * slope, light, clamp(surface * 2.3, 0.0, 1.0));
}

// Integrate a moving drop over a short exposure. The head carries the
// highlight, leaving a tapered, translucent streak along its velocity.
float lfxRainStreak(vec2 chart, float pixel) {
    float t = clamp(0.5 + 0.5 * chart.y, 0.0, 1.0);
    float head = smoothstep(0.59, 0.86, t);
    float width = 0.23 + 0.22 * t + 0.22 * head;
    float aa = clamp(0.47 * pixel, 0.04, 0.73);
    float d = chart.x / (width + aa);
    float edge = max(0.0, 1.0 - d * d);
    float tip = 1.0 - smoothstep(0.78, 0.99, t);
    return edge * edge * smoothstep(0.015, 0.54, t) * tip
            * (0.18 + 0.29 * t + head * 0.56) * (width / (width + 0.52 * aa));
}

#endif
