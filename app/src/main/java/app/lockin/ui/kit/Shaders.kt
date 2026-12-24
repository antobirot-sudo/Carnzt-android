package app.lockin.ui.kit

/** Matières calculées sur le GPU (AGSL). Couleurs de sortie prémultipliées. */
internal object Shaders {

    private const val COMMON = """
        float capsule(float2 p, float2 b) {
            float x = max(abs(p.x) - (b.x - b.y), 0.0);
            return length(float2(x, p.y)) - b.y;
        }
        float box(float2 p, float2 b, float r) {
            float2 q = abs(p) - b + r;
            return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - r;
        }
        float sq(float x) { return x * x; }
        float hash(float2 p) {
            return fract(sin(dot(p, float2(12.9898, 78.233))) * 43758.5453);
        }
    """

    /** Or rosé satiné : un galet éclairé par une source qui suit le doigt. */
    const val SATIN = COMMON + """
        uniform float2 size;
        uniform float2 light;
        uniform float press;
        uniform float px;
        half4 main(float2 p) {
            float2 c = size * 0.5;
            float2 q = p - c;
            float r = c.y;
            float d = capsule(q, c);
            float a = smoothstep(0.75, -0.75, d);
            if (a <= 0.0) return half4(0.0);
            float2 axis = float2(clamp(q.x, -(c.x - r), c.x - r), 0.0);
            float2 dir = (q - axis) / max(length(q - axis), 0.001);
            float edge = clamp(-d / (r * 0.95), 0.0, 1.0);
            float slope = (1.0 - edge) * (1.0 - edge);
            float3 n = normalize(float3(dir * slope * float2(0.75, 1.35), 1.0));
            float3 l = normalize(float3((light - p) / size.x * float2(0.85, 1.6), 0.66));
            float diff = clamp(dot(n, l), 0.0, 1.0);
            float spec = pow(clamp(2.0 * dot(n, l) * n.z - l.z, 0.0, 1.0), 22.0);
            float veil = 0.5 + 0.5 * sin((p.x * 1.0 + p.y * 0.9) / size.x * 5.4 + 0.7);
            float t = diff * 0.86 + veil * 0.13 - (p.y / size.y) * 0.20;
            float3 col = mix(float3(0.50, 0.27, 0.22), float3(0.80, 0.545, 0.455), smoothstep(0.10, 0.54, t));
            col = mix(col, float3(0.975, 0.80, 0.69), smoothstep(0.48, 0.90, t));
            col += spec * float3(1.0, 0.90, 0.80) * 0.20;
            float rim = smoothstep(2.2 * px, 0.0, -d);
            col += float3(1.0, 0.88, 0.76) * rim * (0.42 * max(-dir.y, 0.0) + 0.06);
            col -= float3(0.22, 0.14, 0.12) * rim * max(dir.y, 0.0);
            col *= 1.0 - press * 0.09;
            col += (hash(floor(p / 1.5)) - 0.5) * 0.035;
            return half4(half3(clamp(col, 0.0, 1.0) * a), half(a));
        }
    """

    /** Verre fumé bordeaux : une arête qui n'accroche la lumière qu'à deux endroits. */
    const val GLASS = COMMON + """
        uniform float2 size;
        uniform float radius;
        uniform float lx;
        uniform float fill;
        uniform float glow;
        uniform float px;
        half4 main(float2 p) {
            float2 c = size * 0.5;
            float2 q = p - c;
            float r = min(radius, min(c.x, c.y));
            float d = box(q, c, r);
            float a = smoothstep(0.75, -0.75, d);
            if (a <= 0.0) return half4(0.0);
            float v = p.y / size.y;
            float3 body = mix(float3(0.30, 0.125, 0.165), float3(0.155, 0.045, 0.075), smoothstep(0.0, 0.85, v));
            float around = exp(-sq((p.x - lx) / (size.x * 0.30)));
            float across = exp(-sq((p.x - (size.x - lx)) / (size.x * 0.26)));
            float inner = exp(d / (9.0 * px));
            body += float3(0.62, 0.34, 0.26) * inner * (around * (1.0 - v) + across * v * 0.8) * 0.42 * glow;
            float rim = smoothstep(1.5 * px, 0.15 * px, -d);
            float lit = 0.20 + glow * (1.05 * around * smoothstep(0.55, 0.0, v) + 0.85 * across * smoothstep(0.5, 1.0, v));
            float3 edge = mix(float3(0.62, 0.36, 0.34), float3(1.0, 0.85, 0.72), clamp(lit, 0.0, 1.0));
            float alpha = fill * (0.92 + 0.08 * v);
            float3 col = body * alpha + edge * rim * lit;
            alpha = clamp(alpha + rim * lit * 0.8, 0.0, 1.0);
            col += (hash(floor(p / 1.5)) - 0.5) * 0.018 * alpha;
            return half4(half3(clamp(col, 0.0, 1.0) * a), half(alpha * a));
        }
    """

