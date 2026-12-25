package com.nocturno.player;

import android.content.Context;
import android.graphics.SurfaceTexture;
import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLExt;
import android.opengl.EGLSurface;
import android.opengl.GLES11Ext;
import android.opengl.GLES30;
import android.os.Handler;
import android.os.HandlerThread;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Lienzo que enseña vídeo en HDR10 aunque el original no lo sea. Recibe las imágenes del reproductor,
 * las convierte con la gráfica (HdrShaders) y las pinta con color de 10 bits.
 */
public class HdrView extends SurfaceView implements SurfaceHolder.Callback, SurfaceTexture.OnFrameAvailableListener {
    /** Los avisos llegan en el hilo principal. */
    interface Listener {
        /** Dónde debe pintar el reproductor; null cuando deja de valer (y al volver ya no debe usarla). */
        void onInput(Surface s);

        void onError(String why);
    }

    /** Lo que se sabe de la gráfica, para el informe. */
    static volatile String facts = "sin probar";

    private static final int GL_COLORSPACE = 0x309D, BT2020_PQ = 0x3340; // EGL_KHR_gl_colorspace, EGL_EXT_gl_colorspace_bt2020_pq

    private final Handler main = new Handler();
    private final Listener listener;
    private HandlerThread thread;
    private Handler gl;
    private int mode;
    private volatile Surface input;
    private volatile int videoLong;

    // A partir de aquí, solo desde el hilo de dibujo
    private EGLDisplay display;
    private EGLContext context;
    private EGLSurface window;
    private SurfaceTexture frames;
    private final float[] matrix = {1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1};
    private int uMatrix, uShrink, width, height;
    private boolean got;

    HdrView(Context c, int mode, Listener l) {
        super(c);
        this.mode = mode;
        listener = l;
        getHolder().addCallback(this);
    }

    /** Qué conversión hacer: una de las constantes de HdrShaders. */
    void setMode(int m) {
        if (m == mode) return;
        mode = m;
        if (gl != null) restart();
    }

    void setVideoSize(int w, int h) { videoLong = Math.max(w, h); }

    @Override public void surfaceCreated(SurfaceHolder h) {
        thread = new HandlerThread("hdr");
        thread.start();
        gl = new Handler(thread.getLooper());
        restart();
    }

    @Override public void surfaceChanged(SurfaceHolder h, int format, final int w, final int hh) {
        gl.post(new Runnable() {
            @Override public void run() {
                width = w;
                height = hh;
                safeDraw();
                if (frames == null) safeDraw(); // el patrón es fijo: la segunda vez ya sale con el tamaño nuevo
            }
        });
    }

    @Override public void surfaceDestroyed(SurfaceHolder h) {
        listener.onInput(null);
        final CountDownLatch done = new CountDownLatch(1);
        gl.post(new Runnable() {
            @Override public void run() {
                close();
                done.countDown();
            }
        });
        try {
            done.await(1, TimeUnit.SECONDS); // al volver de aquí, nadie puede seguir pintando
        } catch (InterruptedException ignored) {
        }
        thread.quitSafely();
        gl = null;
    }

    private void restart() {
        listener.onInput(null);
        final Surface out = getHolder().getSurface();
        final Handler mine = gl;
        final int m = mode;
        mine.post(new Runnable() {
            @Override public void run() {
                close();
                if (m == HdrShaders.NONE) return;
                try {
                    open(out, m, mine);
                    if (m == HdrShaders.TEST) draw();
                } catch (RuntimeException e) {
                    close();
                    final String why = String.valueOf(e.getMessage());
                    facts = "falló: " + why;
                    main.post(new Runnable() {
                        @Override public void run() { listener.onError(why); }
                    });
                }
            }
        });
    }

    // ---- Hilo de dibujo ----

    private static void need(boolean ok, String why) {
        if (!ok) throw new IllegalStateException(why + " (0x" + Integer.toHexString(EGL14.eglGetError()) + ")");
    }

