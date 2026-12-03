package co.ebg.cuadrantes;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.View;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Cuadro «Apps del Onn»: un lanzador pequeño con las apps instaladas en el televisor (ícono o banner reales,
 * leídos con PackageManager). Android no deja meter la app real corriendo dentro de otra app, así que al elegir
 * una se abre a pantalla completa y con Atrás se vuelve a Cuadrantes.
 */
public class OnnView extends View {
    static final int APP = 0, INICIO = 1, FIJAR = 2;

    static class Item {
        int tipo = APP;
        String pkg = "", label = "";
        Drawable img;
        boolean banner;
        Intent intent;
        boolean fav;
    }

    // ---- datos compartidos por los 4 cuadros ----
    static List<Item> apps = null;
    static boolean cargando = false;
    static long cargadoEn = 0;
    static final List<OnnView> vistas = new ArrayList<>();
    static final Handler ui = new Handler(Looper.getMainLooper());

    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final android.text.TextPaint txt = new android.text.TextPaint(Paint.ANTI_ALIAS_FLAG);
    final RectF r = new RectF();
    final Path path = new Path();
    final SharedPreferences prefs;
    final float u;                    // 1 px a 1080p
    List<Item> lista = new ArrayList<>();
    boolean activo = false;
    boolean modoFijar = false;
    int sel = 0;
    float scroll = 0;
    int cols = 3;
    Typeface fuente;

    public OnnView(Context c, Typeface f) {
        super(c);
        fuente = f;
        prefs = c.getSharedPreferences("cuadrantes", Context.MODE_PRIVATE);
        u = Math.max(0.6f, c.getResources().getDisplayMetrics().heightPixels / 1080f);
        setFocusable(false);
        txt.setTypeface(f);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        vistas.add(this);
        if (apps == null || System.currentTimeMillis() - cadaCuanto() > 120000) cargarApps(getContext());
        reconstruir();
    }

    long cadaCuanto() { return cargadoEn; }

    @Override protected void onDetachedFromWindow() { vistas.remove(this); super.onDetachedFromWindow(); }

    // ------------------------------------------------------------------ datos

    static void cargarApps(final Context ctx) {
        if (cargando) return;
        cargando = true;
        new Thread(() -> {
            List<Item> out = new ArrayList<>();
            try {
                PackageManager pm = ctx.getPackageManager();
                Set<String> vistos = new HashSet<>();
                String[] cats = {Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER};
                for (String cat : cats) {
                    Intent in = new Intent(Intent.ACTION_MAIN).addCategory(cat);
                    for (ResolveInfo ri : pm.queryIntentActivities(in, 0)) {
                        ActivityInfo ai = ri.activityInfo;
                        if (ai.packageName.equals(ctx.getPackageName()) || !vistos.add(ai.packageName)) continue;
                        Item it = new Item();
                        it.pkg = ai.packageName;
                        CharSequence l = ri.loadLabel(pm);
                        it.label = l == null ? ai.packageName : l.toString();
                        Drawable b = null;
                        try { b = ai.loadBanner(pm); } catch (Throwable ignored) {}
                        if (b == null) try { b = ai.applicationInfo.loadBanner(pm); } catch (Throwable ignored) {}
                        if (b != null) { it.img = b; it.banner = true; }
                        else { try { it.img = ri.loadIcon(pm); } catch (Throwable ignored) {} }
                        it.intent = new Intent(Intent.ACTION_MAIN).addCategory(cat)
                                .setComponent(new ComponentName(ai.packageName, ai.name))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                        out.add(it);
                    }
                }
            } catch (Throwable ignored) {}
            final List<Item> fin = out;
            ui.post(() -> {
                apps = fin; cargando = false; cargadoEn = System.currentTimeMillis();
                for (OnnView v : new ArrayList<>(vistas)) v.reconstruir();
            });
        }).start();
    }

    Set<String> favs() { return new HashSet<>(prefs.getStringSet("favs", new HashSet<String>())); }

