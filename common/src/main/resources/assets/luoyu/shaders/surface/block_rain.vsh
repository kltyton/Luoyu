#version 330
#moj_import <luoyu:surface/block_rain_view.glsl>

in vec3 RainOrigin;
in vec2 RainExtent;
in vec3 RainSurface;
in vec3 RainMotion;

out vec3 rainPoint;
out vec2 rainDropUv;
flat out int rainSide;
flat out float rainResponse;
flat out float rainVisibility;
flat out vec3 rainAxis;
flat out float rainEnergy;
flat out vec4 faceWater;
flat out float rainGlass;

const vec2 corners[6] = vec2[6](vec2(0.0, 0.0), vec2(1.0, 0.0), vec2(1.0, 1.0),
                                vec2(0.0, 0.0), vec2(1.0, 1.0), vec2(0.0, 1.0));

// The CPU supplies two collision-constrained states per tick. Evaluate each
// trajectory in parallel, in exactly the same clock as its receiving patch.
void billboard(vec3 velocity, float r, float stretch, float visibility) {
    vec3 toEye = RainEye.xyz - rainPoint;
    float distanceToEye = max(length(toEye), 0.0001);
    vec3 normal = toEye / distanceToEye;
    vec3 projected = velocity - normal * dot(velocity, normal);
    float speed = length(projected);
    vec3 fallback = abs(normal.y) > 0.95 ? vec3(0, 0, 1) : vec3(0, -1, 0);
    rainAxis = speed > 0.0001 ? projected / speed : normalize(fallback - normal * dot(fallback, normal));
    vec3 right = cross(normal, rainAxis);
    float aspect = mix(1.0, stretch, speed / max(length(velocity), 0.001));
    float width = r * inversesqrt(min(aspect, 2.1));
    float aaRadius = max(width, distanceToEye * RainLighting.w * 0.68);
    float height = max(r * aspect, aaRadius);
    rainPoint += right * rainDropUv.x * aaRadius - rainAxis * rainDropUv.y * height;
    rainVisibility = (1.0 - smoothstep(9.0, 15.0, distanceToEye)) * visibility
                   * (width / aaRadius) * min(1.0, r * aspect / height);
    if (rainSide == 9) rainVisibility *= smoothstep(0.12, 0.57, distanceToEye);
    rainEnergy = r;
}

void contact(int kind, float t) {
    bool trail = kind >= 20;
    int side = kind - (trail ? 20 : 10);
    vec3 normal = lfxRainFaceNormal[side];
    if (RainSurface.y < 0.0) {
        // A transparent sheet can also be seen from the room behind it.
        rainResponse = 1.09;
        float incidence = dot(normal, normalize(RainEye.xyz - RainOrigin));
        rainGlass = 0.001;
        if (incidence < 0.0) {
            normal = -normal;
            rainGlass = -RainSurface.y / max(0.15, -incidence);
        }
    }
    rainSide = kind;
    vec3 axis = side == 1 ? vec3(0,0,1) : vec3(0,-1,0);
    float extent;
    if (trail) {
        float travel = length(RainMotion);
        axis = RainMotion / max(0.000001, travel);
        extent = RainExtent.x * 1.85;
        rainPoint += RainMotion * 0.5;
        rainPoint += axis * (0.5 * travel * rainDropUv.y);
        faceWater = vec4(normal, travel * 0.5 / extent);
        rainEnergy = RainExtent.y;
    } else {
        float age = max(0.0, RainSurface.z + t);
        float advance = RainSurface.z < 0.0 ? 1.0 : t;
        float q = mix(RainExtent.x, RainExtent.y, advance);
        // Interpolate volume before taking its cube root. Do not linearly add radii.
        float settle = min(1.0, age * 0.071);
        settle *= 2.0 - settle;
        float r = pow(max(q * smoothstep(0.0, 1.45, age), 0.0), 1.0 / 3.0);
        extent = max(0.00001, r * (1.06 + 1.43 * settle) * 1.54);
        rainPoint += RainMotion * advance;
        faceWater = vec4(normal, settle);
        rainEnergy = clamp(length(RainMotion) / max(r * 4.0, 0.0001), 0.0, 1.0);
        rainVisibility *= smoothstep(0.0, 0.0015, r);
    }
    rainAxis = axis;
    rainPoint += (cross(normal, axis) * rainDropUv.x + axis * rainDropUv.y) * extent;
    float range = max(RainLighting.z, 2.0);
    vec3 view = RainEye.xyz - RainOrigin;
    rainVisibility *= 1.0 - smoothstep(0.70 * range, range, length(view));
    rainVisibility *= smoothstep(0.003, 0.055, dot(normal, normalize(view)));
}

