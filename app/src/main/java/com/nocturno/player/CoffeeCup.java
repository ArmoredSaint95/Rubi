package com.nocturno.player;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/** La tacita de café para donar, con el vapor en movimiento. */
public class CoffeeCup extends View {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF r = new RectF();
    private final Shader red = new LinearGradient(0, 42, 0, 88, 0xFFE6262C, 0xFF96060F, Shader.TileMode.CLAMP);
    private final long start = System.currentTimeMillis();

    public CoffeeCup(Context c) {
        super(c);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
    }

    @Override protected void onDraw(Canvas g) { // rejilla de 100 x 100
        float s = Math.min(getWidth(), getHeight()) / 100f;
        g.save();
        g.translate((getWidth() - 100 * s) / 2, (getHeight() - 100 * s) / 2);
        g.scale(s, s);
        double t = (System.currentTimeMillis() - start) / 1000.0;
        line.setStrokeWidth(3.5f);
        for (int i = 0; i < 3; i++) {
            path.reset();
            for (int k = 0; k <= 12; k++) {
                float y = 34 - k * 2.2f, x = 32 + i * 13 + (float) Math.sin(k * .55 + t * 2.4 + i) * (1 + k * .22f);
                if (k == 0) path.moveTo(x, y);
                else path.lineTo(x, y);
            }
            int alpha = (int) (110 + 70 * Math.sin(t * 1.7 + i * 1.3));
            line.setColor(alpha << 24 | 0x8A8D96);
            g.drawPath(path, line);
        }
        line.setColor(0xFFB10E16); // asa
        line.setStrokeWidth(7);
        r.set(62, 48, 86, 72);
        g.drawArc(r, -80, 165, false, line);
        fill.setShader(red); // taza
        path.reset();
        path.moveTo(18, 44);
        path.lineTo(72, 44);
        path.cubicTo(72, 68, 66, 86, 54, 86);
        path.lineTo(36, 86);
        path.cubicTo(24, 86, 18, 68, 18, 44);
        path.close();
        g.drawPath(path, fill);
        fill.setShader(null);
        fill.setColor(0xFFF6D7D5);
        r.set(18, 38, 72, 50);
        g.drawOval(r, fill);
        fill.setColor(0xFF5A2E1A); // café
        r.set(22, 40, 68, 49);
        g.drawOval(r, fill);
        fill.setColor(0x55FFFFFF); // brillo
        r.set(25, 53, 30, 73);
        g.drawRoundRect(r, 2.5f, 2.5f, fill);
        fill.setColor(0xFFC9CBD2); // plato
        r.set(10, 87, 80, 93);
        g.drawRoundRect(r, 3, 3, fill);
        g.restore();
        postInvalidateDelayed(40);
    }
}