    void reconstruir() {
        List<Item> n = new ArrayList<>();
        Item home = new Item(); home.tipo = INICIO; home.label = "Inicio del Onn"; n.add(home);
        Item fj = new Item(); fj.tipo = FIJAR; n.add(fj);
        if (apps != null) {
            Set<String> f = favs();
            List<Item> a = new ArrayList<>(apps);
            for (Item it : a) it.fav = f.contains(it.pkg);
            Collections.sort(a, new Comparator<Item>() {
                @Override public int compare(Item x, Item y) {
                    if (x.fav != y.fav) return x.fav ? -1 : 1;
                    return x.label.compareToIgnoreCase(y.label);
                }
            });
            n.addAll(a);
        }
        String quedo = (sel >= 0 && sel < lista.size()) ? lista.get(sel).pkg : null;
        lista = n;
        if (quedo != null && !quedo.isEmpty()) for (int i = 0; i < lista.size(); i++) if (lista.get(i).pkg.equals(quedo)) { sel = i; break; }
        if (sel >= lista.size()) sel = Math.max(0, lista.size() - 1);
        invalidate();
    }

    // ------------------------------------------------------------------ control

    void setActivo(boolean a) {
        activo = a;
        if (!a) modoFijar = false;
        if (a) { sel = Math.min(sel, Math.max(0, lista.size() - 1)); if (sel < 2 && lista.size() > 2) sel = 2; }
        invalidate();
    }

    void mover(int dx, int dy) {
        if (lista.isEmpty()) return;
        int n = sel;
        if (dx != 0) n += dx;
        if (dy != 0) {
            n += dy * cols;
            if (n >= lista.size() && dy > 0) {
                int filaSel = sel / cols, ultimaFila = (lista.size() - 1) / cols;
                n = (filaSel < ultimaFila) ? lista.size() - 1 : sel;
            }
        }
        sel = Math.max(0, Math.min(lista.size() - 1, n));
        invalidate();
    }

    /** OK sobre el elemento elegido: devuelve la app que hay que abrir, o null si solo cambió algo aquí. */
    Item activar() {
        if (sel < 0 || sel >= lista.size()) return null;
        Item it = lista.get(sel);
        if (it.tipo == FIJAR) { modoFijar = !modoFijar; invalidate(); return null; }
        if (it.tipo == APP && modoFijar) {
            Set<String> f = favs();
            if (!f.remove(it.pkg)) f.add(it.pkg);
            prefs.edit().putStringSet("favs", f).apply();
            reconstruir();
            return null;
        }
        return it;
    }

    // ------------------------------------------------------------------ dibujo

