package com.example.gl

import android.opengl.GLES20
import android.util.Log

/**
 * GLSL ES 1.00 compatible cinematic shader program supporting:
 * - Hemisphere sky/ground ambient lighting
 * - Directional sunlight with Blinn-Phong specular highlights
 * - Fresnel rim lighting & car clearcoat gloss (mode = 2)
 * - Animated water waves with sun sparkles & sky reflection (mode = 1)
 * - Night-glow emissive windows & signs (mode = 3)
 * - Distance atmospheric horizon fog + procedural sky dome (mode = 4)
 */
class ShaderProgram {
    var programId: Int = 0
        private set

    var aPosition = 0
    var aNormal = 0
    var aTexCoord = 0

    var uMvpMatrix = 0
    var uModelMatrix = 0
    var uColor = 0
    var uUseTexture = 0
    var uTexture = 0
    var uLightDir = 0
    var uSkyAmbient = 0
    var uGroundAmbient = 0
    var uLightColor = 0
    var uFogColor = 0
    var uFogHorizonColor = 0
    var uFogStart = 0
    var uFogEnd = 0
    var uCameraPos = 0
    var uUnlit = 0
    var uShaderMode = 0
    var uTime = 0
    var uSpecular = 0
    var uNightFactor = 0

    private val vertexSrc = """
        uniform mat4 uMvpMatrix;
        uniform mat4 uModelMatrix;
        attribute vec3 aPosition;
        attribute vec3 aNormal;
        attribute vec2 aTexCoord;
        varying vec3 vNormal;
        varying vec2 vTexCoord;
        varying vec3 vWorldPos;
        varying vec3 vLocalPos;
        void main() {
            vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
            vWorldPos = worldPos.xyz;
            vLocalPos = aPosition;
            // GLSL ES 1.00 safe normal transform (avoids mat3(mat4) driver failures)
            vNormal = normalize((uModelMatrix * vec4(aNormal, 0.0)).xyz);
            vTexCoord = aTexCoord;
            gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
        }
    """.trimIndent()

