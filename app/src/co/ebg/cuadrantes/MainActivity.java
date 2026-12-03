package co.ebg.cuadrantes;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/**
 * Cuadrantes 2: de 2 a 4 vistas en la pantalla del televisor (Android TV / Google TV).
 * Con 4 cuadros se rotulan como el plano cartesiano: 0 = II (arriba izq), 1 = I (arriba der), 2 = III (abajo izq), 3 = IV (abajo der).
 * Con 2 y 3 se rotulan 1, 2, 3.
 */
public class MainActivity extends Activity {

    static final boolean DEPURAR = false;
    static final String[] ROMANO = {"II", "I", "III", "IV"};
    static final String BASE_YT = "https://ebg-group457.github.io/tv-multipantalla/";
    static final int AMBAR = 0xFFFFB020;
    static final int VERDE = 0xFF3DDC97;
    static final int TINTA = 0xFF111317;

    static final int NAV = 0, INTERACT = 1, MENU = 2, INICIO = 3;

    final Handler h = new Handler(Looper.getMainLooper());
    FrameLayout raiz;
    final FrameLayout[] caja = new FrameLayout[4];
    final WebView[] web = new WebView[4];
    final OnnView[] onn = new OnnView[4];
    final View[] marco = new View[4];
    final TextView[] rotulo = new TextView[4];
    final TextView[] parlante = new TextView[4];
    final Q[] q = new Q[4];
    final boolean[] cargado = new boolean[4];
    final boolean[] respaldo = new boolean[4];
    WebView menu, inicio;
    PunteroView puntero;
    TextView ayuda;
    Typeface fuente, fuenteBold;
    String plantillaPlayer;

    int modo = INICIO;
    int sel = 0;
    int cantidad = 4;          // cuántos cuadros se ven: 2, 3 o 4
    boolean ampliado = false;  // un solo cuadro a pantalla completa
    boolean configurado = false;
    boolean audioFijo = false;
    int audioIdx = 0;
    float px = 0, py = 0;
    long ultimoAtras = 0;
    long audioDesde = 0;

    static class Q {
        String tipo = "web";   // web | yt | asset | onn
        String valor = "";
        String titulo = "";
        int zoom = 100;
        JSONObject json() {
            JSONObject o = new JSONObject();
            try { o.put("tipo", tipo); o.put("valor", valor); o.put("titulo", titulo); o.put("zoom", zoom); } catch (Exception ignored) {}
            return o;
        }
        static Q de(JSONObject o) {
            Q x = new Q();
            x.tipo = o.optString("tipo", "web");
            x.valor = o.optString("valor", "");
            x.titulo = o.optString("titulo", "");
            x.zoom = o.optInt("zoom", 100);
            return x;
        }
        static Q nuevo(String tipo, String valor, String titulo) {
            Q x = new Q(); x.tipo = tipo; x.valor = valor; x.titulo = titulo; return x;
        }
        boolean esOnn() { return "onn".equals(tipo); }
    }

    // ------------------------------------------------------------------ ciclo de vida

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (DEPURAR) WebView.setWebContentsDebuggingEnabled(true);
        try {
            fuente = Typeface.createFromAsset(getAssets(), "fonts/Barlow-SemiBold.ttf");
            fuenteBold = Typeface.createFromAsset(getAssets(), "fonts/Barlow-Bold.ttf");
        } catch (Exception e) { fuente = Typeface.DEFAULT_BOLD; fuenteBold = Typeface.DEFAULT_BOLD; }
        plantillaPlayer = leerAsset("player.html");
        cargarEstado();

        raiz = new FrameLayout(this);
        raiz.setBackgroundColor(0xFF07080A);
        setContentView(raiz);

        for (int i = 0; i < 4; i++) crearCuadro(i);

        puntero = new PunteroView(this);
        puntero.setVisibility(View.GONE);
        raiz.addView(puntero, new FrameLayout.LayoutParams(dp(30), dp(36)));

        ayuda = new TextView(this);
        ayuda.setTypeface(fuente);
        ayuda.setTextSize(17);
        ayuda.setTextColor(0xFFF3EEE4);
        ayuda.setPadding(dp(18), dp(9), dp(18), dp(10));
        GradientDrawable fa = new GradientDrawable();
        fa.setColor(0xE6111317); fa.setCornerRadius(dp(6)); fa.setStroke(dp(1), 0x55FFFFFF);
        ayuda.setBackground(fa);
        FrameLayout.LayoutParams lpA = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        lpA.bottomMargin = dp(22);
        raiz.addView(ayuda, lpA);
        ayuda.setVisibility(View.GONE);

