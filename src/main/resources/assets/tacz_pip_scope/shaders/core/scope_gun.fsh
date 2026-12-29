#version 150
uniform sampler2D Sampler0;
uniform vec2 GunBlurStep;
uniform float GunLod;
uniform float GunOpacity;
in vec2 texCoord0;
out vec4 fragColor;
void main() {
    if (GunBlurStep.x > 0.0) {
        // Binomial kernel over prefiltered, premultiplied RGBA.
        const float weights[5] = float[5](1.0, 4.0, 6.0, 4.0, 1.0);
        vec4 sum = vec4(0.0);
        for (int x = -2; x <= 2; x++) for (int y = -2; y <= 2; y++) {
            vec2 uv = texCoord0 + vec2(x, y) * GunBlurStep;
            sum += textureLod(Sampler0, clamp(uv, 0.0, 1.0), GunLod) * weights[x+2] * weights[y+2];
        }
        fragColor = sum / 256.0;
    } else {
        fragColor = textureLod(Sampler0, texCoord0, 0.0);
    }
    fragColor *= GunOpacity;
    if (fragColor.a <= 0.0) discard;
}
