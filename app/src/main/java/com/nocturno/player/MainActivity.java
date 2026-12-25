package com.nocturno.player;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentSender;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Icon;
import android.graphics.drawable.RippleDrawable;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Display;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends Activity {
    static final int BG = 0xFFF1F2F4, PANEL = 0xFFFFFFFF, RED = 0xFFC4161C, TEXT = 0xFF1B1C1F, DIM = 0xFF5C5F67;
    static final int YT = 0, FILES = 1, CREDITS = 2, PICK = 7, ICON = 8;
    static final String[] TABS = {"YouTube", "Archivos", "Créditos"};

    private SharedPreferences prefs;
    private final Handler handler = new Handler();
    private int tab = -1;
    private boolean donating, removeBarNext, thanking;

    private FrameLayout root, webBox;
    private FrameLayout main;
    private LinearLayout listPage, credits, mini, nav;
    private ScrollView creditsPage;
    private ListView list;
    private TextView thanks, creditsName, introName;
    private TextView status, miniTitle, miniSub;
    private ImageButton miniPlay;
    private WebView web;
    static final String VERSION = "5.0";
    static final String QUALITY = "com.nocturno.player.CALIDAD", CUSTOM = "com.nocturno.player.ICONO",
            TEST = "com.nocturno.player.PRUEBA";
    static final String EMAIL = "la.santa.armadura@gmail.com";
    static final String DONATE = "https://paypal.me/armadurasanta";
    private View customView, intro, languages;
    private WebChromeClient.CustomViewCallback customCallback;

    private final List<Item> shown = new ArrayList<Item>();
    private Adapter adapter;

    private LinearLayout player, controls, header, rows, moves, extra;
    private FrameLayout chipBox;
    private FrameLayout stage;
    private SurfaceView surface;  // lienzo normal
    private HdrView hdr;          // lienzo del conversor HDR
    private HzKeeper keeper;
    private TextView stageText, pTitle, pSub, pPos, pDur, pInfo, pSpeed, pSleep;
    private SeekBar seek;
    private ImageButton pPlay, pFull;
    private boolean dragging, fullscreen;
    private int shownW, shownH;
    private float hintedFps = -1;
    private int slow, ticks;
    private boolean ytPlaying;
    private View test;
    private TextView testHz, testHint;
    private boolean describing;
    private float zoom = 1f, panX, panY;
    private boolean filled;
    private TextView zoomLabel;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("app", MODE_PRIVATE);
        T.init(this);
        int icon = currentIcon();
        if (icon == OWN) ownArt = IconArt.own(this, prefs.getFloat("iconZoom", 1f));
        Gem.custom = icon == 0 ? null : icon == OWN ? ownArt : IconArt.preset(icon);
        buildUi();
        immersive(false, false);
        selectTab(b == null ? prefs.getInt("tab2", YT) : b.getInt("tab", YT));
        if (b == null) handleIntent(getIntent());
        if (!prefs.getBoolean("welcome2", false)) showIntro();
        if (T.chosen(prefs) == null) showLanguages();
        addShortcuts();
    }

    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putInt("tab", tab);
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        handleIntent(i);
    }

    private void handleIntent(Intent i) {
        if (i == null || i.getAction() == null) return;
        if (Intent.ACTION_SEND.equals(i.getAction())) {
            String t = i.getStringExtra(Intent.EXTRA_TEXT);
            Matcher m = Pattern.compile("https?://\\S+").matcher(t == null ? "" : t);
            if (m.find() && isYouTube(Uri.parse(m.group()))) {
                closePlayer();
                selectTab(YT);
                web.loadUrl(desktopYouTube() ? Quality.youtube(m.group(), true) : m.group());
            } else {
                toast(T.r("Ese enlace no es de YouTube"));
            }
        } else if (QUALITY.equals(i.getAction())) {
            closePlayer();
            selectTab(YT);
            chooseYouTubeQuality();
        } else if (TEST.equals(i.getAction())) {
            openTest();
        } else if (CUSTOM.equals(i.getAction())) {
            closePlayer();
            customize(currentIcon());
        } else if (Intent.ACTION_VIEW.equals(i.getAction()) && i.getData() != null) {
            List<Item> one = new ArrayList<Item>();
            one.add(new Item(fileName(i.getData()), "Archivo", i.getData().toString(), false));
            PlayerService.play(this, one, 0);
            openPlayer();
        }
    }

    // ---- Interfaz ----

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private TextView label(String s, float size, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        return t;
    }

    private RippleDrawable round(int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        if (color == PANEL) g.setStroke(dp(1), 0xFFD3D5DA);
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(dp(radius));
        return new RippleDrawable(ColorStateList.valueOf(0x26000000), g, mask);
    }

    private RippleDrawable shiny(float radius) {
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(dp(radius));
        return new RippleDrawable(ColorStateList.valueOf(0x40FFFFFF), new Glass(Glass.SELECTED, dp(radius), dp(1)), mask);
    }

    private TextView pill(String s, View.OnClickListener l) {
        TextView t = label(s, 14, TEXT);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(16), 0, dp(16), 0);
        t.setMinHeight(dp(48));
        t.setBackground(round(PANEL, 24));
        t.setOnClickListener(l);
        return t;
    }

    private ImageButton icon(int res, String desc, int size, View.OnClickListener l) {
        ImageButton b = new ImageButton(this);
        b.setImageResource(res);
        b.setContentDescription(desc);
        b.setImageTintList(ColorStateList.valueOf(TEXT));
        b.setBackground(round(Color.TRANSPARENT, size / 2f));
        b.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        int p = dp(size * .24f);
        b.setPadding(p, p, p, p);
        b.setOnClickListener(l);
        b.setLayoutParams(new LinearLayout.LayoutParams(dp(size), dp(size)));
        return b;
    }

    private static LinearLayout.LayoutParams lp(int w, int h, float weight) {
        return new LinearLayout.LayoutParams(w, h, weight);
    }

    private static final int MP = ViewGroup.LayoutParams.MATCH_PARENT, WC = ViewGroup.LayoutParams.WRAP_CONTENT;

    private TextView title(String s) {
        TextView t = label(s, 26, TEXT);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    private void buildUi() {
        root = new FrameLayout(this);
        root.setBackgroundColor(BG);
        main = new FrameLayout(this);
        main.setBackground(new Glass(Glass.BACKDROP, 0, 0));
        webBox = new FrameLayout(this);
        buildListPage();
        buildCredits();
        main.addView(webBox, MP, MP);
        main.addView(listPage, MP, MP);
        main.addView(creditsPage, MP, MP);

        // Barra flotante de cristal: el contenido se ve pasar por detrás.
        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.VERTICAL);
        bottom.setPadding(dp(8), 0, dp(8), dp(8));
        buildMini();
        LinearLayout.LayoutParams ml = lp(MP, dp(60), 0);
        ml.bottomMargin = dp(6);
        bottom.addView(mini, ml);
        nav = new LinearLayout(this);
        nav.setBackground(new Glass(Glass.BAR, dp(10), dp(1)));
        nav.setPadding(dp(4), dp(4), dp(4), dp(4));
        for (int i = 0; i < TABS.length; i++) {
            final int n = i;
            TextView t = label(T.r(TABS[i]), 15, TEXT);
            t.setGravity(Gravity.CENTER);
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (n == YT && tab == YT) chooseYouTubeQuality();
                    else selectTab(n);
                }
            });
            nav.addView(t, lp(0, MP, 1));
        }
        if (prefs.getBoolean("nobar", false)) nav.setVisibility(View.GONE);
        bottom.addView(nav, lp(MP, dp(56), 0));
        main.addView(bottom, new FrameLayout.LayoutParams(MP, WC, Gravity.BOTTOM));
        root.addView(main, MP, MP);
        buildPlayer();
        root.addView(player, MP, MP);
        zoomLabel = label("", 15, Color.WHITE);
        zoomLabel.setBackground(round(0xCC1B1C1F, 20));
        zoomLabel.setPadding(dp(16), dp(10), dp(16), dp(10));
        zoomLabel.setVisibility(View.GONE);
        FrameLayout.LayoutParams zl = new FrameLayout.LayoutParams(WC, WC, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        zl.topMargin = dp(24);
        root.addView(zoomLabel, zl);
        keeper = new HzKeeper(this);
        keeper.setVisibility(View.GONE);
        root.addView(keeper, new FrameLayout.LayoutParams(2, 2, Gravity.TOP | Gravity.LEFT));
        setContentView(root);
        fitBottom();
    }

    /** Deja sitio a la barra: la web acaba encima de ella y las listas pasan por detrás. */
    private void fitBottom() {
        boolean m = mini.getVisibility() == View.VISIBLE, n = nav.getVisibility() == View.VISIBLE;
        int h = dp(n ? (m ? 138 : 72) : (m ? 74 : 0));
        FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) webBox.getLayoutParams();
        if (p.bottomMargin == h) return;
        p.bottomMargin = h;
        webBox.setLayoutParams(p);
        list.setPadding(0, 0, 0, h);
        credits.setPadding(dp(24), dp(24), dp(24), h + dp(16));
    }

    private void buildListPage() {
        listPage = new LinearLayout(this);
        listPage.setOrientation(LinearLayout.VERTICAL);
        listPage.setPadding(dp(16), dp(16), dp(16), 0);
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(title(T.r("Archivos")), lp(0, WC, 1));
        TextView add = pill(T.r("Añadir"), new View.OnClickListener() {
            @Override public void onClick(View v) { pickFiles(); }
        });
        add.setTextColor(Color.WHITE);
        add.setBackground(shiny(24));
        top.addView(add);
        listPage.addView(top);
        status = label("", 15, DIM);
        status.setPadding(0, dp(12), 0, dp(8));
        listPage.addView(status);

        list = new ListView(this);
        list.setDivider(null);
        list.setClipToPadding(false);
        adapter = new Adapter();
        list.setAdapter(adapter);
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> p, View v, int i, long id) {
                PlayerService.play(MainActivity.this, shown, i);
                openPlayer();
            }
        });
        list.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override public boolean onItemLongClick(AdapterView<?> p, View v, int i, long id) {
                askRemove(shown.get(i));
                return true;
            }
        });
        listPage.addView(list, lp(MP, 0, 1));
    }

    private void buildCredits() {
        credits = new LinearLayout(this);
        credits.setOrientation(LinearLayout.VERTICAL);
        credits.addView(title(T.r("Créditos")));
        credits.addView(new Gem(this), spacedH(16, 150));
        creditsName = label(appName() + " " + VERSION, 20, TEXT);
        creditsName.setGravity(Gravity.CENTER);
        credits.addView(creditsName, spaced(8));
        paragraph(credits, T.r("Idea y dirección"), "La Santa Armadura");
        paragraph(credits, T.r("Apoya el proyecto"), T.r("Es gratis. Si te gusta, puedes donar lo que quieras por PayPal."));
        addDonate(credits);
        paragraph(credits, T.r("Sígueme en Instagram"), T.r("Toca la célula y se divide en mis dos cuentas."));
        credits.addView(new SocialCell(this), spacedH(12, SocialCell.HEIGHT));
        paragraph(credits, T.r("Versiones y mejoras"), T.r("Escríbeme tus ideas o los fallos que encuentres."));
        credits.addView(pill(EMAIL, new View.OnClickListener() {
            @Override public void onClick(View v) { sendMail(); }
        }), spaced(12));
        thanks = label(T.r("Gracias por tu apoyo. ¡Eres increíble!"), 16, RED);
        thanks.setGravity(Gravity.CENTER);
        thanks.setVisibility(prefs.getBoolean("donor", false) ? View.VISIBLE : View.GONE);
        credits.addView(thanks, spaced(16));
        credits.addView(pill(T.r("Qué hace esta app"), new View.OnClickListener() {
            @Override public void onClick(View v) { showIntro(); }
        }), spaced(28));
        credits.addView(pill(T.r("Idioma"), new View.OnClickListener() {
            @Override public void onClick(View v) { showLanguages(); }
        }), spaced(12));
        credits.addView(pill(T.r("Calidad de YouTube"), new View.OnClickListener() {
            @Override public void onClick(View v) { chooseYouTubeQuality(); }
        }), spaced(12));
        credits.addView(pill(T.r("Probar 120 Hz y HDR (beta)"), new View.OnClickListener() {
            @Override public void onClick(View v) { openTest(); }
        }), spaced(12));
        credits.addView(iconButton(), spaced(12));
        credits.addView(pill(T.r("Quitar la barra de abajo"), new View.OnClickListener() {
            @Override public void onClick(View v) { askDonateFirst(); }
        }), spaced(12));
        TextView legal = label(T.r("App independiente, sin relación con YouTube, Google ni Huawei."), 13, DIM);
        legal.setGravity(Gravity.CENTER);
        credits.addView(legal, spaced(16));
        creditsPage = new ScrollView(this);
        creditsPage.addView(credits, new FrameLayout.LayoutParams(MP, WC));
    }

    private LinearLayout.LayoutParams spacedH(int top, int h) {
        LinearLayout.LayoutParams p = lp(MP, dp(h), 0);
        p.topMargin = dp(top);
        return p;
    }

    private void addDonate(LinearLayout c) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(dp(16), dp(12), dp(16), dp(14));
        box.setBackground(round(PANEL, 24));
        box.addView(new CoffeeCup(this), lp(dp(104), dp(104), 0));
        TextView t = label(T.r("Invítame a un café"), 17, TEXT);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setGravity(Gravity.CENTER);
        box.addView(t, spaced(4));
        box.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { donate(); }
        });
        c.addView(box, spaced(12));
        TextView link = label("paypal.me/armadurasanta", 14, DIM);
        link.setGravity(Gravity.CENTER);
        c.addView(link, spaced(6));
    }

    private void sendMail() {
        try {
            startActivity(new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + EMAIL + "?subject=" + Uri.encode("Rubí " + VERSION))));
        } catch (Exception e) {
            ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Correo", EMAIL));
            toast(T.r("Correo copiado"));
        }
    }

    private boolean donate() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(DONATE)));
            donating = true;
        } catch (Exception e) {
            toast(T.r("No hay navegador. Entra en paypal.me/armadurasanta"));
        }
        return donating;
    }

    // ---- Quitar la barra: primero se ofrece donar y después se confirma ----

    private void askDonateFirst() {
        new AlertDialog.Builder(this).setTitle(T.r("Antes de quitar la barra"))
                .setMessage(T.r("¿Quieres donar para apoyar la app? Es voluntario: puedes quitar la barra igualmente."))
                .setNegativeButton(T.r("Seguir sin donar"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { askRemoveBar(); }
                })
                .setPositiveButton(T.r("Donar"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        if (donate()) removeBarNext = true;
                        else askRemoveBar();
                    }
                }).show();
    }

    private void askRemoveBar() {
        removeBarNext = false;
        new AlertDialog.Builder(this).setTitle(T.r("¿Quitar la barra para siempre?"))
                .setMessage(T.r("Es definitivo. La app se quedará solo con YouTube y no podrás volver a Archivos ni a Créditos. Podrás seguir abriendo vídeos desde tu gestor de archivos con «Abrir con».\n\nLa única forma de recuperarla es borrar los datos de la app o reinstalarla."))
                .setNegativeButton(T.r("No"), null)
                .setPositiveButton(T.r("Sí"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        prefs.edit().putBoolean("nobar", true).apply();
                        nav.setVisibility(View.GONE);
                        selectTab(YT);
                        fitBottom();
                    }
                }).show();
    }

    /** PayPal.me no comunica los pagos a las apps: al volver, se le pregunta a la persona. */
    @Override protected void onResume() {
        super.onResume();
        if (!donating) return;
        donating = false;
        new AlertDialog.Builder(this).setTitle(T.r("¿Has hecho una donación?"))
                .setOnDismissListener(new DialogInterface.OnDismissListener() {
                    @Override public void onDismiss(DialogInterface d) { if (removeBarNext && !thanking) askRemoveBar(); }
                })
                .setNegativeButton(T.r("Esta vez no"), null)
                .setPositiveButton(T.r("Sí"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { showThanks(); }
                }).show();
    }

    private void showThanks() {
        thanking = true;
        prefs.edit().putBoolean("donor", true).apply();
        thanks.setVisibility(View.VISIBLE);
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(24), dp(24), dp(24), dp(8));
        c.addView(new Gem(this), lp(MP, dp(160), 0));
        TextView a = label(T.r("¡Muchísimas gracias!"), 24, RED);
        a.setGravity(Gravity.CENTER);
        c.addView(a, spaced(16));
        TextView b = label(T.r("Tu apoyo ayuda a que la app siga creciendo."), 16, TEXT);
        b.setGravity(Gravity.CENTER);
        c.addView(b, spaced(8));
        new AlertDialog.Builder(this).setView(c).setPositiveButton(T.r("Cerrar"), null)
                .setOnDismissListener(new DialogInterface.OnDismissListener() {
                    @Override public void onDismiss(DialogInterface d) {
                        thanking = false;
                        if (removeBarNext) askRemoveBar();
                    }
                }).show();
    }

    private class Adapter extends BaseAdapter {
        @Override public int getCount() { return shown.size(); }
        @Override public Object getItem(int i) { return shown.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override public View getView(int i, View v, ViewGroup parent) {
            LinearLayout row = (LinearLayout) v;
            if (row == null) {
                row = new LinearLayout(MainActivity.this);
                row.setOrientation(LinearLayout.VERTICAL);
                row.setMinimumHeight(dp(56));
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(0, dp(9), 0, dp(9));
                TextView a = label("", 16, TEXT), b = label("", 13, DIM);
                a.setMaxLines(2);
                a.setEllipsize(TextUtils.TruncateAt.END);
                b.setMaxLines(1);
                b.setEllipsize(TextUtils.TruncateAt.END);
                row.addView(a);
                row.addView(b);
            }
            Item it = shown.get(i);
            PlayerService s = PlayerService.inst;
            boolean on = s != null && s.current() != null && s.current().url.equals(it.url);
            TextView a = (TextView) row.getChildAt(0), b = (TextView) row.getChildAt(1);
            a.setText(it.title);
            a.setTextColor(on ? RED : TEXT);
            b.setText(T.sub(it.sub));
            b.setVisibility(it.sub.isEmpty() ? View.GONE : View.VISIBLE);
            return row;
        }
    }

    private void buildMini() {
        mini = new LinearLayout(this);
        mini.setGravity(Gravity.CENTER_VERTICAL);
        mini.setPadding(dp(16), 0, dp(8), 0);
        mini.setBackground(new Glass(Glass.BAR, dp(10), dp(1)));
        mini.setVisibility(View.GONE);
        mini.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openPlayer(); }
        });
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        miniTitle = label("", 15, TEXT);
        miniSub = label("", 13, DIM);
        miniTitle.setSingleLine(true);
        miniTitle.setEllipsize(TextUtils.TruncateAt.END);
        miniSub.setSingleLine(true);
        miniSub.setEllipsize(TextUtils.TruncateAt.END);
        t.addView(miniTitle);
        t.addView(miniSub);
        mini.addView(t, lp(0, WC, 1));
        miniPlay = icon(R.drawable.ic_play, T.r("Reproducir"), 48, toggle);
        mini.addView(miniPlay);
    }

    private final View.OnClickListener toggle = new View.OnClickListener() {
        @Override public void onClick(View v) {
            if (PlayerService.inst != null) PlayerService.inst.toggle();
            refresh();
        }
    };

    // ---- Bienvenida, aviso y donaciones ----

    /** Primera pantalla de todas: en qué idioma. El del móvil sale marcado. */
    private void showLanguages() {
        if (languages != null) return;
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(24), dp(28), dp(24), dp(32));
        c.addView(new Gem(this), lp(MP, dp(110), 0));
        TextView h = title("Idioma · Language");
        h.setGravity(Gravity.CENTER);
        c.addView(h, spaced(12));
        final String chosen = T.chosen(prefs);
        LinearLayout row = null;
        for (int i = 0; i < T.CODES.length; i++) {
            final String code = T.CODES[i];
            boolean on = chosen == null ? i == T.device() : code.equals(chosen);
            TextView p = pill(T.NAMES[i], new View.OnClickListener() {
                @Override public void onClick(View v) {
                    prefs.edit().putString("lang", code).apply();
                    recreate(); // vuelve a montar todo con los textos nuevos
                }
            });
            p.setTextSize(16);
            p.setSelected(on);
            if (on) {
                p.setTextColor(Color.WHITE);
                p.setBackground(shiny(24));
            }
            if (i % 2 == 0) {
                row = new LinearLayout(this);
                c.addView(row, spaced(12));
            }
            LinearLayout.LayoutParams l = lp(0, dp(52), 1);
            if (i % 2 == 0) l.rightMargin = dp(12);
            row.addView(p, l);
        }
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(BG);
        sv.setFillViewport(true);
        sv.setClickable(true);
        sv.addView(c, new FrameLayout.LayoutParams(MP, WC));
        languages = sv;
        root.addView(sv, MP, MP);
    }

    private void showIntro() {
        if (intro != null) return;
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(24), dp(32), dp(24), dp(32));
        c.addView(new Gem(this), lp(MP, dp(190), 0));
        introName = label(appName() + " " + VERSION, 28, TEXT);
        introName.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        introName.setGravity(Gravity.CENTER);
        introName.setPadding(0, dp(16), 0, 0);
        c.addView(introName, lp(MP, WC, 0));
        TextView hw = label(T.r("Versión optimizada para Huawei"), 16, RED);
        hw.setTypeface(Typeface.MONOSPACE);
        hw.setGravity(Gravity.CENTER);
        c.addView(hw, lp(MP, WC, 0));
        c.addView(iconButton(), spaced(16));

        paragraph(c, T.r("Qué hace"), T.r("Reproduce los vídeos y audios de tu móvil, y siguen sonando con la pantalla bloqueada. Saca hasta 8K cuando el vídeo lo trae y tu móvil puede. HDR y 120 Hz están en beta: puedes probarlos en Créditos."));
        paragraph(c, T.r("Qué no hace"), T.r("La pestaña YouTube solo abre su web oficial: se para al bloquear la pantalla, no quita anuncios, no descarga vídeos y su calidad la decide YouTube."));
        paragraph(c, T.r("Tus datos"), T.r("La app no te pide cuenta, no lleva anuncios propios y guarda tu lista en el móvil. Lo que hagas en la pestaña YouTube lo ve YouTube, como en el navegador."));
        paragraph(c, "Huawei", T.r("No necesita los servicios de Google. Si el sonido se corta al bloquear, pon Rubí en gestión manual y permite que se ejecute en segundo plano."));
        TextView bat = pill(T.r("Abrir ajustes de batería"), new View.OnClickListener() {
            @Override public void onClick(View v) { openBattery(); }
        });
        c.addView(bat, spaced(12));
        paragraph(c, T.r("Apoya el proyecto"), T.r("Es gratis. Si te gusta, puedes donar por PayPal. Es voluntario y no desbloquea nada."));
        addDonate(c);
        TextView go = pill(T.r("Empezar"), new View.OnClickListener() {
            @Override public void onClick(View v) { closeIntro(); }
        });
        go.setTextColor(Color.WHITE);
        go.setTextSize(16);
        go.setBackground(shiny(24));
        c.addView(go, spaced(24));
        TextView legal = label(T.r("App independiente, sin relación con YouTube, Google ni Huawei."), 13, DIM);
        legal.setGravity(Gravity.CENTER);
        c.addView(legal, spaced(16));

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(BG);
        sv.setFillViewport(true);
        sv.setClickable(true);
        sv.addView(c, new FrameLayout.LayoutParams(MP, WC));
        intro = sv;
        root.addView(sv, MP, MP);
    }

    private LinearLayout.LayoutParams spaced(int top) {
        LinearLayout.LayoutParams p = lp(MP, WC, 0);
        p.topMargin = dp(top);
        return p;
    }

    private void paragraph(LinearLayout c, String title, String body) {
        TextView t = label(title, 18, TEXT);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        c.addView(t, spaced(22));
        TextView b = label(body, 15, DIM);
        b.setLineSpacing(0, 1.2f);
        c.addView(b, spaced(4));
    }

    private void closeIntro() {
        prefs.edit().putBoolean("welcome2", true).apply();
        root.removeView(intro);
        intro = null;
        introName = null;
    }

    /** En Huawei, "Inicio de aplicaciones"; si no se puede, los ajustes de batería de Android. */
    private void openBattery() {
        Intent[] all = {
                new Intent().setComponent(new ComponentName("com.huawei.systemmanager",
                        "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity")),
                new Intent().setComponent(new ComponentName("com.huawei.systemmanager",
                        "com.huawei.systemmanager.optimize.process.ProtectActivity")),
                new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                new Intent(Settings.ACTION_SETTINGS)};
        for (Intent i : all) {
            try {
                startActivity(i);
                return;
            } catch (RuntimeException ignored) { // no existe en este móvil o está protegido
            }
        }
    }

    // ---- Icono y nombre: cada persona los pone a su gusto, solo en su móvil ----

    private static final int OWN = 3; // 0, 1 y 2 son los iconos que trae la app
    private IconArt ownArt, newArt;   // foto guardada y foto recién elegida, aún sin confirmar
    private String draftName;         // lo escrito antes de ir a la galería

    private String appName() { return prefs.getString("name", getString(R.string.app_name)); }

    private int currentIcon() {
        int i = prefs.getInt("icon", IconArt.hasOwn(this) ? OWN : 0);
        return i == OWN && !IconArt.hasOwn(this) ? 0 : i;
    }

    private TextView iconButton() {
        return pill(T.r("Cambiar icono y nombre"), new View.OnClickListener() {
            @Override public void onClick(View v) { customize(currentIcon()); }
        });
    }

    /** Una casilla del selector, con un aro rojo si es la elegida. */
    private class IconTile extends View {
        private final IconArt art;
        private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);

        IconTile(IconArt art, String name) {
            super(MainActivity.this);
            this.art = art;
            setContentDescription(name);
            ring.setStyle(Paint.Style.STROKE);
            ring.setStrokeWidth(dp(2.5f));
            ring.setColor(RED);
        }

        @Override protected void onDraw(Canvas c) {
            float s = Math.min(getWidth(), getHeight()), g = dp(5), h = dp(1.5f);
            art.draw(c, g, g, s - 2 * g, (s - 2 * g) * .24f, s - 2 * g);
            if (isSelected()) c.drawRoundRect(h, h, s - h, s - h, s * .26f, s * .26f, ring);
        }
    }

    private void customize(int start) {
        if (ownArt == null) ownArt = IconArt.own(this, prefs.getFloat("iconZoom", 1f));
        final IconArt[] arts = {IconArt.preset(0), IconArt.preset(1), IconArt.preset(2), newArt != null ? newArt : ownArt};
        final int[] pick = {arts[start] == null ? 0 : start};

        final View preview = new View(this) {
            @Override protected void onDraw(Canvas c) {
                float s = Math.min(getWidth(), getHeight());
                arts[pick[0]].draw(c, (getWidth() - s) / 2, (getHeight() - s) / 2, s, s * .24f, s);
            }
        };
        final EditText name = new EditText(this);
        name.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(24)});
        name.setText(draftName != null ? draftName : appName());
        name.setHint(T.r("Nombre"));
        name.setGravity(Gravity.CENTER);
        name.setTextSize(18);
        name.setTextColor(TEXT);
        name.setMinHeight(dp(48));
        draftName = null;

        final SeekBar size = new SeekBar(this);
        final IconArt photo = arts[OWN];
        size.setContentDescription(T.r("Tamaño de la foto"));
        size.setMax(100);
        if (photo != null) {
            size.setProgress(Math.round((photo.zoom - photo.minZoom) / (IconArt.MAX_ZOOM - photo.minZoom) * 100));
        }
        size.setVisibility(pick[0] == OWN ? View.VISIBLE : View.GONE);
        size.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean user) {
                if (!user || photo == null) return;
                photo.zoom = photo.minZoom + (IconArt.MAX_ZOOM - photo.minZoom) * p / 100f;
                preview.invalidate();
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });

        final LinearLayout tiles = new LinearLayout(this);
        tiles.setGravity(Gravity.CENTER);
        for (int i = 0; i < arts.length; i++) {
            if (arts[i] == null) continue;
            final int n = i;
            IconTile t = new IconTile(arts[i], i == OWN ? T.r("Tu foto") : T.r(IconArt.NAMES[i]));
            t.setSelected(i == pick[0]);
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    pick[0] = n;
                    for (int k = 0; k < tiles.getChildCount(); k++) tiles.getChildAt(k).setSelected(tiles.getChildAt(k) == v);
                    size.setVisibility(n == OWN ? View.VISIBLE : View.GONE);
                    preview.invalidate();
                }
            });
            LinearLayout.LayoutParams tl = lp(dp(52), dp(52), 0);
            tl.rightMargin = dp(4);
            tiles.addView(t, tl);
        }
        TextView plus = label("+", 24, RED);
        plus.setGravity(Gravity.CENTER);
        plus.setIncludeFontPadding(false);
        plus.setBackground(round(PANEL, 11));
        plus.setContentDescription(T.r("Elegir una foto de la galería"));
        tiles.addView(plus, lp(dp(48), dp(48), 0));

        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(24), dp(16), dp(24), dp(8));
        c.setFocusableInTouchMode(true); // que no salte el teclado nada más abrir
        c.addView(preview, lp(MP, dp(96), 0));
        c.addView(name, spaced(8));
        c.addView(tiles, spaced(12));
        c.addView(size, spacedH(4, 48));
        TextView hint = label(T.r("Toca + para usar una foto tuya. Se queda guardada aquí para volver a elegirla."), 14, DIM);
        hint.setGravity(Gravity.CENTER);
        c.addView(hint, spaced(8));
        ScrollView sv = new ScrollView(this);
        sv.addView(c, new FrameLayout.LayoutParams(MP, WC));

        final AlertDialog d = new AlertDialog.Builder(this).setTitle(T.r("Icono y nombre")).setView(sv)
                .setNegativeButton(T.r("Cancelar"), null)
                .setPositiveButton(T.r("Usar"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface x, int w) {
                        useIcon(pick[0], arts[pick[0]], name.getText().toString().trim());
                    }
                })
                .setOnDismissListener(new DialogInterface.OnDismissListener() {
                    @Override public void onDismiss(DialogInterface x) { // si se cancela, la foto vuelve a su tamaño
                        newArt = null;
                        if (ownArt != null) ownArt.zoom = Zoom.clamp(prefs.getFloat("iconZoom", 1f), ownArt.minZoom, IconArt.MAX_ZOOM);
                    }
                }).create();
        plus.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                draftName = name.getText().toString();
                d.dismiss();
                pickPhoto();
            }
        });
        d.show();
    }

    private void pickPhoto() {
        try {
            startActivityForResult(Intent.createChooser(new Intent(Intent.ACTION_GET_CONTENT)
                    .addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), T.r("Elige tu foto")), ICON);
        } catch (Exception e) {
            toast(T.r("No hay ninguna app para elegir fotos"));
        }
    }

    private void photoPicked(Uri u) {
        if (u != null) {
            try {
                newArt = IconArt.open(this, u);
            } catch (Exception | OutOfMemoryError e) {
                toast(T.r("No se puede abrir esa imagen"));
            }
        }
        customize(newArt != null ? OWN : currentIcon());
    }

    private void useIcon(int i, IconArt art, String name) {
        if (name.isEmpty()) name = getString(R.string.app_name);
        int result;
        try {
            if (i == OWN && art == newArt) {
                art.save(this);
                ownArt = art;
            }
            SharedPreferences.Editor e = prefs.edit().putInt("icon", i).putString("name", name);
            if (i == OWN) e.putFloat("iconZoom", art.zoom);
            e.apply();
            Gem.custom = i == 0 ? null : art;
            creditsName.setText(name + " " + VERSION);
            if (introName != null) introName.setText(name + " " + VERSION);
            result = pinIcon(art, name, i == 0 && name.equals(getString(R.string.app_name)));
        } catch (Exception | OutOfMemoryError e) {
            toast(T.r("No se ha podido guardar"));
            return;
        }
        if (result == NOTHING) {
            toast(T.r("Hecho"));
            return;
        }
        // Al pedirlo por primera vez, este aviso queda debajo de la pregunta del sistema.
        new AlertDialog.Builder(this)
                .setTitle(result == FAILED ? T.r("No se ha podido añadir") : T.r("Mira tu pantalla de inicio"))
                .setMessage(result == UPDATED ? T.r("Tu icono ya tiene la imagen y el nombre nuevos.\n\nSi no cambia, quítalo de la pantalla de inicio y vuelve a ponerlo desde aquí.")
                        : result == ASKED ? T.r("Si el móvil te lo pregunta, acepta añadir el icono.\n\n¿No aparece? En algunos móviles, como los Huawei, hay que activar antes el permiso para crear accesos directos: Ajustes de la app, Permisos. Después, vuelve a poner el icono.")
                        : T.r("El cambio ya se ve dentro de la app. Para tenerlo en la pantalla de inicio, en algunos móviles, como los Huawei, hay que activar antes el permiso para crear accesos directos: Ajustes de la app, Permisos. Después, vuelve a poner el icono."))
                .setNegativeButton(T.r("Abrir ajustes"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        try {
                            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", getPackageName(), null)));
                        } catch (Exception e) {
                            toast(T.r("Abre Ajustes, Aplicaciones, Rubí"));
                        }
                    }
                })
                .setPositiveButton(T.r("Listo"), null).show();
    }

    private static final int FAILED = 0, ASKED = 1, UPDATED = 2, NOTHING = 3;

    /**
     * Android no deja que una app cambie su propio icono y nombre, pero sí crear un acceso directo con otros.
     * Si ya hay uno en la pantalla de inicio, se actualiza. (Android 8+ por reflexión: así compila con el SDK 23.)
     */
    private int pinIcon(IconArt art, String name, boolean original) {
        Intent open = new Intent(this, MainActivity.class).setAction(Intent.ACTION_MAIN)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (Build.VERSION.SDK_INT < 26) {
            if (original) return NOTHING;
            sendBroadcast(new Intent("com.android.launcher.action.INSTALL_SHORTCUT")
                    .putExtra(Intent.EXTRA_SHORTCUT_INTENT, open)
                    .putExtra(Intent.EXTRA_SHORTCUT_NAME, name)
                    .putExtra(Intent.EXTRA_SHORTCUT_ICON, art.render(dp(48), 1f, .24f)));
            return ASKED;
        }
        try {
            Class<?> k = Class.forName("android.content.pm.ShortcutManager");
            Object manager = getSystemService(k);
            // En un icono adaptable solo se ven los 2/3 centrales; el resto es margen para el recorte.
            Icon icon = (Icon) Icon.class.getMethod("createWithAdaptiveBitmap", Bitmap.class)
                    .invoke(null, art.render(432, 2 / 3f, 0));
            List<Object> mine = new ArrayList<Object>();
            for (Object s : (List<?>) k.getMethod("getPinnedShortcuts").invoke(manager)) {
                String id = (String) s.getClass().getMethod("getId").invoke(s);
                if (id.startsWith("icono")) mine.add(shortcut(id, name, open, icon));
            }
            if (!mine.isEmpty() && (Boolean) k.getMethod("updateShortcuts", List.class).invoke(manager, mine)) return UPDATED;
            if (original) return NOTHING; // el icono normal de la app ya es ese
            if (!(Boolean) k.getMethod("isRequestPinShortcutSupported").invoke(manager)) return FAILED;
            Object info = shortcut("icono" + System.currentTimeMillis(), name, open, icon);
            return (Boolean) k.getMethod("requestPinShortcut", info.getClass(), IntentSender.class)
                    .invoke(manager, info, null) ? ASKED : FAILED;
        } catch (Exception e) {
            return FAILED;
        }
    }

    private Object shortcut(String id, String name, Intent open, Icon icon) throws Exception {
        Class<?> k = Class.forName("android.content.pm.ShortcutInfo$Builder");
        Object b = k.getConstructor(Context.class, String.class).newInstance(this, id);
        k.getMethod("setShortLabel", CharSequence.class).invoke(b, name);
        k.getMethod("setIcon", Icon.class).invoke(b, icon);
        k.getMethod("setIntent", Intent.class).invoke(b, open);
        return k.getMethod("build").invoke(b);
    }

    /** Al mantener pulsado el icono de la app: lo que hay en Créditos, a mano también sin la barra. */
    private void addShortcuts() {
        if (Build.VERSION.SDK_INT < 26) return;
        try {
            Class<?> k = Class.forName("android.content.pm.ShortcutManager");
            Icon icon = Icon.createWithResource(this, R.drawable.ic_shortcut);
            List<Object> l = new ArrayList<Object>();
            l.add(shortcut("calidad", T.r("Calidad de YouTube"), new Intent(this, MainActivity.class).setAction(QUALITY), icon));
            l.add(shortcut("personalizar", T.r("Icono y nombre"), new Intent(this, MainActivity.class).setAction(CUSTOM), icon));
            l.add(shortcut("prueba", T.r("Probar 120 Hz y HDR (beta)"), new Intent(this, MainActivity.class).setAction(TEST), icon));
            k.getMethod("setDynamicShortcuts", List.class).invoke(getSystemService(k), l);
        } catch (Exception ignored) { // solo son atajos
        }
    }

    // ---- Pestañas y listas ----

    private void selectTab(int n) {
        if (nav.getVisibility() != View.VISIBLE) n = YT;
        if (tab == YT && n != YT) pauseWeb();
        tab = n;
        prefs.edit().putInt("tab2", n).apply();
        for (int i = 0; i < nav.getChildCount(); i++) {
            TextView t = (TextView) nav.getChildAt(i);
            t.setBackground(i == n ? new Glass(Glass.SELECTED, dp(7), dp(1)) : round(Color.TRANSPARENT, 7));
            t.setTypeface(Typeface.create("sans-serif-medium", i == n ? Typeface.BOLD : Typeface.NORMAL));
            t.setSelected(i == n);
            t.setTextColor(i == n ? Color.WHITE : TEXT);
            t.setShadowLayer(dp(3), 0, 0, i == n ? 0x99500008 : 0xE6FFFFFF);
        }
        webBox.setVisibility(n == YT ? View.VISIBLE : View.GONE);
        listPage.setVisibility(n == FILES ? View.VISIBLE : View.GONE);
        creditsPage.setVisibility(n == CREDITS ? View.VISIBLE : View.GONE);
        if (n == YT) {
            ensureWeb();
            web.onResume();
        } else if (n == FILES) {
            showFiles();
        }
    }

    private List<Item> saved() {
        List<Item> r = new ArrayList<Item>();
        try {
            JSONArray a = new JSONArray(prefs.getString("files", "[]"));
            for (int i = 0; i < a.length(); i++) r.add(Item.fromJson(a.getJSONObject(i)));
        } catch (Exception ignored) {
        }
        return r;
    }

    private void store(List<Item> l) {
        JSONArray a = new JSONArray();
        for (Item i : l) a.put(i.toJson());
        prefs.edit().putString("files", a.toString()).apply();
    }

    private void showFiles() {
        shown.clear();
        shown.addAll(saved());
        String device = Device.summary(getWindowManager().getDefaultDisplay());
        status.setText(shown.isEmpty() ? T.r("Añade vídeos o audios de tu móvil.") + " " + device : device + " " + T.r("Mantén pulsado para quitar."));
        adapter.notifyDataSetChanged();
        describeFiles();
    }

    /** Pone a cada vídeo de la lista su calidad ("8K · HDR10 · 120 fps"), leyéndola sin frenar la app. */
    private void describeFiles() {
        final List<String> todo = new ArrayList<String>();
        for (Item i : shown) if (i.sub.equals("Vídeo")) todo.add(i.url);
        if (describing || todo.isEmpty()) return;
        describing = true;
        new Thread(new Runnable() {
            @Override public void run() {
                final Map<String, String> found = new HashMap<String, String>();
                for (String u : todo) {
                    VideoInfo v = VideoInfo.read(MainActivity.this, Uri.parse(u));
                    if (v != null) found.put(u, "Vídeo · " + v.label());
                }
                handler.post(new Runnable() {
                    @Override public void run() {
                        describing = false;
                        List<Item> l = saved();
                        for (Item i : l) if (found.containsKey(i.url)) i.sub = found.get(i.url);
                        store(l);
                        boolean more = false; // añadidos mientras se leían los demás
                        for (Item i : shown) {
                            if (found.containsKey(i.url)) i.sub = found.get(i.url);
                            more |= i.sub.equals("Vídeo") && !todo.contains(i.url);
                        }
                        adapter.notifyDataSetChanged();
                        if (more) describeFiles();
                    }
                });
            }
        }).start();
    }

    private void askRemove(final Item it) {
        new AlertDialog.Builder(this).setTitle(it.title)
                .setMessage(T.r("¿Quitar de la lista? El archivo no se borra del móvil."))
                .setNegativeButton(T.r("Cancelar"), null)
                .setPositiveButton(T.r("Quitar"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        List<Item> l = saved();
                        for (int i = l.size() - 1; i >= 0; i--) if (l.get(i).url.equals(it.url)) l.remove(i);
                        store(l);
                        showFiles();
                    }
                }).show();
    }

    private void pickFiles() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
                .putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"video/*", "audio/*"})
                .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        try {
            startActivityForResult(i, PICK);
        } catch (Exception e) {
            toast(T.r("No hay ningún selector de archivos"));
        }
    }

    @Override protected void onActivityResult(int req, int res, Intent d) {
        if (req == ICON) {
            photoPicked(res == RESULT_OK && d != null ? d.getData() : null);
            return;
        }
        if (req != PICK || res != RESULT_OK || d == null) return;
        List<Uri> uris = new ArrayList<Uri>();
        ClipData c = d.getClipData();
        if (c != null) for (int i = 0; i < c.getItemCount(); i++) uris.add(c.getItemAt(i).getUri());
        else if (d.getData() != null) uris.add(d.getData());
        List<Item> l = saved();
        for (Uri u : uris) {
            try {
                getContentResolver().takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (SecurityException ignored) {
            }
            String type = getContentResolver().getType(u);
            boolean known = false;
            for (Item o : l) known |= o.url.equals(u.toString());
            if (!known) l.add(new Item(fileName(u), type != null && type.startsWith("video") ? "Vídeo" : "Audio",
                    u.toString(), false));
        }
        store(l);
        selectTab(FILES);
    }

    private String fileName(Uri u) {
        try {
            Cursor c = getContentResolver().query(u, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null);
            if (c != null) {
                try {
                    if (c.moveToFirst() && c.getString(0) != null) return c.getString(0);
                } finally {
                    c.close();
                }
            }
        } catch (Exception ignored) {
        }
        String s = u.getLastPathSegment();
        return s == null ? "Archivo" : s;
    }

    // ---- YouTube: web oficial, solo con la app a la vista ----

    private static boolean isYouTube(Uri u) {
        String h = u.getHost();
        return h != null && (h.equals("youtu.be") || h.equals("youtube.com") || h.endsWith(".youtube.com"));
    }

    private static boolean allowedInWeb(Uri u) {
        String h = u.getHost();
        return "https".equals(u.getScheme()) && h != null && (isYouTube(u)
                || h.matches("([a-z0-9-]+\\.)*google\\.(com|[a-z]{2}|com?\\.[a-z]{2})"));
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void ensureWeb() {
        if (web != null) return;
        web = new WebView(this);
        web.setBackgroundColor(BG);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setUseWideViewPort(true); // la web de ordenador se ve entera y se amplía con dos dedos
        s.setLoadWithOverviewMode(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true);
        web.setWebViewClient(new WebViewClient() {
            @SuppressWarnings("deprecation")
            @Override public boolean shouldOverrideUrlLoading(WebView v, String url) {
                Uri u = Uri.parse(url);
                if (allowedInWeb(u)) return false;
                if ("http".equals(u.getScheme()) || "https".equals(u.getScheme())) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, u).addCategory(Intent.CATEGORY_BROWSABLE));
                    } catch (Exception ignored) {
                    }
                }
                return true;
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public void onShowCustomView(View v, CustomViewCallback cb) {
                if (customView != null) {
                    cb.onCustomViewHidden();
                    return;
                }
                customView = new PinchBox(v);
                customCallback = cb;
                root.addView(customView, MP, MP);
                immersive(true, false);
            }

            @Override public void onHideCustomView() {
                if (customView == null) return;
                root.removeView(customView);
                ((ViewGroup) customView).removeAllViews();
                customView = null;
                customCallback = null;
                immersive(false, false);
            }
        });
        webBox.addView(web, MP, MP);
        web.loadUrl(desktopYouTube() ? Quality.youtube(null, true) : "https://m.youtube.com/");
    }

    private boolean desktopYouTube() { return prefs.getBoolean("ytDesktop", false); }

    private boolean isTablet() { return getResources().getConfiguration().smallestScreenWidthDp >= 600; }

    /** Normal = web móvil; modo tableta = web de ordenador, que ofrece toda la calidad que tenga el vídeo. */
    private void chooseYouTubeQuality() {
        final boolean now = desktopYouTube();
        AlertDialog.Builder b = new AlertDialog.Builder(this).setTitle(T.r("Calidad de YouTube"))
                .setNeutralButton(T.r("Abrir en YouTube"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { openInYouTube(); }
                });
        if (now && prefs.getBoolean("tabletLock", false)) { // en un móvil se activó como definitivo
            b.setMessage(T.r("El modo tableta está activado. Para volver al normal hay que borrar los datos de la app: Abrir ajustes, Almacenamiento, Borrar datos. También se borran tu lista de archivos, el icono y el nombre."))
                    .setPositiveButton(T.r("Cerrar"), null)
                    .setNegativeButton(T.r("Abrir ajustes"), new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) {
                            try {
                                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.fromParts("package", getPackageName(), null)));
                            } catch (Exception e) {
                                toast(T.r("Abre Ajustes, Aplicaciones, Rubí"));
                            }
                        }
                    }).show();
            return;
        }
        b.setSingleChoiceItems(new String[]{T.r("Normal"), T.r("Modo tableta, con 4K y 8K")}, now ? 1 : 0,
                new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int i) {
                        d.dismiss();
                        boolean tablet = i == 1;
                        if (tablet == now) return;
                        if (tablet && !isTablet()) warnTabletMode();
                        else setTabletMode(tablet);
                    }
                }).setNegativeButton(T.r("Cancelar"), null).show();
    }

    private void warnTabletMode() {
        new AlertDialog.Builder(this).setTitle(T.r("No recomendado en móviles"))
                .setMessage(T.r("El modo tableta está pensado para pantallas grandes. En un móvil puede verse mal: letra muy pequeña y botones difíciles de tocar.\n\nEs definitivo. La única forma de volver atrás es borrar la caché y los datos de la app, y con ellos tu lista de archivos, el icono y el nombre.\n\n¿Activarlo?"))
                .setNegativeButton(T.r("No"), null)
                .setPositiveButton(T.r("Sí"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        prefs.edit().putBoolean("tabletLock", true).apply();
                        setTabletMode(true);
                    }
                }).show();
    }

    private void setTabletMode(boolean on) {
        prefs.edit().putBoolean("ytDesktop", on).apply();
        boolean fresh = web == null;
        if (tab != YT) selectTab(YT);
        if (!fresh) web.loadUrl(Quality.youtube(web.getUrl(), on));
        if (on) Toast.makeText(this, T.r("Elige 4K u 8K en la rueda del vídeo, en Calidad"), Toast.LENGTH_LONG).show();
    }

    /** El HDR de YouTube solo sale en su app. Si no está instalada (o vive en otra, como GBox), se copia el enlace. */
    private void openInYouTube() {
        String link = Quality.videoLink(web == null ? null : web.getUrl());
        if (link == null) {
            toast(T.r("Abre antes el vídeo que quieras ver"));
            return;
        }
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(link)).setPackage("com.google.android.youtube"));
        } catch (Exception e) {
            ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Vídeo", link));
            Toast.makeText(this, T.r("Enlace copiado: pégalo en el buscador de la app de YouTube"), Toast.LENGTH_LONG).show();
        }
    }

    private void pauseWeb() {
        if (web == null) return;
        web.evaluateJavascript("document.querySelectorAll('video,audio').forEach(function(m){m.pause()})", null);
        web.onPause();
    }

    /** Pantalla completa; tall = vídeo vertical, que se ve mejor sin girar el móvil. */
    private void immersive(boolean on, boolean tall) {
        boolean light = Build.VERSION.SDK_INT >= 26;
        if (Build.VERSION.SDK_INT >= 28) {
            // Usa también la zona de la cámara; por reflexión para compilar con el SDK 23.
            try {
                WindowManager.LayoutParams a = getWindow().getAttributes();
                WindowManager.LayoutParams.class.getField("layoutInDisplayCutoutMode").setInt(a, on ? 1 : 0);
                getWindow().setAttributes(a);
            } catch (Exception ignored) {
            }
        }
        getWindow().getDecorView().setSystemUiVisibility(on ? View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | (light ? 0x10 /* barra de navegación clara */ : 0));
        getWindow().setNavigationBarColor(on ? Color.BLACK : light ? BG : 0xFF1B1C1F);
        setRequestedOrientation(!on ? ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                : tall ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT : ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
    }

    // ---- Pantalla del reproductor ----

    private void buildPlayer() {
        player = new LinearLayout(this);
        player.setOrientation(LinearLayout.VERTICAL);
        player.setBackgroundColor(BG);
        player.setClickable(true);
        player.setVisibility(View.GONE);

        header = new LinearLayout(this);
        header.setPadding(dp(8), dp(8), dp(8), 0);
        header.addView(icon(R.drawable.ic_down, T.r("Volver"), 48, new View.OnClickListener() {
            @Override public void onClick(View v) { closePlayer(); }
        }));
        header.addView(new View(this), lp(0, 1, 1));
        header.addView(icon(R.drawable.ic_close, T.r("Parar y cerrar"), 48, new View.OnClickListener() {
            @Override public void onClick(View v) {
                stopService(new Intent(MainActivity.this, PlayerService.class));
                closePlayer();
                mini.setVisibility(View.GONE);
            }
        }));
        player.addView(header);

        stage = new FrameLayout(this);
        surface = new SurfaceView(this);
        surface.getHolder().addCallback(new SurfaceHolder.Callback() {
            @Override public void surfaceCreated(SurfaceHolder h) {
                hintedFps = -1;
                PlayerService.setHolder(h);
            }
            @Override public void surfaceChanged(SurfaceHolder h, int f, int w, int hh) {}
            @Override public void surfaceDestroyed(SurfaceHolder h) { PlayerService.setHolder(null); }
        });
        stage.addView(surface, new FrameLayout.LayoutParams(MP, MP, Gravity.CENTER));
        hdr = new HdrView(this, HdrShaders.NONE, new HdrView.Listener() {
            @Override public void onInput(Surface s) {
                hintedFps = -1;
                PlayerService.setPipe(s);
            }

            @Override public void onError(String why) { PlayerService.pipeFailed(why); }
        });
        hdr.setVisibility(View.GONE);
        stage.addView(hdr, new FrameLayout.LayoutParams(MP, MP, Gravity.CENTER));
        stageText = label("", 17, DIM);
        stageText.setGravity(Gravity.CENTER);
        stageText.setPadding(dp(32), 0, dp(32), 0);
        stage.addView(stageText, new FrameLayout.LayoutParams(MP, MP));
        stage.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!fullscreen) return;
                boolean show = controls.getVisibility() != View.VISIBLE;
                controls.setVisibility(show ? View.VISIBLE : View.GONE);
                if (show) hideSoon();
            }
        });
        addStageGestures();
        stage.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                if (r - l != or - ol || b - t != ob - ot) handler.post(new Runnable() {
                    @Override public void run() { fitVideo(); }
                });
            }
        });
        player.addView(stage, lp(MP, 0, 1));

        controls = new LinearLayout(this) {
            @Override public boolean dispatchTouchEvent(MotionEvent e) {
                hideSoon(); // mientras se usan, no se esconden
                return super.dispatchTouchEvent(e);
            }
        };
        controls.setOrientation(LinearLayout.VERTICAL);
        controls.setClickable(true);
        pTitle = label("", 20, TEXT);
        pTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        pTitle.setMaxLines(2);
        pTitle.setEllipsize(TextUtils.TruncateAt.END);
        pSub = label("", 15, DIM);
        pSub.setSingleLine(true);
        pSub.setEllipsize(TextUtils.TruncateAt.END);
        controls.addView(pTitle);
        controls.addView(pSub);

        seek = new SeekBar(this);
        seek.setProgressTintList(ColorStateList.valueOf(RED));
        seek.setThumbTintList(ColorStateList.valueOf(RED));
        seek.setContentDescription(T.r("Posición"));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean user) { if (user) pPos.setText(time(p)); }
            @Override public void onStartTrackingTouch(SeekBar s) { dragging = true; }
            @Override public void onStopTrackingTouch(SeekBar s) {
                dragging = false;
                if (PlayerService.inst != null) PlayerService.inst.seekTo(s.getProgress());
            }
        });
        LinearLayout line = new LinearLayout(this);
        line.setGravity(Gravity.CENTER_VERTICAL);
        pPos = label("", 13, DIM);
        pPos.setFontFeatureSettings("tnum");
        pDur = label("", 13, DIM);
        pDur.setFontFeatureSettings("tnum");
        line.addView(pPos);
        line.addView(seek, lp(0, dp(48), 1));
        line.addView(pDur);
        controls.addView(line, lp(MP, WC, 0));

        moves = new LinearLayout(this);
        moves.setGravity(Gravity.CENTER);
        moves.addView(icon(R.drawable.ic_prev, T.r("Anterior"), 52, new View.OnClickListener() {
            @Override public void onClick(View v) { if (PlayerService.inst != null) PlayerService.inst.previous(); }
        }));
        moves.addView(icon(R.drawable.ic_back, T.r("Retroceder 10 segundos"), 56, new View.OnClickListener() {
            @Override public void onClick(View v) { if (PlayerService.inst != null) PlayerService.inst.seekBy(-10000); }
        }));
        pPlay = icon(R.drawable.ic_pause, T.r("Pausa"), 72, toggle);
        pPlay.setBackground(shiny(36));
        pPlay.setImageTintList(ColorStateList.valueOf(Color.WHITE));
        LinearLayout.LayoutParams pl = lp(dp(72), dp(72), 0);
        pl.setMargins(dp(8), 0, dp(8), 0);
        moves.addView(pPlay, pl);
        moves.addView(icon(R.drawable.ic_fwd, T.r("Avanzar 30 segundos"), 56, new View.OnClickListener() {
            @Override public void onClick(View v) { if (PlayerService.inst != null) PlayerService.inst.seekBy(30000); }
        }));
        moves.addView(icon(R.drawable.ic_next, T.r("Siguiente"), 52, new View.OnClickListener() {
            @Override public void onClick(View v) { if (PlayerService.inst != null) PlayerService.inst.skip(1); }
        }));

        // "8K · HDR10 · 120 fps": al tocarlo se ven todos los datos
        pInfo = pill("", new View.OnClickListener() {
            @Override public void onClick(View v) { showQuality(); }
        });
        pInfo.setTextColor(RED);
        pInfo.setSingleLine(true);
        pInfo.setEllipsize(TextUtils.TruncateAt.END);
        chipBox = new FrameLayout(this);
        chipBox.addView(pInfo, new FrameLayout.LayoutParams(WC, WC, Gravity.CENTER));

        extra = new LinearLayout(this);
        extra.setGravity(Gravity.CENTER);
        pSpeed = pill("", new View.OnClickListener() {
            @Override public void onClick(View v) { chooseSpeed(); }
        });
        pSleep = pill("", new View.OnClickListener() {
            @Override public void onClick(View v) { chooseSleep(); }
        });
        extra.addView(pSpeed);
        LinearLayout.LayoutParams el = lp(WC, WC, 0);
        el.setMargins(dp(8), 0, 0, 0);
        extra.addView(pSleep, el);
        pFull = icon(R.drawable.ic_full, T.r("Pantalla completa"), 48, new View.OnClickListener() {
            @Override public void onClick(View v) { setFullscreen(!fullscreen); }
        });
        LinearLayout.LayoutParams fl = lp(dp(48), dp(48), 0);
        fl.setMargins(dp(8), 0, 0, 0);
        extra.addView(pFull, fl);

        rows = new LinearLayout(this);
        rows.setGravity(Gravity.CENTER);
        rows.addView(moves);
        rows.addView(chipBox);
        rows.addView(extra);
        controls.addView(rows, lp(MP, WC, 0));
        layoutControls();
        player.addView(controls, lp(MP, WC, 0));
    }

    /** En vertical, una fila debajo de otra; en horizontal, todo en una para que quepa y tape menos vídeo. */
    private void layoutControls() {
        boolean flat = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        boolean wide = fullscreen ? shownW >= shownH : flat;
        pTitle.setVisibility(fullscreen || flat ? View.GONE : View.VISIBLE);
        pSub.setVisibility(fullscreen || flat ? View.GONE : View.VISIBLE);
        pSleep.setVisibility(wide ? View.GONE : View.VISIBLE);
        rows.setOrientation(wide ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        moves.setLayoutParams(lp(wide ? WC : MP, WC, 0));
        chipBox.setLayoutParams(lp(wide ? 0 : MP, WC, wide ? 1 : 0));
        int gap = dp(wide ? 4 : 8), inner = dp(wide ? 8 : 16);
        chipBox.setPadding(gap, dp(wide ? 0 : 12), gap, 0);
        pInfo.setPadding(inner, 0, inner, 0);
        extra.setLayoutParams(lp(wide ? WC : MP, WC, 0));
        extra.setPadding(0, dp(wide ? 0 : 12), 0, 0);
        int side = dp(fullscreen ? 32 : 20); // a pantalla completa, lejos de la cámara y de las esquinas
        controls.setPadding(side, dp(fullscreen ? 4 : 12), side, dp(fullscreen ? 8 : 20));
        controls.setBackgroundColor(fullscreen ? 0xE6F1F2F4 : BG);
        pFull.setContentDescription(fullscreen ? T.r("Salir de pantalla completa") : T.r("Pantalla completa"));
    }

    @Override public void onConfigurationChanged(Configuration c) { // al girar el móvil
        super.onConfigurationChanged(c);
        layoutControls();
    }

    private final Runnable hideControls = new Runnable() {
        @Override public void run() {
            if (!fullscreen) return;
            PlayerService s = PlayerService.inst;
            if (dragging || s == null || !s.isPlaying()) hideSoon(); // en pausa se quedan a la vista
            else controls.setVisibility(View.GONE);
        }
    };

    private void hideSoon() {
        handler.removeCallbacks(hideControls);
        if (fullscreen) handler.postDelayed(hideControls, 3500);
    }

    // ---- HDR, hercios y datos del vídeo ----

    /** Enseña el lienzo que toca: el normal o el del conversor HDR. */
    private void syncOutput() {
        PlayerService s = PlayerService.inst;
        if (s != null && s.info == null && s.isLoading()) return; // aún no se sabe: se deja el que hay, sin parpadeos
        int out = s == null ? HdrShaders.NONE : s.output;
        boolean direct = out == HdrShaders.NONE;
        if (!direct) hdr.setMode(out);
        if ((surface.getVisibility() == View.VISIBLE) != direct) surface.setVisibility(direct ? View.VISIBLE : View.GONE);
        if ((hdr.getVisibility() == View.GONE) != direct) hdr.setVisibility(direct ? View.GONE : View.VISIBLE);
    }

    /**
     * Ajusta la pantalla a lo que se ve: los hercios máximos que encajen con el vídeo, brillo para HDR
     * y sin apagarse a mitad de un vídeo.
     */
    private void syncDisplay() {
        PlayerService s = PlayerService.inst;
        Display screen = getWindowManager().getDefaultDisplay();
        boolean video = player.getVisibility() == View.VISIBLE && s != null && s.videoW > 0;
        boolean playing = video && s.isPlaying();
        VideoInfo v = video ? s.info : null;
        float fps = v == null ? 0 : v.fps;

        boolean force = prefs.getBoolean("force120", true);
        Display.Mode best = Device.best(screen, fps);
        boolean tube = tab == YT && ytPlaying && player.getVisibility() != View.VISIBLE;
        boolean hold = force && best.getRefreshRate() > 61 && (playing || tube || test != null);
        if ((keeper.getVisibility() == View.VISIBLE) != hold) keeper.setVisibility(hold ? View.VISIBLE : View.GONE);
        keeper.ask(best.getRefreshRate());

        boolean glowing = v != null && (Device.shows(screen, v.hdr) || s.output == HdrShaders.BOOST);
        float light = playing && glowing && prefs.getBoolean("hdrBright", true)
                ? WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL : WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
        int mode = force ? best.getModeId() : 0;
        WindowManager.LayoutParams a = getWindow().getAttributes();
        if (a.preferredDisplayModeId != mode || a.screenBrightness != light) {
            a.preferredDisplayModeId = mode;
            a.preferredRefreshRate = force ? best.getRefreshRate() : 0; // algunos móviles solo miran este
            a.screenBrightness = light;
            getWindow().setAttributes(a);
        }
        if (root.getKeepScreenOn() != playing) root.setKeepScreenOn(playing);
        if (fps != hintedFps) {
            Surface target = (s != null && s.output != HdrShaders.NONE ? hdr : surface).getHolder().getSurface();
            if (target != null && target.isValid()) {
                hintedFps = fps;
                HzKeeper.vote(target, fps);
            }
        }

        // Hay móviles que frenan la pantalla al detectar vídeo. Si pasa con uno de muchos fps, se prueba a sacarlo
        // por la gráfica, como si fuera un juego.
        float hz = keeper.measured();
        slow = playing && fps > 61 && hz > 0 && hz < fps * .85f ? slow + 1 : 0;
        if (slow >= 6 && !s.smooth && s.output == HdrShaders.NONE && v.hdr == VideoInfo.SDR && PlayerService.pipeError == null) {
            slow = 0;
            s.smooth = true;
            s.reopen();
        }
    }

    /** Qué hacer si la pantalla no llega a sus hercios máximos; vacío si todo va bien. */
    private String hzAdvice(float measured, int max) {
        String how = T.r("En Ajustes, Pantalla y brillo, Frecuencia de actualización de pantalla, elige Alta.");
        if (measured > 0 && measured >= max * .93f && max > 61) return "";
        if (Report.savingPower(this)) return T.r("Tienes activado el ahorro de energía, que limita la pantalla. Quítalo.") + " " + how;
        if (max <= 61) return T.r("Tu móvil solo ofrece {0} Hz a esta app.", max) + " " + how;
        return measured == 0 ? "" : T.r("Tu móvil la está limitando a {0} Hz.", Math.round(measured)) + " " + how;
    }

    private void addSwitch(LinearLayout c, String text, final String key, boolean byDefault, final Runnable then) {
        Switch b = new Switch(this);
        b.setText(text);
        b.setTextSize(16);
        b.setTextColor(TEXT);
        b.setMinHeight(dp(48));
        b.setChecked(prefs.getBoolean(key, byDefault));
        b.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton v, boolean on) {
                prefs.edit().putBoolean(key, on).apply();
                if (then != null) then.run();
                syncDisplay();
            }
        });
        c.addView(b, spaced(4));
    }

    private void showQuality() {
        final TextView t = label("", 16, TEXT);
        t.setLineSpacing(0, 1.35f);
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(24), dp(16), dp(24), 0);
        c.addView(t, lp(MP, WC, 0));
        final PlayerService s = PlayerService.inst;
        VideoInfo v = s == null ? null : s.info;
        Display screen = getWindowManager().getDefaultDisplay();
        final Runnable reopen = new Runnable() {
            @Override public void run() { if (PlayerService.inst != null) PlayerService.inst.reopen(); }
        };
        if (Device.maxHz(screen) > 61) addSwitch(c, T.r("Forzar {0} Hz", Device.maxHz(screen)), "force120", true, null);
        if (v != null && v.hdr == VideoInfo.SDR && PlayerService.pipeError == null && Device.direct(screen, VideoInfo.HDR10)) {
            addSwitch(c, T.r("HDR simulado"), "boost", false, reopen);
        }
        if (v != null && (Device.shows(screen, v.hdr) || Device.direct(screen, VideoInfo.HDR10))) {
            addSwitch(c, T.r("Brillo al máximo con HDR"), "hdrBright", true, null);
        }
        if (v != null && v.hdr == VideoInfo.HLG && PlayerService.pipeError == null) {
            c.addView(pill(T.r("Forma de sacar el HDR"), new View.OnClickListener() {
                @Override public void onClick(View x) {
                    new AlertDialog.Builder(MainActivity.this).setTitle(T.r("Forma de sacar el HDR"))
                            .setSingleChoiceItems(new String[]{T.r("Automática"), T.r("Directa, como viene en el vídeo"), T.r("Convertida a HDR10")},
                                    prefs.getInt("hdrWay", 0), new DialogInterface.OnClickListener() {
                                        @Override public void onClick(DialogInterface d, int i) {
                                            prefs.edit().putInt("hdrWay", i).apply();
                                            d.dismiss();
                                            reopen.run();
                                        }
                                    }).setNegativeButton(T.r("Cancelar"), null).show();
                }
            }), spaced(8));
        }
        ScrollView sv = new ScrollView(this);
        sv.addView(c, new FrameLayout.LayoutParams(MP, WC));
        final AlertDialog d = new AlertDialog.Builder(this).setTitle(T.r("Calidad de imagen")).setView(sv)
                .setPositiveButton(T.r("Cerrar"), null)
                .setNegativeButton(T.r("Probar pantalla"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface x, int w) { openTest(); }
                }).create();
        d.show();
        final long[] from = new long[3]; // momento, fotogramas y perdidos al empezar a contar
        handler.post(new Runnable() {
            @Override public void run() {
                if (!d.isShowing()) return;
                t.setText(qualityText(from));
                handler.postDelayed(this, 1000);
            }
        });
    }

    // ---- Prueba de pantalla ----

    /** Tira de prueba: un vídeo corto en bucle, sacado directamente a la pantalla. */
    private class Clip extends SurfaceView implements SurfaceHolder.Callback {
        private final int res;
        private MediaPlayer mp;

        Clip(int res) {
            super(MainActivity.this);
            this.res = res;
            getHolder().addCallback(this);
        }

        @Override public void surfaceCreated(SurfaceHolder h) {
            mp = MediaPlayer.create(MainActivity.this, res);
            if (mp == null) return;
            mp.setLooping(true);
            mp.setDisplay(h);
            mp.start();
        }

        @Override public void surfaceChanged(SurfaceHolder h, int f, int w, int hh) {}

        @Override public void surfaceDestroyed(SurfaceHolder h) {
            if (mp != null) mp.release();
            mp = null;
        }
    }

    private void openTest() {
        if (test != null) return;
        if (PlayerService.inst != null && PlayerService.inst.wantsPlay()) PlayerService.inst.pause();
        closePlayer();
        if (tab == YT) pauseWeb();
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(24), dp(24), dp(24), dp(32));
        c.addView(title(T.r("Prueba de pantalla")));

        testHz = label("…", 48, RED);
        testHz.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        testHz.setFontFeatureSettings("tnum");
        c.addView(testHz, spaced(16));
        testHint = label(T.r("Midiendo los hercios reales…"), 15, DIM);
        testHint.setLineSpacing(0, 1.2f);
        c.addView(testHint, spaced(2));
        c.addView(pill(T.r("Abrir ajustes de pantalla"), new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    startActivity(new Intent(Settings.ACTION_DISPLAY_SETTINGS));
                } catch (Exception e) {
                    toast(T.r("Abre Ajustes, Pantalla y brillo"));
                }
            }
        }), spaced(12));

        paragraph(c, "HDR", T.r("Pon el brillo del móvil a la mitad. Marca las tiras en las que el cuadro de la derecha brille claramente más que el de la izquierda. Si los dos se ven iguales, no la marques."));
        View[] strips = {new Clip(R.raw.hdr10), new Clip(R.raw.hlg), new HdrView(this, HdrShaders.TEST, new HdrView.Listener() {
            @Override public void onInput(Surface s) {}

            @Override public void onError(String why) { toast(T.r("La tira 3 no funciona en este móvil")); }
        })};
        String[] names = {T.r("1. HDR10, el de las películas"), T.r("2. HLG, el que graba tu móvil"), T.r("3. HLG convertido por la app")};
        final CheckBox[] marks = new CheckBox[3];
        int width = getResources().getDisplayMetrics().widthPixels - dp(48), glow = prefs.getInt("glow", -1);
        for (int i = 0; i < 3; i++) {
            LinearLayout.LayoutParams p = lp(MP, Math.min(width / 4, dp(140)), 0);
            p.topMargin = dp(12);
            c.addView(strips[i], p);
            marks[i] = new CheckBox(this);
            marks[i].setText(names[i]);
            marks[i].setTextSize(16);
            marks[i].setTextColor(TEXT);
            marks[i].setMinHeight(dp(48));
            marks[i].setChecked(glow > 0 && (glow >> i & 1) != 0);
            c.addView(marks[i], lp(MP, WC, 0));
        }
        TextView save = pill(T.r("Guardar"), new View.OnClickListener() {
            @Override public void onClick(View v) {
                int g = (marks[0].isChecked() ? 1 : 0) | (marks[1].isChecked() ? 2 : 0) | (marks[2].isChecked() ? 4 : 0);
                prefs.edit().putInt("glow", g).apply();
                toast(g == 0 ? T.r("Guardado: ninguna brilla más") : T.r("Guardado: la app usará la que mejor se ve"));
            }
        });
        save.setTextColor(Color.WHITE);
        save.setBackground(shiny(24));
        c.addView(save, spaced(12));
        c.addView(pill(T.r("Copiar informe técnico"), new View.OnClickListener() {
            @Override public void onClick(View v) {
                String t = Report.text(MainActivity.this, getWindowManager().getDefaultDisplay(), keeper.measured(), prefs,
                        web == null ? null : web.getSettings().getUserAgentString());
                ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Informe", t));
                toast(T.r("Informe copiado"));
            }
        }), spaced(12));
        c.addView(pill(T.r("Cerrar"), new View.OnClickListener() {
            @Override public void onClick(View v) { closeTest(); }
        }), spaced(12));

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(BG);
        sv.setClickable(true);
        sv.addView(c, new FrameLayout.LayoutParams(MP, WC));
        test = sv;
        main.setVisibility(View.INVISIBLE);
        root.addView(sv, root.indexOfChild(zoomLabel), new FrameLayout.LayoutParams(MP, MP));
        syncDisplay();
    }

    private void closeTest() {
        root.removeView(test);
        test = null;
        main.setVisibility(View.VISIBLE);
        if (tab == YT && web != null) web.onResume();
        syncDisplay();
    }

    private void refreshTest() {
        if (test == null) return;
        int max = Device.maxHz(getWindowManager().getDefaultDisplay());
        float hz = max > 61 ? keeper.measured() : max;
        if (hz == 0) return;
        String advice = hzAdvice(hz, max);
        testHz.setText(Math.round(hz) + " Hz");
        testHint.setText(advice.isEmpty() ? T.r("Hercios reales, medidos ahora mismo. La pantalla va al máximo.") : advice);
    }

    private String qualityText(long[] from) {
        PlayerService s = PlayerService.inst;
        if (s == null || s.videoW <= 0) return T.r("No hay ningún vídeo abierto.");
        Display screen = getWindowManager().getDefaultDisplay();
        VideoInfo v = s.info;
        StringBuilder b = new StringBuilder(T.r("Vídeo")).append(": ").append(s.videoW).append('×').append(s.videoH)
                .append(" (").append(Quality.resolution(s.videoW, s.videoH)).append(')');
        if (v != null) {
            if (v.fps > 0) b.append(", ").append(Math.round(v.fps)).append(" fps");
            b.append("\n").append(T.r("Formato")).append(": ").append(v.codec);
            if (v.bits > 0) b.append(", ").append(v.bits).append(" bits");
            if (v.bitrate > 0) b.append(", ").append(Math.round(v.bitrate / 1e6f)).append(" Mb/s");
            String hdrName = VideoInfo.HDR_NAMES[v.hdr];
            b.append("\n").append(T.r("Color")).append(": ").append(s.output == HdrShaders.BOOST ? T.r("normal, sacado como HDR simulado")
                    : v.hdr == VideoInfo.SDR ? T.r("normal, sin HDR")
                    : s.output == HdrShaders.HLG ? T.r("{0}, convertido a HDR10 para tu pantalla", hdrName)
                    : Device.shows(screen, v.hdr) ? T.r("{0}, directo a tu pantalla", hdrName)
                    : T.r("{0}. Tu pantalla no lo admite: se ve con color normal", hdrName));
        }
        float hz = keeper.measured();
        int max = Device.maxHz(screen);
        b.append("\n").append(T.r("Pantalla")).append(": ").append(hz > 0
                ? T.r("{0} Hz medidos, {1} como máximo", Math.round(hz), max) : T.r("{0} Hz, {1} como máximo", Math.round(screen.getRefreshRate()), max));
        if (prefs.getBoolean("force120", true) && s.isPlaying()) {
            String advice = hzAdvice(hz, max);
            if (!advice.isEmpty()) b.append("\n").append(advice);
        }
        long[] f = s.frames();
        if (f == null) return b.toString();
        long now = SystemClock.elapsedRealtime();
        if (!s.isPlaying() || from[0] == 0 || f[0] < from[1]) {
            from[0] = s.isPlaying() ? now : 0;
            from[1] = f[0];
            from[2] = f[1];
        } else if (now - from[0] >= 1900) {
            long seen = f[0] - from[1] - (f[1] - from[2]);
            float rate = Math.min(seen * 1000f / (now - from[0]), hz > 0 ? hz + 1 : max); // no se ven más que hercios
            b.append("\n").append(T.r("Fluidez")).append(": ").append(T.r("{0} imágenes por segundo", Math.round(rate)));
        }
        return b.append("\n").append(T.r("Imágenes perdidas")).append(": ").append(T.r("{0} de {1}", f[1], f[0])).toString();
    }

    private void openPlayer() {
        if (tab == YT) pauseWeb();
        player.setVisibility(View.VISIBLE);
        main.setVisibility(View.INVISIBLE);
        refresh();
    }

    private void closePlayer() {
        setFullscreen(false);
        player.setVisibility(View.GONE);
        main.setVisibility(View.VISIBLE);
        if (tab == YT && web != null) web.onResume();
        adapter.notifyDataSetChanged();
        refresh();
    }

    private void setFullscreen(boolean on) {
        if (fullscreen == on) return;
        fullscreen = on;
        resetZoom();
        header.setVisibility(on ? View.GONE : View.VISIBLE);
        player.setBackgroundColor(on ? Color.BLACK : BG);
        // A pantalla completa los controles flotan sobre el vídeo en vez de encogerlo.
        ((ViewGroup) controls.getParent()).removeView(controls);
        layoutControls();
        if (on) stage.addView(controls, new FrameLayout.LayoutParams(MP, WC, Gravity.BOTTOM));
        else player.addView(controls, lp(MP, WC, 0));
        controls.setVisibility(on ? View.GONE : View.VISIBLE);
        hideSoon();
        immersive(on, shownH > shownW);
        fitVideo();
        if (on) toast(T.r("Toca para ver los controles; separa dos dedos para ampliar"));
    }

    /** Dos dedos: ampliar hasta las esquinas o más. Un dedo: mover la imagen ampliada. */
    @SuppressLint("ClickableViewAccessibility")
    private void addStageGestures() {
        final ScaleGestureDetector pinch = new ScaleGestureDetector(this,
                new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            private boolean entered;

            @Override public boolean onScaleBegin(ScaleGestureDetector d) {
                entered = false;
                return shownW > 0;
            }

            @Override public boolean onScale(ScaleGestureDetector d) {
                if (entered) return true;
                if (!fullscreen) {
                    // En vertical, separar los dedos abre primero la pantalla completa.
                    if (d.getScaleFactor() < 1.08f) return false;
                    entered = true;
                    setFullscreen(true);
                    return true;
                }
                filled = false;
                zoom = Zoom.clamp(zoom * d.getScaleFactor(), 1f, Zoom.MAX);
                fitVideo();
                showZoom("×" + String.format(Locale.getDefault(), "%.1f", zoom));
                return true;
            }

            @Override public void onScaleEnd(ScaleGestureDetector d) {
                if (entered || !fullscreen) return;
                float fill = Zoom.fill(stage.getWidth(), stage.getHeight(), shownW, shownH);
                zoom = Zoom.snap(zoom, fill);
                filled = zoom > 1f && zoom == fill;
                fitVideo();
                if (zoom == 1f) showZoom(T.r("Vídeo entero"));
                else if (filled) showZoom(T.r("Hasta las esquinas"));
            }
        });
        pinch.setQuickScaleEnabled(false);
        final GestureDetector one = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }

            @Override public boolean onSingleTapUp(MotionEvent e) { return stage.performClick(); }

            @Override public boolean onScroll(MotionEvent a, MotionEvent b, float dx, float dy) {
                if (!fullscreen || zoom <= 1f || b.getPointerCount() > 1) return false;
                panX -= dx;
                panY -= dy;
                fitVideo();
                return true;
            }
        });
        one.setIsLongpressEnabled(false);
        stage.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent e) {
                pinch.onTouchEvent(e);
                one.onTouchEvent(e);
                return true;
            }
        });
    }

    private final Runnable hideZoom = new Runnable() {
        @Override public void run() { zoomLabel.setVisibility(View.GONE); }
    };

    private void showZoom(String s) {
        zoomLabel.setText(s);
        zoomLabel.setVisibility(View.VISIBLE);
        zoomLabel.bringToFront();
        handler.removeCallbacks(hideZoom);
        handler.postDelayed(hideZoom, 900);
    }

    private void resetZoom() {
        zoom = 1f;
        panX = panY = 0;
        filled = false;
    }

    /** Marco del vídeo de YouTube a pantalla completa: dos dedos para llenar la pantalla. */
    private class PinchBox extends FrameLayout {
        private final View content;
        private float scale = 1f, ratio = 16f / 9f;
        private final ScaleGestureDetector pinch;

        PinchBox(View v) {
            super(MainActivity.this);
            content = v;
            setBackgroundColor(Color.BLACK);
            addView(v, MP, MP);
            pinch = new ScaleGestureDetector(MainActivity.this, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                @Override public boolean onScale(ScaleGestureDetector d) {
                    apply(Zoom.clamp(scale * d.getScaleFactor(), 1f, fill()));
                    return true;
                }

                @Override public void onScaleEnd(ScaleGestureDetector d) {
                    boolean on = fill() > 1.01f && scale > 1f + (fill() - 1f) / 2f;
                    apply(on ? fill() : 1f);
                    showZoom(on ? T.r("Hasta las esquinas") : T.r("Vídeo entero"));
                }
            });
            pinch.setQuickScaleEnabled(false);
            web.evaluateJavascript("(function(){var r=0,a=0;document.querySelectorAll('video').forEach(function(v){"
                    + "var s=v.videoWidth*v.videoHeight;if(s>a){a=s;r=v.videoWidth/v.videoHeight}});return r})()",
                    new ValueCallback<String>() {
                @Override public void onReceiveValue(String s) {
                    try {
                        float r = Float.parseFloat(s);
                        if (r > .2f && r < 5f) ratio = r;
                        if (ratio < 1 && customView == PinchBox.this) {
                            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT);
                        }
                    } catch (RuntimeException ignored) { // se queda en 16:9
                    }
                }
            });
        }

        private float fill() { return Math.min(Zoom.MAX, Zoom.fill(getWidth(), getHeight(), ratio, 1f)); }

        private void apply(float s) {
            scale = s;
            content.setScaleX(s);
            content.setScaleY(s);
        }

        @Override public boolean dispatchTouchEvent(MotionEvent e) {
            pinch.onTouchEvent(e);
            super.dispatchTouchEvent(e);
            return true;
        }

        @Override public boolean onInterceptTouchEvent(MotionEvent e) { return e.getPointerCount() > 1; }

        @SuppressLint("ClickableViewAccessibility")
        @Override public boolean onTouchEvent(MotionEvent e) { return true; }
    }

    private void fitVideo() {
        int w = stage.getWidth(), h = stage.getHeight();
        if (w == 0 || h == 0) return;
        int nw = 1, nh = 1; // sin vídeo, el lienzo se queda en 1 px
        if (shownW > 0 && shownH > 0) {
            float s = Math.min(w / (float) shownW, h / (float) shownH);
            if (filled) zoom = Zoom.fill(w, h, shownW, shownH);
            nw = Math.max(1, Math.round(shownW * s * zoom));
            nh = Math.max(1, Math.round(shownH * s * zoom));
        }
        int x = Zoom.pan(panX, nw, w), y = Zoom.pan(panY, nh, h);
        panX = x;
        panY = y;
        place(surface, nw, nh, x, y);
        place(hdr, nw, nh, x, y);
        // El conversor no necesita pintar más píxeles que la pantalla, aunque la imagen esté muy ampliada.
        int big = Math.max(nw, nh), cap = 2848;
        if (big > cap) hdr.getHolder().setFixedSize(Math.max(1, nw * cap / big), Math.max(1, nh * cap / big));
        else hdr.getHolder().setSizeFromLayout();
        hdr.setVideoSize(shownW, shownH);
    }

    private static void place(View v, int w, int h, int x, int y) {
        FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) v.getLayoutParams();
        if (p.width == w && p.height == h && p.leftMargin == x && p.topMargin == y) return;
        p.width = w;
        p.height = h;
        p.leftMargin = x;
        p.topMargin = y;
        v.setLayoutParams(p);
    }

    private void chooseSpeed() {
        final float[] v = {.75f, 1f, 1.25f, 1.5f, 1.75f, 2f};
        String[] n = new String[v.length];
        for (int i = 0; i < v.length; i++) n[i] = speedName(v[i]);
        new AlertDialog.Builder(this).setTitle(T.r("Velocidad")).setItems(n, new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface d, int i) {
                if (PlayerService.inst != null) PlayerService.inst.setSpeed(v[i]);
                refresh();
            }
        }).show();
    }

    private void chooseSleep() {
        final int[] m = {0, 10, 20, 30, 45, 60, 90, -1};
        String[] n = {T.r("Sin temporizador"), T.r("10 minutos"), T.r("20 minutos"), T.r("30 minutos"), T.r("45 minutos"), T.r("1 hora"), T.r("1 h 30 min"), T.r("Al acabar este")};
        new AlertDialog.Builder(this).setTitle(T.r("Apagar en…")).setItems(n, new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface d, int i) {
                PlayerService s = PlayerService.inst;
                if (s == null) return;
                s.stopAtEnd = m[i] < 0;
                s.sleepAt = m[i] > 0 ? SystemClock.elapsedRealtime() + m[i] * 60000L : 0;
                refresh();
            }
        }).show();
    }

    private static String speedName(float f) {
        String s = String.valueOf(f).replace('.', ',');
        return (s.endsWith(",0") ? s.substring(0, s.length() - 2) : s) + "×";
    }

    private static String time(int ms) {
        int s = ms / 1000;
        return s >= 3600 ? String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600, s % 3600 / 60, s % 60)
                : String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60);
    }

    private void refresh() {
        syncOutput();
        syncDisplay();
        refreshTest();
        PlayerService s = PlayerService.inst;
        Item it = s == null ? null : s.current();
        if (it == null) {
            mini.setVisibility(View.GONE);
            fitBottom();
            stageText.setText("");
            return;
        }
        mini.setVisibility(View.VISIBLE);
        fitBottom();
        boolean on = s.wantsPlay();
        String sub = s.error != null ? s.error : s.isLoading() ? T.r("Cargando…") : T.sub(it.sub);
        miniTitle.setText(it.title);
        miniSub.setText(sub);
        setPlayIcon(miniPlay, on);
        if (player.getVisibility() != View.VISIBLE) return;
        pTitle.setText(it.title);
        pSub.setText(sub);
        setPlayIcon(pPlay, on);
        int d = s.duration();
        seek.setEnabled(d > 0);
        seek.setMax(Math.max(1, d));
        if (!dragging) {
            seek.setProgress(d > 0 ? s.position() : 0);
            pPos.setText(d > 0 ? time(s.position()) : "");
        }
        pDur.setText(d > 0 ? time(d) : it.live ? T.r("En directo") : "");
        boolean video = s.videoW > 0 && s.videoH > 0;
        chipBox.setVisibility(video ? View.VISIBLE : View.GONE);
        if (video) pInfo.setText(Quality.label(s.videoW, s.videoH, s.info == null ? "" : VideoInfo.HDR_NAMES[s.info.hdr],
                s.info == null ? 0 : s.info.fps));
        pFull.setVisibility(video ? View.VISIBLE : View.GONE);
        if (!video && fullscreen && !s.isLoading()) setFullscreen(false);
        stageText.setText(s.error != null ? s.error : s.isLoading() ? T.r("Cargando…") : video ? "" : T.r("Puedes bloquear la pantalla: seguirá sonando"));
        pSpeed.setVisibility(it.live ? View.GONE : View.VISIBLE);
        pSpeed.setText(speedName(s.speed));
        long left = s.sleepAt - SystemClock.elapsedRealtime();
        pSleep.setText(s.stopAtEnd ? T.r("Al acabar este") : s.sleepAt > 0 && left > 0 ? T.r("Se apaga en {0}", time((int) left)) : T.r("Temporizador"));
        if (s.videoW != shownW || s.videoH != shownH) {
            shownW = s.videoW;
            shownH = s.videoH;
            if (!filled) resetZoom();
            if (fullscreen && shownW > 0) { // el siguiente de la lista puede ser vertical
                layoutControls();
                immersive(true, shownH > shownW);
            }
            fitVideo();
        }
    }

    private static void setPlayIcon(ImageButton b, boolean playing) {
        if (Boolean.valueOf(playing).equals(b.getTag())) return;
        b.setTag(playing);
        b.setImageResource(playing ? R.drawable.ic_pause : R.drawable.ic_play);
        b.setContentDescription(playing ? T.r("Pausa") : T.r("Reproducir"));
    }

    private final Runnable poll = new Runnable() {
        @Override public void run() {
            refresh();
            if (++ticks % 4 == 0) askYouTube();
            handler.postDelayed(this, 500);
        }
    };

    /** Mira si hay un vídeo en marcha en la web, para mantener entonces los hercios al máximo. */
    private void askYouTube() {
        if (tab != YT || web == null || player.getVisibility() == View.VISIBLE || test != null) {
            ytPlaying = false;
            return;
        }
        web.evaluateJavascript("(function(){var v=document.querySelectorAll('video');for(var i=0;i<v.length;i++)"
                + "if(!v[i].paused&&!v[i].ended)return 1;return 0})()", new ValueCallback<String>() {
            @Override public void onReceiveValue(String r) { ytPlaying = "1".equals(r); }
        });
    }

    @Override protected void onStart() {
        super.onStart();
        if (web != null && tab == YT && player.getVisibility() != View.VISIBLE) web.onResume();
        PlayerService.changed = new Runnable() {
            @Override public void run() { refresh(); }
        };
        handler.post(poll);
    }

    @Override protected void onStop() {
        handler.removeCallbacks(poll);
        PlayerService.changed = null;
        pauseWeb();
        super.onStop();
    }

    @Override protected void onDestroy() {
        if (web != null) {
            webBox.removeView(web);
            web.destroy();
        }
        super.onDestroy();
    }

    @Override public void onBackPressed() {
        if (languages != null) {
            if (T.chosen(prefs) == null) { // la primera vez, atrás = el idioma del móvil
                prefs.edit().putString("lang", T.CODES[T.device()]).apply();
            }
            root.removeView(languages);
            languages = null;
        } else if (intro != null) {
            closeIntro();
        } else if (test != null) {
            closeTest();
        } else if (customView != null) {
            customCallback.onCustomViewHidden();
        } else if (fullscreen) {
            setFullscreen(false);
        } else if (player.getVisibility() == View.VISIBLE) {
            closePlayer();
        } else if (tab == YT && web != null && web.canGoBack()) {
            web.goBack();
        } else {
            moveTaskToBack(true);
        }
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
}