// Project consecutive, finite packets of water. The air column narrows as gravity
// accelerates it. Both ends stop at the same collision as the splash and new film.
void jet(float t, float dt) {
    float head = (RainSurface.y + t) * dt;
    float tail = max(0.0, head - dt);
    float speed = 0.42; // RainDropFlight.pour launch speed
    float neck = RainExtent.y;
    float limit = max(0.0, -RainMotion.y);
    float bottom = min(limit, head * (speed + 4.905 * head));
    float top = min(limit, tail * (speed + 4.905 * tail));
    float distanceToEye = length(RainEye.xyz - RainOrigin);
    float fraction = 0.5 + 0.5 * rainDropUv.y;
    float y = mix(top, bottom, fraction);
    float flight = (sqrt(speed * speed + 19.62 * y) - speed) / 9.81;
    vec3 axis = vec3(0,-1,0);
    vec3 horizontal = cross(RainEye.xyz - RainOrigin, axis);
    horizontal /= max(length(horizontal), 0.00001);
    float segmentLength = max(0.0001, dt * (speed + 9.81 * flight));
    float r = RainExtent.x;
    // Consecutive segments share their end radius. A new pulse starts with a free tip.
    float cap = mix(1.0, RainSurface.z > 0.0 ? RainSurface.z : 0.18, fraction);
    float radius = sqrt((4.0 / 3.0) * r*r*r * cap / segmentLength);
    float aaWidth = max(radius * 1.87, distanceToEye * RainLighting.w * 1.30);
    rainPoint.xz += RainMotion.xz * flight;
    rainPoint += axis * y + horizontal * rainDropUv.x * aaWidth * 2.21;
    faceWater = vec4(fract(RainOrigin.xz + vec2(0.13, 0.27)), neck, speed);
    rainEnergy = top;
    rainResponse = bottom;
    rainVisibility = (1.0 - smoothstep(8.0, 15.0, distanceToEye)) * min(1.0, 2.23 * radius / aaWidth);
    rainAxis = axis;
}

// Same unsigned wraparound as the world-column seed mixer on the client.
uint rainMix(uint value) {
    value ^= value >> 16u;
    value *= 0x7FEB352Du;
    value ^= value >> 15u;
    value *= 0x846CA68Bu;
    return value ^ (value >> 16u);
}