    /**
     * La barre liquide. Deux masses, l'avant et la traîne, réunies par un minimum lissé : le pont, son amincissement
     * et la goutte finale viennent du champ de distance, pas d'une suite d'images.
     */
    const val LIQUID = COMMON + """
        uniform float2 size;
        uniform float pad;
        uniform float4 head;
        uniform float4 tail;
        uniform float neck;
        uniform float bridge;
        uniform float2 wave;
        uniform float flow;
        uniform float px;

        float drop(float2 p, float4 e) {
            if (e.z < 1.0) return 1000.0;
            float2 q = p - e.xy + 0.01;
            float2 r = e.zw;
            float k0 = length(q / r);
            float k1 = length(q / (r * r));
            return k0 * (k0 - 1.0) / max(k1, 0.00001);
        }
        float matter(float2 p) {
            float a = drop(p, head);
            float b = drop(p, tail);
            if (neck < 0.5) return min(a, b);
            float h = max(neck - abs(a - b), 0.0) / neck;
            float m = min(a, b) - h * h * neck * 0.25;
            if (bridge < 0.5) return m;
            // Le filet de matière qui relie encore les deux masses quand elles sont loin.
            float x = clamp(p.x, min(head.x, tail.x), max(head.x, tail.x));
            float f = length(p - float2(x, head.y)) - bridge;
            float k = max(abs(m - f), 0.0);
            float j = max(neck - k, 0.0) / neck;
            return min(m, f) - j * j * neck * 0.25;
        }

        half4 main(float2 p) {
            float2 c = size * 0.5;
            float2 b = c - pad;
            float bar = capsule(p - c, b);
            float shade = 0.42 * exp(-max(capsule(p - c - float2(0.0, 5.0 * px), b), 0.0) / (8.0 * px));
            float a = smoothstep(0.75, -0.75, bar);
            if (a <= 0.0) {
                shade *= smoothstep(0.0, pad * 0.7, min(min(p.x, size.x - p.x), min(p.y, size.y - p.y)));
                return half4(0.0, 0.0, 0.0, half(shade));
            }

            // L'onde du second appui déplace légèrement la matière et y dépose une crête de lumière.
            float ring = 0.0;
            float2 s = p;
            if (wave.y > 0.0) {
                float2 o = p - float2(wave.x, c.y);
                float dist = length(o);
                float reach = wave.y * size.x * 0.95;
                float fade = (1.0 - wave.y) * (1.0 - wave.y);
                for (int i = 0; i < 3; i++) {
                    float w = (dist - reach + float(i) * 25.0 * px) / (4.2 * px);
                    float crest = exp(-w * w) * (1.0 - 0.28 * float(i));
                    ring += crest * fade;
                }
                s += o / max(dist, 1.0) * ring * 3.0 * px;
            }

            float v = (p.y - pad) / (size.y - 2.0 * pad);
            float3 col = mix(float3(0.270, 0.100, 0.140), float3(0.135, 0.038, 0.066), smoothstep(0.0, 0.9, v));
            float near = exp(-sq((p.x - head.x) / (head.z * 1.35)));
            float rim = smoothstep(1.5 * px, 0.1 * px, -bar);
            float lit = 0.24 + 0.72 * near * pow(abs(v - 0.5) * 2.0, 6.0);

            float d = matter(s);
            float e = 1.2 * px;
            float2 g = float2(matter(s + float2(e, 0.0)) - d, matter(s + float2(0.0, e)) - d);
            float2 n = g / max(length(g), 0.0001);

            // Lumière qui déborde de la goutte dans la barre.
            col += float3(0.72, 0.44, 0.33) * exp(-max(d, 0.0) / (8.0 * px)) * (0.05 + 0.24 * n.y * n.y) * step(0.0, d);

            float inside = smoothstep(0.8, -0.8, d);
            float depth = clamp(-d / (head.w * 0.9), 0.0, 1.0);
            float3 glass = mix(float3(0.455, 0.275, 0.255), float3(0.315, 0.165, 0.172), smoothstep(0.0, 0.85, depth));
            glass += float3(0.36, 0.235, 0.175) * exp(d / (5.0 * px)) * (0.18 + 0.82 * n.y * n.y);
            glass += float3(0.10, 0.055, 0.045) * smoothstep(0.75, 0.0, v);
            float2 hl = (s - head.xy - float2(-head.z * 0.30, -head.w * 0.56)) / float2(head.z * 0.52, head.w * 0.20);
            glass += float3(1.0, 0.86, 0.75) * 0.11 * exp(-dot(hl, hl));
            col = mix(col, glass, inside);

            // Arête : vive en haut et en bas, presque éteinte sur les flancs.
            float line = smoothstep(0.85 * px, 0.0, abs(d + 0.35 * px));
            float bite = pow(abs(n.y), 3.0);
            float3 fire = mix(float3(0.80, 0.55, 0.47), float3(1.0, 0.84, 0.69), bite);
            col += fire * line * (0.24 + (n.y > 0.0 ? 0.92 : 0.62) * bite);
            // Pointe glacier, seulement pendant le mouvement, du côté où va la goutte.
            float lead = clamp(n.x * sign(flow), 0.0, 1.0) * min(abs(flow), 1.0);
            col += float3(0.62, 0.93, 0.96) * line * lead * 0.95;

            col += float3(0.98, 0.76, 0.62) * ring * 0.46;
            col += float3(0.45, 0.85, 0.90) * ring * ring * 0.10;
            col += mix(float3(0.62, 0.36, 0.34), float3(1.0, 0.85, 0.72), clamp(lit, 0.0, 1.0)) * rim * lit;
            col += (hash(floor(p / 1.5)) - 0.5) * 0.018;
            float alpha = 0.988;
            return half4(half3(clamp(col, 0.0, 1.0) * alpha * a), half(max(alpha * a, shade * (1.0 - a))));
        }
    """

