package app.nival.ui.kit

/** Matières calculées sur le GPU (AGSL, Android 13+). « content » est ce qui se trouve réellement derrière le verre. */
internal object Shaders {
    private const val COMMON = """
        float sq(float x) { return x * x; }
        float capsule(float2 p, float x0, float x1, float cy, float r) {
            float x = clamp(p.x, x0, x1);
            return length(p - float2(x, cy)) - r;
        }
        float2 away(float2 p, float x0, float x1, float cy) {
            float2 v = p - float2(clamp(p.x, x0, x1), cy);
            return v / max(length(v), 0.001);
        }
    """

    /**
     * Menu : une capsule de verre et sa lentille. Le bord courbe la lumière comme un ménisque : plus on approche de
     * l'arête, plus on voit loin sous le verre.
     */
    const val BAR = COMMON + """
        uniform shader content;
        uniform float2 size;
        uniform float pad;
        uniform float4 lens;      // x0, x1, cy, rayon
        uniform float2 wave;      // origine, avancement (négatif = aucune)
        uniform float4 veil;      // teinte de la capsule, opacité
        uniform float4 tint;      // teinte de la lentille, opacité
        uniform float dark;
        uniform float lift;       // 1 quand le doigt tient la lentille
        uniform float px;

        half3 frost(float2 p, float r) {
            half3 c = content.eval(p).rgb * 2.0;
            c += content.eval(p + float2(0.94, 0.33) * r).rgb; c += content.eval(p + float2(-0.76, 0.65) * r).rgb;
            c += content.eval(p + float2(0.17, -0.98) * r).rgb; c += content.eval(p + float2(-0.48, -0.45) * r).rgb;
            c += content.eval(p + float2(0.42, 0.52) * r).rgb; c += content.eval(p + float2(0.61, -0.34) * r).rgb;
            return c / 8.0;
        }
        half4 main(float2 p) {
            float cy = size.y * 0.5;
            float R = cy - pad;
            float d = capsule(p, pad + R, size.x - pad - R, cy, R);
            float2 q = p - float2(0.0, 5.0 * px);
            float ds = capsule(q, pad + R, size.x - pad - R, cy, R);
            float shade = (0.17 + 0.10 * dark) * sq(1.0 - smoothstep(-8.0 * px, 17.0 * px, ds));
            float a = 1.0 - smoothstep(-0.7, 0.7, d);
            if (a <= 0.0) return half4(half3(half(0.09 * shade), half(0.03 * shade), half(0.08 * shade)), half(shade));

            float2 n = away(p, pad + R, size.x - pad - R, cy);
            float bevel = 13.0 * px;
            float e = sq(clamp(1.0 + d / bevel, 0.0, 1.0));
            float2 at = p - n * e * 15.0 * px;
            // Onde du second appui : un anneau qui déplace la lumière.
            float ring = 0.0;
            if (wave.y >= 0.0) {
                float w = length(p - float2(wave.x, cy)) - wave.y * size.x * 0.62;
                ring = exp(-sq(w / (12.0 * px))) * (1.0 - wave.y);
                at += normalize(p - float2(wave.x, cy) + 0.01) * ring * 12.0 * px;
            }
            half3 col = frost(at, 9.0 * px);
            float v = (p.y - pad) / (2.0 * R);
            col = mix(col, half3(veil.rgb), half(veil.a * (1.08 - 0.30 * v)));
            col *= half(1.0 - 0.10 * smoothstep(0.55, 1.0, v) * (1.0 - e));

            // Lentille : un volume posé sur la capsule.
            float dl = capsule(p, lens.x, lens.y, lens.z, lens.w);
            float la = 1.0 - smoothstep(-0.7, 0.7, dl);
            float under = (1.0 - la) * (0.13 + 0.08 * lift) * exp(-max(capsule(p - float2(0.0, 2.5 * px), lens.x, lens.y, lens.z, lens.w), 0.0) / (5.0 * px));
            col *= half(1.0 - under);
            if (la > 0.0) {
                float2 m = away(p, lens.x, lens.y, lens.z);
                float el = sq(clamp(1.0 + dl / (lens.w * 0.62), 0.0, 1.0));
                float2 c = float2(clamp(p.x, lens.x, lens.y), lens.z);
                float2 seen = c + (p - c) * (0.90 - 0.05 * lift) - m * el * lens.w * 0.55;
                // Légère dispersion sur l'arête, comme un vrai bord de verre.
                half3 g = half3(content.eval(seen - m * el * 2.2 * px).r, content.eval(seen).g, content.eval(seen + m * el * 2.2 * px).b);
                g = mix(g, frost(seen, 4.0 * px), 0.5);
                float vl = (p.y - lens.z) / lens.w;
                g = mix(g, half3(tint.rgb), half(tint.a * (0.90 + 0.16 * vl)));
                g += half(0.16 * smoothstep(-0.25, -0.95, vl) * (1.0 - el) + 0.10 * el * max(-m.y, 0.0));
                g -= half(0.07 * smoothstep(0.35, 1.0, vl) * (1.0 - el));
                float rim = smoothstep(1.7 * px, 0.2 * px, -dl);
                g += half3(1.0, 0.95, 0.93) * half(rim * (0.30 + 0.45 * max(-m.y, 0.0) + 0.22 * max(m.y, 0.0)) * (1.0 - 0.35 * dark));
                col = mix(col, g, half(la));
            }
            col += half(ring * 0.22);
            float rim = smoothstep(1.35 * px, 0.15 * px, -d);
            float lit = 0.40 + 0.45 * max(-n.y, 0.0) + 0.18 * max(n.y, 0.0);
            col += half3(1.0, 0.96, 0.95) * half(rim * lit * (0.95 - 0.45 * dark) + 0.07 * e * max(-n.y, 0.0));
            col = clamp(col, 0.0, 1.0);
            return half4(col * half(a) + half3(half(0.09), half(0.03), half(0.08)) * half(shade * (1.0 - a)), half(a + shade * (1.0 - a)));
        }
    """

