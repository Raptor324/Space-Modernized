#version 150

uniform sampler2D Sampler0;

in vec4 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

void main() {
    vec4 color = texture(Sampler0, texCoord0.xy) * vertexColor;
    if (color.a < 0.004) discard;
    fragColor = color;
}
