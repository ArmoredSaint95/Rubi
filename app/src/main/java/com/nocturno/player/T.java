package com.nocturno.player;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Textos en el idioma elegido. El original está en español: assets/idiomas/es.txt tiene una frase por línea y
 * los demás archivos llevan la traducción en la misma línea. {0} y {1} son huecos y \n es un salto.
 */
public class T {
    static final String[] CODES = {"es", "en", "fr", "de", "it", "pt", "ru", "zh", "ja", "ko"};
    static final String[] NAMES = {"Español", "English", "Français", "Deutsch", "Italiano", "Português", "Русский", "中文", "日本語", "한국어"};

    private static Map<String, String> texts = new HashMap<String, String>();
    private static String loaded = "es";

    /** Idioma guardado; null si la persona aún no ha elegido. */
    static String chosen(SharedPreferences p) { return p.getString("lang", null); }

    /** Posición del idioma del móvil en la lista; inglés si no está. */
    static int device() {
        String l = Locale.getDefault().getLanguage();
        for (int i = 0; i < CODES.length; i++) if (CODES[i].equals(l)) return i;
        return 1;
    }

    static void init(Context c) {
        String lang = chosen(c.getSharedPreferences("app", Context.MODE_PRIVATE));
        if (lang == null) lang = CODES[device()];
        if (lang.equals(loaded)) return;
        Map<String, String> m = new HashMap<String, String>();
        try {
            if (!lang.equals("es")) {
                List<String> from = lines(c, "es"), to = lines(c, lang);
                for (int i = 0; i < from.size() && i < to.size(); i++) if (!to.get(i).isEmpty()) m.put(from.get(i), to.get(i));
            }
        } catch (IOException ignored) { // sin traducción se queda en español
        }
        texts = m;
        loaded = lang;
    }

    private static List<String> lines(Context c, String lang) throws IOException {
        InputStream in = c.getAssets().open("idiomas/" + lang + ".txt");
        try {
            BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
            List<String> l = new ArrayList<String>();
            for (String s; (s = r.readLine()) != null; ) l.add(s.replace("\\n", "\n"));
            return l;
        } finally {
            in.close();
        }
    }

    static String r(String spanish, Object... values) {
        String s = texts.get(spanish);
        if (s == null) s = spanish;
        for (int i = 0; i < values.length; i++) s = s.replace("{" + i + "}", String.valueOf(values[i]));
        return s;
    }

    /** Las listas guardan "Vídeo · 4K…" en español; solo se traduce la primera palabra, al enseñarlo. */
    static String sub(String s) {
        int i = s.indexOf(" · ");
        return i < 0 ? r(s) : r(s.substring(0, i)) + s.substring(i);
    }
}