    /**
     * Glisser pour démarrer. [melt] fait fondre le bordeaux opaque en verre ; [x] est le doigt, [vel] étire la matière.
     */
    const val SLIDE = COMMON + """
        uniform shader content;
        uniform float2 size;
        uniform float pad;
        uniform float melt;
        uniform float x;
        uniform float vel;
        uniform float press;
        uniform float pulse;
        uniform float time;
        uniform float px;

        half4 main(float2 p) {
            float cy = size.y * 0.5;
            float R = cy - pad;
            float x0 = pad + R; float x1 = size.x - pad - R;
            float d = capsule(p, x0, x1, cy, R);
            float ds = capsule(p - float2(0.0, 6.0 * px), x0, x1, cy, R);
            float shade = 0.24 * (1.0 - 0.45 * melt) * (1.0 - 0.5 * press) * sq(1.0 - smoothstep(-8.0 * px, 16.0 * px, ds));
            float a = 1.0 - smoothstep(-0.7, 0.7, d);
            if (a <= 0.0) return half4(half3(half(0.16 * shade), half(0.02 * shade), half(0.07 * shade)), half(shade));
            float v = (p.y - pad) / (2.0 * R);

            // Bordeaux au repos : opaque, satiné, sans effet liquide.
            half3 solid = mix(half3(0.545, 0.066, 0.215), half3(0.365, 0.035, 0.145), half(smoothstep(0.0, 1.0, v)));
            solid += half(0.055 * smoothstep(0.30, 0.0, v)) - half(0.03 * press);
            solid += half3(0.30, 0.13, 0.16) * half(press * (1.0 - melt) * exp(-sq(length(p - float2(x, cy)) / (R * 1.3))));

            half3 col = solid;
            if (melt > 0.001) {
                float2 n = away(p, x0, x1, cy);
                float e = sq(clamp(1.0 + d / (14.0 * px), 0.0, 1.0));
                float r = R * (0.90 + 0.05 * press);
                float s = clamp(vel, -1.0, 1.0);
                // La lentille s'allonge avec la vitesse et garde son volume.
                float2 k = float2(1.0 + 0.30 * abs(s), 1.0 - 0.10 * abs(s));
                float2 u = (p - float2(x, cy)) / k;
                float dl = (length(u) - r) * k.y;
                float2 m = u / max(length(u), 0.001);
                float front = x - R * 0.2 + sin(v * 6.0 + time * 3.0) * 5.0 * px * (0.4 + abs(s)) - s * 16.0 * px * (1.0 - sq(2.0 * v - 1.0));
                float trail = 1.0 - smoothstep(front - 20.0 * px, front + 20.0 * px, p.x);
                float swirl = sin(p.x * 0.018 / px * 3.0 - time * 2.2 + v * 5.0) * 0.5 + 0.5;

                float2 at = p - n * e * 16.0 * px + float2(0.0, sin(p.x * 0.03 / px + time * 2.0) * 2.5 * px * trail);
                half3 g = (content.eval(at).rgb + content.eval(at + float2(5.0, 3.0) * px).rgb + content.eval(at - float2(4.0, 5.0) * px).rgb) / 3.0;
                half3 clear = mix(g, half3(0.98, 0.95, 0.97), 0.20);
                half3 wine = mix(g * half3(0.86, 0.34, 0.46), mix(half3(0.42, 0.04, 0.16), half3(0.68, 0.14, 0.31), half(swirl)), 0.62);
                half3 glass = mix(clear, wine, half(trail));
                if (dl < 0.0) {
                    float el = sq(clamp(1.0 + dl / (r * 0.60), 0.0, 1.0));
                    float2 c = float2(x, cy);
                    float2 seen = c + (p - c) * 0.80 - m * el * r * 0.70;
                    half3 h = half3(content.eval(seen - m * el * 3.0 * px).r, content.eval(seen).g, content.eval(seen + m * el * 3.0 * px).b);
                    h = mix(h, half3(0.62, 0.09, 0.25), half(0.34 + 0.22 * trail));
                    h += half(0.26 * smoothstep(-0.30, -0.92, u.y / r) * (1.0 - el) + 0.20 * el * max(-m.y, 0.0) + 0.10 * el);
                    float rl = smoothstep(2.0 * px, 0.2 * px, -dl);
                    h += half3(1.0, 0.93, 0.92) * half(rl * (0.40 + 0.45 * max(-m.y, 0.0)));
                    glass = mix(glass, h, half(1.0 - smoothstep(-1.0, 0.5, dl)));
                } else glass *= half(1.0 - 0.20 * exp(-dl / (7.0 * px)));
                glass += half(0.14 * e * max(-n.y, 0.0));
                col = mix(solid, glass, half(melt));
            }
            if (pulse > 0.0) {
                float w = (p.x - mix(pad, size.x - pad, pulse)) / (26.0 * px);
                col += half3(1.0, 0.80, 0.74) * half(exp(-w * w) * (1.0 - pulse * 0.35) * 0.85);
            }
            float rim = smoothstep(1.4 * px, 0.15 * px, -d);
            col += half3(1.0, 0.86, 0.86) * half(rim * (0.20 + 0.42 * melt) * (0.55 + 0.45 * (1.0 - v)));
            col = clamp(col, 0.0, 1.0);
            return half4(col * half(a) + half3(half(0.16), half(0.02), half(0.07)) * half(shade * (1.0 - a)), half(a + shade * (1.0 - a)));
        }
    """

