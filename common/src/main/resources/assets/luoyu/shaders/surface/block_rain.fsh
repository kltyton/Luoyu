#version 330
#moj_import <luoyu:surface/block_rain_view.glsl>
#moj_import <lumenfx:surface/rain_runoff.glsl>
#moj_import <lumenfx:surface/rain_water_lens.glsl>
#moj_import <luoyu:surface/rain_impact.glsl>

uniform sampler2D RainSceneDepth;
uniform sampler2D RainSceneColor;
in vec3 rainPoint;
in vec2 rainDropUv;
flat in int rainSide;
flat in float rainResponse;
flat in float rainVisibility;
flat in vec3 rainAxis;
flat in float rainEnergy;
flat in vec4 faceWater;
flat in float rainGlass;
out vec4 fragColor;

float distanceFromDepth(float depth) {
    float z = RainClock.w > 0.5 ? depth : depth * 2.0 - 1.0;
    vec4 p = RainProjectionZ;
    float denominator = z * p.y - p.x;
    return abs(denominator) > 0.0000001 ? abs((p.z - z * p.w) / denominator) : 1000000.0;
}

float sceneDistance(ivec2 pixel) {
    return distanceFromDepth(texelFetch(RainSceneDepth, pixel, 0).r);
}

vec3 refractedScene(vec2 slope, mat2 footprint, float scale, float scene, vec2 depthGradient, bool airborne) {
    vec2 size = vec2(textureSize(RainSceneColor, 0));
    vec2 pixel = gl_FragCoord.xy;
    if (dot(slope, slope) > 0.0001 && abs(determinant(footprint)) > 1e-8) {
        vec2 shift = inverse(footprint) * slope * scale;
        shift *= min(1.0, 2.4 / max(length(shift), 0.001));
        vec2 nextPixel = clamp(pixel + shift, vec2(0.5), size - 0.5);
        // Depth is fetched at a texel centre, unlike the filtered colour.
        vec2 toSample = floor(nextPixel) + 0.5 - pixel;
        float expected = airborne ? scene : scene + dot(depthGradient, toSample);
        float tolerance = max(0.012, scene * (airborne ? 0.008 : 0.002));
        float error = abs(sceneDistance(ivec2(nextPixel)) - expected);
        pixel = mix(nextPixel, pixel, smoothstep(0.52 * tolerance, tolerance, error));
    }
    return texture(RainSceneColor, pixel / size).rgb;
}

// Integer cell frequencies keep the fibre pattern attached when the upload origin
// shifts by whole blocks. Only real wet footprints sample this response.
float grain(vec2 p, float scale) {
    vec2 g = p * scale;
    vec2 i = floor(g);
    vec2 s = fract(g);
    s *= s * (3.0 - 2.0 * s);
    return mix(mix(lfxRainHash(mod(i,scale)),lfxRainHash(mod(i+vec2(1,0),scale)),s.x),
               mix(lfxRainHash(mod(i+vec2(0,1),scale)),lfxRainHash(mod(i+vec2(1),scale)),s.x),s.y);
}