    /** Bouton à maintenir : la vague part du contact, sa crête penche dans le sens de la marche. */
    const val HOLD = COMMON + """
        uniform float2 size;
        uniform float2 touch;
        uniform float fill;
        uniform float time;
        uniform float flash;
        uniform float gold;
        uniform float shine;
        uniform float px;
        half4 main(float2 p) {
            float2 c = size * 0.5;
            float2 q = p - c;
            float d = capsule(q, c);
            float a = smoothstep(0.75, -0.75, d);
            if (a <= 0.0) return half4(0.0);
            float v = p.y / size.y;
            float3 col = mix(float3(0.300, 0.125, 0.165), float3(0.150, 0.043, 0.072), smoothstep(0.0, 0.9, v));
            // Version dorée : métal satiné au repos, incandescent là où la vague est passée.
            float2 axis = float2(clamp(q.x, -(c.x - c.y), c.x - c.y), 0.0);
            float2 dir = (q - axis) / max(length(q - axis), 0.001);
            float bevel = sq(1.0 - clamp(-d / (c.y * 0.95), 0.0, 1.0));
            float sx = (p.x / size.x - shine) / 0.42;
            float t0 = 0.60 - 0.42 * (v - 0.35) - dir.y * bevel * 0.55 + 0.20 * exp(-sx * sx);
            float3 metal = mix(float3(0.50, 0.27, 0.22), float3(0.80, 0.545, 0.455), smoothstep(0.10, 0.54, t0));
            metal = mix(metal, float3(0.965, 0.785, 0.675), smoothstep(0.48, 0.95, t0));
            col = mix(col, metal, gold);
            float reach = max(touch.x, size.x - touch.x) + size.y;
            float lean = (v - 0.45) * size.y * 0.95;
            float swell = sin(v * 5.2 + time * 7.0) * 4.5 * px + sin(v * 11.0 - time * 10.0) * 1.6 * px;
            float front = fill * reach - abs(p.x - touch.x) + (lean + swell) * smoothstep(0.0, 0.12, fill) * smoothstep(1.0, 0.8, fill);
            float wet = smoothstep(-0.8, 0.8, front) * step(0.0005, fill);
            float body = clamp(front / (size.x * 0.42), 0.0, 1.0);
            float3 liquid = mix(float3(0.93, 0.70, 0.58), float3(0.60, 0.34, 0.29), body * 0.75 + v * 0.22);
            liquid += float3(0.25, 0.20, 0.17) * (0.5 + 0.5 * sin(p.x / (34.0 * px) + v * 4.0 - time * 5.0)) * 0.28;
            float3 hot = mix(float3(1.0, 0.965, 0.915), float3(1.0, 0.835, 0.715), body * 0.7 + v * 0.35);
            liquid = mix(liquid, hot, gold);
            col = mix(col, liquid, wet * 0.92);
            float crest = exp(-abs(front) / (2.0 * px)) * step(0.0005, fill) * smoothstep(1.0, 0.85, fill);
            col += float3(1.0, 0.90, 0.79) * crest * 0.95;
            col += float3(0.70, 0.40, 0.30) * exp(-max(-front, 0.0) / (16.0 * px)) * (1.0 - wet) * 0.35 * step(0.0005, fill);
            float rim = smoothstep(1.5 * px, 0.15 * px, -d);
            float lit = 0.26 + 0.6 * exp(-sq((p.x - touch.x) / (size.x * 0.24)));
            col += float3(1.0, 0.84, 0.71) * rim * lit;
            col += float3(1.0, 0.88, 0.78) * flash * 0.35;
            col += (hash(floor(p / 1.5)) - 0.5) * 0.02;
            return half4(half3(clamp(col, 0.0, 1.0) * a), half(a));
        }
    """

