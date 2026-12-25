package com.nocturno.player;

/** Programas de la gráfica que convierten cada píxel a HDR10 (curva PQ, colores BT.2020). Fórmulas de la norma BT.2100. */
public class HdrShaders {
    static final int NONE = 0, HLG = 1, BOOST = 2, PLAIN = 3, TEST = 4;

    public static final String VERTEX = "#version 300 es\n"
            + "uniform mat4 uMatrix;\n"
            + "out vec2 vVideo;\n"
            + "out vec2 vScreen;\n"
            + "void main() {\n"
            + "    vScreen = vec2(float(gl_VertexID & 1), float(gl_VertexID >> 1));\n"
            + "    vVideo = (uMatrix * vec4(vScreen, 0.0, 1.0)).xy;\n"
            + "    gl_Position = vec4(vScreen * 2.0 - 1.0, 0.0, 1.0);\n"
            + "}\n";

    private static final String PQ = ""
            + "const vec3 LUMA = vec3(0.2627, 0.6780, 0.0593);\n"
            + "vec3 pq(vec3 nits) {\n"
            + "    vec3 y = pow(clamp(nits / 10000.0, 0.0, 1.0), vec3(0.1593017578125));\n"
            + "    return pow((0.8359375 + 18.8515625 * y) / (1.0 + 18.6875 * y), vec3(78.84375));\n"
            + "}\n";

    /** HLG a nits, para una pantalla de 1000: primero la luz de la escena y luego la de la pantalla. */
    public static final String HLG_MATH = ""
            + "vec3 hlgToNits(vec3 e) {\n"
            + "    vec3 s = mix(e * e / 3.0, (exp((e - 0.55991073) / 0.17883277) + 0.28466892) / 12.0, step(0.5, e));\n"
            + "    return 1000.0 * pow(max(dot(s, LUMA), 1e-6), 0.2) * s;\n"
            + "}\n";

    /** Vídeo normal a HDR simulado: los tonos medios casi igual y las luces hasta 4 veces más brillantes. */
    public static final String BOOST_MATH = ""
            + "vec3 boostToNits(vec3 e) {\n"
            + "    vec3 c = pow(e, vec3(2.2));\n"
            + "    vec3 w = mat3(0.6274, 0.0691, 0.0164, 0.3293, 0.9195, 0.0880, 0.0433, 0.0114, 0.8956) * c;\n"
            + "    return 230.0 * (1.0 + 3.0 * smoothstep(0.35, 1.0, dot(w, LUMA))) * w;\n"
            + "}\n";

    /** raw = la gráfica deja leer el YUV tal cual (GL_EXT_YUV_target); si no, lo convierte ella a RGB. */
    public static String fragment(int mode, boolean raw) {
        StringBuilder s = new StringBuilder("#version 300 es\n");
        if (mode != TEST) {
            s.append("#extension GL_OES_EGL_image_external_essl3 : require\n");
            if (raw) s.append("#extension GL_EXT_YUV_target : require\n");
        }
        s.append("precision highp float;\nin vec2 vVideo;\nin vec2 vScreen;\nout vec4 color;\n");
        if (mode != PLAIN) s.append(PQ);
        if (mode == TEST) return s.append(TEST_MAIN).toString();

        s.append(raw ? "uniform __samplerExternal2DY2YEXT uTex;\n" : "uniform highp samplerExternalOES uTex;\n");
        s.append("uniform bool uShrink;\n"
                + "vec3 take() {\n"
                + "    if (!uShrink) return texture(uTex, vVideo).xyz;\n" // al encoger mucho, media de 4 puntos
                + "    vec2 a = dFdx(vVideo) * 0.25, b = dFdy(vVideo) * 0.25;\n"
                + "    return 0.25 * (texture(uTex, vVideo + a + b).xyz + texture(uTex, vVideo + a - b).xyz\n"
                + "        + texture(uTex, vVideo - a + b).xyz + texture(uTex, vVideo - a - b).xyz);\n"
                + "}\n");
        if (raw) s.append(YUV_MATH);
        if (mode == HLG) s.append(HLG_MATH);
        if (mode == BOOST) s.append(BOOST_MATH);
        String rgb = raw ? "yuvToRgb(take())" : "clamp(take(), 0.0, 1.0)";
        s.append("void main() {\n    vec3 e = ").append(rgb).append(";\n    color = vec4(")
                .append(mode == HLG ? "pq(hlgToNits(e))" : mode == BOOST ? "pq(boostToNits(e))" : "e").append(", 1.0);\n}\n");
        return s.toString();
    }

    /** YUV BT.2020 de 10 bits en rango limitado, como graban los móviles en HDR. */
    public static final String YUV_MATH = ""
            + "vec3 yuvToRgb(vec3 v) {\n"
            + "    float y = (v.x - 64.0 / 1023.0) * (1023.0 / 876.0);\n"
            + "    float u = (v.y - 512.0 / 1023.0) * (1023.0 / 896.0), w = (v.z - 512.0 / 1023.0) * (1023.0 / 896.0);\n"
            + "    return clamp(vec3(y + 1.4746 * w, y - 0.16455 * u - 0.57135 * w, y + 1.8814 * u), 0.0, 1.0);\n"
            + "}\n";

    /** Dos cuadros sobre gris oscuro: blanco normal (203 nits) y blanco HDR (1000 nits). Sin HDR se ven iguales. */
    private static final String TEST_MAIN = ""
            + "void main() {\n"
            + "    float side = step(0.5, vScreen.x);\n"
            + "    vec2 p = abs(vec2(fract(vScreen.x * 2.0), vScreen.y) - 0.5);\n"
            + "    float box = step(p.x, 0.3) * step(p.y, 0.32);\n"
            + "    color = vec4(pq(vec3(mix(8.0, mix(203.0, 1000.0, side), box))), 1.0);\n"
            + "}\n";
}
