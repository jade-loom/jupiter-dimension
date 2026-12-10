#version 150

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;

in vec2 cloudUv;
in vec3 surfaceNormal;
in vec4 vertexColor;

out vec4 fragColor;

void main() {
    vec3 surface = normalize(surfaceNormal);
    vec3 sun = normalize(vec3(-0.49, -0.37, 0.79));
    float diffuse = max(dot(surface, sun), 0.0);
    float limb = pow(1.0 - clamp(abs(surface.z), 0.0, 1.0), 3.2);
    vec3 clouds = texture(Sampler0, cloudUv).rgb;
    vec3 litClouds = clouds * (0.32 + 0.76 * pow(diffuse, 0.84));
    vec3 atmosphere = vec3(1.0, 0.70, 0.40) * limb * (0.10 + 0.20 * diffuse);
    fragColor = vec4(litClouds + atmosphere, 1.0) * vertexColor * ColorModulator;
}
