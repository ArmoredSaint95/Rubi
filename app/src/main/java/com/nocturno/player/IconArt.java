package com.nocturno.player;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Build;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

/** Un icono para la pantalla de inicio: uno de los que trae la app o una foto de la persona, encuadrada. */
public class IconArt {
    static final String[] NAMES = {"Rubí claro", "Rubí noche", "Onda"};
    static final float MAX_ZOOM = 2.2f;
    // La versión 3.1 guardaba la foto ya recortada en el segundo archivo.
    private static final String FILE = "imagen", OLD_FILE = "icono.png";

    float zoom = 1f;
    final float minZoom;
    private final Bitmap source;
    private final int w, h;
    private final float cx, cy, side;
    private final boolean margins;
    private final BitmapShader shader;
    private final Matrix matrix = new Matrix();
    private final RectF rect = new RectF();
    private final Paint image = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG),
            white = new Paint(Paint.ANTI_ALIAS_FLAG);

    private IconArt(Bitmap b, float[] box) {
        source = b;
        w = b.getWidth();
        h = b.getHeight();
        margins = box != null;
        cx = margins ? box[0] : w / 2f;
        cy = margins ? box[1] : h / 2f;
        side = margins ? box[2] : Math.min(w, h);
        minZoom = margins ? .6f : 1f; // sin márgenes lisos no hay con qué rellenar alrededor
        shader = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        white.setColor(0xFFFFFFFF);
    }

    /** Iconos propios de la app, dibujados al momento. */
    static IconArt preset(int i) {
        Bitmap b = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        boolean dark = i == 1;
        p.setShader(new LinearGradient(0, 0, 0, 512, dark ? 0xFF4A0D14 : 0xFFFFFFFF, dark ? 0xFF100E12 : 0xFFDADCE2, Shader.TileMode.CLAMP));
        c.drawPaint(p);
        p.setShader(null);
        if (i == 2) { // barras de sonido con la silueta del rubí
            int[][] bars = {{94, 176, 262}, {164, 132, 338}, {234, 132, 412}, {304, 132, 338}, {374, 176, 262}};
            for (int[] r : bars) {
                p.setShader(new LinearGradient(0, r[1], 0, r[2], 0xFFFF5A50, 0xFF96060F, Shader.TileMode.CLAMP));
                c.drawRoundRect(new RectF(r[0], r[1], r[0] + 44, r[2]), 22, 22, p);
            }
        } else {
            c.translate(106, 116);
            c.scale(3, 3);
            p.setStyle(Paint.Style.FILL_AND_STROKE);
            p.setStrokeWidth(.5f);
            p.setStrokeJoin(Paint.Join.ROUND);
            Gem.faces(c, p);
        }
        return new IconArt(b, null);
    }

    static IconArt open(Context c, Uri u) throws IOException {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        decode(c, u, o);
        if (o.outWidth <= 0 || o.outHeight <= 0) throw new IOException("no es una imagen");
        o.inJustDecodeBounds = false;
        o.inSampleSize = 1;
        while (Math.min(o.outWidth, o.outHeight) / (o.inSampleSize * 2) >= 720) o.inSampleSize *= 2;
        Bitmap b = decode(c, u, o);
        if (b == null) throw new IOException("no es una imagen");
        int turn = rotation(c, u);
        if (turn != 0) {
            Matrix m = new Matrix();
            m.setRotate(turn);
            b = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
        }
        return framed(b);
    }

    private static IconArt framed(Bitmap b) {
        int[] px = new int[b.getWidth() * b.getHeight()];
        b.getPixels(px, 0, b.getWidth(), 0, 0, b.getWidth(), b.getHeight());
        return new IconArt(b, Margins.find(px, b.getWidth(), b.getHeight()));
    }

    private static InputStream stream(Context c, Uri u) throws IOException {
        InputStream in = c.getContentResolver().openInputStream(u);
        if (in == null) throw new FileNotFoundException();
        return in;
    }

    private static Bitmap decode(Context c, Uri u, BitmapFactory.Options o) throws IOException {
        InputStream in = stream(c, u);
        try {
            return BitmapFactory.decodeStream(in, null, o);
        } finally {
            in.close();
        }
    }

    /** Las fotos hechas con el móvil girado guardan el giro aparte (se puede leer desde Android 7). */
    private static int rotation(Context c, Uri u) {
        if (Build.VERSION.SDK_INT < 24) return 0;
        try {
            InputStream in = stream(c, u);
            try {
                int r = ExifInterface.class.getConstructor(InputStream.class).newInstance(in)
                        .getAttributeInt(ExifInterface.TAG_ORIENTATION, 1);
                return r == 6 ? 90 : r == 3 ? 180 : r == 8 ? 270 : 0;
            } finally {
                in.close();
            }
        } catch (Exception e) {
            return 0;
        }
    }

    /** Dibuja en un cuadrado de lado size; el encuadre elegido ocupa los visible px centrales. */
    void draw(Canvas c, float x, float y, float size, float radius, float visible) {
        float s = side / zoom, k = visible / s, px = cx, py = cy;
        if (!margins) {
            px = Zoom.clamp(cx, s / 2, w - s / 2);
            py = Zoom.clamp(cy, s / 2, h - s / 2);
        }
        matrix.setScale(k, k);
        matrix.postTranslate(x + size / 2 - px * k, y + size / 2 - py * k);
        shader.setLocalMatrix(matrix);
        image.setShader(shader);
        rect.set(x, y, x + size, y + size);
        c.drawRoundRect(rect, radius, radius, white); // fondo para las imágenes transparentes
        c.drawRoundRect(rect, radius, radius, image);
    }

    /** Se dibuja al doble y se reduce, para que quede nítido. */
    Bitmap render(int size, float visiblePart, float radiusPart) {
        Bitmap big = Bitmap.createBitmap(size * 2, size * 2, Bitmap.Config.ARGB_8888);
        draw(new Canvas(big), 0, 0, size * 2, size * 2 * radiusPart, size * 2 * visiblePart);
        return Bitmap.createScaledBitmap(big, size, size, true);
    }

    // ---- La foto propia se guarda en el almacenamiento privado de la app, para volver a elegirla ----

    static IconArt own(Context c, float zoom) {
        File now = new File(c.getFilesDir(), FILE), old = new File(c.getFilesDir(), OLD_FILE);
        try {
            if (now.exists()) {
                IconArt a = framed(BitmapFactory.decodeFile(now.getPath()));
                a.zoom = Zoom.clamp(zoom, a.minZoom, MAX_ZOOM);
                return a;
            }
            if (old.exists()) return new IconArt(BitmapFactory.decodeFile(old.getPath()), null);
        } catch (RuntimeException | OutOfMemoryError e) { // archivo dañado: como si no hubiera foto
        }
        return null;
    }

    static boolean hasOwn(Context c) {
        return new File(c.getFilesDir(), FILE).exists() || new File(c.getFilesDir(), OLD_FILE).exists();
    }

    void save(Context c) throws IOException {
        FileOutputStream out = c.openFileOutput(FILE, Context.MODE_PRIVATE);
        try {
            boolean ok = source.hasAlpha() ? source.compress(Bitmap.CompressFormat.PNG, 100, out)
                    : source.compress(Bitmap.CompressFormat.JPEG, 95, out);
            if (!ok) throw new IOException("no se pudo guardar");
        } finally {
            out.close();
        }
        c.deleteFile(OLD_FILE);
    }
}