        menu = new WebView(this);
        configurarOverlay(menu, new PuenteMenu(), "App", "file:///android_asset/menu.html");
        menu.setVisibility(View.GONE);
        raiz.addView(menu, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        inicio = new WebView(this);
        configurarOverlay(inicio, new PuenteInicio(), "App", "file:///android_asset/inicio.html");
        inicio.setBackgroundColor(TINTA);
        raiz.addView(inicio, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        raiz.addOnLayoutChangeListener((v, l, t, r, bt, ol, ot, or, ob) -> {
            if (r - l != or - ol || bt - t != ob - ot) aplicarDiseno();
        });

        h.post(() -> {
            aplicarDiseno();
            modo = INICIO;
            inicio.requestFocus();
            inicio.postDelayed(() -> inicio.evaluateJavascript("ui.abrir(" + cantidad + "," + configurado + ")", null), 400);
        });
        h.postDelayed(silenciador, 1200);
    }

    @Override protected void onPause() {
        super.onPause();
        for (WebView w : web) if (w != null) w.onPause();
        if (web[0] != null) web[0].pauseTimers();
        guardarEstado();
    }

    @Override protected void onResume() {
        super.onResume();
        for (int i = 0; i < 4; i++) if (web[i] != null && cargado[i] && esVisible(i)) web[i].onResume();
        if (web[0] != null) web[0].resumeTimers();
        // Si al volver de otra app el cuadro quedó «en uso» sobre las apps del Onn, lo dejamos listo para seguir eligiendo.
        h.postDelayed(this::aplicarAudio, 600);
    }

    // ------------------------------------------------------------------ construcción

    void crearCuadro(int i) {
        FrameLayout c = new FrameLayout(this);
        c.setBackgroundColor(TINTA);
        WebView w = new WebView(this);
        configurarWeb(w, i);
        c.addView(w, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        OnnView ov = new OnnView(this, fuente);
        ov.setVisibility(View.GONE);
        c.addView(ov, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        View m = new View(this);
        m.setVisibility(View.INVISIBLE);
        c.addView(m, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        TextView r = new TextView(this);
        r.setTypeface(fuente);
        r.setTextSize(17);
        r.setTextColor(0xFF111317);
        r.setSingleLine(true);
        r.setPadding(dp(12), dp(5), dp(14), dp(6));
        FrameLayout.LayoutParams lr = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.START);
        c.addView(r, lr);

        TextView p = new TextView(this);
        p.setText("🔊");
        p.setTextSize(17);
        p.setPadding(dp(9), dp(4), dp(9), dp(5));
        GradientDrawable fp = new GradientDrawable();
        fp.setColor(0xCC111317); fp.setCornerRadius(dp(14));
        p.setBackground(fp);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.END);
        lp.topMargin = dp(10); lp.rightMargin = dp(10);
        c.addView(p, lp);

        caja[i] = c; web[i] = w; onn[i] = ov; marco[i] = m; rotulo[i] = r; parlante[i] = p;
        raiz.addView(c);
    }

    void configurarWeb(WebView w, int i) {
        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setAllowFileAccess(true);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        s.setBuiltInZoomControls(false);
        s.setSupportMultipleWindows(false);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        String ua = s.getUserAgentString();
        if (ua != null) s.setUserAgentString(ua.replace("; wv)", ")").replace(" Version/4.0", ""));
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(w, true);
        w.setBackgroundColor(TINTA);
        w.setFocusable(true);
        w.setFocusableInTouchMode(true);
        w.addJavascriptInterface(new PuenteCuadro(i), "Cuadro");
        w.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                String esq = r.getUrl().getScheme();
                if (esq == null) return true;
                if (esq.equals("http") || esq.equals("https") || esq.equals("file") || esq.equals("about") || esq.equals("data") || esq.equals("blob")) return false;
                if (esq.equals("intent") || esq.equals("vnd.youtube") || esq.equals("youtube")) {
                    String u = r.getUrl().toString();
                    int k = u.indexOf("v=");
                    if (u.contains("youtube") && k > 0) {
                        String id = u.substring(k + 2).split("[&#;]")[0];
                        v.loadUrl("https://m.youtube.com/watch?v=" + id);
                    }
                    return true;
                }
                return true;
            }
            @Override public void doUpdateVisitedHistory(WebView v, String url, boolean recarga) {
                if ("web".equals(q[i].tipo) && url != null && url.startsWith("http") && !respaldo[i]) q[i].valor = url;
            }
            @Override public void onPageFinished(WebView v, String url) {
                if (i == audioIdx) audioDesde = SystemClock.uptimeMillis();
                ponerAudio(i, i == audioIdx);
                if ("web".equals(q[i].tipo) && url != null && url.startsWith("http") && !respaldo[i]) q[i].valor = url;
            }
        });
        w.setWebChromeClient(new WebChromeClient() {
            @Override public Bitmap getDefaultVideoPoster() {
                return Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888);
            }
            @Override public void onShowCustomView(View view, CustomViewCallback cb) {
                cb.onCustomViewHidden();
                h.post(() -> { sel = i; ampliado = true; aplicarDiseno(); refrescarFoco(); });
            }
        });
    }

    void configurarOverlay(WebView v, Object puente, String nombre, String url) {
        WebSettings s = v.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        v.setBackgroundColor(Color.TRANSPARENT);
        v.setFocusable(true);
        v.setFocusableInTouchMode(true);
        v.addJavascriptInterface(puente, nombre);
        v.setWebViewClient(new WebViewClient());
        v.loadUrl(url);
    }

    // ------------------------------------------------------------------ contenido

    void cargar(int i) {
        respaldo[i] = false;
        cargado[i] = true;
        Q x = q[i];
        WebView w = web[i];
        if (x.esOnn()) {
            w.loadUrl("about:blank");
            w.setVisibility(View.GONE);
            onn[i].setVisibility(View.VISIBLE);
            onn[i].reconstruir();
            actualizarRotulo(i);
            return;
        }
        onn[i].setVisibility(View.GONE);
        w.setVisibility(View.VISIBLE);
        w.getSettings().setTextZoom(x.zoom);
        if ("yt".equals(x.tipo)) {
            if (x.valor.startsWith("live:")) {
                final String canal = x.valor.substring(5);
                final String valorPedido = x.valor;
                w.loadDataWithBaseURL(BASE_YT, "<body style='background:#111317'></body>", "text/html", "utf-8", null);
                new Thread(() -> {
                    String id = resolverEnVivo(canal);
                    h.post(() -> {
                        if (!valorPedido.equals(q[i].valor)) return;
                        cargarPlayer(i, id != null ? id : "live_stream", id != null ? "" : canal);
                    });
                }).start();
            } else {
                cargarPlayer(i, x.valor, "");
            }
        } else if ("asset".equals(x.tipo)) {
            w.loadUrl("file:///android_asset/" + x.valor);
        } else {
            w.loadUrl(x.valor);
        }
        actualizarRotulo(i);
    }

    void descargar(int i) {
        if (!cargado[i]) return;
        cargado[i] = false;
        web[i].loadUrl("about:blank");
    }

    void cargarPlayer(int i, String vid, String canal) {
        audioDesde = SystemClock.uptimeMillis();
        String html = plantillaPlayer.replace("__VIDEO__", vid).replace("__CANAL__", canal)
                .replace("__MUTE__", i == audioIdx ? "0" : "1");
        web[i].loadDataWithBaseURL(BASE_YT, html, "text/html", "utf-8", null);
    }

    /** Devuelve el id del video en vivo de un canal (o null). */
    static String resolverEnVivo(String canal) {
        java.net.HttpURLConnection c = null;
        try {
            c = (java.net.HttpURLConnection) new java.net.URL("https://www.youtube.com/channel/" + canal + "/live").openConnection();
            c.setConnectTimeout(8000); c.setReadTimeout(8000);
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 12) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36");
            c.setRequestProperty("Accept-Language", "es-CO,es;q=0.9");
            c.setRequestProperty("Cookie", "CONSENT=YES+1; SOCS=CAI");
            InputStream in = c.getInputStream();
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[16384]; int r;
            while ((r = in.read(buf)) > 0 && b.size() < 3_000_000) b.write(buf, 0, r);
            String html = b.toString("UTF-8");
            java.util.regex.Matcher m0 = java.util.regex.Pattern.compile("\"watchEndpoint\":\\{\"videoId\":\"([\\w-]{11})\"\\}\\};window\\['ytUrl'\\]").matcher(html);
            if (m0.find()) return m0.group(1);
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("rel=\"canonical\" href=\"https://(?:www|m)\\.youtube\\.com/watch\\?v=([\\w-]{11})").matcher(html);
            if (m.find()) return m.group(1);
            if (html.contains("\"isLiveNow\":true") || html.contains("\"isLive\":true")) {
                m = java.util.regex.Pattern.compile("\"videoId\":\"([\\w-]{11})\"").matcher(html);
                if (m.find()) return m.group(1);
            }
        } catch (Exception ignored) {
        } finally { if (c != null) c.disconnect(); }
        return null;
    }

    void abrirRespaldo(int i) {
        Q x = q[i];
        if (!"yt".equals(x.tipo)) return;
        respaldo[i] = true;
        String u = x.valor.startsWith("live:")
                ? "https://m.youtube.com/channel/" + x.valor.substring(5) + "/live"
                : "https://m.youtube.com/watch?v=" + x.valor;
        web[i].loadUrl(u);
    }

    // ------------------------------------------------------------------ cuántos cuadros y dónde

    String etiqueta(int i) { return cantidad == 4 ? ROMANO[i] : String.valueOf(i + 1); }
    String palabra() { return cantidad == 4 ? "Cuadrante" : "Cuadro"; }

    /** Rectángulo {izq, arriba, ancho, alto} del cuadro i según cuántos hay. */
    int[] rect(int i) {
        int W = raiz.getWidth(), H = raiz.getHeight();
        int g = dp(3);
        int hw = (W - g) / 2, hh = (H - g) / 2;
        if (ampliado) return new int[]{0, 0, W, H};
        if (cantidad == 2) return new int[]{i == 0 ? 0 : W - hw, 0, hw, H};
        if (cantidad == 3) {
            if (i == 0) return new int[]{0, 0, hw, H};
            return new int[]{W - hw, i == 1 ? 0 : H - hh, hw, hh};
        }
        return new int[]{(i % 2 == 0) ? 0 : W - hw, (i < 2) ? 0 : H - hh, hw, hh};
    }

    boolean visibleEnPantalla(int i) { return i < cantidad && (!ampliado || i == sel); }

    void aplicarDiseno() {
        int W = raiz.getWidth();
        if (W == 0) return;
        if (sel >= cantidad) sel = 0;
        for (int i = 0; i < 4; i++) {
            boolean ver = visibleEnPantalla(i);
            int[] r = rect(i);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(r[2], r[3]);
            lp.leftMargin = r[0]; lp.topMargin = r[1];
            caja[i].setLayoutParams(lp);
            caja[i].setVisibility(ver ? View.VISIBLE : View.INVISIBLE);
            if (i >= cantidad) descargar(i);
            else if (!cargado[i] && modo != INICIO) cargar(i);
            if (ver && cargado[i]) web[i].onResume(); else web[i].onPause();
        }
        if (!audioFijo || audioIdx >= cantidad) audioIdx = sel;
        if (!esVisible(audioIdx)) audioIdx = sel;
        aplicarAudio();
        guardarEstado();
    }

    boolean esVisible(int i) { return caja[i].getVisibility() == View.VISIBLE; }

    /** Siempre debe haber un cuadro con «Apps del Onn» entre los que se ven. */
    void asegurarOnn() {
        for (int i = 0; i < cantidad; i++) if (q[i].esOnn()) return;
        for (int j = cantidad; j < 4; j++) {
            if (q[j].esOnn()) { // estaba escondido: lo intercambiamos con el cuadro 2 (o el 1 si solo hay uno)
                int t = Math.min(1, cantidad - 1);
                Q a = q[t]; q[t] = q[j]; q[j] = a;
                cargado[t] = false; cargado[j] = false;
                return;
            }
        }
        int t = Math.min(1, cantidad - 1);
        q[t] = Q.nuevo("onn", "onn", "Apps del Onn");
        cargado[t] = false;
    }

    int contarOnnVisibles() { int n = 0; for (int i = 0; i < cantidad; i++) if (q[i].esOnn()) n++; return n; }

    void ponerCantidad(int n) {
        cantidad = (n == 2 || n == 3) ? n : 4;
        ampliado = false;
        configurado = true;
        asegurarOnn();
        if (sel >= cantidad) sel = 0;
        for (int i = 0; i < cantidad; i++) if (!cargado[i] && modo != INICIO) cargar(i);
        aplicarDiseno();
        guardarEstado();
    }

    void refrescarFoco() {
        for (int i = 0; i < 4; i++) {
            boolean s = (i == sel);
            GradientDrawable d = new GradientDrawable();
            d.setColor(Color.TRANSPARENT);
            d.setStroke(dp(modo == INTERACT ? 4 : 5), modo == INTERACT ? VERDE : AMBAR);
            marco[i].setBackground(d);
            marco[i].setVisibility(s && modo != INICIO && !(ampliado && modo == INTERACT) ? View.VISIBLE : View.INVISIBLE);
            actualizarRotulo(i);
        }
        mostrarParlantes();
        for (int i = 0; i < 4; i++) web[i].setFocusable(modo == INTERACT && i == sel && !q[i].esOnn());
    }

    void actualizarRotulo(int i) {
        TextView r = rotulo[i];
        if (r == null) return;
        String t = etiqueta(i) + "  ·  " + (q[i].titulo.isEmpty() ? q[i].valor : q[i].titulo);
        if (modo == INTERACT && i == sel) t += "  ·  usando  ·  Atrás: salir";
        else if (modo == NAV && i == sel) t += "   ▾  OK: cambiar";
        r.setText(t);
        GradientDrawable d = new GradientDrawable();
        d.setColor(modo == INTERACT && i == sel ? VERDE : AMBAR);
        d.setCornerRadii(new float[]{0, 0, 0, 0, dp(8), dp(8), 0, 0});
        r.setBackground(d);
        r.setVisibility(i == sel && modo != MENU && modo != INICIO ? View.VISIBLE : View.GONE);
        r.setAlpha(1f);
        r.animate().cancel();
    }

    // ------------------------------------------------------------------ audio

    void aplicarAudio() {
        audioDesde = SystemClock.uptimeMillis();
        for (int i = 0; i < 4; i++) ponerAudio(i, i == audioIdx);
        mostrarParlantes();
    }

    /** El parlante aparece en el cuadro que suena y se desvanece a los pocos segundos. */
    void mostrarParlantes() {
        for (int i = 0; i < 4; i++) {
            TextView p = parlante[i];
            if (p == null) continue;
            p.animate().cancel();
            boolean ver = i == audioIdx && !ampliado && modo != INICIO && !q[i].esOnn();
            p.setVisibility(ver ? View.VISIBLE : View.GONE);
            if (ver) { p.setAlpha(1f); p.animate().alpha(0f).setStartDelay(4000).setDuration(600).start(); }
        }
    }

    static final String JS_AUDIO =
            "(function(m){window.__cuadMudo=m;if(window.mpSetMuted){window.mpSetMuted(m);return;}" +
            "function f(d){try{d.querySelectorAll('video,audio').forEach(function(v){" +
            "if(!m&&v.muted){v.muted=false;v.__cuadDes=Date.now();}else if(m&&!v.muted){v.muted=true;}" +
            "if(!m&&v.paused&&v.__cuadDes&&Date.now()-v.__cuadDes<5000){var p=v.play();if(p&&p.catch)p.catch(function(){});}});" +
            "d.querySelectorAll('iframe').forEach(function(x){try{f(x.contentDocument)}catch(e){}})}catch(e){}}f(document);})";

    void ponerAudio(int i, boolean suena) {
        if (web[i] == null || !cargado[i]) return;
        web[i].evaluateJavascript(JS_AUDIO + "(" + (!suena) + ")", null);
    }

    final Runnable silenciador = new Runnable() {
        @Override public void run() {
            for (int i = 0; i < 4; i++) if (i != audioIdx) ponerAudio(i, false);
            if (SystemClock.uptimeMillis() - audioDesde < 20000) ponerAudio(audioIdx, true);
            h.postDelayed(this, 1000);
        }
    };

    // ------------------------------------------------------------------ teclas

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        if (DEPURAR) android.util.Log.d("Cuadrantes", "tecla " + KeyEvent.keyCodeToString(k) + (down ? " abajo" : " arriba") + " rep=" + e.getRepeatCount() + " modo=" + modo);

        if (modo == MENU || modo == INICIO) {
            if (k == KeyEvent.KEYCODE_BACK || (modo == MENU && k == KeyEvent.KEYCODE_MENU)) {
                if (down && e.getRepeatCount() == 0) (modo == MENU ? menu : inicio).evaluateJavascript("ui.atras()", null);
                return true;
            }
            return super.dispatchKeyEvent(e);
        }

        boolean esOk = k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER || k == KeyEvent.KEYCODE_NUMPAD_ENTER
                || k == KeyEvent.KEYCODE_BUTTON_A || k == KeyEvent.KEYCODE_BUTTON_SELECT;
        if (esOk) {
            // OK corto, sin mantener nada: en un cuadro «sin usar» abre el menú; en uno «en uso» toca.
            if (down && e.getRepeatCount() == 0) okCorto();
            return true;
        }

        // Teclas que abren el menú del cuadro elegido (las que tenga el control; ninguna exige mantener).
        if (k == KeyEvent.KEYCODE_MENU || k == KeyEvent.KEYCODE_INFO || k == KeyEvent.KEYCODE_GUIDE || k == KeyEvent.KEYCODE_SETTINGS
                || k == KeyEvent.KEYCODE_PROG_RED || k == KeyEvent.KEYCODE_PROG_GREEN || k == KeyEvent.KEYCODE_PROG_YELLOW || k == KeyEvent.KEYCODE_PROG_BLUE
                || k == KeyEvent.KEYCODE_BOOKMARK || k == KeyEvent.KEYCODE_BUTTON_Y || k == KeyEvent.KEYCODE_BUTTON_X) {
            if (down && e.getRepeatCount() == 0) {
                if (modo == INTERACT) salirInteraccion();
                abrirMenu();
            }
            return true;
        }

        if (k == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE || k == KeyEvent.KEYCODE_MEDIA_PLAY || k == KeyEvent.KEYCODE_MEDIA_PAUSE) {
            if (down && e.getRepeatCount() == 0) web[sel].evaluateJavascript(
                    "(function(){if(window.mpToggle){mpToggle();return;}var v=document.querySelector('video');if(v){v.paused?v.play():v.pause();}})()", null);
            return true;
        }

        if (k == KeyEvent.KEYCODE_BACK) {
            if (!down || e.getRepeatCount() != 0) return true;
            if (modo == INTERACT) { salirInteraccion(); return true; }
            if (ampliado) { ampliado = false; aplicarDiseno(); refrescarFoco(); return true; }
            long ahora = SystemClock.uptimeMillis();
            if (ahora - ultimoAtras < 2500) { finish(); return true; }
            ultimoAtras = ahora;
            mostrarAyuda("Pulsa Atrás otra vez para salir de Cuadrantes", 2500);
            return true;
        }

        int dx = 0, dy = 0;
        if (k == KeyEvent.KEYCODE_DPAD_LEFT) dx = -1;
        else if (k == KeyEvent.KEYCODE_DPAD_RIGHT) dx = 1;
        else if (k == KeyEvent.KEYCODE_DPAD_UP) dy = -1;
        else if (k == KeyEvent.KEYCODE_DPAD_DOWN) dy = 1;
        if (dx != 0 || dy != 0) {
            if (down) {
                if (modo == INTERACT) {
                    if (q[sel].esOnn()) onn[sel].mover(dx, dy);
                    else moverPuntero(dx, dy, e.getRepeatCount());
                } else if (e.getRepeatCount() == 0 || dy == 0) moverSeleccion(dx, dy, e.getRepeatCount() == 0);
            }
            return true;
        }
        return super.dispatchKeyEvent(e);
    }

    /**
     * Mueve el cuadro elegido según la geometría real de los cuadros en pantalla.
     * Flecha ARRIBA desde un cuadro del borde superior (donde ya no hay nada arriba) abre el menú: otra forma sin mantener nada.
     */
    void moverSeleccion(int dx, int dy, boolean primera) {
        if (ampliado) {
            if (dy < 0) { if (primera) abrirMenu(); return; }
            int paso = (dx != 0) ? dx : dy;
            sel = (sel + paso + cantidad) % cantidad;
            aplicarDiseno();
            tras();
            return;
        }
        int[] c = rect(sel);
        int mejor = -1; float mejorPunt = 1e9f;
        for (int i = 0; i < cantidad; i++) {
            if (i == sel) continue;
            int[] b = rect(i);
            if (dx > 0 && b[0] < c[0] + c[2] - 4) continue;
            if (dx < 0 && b[0] + b[2] > c[0] + 4) continue;
            if (dy > 0 && b[1] < c[1] + c[3] - 4) continue;
            if (dy < 0 && b[1] + b[3] > c[1] + 4) continue;
            float cx = c[0] + c[2] / 2f, cy = c[1] + c[3] / 2f, bx = b[0] + b[2] / 2f, by = b[1] + b[3] / 2f;
            float punt = dx != 0 ? Math.abs(by - cy) : Math.abs(bx - cx);
            if (punt < mejorPunt - 1) { mejorPunt = punt; mejor = i; }
        }
        if (mejor < 0) {
            if (dy < 0 && primera) abrirMenu();
            return;
        }
        sel = mejor;
        tras();
    }

    void tras() {
        if (!audioFijo) { audioIdx = sel; aplicarAudio(); }
        refrescarFoco();
        guardarEstado();
    }

    void okCorto() {
        if (modo == NAV) abrirMenu();
        else if (modo == INTERACT) {
            if (q[sel].esOnn()) {
                OnnView.Item it = onn[sel].activar();
                if (it != null) abrirAppDelOnn(it);
            } else tocar();
        }
    }

    void abrirAppDelOnn(OnnView.Item it) {
        try {
            if (it.tipo == OnnView.INICIO) {
                Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(home);
            } else if (it.intent != null) {
                startActivity(it.intent);
            }
        } catch (Exception ex) {
            Toast.makeText(this, "No se pudo abrir «" + it.label + "»", Toast.LENGTH_LONG).show();
        }
    }

    void entrarInteraccion() {
        modo = INTERACT;
        if (q[sel].esOnn()) {
            puntero.setVisibility(View.GONE);
            onn[sel].setActivo(true);
            refrescarFoco();
            mostrarAyuda("Flechas: elegir app  ·  OK: abrirla a pantalla completa  ·  Atrás: volver", 6000);
            return;
        }
        int[] r = rect(sel);
        px = r[0] + r[2] / 2f;
        py = r[1] + r[3] / 2f;
        puntero.setVisibility(View.VISIBLE);
        puntero.bringToFront();
        ponerPuntero();
        web[sel].setFocusable(true);
        web[sel].requestFocus();
        refrescarFoco();
        mostrarAyuda("Flechas: mover la flecha  ·  OK: tocar  ·  Atrás: volver a elegir cuadro", 5000);
    }

    void salirInteraccion() {
        for (OnnView o : onn) o.setActivo(false);
        modo = NAV;
        puntero.setVisibility(View.GONE);
        raiz.requestFocus();
        refrescarFoco();
    }

    void moverPuntero(int dx, int dy, int rep) {
        float paso = dp(Math.min(10 + rep * 3, 46));
        int[] r = rect(sel);
        float x0 = r[0] + dp(2), x1 = r[0] + r[2] - dp(4);
        float y0 = r[1] + dp(2), y1 = r[1] + r[3] - dp(4);
        float nx = px + dx * paso, ny = py + dy * paso;
        int sx = 0, sy = 0;
        if (nx < x0) { sx = -1; nx = x0; } if (nx > x1) { sx = 1; nx = x1; }
        if (ny < y0) { sy = -1; ny = y0; } if (ny > y1) { sy = 1; ny = y1; }
        px = nx; py = ny;
        ponerPuntero();
        if (sx != 0 || sy != 0) desplazar(sx, sy, r);
    }

    void desplazar(int sx, int sy, int[] r) {
        float lx = px - r[0], ly = py - r[1];
        int dxp = sx * r[2] / 3, dyp = sy * r[3] / 3;
        String js = "(function(x,y,dx,dy){var r=window.devicePixelRatio||1;x/=r;y/=r;dx/=r;dy/=r;" +
                "var el=document.elementFromPoint(x,y);" +
                "while(el&&el!==document.body&&el!==document.documentElement){var s=getComputedStyle(el);" +
                "if((dy&&/(auto|scroll)/.test(s.overflowY)&&el.scrollHeight>el.clientHeight)||(dx&&/(auto|scroll)/.test(s.overflowX)&&el.scrollWidth>el.clientWidth)){el.scrollBy({left:dx,top:dy,behavior:'smooth'});return;}" +
                "el=el.parentElement;}window.scrollBy({left:dx,top:dy,behavior:'smooth'});})(" + lx + "," + ly + "," + dxp + "," + dyp + ")";
        web[sel].evaluateJavascript(js, null);
    }

    void ponerPuntero() {
        puntero.setTranslationX(px - dp(3));
        puntero.setTranslationY(py - dp(2));
    }

    void tocar() {
        int[] r = rect(sel);
        float lx = px - r[0], ly = py - r[1];
        WebView w = web[sel];
        w.requestFocus();
        long t = SystemClock.uptimeMillis();
        MotionEvent d = MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, lx, ly, 0);
        d.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        MotionEvent u = MotionEvent.obtain(t, t + 60, MotionEvent.ACTION_UP, lx, ly, 0);
        u.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        w.dispatchTouchEvent(d);
        h.postDelayed(() -> { w.dispatchTouchEvent(u); u.recycle(); }, 60);
        d.recycle();
        puntero.pulso();
        if (!audioFijo && audioIdx != sel) { audioIdx = sel; aplicarAudio(); }
    }

    // ------------------------------------------------------------------ menú

    void abrirMenu() {
        if (modo == INTERACT) { for (OnnView o : onn) o.setActivo(false); puntero.setVisibility(View.GONE); }
        modo = MENU;
        refrescarFoco();
        ayuda.setVisibility(View.GONE);
        menu.setVisibility(View.VISIBLE);
        menu.bringToFront();
        menu.requestFocus();
        menu.evaluateJavascript("ui.abrir(" + estadoMenu().toString() + ")", null);
    }

    JSONObject estadoMenu() {
        JSONObject o = new JSONObject();
        try {
            int[] r = rect(sel);
            o.put("sel", sel);
            o.put("etq", etiqueta(sel));
            o.put("palabra", palabra());
            o.put("cantidad", cantidad);
            o.put("ampliado", ampliado);
            o.put("lado", (r[0] + r[2] / 2 < raiz.getWidth() / 2 && !ampliado) ? "der" : (ampliado ? "der" : "izq"));
            o.put("audioFijo", audioFijo);
            o.put("audioIdx", audioIdx);
            o.put("respaldo", respaldo[sel]);
            o.put("actual", q[sel].json());
            o.put("onnUnico", q[sel].esOnn() && contarOnnVisibles() == 1);
            JSONArray a = new JSONArray();
            for (Q x : q) a.put(x.json());
            o.put("cuadros", a);
        } catch (Exception ignored) {}
        return o;
    }

    void cerrarMenu() {
        menu.setVisibility(View.GONE);
        modo = NAV;
        raiz.requestFocus();
        refrescarFoco();
    }

    class PuenteMenu {
        @JavascriptInterface public void cerrar() { h.post(MainActivity.this::cerrarMenu); }
        @JavascriptInterface public void usar() {
            h.post(() -> { cerrarMenu(); entrarInteraccion(); });
        }
        @JavascriptInterface public void poner(String tipo, String valor, String titulo) {
            h.post(() -> {
                if (q[sel].esOnn() && !"onn".equals(tipo) && contarOnnVisibles() == 1) {
                    Toast.makeText(MainActivity.this, "Siempre debe haber un cuadro con las apps del Onn. Ponlo primero en otro cuadro.", Toast.LENGTH_LONG).show();
                    return;
                }
                Q nuevo = Q.nuevo(tipo, valor, titulo);
                nuevo.zoom = q[sel].zoom;
                q[sel] = nuevo;
                cargar(sel);
                guardarEstado();
                cerrarMenu();
            });
        }
        @JavascriptInterface public void ampliar() {
            h.post(() -> { ampliado = !ampliado; aplicarDiseno(); cerrarMenu(); });
        }
        @JavascriptInterface public void cantidad(int n) {
            h.post(() -> { ponerCantidad(n); cerrarMenu(); });
        }
        @JavascriptInterface public void audioFijo(boolean fijo) {
            h.post(() -> { audioFijo = fijo; audioIdx = sel; aplicarAudio(); guardarEstado(); cerrarMenu(); });
        }
        @JavascriptInterface public void recargar() { h.post(() -> { if (q[sel].esOnn()) { OnnView.cargarApps(MainActivity.this); } else web[sel].reload(); cerrarMenu(); }); }
        @JavascriptInterface public void atrasPagina() { h.post(() -> { if (web[sel].canGoBack()) web[sel].goBack(); cerrarMenu(); }); }
        @JavascriptInterface public void inicioCuadro() { h.post(() -> { cargar(sel); cerrarMenu(); }); }
        @JavascriptInterface public void respaldo() { h.post(() -> { abrirRespaldo(sel); cerrarMenu(); }); }
        @JavascriptInterface public void zoom(int delta) {
            h.post(() -> {
                q[sel].zoom = Math.max(50, Math.min(250, q[sel].zoom + delta));
                web[sel].getSettings().setTextZoom(q[sel].zoom);
                guardarEstado();
                menu.evaluateJavascript("ui.zoom(" + q[sel].zoom + ")", null);
            });
        }
        @JavascriptInterface public void cambiarCuadro(int i) {
            h.post(() -> {
                if (i < 0 || i >= cantidad) return;
                sel = i;
                if (ampliado) aplicarDiseno();
                if (!audioFijo) { audioIdx = sel; aplicarAudio(); }
                refrescarFoco();
                menu.evaluateJavascript("ui.abrir(" + estadoMenu().toString() + ")", null);
            });
        }
        @JavascriptInterface public void avisar(String t) { h.post(() -> Toast.makeText(MainActivity.this, t, Toast.LENGTH_LONG).show()); }
    }

    /** Pantalla de inicio: elegir 2, 3 o 4 cuadros. */
    class PuenteInicio {
        @JavascriptInterface public void elegir(int n) {
            h.post(() -> {
                inicio.setVisibility(View.GONE);
                modo = NAV;
                cantidad = (n == 2 || n == 3) ? n : 4;
                configurado = true;
                ampliado = false;
                sel = Math.min(sel, cantidad - 1);
                asegurarOnn();
                for (int i = 0; i < 4; i++) if (i >= cantidad) descargar(i);
                for (int i = 0; i < cantidad; i++) cargar(i);
                aplicarDiseno();
                raiz.requestFocus();
                refrescarFoco();
                guardarEstado();
                mostrarAyuda("Flechas: elegir cuadro  ·  OK: cambiar lo que se ve  ·  Flecha ▲ en el borde de arriba: menú", 8000);
            });
        }
        @JavascriptInterface public void salir() { h.post(MainActivity.this::finish); }
    }

    class PuenteCuadro {
        final int i;
        PuenteCuadro(int i) { this.i = i; }
        @JavascriptInterface public void noInsertable(String codigo) {
            h.post(() -> {
                if (!"yt".equals(q[i].tipo) || respaldo[i]) return;
                Toast.makeText(MainActivity.this, "Cuadro " + etiqueta(i) + ": este video no deja insertarse (" + codigo + "). Lo abro en YouTube móvil.", Toast.LENGTH_LONG).show();
                abrirRespaldo(i);
            });
        }
        @JavascriptInterface public boolean debeSonar() { return i == audioIdx; }
    }

    // ------------------------------------------------------------------ estado

    void cargarEstado() {
        SharedPreferences p = getSharedPreferences("cuadrantes", Context.MODE_PRIVATE);
        String s = p.getString("estado", null);
        try {
            if (s != null) {
                JSONObject o = new JSONObject(s);
                configurado = o.has("cantidad");           // los datos de la versión 1 no traían la cantidad
                cantidad = o.optInt("cantidad", 4);
                if (cantidad < 2 || cantidad > 4) cantidad = 4;
                sel = o.optInt("sel", 0);
                if (sel >= cantidad) sel = 0;
                audioFijo = o.optBoolean("audioFijo", false);
                audioIdx = o.optInt("audioIdx", sel);
                JSONArray a = o.getJSONArray("cuadros");
                for (int i = 0; i < 4; i++) q[i] = Q.de(a.getJSONObject(i));
                asegurarOnn();
                return;
            }
        } catch (Exception ignored) {}
        q[0] = Q.nuevo("onn", "onn", "Apps del Onn");
        q[1] = Q.nuevo("yt", "live:UC2Xq2PK-got3Rtz9ZJ32hLQ", "Noticias Caracol en vivo");
        q[2] = Q.nuevo("asset", "clima.html", "Clima en Bogotá");
        q[3] = Q.nuevo("web", "https://ebg-group457.github.io/lista-mercado/", "Mercar");
        sel = 0; audioIdx = 0; cantidad = 4; configurado = false;
    }

    void guardarEstado() {
        try {
            JSONObject o = new JSONObject();
            o.put("cantidad", cantidad); o.put("sel", sel);
            o.put("audioFijo", audioFijo); o.put("audioIdx", audioIdx);
            JSONArray a = new JSONArray();
            for (Q x : q) a.put(x.json());
            o.put("cuadros", a);
            if (configurado) getSharedPreferences("cuadrantes", Context.MODE_PRIVATE).edit().putString("estado", o.toString()).apply();
        } catch (Exception ignored) {}
    }

    // ------------------------------------------------------------------ utilidades

    void mostrarAyuda(String t, long ms) {
        ayuda.setText(t);
        ayuda.setVisibility(View.VISIBLE);
        ayuda.bringToFront();
        ayuda.setAlpha(1f);
        ayuda.animate().cancel();
        ayuda.animate().alpha(0f).setStartDelay(ms).setDuration(500).start();
    }

    String leerAsset(String n) {
        try (InputStream in = getAssets().open(n)) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[8192]; int r;
            while ((r = in.read(buf)) > 0) b.write(buf, 0, r);
            return b.toString("UTF-8");
        } catch (Exception e) { return ""; }
    }

    int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    /** Flecha de puntero dibujada a mano (no depende de recursos). */
    static class PunteroView extends View {
        final Paint relleno = new Paint(Paint.ANTI_ALIAS_FLAG), borde = new Paint(Paint.ANTI_ALIAS_FLAG), anillo = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path flecha = new Path();
        float pulso = 0f;
        PunteroView(Context c) {
            super(c);
            relleno.setColor(0xFFF3EEE4);
            borde.setColor(0xFF111317); borde.setStyle(Paint.Style.STROKE); borde.setStrokeJoin(Paint.Join.ROUND);
            anillo.setColor(VERDE); anillo.setStyle(Paint.Style.STROKE);
        }
        void pulso() { pulso = 1f; invalidate(); postDelayed(() -> { pulso = 0f; invalidate(); }, 180); }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), s = w / 30f;
            borde.setStrokeWidth(2.4f * s);
            anillo.setStrokeWidth(3f * s);
            flecha.reset();
            flecha.moveTo(3 * s, 2 * s);
            flecha.lineTo(3 * s, 28 * s);
            flecha.lineTo(10 * s, 22 * s);
            flecha.lineTo(15 * s, 33 * s);
            flecha.lineTo(20 * s, 31 * s);
            flecha.lineTo(15 * s, 20.5f * s);
            flecha.lineTo(24 * s, 20.5f * s);
            flecha.close();
            if (pulso > 0) c.drawCircle(3 * s, 2 * s, 9 * s, anillo);
            c.drawPath(flecha, relleno);
            c.drawPath(flecha, borde);
        }
    }
}
