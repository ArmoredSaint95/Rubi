package com.nocturno.player;

/** Cálculos del zoom con dos dedos. 1 = vídeo entero; fill = sin franjas, hasta las esquinas. */
public class Zoom {
    static final float MAX = 4f;

    /** Cuánto hay que ampliar un vídeo encajado en la pantalla para que la cubra entera. */
    public static float fill(float w, float h, float videoW, float videoH) {
        if (w <= 0 || h <= 0 || videoW <= 0 || videoH <= 0) return 1f;
        float screen = w / h, video = videoW / videoH;
        return Math.max(screen / video, video / screen);
    }

    public static float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }

    /** Al soltar los dedos se ajusta al tamaño original o a las esquinas si queda cerca. */
    public static float snap(float z, float fill) {
        if (z < 1f + (fill - 1f) / 2f) return 1f;
        if (z < fill * 1.15f) return fill;
        return z < 1.1f ? 1f : z;
    }

    /** Desplazamiento permitido sin dejar huecos. */
    public static int pan(float v, int size, int view) {
        int m = Math.max(0, (size - view) / 2);
        return Math.round(clamp(v, -m, m));
    }
}