    private void open(Surface out, int m, Handler mine) {
        EGLDisplay d = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
        int[] version = new int[2];
        need(EGL14.eglInitialize(d, version, 0, version, 1), "la gráfica no arranca");
        display = d;
        boolean pq = m != HdrShaders.PLAIN;
        String ext = " " + EGL14.eglQueryString(d, EGL14.EGL_EXTENSIONS) + " ";
        need(!pq || ext.contains(" EGL_EXT_gl_colorspace_bt2020_pq "), "el móvil no ofrece color HDR10 a las apps");
        int bits = pq ? 10 : 8, alpha = pq ? 2 : 8;
        int[] want = {EGL14.EGL_RENDERABLE_TYPE, EGLExt.EGL_OPENGL_ES3_BIT_KHR, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT,
                EGL14.EGL_RED_SIZE, bits, EGL14.EGL_GREEN_SIZE, bits, EGL14.EGL_BLUE_SIZE, bits, EGL14.EGL_ALPHA_SIZE, alpha,
                EGL14.EGL_NONE};
        EGLConfig[] config = new EGLConfig[1];
        int[] n = new int[1];
        need(EGL14.eglChooseConfig(d, want, 0, config, 0, 1, n, 0) && n[0] > 0, "la gráfica no pinta en " + bits + " bits");
        EGLContext c = EGL14.eglCreateContext(d, config[0], EGL14.EGL_NO_CONTEXT,
                new int[]{EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE}, 0);
        need(c != null && c != EGL14.EGL_NO_CONTEXT, "sin OpenGL 3");
        context = c;
        EGLSurface w = EGL14.eglCreateWindowSurface(d, config[0], out,
                pq ? new int[]{GL_COLORSPACE, BT2020_PQ, EGL14.EGL_NONE} : new int[]{EGL14.EGL_NONE}, 0);
        need(w != null && w != EGL14.EGL_NO_SURFACE, "no se pudo abrir el lienzo HDR10");
        window = w;
        need(EGL14.eglMakeCurrent(d, w, w, c), "no se pudo usar el lienzo HDR10");
        EGL14.eglSwapInterval(d, 0); // no esperar a la pantalla: cada imagen ya lleva su momento

        String glExt = " " + GLES30.glGetString(GLES30.GL_EXTENSIONS) + " ";
        boolean yuv = glExt.contains(" GL_EXT_YUV_target "), raw = yuv && m == HdrShaders.HLG;
        int program;
        try {
            program = program(m, raw);
        } catch (RuntimeException e) {
            if (!raw) throw e;
            raw = false; // hay gráficas que anuncian esa función y luego no la compilan
            program = program(m, false);
        }
        facts = GLES30.glGetString(GLES30.GL_RENDERER) + ", HDR10 " + (pq ? "sí" : "sin usar") + ", YUV directo "
                + (raw ? "en uso" : yuv ? "sí" : "no");
        GLES30.glUseProgram(program);
        uMatrix = GLES30.glGetUniformLocation(program, "uMatrix");
        uShrink = GLES30.glGetUniformLocation(program, "uShrink");
        if (m == HdrShaders.TEST) return;

        int[] t = new int[1];
        GLES30.glGenTextures(1, t, 0);
        int target = GLES11Ext.GL_TEXTURE_EXTERNAL_OES;
        GLES30.glBindTexture(target, t[0]);
        GLES30.glTexParameteri(target, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR);
        GLES30.glTexParameteri(target, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR);
        GLES30.glTexParameteri(target, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE);
        GLES30.glTexParameteri(target, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE);
        got = false;
        frames = new SurfaceTexture(t[0]);
        frames.setOnFrameAvailableListener(this, mine);
        final Surface s = new Surface(frames);
        input = s;
        main.post(new Runnable() {
            @Override public void run() {
                if (input == s) listener.onInput(s); // si mientras tanto se cerró, ya no vale
            }
        });
    }

    private static int program(int m, boolean raw) {
        int p = GLES30.glCreateProgram();
        String[] source = {HdrShaders.VERTEX, HdrShaders.fragment(m, raw)};
        int[] type = {GLES30.GL_VERTEX_SHADER, GLES30.GL_FRAGMENT_SHADER}, ok = new int[1];
        for (int i = 0; i < 2; i++) {
            int s = GLES30.glCreateShader(type[i]);
            GLES30.glShaderSource(s, source[i]);
            GLES30.glCompileShader(s);
            GLES30.glGetShaderiv(s, GLES30.GL_COMPILE_STATUS, ok, 0);
            if (ok[0] == 0) throw new IllegalStateException("la gráfica rechaza el conversor: " + GLES30.glGetShaderInfoLog(s));
            GLES30.glAttachShader(p, s);
        }
        GLES30.glLinkProgram(p);
        GLES30.glGetProgramiv(p, GLES30.GL_LINK_STATUS, ok, 0);
        if (ok[0] == 0) throw new IllegalStateException("la gráfica rechaza el conversor: " + GLES30.glGetProgramInfoLog(p));
        return p;
    }

    @Override public void onFrameAvailable(SurfaceTexture s) {
        if (s != frames) return;
        got = true;
        safeDraw();
    }

    private void safeDraw() {
        try {
            draw();
        } catch (RuntimeException ignored) { // una imagen suelta que falla no debe parar el vídeo
        }
    }

    private void draw() {
        if (window == null || width == 0 || height == 0 || frames != null && !got) return;
        if (frames != null) {
            frames.updateTexImage();
            frames.getTransformMatrix(matrix);
        }
        GLES30.glViewport(0, 0, width, height);
        GLES30.glUniformMatrix4fv(uMatrix, 1, false, matrix, 0);
        GLES30.glUniform1i(uShrink, videoLong > Math.max(width, height) * 3 / 2 ? 1 : 0);
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4);
        if (frames != null) {
            long when = frames.getTimestamp();
            if (Math.abs(when - System.nanoTime()) < 200000000L) EGLExt.eglPresentationTimeANDROID(display, window, when);
        }
        EGL14.eglSwapBuffers(display, window);
    }

    private void close() {
        Surface s = input;
        input = null;
        if (s != null) s.release();
        if (frames != null) {
            frames.release();
            frames = null;
        }
        if (display != null) {
            EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
            if (window != null) EGL14.eglDestroySurface(display, window);
            if (context != null) EGL14.eglDestroyContext(display, context); // con él se van texturas y programas
            EGL14.eglReleaseThread();
        }
        window = null;
        context = null;
        display = null;
    }
}
