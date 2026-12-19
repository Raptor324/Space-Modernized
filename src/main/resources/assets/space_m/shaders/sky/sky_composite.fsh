#version 150

uniform sampler2D uSkyTex;
uniform sampler2D uDepthTex;
uniform sampler2D uDhDepthTex;
uniform int uHasDhDepth;
uniform vec2 uScreenSize;

out vec4 fragColor;

void main() {
    vec2 uv = gl_FragCoord.xy / uScreenSize;
    float depth = texture(uDepthTex, uv).r;
    if (depth < 0.999999) discard;
    if (uHasDhDepth != 0) {
        float dhDepth = texture(uDhDepthTex, uv).r;
        if (dhDepth < 0.999999 && dhDepth > 0.0) discard;
    }

    vec4 sky = texture(uSkyTex, uv);

    // 2-ring optical bloom / atmospheric scattering halo around stars, moons, planets, and black hole
    float pxScale = max(uScreenSize.y / 1080.0, 1.0);
    vec2 px = pxScale / uScreenSize;
    vec3 ring1 = (
        texture(uSkyTex, uv + vec2( 2.2,  0.0) * px).rgb +
        texture(uSkyTex, uv + vec2(-2.2,  0.0) * px).rgb +
        texture(uSkyTex, uv + vec2( 0.0,  2.2) * px).rgb +
        texture(uSkyTex, uv + vec2( 0.0, -2.2) * px).rgb +
        texture(uSkyTex, uv + vec2( 1.6,  1.6) * px).rgb +
        texture(uSkyTex, uv + vec2(-1.6,  1.6) * px).rgb +
        texture(uSkyTex, uv + vec2( 1.6, -1.6) * px).rgb +
        texture(uSkyTex, uv + vec2(-1.6, -1.6) * px).rgb
    ) * 0.125;
    vec3 ring2 = (
        texture(uSkyTex, uv + vec2( 6.0,  0.0) * px).rgb +
        texture(uSkyTex, uv + vec2(-6.0,  0.0) * px).rgb +
        texture(uSkyTex, uv + vec2( 0.0,  6.0) * px).rgb +
        texture(uSkyTex, uv + vec2( 0.0, -6.0) * px).rgb +
        texture(uSkyTex, uv + vec2( 4.2,  4.2) * px).rgb +
        texture(uSkyTex, uv + vec2(-4.2,  4.2) * px).rgb +
        texture(uSkyTex, uv + vec2( 4.2, -4.2) * px).rgb +
        texture(uSkyTex, uv + vec2(-4.2, -4.2) * px).rgb
    ) * 0.125;

    vec3 bloom = ring1 * 0.28 + ring2 * 0.16;
    float skyLuma = dot(sky.rgb, vec3(0.299, 0.587, 0.114));
    float bloomLuma = dot(bloom, vec3(0.299, 0.587, 0.114));

    if (sky.a < 0.002 && skyLuma < 0.0005 && bloomLuma < 0.0015) discard;

    // Preserve pitch-black event horizon (surrounded by bright ring), softly blend dark moon/planet side into sky
    float isEventHorizon = step(0.85, sky.a) * (1.0 - smoothstep(0.01, 0.05, skyLuma)) * smoothstep(0.08, 0.22, bloomLuma);
    float darkSideBlend = mix(0.05, 1.0, smoothstep(0.015, 0.18, skyLuma));
    float outAlpha = sky.a * mix(darkSideBlend, 1.0, isEventHorizon);

    // Subtle local surface relief + highlight lift on lit lunar/planetary crescents
    vec3 detail = (sky.rgb - ring1) * 0.25 * smoothstep(0.05, 0.35, skyLuma);
    vec3 litSky = max(sky.rgb + detail, vec3(0.0)) * (1.0 + 0.32 * smoothstep(0.10, 0.75, skyLuma));
    vec3 outRgb = litSky + bloom * (1.0 - isEventHorizon);
    fragColor = vec4(outRgb, outAlpha);
}
