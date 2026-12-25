package com.nocturno.player;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.view.View;

/** El rubí de la app, con un destello que lo recorre; o el icono que la persona haya elegido en su móvil. */
public class Gem extends View {
    // color y vértices (x, y) de cada cara, en una rejilla de 100 x 96
    static final int[][] FACES = {
            {0xFFE8453F, 24, 6, 4, 34, 30, 34},
            {0xFFFF8A80, 24, 6, 50, 6, 30, 34},
            {0xFFFF6259, 50, 6, 30, 34, 70, 34},
            {0xFFF04A44, 50, 6, 76, 6, 70, 34},
            {0xFFC4161C, 76, 6, 70, 34, 96, 34},
            {0xFFD0202A, 4, 34, 30, 34, 50, 90},
            {0xFFE6262C, 30, 34, 70, 34, 50, 90},
            {0xFF96060F, 70, 34, 96, 34, 50, 90}};

    static IconArt custom;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG), shine = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path outline = new Path();
    private final long start = System.currentTimeMillis();

    public Gem(Context c) {
        super(c);
        paint.setStyle(Paint.Style.FILL_AND_STROKE);
        paint.setStrokeWidth(.5f);
        paint.setStrokeJoin(Paint.Join.ROUND);
        outline.moveTo(24, 6);
        outline.lineTo(76, 6);
        outline.lineTo(96, 34);
        outline.lineTo(50, 90);
        outline.lineTo(4, 34);
        outline.close();
        shine.setShader(new LinearGradient(0, 0, 22, 8, new int[]{0x00FFFFFF, 0x99FFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
        setContentDescription("Dibujo de la app");
    }

    /** Dibuja las caras en la rejilla de 100 x 96. */
    static void faces(Canvas g, Paint paint) {
        Path path = new Path();
        for (int[] f : FACES) {
            path.reset();
            path.moveTo(f[1], f[2]);
            path.lineTo(f[3], f[4]);
            path.lineTo(f[5], f[6]);
            path.close();
            paint.setColor(f[0]);
            g.drawPath(path, paint);
        }
    }

    @Override protected void onDraw(Canvas g) {
        if (custom != null) {
            float d = Math.min(getWidth(), getHeight());
            custom.draw(g, (getWidth() - d) / 2, (getHeight() - d) / 2, d, d * .24f, d);
            postInvalidateDelayed(400); // por si se cambia mientras está a la vista
            return;
        }
        float s = Math.min(getWidth() / 100f, getHeight() / 96f);
        g.save();
        g.translate((getWidth() - 100 * s) / 2, (getHeight() - 96 * s) / 2);
        g.scale(s, s);
        faces(g, paint);
        float t = (System.currentTimeMillis() - start) % 2600 / 1100f;
        if (t < 1) {
            g.clipPath(outline);
            g.translate(-40 + 150 * t, 0);
            g.drawRect(0, 0, 60, 96, shine);
        }
        g.restore();
        postInvalidateDelayed(33);
    }
}
