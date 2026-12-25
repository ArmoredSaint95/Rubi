package com.nocturno.player;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/** Cristal translúcido: tinte claro, o rojo en lo activo, brillo en la mitad superior y borde claro. */
public class Glass extends Drawable {
    static final int BAR = 0, SELECTED = 1, BACKDROP = 2;
    private final int kind;
    private final float radius, line;
    private final Paint base = new Paint(Paint.ANTI_ALIAS_FLAG), gloss = new Paint(Paint.ANTI_ALIAS_FLAG),
            glow = new Paint(Paint.ANTI_ALIAS_FLAG), edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    Glass(int kind, float radius, float line) {
        this.kind = kind;
        this.radius = radius;
        this.line = line;
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(line);
    }

    private static LinearGradient down(float y0, float y1, int a, int b) {
        return new LinearGradient(0, y0, 0, y1, a, b, Shader.TileMode.CLAMP);
    }

    @Override protected void onBoundsChange(Rect b) {
        if (b.isEmpty()) return;
        float w = b.width(), h = b.height();
        if (kind == BACKDROP) {
            base.setShader(down(b.top, b.bottom, 0xFFFFFFFF, 0xFFDFE1E6));
            gloss.setShader(new RadialGradient(b.left + w * .15f, b.bottom, w * .8f, 0x40E6262C, 0x00E6262C, Shader.TileMode.CLAMP));
            glow.setShader(new RadialGradient(b.left + w * .95f, b.bottom - h * .04f, w * .7f, 0x2EFF6259, 0x00FF6259, Shader.TileMode.CLAMP));
            return;
        }
        boolean on = kind == SELECTED;
        base.setShader(down(b.top, b.bottom, on ? 0xF2D92229 : 0xC7F7F8FA, on ? 0xF28E060E : 0xC7D9DBE1));
        gloss.setShader(down(b.top, b.top + h * .5f, on ? 0x59FFFFFF : 0xB3FFFFFF, on ? 0x12FFFFFF : 0x40FFFFFF));
        glow.setShader(new RadialGradient(b.exactCenterX(), b.bottom, Math.max(1, w * .5f),
                on ? 0x80FF5A4F : 0x1AE6262C, 0x00FF5A4F, Shader.TileMode.CLAMP));
        edge.setShader(down(b.top, b.bottom, on ? 0x99FFB3AD : 0xFFFFFFFF, on ? 0xFF7A040B : 0x66808490));
    }

    @Override public void draw(Canvas c) {
        Rect b = getBounds();
        r.set(b);
        if (kind == BACKDROP) {
            c.drawRect(r, base);
            c.drawRect(r, gloss);
            c.drawRect(r, glow);
            return;
        }
        r.inset(line / 2, line / 2);
        c.drawRoundRect(r, radius, radius, base);
        c.drawRoundRect(r, radius, radius, glow);
        c.save();
        c.clipRect(b.left, b.top, b.right, b.top + b.height() * .5f); // corte neto del brillo
        c.drawRoundRect(r, radius, radius, gloss);
        c.restore();
        c.drawRoundRect(r, radius, radius, edge);
    }

    @Override public void setAlpha(int a) {}
    @Override public void setColorFilter(ColorFilter f) {}
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