    /** Reflet qui glisse sur une photo quand la carte s'incline. */
    const val SHEEN = COMMON + """
        uniform float2 size;
        uniform float radius;
        uniform float2 light;
        uniform float power;
        uniform float px;
        half4 main(float2 p) {
            float2 c = size * 0.5;
            float d = box(p - c, c, radius);
            float a = smoothstep(0.75, -0.75, d);
            if (a <= 0.0) return half4(0.0);
            float2 o = (p - light) / size.x;
            float spot = exp(-dot(o, o) * 7.0);
            float band = exp(-sq((o.x + o.y * 0.55) * 5.5)) * 0.5;
            float g = (spot * 0.24 + band * 0.12) * (0.35 + 0.65 * power);
            float rim = smoothstep(1.7 * px, 0.2 * px, -d);
            float2 near = (p - light) / size;
            float lit = 0.20 + 1.0 * exp(-dot(near, near) * 3.2);
            float alpha = clamp(g + rim * lit, 0.0, 1.0);
            float3 col = mix(float3(1.0, 0.80, 0.66), float3(1.0, 0.91, 0.82), rim);
            return half4(half3(col * alpha * a), half(alpha * a * 0.85));
        }
    """

    /**
     * Une photo rendue en relief. La carte de profondeur dit à chaque pixel de combien il doit bouger quand le téléphone
     * s'incline ; la même carte place la brume entre les plans, cache les flocons derrière la montagne et pose les
     * étoiles dans le seul ciel.
     */
    const val RELIEF = COMMON + """
        uniform shader img;
        uniform shader dep;
        uniform shader noise;
        uniform float2 size;
        uniform float2 imgSize;
        uniform float2 depSize;
        uniform float4 cam;
        uniform float2 tilt;
        uniform float time;
        uniform float fog;
        uniform float snow;
        uniform float dust;
        uniform float night;
        uniform float dawn;
        uniform float3 lamp;
        uniform float melt;
        uniform float px;

        float2 toImage(float2 p) {
            float h = size.x * imgSize.y / imgSize.x;
            return float2((p.x / size.x - 0.5) / cam.z + cam.x, ((p.y - cam.w) / h - 0.5) / cam.z + cam.y);
        }
        float far(float2 q) {
            return dep.eval(clamp(q, float2(0.004), float2(0.996)) * depSize).r;
        }
        float cloud(float2 q) { return noise.eval(q * 256.0).r; }

        float flakes(float2 p, float cell, float fall, float drift, float radius) {
            float2 g = p / cell;
            g.x += time * drift + sin(g.y * 0.7 + time * 0.6) * 0.22;
            g.y -= time * fall;
            float2 id = floor(g);
            float2 f = fract(g) - 0.5;
            float r1 = hash(id);
            float r2 = hash(id + 17.3);
            float2 o = float2(r1 - 0.5, r2 - 0.5) * 0.62;
            float on = step(0.45, hash(id + 5.1));
            return on * smoothstep(radius, radius * 0.15, length(f - o)) * (0.45 + 0.55 * r2);
        }

        half4 main(float2 p) {
            float2 reach = tilt * 26.0 * px * cam.z;
            float2 q = toImage(p);
            float d = far(q);
            for (int i = 0; i < 3; i++) {
                q = toImage(p - reach * (d - 0.30));
                d = mix(d, far(q), 0.75);
            }
            float3 col = img.eval(clamp(q, float2(0.002), float2(0.998)) * imgSize).rgb;
            float sky = smoothstep(0.10, 0.02, d) * smoothstep(0.45, 0.25, q.y);

            // Heure du jour : la même montagne, une autre lumière.
            float lum = dot(col, float3(0.3, 0.55, 0.15));
            col = mix(col, float3(lum * 0.74, lum * 0.60, lum * 0.80) + float3(0.012, 0.004, 0.018), night * 0.55);
            col *= 1.0 - 0.20 * night;
            col += float3(0.30, 0.135, 0.055) * dawn * smoothstep(0.75, 0.2, q.y) * (0.25 + lum) * 0.62;
            col = (col - 0.03) * 1.07 + 0.03;

            // Étoiles.
            float2 sg = q * float2(46.0, 46.0 * imgSize.y / imgSize.x);
            float2 si = floor(sg);
            float s1 = hash(si + 2.7);
            float2 so = fract(sg) - 0.5 - (float2(hash(si), hash(si + 9.1)) - 0.5) * 0.7;
            float star = step(0.80, s1) * smoothstep(0.075, 0.0, length(so)) * (0.55 + 0.45 * sin(time * (0.8 + s1 * 2.0) + s1 * 40.0));
            col += float3(1.0, 0.90, 0.84) * star * sky * night * 0.85;

            // Lampe : la position sur le sentier éclaire vraiment la roche autour d'elle.
            float2 l = (p - lamp.xy) / px;
            float halo = exp(-dot(l, l) / 5200.0) * lamp.z;
            // Elle réveille les ombres et laisse les parties déjà claires tranquilles.
            float keep = 1.0 - smoothstep(0.12, 0.55, dot(col, float3(0.3, 0.55, 0.15)));
            col += col * float3(1.1, 1.6, 1.7) * halo * keep + float3(0.025, 0.055, 0.060) * halo;

            // Trois nappes de brume, chacune à sa profondeur et à sa vitesse.
            float2 w = q * float2(1.0, imgSize.y / imgSize.x);
            float a1 = cloud(w * float2(0.42, 0.95) + float2(time * 0.0065, 0.02 * sin(time * 0.05)));
            float a2 = cloud(w * float2(0.70, 1.50) + float2(-time * 0.0105 + 0.37, 0.41));
            float a3 = cloud(w * float2(0.33, 0.70) + float2(time * 0.0170 + 0.71, 0.13));
            float b1 = smoothstep(0.04, 0.20, d) * smoothstep(0.62, 0.30, d);
            float b2 = smoothstep(0.28, 0.46, d) * smoothstep(0.88, 0.56, d);
            float b3 = smoothstep(0.55, 0.95, d);
            float low = smoothstep(0.24, 0.62, q.y);
            float v = fog * low * clamp(a1 * b1 * 0.85 + a2 * b2 * 0.62 + a3 * b3 * 0.38, 0.0, 0.92);
            float3 air = mix(float3(0.60, 0.40, 0.41), float3(0.86, 0.60, 0.50), smoothstep(0.8, 0.3, q.y) * (1.0 - night * 0.7));
            air *= 1.0 - 0.42 * night;
            col = mix(col, air, v * 0.72);

            // Neige à trois distances ; la plus lointaine passe derrière la crête.
            if (snow > 0.01) {
                float2 m = p + tilt * 9.0 * px;
                float n1 = flakes(m, 15.0 * px, 0.85, 0.30, 0.085) * step(d, 0.40);
                float n2 = flakes(m + tilt * 14.0 * px, 34.0 * px, 0.72, 0.34, 0.075);
                float n3 = flakes(m + tilt * 34.0 * px, 92.0 * px, 0.60, 0.40, 0.070);
                col += float3(1.0, 0.94, 0.92) * snow * (n1 * 0.34 + n2 * 0.46 + n3 * 0.30);
            }
            // Poussière d'or, qui monte.
            if (dust > 0.01) {
                float2 m = p + tilt * 16.0 * px;
                float g1 = flakes(m, 58.0 * px, -0.16, 0.07, 0.036);
                float g2 = flakes(m * 1.02 + tilt * 22.0 * px, 120.0 * px, -0.11, 0.05, 0.030);
                float tw = 0.6 + 0.4 * sin(time * 1.7 + p.x * 0.02);
                col += float3(1.0, 0.74, 0.55) * dust * (g1 * 0.75 + g2 * 0.9) * tw;
            }

            float end = smoothstep(melt, 1.0, p.y / size.y);
            end = end * end * (3.0 - 2.0 * end);
            col = mix(col, float3(0.102, 0.0235, 0.047), end);
            float top = smoothstep(0.0, 0.16, p.y / size.y);
            col *= 0.72 + 0.28 * top;
            return half4(half3(clamp(col, 0.0, 1.0)), 1.0);
        }
    """

