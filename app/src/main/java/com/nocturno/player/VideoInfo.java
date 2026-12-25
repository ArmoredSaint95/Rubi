package com.nocturno.player;

import android.content.Context;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;

/** Lo que dice un archivo sobre su vídeo: tamaño, fps, formato, bits y HDR. */
public class VideoInfo {
    // Mismos números que Display.HdrCapabilities
    static final int SDR = 0, DOLBY = 1, HDR10 = 2, HLG = 3, HDR10_PLUS = 4;
    static final String[] HDR_NAMES = {"", "Dolby Vision", "HDR10", "HDR HLG", "HDR10+"};

    int w, h, hdr, bits, bitrate;
    float fps;
    String codec;

    String label() { return Quality.label(w, h, HDR_NAMES[hdr], fps); }

    /** Lee el archivo; hay que llamarlo fuera del hilo principal. Devuelve null si no hay vídeo o no se puede leer. */
    static VideoInfo read(Context c, Uri u) {
        MediaExtractor ex = new MediaExtractor();
        try {
            ex.setDataSource(c, u, null);
            for (int i = 0; i < ex.getTrackCount(); i++) {
                MediaFormat f = ex.getTrackFormat(i);
                String mime = f.getString(MediaFormat.KEY_MIME);
                if (mime == null || !mime.startsWith("video/")) continue;
                VideoInfo v = new VideoInfo(f, mime);
                if (v.fps <= 0) v.fps = measure(ex, i);
                return v;
            }
        } catch (Exception ignored) { // sin datos técnicos, el vídeo se reproduce igual
        } finally {
            ex.release();
        }
        return null;
    }

    private VideoInfo(MediaFormat f, String mime) {
        w = (int) number(f, MediaFormat.KEY_WIDTH);
        h = (int) number(f, MediaFormat.KEY_HEIGHT);
        bitrate = (int) number(f, MediaFormat.KEY_BIT_RATE);
        float r = number(f, MediaFormat.KEY_FRAME_RATE);
        fps = r > 0 ? Quality.usual(r) : 0;

        boolean vp9 = mime.equals("video/x-vnd.on2.vp9"), avc = mime.equals("video/avc"),
                hevc = mime.equals("video/hevc"), av1 = mime.equals("video/av01");
        codec = hevc ? "HEVC" : avc ? "H.264" : av1 ? "AV1" : vp9 ? "VP9" : mime.equals("video/x-vnd.on2.vp8") ? "VP8"
                : mime.equals("video/dolby-vision") ? "Dolby Vision" : mime.equals("video/mp4v-es") ? "MPEG-4"
                : mime.substring(6).toUpperCase(java.util.Locale.ROOT);

        // Claves de Android 7+: color-transfer 6 = ST 2084 (PQ), 7 = HLG
        int transfer = (int) number(f, "color-transfer"), profile = (int) number(f, "profile");
        if (mime.equals("video/dolby-vision")) hdr = DOLBY;
        else if (transfer == 7) hdr = HLG;
        else if (transfer == 6 || f.containsKey("hdr-static-info") || (hevc || av1 || vp9) && profile >= 0x1000) hdr = HDR10;
        if (hdr == HDR10 && (f.containsKey("hdr10-plus-info") || (hevc || av1) && profile == 0x2000
                || vp9 && profile >= 0x4000)) hdr = HDR10_PLUS;

        if (hdr != SDR || (hevc || av1) && profile == 2 || vp9 && profile >= 4 || avc && profile == 0x10) bits = 10;
        else if (profile > 0) bits = 8;
    }

    private static float number(MediaFormat f, String key) {
        if (!f.containsKey(key)) return 0;
        try {
            return f.getInteger(key);
        } catch (RuntimeException e) {
            try {
                return f.getFloat(key);
            } catch (RuntimeException e2) {
                return 0;
            }
        }
    }

    /** Si el archivo no declara los fps, se miden con los primeros fotogramas. */
    private static float measure(MediaExtractor ex, int track) {
        ex.selectTrack(track);
        long[] t = new long[64];
        int n = 0;
        while (n < t.length) {
            long time = ex.getSampleTime();
            if (time < 0) break;
            t[n++] = time;
            if (!ex.advance()) break;
        }
        return Quality.fps(t, n);
    }
}
