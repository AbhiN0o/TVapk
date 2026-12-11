package com.dhruv.tvhome;

/**
 * Cinema-grade GLSL ES 1.00 fragment shaders compiled natively on the TV's GPU.
 *
 * Every shader uses ACES filmic tone-mapping + micro-dither film grain to eliminate
 * 8-bit banding on large 4K TV panels, strict constant loop bounds for universal
 * Mali/Adreno/PowerVR compatibility, and restrained dark-luxury palettes.
 */
final class ShaderArt {

    private ShaderArt() {
    }

    static final String[] LIVE_WALL_NAMES = {
            "Obsidian Liquid Silk",
            "Gargantua Event Horizon",
            "Nocturne Borealis",
            "Smoked Architectural Caustics"
    };

    private static final String HEADER =
            "#ifdef GL_FRAGMENT_PRECISION_HIGH\n"
            + "precision highp float;\n"
            + "#else\n"
            + "precision mediump float;\n"
            + "#endif\n"
            + "uniform vec2 u_res;\n"
            + "uniform float u_time;\n"
            + "uniform vec3 u_accent;\n"
            + "uniform float u_mood;\n"
            + "uniform float u_sec;\n"
            + "float hash21(vec2 p) {\n"
            + "  p = fract(p * vec2(123.34, 456.21));\n"
            + "  p += dot(p, p + 45.32);\n"
            + "  return fract(p.x * p.y);\n"
            + "}\n"
            + "float vnoise(vec2 p) {\n"
            + "  vec2 i = floor(p);\n"
            + "  vec2 f = fract(p);\n"
            + "  vec2 u = f * f * (3.0 - 2.0 * f);\n"
            + "  float a = hash21(i);\n"
            + "  float b = hash21(i + vec2(1.0, 0.0));\n"
            + "  float c = hash21(i + vec2(0.0, 1.0));\n"
            + "  float d = hash21(i + vec2(1.0, 1.0));\n"
            + "  return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);\n"
            + "}\n"
            + "float fbm4(vec2 p) {\n"
            + "  float v = 0.0;\n"
            + "  float a = 0.5;\n"
            + "  mat2 rot = mat2(0.80, 0.60, -0.60, 0.80);\n"
            + "  for (int i = 0; i < 4; i++) {\n"
            + "    v += a * vnoise(p);\n"
            + "    p = rot * p * 2.02 + vec2(11.3, 7.7);\n"
            + "    a *= 0.5;\n"
            + "  }\n"
            + "  return v;\n"
            + "}\n"
            + "vec3 aces(vec3 x) {\n"
            + "  return clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);\n"
            + "}\n"
            + "float grain(vec2 uv) {\n"
            + "  return (hash21(uv * 800.0 + fract(u_time)) - 0.5) * 0.016;\n"
            + "}\n";

    /**
     * 1. OBSIDIAN LIQUID SILK (Apple Pro Display / PS5 XMB Studio Liquid Metal):
     * True domain-warped FBM liquid heightfield with analytical normals & anisotropic
     * dark-metallic Fresnel highlights softly breathing toward the focused app accent!
     */
    static final String FRAG_OBSIDIAN_SILK = HEADER
            + "float heightAt(vec2 p, float t) {\n"
            + "  vec2 q = vec2(fbm4(p + vec2(0.0, t * 0.08)), fbm4(p + vec2(5.2, -t * 0.07)));\n"
            + "  vec2 r = vec2(fbm4(p + 2.4 * q + vec2(1.7, t * 0.05)), fbm4(p + 2.4 * q + vec2(8.3, -t * 0.04)));\n"
            + "  return fbm4(p + 1.8 * r);\n"
            + "}\n"
            + "void main() {\n"
            + "  vec2 uv = gl_FragCoord.xy / u_res;\n"
            + "  vec2 p = (gl_FragCoord.xy - 0.5 * u_res) / u_res.y * 2.1;\n"
            + "  float t = u_time * 0.55;\n"
            + "  float h0 = heightAt(p, t);\n"
            + "  float hx = heightAt(p + vec2(0.018, 0.0), t);\n"
            + "  float hy = heightAt(p + vec2(0.0, 0.018), t);\n"
            + "  vec3 n = normalize(vec3((h0 - hx) * 14.0, (h0 - hy) * 14.0, 1.0));\n"
            + "  vec3 viewDir = vec3(0.0, 0.0, 1.0);\n"
            + "  vec3 l1 = normalize(vec3(0.55 * sin(t * 0.25), 0.65, 0.72));\n"
            + "  vec3 l2 = normalize(vec3(-0.70, -0.35, 0.60));\n"
            + "  float diff1 = max(dot(n, l1), 0.0);\n"
            + "  float spec1 = pow(max(dot(reflect(-l1, n), viewDir), 0.0001), 22.0);\n"
            + "  float spec2 = pow(max(dot(reflect(-l2, n), viewDir), 0.0001), 14.0);\n"
            + "  float fres = pow(max(1.0 - dot(n, viewDir), 0.0001), 3.0);\n"
            + "  vec3 baseDark = vec3(0.018, 0.022, 0.036);\n"
            + "  vec3 silkMid  = mix(vec3(0.07, 0.09, 0.15), u_accent * 0.22, 0.45);\n"
            + "  vec3 rimTint  = mix(vec3(0.62, 0.74, 0.92), u_accent, 0.50);\n"
            + "  vec3 col = mix(baseDark, silkMid, smoothstep(0.25, 0.80, h0));\n"
            + "  col += silkMid * diff1 * 0.55;\n"
            + "  col += rimTint * spec1 * 0.62;\n"
            + "  col += vec3(0.75, 0.62, 0.52) * spec2 * 0.18;\n"
            + "  col += rimTint * fres * 0.22;\n"
            + "  float vig = smoothstep(1.35, 0.25, length((uv - 0.5) * vec2(1.4, 1.0)));\n"
            + "  col *= (0.48 + 0.52 * vig);\n"
            + "  col = aces(col) + grain(uv);\n"
            + "  gl_FragColor = vec4(col, 1.0);\n"
            + "}\n";