    private val fragmentSrc = """
        precision mediump float;
        varying vec3 vNormal;
        varying vec2 vTexCoord;
        varying vec3 vWorldPos;
        varying vec3 vLocalPos;

        uniform vec4 uColor;
        uniform float uUseTexture;
        uniform sampler2D uTexture;
        uniform vec3 uLightDir;
        uniform vec3 uSkyAmbient;
        uniform vec3 uGroundAmbient;
        uniform vec3 uLightColor;
        uniform vec3 uFogColor;
        uniform vec3 uFogHorizonColor;
        uniform float uFogStart;
        uniform float uFogEnd;
        uniform vec3 uCameraPos;
        uniform float uUnlit;
        uniform float uShaderMode;
        uniform float uTime;
        uniform float uSpecular;
        uniform float uNightFactor;

        void main() {
            vec3 lightDir = normalize(uLightDir);
            vec3 viewVec = uCameraPos - vWorldPos;
            float dist = length(viewVec);
            vec3 viewDir = viewVec / max(dist, 0.001);

            // Mode 4: Procedural atmospheric sky gradient dome with glowing sun/moon disc
            if (uShaderMode > 3.5) {
                vec3 dir = normalize(vWorldPos - uCameraPos);
                float h = clamp(dir.y * 1.4, 0.0, 1.0);
                vec3 skyCol = mix(uFogHorizonColor, uFogColor, pow(max(h, 0.0001), 0.58));
                float sunDot = max(dot(dir, lightDir), 0.0);
                float sunHalo = pow(max(sunDot, 0.0001), 10.0) * 0.42;
                float sunDisc = smoothstep(0.992, 0.997, sunDot) * 1.2;
                vec3 sunTint = mix(vec3(1.0, 0.85, 0.55), vec3(0.82, 0.9, 1.0), uNightFactor);
                skyCol += sunTint * (sunHalo + sunDisc);
                // Soft subtle clouds in daytime/sunset
                float cloudWave = sin(dir.x * 11.0 + uTime * 0.08) * cos(dir.z * 9.0 - uTime * 0.05);
                float clouds = smoothstep(0.42, 0.78, cloudWave) * smoothstep(0.08, 0.45, dir.y) * (1.0 - uNightFactor * 0.85);
                skyCol = mix(skyCol, mix(vec3(1.0, 0.94, 0.88), uFogHorizonColor, 0.3), clouds * 0.32);
                // Twinkling stars at night
                if (uNightFactor > 0.4 && dir.y > 0.12) {
                    float starGrid = sin(dir.x * 180.0) * sin(dir.y * 190.0) * sin(dir.z * 170.0);
                    float star = smoothstep(0.94, 0.99, starGrid) * (0.65 + 0.35 * sin(uTime * 3.0 + dir.x * 20.0));
                    skyCol += vec3(0.9, 0.94, 1.0) * star * uNightFactor;
                }
                gl_FragColor = vec4(skyCol, 1.0);
                return;
            }

            vec2 uv = vTexCoord;
            vec3 n = normalize(vNormal);

            // Mode 1: Animated water wave UVs & dynamic surface normal ripple
            if (uShaderMode > 0.5 && uShaderMode < 1.5) {
                float w1 = sin(vWorldPos.x * 0.55 + uTime * 2.1);
                float w2 = cos(vWorldPos.z * 0.65 - uTime * 1.7);
                uv += vec2(w1 * 0.025 + uTime * 0.012, w2 * 0.025);
                n = normalize(vec3(w1 * 0.14, 1.0, w2 * 0.14));
            }

            // Mode 5: Golden Ukrainian wheat field waving gently in the wind
            float wheatWave = 0.0;
            if (uShaderMode > 4.5) {
                wheatWave = sin(vWorldPos.x * 0.18 + vWorldPos.z * 0.12 + uTime * 2.2) * 0.5 + 0.5;
            }

            vec4 baseColor = uColor;
            if (uUseTexture > 0.5) {
                baseColor = texture2D(uTexture, uv) * uColor;
            }
            if (uShaderMode > 4.5) {
                baseColor.rgb = mix(vec3(0.76, 0.58, 0.14), vec3(0.98, 0.84, 0.28), wheatWave);
            }
            if (baseColor.a < 0.05) discard;

            vec3 finalRgb = baseColor.rgb;
            if (uUnlit < 0.5) {
                // Hemisphere ambient (sky from +Y, soft ground bounce from -Y)
                float hemi = clamp(n.y * 0.5 + 0.5, 0.0, 1.0);
                vec3 ambient = mix(uGroundAmbient, uSkyAmbient, hemi);

                // Smooth wrap diffuse so shadows are rich and readable
                float ndotl = dot(n, lightDir);
                float diff = max(ndotl * 0.75 + 0.25, 0.0) * smoothstep(-0.35, 0.2, ndotl);

                // Blinn-Phong specular highlight
                vec3 halfVec = normalize(lightDir + viewDir);
                float ndoth = max(dot(n, halfVec), 0.0);
                float shininess = (uShaderMode > 1.5 && uShaderMode < 2.5) ? 48.0 : 22.0;
                float specStrength = uSpecular;
                if (uShaderMode > 0.5 && uShaderMode < 1.5) {
                    shininess = 64.0;
                    specStrength = 0.85;
                }
                float spec = pow(max(ndoth, 0.0001), shininess) * specStrength;

                // Subtle Fresnel reflection for cars (mode 2) and water (mode 1)
                float fresnel = pow(max(1.0 - max(dot(n, viewDir), 0.0), 0.0001), 3.0);
                vec3 reflTint = vec3(0.0);
                if (uShaderMode > 0.5 && uShaderMode < 1.5) {
                    reflTint = uFogHorizonColor * (fresnel * 0.65);
                } else if (uShaderMode > 1.5 && uShaderMode < 2.5) {
                    reflTint = mix(uFogHorizonColor, uLightColor, 0.35) * (fresnel * 0.42);
                } else {
                    reflTint = uLightColor * (fresnel * 0.1);
                }

                finalRgb = baseColor.rgb * (ambient + uLightColor * diff) + uLightColor * spec + reflTint;

                // Mode 3: Warm glowing windows at night when yellow/blue glass pops
                if (uShaderMode > 2.5 && uShaderMode < 3.5 && uNightFactor > 0.15) {
                    float warmMask = smoothstep(0.55, 0.85, baseColor.r) * smoothstep(0.45, 0.8, baseColor.g);
                    finalRgb += vec3(1.0, 0.78, 0.36) * warmMask * uNightFactor * 0.65;
                }
            } else {
                // Keep unlit signage slightly warmer & crisp
                finalRgb = baseColor.rgb * 1.04;
            }

            // Soft horizon-tinted exponential distance fog
            float fogLinear = clamp((dist - uFogStart) / max(uFogEnd - uFogStart, 1.0), 0.0, 1.0);
            float fogFactor = fogLinear * fogLinear * (3.0 - 2.0 * fogLinear);
            vec3 fogTarget = mix(uFogColor, uFogHorizonColor, 0.72);
            vec3 fogged = mix(finalRgb, fogTarget, fogFactor * (1.0 - uUnlit * 0.55));
            gl_FragColor = vec4(fogged, baseColor.a);
        }
    """.trimIndent()

