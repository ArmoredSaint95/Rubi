package com.nocturno.player;

import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Cálculos de calidad (fps, hercios, nombres). Sin nada de Android, para poder probarlos aparte. */
public class Quality {
    private static final float[] USUAL = {23.976f, 24, 25, 29.97f, 30, 48, 50, 59.94f, 60, 90, 100, 119.88f, 120, 144, 240};

    /** fps según las marcas de tiempo (µs) de los primeros n fotogramas, que pueden venir desordenados. */
    public static float fps(long[] times, int n) {
        if (n < 12) return 0;
        long[] t = Arrays.copyOf(times, n);
        Arrays.sort(t);
        int last = n - n / 3; // al final faltan fotogramas que el vídeo guarda más adelante
        if (last >= n || t[last] <= t[0]) return 0;
        return usual(last * 1000000f / (t[last] - t[0]));
    }

    /** Los móviles graban con pequeñas variaciones: 58,9 fps de media es un vídeo de 60. */
    public static float usual(float f) {
        float best = f, error = .035f;
        for (float u : USUAL) {
            float e = Math.abs(f - u) / u;
            if (e < error) {
                error = e;
                best = u;
            }
        }
        return best;
    }

    /**
     * Qué refresco de pantalla usar. Con vídeo, el múltiplo más alto de sus fps (así cada imagen dura lo mismo);
     * si no hay ninguno, o sin vídeo, el más alto que haya. Devuelve la posición, o -1.
     */
    public static int pickRate(float fps, float[] rates) {
        int best = -1;
        if (fps > 0) {
            for (int i = 0; i < rates.length; i++) {
                float k = rates[i] / fps, whole = Math.round(k);
                if (whole < 1 || Math.abs(k - whole) / whole > .017f || rates[i] < 47) continue;
                if (best < 0 || rates[i] > rates[best]) best = i;
            }
            if (best >= 0) return best;
        }
        for (int i = 0; i < rates.length; i++) if (best < 0 || rates[i] > rates[best]) best = i;
        return best;
    }

    public static String resolution(int w, int h) {
        int a = Math.max(w, h), b = Math.min(w, h);
        return a >= 7600 ? "8K" : a >= 3800 ? "4K" : a >= 2500 ? "1440p" : a >= 1900 ? "1080p"
                : a >= 1270 ? "720p" : b + "p";
    }

    /** "8K · HDR10 · 120 fps" */
    public static String label(int w, int h, String hdr, float fps) {
        return resolution(w, h) + (hdr.isEmpty() ? "" : " · " + hdr) + (fps > 0 ? " · " + Math.round(fps) + " fps" : "");
    }

    /** Enlace limpio al vídeo que se está viendo, para abrirlo en otra app; null si no hay ninguno. */
    public static String videoLink(String url) {
        Matcher m = Pattern.compile("https?://(?:[a-z]+\\.)?youtube\\.com/(?:watch\\?(?:[^#]*&)?v=|shorts/|live/)([\\w-]{6,}).*").matcher(url == null ? "" : url);
        return m.matches() ? "https://www.youtube.com/watch?v=" + m.group(1) : null;
    }

    /** La misma página en la web móvil o en la de ordenador, con el cambio que ofrece el propio YouTube. */
    public static String youtube(String url, boolean desktop) {
        String path = "/";
        StringBuilder query = new StringBuilder();
        String u = url == null ? "" : url;
        Matcher s = Pattern.compile("https?://youtu\\.be/([\\w-]+).*").matcher(u);
        Matcher m = Pattern.compile("https?://(?:[a-z]+\\.)?youtube\\.com(/[^?#]*)?(?:\\?([^#]*))?(?:#.*)?").matcher(u);
        if (s.matches()) {
            path = "/watch";
            query.append("v=").append(s.group(1)).append('&');
        } else if (m.matches()) {
            if (m.group(1) != null) path = m.group(1);
            for (String p : (m.group(2) == null ? "" : m.group(2)).split("&")) {
                if (!p.isEmpty() && !p.startsWith("app=") && !p.startsWith("persist_app=")) query.append(p).append('&');
            }
        }
        return "https://" + (desktop ? "www" : "m") + ".youtube.com" + path + "?" + query
                + "app=" + (desktop ? "desktop" : "m") + "&persist_app=1";
    }
}
