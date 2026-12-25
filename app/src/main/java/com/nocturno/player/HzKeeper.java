package com.nocturno.player;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Process;
import android.view.Choreographer;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

/**
 * Mantiene la pantalla a sus hercios máximos: una capa de 2 px, casi invisible, que pide esos hercios y se
 * redibuja en cada refresco, porque muchos móviles bajan la velocidad si ven poco movimiento. De paso, los mide.
 * Trabaja mientras esté visible.
 */
public class HzKeeper extends SurfaceView implements SurfaceHolder.Callback, Choreographer.FrameCallback {
    private final Object lock = new Object();
    private HandlerThread thread;
    private Choreographer clock;
    private boolean ready, voted, flip; // con lock
    private float rate;                 // con lock
    private long since;
    private int count;
    private volatile float hz;

    HzKeeper(Context c) {
        super(c);
        setZOrderOnTop(true);
        getHolder().setFormat(PixelFormat.TRANSLUCENT);
        getHolder().addCallback(this);
    }

    /** Hercios reales medidos en el último medio segundo; 0 si no está midiendo. */
    float measured() { return hz; }

    void ask(float r) {
        synchronized (lock) {
            if (r == rate) return;
            rate = r;
            voted = false;
        }
    }

    /** Android 11+: dice al sistema a qué velocidad va una superficie. Por reflexión, para compilar con el SDK 23. */
    static void vote(Surface s, float rate) {
        if (Build.VERSION.SDK_INT < 30 || s == null || !s.isValid()) return;
        int fixed = rate > 0 ? 1 : 0; // FRAME_RATE_COMPATIBILITY_FIXED_SOURCE
        try {
            if (Build.VERSION.SDK_INT >= 31) { // el último 1: cambiar aunque haya un parpadeo
                Surface.class.getMethod("setFrameRate", float.class, int.class, int.class).invoke(s, rate, fixed, 1);
            } else {
                Surface.class.getMethod("setFrameRate", float.class, int.class).invoke(s, rate, fixed);
            }
        } catch (Exception ignored) { // solo es una petición
        }
    }

    @Override public void surfaceCreated(SurfaceHolder h) {
        synchronized (lock) {
            ready = true;
            voted = false;
        }
        thread = new HandlerThread("hercios", Process.THREAD_PRIORITY_DISPLAY);
        thread.start();
        new Handler(thread.getLooper()).post(new Runnable() {
            @Override public void run() {
                clock = Choreographer.getInstance();
                since = 0;
                clock.postFrameCallback(HzKeeper.this);
            }
        });
    }

    @Override public void surfaceChanged(SurfaceHolder h, int f, int w, int hh) {}

    @Override public void surfaceDestroyed(SurfaceHolder h) {
        synchronized (lock) { // espera a que termine el dibujo en curso
            ready = false;
        }
        thread.quit();
        hz = 0;
    }

    @Override public void doFrame(long now) {
        if (since == 0) {
            since = now;
            count = 0;
        } else {
            count++;
            if (now - since >= 500000000L) {
                hz = count * 1e9f / (now - since);
                since = now;
                count = 0;
            }
        }
        synchronized (lock) {
            if (!ready) {
                hz = 0;
                return;
            }
            if (!voted) {
                voted = true;
                vote(getHolder().getSurface(), rate);
            }
            try {
                Canvas c = getHolder().lockCanvas();
                if (c != null) {
                    flip = !flip;
                    c.drawColor(flip ? 0x01000000 : 0x02000000, PorterDuff.Mode.SRC);
                    getHolder().unlockCanvasAndPost(c);
                }
            } catch (RuntimeException ignored) { // se intenta otra vez en el siguiente refresco
            }
        }
        clock.postFrameCallback(this);
    }
}