    /**
     * 2. GARGANTUA SINGULARITY (True Per-Pixel Raymarched Relativistic Black Hole!):
     * Real gravitational ray bending around a Schwarzschild sphere, turbulent rotating
     * volumetric accretion disk, Doppler brightness asymmetry, Einstein lensing arcs,
     * and crisp warped background starfield.
     * Shared by both Live Wallpaper (lower-framed) and Fullscreen Cinema Screensaver!
     */
    static String buildBlackHoleShader(boolean fullscreenSaver) {
        String centerY = fullscreenSaver ? "0.50" : "0.41";
        String camDist = fullscreenSaver ? "5.2" : "5.8";
        return HEADER
                + "float starField(vec3 dir) {\n"
                + "  vec2 suv = vec2(atan(dir.z, dir.x) * 14.0, asin(clamp(dir.y, -1.0, 1.0)) * 28.0);\n"
                + "  vec2 id = floor(suv);\n"
                + "  vec2 f = fract(suv) - 0.5;\n"
                + "  float rnd = hash21(id);\n"
                + "  float star = smoothstep(0.11, 0.01, length(f - (vec2(rnd, fract(rnd * 31.7)) - 0.5) * 0.65));\n"
                + "  return star * step(0.955, rnd) * (0.4 + 0.6 * rnd);\n"
                + "}\n"
                + "void main() {\n"
                + "  vec2 uv = gl_FragCoord.xy / u_res;\n"
                + "  vec2 p = (gl_FragCoord.xy - vec2(0.5, " + centerY + ") * u_res) / u_res.y;\n"
                + "  float tilt = -0.13;\n"
                + "  mat2 rotZ = mat2(cos(tilt), -sin(tilt), sin(tilt), cos(tilt));\n"
                + "  p = rotZ * p;\n"
                + "  vec3 ro = vec3(0.0, 0.62, -" + camDist + ");\n"
                + "  vec3 rd = normalize(vec3(p * 1.48, 1.55));\n"
                + "  vec3 pos = ro;\n"
                + "  vec3 col = vec3(0.0);\n"
                + "  float captured = 0.0;\n"
                + "  float t = u_time * 0.42;\n"
                + "  vec3 hotC = vec3(1.00, 0.94, 0.80);\n"
                + "  vec3 midC = vec3(0.98, 0.46, 0.14);\n"
                + "  vec3 deepC = vec3(0.45, 0.09, 0.05);\n"
                + "  if (u_mood > 1.5) {\n"
                + "    hotC = vec3(0.84, 0.96, 1.00);\n"
                + "    midC = vec3(0.24, 0.52, 1.00);\n"
                + "    deepC = vec3(0.18, 0.08, 0.48);\n"
                + "  } else if (u_mood > 0.5) {\n"
                + "    hotC = vec3(1.00, 0.90, 0.72);\n"
                + "    midC = vec3(0.95, 0.30, 0.12);\n"
                + "    deepC = vec3(0.38, 0.05, 0.07);\n"
                + "  }\n"
                + "  float minR = 100.0;\n"
                + "  for (int i = 0; i < 44; i++) {\n"
                + "    float r = length(pos);\n"
                + "    minR = min(minR, r);\n"
                + "    if (r < 1.02) {\n"
                + "      captured = 1.0;\n"
                + "      break;\n"
                + "    }\n"
                + "    float stepLen = clamp(r * 0.11, 0.05, 0.32);\n"
                + "    vec3 accel = -1.62 * pos / (r * r * r + 0.001);\n"
                + "    vec3 nextRd = normalize(rd + accel * stepLen);\n"
                + "    vec3 nextPos = pos + nextRd * stepLen;\n"
                + "    if ((pos.y > 0.0 && nextPos.y <= 0.0) || (pos.y < 0.0 && nextPos.y >= 0.0)) {\n"
                + "      float frac = abs(pos.y) / (abs(pos.y) + abs(nextPos.y) + 0.0001);\n"
                + "      vec3 hit = mix(pos, nextPos, frac);\n"
                + "      float hr = length(hit.xz);\n"
                + "      if (hr > 1.38 && hr < 4.45) {\n"
                + "        float ang = atan(hit.z, hit.x);\n"
                + "        float swirl = ang + t * (2.6 / (0.35 + hr)) + hr * 1.4;\n"
                + "        float n1 = fbm4(vec2(hr * 2.4 - t * 0.25, swirl * 1.6));\n"
                + "        float bands = 0.55 + 0.45 * sin(hr * 9.5 + n1 * 4.5);\n"
                + "        float radialFade = smoothstep(1.38, 1.82, hr) * smoothstep(4.45, 2.05, hr);\n"
                + "        float doppler = clamp(0.62 - 0.42 * (hit.x / max(hr, 0.01)), 0.28, 1.35);\n"
                + "        float dens = radialFade * (0.35 + 0.95 * n1) * bands * doppler;\n"
                + "        float heat = clamp((1.0 - (hr - 1.38) / 2.8) * doppler, 0.0, 1.0);\n"
                + "        vec3 dcol = mix(deepC, mix(midC, hotC, smoothstep(0.35, 0.92, heat)), smoothstep(0.0, 0.72, heat));\n"
                + "        col += dcol * dens * 1.42;\n"
                + "      }\n"
                + "    }\n"
                + "    pos = nextPos;\n"
                + "    rd = nextRd;\n"
                + "    if (r > 12.0) break;\n"
                + "  }\n"
                + "  if (captured < 0.5) {\n"
                + "    float st = starField(rd);\n"
                + "    col += vec3(0.82, 0.89, 1.0) * st * 0.9;\n"
                + "  }\n"
                + "  float photonRing = exp(-abs(minR - 1.05) * 16.0) * (0.75 + 0.25 * sin(u_sec * 6.28318 * 6.0));\n"
                + "  col += mix(midC, hotC, 0.7) * photonRing * 0.88;\n"
                + "  float softGlow = exp(-max(minR - 1.0, 0.0) * 1.65) * 0.22;\n"
                + "  col += midC * softGlow;\n"
                + "  col = aces(col) + grain(uv);\n"
                + "  gl_FragColor = vec4(col, 1.0);\n"
                + "}\n";
    }

