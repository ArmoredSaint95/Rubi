package com.nocturno.player;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.TextView;

/** Una célula con una cámara: al tocarla se estira, se divide en dos y cada mitad es una cuenta de Instagram. */
public class SocialCell extends FrameLayout {
    static final int HEIGHT = 132; // dp
    private static final String[] USERS = {"luisgonzalezbarbosa", "la.santa.armadura"};

    private final float dp;
    private final TextView[] names = new TextView[2];
    private final Paint body = new Paint(Paint.ANTI_ALIAS_FLAG), glass = new Paint(Paint.ANTI_ALIAS_FLAG),
            line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path neck = new Path();
    private final RectF r = new RectF();
    private ValueAnimator anim;
    private float t; // 0 = una célula, 1 = dos

    public SocialCell(Context c) {
        super(c);
        dp = getResources().getDisplayMetrics().density;
        setWillNotDraw(false);
        glass.setColor(0x40FFFFFF);
        line.setColor(0xFFFFFFFF);
        line.setStyle(Paint.Style.STROKE);
        for (int i = 0; i < 2; i++) {
            final String user = USERS[i];
            TextView n = new TextView(c);
            n.setText("@" + user);
            n.setTextColor(0xFFFFFFFF);
            n.setTextSize(15);
            n.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            n.setGravity(Gravity.CENTER);
            n.setVisibility(INVISIBLE);
            n.setOnClickListener(new OnClickListener() {
                @Override public void onClick(View v) {
                    try {
                        getContext().startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.instagram.com/" + user + "/")));
                    } catch (Exception ignored) { // sin navegador; el nombre queda a la vista
                    }
                }
            });
            addView(n, new LayoutParams(Math.round(232 * dp), Math.round(52 * dp),
                    Gravity.CENTER_HORIZONTAL | (i == 0 ? Gravity.TOP : Gravity.BOTTOM)));
            names[i] = n;
        }
        setContentDescription("Instagram");
        setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { toggle(); }
        });
    }

    private void toggle() {
        final boolean open = t < .5f;
        if (anim != null) anim.cancel();
        if (!open) for (TextView n : names) n.setVisibility(INVISIBLE);
        anim = ValueAnimator.ofFloat(t, open ? 1 : 0);
        anim.setDuration(850);
        anim.setInterpolator(new AccelerateDecelerateInterpolator());
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator a) {
                t = (Float) a.getAnimatedValue();
                invalidate();
            }
        });
        anim.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator a) {
                if (t == 1) for (TextView n : names) {
                    n.setAlpha(0);
                    n.setVisibility(VISIBLE);
                    n.animate().alpha(1).setDuration(180);
                }
            }
        });
        anim.start();
    }

    @Override protected void onDraw(Canvas g) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f, end = cy - 26 * dp;
        float split = Math.min(1, t / .6f), grow = Math.max(0, (t - .6f) / .4f);
        float d = end * split, rad = (30 - 4 * split) * dp, half = rad + (116 * dp - rad) * grow;
        body.setShader(new LinearGradient(0, 0, 0, getHeight(), 0xFFF04A44, 0xFF96060F, Shader.TileMode.CLAMP));

        float reach = d / rad; // a partir de 1.4 radios el cuello se rompe
        if (d > 0 && reach < 1.4f) {
            float side = rad * .92f, waist = side * (1 - reach / 1.4f);
            float lift = rad * .39f;
            neck.reset();
            neck.moveTo(cx - side, cy - d + lift);
            neck.quadTo(cx - waist, cy, cx - side, cy + d - lift);
            neck.lineTo(cx + side, cy + d - lift);
            neck.quadTo(cx + waist, cy, cx + side, cy - d + lift);
            neck.close();
            g.drawPath(neck, body);
        }
        for (int i = -1; i <= 1; i += 2) {
            r.set(cx - half, cy + i * d - rad, cx + half, cy + i * d + rad);
            g.drawRoundRect(r, rad, rad, body);
        }
        for (int i = -1; i <= 1; i += 2) { // brillo de burbuja
            if (d == 0 && i > 0) break;
            r.set(cx - half + rad * .45f, cy + i * d - rad * .78f, cx + half - rad * .45f, cy + i * d - rad * .3f);
            g.drawRoundRect(r, rad * .24f, rad * .24f, glass);
        }
        float seen = Math.max(0, 1 - t / .35f); // la cámara se desvanece al dividirse
        if (seen > 0) {
            line.setAlpha(Math.round(255 * seen));
            line.setStrokeWidth(2.4f * dp);
            r.set(cx - 13 * dp, cy - 9 * dp, cx + 13 * dp, cy + 10 * dp);
            g.drawRoundRect(r, 4 * dp, 4 * dp, line);
            g.drawCircle(cx, cy + .5f * dp, 5 * dp, line);
            g.drawLine(cx - 5 * dp, cy - 12.5f * dp, cx + 5 * dp, cy - 12.5f * dp, line);
        }
    }
}