    fun init() {
        val vs = compile(GLES20.GL_VERTEX_SHADER, vertexSrc)
        val fs = compile(GLES20.GL_FRAGMENT_SHADER, fragmentSrc)
        programId = GLES20.glCreateProgram()
        GLES20.glAttachShader(programId, vs)
        GLES20.glAttachShader(programId, fs)
        GLES20.glLinkProgram(programId)

        val linkStatus = IntArray(1)
        GLES20.glGetProgramiv(programId, GLES20.GL_LINK_STATUS, linkStatus, 0)
        if (linkStatus[0] == 0) {
            Log.e("ShaderProgram", "Link error: " + GLES20.glGetProgramInfoLog(programId))
        }

        aPosition = GLES20.glGetAttribLocation(programId, "aPosition")
        aNormal = GLES20.glGetAttribLocation(programId, "aNormal")
        aTexCoord = GLES20.glGetAttribLocation(programId, "aTexCoord")

        uMvpMatrix = GLES20.glGetUniformLocation(programId, "uMvpMatrix")
        uModelMatrix = GLES20.glGetUniformLocation(programId, "uModelMatrix")
        uColor = GLES20.glGetUniformLocation(programId, "uColor")
        uUseTexture = GLES20.glGetUniformLocation(programId, "uUseTexture")
        uTexture = GLES20.glGetUniformLocation(programId, "uTexture")
        uLightDir = GLES20.glGetUniformLocation(programId, "uLightDir")
        uSkyAmbient = GLES20.glGetUniformLocation(programId, "uSkyAmbient")
        uGroundAmbient = GLES20.glGetUniformLocation(programId, "uGroundAmbient")
        uLightColor = GLES20.glGetUniformLocation(programId, "uLightColor")
        uFogColor = GLES20.glGetUniformLocation(programId, "uFogColor")
        uFogHorizonColor = GLES20.glGetUniformLocation(programId, "uFogHorizonColor")
        uFogStart = GLES20.glGetUniformLocation(programId, "uFogStart")
        uFogEnd = GLES20.glGetUniformLocation(programId, "uFogEnd")
        uCameraPos = GLES20.glGetUniformLocation(programId, "uCameraPos")
        uUnlit = GLES20.glGetUniformLocation(programId, "uUnlit")
        uShaderMode = GLES20.glGetUniformLocation(programId, "uShaderMode")
        uTime = GLES20.glGetUniformLocation(programId, "uTime")
        uSpecular = GLES20.glGetUniformLocation(programId, "uSpecular")
        uNightFactor = GLES20.glGetUniformLocation(programId, "uNightFactor")
    }

    private fun compile(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        val compiled = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] == 0) {
            Log.e("ShaderProgram", "Compile error ($type): " + GLES20.glGetShaderInfoLog(shader))
        }
        return shader
    }

    fun use() {
        GLES20.glUseProgram(programId)
    }
}
