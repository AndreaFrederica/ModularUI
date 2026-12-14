#version 120
uniform sampler2D image;
uniform vec2 texel;
uniform vec4 bounds;
uniform vec2 axis;
uniform int effect;
uniform float amount;

vec4 sampleAt(vec2 p) {
    if (any(lessThan(p, bounds.xy)) || any(greaterThanEqual(p, bounds.zw))) return vec4(0.0);
    return texture2D(image, p * texel);
}
void main() {
    vec2 p = gl_FragCoord.xy;
    vec4 src = sampleAt(p);
    if (effect == 0) {
        // Two separable Gaussian passes in premultiplied space.
        vec4 sum = src;
        float weight = 1.0;
        float stepSize = max(1.0, ceil(amount * 3.0 / 32.0));
        for (int i = 1; i <= 32; i++) {
            float x = float(i) * stepSize;
            if (x > ceil(3.0 * amount)) break;
            float k = exp(-0.5 * x * x / (amount * amount));
            sum += k * (sampleAt(p - axis * x) + sampleAt(p + axis * x));
            weight += 2.0 * k;
        }
        gl_FragColor = sum / weight;
        return;
    }
    if (effect == 8) { gl_FragColor = src * amount; return; }
    vec3 c = src.rgb / max(src.a, 0.00001);
    float l = dot(c, vec3(0.2126, 0.7152, 0.0722));
    if (effect == 1) c *= amount;
    if (effect == 2) c = (c - 0.5) * amount + 0.5;
    if (effect == 3) c = mix(c, vec3(l), amount);
    if (effect == 4) c = mix(vec3(l), c, amount);
    if (effect == 5) c = mix(c, 1.0 - c, amount);
    if (effect == 6) c = mix(c, mat3(0.393,0.349,0.272, 0.769,0.686,0.534, 0.189,0.168,0.131) * c, amount);
    if (effect == 7) {
        vec3 d = mat3(-0.213,0.143,-0.787, -0.715,0.140,0.715, 0.928,-0.283,0.072) * c;
        c = vec3(l) + (c - vec3(l)) * cos(amount) + d * sin(amount);
    }
    gl_FragColor = vec4(clamp(c, 0.0, 1.0) * src.a, src.a);
}
