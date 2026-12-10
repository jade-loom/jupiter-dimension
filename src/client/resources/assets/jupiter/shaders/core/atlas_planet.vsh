#version 150

in vec3 Position;
in vec2 UV0;
in vec4 Color;
in vec3 Normal;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

out vec2 cloudUv;
out vec3 surfaceNormal;
out vec4 vertexColor;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    cloudUv = UV0;
    surfaceNormal = mat3(ModelViewMat) * Normal;
    vertexColor = Color;
}