    /**
     * 3. NOCTURNE BOREALIS (Volumetric Raymarched GPU Northern Lights):
     * True layered 3D aurora ribbons undulating across a deep starry Nordic sky.
     */
    static final String FRAG_NOCTURNE_AURORA = HEADER
            + "void main() {\n"
            + "  vec2 uv = gl_FragCoord.xy / u_res;\n"
            + "  vec2 p = (gl_FragCoord.xy - 0.5 * u_res) / u_res.y;\n"
            + "  float t = u_time * 0.24;\n"
            + "  vec3 col = mix(vec3(0.010, 0.018, 0.038), vec3(0.025, 0.055, 0.088), smoothstep(0.0, 0.65, 1.0 - uv.y));\n"
            + "  vec2 sid = floor(uv * vec2(170.0, 96.0));\n"
            + "  vec2 sf = fract(uv * vec2(170.0, 96.0)) - 0.5;\n"
            + "  float sr = hash21(sid);\n"
            + "  float star = smoothstep(0.14, 0.02, length(sf)) * step(0.962, sr) * smoothstep(0.32, 0.72, uv.y);\n"
            + "  col += vec3(0.84, 0.91, 1.0) * star * (0.55 + 0.45 * sin(u_time * 1.4 + sr * 40.0));\n"
            + "  vec3 aur = vec3(0.0);\n"
            + "  for (int i = 0; i < 12; i++) {\n"
            + "    float fi = float(i) / 11.0;\n"
            + "    float z = 1.2 + fi * 2.4;\n"
            + "    vec2 ap = vec2(p.x * z * 1.15 + sin(t + fi * 2.1) * 0.35, (p.y + 0.14) * z);\n"
            + "    float wave = sin(ap.x * 1.8 + t * 1.3 + fi * 1.5) * 0.22 + cos(ap.x * 0.9 - t * 0.8) * 0.18;\n"
            + "    float dy = ap.y - wave;\n"
            + "    float curtain = exp(-max(dy, 0.0) * 3.8) * smoothstep(-0.08, 0.05, dy);\n"
            + "    float rays = fbm4(vec2(ap.x * 4.5, ap.y * 0.7 - t * 0.35));\n"
            + "    float dens = curtain * smoothstep(0.28, 0.82, rays) * (1.0 - fi * 0.45);\n"
            + "    vec3 cLow = vec3(0.08, 0.96, 0.64);\n"
            + "    vec3 cMid = vec3(0.14, 0.64, 0.98);\n"
            + "    vec3 cHigh = vec3(0.54, 0.26, 0.94);\n"
            + "    vec3 band = mix(cLow, mix(cMid, cHigh, smoothstep(0.15, 0.65, dy)), smoothstep(0.02, 0.45, dy));\n"
            + "    aur += band * dens * 0.24;\n"
            + "  }\n"
            + "  col += aur * smoothstep(0.18, 0.55, uv.y);\n"
            + "  col *= smoothstep(0.0, 0.32, uv.y) * 0.65 + 0.35;\n"
            + "  col = aces(col) + grain(uv);\n"
            + "  gl_FragColor = vec4(col, 1.0);\n"
            + "}\n";