    /** La capsule A : une goutte qui s'étire en bandeau, puis en panneau, sans jamais se détacher de son bord. */
    const val ISLAND = COMMON + """
        uniform float2 size;
        uniform float4 seed;
        uniform float4 body;
        uniform float2 radii;
        uniform float neck;
        uniform float shine;
        uniform float px;
        float matter(float2 p) {
            float a = box(p - seed.xy, seed.zw, radii.x);
            float b = box(p - body.xy, body.zw, radii.y);
            if (neck < 0.5) return min(a, b);
            float h = max(neck - abs(a - b), 0.0) / neck;
            return min(a, b) - h * h * neck * 0.25;
        }
        half4 main(float2 p) {
            float d = matter(p);
            float shade = 0.50 * exp(-max(matter(p - float2(0.0, 6.0 * px)), 0.0) / (11.0 * px));
            float a = smoothstep(0.75, -0.75, d);
            if (a <= 0.0) return half4(0.0, 0.0, 0.0, half(shade));
            float e = 1.2 * px;
            float2 g = float2(matter(p + float2(e, 0.0)) - d, matter(p + float2(0.0, e)) - d);
            float2 n = g / max(length(g), 0.0001);
            float v = clamp((p.y - body.y + body.w) / (2.0 * body.w), 0.0, 1.0);
            float3 col = mix(float3(0.335, 0.140, 0.180), float3(0.170, 0.050, 0.082), smoothstep(0.0, 0.8, v));
            float lx = (p.x - size.x * shine) / (size.x * 0.24);
            float lit = exp(-lx * lx);
            col += float3(0.52, 0.29, 0.22) * exp(d / (8.0 * px)) * (0.16 + 0.55 * lit * n.y * n.y);
            float line = smoothstep(1.0 * px, 0.0, abs(d + 0.4 * px));
            col += mix(float3(0.72, 0.44, 0.38), float3(1.0, 0.86, 0.73), lit) * line * (0.26 + 0.9 * lit * pow(abs(n.y), 2.0));
            col += (hash(floor(p / 1.5)) - 0.5) * 0.018;
            return half4(half3(clamp(col, 0.0, 1.0) * a), half(max(a, shade * (1.0 - a))));
        }
    """

