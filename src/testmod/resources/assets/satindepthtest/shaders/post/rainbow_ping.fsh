#version 330

// The main texture
uniform sampler2D InSampler;
// The depth map, swapped out by Satin for a frozen copy of the scene depth
uniform sampler2D DepthSampler;

layout(std140) uniform PingConfig {
    // The magic matrix to get world coordinates from pixel ones
    mat4 InverseTransformMatrix;
    // The size of the viewport (typically, [0, 0, 1080, 720])
    vec4 ViewPort;
    // Position of the camera
    vec3 CameraPosition;
    // Position of the center of the ping effect
    vec3 Center;
    // Time in seconds (+ tick delta)
    float STime;
};

in vec2 texCoord;

out vec4 fragColor;

vec4 CalcEyeFromWindow(in float depth) {
    // derived from https://www.khronos.org/opengl/wiki/Compute_eye_space_from_window_space
    // ndc = Normalized Device Coordinates
    vec3 ndcPos;
    ndcPos.xy = ((2.0 * gl_FragCoord.xy) - (2.0 * ViewPort.xy)) / (ViewPort.zw) - 1.0;
    ndcPos.z = 2.0 * depth - 1.0;
    vec4 clipPos = vec4(ndcPos, 1.0);
    vec4 homogeneous = InverseTransformMatrix * clipPos;
    return vec4(homogeneous.xyz / homogeneous.w, homogeneous.w);
}

void main() {
    vec4 tex = texture(InSampler, texCoord);

    // The screen quad covers the whole viewport, so its texture coordinates are the viewport ones
    float sceneDepth = texture(DepthSampler, texCoord).x;
    vec3 pixelPosition = CalcEyeFromWindow(sceneDepth).xyz + CameraPosition;

    // Ping effect: color pixels that are some distance away from the center
    float d = distance(pixelPosition, Center);
    d /= mod(STime, 20.0); // Scale the world to make the ping diffuse over time
    vec3 rainbow = vec3(sin(STime), cos(STime), sin(STime + 1.0)) * smoothstep(2.0, 3.0, d) * smoothstep(4.0, 3.0, d);

    fragColor = vec4(tex.rgb + pow(rainbow, vec3(3.0)), 1.0);
}
