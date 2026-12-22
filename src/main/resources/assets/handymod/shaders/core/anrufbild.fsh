#version 330

// Kamerabild fuer Videoanrufe: Mitte des Bildschirms im Hochformat 9:16, verkleinert. Vier Proben je Pixel, damit
// beim Verkleinern nichts flimmert.

uniform sampler2D InSampler;

in vec2 texCoord;

out vec4 fragColor;

void main() {
    vec2 g = vec2(textureSize(InSampler, 0));
    float h = g.y * 0.92;
    float b = h * 9.0 / 16.0;
    if (b > g.x) {
        b = g.x;
        h = b * 16.0 / 9.0;
    }
    vec2 teil = vec2(b, h) / g;
    vec2 uv = 0.5 + (texCoord - 0.5) * teil;
    vec2 d = vec2(dFdx(uv.x), dFdy(uv.y)) * 0.25;
    vec3 f = texture(InSampler, uv + vec2(-d.x, -d.y)).rgb + texture(InSampler, uv + vec2(d.x, -d.y)).rgb
           + texture(InSampler, uv + vec2(-d.x, d.y)).rgb + texture(InSampler, uv + vec2(d.x, d.y)).rgb;
    fragColor = vec4(f * 0.25, 1.0);
}
