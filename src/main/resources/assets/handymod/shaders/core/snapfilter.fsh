#version 330

// Kamerafilter des Messengers. FILTER kommt als #define; vertexColor.r = Zeit (0..1, für Wellen),
// vertexColor.a = Deckkraft. Muss zu Filter.java (CPU-Fassung für das gespeicherte Foto) passen.

layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};

uniform sampler2D Sampler0;

in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

float hell(vec3 c) {
    return dot(c, vec3(0.299, 0.587, 0.114));
}

void main() {
    vec2 uv = texCoord0;
    vec2 groesse = vec2(textureSize(Sampler0, 0));
#if FILTER == 6
    float zeit = vertexColor.r * 6.2831853;
    uv.x += sin(uv.y * 40.0 + zeit) * 0.004;
    uv.y += cos(uv.x * 30.0 + zeit) * 0.003;
#endif
#if FILTER == 9
    float block = max(4.0, floor(groesse.y / 90.0));
    uv = (floor(uv * groesse / block) + 0.5) * block / groesse;
#endif
    vec3 c = texture(Sampler0, uv).rgb;
    float l = hell(c);
#if FILTER == 1
    c = vec3(l);
#elif FILTER == 2
    c = vec3(dot(c, vec3(0.393, 0.769, 0.189)), dot(c, vec3(0.349, 0.686, 0.168)), dot(c, vec3(0.272, 0.534, 0.131)));
#elif FILTER == 3
    c = c * vec3(1.12, 1.0, 0.82) + 0.03;
#elif FILTER == 4
    c = c * vec3(0.85, 1.0, 1.18);
#elif FILTER == 5
    c = mix(vec3(l), c, 1.9);
    c = (c - 0.5) * 1.25 + 0.5;
#elif FILTER == 6
    c = c * vec3(0.55, 0.85, 1.1) + vec3(0.0, 0.05, 0.12);
#elif FILTER == 7
    c = mix(c, vec3(l * 1.5 + 0.1, l * 0.75, l * 0.35), 0.75);
#elif FILTER == 8
    float n = hell(sqrt(clamp(c, 0.0, 1.0)));
    c = vec3(n * 0.45, n * 1.2, n * 0.45);
#elif FILTER == 9
    c = floor(clamp(c, 0.0, 1.0) * 4.0 + 0.5) / 4.0;
#endif
    fragColor = vec4(clamp(c, 0.0, 1.0), vertexColor.a) * ColorModulator;
}
