package com.nocturno.player;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.MediaPlayer;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.PersistableBundle;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.Display;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.WindowManager;

import java.util.ArrayList;
import java.util.List;

/** Reproduce en primer plano del sistema: sigue sonando con la pantalla bloqueada. */
public class PlayerService extends Service implements AudioManager.OnAudioFocusChangeListener {
    static final String CHANNEL = "player";
    static final String PLAY = "play", TOGGLE = "toggle", NEXT = "next", PREV = "prev", STOP = "stop";

    static PlayerService inst;
    private static List<Item> pending;
    private static int pendingIndex;
    private static SurfaceHolder holder;   // lienzo normal
    private static Surface pipe;           // entrada del conversor HDR
    static String pipeError;               // por qué no funciona el conversor en este móvil; null si va bien
    static Runnable changed;               // la pantalla se entera al momento de que ha cambiado la salida

    final List<Item> queue = new ArrayList<Item>();
    int index;
    int videoW, videoH;
    VideoInfo info;            // datos técnicos del vídeo abierto; null si es audio o no se pueden leer
    int output;                // HdrShaders.NONE = directo a la pantalla; otro valor = pasa por el conversor
    boolean smooth;            // sacar por la gráfica los vídeos de muchos fps, si el móvil frena los normales
    String error;
    float speed = 1f;
    long sleepAt;              // elapsedRealtime; 0 = sin temporizador
    boolean stopAtEnd;

    private MediaPlayer mp;
    private boolean prepared, loading, wantPlay, resumeOnFocus;
    private int retries, ticks, opening;
    private MediaSession session;
    private AudioManager audio;
    private WifiManager.WifiLock wifi;
    private SharedPreferences prefs;
    private final Handler handler = new Handler();

    static void play(Context c, List<Item> items, int i) {
        pending = new ArrayList<Item>(items);
        pendingIndex = i;
        c.startService(new Intent(c, PlayerService.class).setAction(PLAY));
    }

    static void setHolder(SurfaceHolder h) {
        holder = h;
        if (inst != null && inst.output == HdrShaders.NONE) inst.attach();
    }

    static void setPipe(Surface s) {
        pipe = s;
        if (inst != null && inst.output != HdrShaders.NONE) inst.attach();
    }

    /** El conversor no funciona en este móvil: se sigue por la vía normal. */
    static void pipeFailed(String why) {
        pipeError = why;
        if (inst == null || inst.output == HdrShaders.NONE) return;
        inst.output = HdrShaders.NONE;
        inst.attach();
        if (changed != null) changed.run();
    }

    private void attach() {
        if (mp == null) return;
        try {
            if (output == HdrShaders.NONE) mp.setDisplay(holder);
            else mp.setSurface(pipe);
        } catch (RuntimeException ignored) { // el lienzo se acaba de cerrar: el sonido sigue
        }
    }

    /** Por dónde sacar el vídeo para que se vea en HDR en esta pantalla. */
    private int chooseOutput() {
        if (info == null || pipeError != null) return HdrShaders.NONE;
        if (info.hdr == VideoInfo.HLG) {
            int way = prefs.getInt("hdrWay", 0), glow = prefs.getInt("glow", -1);
            if (way != 0) return way == 2 ? HdrShaders.HLG : HdrShaders.NONE;
            if (glow >= 0) return (glow & 2) == 0 && (glow & 4) != 0 ? HdrShaders.HLG : HdrShaders.NONE; // lo que se vio en la prueba
            Display d = ((WindowManager) getSystemService(WINDOW_SERVICE)).getDefaultDisplay();
            return !Device.direct(d, VideoInfo.HLG) && Device.direct(d, VideoInfo.HDR10) ? HdrShaders.HLG : HdrShaders.NONE;
        }
        if (info.hdr != VideoInfo.SDR) return HdrShaders.NONE;
        if (prefs.getBoolean("boost", false)) return HdrShaders.BOOST;
        return smooth && info.fps > 61 ? HdrShaders.PLAIN : HdrShaders.NONE;
    }

    /** Vuelve a abrir el vídeo en el mismo punto, para aplicar un cambio de imagen. */
    void reopen() {
        if (mp == null && !loading) return;
        boolean play = wantPlay;
        open(Math.max(1, position()));
        wantPlay = play;
        publish();
    }

