#version 330

uniform sampler2D MainSampler;
uniform sampler2D MainDepthSampler;

in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 MainSize;
    vec2 MainDepthSize;
};

layout(std140) uniform MotionBlurConfig {
    mat4 mvInverse;
    mat4 projInverse;
    mat4 prevModelView;
    mat4 prevProjection;
    vec4 cameraPos;
    vec4 prevCameraPos;
    vec4 paramsF;
    ivec3 paramsI;
};

out vec4 fragColor;

vec3 reproject(vec3 screen_pos, float useDepth) {
    vec3 ndc = screen_pos * 2.0 - 1.0;
    vec4 view_pos4 = projInverse * vec4(ndc, 1.0);
    vec3 view_pos = view_pos4.xyz / view_pos4.w;

    vec3 world_pos = (mvInverse * vec4(view_pos, 1.0)).xyz + (cameraPos.xyz - prevCameraPos.xyz);
    vec4 prev_proj = prevProjection * (prevModelView * vec4(world_pos, 1.0));

    return (prev_proj.xyz / prev_proj.w) * 0.5 + 0.5;
}

vec2 clampLength(vec2 velocity) {
    float lenSq = dot(velocity, velocity);
    return (lenSq > 0.16) ? velocity * (0.4 * inversesqrt(lenSq)) : velocity;
}

float noise(vec2 pos) {
    return fract(52.9829189 * fract(0.06711056 * pos.x + 0.00583715 * pos.y));
}

void main() {
    int blurAlgorithm = paramsI.x;
    int useDepth = paramsI.y;
    int motionBlurSamples = max(paramsI.z, 1);
    float BlendFactor = paramsF.x;

    ivec2 texel = ivec2(gl_FragCoord.xy);
    float depth = texelFetch(MainDepthSampler, texel, 0).x;

    vec2 velocity = texCoord - reproject(vec3(texCoord, useDepth == 1 ? depth : 1.0), float(useDepth)).xy;
    velocity = clampLength(velocity);

    float speed = length(velocity);
    int dynamicSamples = clamp(int(ceil(speed * float(motionBlurSamples))), 4, motionBlurSamples);

    vec2 baseStep = (BlendFactor * velocity) / float(dynamicSamples);
    vec3 color_sum = vec3(0.0);
    vec2 seed = texCoord * OutSize;
    float centerOffset = blurAlgorithm == 0 ? 0.0 : -(float(dynamicSamples) * 0.5);

    for (int i = 0; i < dynamicSamples; ++i) {
        float fi = float(i);
        float jitter = noise(seed + vec2(fi, fi * 1.4));
        vec2 pos = texCoord + (fi + centerOffset + jitter) * baseStep;
        vec3 color = texture(MainSampler, pos).rgb;
        color_sum += color * color;
    }

    vec3 outColor = sqrt(color_sum / float(dynamicSamples));
    fragColor = vec4(outColor, 1.0);
}