    /** Tube de verre et liquide doré : le niveau monte, le ménisque ondule tant que ça bouge. */
    const val GAUGE = COMMON + """
        uniform float2 size;
        uniform float level;
        uniform float slosh;
        uniform float time;
        uniform float shine;
        uniform float px;
        half4 main(float2 p) {
            float2 c = size * 0.5;
            float d = capsule(p - c, c);
            float a = smoothstep(0.75, -0.75, d);
            if (a <= 0.0) return half4(0.0);
            float v = p.y / size.y;
            float3 col = mix(float3(0.085, 0.020, 0.036), float3(0.215, 0.085, 0.112), smoothstep(0.0, 1.0, v));
            float alpha = 0.80;
            float edge = level * (size.x - size.y) + size.y * 0.5;
            float wave = sin(v * 6.5 + time * 9.0) * 3.2 * px * slosh + (0.5 - v) * 7.0 * px * slosh;
            float round = (1.0 - sqrt(max(1.0 - sq((v - 0.5) * 2.0), 0.0))) * size.y * 0.42;
            float front = edge - round + wave - p.x;
            float wet = smoothstep(-0.8, 0.8, front) * step(0.0005, level);
            float t = p.x / max(edge, 1.0);
            float3 liquid = mix(float3(0.545, 0.285, 0.235), float3(0.955, 0.735, 0.610), clamp(t, 0.0, 1.0));
            liquid *= 1.10 - 0.42 * v;
            float sheen = exp(-sq((v - 0.24) / 0.12)) * (0.35 + 0.65 * exp(-sq((p.x / size.x - shine) / 0.22)));
            liquid += float3(1.0, 0.90, 0.80) * sheen * 0.36;
            col = mix(col, liquid, wet);
            alpha = mix(alpha, 1.0, wet);
            float tip = exp(-abs(front) / (2.4 * px)) * step(0.0005, level);
            col += float3(0.62, 0.95, 0.98) * tip * 0.85;
            float rim = smoothstep(1.4 * px, 0.2 * px, -d);
            col += float3(1.0, 0.82, 0.70) * rim * (0.16 + 0.34 * v);
            return half4(half3(clamp(col, 0.0, 1.0) * alpha * a), half(alpha * a));
        }
    """