    private final BroadcastReceiver noisy = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            pause(); // auriculares desconectados
        }
    };

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (sleepAt > 0 && SystemClock.elapsedRealtime() >= sleepAt) {
                sleepAt = 0;
                pause();
            }
            if (++ticks % 5 == 0 && isPlaying()) savePosition();
            handler.postDelayed(this, 1000);
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        inst = this;
        T.init(this);
        prefs = getSharedPreferences("app", MODE_PRIVATE);
        speed = prefs.getFloat("speed", 1f);
        audio = (AudioManager) getSystemService(AUDIO_SERVICE);
        wifi = ((WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE))
                .createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "rubi:wifi");
        wifi.setReferenceCounted(false);
        createChannel();
        session = new MediaSession(this, "Rubí");
        session.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS | MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);
        session.setCallback(new MediaSession.Callback() {
            @Override public void onPlay() { resume(); }
            @Override public void onPause() { pause(); }
            @Override public void onSkipToNext() { skip(1); }
            @Override public void onSkipToPrevious() { previous(); }
            @Override public void onFastForward() { seekBy(30000); }
            @Override public void onRewind() { seekBy(-10000); }
            @Override public void onSeekTo(long pos) { seekTo((int) pos); }
            @Override public void onStop() { stopSelf(); }
        });
        session.setSessionActivity(openApp());
        session.setActive(true);
        registerReceiver(noisy, new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY));
        handler.post(tick);
    }

    @Override public int onStartCommand(Intent in, int flags, int id) {
        String a = in == null ? null : in.getAction();
        if (PLAY.equals(a) && pending != null) {
            savePosition();
            queue.clear();
            queue.addAll(pending);
            index = pendingIndex;
            pending = null;
            retries = 0;
            open();
        } else if (TOGGLE.equals(a)) toggle();
        else if (NEXT.equals(a)) skip(1);
        else if (PREV.equals(a)) previous();
        else if (STOP.equals(a) || queue.isEmpty()) stopSelf();
        return START_NOT_STICKY;
    }

    Item current() {
        return index >= 0 && index < queue.size() ? queue.get(index) : null;
    }

    boolean isPlaying() {
        try {
            return mp != null && prepared && mp.isPlaying();
        } catch (IllegalStateException e) {
            return false;
        }
    }

    boolean isLoading() { return (loading || mp != null && !prepared) && error == null; }

    boolean wantsPlay() { return wantPlay; }

    int position() { return mp != null && prepared ? mp.getCurrentPosition() : 0; }

    int duration() {
        Item it = current();
        return mp != null && prepared && it != null && !it.live ? Math.max(0, mp.getDuration()) : 0;
    }

    /** {fotogramas del vídeo, perdidos} desde que se abrió; null si el móvil no lo cuenta (hace falta Android 8). */
    long[] frames() {
        if (Build.VERSION.SDK_INT < 26 || mp == null || !prepared) return null;
        try {
            PersistableBundle b = (PersistableBundle) MediaPlayer.class.getMethod("getMetrics").invoke(mp);
            // Según el móvil llegan como int o como long.
            Object n = b == null ? null : b.get("android.media.mediaplayer.frames");
            Object lost = b == null ? null : b.get("android.media.mediaplayer.dropped");
            if (!(n instanceof Number)) return null;
            return new long[]{((Number) n).longValue(), lost instanceof Number ? ((Number) lost).longValue() : 0};
        } catch (Exception e) {
            return null;
        }
    }

    private void release() {
        if (mp != null) {
            mp.release();
            mp = null;
        }
        opening++; // lo que se estuviera abriendo ya no cuenta
        loading = false;
        prepared = false;
        videoW = videoH = 0;
    }

    private void open() { open(0); }

    /** Abre el elemento actual: primero mira qué vídeo es, para elegir cómo sacarlo, y luego lo prepara. */
    private void open(final int from) {
        release();
        error = null;
        info = null;
        output = HdrShaders.NONE;
        wantPlay = true;
        final Item it = current();
        if (it == null) return;
        loading = true;
        final int id = opening;
        new Thread(new Runnable() {
            @Override public void run() {
                final VideoInfo v = VideoInfo.read(PlayerService.this, Uri.parse(it.url));
                handler.post(new Runnable() {
                    @Override public void run() { begin(id, it, v, from); }
                });
            }
        }).start();
        handler.postDelayed(new Runnable() { // si tarda en dejarse leer (archivos en la nube), se empieza sin esos datos
            @Override public void run() { begin(id, it, null, from); }
        }, 1500);
        publish();
    }

    private void begin(int id, final Item it, VideoInfo v, final int from) {
        if (id != opening) return;
        if (!loading) {
            if (info == null) info = v;
            return;
        }
        loading = false;
        info = v;
        output = chooseOutput();
        final MediaPlayer p = new MediaPlayer();
        mp = p;
        p.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
        p.setWakeMode(getApplicationContext(), PowerManager.PARTIAL_WAKE_LOCK);
        p.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
            @Override public void onPrepared(MediaPlayer m) {
                if (m != mp) return;
                prepared = true;
                if (!it.live) {
                    int saved = prefs.getInt(key(it), 0);
                    if (from > 0) {
                        if (from > 1000) m.seekTo(from);
                    } else if (saved > 10000 && saved < m.getDuration() - 15000) m.seekTo(saved);
                }
                if (wantPlay) resume();
                else publish();
            }
        });
        p.setOnVideoSizeChangedListener(new MediaPlayer.OnVideoSizeChangedListener() {
            @Override public void onVideoSizeChanged(MediaPlayer m, int w, int h) {
                if (m != mp) return;
                videoW = w;
                videoH = h;
            }
        });
        p.setOnSeekCompleteListener(new MediaPlayer.OnSeekCompleteListener() {
            @Override public void onSeekComplete(MediaPlayer m) {
                if (m == mp) publish();
            }
        });
        p.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
            @Override public void onCompletion(MediaPlayer m) {
                if (m != mp || error != null) return;
                if (it.live) {
                    retry("Se cortó la emisión");
                    return;
                }
                prefs.edit().remove(key(it)).apply();
                if (stopAtEnd || index + 1 >= queue.size()) {
                    stopAtEnd = false;
                    wantPlay = false;
                    publish();
                } else {
                    index++;
                    retries = 0;
                    open();
                }
            }
        });
        p.setOnErrorListener(new MediaPlayer.OnErrorListener() {
            @Override public boolean onError(MediaPlayer m, int what, int extra) {
                if (m == mp) {
                    retry(info != null ? T.r("Tu móvil no puede con este vídeo ({0}, {1})", info.label(), info.codec)
                            : T.r("No se puede reproducir (formato no compatible o archivo movido)"));
                }
                return true;
            }
        });
        try {
            p.setDataSource(this, Uri.parse(it.url));
            attach();
            p.prepareAsync();
        } catch (Exception e) {
            fail(T.r("No se puede abrir este contenido"));
        }
        publish();
        if (changed != null) changed.run();
    }

    /** Las emisiones en directo se cortan a menudo: se reintenta varias veces. */
    private void retry(String msg) {
        Item it = current();
        if (it == null || !it.live || !wantPlay || retries >= 5) {
            fail(msg);
            return;
        }
        retries++;
        release();
        final Item same = it;
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                if (current() == same && mp == null && wantPlay) open();
            }
        }, 2000L * retries);
    }

    private void fail(String msg) {
        release();
        error = msg;
        wantPlay = false;
        publish();
    }

    void toggle() {
        if (wantPlay) pause();
        else resume();
    }

    void resume() {
        wantPlay = true;
        resumeOnFocus = false;
        if (mp == null) {
            retries = 0;
            if (loading) publish();
            else open();
            return;
        }
        if (!prepared) {
            publish();
            return;
        }
        if (audio.requestAudioFocus(this, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
                != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            wantPlay = false;
            publish();
            return;
        }
        mp.setVolume(1f, 1f);
        mp.start();
        wifi.acquire();
        applySpeed();
        publish();
    }

    void pause() {
        savePosition();
        wantPlay = false;
        if (isPlaying()) mp.pause();
        if (wifi.isHeld()) wifi.release();
        Item it = current();
        if (it != null && it.live) release(); // al volver, se reconecta al directo
        publish();
    }

    void skip(int d) {
        int n = index + d;
        if (n < 0 || n >= queue.size()) return;
        savePosition();
        index = n;
        retries = 0;
        open();
    }

    void previous() {
        if (position() > 5000 && duration() > 0) seekTo(0);
        else skip(-1);
    }

    void seekTo(int ms) {
        int d = duration();
        if (d <= 0) return;
        mp.seekTo(Math.max(0, Math.min(ms, d - 500)));
        publish();
    }

    void seekBy(int ms) { seekTo(position() + ms); }

    void setSpeed(float s) {
        speed = s;
        prefs.edit().putFloat("speed", s).apply();
        if (isPlaying()) applySpeed();
        publish();
    }

    private void applySpeed() {
        Item it = current();
        if (it == null || it.live) return;
        try {
            mp.setPlaybackParams(mp.getPlaybackParams().setSpeed(speed));
        } catch (RuntimeException ignored) { // algunos formatos no lo admiten
        }
    }

    private static String key(Item it) { return "pos:" + it.url; }

    private void savePosition() {
        Item it = current();
        if (it == null || it.live || !prepared || mp == null) return;
        int pos = position();
        if (pos > 10000 && pos < duration() - 15000) prefs.edit().putInt(key(it), pos).apply();
        else prefs.edit().remove(key(it)).apply();
    }

    @Override public void onAudioFocusChange(int f) {
        if (f == AudioManager.AUDIOFOCUS_GAIN) {
            if (mp != null && prepared) mp.setVolume(1f, 1f);
            if (resumeOnFocus) resume();
        } else if (f == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) {
            if (mp != null && prepared) mp.setVolume(.25f, .25f);
        } else {
            boolean again = f == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT && wantPlay;
            pause();
            resumeOnFocus = again;
        }
    }

    // ---- Notificación y pantalla de bloqueo ----

    private PendingIntent openApp() {
        return PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE);
    }

    private Notification.Action action(int icon, String label, String act) {
        PendingIntent pi = PendingIntent.getService(this, act.hashCode(),
                new Intent(this, PlayerService.class).setAction(act), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Action.Builder(icon, label, pi).build();
    }

    /** Canales (Android 8+) por reflexión: así compila también con el SDK 23. */
    private void createChannel() {
        if (Build.VERSION.SDK_INT < 26) return;
        try {
            Class<?> k = Class.forName("android.app.NotificationChannel");
            Object ch = k.getConstructor(String.class, CharSequence.class, int.class)
                    .newInstance(CHANNEL, T.r("Reproducción"), 2);
            NotificationManager.class.getMethod("createNotificationChannel", k)
                    .invoke(getSystemService(NOTIFICATION_SERVICE), ch);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private Notification.Builder builder() {
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                return Notification.Builder.class.getConstructor(Context.class, String.class)
                        .newInstance(this, CHANNEL);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }
        return new Notification.Builder(this);
    }

    private void publish() {
        Item it = current();
        if (it == null) return;
        int state = error != null ? PlaybackState.STATE_ERROR : isPlaying() ? PlaybackState.STATE_PLAYING
                : wantPlay ? PlaybackState.STATE_BUFFERING : PlaybackState.STATE_PAUSED;
        long acts = PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE
                | PlaybackState.ACTION_STOP;
        if (duration() > 0) acts |= PlaybackState.ACTION_SEEK_TO | PlaybackState.ACTION_FAST_FORWARD
                | PlaybackState.ACTION_REWIND;
        if (index > 0 || duration() > 0) acts |= PlaybackState.ACTION_SKIP_TO_PREVIOUS;
        if (index + 1 < queue.size()) acts |= PlaybackState.ACTION_SKIP_TO_NEXT;
        session.setPlaybackState(new PlaybackState.Builder().setActions(acts)
                .setState(state, position(), isPlaying() ? (it.live ? 1f : speed) : 0f).build());
        session.setMetadata(new MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, it.title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, T.sub(it.sub))
                .putLong(MediaMetadata.METADATA_KEY_DURATION, duration() > 0 ? duration() : -1).build());
        startForeground(1, builder().setSmallIcon(R.drawable.ic_note).setContentTitle(it.title)
                .setContentText(error != null ? error : T.sub(it.sub)).setContentIntent(openApp())
                .setVisibility(Notification.VISIBILITY_PUBLIC).setShowWhen(false)
                .setColor(0xFFC4161C)
                .addAction(action(R.drawable.ic_prev, T.r("Anterior"), PREV))
                .addAction(wantPlay ? action(R.drawable.ic_pause, T.r("Pausa"), TOGGLE)
                        : action(R.drawable.ic_play, T.r("Reproducir"), TOGGLE))
                .addAction(action(R.drawable.ic_next, T.r("Siguiente"), NEXT))
                .addAction(action(R.drawable.ic_close, T.r("Cerrar"), STOP))
                .setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken())
                        .setShowActionsInCompactView(0, 1, 2)).build());
    }

    @Override public void onTaskRemoved(Intent i) {
        if (!wantPlay) stopSelf();
    }

    @Override public void onDestroy() {
        savePosition();
        handler.removeCallbacksAndMessages(null);
        release();
        if (wifi.isHeld()) wifi.release();
        audio.abandonAudioFocus(this);
        unregisterReceiver(noisy);
        session.release();
        stopForeground(true);
        inst = null;
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent i) { return null; }
}