    @Override protected void onDraw(Canvas c) {
        int W = getWidth(), H = getHeight();
        c.drawColor(0xFF111317);
        float pad = 18 * u, gap = 14 * u, top = 70 * u;
        cols = Math.max(2, (int) ((W - 2 * pad) / (300 * u)));
        float cw = (W - 2 * pad - (cols - 1) * gap) / cols;
        float th = cw * 9f / 16f, lh = 40 * u, ch = th + lh + gap;
        int filas = (lista.size() + cols - 1) / cols;
        float maxScroll = Math.max(0, top + filas * ch - H + pad);
        float filaTop = top + (sel / cols) * ch - scroll;
        if (filaTop < top - 4) scroll -= (top - filaTop) + 6 * u;
        else if (filaTop + ch > H - 2) scroll += (filaTop + ch - H) + 12 * u;
        scroll = Math.max(0, Math.min(maxScroll, scroll));

        txt.setTextSize(24 * u);
        for (int i = 0; i < lista.size(); i++) {
            Item it = lista.get(i);
            int fila = i / cols, col = i % cols;
            float x = pad + col * (cw + gap), y = top + fila * ch - scroll;
            if (y + ch < 0 || y > H) continue;
            boolean esSel = activo && i == sel;
            // tarjeta
            p.setStyle(Paint.Style.FILL);
            p.setColor(it.tipo == FIJAR && modoFijar ? 0xFFFFB020 : (esSel ? 0xFF2A2F38 : 0xFF1C2027));
            r.set(x, y, x + cw, y + th);
            c.drawRoundRect(r, 10 * u, 10 * u, p);
            if (it.tipo == APP && it.img != null) {
                if (it.banner) {
                    it.img.setBounds((int) x, (int) y, (int) (x + cw), (int) (y + th));
                } else {
                    float s = th * 0.62f;
                    it.img.setBounds((int) (x + (cw - s) / 2), (int) (y + (th - s) / 2), (int) (x + (cw + s) / 2), (int) (y + (th + s) / 2));
                }
                c.save();
                path.reset(); path.addRoundRect(r, 10 * u, 10 * u, Path.Direction.CW); c.clipPath(path);
                it.img.draw(c);
                c.restore();
            } else if (it.tipo == INICIO) {
                dibujarCasa(c, x + cw / 2, y + th / 2, th * 0.34f);
            } else if (it.tipo == FIJAR) {
                dibujarEstrella(c, x + cw / 2, y + th / 2, th * 0.30f, modoFijar ? 0xFF111317 : 0xFFFFB020, true);
            }
            if (it.tipo == APP && it.fav) dibujarEstrella(c, x + cw - 24 * u, y + 24 * u, 15 * u, 0xFFFFB020, true);
            // borde de selección
            if (esSel) {
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(5 * u); p.setColor(0xFF3DDC97);
                r.set(x - 2 * u, y - 2 * u, x + cw + 2 * u, y + th + 2 * u);
                c.drawRoundRect(r, 12 * u, 12 * u, p);
            }
            // nombre
            String t = it.tipo == INICIO ? "Inicio del Onn" : it.tipo == FIJAR ? (modoFijar ? "Fijando: OK marca ★" : "Fijar favoritas ★") : it.label;
            txt.setColor(esSel ? 0xFFF3EEE4 : 0xFFB9BDC3);
            txt.setTypeface(esSel ? Typeface.create(fuente, Typeface.BOLD) : fuente);
            CharSequence e = TextUtils.ellipsize(t, txt, cw - 6 * u, TextUtils.TruncateAt.END);
            c.drawText(e, 0, e.length(), x + 3 * u, y + th + 29 * u, txt);
        }
        if (apps == null) {
            txt.setColor(0xFF9AA0A6); txt.setTextSize(30 * u);
            c.drawText("Cargando las apps del Onn…", pad, top + 3 * ch + 40 * u, txt);
        }
    }

    void dibujarCasa(Canvas c, float cx, float cy, float s) {
        p.setStyle(Paint.Style.FILL); p.setColor(0xFFF3EEE4);
        path.reset();
        path.moveTo(cx - s, cy); path.lineTo(cx, cy - s * 0.95f); path.lineTo(cx + s, cy); path.lineTo(cx + s * 0.72f, cy); path.lineTo(cx + s * 0.72f, cy + s * 0.9f);
        path.lineTo(cx + s * 0.2f, cy + s * 0.9f); path.lineTo(cx + s * 0.2f, cy + s * 0.3f); path.lineTo(cx - s * 0.2f, cy + s * 0.3f); path.lineTo(cx - s * 0.2f, cy + s * 0.9f);
        path.lineTo(cx - s * 0.72f, cy + s * 0.9f); path.lineTo(cx - s * 0.72f, cy); path.close();
        c.drawPath(path, p);
    }

    void dibujarEstrella(Canvas c, float cx, float cy, float R, int color, boolean lleno) {
        path.reset();
        for (int i = 0; i < 10; i++) {
            double a = -Math.PI / 2 + i * Math.PI / 5;
            float rr = (i % 2 == 0) ? R : R * 0.42f;
            float px = cx + (float) Math.cos(a) * rr, py = cy + (float) Math.sin(a) * rr;
            if (i == 0) path.moveTo(px, py); else path.lineTo(px, py);
        }
        path.close();
        p.setStyle(Paint.Style.FILL); p.setColor(color);
        c.drawPath(path, p);
    }
}
