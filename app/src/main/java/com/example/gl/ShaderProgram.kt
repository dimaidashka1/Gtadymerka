package com.example.gl

import android.opengl.GLES20
import android.util.Log

/**
 * GLSL ES 1.00 compatible cinematic shader program with automatic fallback shader
 * so the game renders safely on every Android GPU and emulator without crashing.
 */
class ShaderProgram {
    var programId: Int = 0
        private set

    var aPosition = -1
    var aNormal = -1
    var aTexCoord = -1

    var uMvpMatrix = -1
    var uModelMatrix = -1
    var uColor = -1
    var uUseTexture = -1
    var uTexture = -1
    var uLightDir = -1
    var uSkyAmbient = -1
    var uGroundAmbient = -1
    var uLightColor = -1
    var uFogColor = -1
    var uFogHorizonColor = -1
    var uFogStart = -1
    var uFogEnd = -1
    var uCameraPos = -1
    var uUnlit = -1
    var uShaderMode = -1
    var uTime = -1
    var uSpecular = -1
    var uNightFactor = -1
    var uUvScale = -1
    var uUvOffset = -1

    private val vertexSrc = """
        uniform mat4 uMvpMatrix;
        uniform mat4 uModelMatrix;
        uniform vec2 uUvScale;
        uniform vec2 uUvOffset;
        attribute vec3 aPosition;
        attribute vec3 aNormal;
        attribute vec2 aTexCoord;
        varying vec3 vNormal;
        varying vec2 vTexCoord;
        varying vec3 vWorldPos;
        void main() {
            vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
            vWorldPos = worldPos.xyz;
            vec3 rn = (uModelMatrix * vec4(aNormal, 0.0)).xyz;
            float nlen = length(rn);
            vNormal = (nlen > 0.0001) ? (rn / nlen) : vec3(0.0, 1.0, 0.0);
            vTexCoord = aTexCoord * uUvScale + uUvOffset;
            gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
        }
    """.trimIndent()