void main() {
    bool airborne = rainSide == 7 || rainSide == 9;
    bool contact = rainSide >= 10;
    bool trace = rainSide >= 20;
    vec2 chart = airborne ? vec2(rainDropUv.x, -rainDropUv.y) : rainDropUv;
    if (trace) chart.y *= 1.0 + faceWater.w;
    mat2 footprint = mat2(dFdx(chart), dFdy(chart));
    float pixelWidth = max(length(footprint[0]), length(footprint[1]));
    float distanceToEye = distanceFromDepth(gl_FragCoord.z);
    vec2 depthGradient = vec2(dFdx(distanceToEye), dFdy(distanceToEye));
    float scene = sceneDistance(ivec2(gl_FragCoord.xy));

    if (rainSide == 6) {
        float bias = faceWater.y > 0.5 ? 0.011 : 0.017;
        if (distanceToEye > scene + rainGlass + bias) discard;
        vec2 q = chart;
        float seed = faceWater.x;
        q.x = q.x*(1.08 + 0.105*q.y) + (seed-0.5)*q.y*q.y*0.28;
        q.y *= 1.06;
        float d = length(q) + (seed-0.5)*0.084*sin(q.x*6.0+q.y*4.0);
        float aa = clamp(pixelWidth*0.54, 0.035, 0.45);
        float coverage = (1.0-smoothstep(0.94-aa,0.94+aa,d))*rainVisibility;
        if (coverage <= 0.002) discard;
        // Inverted surroundings, a dark upper meniscus and a bright caustic below it.
        float pixels = min(32.0, 1.0/max(0.01,pixelWidth));
        vec2 offset = -q * (pixels*2.6 + 8.0) * (0.83 + 0.78*d*d);
        vec2 size = vec2(textureSize(RainSceneColor,0));
        vec3 water = texture(RainSceneColor,clamp((gl_FragCoord.xy+offset)/size,vec2(0.001),vec2(0.999))).rgb;
        bool linear = RainLighting.y > 0.5;
        if (!linear) water = pow(max(water,vec3(0)),vec3(2.2));
        float outer = smoothstep(0.52,1.0,d);
        float sky = mix(0.16,1.0,RainLighting.x);
        float key = exp(-dot(q-vec2(-0.31,0.53),q-vec2(-0.31,0.53))/(0.018+aa*aa*0.23));
        float crescent = exp(-pow(abs(d-0.71)*6.2,2.0)) * smoothstep(0.08,0.68,-q.y);
        float rim = smoothstep(0.80,0.94,d);
        if (faceWater.y < -0.5) {
            // A detached bead catches the sky across a broad shoulder even at a few pixels.
            key += 0.40 * exp(-dot(q-vec2(-0.22,0.38),q-vec2(-0.22,0.38))/0.13);
            crescent += 0.26 * smoothstep(0.18,0.71,-q.y);
        }
        water *= (0.76-0.45*outer)*(0.65-0.43*q.y);
        water += vec3(0.78,0.91,1.0)*sky*(0.011 + 0.83*key + 0.42*crescent + 0.10*rim);
        if (!linear) water = pow(max(water,vec3(0)),vec3(1.0/2.2));
        fragColor=vec4(water*coverage,coverage);
        return;
    }
    if (rainSide == 19) {
        if (distanceToEye > scene + 0.002) discard;
        float y = mix(rainEnergy, rainResponse, 0.5 + 0.5 * chart.y);
        float transit = (sqrt(faceWater.w * faceWater.w + 19.62 * y) - faceWater.w) / 9.81;
        // Advect the instability at the packet's own speed. Streams at adjacent
        // outlets have independent phases and do not pinch in synchrony.
        float key = dot(faceWater.xy, vec2(51.73, 32.19));
        float parcel = RainClock.y - transit;
        // Follow water in emission time. One scalar noise field modulates the
        // feed over several beads, another varies the constrictions within it.
        float streamSeed = lfxRainHash(floor(faceWater.xy * 173.0));
        float clump = grain(vec2(parcel * 0.237 + key, parcel * 0.093 - key), 17.0);
        float split = smoothstep(0.027, 0.23 + 0.13 * clump, transit);
        float local = parcel * (8.6 + 5.7 * streamSeed) + key + 0.47 * clump;
        float packet = floor(local);
        float bead = lfxRainHash(vec2(packet, key));
        float phase = fract(local) - 0.5;
        float wave = sin(6.283185 * phase + key) * 0.53
                   + (grain(vec2(parcel * 0.69, key + parcel * 0.21), 23.0) - 0.5) * 0.94;
        float x = chart.x + split * (0.17 * wave + 0.46 * (clump - 0.5));
        float neck = smoothstep(0.08, 0.95, faceWater.z);
        float span = 0.084 + 0.11 * bead + 0.066 * clump
                   + neck * neck * 0.51 - split * (0.057 + 0.12 * (1.0 - bead));
        float offset = abs(phase);
        float body = sqrt(max(0.0, 1.0 - pow(min(1.0, offset / max(0.052, span)), 2.0)));
        float thread = 0.49 + (0.11 + 0.25 * split) * wave + split * (0.43 * clump - 0.21);
        float radius = mix((0.57 + 0.3 * bead) * body, thread, neck * neck);
        float feather = clamp(0.51 * fwidth(local), 0.025, 0.13);
        float gaps = 1.0 - smoothstep(span - feather, span + feather, offset);
        float aa = clamp(fwidth(x) * 0.51, 0.04, 0.50);
        float coverage = (1.0 - smoothstep(radius-aa,radius+aa,abs(x))) * rainVisibility
                         * smoothstep(0.0,0.19,radius) * gaps;
        if (coverage < 0.003) discard;
        vec3 base = refractedScene(vec2(-x,0.18*wave),footprint,0.84,scene,depthGradient,true);
        bool linearTarget = RainLighting.y > 0.5;
        if (!linearTarget) base = pow(max(base,vec3(0.0)),vec3(2.2));
        float rim=pow(min(1.0,abs(x)/max(0.14,radius)),2.0);
        float glint=exp(-abs(x-0.32-wave*0.17)*7.4);
        vec3 light = base * (0.68 - 0.39*rim + 0.11*wave)
                   + vec3(0.71,0.84,0.94) * (0.030+0.21*rim+glint*(0.24+0.44*clump)) * mix(0.22,1.0,RainLighting.x);
        if (!linearTarget) light = pow(light,vec3(1.0/2.2));
        fragColor = vec4(light * coverage, coverage);
        return;
    }
    if (rainSide == 9) {
        float soft = smoothstep(0.0, max(0.009, rainEnergy * 6.0), scene - distanceToEye);
        float coverage = lfxRainStreak(chart, pixelWidth) * rainVisibility * soft;
        if (coverage < 0.004) discard;
        // A short shutter integrates a transparent, refracting head and a
        // softer streak. Preserve the local scene instead of painting white rods.
        float tip = smoothstep(-0.04, 0.71, chart.y);
        vec2 tilt = vec2(-chart.x * 1.3, 0.57 - chart.y) * tip;
        vec3 under = refractedScene(tilt, footprint, 0.57, scene, depthGradient, true);
        bool linearTarget = RainLighting.y > 0.5;
        if (!linearTarget) under = pow(max(under, vec3(0.0)), vec3(2.2));
        float glint = (0.24 + 0.52 * tip) * mix(0.22, 0.85, RainLighting.x);
        vec3 light = under * (0.83 - 0.18 * tip) + glint * vec3(0.77, 0.88, 1.0);
        if (!linearTarget) light = pow(light, vec3(1.0 / 2.2));
        fragColor = vec4(light * coverage, coverage);
        return;
    }
    if (rainSide == 8) {
        // Refraction follows the change from a flat water normal. A level
        // patch samples its own pixel, with no drift along shore silhouettes.
        if (distanceToEye > scene + 0.012) discard;
        vec4 wave = lfxRainImpact(rainDropUv, rainResponse, rainEnergy, clamp(pixelWidth, 0.003, 0.34), rainAxis.xy);
        float opacity = rainVisibility * wave.w;
        if (opacity < 0.003) discard;
        vec3 under = refractedScene(-wave.xy, footprint, 0.103, scene, depthGradient, true);
        bool linearTarget = RainLighting.y > 0.5;
        if (linearTarget) under = pow(max(under, vec3(0.0)), vec3(1.0 / 2.2));
        vec3 eye = normalize(RainEye.xyz - rainPoint);
        vec2 key = normalize(vec2(-0.5, 0.86) + 0.54 * eye.xz);
        // A trough removes a fraction of the local reflection. Subtracting
        // a fixed grey value clips dark water and outlines the entire ring.
        float tilt = dot(wave.xy, key);
        float grazing = 1.0 - clamp(eye.y, 0.0, 1.0);
        float sky = mix(0.44, 1.0, RainLighting.x);
        float crest = max(0.0, tilt) * (0.19 + 0.12 * grazing);
        float glint = 0.14 * pow(max(0.0, tilt), 4.0);
        float loss = 0.27 * max(-tilt, 0.0) + max(-wave.z, 0.0);
        vec3 tinted = under * (1.0 - loss)
                    + vec3(0.77, 0.89, 1.0) * (max(wave.z, 0.0) + crest + glint) * sky;
        if (linearTarget) tinted = pow(tinted, vec3(2.2));
        fragColor = vec4(tinted * opacity, opacity);
        return;
    }
    LfxSurfWater water = lfxSurf_emptyWater();
    vec3 toEye = RainEye.xyz - rainPoint;
    vec3 viewDir = normalize(toEye);
    float visibility = rainVisibility;
    if (!airborne) {
        // Scene depth can be jittered even after the colour has been resolved.
        // Bound the footprint on grazing planes so a nearby occluder still wins.
        float bias = contact ? max(0.0025, distanceToEye * 0.0008) : max(0.003, distanceToEye * 0.0012);
        float footprintZ = min(0.012 * distanceToEye, 0.74 * dot(abs(depthGradient), vec2(1.0)));
        float tolerance = bias + footprintZ;
        float separation = rainGlass > 0.0 ? max(0.0,distanceToEye - scene - rainGlass)
                                          : abs(scene - distanceToEye);
        visibility *= 1.0 - smoothstep(tolerance * 0.72, tolerance + bias, separation);
        if (visibility < 0.002) discard;
    }
    float film = 0.0;
    float soaked = 0.0;
    float porous = 0.0;
    float skyReflection = 0.0;
    vec3 tangent;
    vec3 down;
    vec3 normal;
    if (airborne) {
        if (distanceToEye > scene + 0.009) discard;
        // The neck narrows at the contact point and relaxes after separation.
        vec2 outline = chart;
        outline.x *= 1.0 + rainResponse * 1.65 * smoothstep(0.05, 0.95, -chart.y);
        lfxSurf_addLensDrop(water, outline, 0.81, 1.0, 0.03, 1.12, 0.41 + min(0.26, rainEnergy * 14.0), 0.96, pixelWidth);
        // A detached bead has a meniscus, with no contact shadow outside its body.
        water.contactShadow *= water.beadMask * 0.16;
        tangent = normalize(cross(viewDir, rainAxis));
        down = rainAxis;
        normal = cross(down, tangent);
    } else {
        // No noise field can add a cap here. A footprint belongs to exactly one
        // resolved contact, or to the path that its finite volume swept out.
        normal = faceWater.xyz;
        down = rainAxis;
        tangent = cross(normal, down);
        float aa = clamp(pixelWidth * 0.47, 0.015, 0.37);
        porous = 1.0 - smoothstep(0.46, 1.12, rainResponse);
        float grazing = 1.0 - max(dot(normal, viewDir), 0.0);
        vec2 patchUv = vec2(abs(normal.x) > 0.5 ? rainPoint.z : rainPoint.x,
                            normal.y > 0.5 ? rainPoint.z : rainPoint.y);
        float pore = grain(patchUv, 31.0) - 0.5;
        float fibre = (grain(patchUv, 114.0) - 0.5) * (1.0 - smoothstep(0.07,0.40,pixelWidth));
        if (trace) {
            vec2 radial = vec2(chart.x, sign(chart.y) * max(0.0, abs(chart.y) - faceWater.w));
            radial.x += 0.165 * pore + 0.079 * fibre;
            float dist = length(radial) * (1.0 + 0.53*pore + 0.19*fibre);
            float retained = smoothstep(0.16, 0.92, rainEnergy);
            float core = 1.0 - smoothstep(0.042, 0.29 + aa, dist);
            water.trailMask = core * retained * retained;
            water.trailGlint = water.trailMask * (1.0 - 0.66 * porous);
            water.trailSlope = radial * water.trailMask * 1.72;
            float wick = (1.0 - retained) * porous;
            float feather = 1.0 - smoothstep(0.14, 0.68 + aa + 0.22*wick, dist);
            water.dampTrace = feather * smoothstep(0.0,0.57,rainEnergy) * (0.85+0.17*pore);
        } else {
            float settle = faceWater.w;
            float shape = 0.53 + 0.17 * rainResponse;
            vec2 lensUv = chart;
            lensUv.x *= 1.0 + 0.14 * rainEnergy;
            lfxSurf_addLensDrop(water, lensUv, 0.65, 1.0 - 0.26 * settle, 0.40 * rainEnergy,
                                0.98, shape, 0.93, aa);
            float margin = length(chart) * (1.0 + (0.18*pore + 0.10*fibre) * (0.25 + porous));
            float skirt = 1.0 - smoothstep(0.38, 0.89 + aa, margin);
            water.dampTrace = skirt * settle;
        }
        float glaze = water.dampTrace * (1.0 - 0.50 * porous);
        soaked = (0.050 + 0.16 * porous) * water.dampTrace;
        film = glaze * (0.036 + 0.044 * grazing);
        skyReflection = glaze * (0.003 + 0.031 * grazing * grazing);
    }
    if (max(max(water.beadMask, water.contactShadow), water.trailMask) + film + soaked < 0.003) discard;

    vec3 up = vec3(0.0, 1.0, 0.0);
    vec3 halfSky = normalize(viewDir + normalize(up * 0.80 + viewDir * 0.60));
    vec3 halfKey = normalize(viewDir + normalize(vec3(-0.40, 0.87, 0.29)));
    float power = airborne ? 1.0 : mix(0.63, 0.90, clamp(rainResponse, 0.0, 1.0));
    LfxSurfWaterColor liquid = lfxSurf_waterColor(water, 1.0, power, 0.0, max(dot(normal, halfSky), 0.0));
    vec3 highlight = liquid.sparkle + skyReflection * vec3(0.68, 0.80, 0.92);
    if (!airborne && water.trailMask > 0.003) {
        vec3 ridge = normalize(normal + tangent * water.trailSlope.x + down * water.trailSlope.y);
        highlight += lfxSurf_waterRidge(ridge, viewDir, halfKey, halfSky,
                water.trailGlint * power * (1.0 - water.beadMask));
    }
    if (water.beadMask > 0.005) {
        vec3 localDome = lfxSurf_waterDomeNormal(water.flowSlope, 0.93);
        vec3 dome = normalize(tangent * localDome.x + down * localDome.y + normal * localDome.z);
        if (airborne) {
            float rim = pow(1.0 - max(0.0, dot(viewDir, dome)), 2.0);
            highlight += vec3(0.37, 0.49, 0.60) * (0.12 + rim * 0.76) * water.beadMask;
        }
        highlight += lfxSurf_waterDomeGlint(dome, halfKey, halfSky, water.specGlint * power);
    }

    vec2 opticalShift = lfxSurf_waterRefraction(water.flowSlope, water.trailSlope, water.beadMask, water.trailMask);
    vec3 color = refractedScene(opticalShift, footprint, trace ? (rainGlass > 0.0 ? 0.57 : 0.14) : 0.26, scene, depthGradient, airborne);
    bool linear = RainLighting.y > 0.5;
    if (!linear) color = pow(max(color, vec3(0.0)), vec3(2.2));
    float surfaceTint = (1.0 - film - soaked)
            * lfxRainTransmission(water.trailMask, water.dampTrace, 0.19 * porous, water.beadMask);
    float transmission = liquid.transmission * liquid.caustic;
    color *= surfaceTint * (airborne ? mix(1.0, transmission, 0.43) : transmission);
    color += highlight * mix(0.23, 0.63, RainLighting.x);
    if (!linear) color = pow(max(color, vec3(0.0)), vec3(1.0 / 2.2));
    float coverage = visibility * (airborne ? water.beadMask : 1.0);
    if (contact) coverage *= min(1.0, water.beadMask + water.dampTrace + water.contactShadow);
    fragColor = vec4(color * coverage, coverage);
}
