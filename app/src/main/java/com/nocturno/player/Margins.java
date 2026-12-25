package com.nocturno.player;

/** Encuentra el dibujo dentro de una imagen con márgenes lisos, para encajarlo bien como icono. */
public class Margins {
    private static final int T = 20;    // diferencia de color que ya no es fondo
    private static final int EDGE = 8;  // un marco claro sobre blanco apenas se distingue

    /** {centroX, centroY, lado} del cuadrado a usar, o null si la imagen no tiene márgenes lisos. */
    public static float[] find(int[] px, int w, int h) {
        if (w < 32 || h < 32) return null;
        int[] corners = {px[2 * w + 2], px[2 * w + w - 3], px[(h - 3) * w + 2], px[(h - 3) * w + w - 3]};
        int bg = corners[0];
        for (int c : corners) if (diff(c, bg) > 12) return null;

        int[] rows = new int[h], cols = new int[w], softRows = new int[h], softCols = new int[w];
        for (int y = 0, i = 0; y < h; y++) {
            for (int x = 0; x < w; x++, i++) {
                int d = diff(px[i], bg);
                if (d > T) {
                    rows[y]++;
                    cols[x]++;
                }
                if (d > EDGE) {
                    softRows[y]++;
                    softCols[x]++;
                }
            }
        }
        int t = first(rows, w / 50), b = last(rows, w / 50), l = first(cols, h / 50), r = last(cols, h / 50);
        if (t < 0 || l < 0) return null;
        float bw = r - l + 1, bh = b - t + 1;
        if (bw < w * .1f || bh < h * .1f) return null;
        if (bw > w * .97f && bh > h * .97f) return null;

        // Lados rectos = ya es un icono con su marco: se recorta un poco por dentro.
        // Si es un dibujo suelto, se le deja aire alrededor.
        boolean tile = Math.max(bw, bh) / Math.min(bw, bh) < 1.08f
                && straight(softRows, t, 1, bh, bw) && straight(softRows, b, -1, bh, bw)
                && straight(softCols, l, 1, bw, bh) && straight(softCols, r, -1, bw, bh);
        float side = tile ? Math.min(bw, bh) / 1.06f : Math.max(bw, bh) * 1.25f;
        return new float[]{(l + r) / 2f, (t + b) / 2f, side};
    }

    private static boolean straight(int[] n, int from, int step, float depth, float length) {
        int max = 0;
        for (int i = 0; i <= depth * .04f; i++) max = Math.max(max, n[from + i * step]);
        return max > length * .45f;
    }

    private static int first(int[] n, int min) {
        for (int i = 0; i < n.length; i++) if (n[i] > min) return i;
        return -1;
    }

    private static int last(int[] n, int min) {
        for (int i = n.length - 1; i >= 0; i--) if (n[i] > min) return i;
        return -1;
    }

    private static int diff(int a, int b) {
        boolean ea = a >>> 24 < 128, eb = b >>> 24 < 128;
        if (ea || eb) return ea == eb ? 0 : 255;
        return Math.max(Math.abs((a >> 16 & 255) - (b >> 16 & 255)),
                Math.max(Math.abs((a >> 8 & 255) - (b >> 8 & 255)), Math.abs((a & 255) - (b & 255))));
    }
}