    /** Le départ : une onde de choc lumineuse depuis le bouton. */
    const val IGNITE = COMMON + """
        uniform float2 size;
        uniform float2 at;
        uniform float t;
        uniform float px;
        half4 main(float2 p) {
            float reach = length(size) * 1.08;
            float front = (1.0 - (1.0 - t) * (1.0 - t)) * reach;
            float r = length(p - at);
            float2 o = (p - at) / max(r, 1.0);
            float rough = sin(atan(o.y, o.x) * 7.0 + t * 9.0) * 5.0 * px + sin(atan(o.y, o.x) * 17.0 - t * 14.0) * 2.0 * px;
            // Parfaitement ronde à la naissance, elle ne se déforme qu'en s'étendant.
            rough *= smoothstep(90.0 * px, 420.0 * px, front);
            float d = r - front + rough;
            float fade = (1.0 - t) * (1.0 - t);
            float crest = exp(-sq(d / (5.0 * px)));
            float wake = exp(-max(-d, 0.0) / (110.0 * px)) * step(d, 0.0);
            float ahead = exp(-max(d, 0.0) / (30.0 * px)) * step(0.0, d);
            float core = exp(-r / (90.0 * px)) * fade;
            float3 col = float3(1.0, 0.93, 0.85) * crest * (0.35 + 0.65 * fade);
            col += float3(1.0, 0.66, 0.50) * (wake * 0.42 + ahead * 0.30) * (0.2 + 0.8 * fade);
            col += float3(1.0, 0.86, 0.74) * core * 1.2;
            col += float3(0.55, 0.92, 0.96) * exp(-sq((d + 13.0 * px) / (4.0 * px))) * 0.32 * fade;
            float a = clamp(max(col.r, col.b), 0.0, 1.0);
            return half4(half3(clamp(col, 0.0, 1.0)), half(a * 0.85));
        }
    """
}