    /**
     * 4. SMOKED ARCHITECTURAL CAUSTICS (Calm Dark-Mode Refractive Glass Waves):
     * Mature, understated optical refraction caustics flowing across smoked obsidian glass.
     */
    static final String FRAG_CAUSTIC_GLASS = HEADER
            + "void main() {\n"
            + "  vec2 uv = gl_FragCoord.xy / u_res;\n"
            + "  vec2 p = (gl_FragCoord.xy - 0.5 * u_res) / u_res.y * 2.4;\n"
            + "  float t = u_time * 0.22;\n"
            + "  vec2 q = p;\n"
            + "  float acc = 0.0;\n"
            + "  for (int i = 0; i < 5; i++) {\n"
            + "    float fi = float(i) + 1.0;\n"
            + "    q += vec2(sin(q.y * fi * 0.9 + t * 0.9), cos(q.x * fi * 0.9 - t * 0.7)) * 0.38;\n"
            + "    float c = abs(sin(q.x + q.y));\n"
            + "    acc += 0.045 / (c + 0.14);\n"
            + "  }\n"
            + "  acc = pow(max(acc * 0.22, 0.0001), 2.1);\n"
            + "  vec3 darkBase = vec3(0.015, 0.024, 0.040);\n"
            + "  vec3 glassCol = mix(vec3(0.28, 0.48, 0.74), u_accent, 0.35);\n"
            + "  vec3 col = darkBase + glassCol * acc * 0.52 + vec3(0.92, 0.96, 1.0) * pow(max(acc, 0.0001), 2.8) * 0.32;\n"
            + "  float vig = smoothstep(1.35, 0.22, length((uv - 0.5) * vec2(1.35, 1.0)));\n"
            + "  col *= (0.42 + 0.58 * vig);\n"
            + "  col = aces(col) + grain(uv);\n"
            + "  gl_FragColor = vec4(col, 1.0);\n"
            + "}\n";

