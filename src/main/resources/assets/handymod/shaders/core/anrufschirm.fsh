#version 330

// Bildschirm teilen: das ganze Bild verkleinert auf 16:9. Ist das Fenster schmaler oder breiter, kommen schwarze Raender
// dazu, damit nichts fehlt. Vier Proben je Pixel gegen Flimmern.

uniform sampler2D InSampler;

in vec2 texCoord;

out vec4 fragColor;

void main() {
    vec2 g = vec2(textureSize(InSampler, 0));
    float v = g.x / g.y / (16.0 / 9.0);
    vec2 teil = v > 1.0 ? vec2(1.0, v) : vec2(1.0 / v, 1.0);
    vec2 uv = 0.5 + (texCoord - 0.5) * teil;
    vec2 d = vec2(dFdx(uv.x), dFdy(uv.y)) * 0.25;
    vec3 f = texture(InSampler, uv + vec2(-d.x, -d.y)).rgb + texture(InSampler, uv + vec2(d.x, -d.y)).rgb
           + texture(InSampler, uv + vec2(-d.x, d.y)).rgb + texture(InSampler, uv + vec2(d.x, d.y)).rgb;
    bool drin = all(greaterThanEqual(uv, vec2(0.0))) && all(lessThanEqual(uv, vec2(1.0)));
    fragColor = vec4(drin ? f * 0.25 : vec3(0.0), 1.0);
}
