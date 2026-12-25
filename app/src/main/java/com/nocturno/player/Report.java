package com.nocturno.player;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.MediaCodecInfo;
import android.media.MediaCodecList;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Display;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.Locale;

/** Datos técnicos del móvil y de la prueba de pantalla, para copiarlos y saber qué admite. No lleva nada personal. */
public class Report {
    static String text(Context c, Display d, float measured, SharedPreferences prefs, String webAgent) {
        StringBuilder b = new StringBuilder("Rubí ").append(MainActivity.VERSION)
                .append("\n").append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append(", Android ")
                .append(Build.VERSION.RELEASE).append(" (").append(Build.VERSION.SDK_INT).append("), ").append(property("ro.build.version.emui"));
        b.append("\nPantalla: ");
        for (Display.Mode m : d.getSupportedModes()) {
            b.append(m.getPhysicalWidth()).append('x').append(m.getPhysicalHeight()).append('@')
                    .append(String.format(Locale.ROOT, "%.1f", m.getRefreshRate())).append(' ');
        }
        b.append("\nHercios: dice ").append(Math.round(d.getRefreshRate())).append(", medidos ").append(Math.round(measured))
                .append(savingPower(c) ? ", con ahorro de energía" : "");
        b.append("\nHDR que anuncia la pantalla: ").append(Arrays.toString(Device.hdrTypes(d)));
        b.append("\nConversor: ").append(HdrView.facts).append(PlayerService.pipeError == null ? "" : " / " + PlayerService.pipeError);
        int glow = prefs.getInt("glow", -1);
        b.append("\nTiras que brillan: ").append(glow < 0 ? "sin contestar" : glow == 0 ? "ninguna"
                : ((glow & 1) != 0 ? "1 " : "") + ((glow & 2) != 0 ? "2 " : "") + ((glow & 4) != 0 ? "3" : ""));
        PlayerService s = PlayerService.inst;
        if (s != null && s.info != null) {
            b.append("\nÚltimo vídeo: ").append(s.info.label()).append(", ").append(s.info.codec).append(", salida ").append(s.output);
        }
        b.append("\nDecodificadores:").append(decoders());
        if (webAgent != null) b.append("\nWeb: ").append(webAgent.replaceFirst(".*(Chrome/[\\d.]+).*", "$1"));
        return b.toString();
    }

    private static String decoders() {
        StringBuilder b = new StringBuilder();
        try {
            for (MediaCodecInfo ci : new MediaCodecList(MediaCodecList.REGULAR_CODECS).getCodecInfos()) {
                String n = ci.getName().toLowerCase(Locale.ROOT);
                if (ci.isEncoder() || n.startsWith("omx.google.") || n.startsWith("c2.android.")) continue;
                for (String type : ci.getSupportedTypes()) {
                    if (!type.matches("video/(hevc|av01|x-vnd\\.on2\\.vp9|dolby-vision|avc)")) continue;
                    MediaCodecInfo.CodecCapabilities k = ci.getCapabilitiesForType(type);
                    b.append("\n  ").append(ci.getName()).append(" perfiles");
                    java.util.TreeSet<Integer> seen = new java.util.TreeSet<Integer>();
                    for (MediaCodecInfo.CodecProfileLevel p : k.profileLevels) seen.add(p.profile);
                    for (int p : seen) b.append(' ').append(Integer.toHexString(p));
                    b.append(", 8K ").append(k.getVideoCapabilities().isSizeSupported(7680, 4320) ? "sí" : "no");
                }
            }
        } catch (RuntimeException e) {
            b.append(" no se pueden leer");
        }
        return b.toString();
    }

    /** También el ahorro propio de Huawei, que Android no siempre ve. */
    static boolean savingPower(Context c) {
        return ((PowerManager) c.getSystemService(Context.POWER_SERVICE)).isPowerSaveMode()
                || Settings.System.getInt(c.getContentResolver(), "SmartModeStatus", 0) == 4;
    }

    private static String property(String name) {
        try {
            java.lang.Process p = Runtime.getRuntime().exec(new String[]{"getprop", name});
            BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
            try {
                String s = r.readLine();
                return s == null || s.isEmpty() ? "sin EMUI" : s;
            } finally {
                r.close();
            }
        } catch (Exception e) {
            return "?";
        }
    }
}