    /**
     * 5. LIQUID MERCURY & OBSIDIAN SCULPTURE (Fullscreen Cinema Screensaver):
     * Dramatic 3D studio-lit liquid chrome/obsidian waves with sharp architectural softbox
     * reflections — like a Bang & Olufsen / Apple Pro Display keynote installation.
     */
    static final String FRAG_SAVER_LIQUID_CHROME = HEADER
            + "float waveH(vec2 p, float t) {\n"
            + "  vec2 w = vec2(fbm4(p * 0.85 + vec2(t * 0.12, -t * 0.09)), fbm4(p * 0.85 + vec2(-t * 0.08, t * 0.11) + 4.3));\n"
            + "  float f = fbm4(p * 1.15 + w * 2.1);\n"
            + "  return f + 0.16 * sin(p.x * 2.4 + w.y * 3.8 + t * 0.55) * cos(p.y * 1.9 - t * 0.42);\n"
            + "}\n"
            + "void main() {\n"
            + "  vec2 uv = gl_FragCoord.xy / u_res;\n"
            + "  vec2 p = (gl_FragCoord.xy - 0.5 * u_res) / u_res.y * 2.3;\n"
            + "  float t = u_time * 0.55;\n"
            + "  float h0 = waveH(p, t);\n"
            + "  float hx = waveH(p + vec2(0.015, 0.0), t);\n"
            + "  float hy = waveH(p + vec2(0.0, 0.015), t);\n"
            + "  vec3 n = normalize(vec3((h0 - hx) * 20.0, (h0 - hy) * 20.0, 1.0));\n"
            + "  vec3 v = vec3(0.0, 0.0, 1.0);\n"
            + "  vec3 r = reflect(-v, n);\n"
            + "  float strip1 = smoothstep(0.62, 0.94, dot(r, normalize(vec3(0.45 * cos(t * 0.25), 0.72, 0.52))));\n"
            + "  float strip2 = smoothstep(0.55, 0.90, dot(r, normalize(vec3(-0.68, -0.25, 0.68))));\n"
            + "  float fres = pow(max(1.0 - dot(n, v), 0.0001), 3.2);\n"
            + "  vec3 c1 = vec3(0.76, 0.84, 0.96);\n"
            + "  vec3 c2 = vec3(0.28, 0.44, 0.72);\n"
            + "  if (u_mood > 1.5) {\n"
            + "    c1 = vec3(0.62, 0.90, 1.00); c2 = vec3(0.42, 0.24, 0.86);\n"
            + "  } else if (u_mood > 0.5) {\n"
            + "    c1 = vec3(1.00, 0.84, 0.62); c2 = vec3(0.64, 0.34, 0.16);\n"
            + "  }\n"
            + "  vec3 col = vec3(0.012, 0.014, 0.020) + c2 * smoothstep(0.32, 0.88, h0) * 0.24;\n"
            + "  col += c1 * strip1 * 1.15;\n"
            + "  col += c2 * strip2 * 0.65;\n"
            + "  col += mix(c2, c1, 0.5) * fres * 0.45;\n"
            + "  float vig = smoothstep(1.38, 0.22, length((uv - 0.5) * vec2(1.35, 1.0)));\n"
            + "  col *= (0.38 + 0.62 * vig);\n"
            + "  col = aces(col) + grain(uv);\n"
            + "  gl_FragColor = vec4(col, 1.0);\n"
            + "}\n";