void main() {
    rainDropUv = corners[gl_VertexID % 6] * 2.0 - 1.0;
    int kind = int(RainSurface.x + 0.5);
    rainSide = kind;
    rainResponse = RainSurface.y;
    rainVisibility = 1.0;
    rainGlass = 0.0;
    rainAxis = vec3(0.0, -1.0, 0.0);
    rainEnergy = 0.0;
    rainPoint = RainOrigin;
    faceWater = vec4(0);
    float t = clamp(RainEye.w, 0.0, 1.0);
    float dt = RainClock.x;
    if (kind == 5) {
        // Stable world-column phases. Each new fall gets a new sub-cell origin,
        // but an in-flight streak keeps its direction and cannot cross a wall.
        uint layer = uint(gl_VertexID / 6);
        uint column = uint(RainExtent.x) | (uint(RainExtent.y) << 16u);
        uint bits = rainMix(column + (layer + 1u) * 0x1B873593u);
        float onset = float(layer) + float(bits & 1023u) / 1164.0;
        if (RainSurface.y <= onset) {
            gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
            return;
        }
        float offset = float((bits >> 10u) & 2047u) / 2048.0;
        float size = float(bits >> 21u) / 2048.0;
        float variation = float(rainMix(bits) >> 8u) / 16777216.0;
        float speed = 6.3 + size * 3.4;
        float radius = 0.0023 + 0.0021 * size;
        float fall = RainClock.y * (speed / RainSurface.z) + offset;
        float phase = fract(fall);
        float passId = mod(floor(fall), 2048.0);
        vec2 seed = vec2(variation * 249.87, passId);
        vec2 jitter = fract(sin(vec2(dot(seed, vec2(7.37, 2.18)),
                                    dot(seed, vec2(4.81, 5.42)))) * 4131.97);
        vec2 wind = vec2(0.12, -0.056) + 0.077*sin(vec2(0.82,1.17)*RainClock.y + offset);
        rainPoint.xz += (jitter - 0.5)*0.76 + (phase - 0.5)*wind;
        rainPoint.y += RainSurface.z * (1.0-phase);
        float gate = smoothstep(onset, onset + 0.12, RainSurface.y);
        float light = gate * smoothstep(0.0,0.065,phase) * (1.0-smoothstep(0.976,1.0,phase));
        rainSide = 9;
        billboard(vec3(wind.x,-RainSurface.z,wind.y), radius,
                  12.0 + 14.0 * variation, light * (0.78+0.21*jitter.x));
    } else if (kind == 19) {
        jet(t, dt);
    } else if (kind == 8) {
        float seconds = RainSurface.y + t * dt;
        float life = clamp(seconds / RainSurface.z, 0.0, 1.0);
        rainPoint.xz += rainDropUv * (0.012 + RainExtent.x * life * (1.64 - 0.64 * life));
        rainResponse = life;
        rainEnergy = RainExtent.y;
        rainAxis = vec3(cos(RainMotion.x), sin(RainMotion.x), 0.0);
        rainVisibility = seconds > 0.0 ? (0.51 + 0.49 * rainEnergy) * (1.0 - life * life) : 0.0;
    } else if (kind == 6) {
        // A distinct lens for each contact. Preserve its polar/world position through interpolation.
        float r = pow(max(0.0, mix(RainExtent.x, RainExtent.y, t)), 1.0 / 3.0);
        rainPoint += RainMotion * t;
        bool pane = RainSurface.y < 0.0;
        float variation = pane ? fract(r * 1773.0) : RainSurface.z;
        if (pane) {
            vec3 n = lfxRainFaceNormal[int(RainSurface.z)];
            float facing = dot(n, normalize(RainEye.xyz - rainPoint));
            if (facing < 0.0) rainGlass = -RainSurface.y / max(0.15, -facing);
        }
        faceWater = vec4(variation, pane ? 1.0 : 0.0, RainSurface.y, r);
        float stretch = 1.0 + variation * 0.19 + smoothstep(0.0035,0.009,r)*0.42;
        billboard(vec3(0,-1,0), r * (pane ? 1.51 : 1.41), stretch, smoothstep(0.0,0.0012,r));
    } else if (kind == 7 || kind == 16) {
        float v = kind == 7 ? mix(RainExtent.y, RainSurface.y, t) : 1.0;
        float r = kind == 7 ? RainExtent.x * pow(max(0.0, v), 1.0 / 3.0)
                            : pow(max(0.0, mix(RainExtent.x, RainExtent.y, t)), 1.0 / 3.0);
        rainSide = 7;
        rainResponse = kind == 7 ? v * v * v : smoothstep(0.0025, 0.0065, r);
        rainPoint += RainMotion * t;
        rainPoint.y -= r * (0.55 + 0.55 * rainResponse);
        billboard(vec3(0,-1,0), r, 1.04 + rainResponse * 0.51, min(1.0, max(0.0, (v - 0.025) * 5.0)));
    } else if (kind == 18) {
        float seconds = max(0.0, RainSurface.y + dt * t);
        vec3 velocity = RainMotion - vec3(0, 9.81 * seconds, 0);
        vec3 offset = (RainMotion + velocity) * (0.5 * seconds);
        rainPoint += offset;
        rainSide = 7;
        rainResponse = 0.0;
        float fade = clamp(offset.y / max(0.002, RainExtent.x), 0.0, 1.0);
        billboard(velocity, RainExtent.x, 1.0 + min(0.92, (abs(velocity.y) + length(velocity.xz)) * 0.53),
                  seconds < RainSurface.z ? 0.90 * fade : 0.0);
    } else if (kind == 9 || kind == 17) {
        float h = min(1.0, RainSurface.z);
        float phase = min(1.0, t / h);
        float duration = h * dt;
        rainPoint += RainMotion * phase;
        rainPoint.y += 4.905 * duration * duration * phase * (1.0 - phase);
        vec3 v = RainMotion / duration;
        v.y = RainExtent.y + 9.81 * dt * (1.0 - t);
        float age = RainSurface.y + t;
        float life = RainSurface.z > 1.0 ? 1.0
                : clamp((h - t) * dt * max(0.20, -v.y) / (1.5 * RainExtent.x), 0.0, 1.0);
        float aspect;
        if (kind == 9) {
            float entry = min(1.0, age * 0.72);
            life *= entry * entry * (3.0 - 2.0 * entry) * 0.77;
            aspect = 1.0 + min(14.0, max(0.0, -v.y) * 0.0046 / RainExtent.x);
            rainResponse = 0.0;
        } else {
            float seconds = age * dt;
            float recoil = 0.55 * exp(-16.0 * seconds) * cos(43.0 * seconds);
            aspect = 1.09 + recoil + min(0.88, abs(v.y) * 0.21);
            rainSide = 6;
            faceWater = vec4(fract(RainExtent.x * 1923.0), -1.0, 0.0, RainExtent.x);
            rainResponse = max(0.0, 1.0 - age);
        }
        billboard(v, kind == 17 ? 1.52 * RainExtent.x : RainExtent.x, aspect, life);
    } else {
        contact(kind, t);
    }
    gl_Position = rainVisibility <= 0.002 ? vec4(2.0, 2.0, 2.0, 1.0) : RainLocalToClip * vec4(rainPoint, 1.0);
}
