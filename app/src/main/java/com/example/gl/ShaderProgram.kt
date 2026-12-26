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
    var uUltraMode = -1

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
        uniform float uUltraMode;

        vec3 safeNorm(vec3 v, vec3 fallback) {
            float l = length(v);
            return (l > 0.0001) ? (v / l) : fallback;
        }

        vec3 acesFilm(vec3 x) {
            vec3 cx = clamp(x, 0.0, 6.0);
            vec3 a = cx * (2.51 * cx + 0.03);
            vec3 b = cx * (2.43 * cx + 0.59) + 0.14;
            return clamp(a / max(b, vec3(0.0001)), 0.0, 1.0);
        }

        float hash21(vec2 p) {
            vec2 q = fract(p * vec2(123.34, 456.21));
            q += dot(q, q + 45.32);
            return fract(q.x * q.y);
        }

        void main() {
            bool ultra = (uUltraMode > 0.5);
            vec3 lightDir = safeNorm(uLightDir, vec3(0.4, 0.8, 0.3));
            vec3 viewVec = uCameraPos - vWorldPos;
            float dist = length(viewVec);
            vec3 viewDir = (dist > 0.001) ? (viewVec / dist) : vec3(0.0, 0.0, 1.0);

            // Mode 4: Procedural ultra sky dome with sun/moon disc, sunlit layered clouds & twinkling stars
            if (uShaderMode > 3.5 && uShaderMode < 4.5) {
                vec3 dir = safeNorm(vWorldPos - uCameraPos, vec3(0.0, 1.0, 0.0));
                float h = clamp(dir.y * 1.45, 0.0, 1.0);
                vec3 zenith = uFogColor * (ultra ? vec3(0.92, 0.96, 1.12) : vec3(1.0));
                vec3 skyCol = mix(uFogHorizonColor, zenith, pow(max(h, 0.0001), ultra ? 0.52 : 0.58));

                float sunDot = max(dot(dir, lightDir), 0.0);
                float sunHalo = pow(max(sunDot, 0.0001), ultra ? 4.5 : 10.0) * (ultra ? 0.72 : 0.42);
                float sunCore = pow(max(sunDot, 0.0001), 36.0) * (ultra ? 0.85 : 0.0);
                float sunDisc = smoothstep(0.991, 0.9965, sunDot) * (ultra ? 1.85 : 1.2);
                vec3 sunTint = mix(vec3(1.0, 0.84, 0.48), vec3(0.84, 0.92, 1.0), uNightFactor);
                skyCol += sunTint * (sunHalo + sunCore + sunDisc);

                // Ultra subtle horizon crepuscular band glow
                if (ultra) {
                    float horBand = exp(-abs(dir.y) * 6.5) * (0.35 + 0.65 * pow(max(sunDot, 0.0001), 2.5));
                    skyCol += mix(uFogHorizonColor, sunTint, 0.55) * horBand * (0.42 - uNightFactor * 0.25);
                }

                float w1 = sin(dir.x * 11.0 + uTime * 0.07) * cos(dir.z * 9.0 - uTime * 0.05);
                float w2 = ultra ? (sin(dir.x * 23.0 - dir.z * 17.0 + uTime * 0.11) * 0.46) : 0.0;
                float w3 = ultra ? (cos(dir.x * 37.0 + dir.z * 29.0 - uTime * 0.09) * 0.24) : 0.0;
                float clouds = smoothstep(0.32, 0.76, w1 + w2 + w3) * smoothstep(0.05, 0.42, dir.y) * (1.0 - uNightFactor * 0.82);
                vec3 cloudLit = mix(vec3(1.0, 0.94, 0.86), sunTint * 1.24, pow(max(sunDot, 0.0001), 2.8) * 0.75);
                skyCol = mix(skyCol, mix(cloudLit, uFogHorizonColor, 0.20), clouds * (ultra ? 0.52 : 0.32));

                if (uNightFactor > 0.32 && dir.y > 0.08) {
                    float starGrid = sin(dir.x * 185.0) * sin(dir.y * 195.0) * sin(dir.z * 175.0);
                    float star = smoothstep(0.93, 0.99, starGrid) * (0.65 + 0.35 * sin(uTime * 3.4 + dir.x * 22.0));
                    skyCol += vec3(0.92, 0.96, 1.0) * star * uNightFactor * (ultra ? 1.45 : 1.0);
                }
                if (ultra) {
                    skyCol = acesFilm(skyCol * 1.12);
                }
                gl_FragColor = vec4(skyCol, 1.0);
                return;
            }

            vec2 uv = vTexCoord;
            vec3 n = safeNorm(vNormal, vec3(0.0, 1.0, 0.0));

            // Mode 1: Animated water waves with ultra dual-octave ripples
            if (uShaderMode > 0.5 && uShaderMode < 1.5) {
                float w1 = sin(vWorldPos.x * 0.55 + uTime * 2.1);
                float w2 = cos(vWorldPos.z * 0.65 - uTime * 1.7);
                float w3 = ultra ? sin((vWorldPos.x + vWorldPos.z) * 1.35 + uTime * 3.0) * 0.48 : 0.0;
                uv += vec2((w1 + w3) * 0.028 + uTime * 0.012, (w2 - w3) * 0.028);
                n = safeNorm(vec3((w1 + w3) * 0.22, 1.0, (w2 - w3) * 0.22), vec3(0.0, 1.0, 0.0));
            }

            vec4 baseColor = uColor;
            if (uUseTexture > 0.5) {
                baseColor = texture2D(uTexture, uv) * uColor;
            }
            // Mode 5: Golden Ukrainian wheat field waving gently in the wind with backlit glow
            if (uShaderMode > 4.5) {
                float wheatWave = sin(vWorldPos.x * 0.18 + vWorldPos.z * 0.12 + uTime * 2.2) * 0.5 + 0.5;
                float fine = ultra ? (sin(vWorldPos.x * 1.4 - uTime * 3.1) * 0.10) : 0.0;
                baseColor.rgb = mix(vec3(0.74, 0.56, 0.12), vec3(1.0, 0.88, 0.30), clamp(wheatWave + fine, 0.0, 1.0));
            }
            if (baseColor.a < 0.05) discard;

            // Ultra micro-grain & crystalline winter frost glint sparkle on ground/road surfaces
            float frostGlint = 0.0;
            if (ultra && uUnlit < 0.5 && dist < 95.0 && abs(n.y) > 0.80 && uShaderMode < 0.5) {
                float g = hash21(floor(vWorldPos.xz * 3.2));
                float fade = 1.0 - dist / 95.0;
                baseColor.rgb = clamp(baseColor.rgb + vec3((g - 0.5) * 0.05 * fade), 0.0, 1.0);
                // Crisp sunlit ice/snow glint sparkles
                float lumaBase = dot(baseColor.rgb, vec3(0.3, 0.59, 0.11));
                float shimmer = sin(uTime * 3.8 + g * 50.0) * 0.5 + 0.5;
                if (lumaBase > 0.62 && g > 0.965) {
                    frostGlint = shimmer * 0.55 * fade * (1.0 - uNightFactor * 0.72);
                }
            }

            vec3 finalRgb = baseColor.rgb;
            if (uUnlit < 0.5) {
                float hemi = clamp(n.y * 0.5 + 0.5, 0.0, 1.0);
                // Grounded contact ambient occlusion near ground level in Ultra mode
                float groundAo = ultra ? mix(0.78, 1.0, clamp(vWorldPos.y / 0.85, 0.0, 1.0)) : 1.0;
                if (abs(n.y) > 0.9 && vWorldPos.y < 0.25) groundAo = 1.0;

                vec3 ambient = mix(uGroundAmbient, uSkyAmbient, hemi) * (ultra ? 1.08 : 1.0) * groundAo;
                float ndotl = dot(n, lightDir);
                float wrapDiff = max(ndotl * 0.72 + 0.28, 0.0);
                float diff = wrapDiff * smoothstep(-0.38, 0.22, ndotl);
                if (ultra) {
                    // Warm atmospheric bounce fill + crisp directional contrast
                    vec3 bounceDir = safeNorm(-lightDir + vec3(0.0, 0.55, 0.0), vec3(0.0, 1.0, 0.0));
                    float backLight = max(dot(n, bounceDir), 0.0);
                    ambient += uFogHorizonColor * backLight * 0.18;
                }

                vec3 halfVec = safeNorm(lightDir + viewDir, vec3(0.0, 1.0, 0.0));
                float ndoth = max(dot(n, halfVec), 0.0);
                float ndotv = max(dot(n, viewDir), 0.0);
                float isCarOrMetal = (uShaderMode > 1.5 && uShaderMode < 2.5) ? 1.0 : 0.0;
                float isWater = (uShaderMode > 0.5 && uShaderMode < 1.5) ? 1.0 : 0.0;

                float shininess = isCarOrMetal > 0.5 ? (ultra ? 78.0 : 48.0) : (ultra ? 32.0 : 22.0);
                float specStrength = uSpecular * (ultra ? 1.48 : 1.0);
                if (isWater > 0.5) {
                    shininess = ultra ? 104.0 : 64.0;
                    specStrength = ultra ? 1.42 : 0.85;
                }
                float spec = pow(max(ndoth, 0.0001), shininess) * specStrength;
                // Second broad clearcoat sheen on cars & wet surfaces in Ultra mode
                if (ultra && (isCarOrMetal > 0.5 || isWater > 0.5)) {
                    spec += pow(max(ndoth, 0.0001), 14.0) * specStrength * 0.30;
                }

                float fresnel = pow(max(1.0 - ndotv, 0.0001), ultra ? 2.4 : 3.0);
                vec3 reflTint = vec3(0.0);
                if (isWater > 0.5) {
                    reflTint = mix(uFogHorizonColor, uLightColor, 0.32) * (fresnel * (ultra ? 1.02 : 0.65));
                } else if (isCarOrMetal > 0.5) {
                    // Two-tone faux sky-ground environment reflection on cars & metal!
                    vec3 reflDir = safeNorm(reflect(-viewDir, n), vec3(0.0, 1.0, 0.0));
                    vec3 envCol = mix(uGroundAmbient * 0.8, mix(uFogHorizonColor, uFogColor, clamp(reflDir.y * 1.4, 0.0, 1.0)), clamp(reflDir.y * 0.5 + 0.5, 0.0, 1.0));
                    reflTint = mix(envCol, uLightColor, 0.36) * (fresnel * (ultra ? 0.88 : 0.42));
                } else {
                    // Sculptural atmospheric rim lighting on buildings, trees, and characters
                    reflTint = mix(uLightColor, uFogHorizonColor, 0.30) * (fresnel * (ultra ? 0.28 : 0.10));
                }

                // Crisp wet-asphalt specular sheen at shallow view angles in Ultra mode
                float roadSheen = 0.0;
                if (ultra && isCarOrMetal < 0.5 && isWater < 0.5 && abs(n.y) > 0.9 && dist < 130.0) {
                    float lum = dot(baseColor.rgb, vec3(0.3, 0.59, 0.11));
                    float darkMask = 1.0 - smoothstep(0.16, 0.48, lum);
                    float puddleNoise = sin(vWorldPos.x * 0.21) * cos(vWorldPos.z * 0.19) * 0.5 + 0.5;
                    roadSheen = darkMask * (0.45 + 0.55 * puddleNoise) * fresnel * pow(max(ndoth, 0.0001), 7.5) * 0.68;
                }

                finalRgb = baseColor.rgb * (ambient + uLightColor * diff * (ultra ? 1.18 : 1.0)) +
                    uLightColor * (spec + roadSheen + frostGlint) + reflTint;

                if (uShaderMode > 2.5 && uShaderMode < 3.5 && uNightFactor > 0.12) {
                    float warmMask = smoothstep(0.50, 0.82, baseColor.r) * smoothstep(0.40, 0.76, baseColor.g);
                    finalRgb += vec3(1.0, 0.80, 0.36) * warmMask * uNightFactor * (ultra ? 1.25 : 0.65);
                }
            } else {
                // Unlit bloom-like radiance lift for headlights, beacons, fire & explosions in Ultra mode
                finalRgb = baseColor.rgb * (ultra ? 1.26 : 1.04);
                if (ultra) {
                    float glowLuma = dot(baseColor.rgb, vec3(0.3, 0.59, 0.11));
                    finalRgb += baseColor.rgb * smoothstep(0.55, 1.0, glowLuma) * 0.24;
                }
            }

            float fogLinear = clamp((dist - uFogStart) / max(uFogEnd - uFogStart, 1.0), 0.0, 1.0);
            float fogFactor = fogLinear * fogLinear * (3.0 - 2.0 * fogLinear);
            vec3 fogTarget = mix(uFogColor, uFogHorizonColor, 0.72);
            if (ultra) {
                vec3 rayDir = safeNorm(vWorldPos - uCameraPos, vec3(0.0, 0.0, 1.0));
                float sunScatter = pow(max(dot(rayDir, lightDir), 0.0001), 4.0) * (1.0 - uNightFactor * 0.68);
                fogTarget = mix(fogTarget, uLightColor * 1.12, sunScatter * 0.44);
            }
            vec3 fogged = mix(finalRgb, fogTarget, fogFactor * (1.0 - uUnlit * 0.55));
            if (ultra) {
                fogged = acesFilm(fogged * 1.12);
                // Crisp punchy ultra-graphics saturation & slight micro-contrast
                float luma = dot(fogged, vec3(0.299, 0.587, 0.114));
                fogged = clamp(mix(vec3(luma), fogged, 1.18), 0.0, 1.0);
            }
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
        uUltraMode = GLES20.glGetUniformLocation(programId, "uUltraMode")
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