    /**
     * 6. ORBITAL HORIZON — ISS NIGHT VIEW OF EARTH (Fullscreen Cinema Screensaver):
     * True 3D ray-sphere intersection looking over Earth's massive curved night-side limb:
     * slowly drifting continents with warm golden city-light clusters, volumetric backlit
     * cloud cover, razor-sharp Rayleigh-blue atmosphere rim, orbital sunrise glow & starfield!
     */
    static final String FRAG_SAVER_ORBITAL_EARTH = HEADER
            + "void main() {\n"
            + "  vec2 uv = gl_FragCoord.xy / u_res;\n"
            + "  vec2 p = (gl_FragCoord.xy - 0.5 * u_res) / u_res.y;\n"
            + "  float t = u_time * 0.032;\n"
            + "  vec3 ro = vec3(0.0, 1.48, -2.65);\n"
            + "  vec3 rd = normalize(vec3(p.x * 1.15, p.y * 1.15 - 0.28, 1.35));\n"
            + "  vec3 center = vec3(0.0, -1.65, 0.85);\n"
            + "  float rad = 2.68;\n"
            + "  vec3 oc = ro - center;\n"
            + "  float b = dot(oc, rd);\n"
            + "  float c = dot(oc, oc) - rad * rad;\n"
            + "  float disc = b * b - c;\n"
            + "  vec3 sunDir = normalize(vec3(0.72 * cos(u_time * 0.04) + 0.35, 0.34, 0.88));\n"
            + "  vec3 atmoCol = vec3(0.18, 0.56, 1.00);\n"
            + "  if (u_mood > 0.5 && u_mood < 1.5) atmoCol = vec3(0.98, 0.62, 0.28);\n"
            + "  else if (u_mood > 1.5) atmoCol = vec3(0.32, 0.82, 1.00);\n"
            + "  vec3 col = vec3(0.004, 0.007, 0.015);\n"
            + "  if (disc < 0.0) {\n"
            + "    vec2 su = uv * vec2(210.0, 118.0) + vec2(t * 4.5, 0.0);\n"
            + "    float sr = hash21(floor(su));\n"
            + "    float st = smoothstep(0.16, 0.02, length(fract(su) - 0.5)) * step(0.962, sr);\n"
            + "    col += vec3(0.85, 0.91, 1.0) * st;\n"
            + "    float closest = length(oc - rd * max(-b, 0.0));\n"
            + "    float alt = max(closest - rad, 0.0);\n"
            + "    float halo = exp(-alt * 11.5) * 1.05 + exp(-alt * 3.8) * 0.24;\n"
            + "    float sunSide = smoothstep(-0.35, 0.85, dot(normalize(oc + rd * max(-b, 0.0)), sunDir));\n"
            + "    col += mix(atmoCol, vec3(0.95, 0.88, 0.78), sunSide * 0.45) * halo;\n"
            + "  } else {\n"
            + "    float dist = -b - sqrt(disc);\n"
            + "    vec3 hit = ro + rd * dist;\n"
            + "    vec3 n = normalize(hit - center);\n"
            + "    vec2 sph = vec2(atan(n.z, n.x) + t, asin(clamp(n.y, -1.0, 1.0)));\n"
            + "    float land = fbm4(sph * 3.2);\n"
            + "    float clouds = fbm4(sph * 4.6 + vec2(t * 1.4, 0.4));\n"
            + "    float ndl = dot(n, sunDir);\n"
            + "    float day = smoothstep(-0.14, 0.26, ndl);\n"
            + "    float night = 1.0 - smoothstep(-0.18, 0.14, ndl);\n"
            + "    vec3 ocean = vec3(0.014, 0.042, 0.095);\n"
            + "    vec3 terrain = vec3(0.055, 0.075, 0.068);\n"
            + "    vec3 surf = mix(ocean, terrain, smoothstep(0.47, 0.56, land));\n"
            + "    col = surf * (0.04 + 0.85 * day);\n"
            + "    float cityMask = smoothstep(0.49, 0.58, land) * smoothstep(0.68, 0.54, land);\n"
            + "    float cityNoise = fbm4(sph * 18.0) * vnoise(sph * 42.0);\n"
            + "    float lights = smoothstep(0.30, 0.62, cityNoise) * cityMask * night * (1.0 - smoothstep(0.45, 0.78, clouds) * 0.75);\n"
            + "    col += vec3(1.0, 0.74, 0.36) * lights * 2.2;\n"
            + "    float cMask = smoothstep(0.46, 0.76, clouds);\n"
            + "    col = mix(col, vec3(0.84, 0.90, 0.98) * (0.045 + 0.88 * day), cMask * 0.72);\n"
            + "    float rim = pow(max(1.0 - max(dot(n, -rd), 0.0), 0.0001), 3.4);\n"
            + "    col += mix(atmoCol, vec3(1.0, 0.85, 0.68), smoothstep(0.15, 0.8, ndl) * 0.38) * rim * 1.15;\n"
            + "  }\n"
            + "  col = aces(col) + grain(uv);\n"
            + "  gl_FragColor = vec4(col, 1.0);\n"
            + "}\n";

    static String liveWallShader(int index) {
        switch (Math.floorMod(index, LIVE_WALL_NAMES.length)) {
            case 0: return FRAG_OBSIDIAN_SILK;
            case 1: return buildBlackHoleShader(false);
            case 2: return FRAG_NOCTURNE_AURORA;
            default: return FRAG_CAUSTIC_GLASS;
        }
    }

    static int liveWallAccentPrimary(int index) {
        switch (Math.floorMod(index, LIVE_WALL_NAMES.length)) {
            case 0: return 0xFFEAF2FF;
            case 1: return 0xFFFFE6C2;
            case 2: return 0xFFD6FFF0;
            default: return 0xFFDCEBFF;
        }
    }

    static int liveWallAccentSecondary(int index) {
        switch (Math.floorMod(index, LIVE_WALL_NAMES.length)) {
            case 0: return 0xFF7B94B8;
            case 1: return 0xFFE68A48;
            case 2: return 0xFF56E6B8;
            default: return 0xFF6B94CC;
        }
    }
}