    /** Le texte s'écarte devant la lentille, puis s'efface derrière elle. */
    const val WARP = """
        uniform shader content;
        uniform float x;
        uniform float cy;
        uniform float r;
        uniform float amount;
        half4 main(float2 p) {
            float2 v = p - float2(x, cy);
            float l = length(v) / r;
            float k = amount * exp(-l * l * 0.9);
            half4 c = content.eval(p - v * k * 0.55 - float2(k * r * 0.25, 0.0));
            return c * half(mix(1.0, smoothstep(x - r * 0.1, x + r * 1.25, p.x), amount));
        }
    """

    /**
     * Le lac et la sculpture d'eau. Le ruban est une matière photographiée et détourée : on l'épaissit autour de son
     * axe selon le volume, on la fait onduler, et le paysage passe au travers.
     */
    const val WATER = """
        uniform shader scene;
        uniform shader ribbon;
        uniform float2 size;
        uniform float2 origin;     // coin du ruban dans la page
        uniform float width;       // largeur du ruban affiché
        uniform float volume;
        uniform float time;
        uniform float2 surge;      // onde qui parcourt l'eau : position, force
        uniform float4 drop;       // goutte qui rejoint l'eau : x, y, rayon, fusion
        uniform float2 lake;       // début et fin de la zone de lac
        uniform float px;

        float sq(float x) { return x * x; }
        float axis(float x) {
            x = clamp(x, 0.0, 1.0);
            return ((((((117.0154 * x - 442.2244) * x + 654.0537) * x - 473.528) * x + 170.6684) * x - 26.7645) * x + 0.4122) * x + 0.5554;
        }
        half3 water(float2 p) {
            float k = smoothstep(lake.x, lake.x + 30.0 * px, p.y) * (1.0 - smoothstep(lake.y - 40.0 * px, lake.y, p.y));
            float z = (p.y - lake.x) / max(lake.y - lake.x, 1.0);
            float f = mix(0.55, 0.11, clamp(z, 0.0, 1.0)) / px;
            float s = sin(p.y * f - time * 1.1 + sin(p.x * 0.012 / px + time * 0.4) * 1.7) + 0.6 * sin(p.y * f * 0.53 + time * 0.8 + p.x * 0.006 / px);
            return scene.eval(p + float2(s * mix(0.7, 3.2, z) * px * k, s * 0.5 * px * k)).rgb;
        }
        half4 main(float2 p) {
            float2 u = (p - origin) / width;
            half3 back = water(p);
            half4 out4 = half4(back, 1.0);
            if (u.y > -0.05 && u.y < 0.85) {
                float hit = surge.y * exp(-sq((u.x - surge.x) / 0.13));
                float c = axis(u.x);
                float sway = 0.0065 * sin(u.x * 7.0 - time * 0.9) + 0.0045 * sin(u.x * 13.0 + time * 0.62);
                float k = volume * (1.0 + 0.045 * sin(u.x * 6.0 - time * 1.15)) + 0.34 * hit;
                float2 r = float2(u.x + 0.0032 * sin(u.y * 34.0 + time * 1.3) + 0.012 * hit, c + (u.y - c - sway) / k);
                r.x -= 0.0035 * sin(r.y * 60.0 + r.x * 22.0 - time * 1.7) * 0.8;
                half4 w = half4(0.0);
                if (r.y > 0.0 && r.y < 0.787 && r.x >= 0.0 && r.x <= 1.0) w = ribbon.eval(r * 1080.0);
                if (w.a > 0.004) {
                    // La courbure de la matière dévie le paysage vu au travers.
                    half l = dot(w.rgb, half3(0.3, 0.59, 0.11));
                    half lx = dot(ribbon.eval(r * 1080.0 + float2(5.0, 0.0)).rgb, half3(0.3, 0.59, 0.11)) - l;
                    half ly = dot(ribbon.eval(r * 1080.0 + float2(0.0, 5.0)).rgb, half3(0.3, 0.59, 0.11)) - l;
                    half3 seen = water(p + float2(float(lx), float(ly)) * 46.0 * px + float2(0.0, (c - u.y) * width * 0.30));
                    half3 body = mix(seen, half3(0.93, 0.97, 1.0), 0.12);
                    half glint = half(smoothstep(0.80, 0.98, float(l)) * (0.05 + 0.10 * (0.5 + 0.5 * sin(time * 1.6 + r.x * 40.0))) + 0.20 * hit);
                    out4.rgb = mix(back, body, w.a * 0.55) * (1.0 - w.a) + w.rgb + (body - back) * w.a * (1.0 - w.a) + glint * w.a;
                }
            }
            if (drop.z > 0.0) {
                float2 v = p - drop.xy;
                float stretch = 1.0 + 0.30 * (1.0 - drop.w);
                float l = length(v / float2(1.0, stretch));
                float m = l / drop.z;
                if (m < 1.0) {
                    float e = m * m * m;
                    half3 g = water(p - v * (1.3 * e + 0.55));
                    g += half(0.55 * smoothstep(0.35, 0.0, length(v / drop.z - float2(-0.34, -0.42))) + 0.22 * e * step(v.y, 0.0) - 0.20 * e * step(0.0, v.y));
                    out4.rgb = mix(out4.rgb, g, half((1.0 - smoothstep(0.94, 1.0, m)) * (1.0 - drop.w)));
                }
            }
            return half4(clamp(out4.rgb, 0.0, 1.0), 1.0);
        }
    """

