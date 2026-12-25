package com.nocturno.player;

import android.media.MediaCodecInfo;
import android.media.MediaCodecList;
import android.os.Build;
import android.view.Display;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Lo que pueden dar la pantalla y los decodificadores de este móvil. */
public class Device {
    private static int k8 = -1, k4; // fps máximos a 8K y a 4K; -1 = sin mirar

    /** Tipos de HDR de la pantalla (Android 7+, por reflexión para compilar con el SDK 23). */
    static int[] hdrTypes(Display d) {
        if (Build.VERSION.SDK_INT < 24) return new int[0];
        try {
            Object caps = Display.class.getMethod("getHdrCapabilities").invoke(d);
            int[] t = caps == null ? null : (int[]) caps.getClass().getMethod("getSupportedHdrTypes").invoke(caps);
            return t == null ? new int[0] : t;
        } catch (Exception e) {
            return new int[0];
        }
    }

    private static boolean has(int[] types, int type) {
        for (int t : types) if (t == type) return true;
        return false;
    }

    /** ¿La pantalla entiende ese HDR tal cual? Una HDR10 también enseña HDR10+, y al revés. */
    static boolean direct(Display d, int hdr) {
        int[] t = hdrTypes(d);
        return has(t, hdr) || hdr == VideoInfo.HDR10_PLUS && has(t, VideoInfo.HDR10)
                || hdr == VideoInfo.HDR10 && has(t, VideoInfo.HDR10_PLUS);
    }

    /** ¿Se puede ver en HDR, aunque haya que convertirlo? HLG se convierte a HDR10. */
    static boolean shows(Display d, int hdr) {
        return hdr != VideoInfo.SDR && (direct(d, hdr) || hdr == VideoInfo.HLG && direct(d, VideoInfo.HDR10));
    }

    private static List<Display.Mode> modes(Display d) {
        List<Display.Mode> r = new ArrayList<Display.Mode>();
        Display.Mode now = d.getMode();
        for (Display.Mode m : d.getSupportedModes()) {
            if (m.getPhysicalWidth() == now.getPhysicalWidth() && m.getPhysicalHeight() == now.getPhysicalHeight()) r.add(m);
        }
        return r;
    }

    static int maxHz(Display d) {
        float max = d.getRefreshRate();
        for (Display.Mode m : modes(d)) max = Math.max(max, m.getRefreshRate());
        return Math.round(max);
    }

    /** El modo de pantalla más rápido que encaja con esos fps (0 = sin vídeo). */
    static Display.Mode best(Display d, float fps) {
        List<Display.Mode> all = modes(d);
        float[] rates = new float[all.size()];
        for (int i = 0; i < rates.length; i++) rates[i] = all.get(i).getRefreshRate();
        int i = Quality.pickRate(fps, rates);
        return i < 0 ? d.getMode() : all.get(i);
    }

    /** Qué puede con el vídeo y qué da la pantalla, en una frase. */
    static String summary(Display d) {
        if (k8 < 0) readCodecs();
        int[] types = hdrTypes(d), order = {VideoInfo.HDR10, VideoInfo.HDR10_PLUS, VideoInfo.HLG, VideoInfo.DOLBY};
        StringBuilder names = new StringBuilder();
        for (int t : order) {
            if (has(types, t)) names.append(names.length() == 0 ? "" : ", ").append(t == VideoInfo.HLG ? "HLG" : VideoInfo.HDR_NAMES[t]);
        }
        return (k8 > 0 ? T.r("Tu móvil reproduce 8K a {0} fps y 4K a {1} fps.", k8, Math.max(k4, k8))
                : k4 > 0 ? T.r("Tu móvil reproduce 4K a {0} fps, pero no 8K.", k4) : T.r("Tu móvil no indica soporte de 4K ni 8K."))
                + " " + (names.length() == 0 ? T.r("Pantalla de {0} Hz, sin HDR.", maxHz(d))
                : T.r("Pantalla de {0} Hz con {1}.", maxHz(d), names));
    }

    private static void readCodecs() {
        k8 = k4 = 0;
        try {
            for (MediaCodecInfo ci : new MediaCodecList(MediaCodecList.REGULAR_CODECS).getCodecInfos()) {
                String n = ci.getName().toLowerCase(Locale.ROOT);
                // Los de Google son por programa: no dan para vídeos tan grandes.
                if (ci.isEncoder() || n.startsWith("omx.google.") || n.startsWith("c2.android.")) continue;
                for (String type : ci.getSupportedTypes()) {
                    if (!type.toLowerCase(Locale.ROOT).startsWith("video/")) continue;
                    MediaCodecInfo.VideoCapabilities v = ci.getCapabilitiesForType(type).getVideoCapabilities();
                    if (v == null) continue;
                    k8 = Math.max(k8, fps(v, 7680, 4320));
                    k4 = Math.max(k4, fps(v, 3840, 2160));
                }
            }
        } catch (RuntimeException ignored) { // se dice que no hay datos
        }
    }

    private static int fps(MediaCodecInfo.VideoCapabilities v, int w, int h) {
        if (!v.isSizeSupported(w, h)) return 0;
        try {
            int f = (int) Math.round(v.getSupportedFrameRatesFor(w, h).getUpper());
            return f < 23 ? 0 : Math.min(f, 240);
        } catch (RuntimeException e) {
            return 0;
        }
    }
}