    private val fragmentSrc = """
        #ifdef GL_FRAGMENT_PRECISION_HIGH
        precision highp float;
        #else
        precision mediump float;
        #endif
        varying vec3 vNormal;
        varying vec2 vTexCoord;
        varying vec3 vWorldPos;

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

        vec3 safeNorm(vec3 v, vec3 fallback) {
            float l = length(v);
            return (l > 0.0001) ? (v / l) : fallback;
        }

        void main() {
            vec3 lightDir = safeNorm(uLightDir, vec3(0.4, 0.8, 0.3));
            vec3 viewVec = uCameraPos - vWorldPos;
            float dist = length(viewVec);
            vec3 viewDir = (dist > 0.001) ? (viewVec / dist) : vec3(0.0, 0.0, 1.0);

            // Mode 4: Procedural sky dome with sun/moon disc, soft clouds & night stars
            if (uShaderMode > 3.5 && uShaderMode < 4.5) {
                vec3 dir = safeNorm(vWorldPos - uCameraPos, vec3(0.0, 1.0, 0.0));
                float h = clamp(dir.y * 1.4, 0.0, 1.0);
                vec3 skyCol = mix(uFogHorizonColor, uFogColor, pow(max(h, 0.0001), 0.58));
                float sunDot = max(dot(dir, lightDir), 0.0);
                float sunHalo = pow(max(sunDot, 0.0001), 10.0) * 0.42;
                float sunDisc = smoothstep(0.992, 0.997, sunDot) * 1.2;
                vec3 sunTint = mix(vec3(1.0, 0.85, 0.55), vec3(0.82, 0.9, 1.0), uNightFactor);
                skyCol += sunTint * (sunHalo + sunDisc);
                float cloudWave = sin(dir.x * 11.0 + uTime * 0.08) * cos(dir.z * 9.0 - uTime * 0.05);
                float clouds = smoothstep(0.42, 0.78, cloudWave) * smoothstep(0.08, 0.45, dir.y) * (1.0 - uNightFactor * 0.85);
                skyCol = mix(skyCol, mix(vec3(1.0, 0.94, 0.88), uFogHorizonColor, 0.3), clouds * 0.32);
                if (uNightFactor > 0.4 && dir.y > 0.12) {
                    float starGrid = sin(dir.x * 180.0) * sin(dir.y * 190.0) * sin(dir.z * 170.0);
                    float star = smoothstep(0.94, 0.99, starGrid) * (0.65 + 0.35 * sin(uTime * 3.0 + dir.x * 20.0));
                    skyCol += vec3(0.9, 0.94, 1.0) * star * uNightFactor;
                }
                gl_FragColor = vec4(skyCol, 1.0);
                return;
            }

            vec2 uv = vTexCoord;
            vec3 n = safeNorm(vNormal, vec3(0.0, 1.0, 0.0));

            // Mode 1: Animated water waves
            if (uShaderMode > 0.5 && uShaderMode < 1.5) {
                float w1 = sin(vWorldPos.x * 0.55 + uTime * 2.1);
                float w2 = cos(vWorldPos.z * 0.65 - uTime * 1.7);
                uv += vec2(w1 * 0.025 + uTime * 0.012, w2 * 0.025);
                n = safeNorm(vec3(w1 * 0.14, 1.0, w2 * 0.14), vec3(0.0, 1.0, 0.0));
            }

            vec4 baseColor = uColor;
            if (uUseTexture > 0.5) {
                baseColor = texture2D(uTexture, uv) * uColor;
            }
            // Mode 5: Golden Ukrainian wheat field waving gently in the wind
            if (uShaderMode > 4.5) {
                float wheatWave = sin(vWorldPos.x * 0.18 + vWorldPos.z * 0.12 + uTime * 2.2) * 0.5 + 0.5;
                baseColor.rgb = mix(vec3(0.76, 0.58, 0.14), vec3(0.98, 0.84, 0.28), wheatWave);
            }
            if (baseColor.a < 0.05) discard;

            vec3 finalRgb = baseColor.rgb;
            if (uUnlit < 0.5) {
                float hemi = clamp(n.y * 0.5 + 0.5, 0.0, 1.0);
                vec3 ambient = mix(uGroundAmbient, uSkyAmbient, hemi);
                float ndotl = dot(n, lightDir);
                float diff = max(ndotl * 0.75 + 0.25, 0.0) * smoothstep(-0.35, 0.2, ndotl);

                vec3 halfVec = safeNorm(lightDir + viewDir, vec3(0.0, 1.0, 0.0));
                float ndoth = max(dot(n, halfVec), 0.0);
                float shininess = (uShaderMode > 1.5 && uShaderMode < 2.5) ? 48.0 : 22.0;
                float specStrength = uSpecular;
                if (uShaderMode > 0.5 && uShaderMode < 1.5) {
                    shininess = 64.0;
                    specStrength = 0.85;
                }
                float spec = pow(max(ndoth, 0.0001), shininess) * specStrength;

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

                if (uShaderMode > 2.5 && uShaderMode < 3.5 && uNightFactor > 0.15) {
                    float warmMask = smoothstep(0.55, 0.85, baseColor.r) * smoothstep(0.45, 0.8, baseColor.g);
                    finalRgb += vec3(1.0, 0.78, 0.36) * warmMask * uNightFactor * 0.65;
                }
            } else {
                finalRgb = baseColor.rgb * 1.04;
            }

            float fogLinear = clamp((dist - uFogStart) / max(uFogEnd - uFogStart, 1.0), 0.0, 1.0);
            float fogFactor = fogLinear * fogLinear * (3.0 - 2.0 * fogLinear);
            vec3 fogTarget = mix(uFogColor, uFogHorizonColor, 0.72);
            vec3 fogged = mix(finalRgb, fogTarget, fogFactor * (1.0 - uUnlit * 0.55));
            gl_FragColor = vec4(fogged, baseColor.a);
        }
    """.trimIndent()

    // Guaranteed simple fallback shader for very old / restricted GPUs
    private val fallbackVertexSrc = """
        uniform mat4 uMvpMatrix;
        attribute vec3 aPosition;
        attribute vec2 aTexCoord;
        varying vec2 vTexCoord;
        void main() {
            vTexCoord = aTexCoord;
            gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
        }
    """.trimIndent()

    private val fallbackFragmentSrc = """
        precision mediump float;
        varying vec2 vTexCoord;
        uniform vec4 uColor;
        uniform float uUseTexture;
        uniform sampler2D uTexture;
        void main() {
            vec4 col = (uUseTexture > 0.5) ? (texture2D(uTexture, vTexCoord) * uColor) : uColor;
            if (col.a < 0.05) discard;
            gl_FragColor = col;
        }
    """.trimIndent()