    /** Lac nocturne : reflets très lents. */
    const val LAKE = """
        uniform shader scene;
        uniform float time;
        uniform float2 lake;
        uniform float px;
        half4 main(float2 p) {
            float k = smoothstep(lake.x, lake.x + 24.0 * px, p.y);
            if (k <= 0.0) return scene.eval(p);
            float z = clamp((p.y - lake.x) / (lake.y - lake.x), 0.0, 1.0);
            float f = mix(0.62, 0.16, z) / px;
            float s = sin(p.y * f - time * 0.55 + sin(p.x * 0.010 / px + time * 0.21) * 1.6) + 0.5 * sin(p.y * f * 0.47 + time * 0.38);
            half4 c = scene.eval(p + float2(s * mix(0.8, 4.2, z) * px, 0.0) * k);
            half g = max(c.r - 0.45, 0.0);
            return half4(c.rgb + c.rgb * g * half(0.30 * sin(time * 0.7 + p.y * 0.05 / px)) * half(k), 1.0);
        }
    """

    /** Sphère de l'assistant : trois lumières qui se mêlent dans le verre. */
    const val ORB = """
        uniform float2 size;
        uniform float time;
        uniform float level;
        uniform float px;
        float blob(float2 p, float2 c, float r) { float d = length(p - c); return exp(-d * d / (r * r)); }
        half4 main(float2 q) {
            float R = min(size.x, size.y) * 0.5 - 2.0 * px;
            float2 p = (q - size * 0.5) / R;
            float a0 = atan(p.y, p.x);
            float wob = level * 0.055 * (sin(a0 * 3.0 + time * 3.1) + 0.6 * sin(a0 * 5.0 - time * 4.3));
            float l = length(p) / (0.93 + wob);
            float a = 1.0 - smoothstep(0.985, 1.0 + 1.5 / R, l);
            if (a <= 0.0) return half4(0.0);
            float t = time * (0.55 + level * 0.9);
            float2 s = p + 0.20 * float2(sin(p.y * 4.0 + t * 1.3), cos(p.x * 4.0 - t));
            float g = blob(s, float2(cos(t) * 0.42, sin(t * 0.8) * 0.36), 0.62);
            float b = blob(s, float2(cos(t * 0.7 + 2.3) * 0.46, sin(t * 0.9 + 1.7) * 0.44), 0.60);
            float r = blob(s, float2(cos(t * 0.8 + 4.3) * 0.42, sin(t * 0.6 + 4.0) * 0.40), 0.52);
            half3 c = mix(half3(0.90, 0.92, 0.98), half3(0.62, 0.80, 0.95), half(g));
            c = mix(c, half3(0.52, 0.06, 0.21), half(b * (0.86 + 0.14 * level)));
            c = mix(c, half3(0.98, 0.76, 0.74), half(r * 0.90));
            float e = l * l * l;
            c = mix(c, half3(0.97, 0.95, 0.98), half(0.42 * e * e));
            c += half(0.62 * exp(-pow(length((p - float2(-0.30, -0.46)) / float2(0.34, 0.20)), 2.0)) + 0.16 * smoothstep(0.75, 1.0, l) * max(-p.y, 0.0));
            c -= half(0.12 * smoothstep(0.55, 1.0, l) * max(p.y, 0.0));
            return half4(clamp(c, 0.0, 1.0) * half(a), half(a));
        }
    """
}