    fun init() {
        programId = linkProgram(vertexSrc, fragmentSrc)
        if (programId == 0) {
            Log.w("ShaderProgram", "Main shader failed, falling back to basic GLES 2.0 shader")
            programId = linkProgram(fallbackVertexSrc, fallbackFragmentSrc)
        }
        if (programId == 0) return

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
        uUvScale = GLES20.glGetUniformLocation(programId, "uUvScale")
        uUvOffset = GLES20.glGetUniformLocation(programId, "uUvOffset")
    }

    private fun linkProgram(vsSrc: String, fsSrc: String): Int {
        val vs = compile(GLES20.GL_VERTEX_SHADER, vsSrc)
        val fs = compile(GLES20.GL_FRAGMENT_SHADER, fsSrc)
        if (vs == 0 || fs == 0) return 0
        val prog = GLES20.glCreateProgram()
        if (prog == 0) return 0
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)

        val linkStatus = IntArray(1)
        GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, linkStatus, 0)
        if (linkStatus[0] == 0) {
            Log.e("ShaderProgram", "Link error: " + GLES20.glGetProgramInfoLog(prog))
            GLES20.glDeleteProgram(prog)
            return 0
        }
        return prog
    }

    private fun compile(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        if (shader == 0) return 0
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        val compiled = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] == 0) {
            Log.e("ShaderProgram", "Compile error ($type): " + GLES20.glGetShaderInfoLog(shader))
            GLES20.glDeleteShader(shader)
            return 0
        }
        return shader
    }

    // Frame-level GL state cache to avoid redundant uniform/texture/blend calls
    var lastBoundMesh: MeshBuffer? = null
    var lastTextureId: Int = -1
    var lastUseTexture: Float = -1f
    var lastUnlit: Float = -1f
    var lastShaderMode: Float = -1f
    var lastSpecular: Float = -1f
    var lastUvScaleX: Float = Float.NaN
    var lastUvScaleY: Float = Float.NaN
    var lastUvOffsetX: Float = Float.NaN
    var lastUvOffsetY: Float = Float.NaN
    var blendEnabled: Boolean = false

    fun use() {
        if (programId == 0) return
        GLES20.glUseProgram(programId)
        if (aPosition >= 0) GLES20.glEnableVertexAttribArray(aPosition)
        if (aNormal >= 0) GLES20.glEnableVertexAttribArray(aNormal)
        if (aTexCoord >= 0) GLES20.glEnableVertexAttribArray(aTexCoord)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        set1i(uTexture, 0)

        lastBoundMesh = null
        lastTextureId = -1
        lastUseTexture = -1f
        lastUnlit = -1f
        lastShaderMode = -1f
        lastSpecular = -1f
        lastUvScaleX = Float.NaN
        lastUvScaleY = Float.NaN
        lastUvOffsetX = Float.NaN
        lastUvOffsetY = Float.NaN
        GLES20.glDisable(GLES20.GL_BLEND)
        blendEnabled = false
    }

    fun setBlend(enable: Boolean) {
        if (blendEnabled != enable) {
            blendEnabled = enable
            if (enable) GLES20.glEnable(GLES20.GL_BLEND) else GLES20.glDisable(GLES20.GL_BLEND)
        }
    }

    fun set1f(loc: Int, v: Float) {
        if (loc >= 0) GLES20.glUniform1f(loc, v)
    }

    fun set1i(loc: Int, v: Int) {
        if (loc >= 0) GLES20.glUniform1i(loc, v)
    }

    fun set2f(loc: Int, x: Float, y: Float) {
        if (loc >= 0) GLES20.glUniform2f(loc, x, y)
    }

    fun set3f(loc: Int, x: Float, y: Float, z: Float) {
        if (loc >= 0) GLES20.glUniform3f(loc, x, y, z)
    }

    fun set4f(loc: Int, x: Float, y: Float, z: Float, w: Float) {
        if (loc >= 0) GLES20.glUniform4f(loc, x, y, z, w)
    }

    fun setMat4(loc: Int, m: FloatArray) {
        if (loc >= 0) GLES20.glUniformMatrix4fv(loc, 1, false, m, 0)
    }
}
