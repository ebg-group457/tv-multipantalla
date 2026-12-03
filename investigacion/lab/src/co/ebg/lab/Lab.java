package co.ebg.lab;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.hardware.display.*;
import android.media.Image;
import android.media.ImageReader;
import android.os.*;
import android.provider.Settings;
import android.util.Log;
import android.view.*;
import java.lang.reflect.*;
import java.util.*;

/** Laboratorio: ¿puede una app normal mostrar OTRA app (o el inicio del Onn) dentro de un cuadro? Todo se escribe en logcat con la etiqueta LAB. */
public class Lab extends Activity {
  static final String T = "LAB";
  final Handler h = new Handler(Looper.getMainLooper());
  ImageReader lector; VirtualDisplay vd; int vdId = -1;

  void log(String s) { Log.i(T, s); }

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    TextView();
    log("=== INICIO LAB  SDK=" + Build.VERSION.SDK_INT + " " + Build.MODEL + " ===");
    h.postDelayed(this::e1_caracteristicas, 500);
    h.postDelayed(this::e2_activityView, 1500);
    h.postDelayed(this::e4_censoAllowEmbedded, 2500);
    h.postDelayed(this::e6_overlayYProyeccion, 4000);
    if (getIntent().getBooleanExtra("control", false)) { h.postDelayed(this::control, 1000); return; }
    h.postDelayed(this::e3_pantallaVirtual, 6000);
  }
  void TextView() { android.widget.TextView t = new android.widget.TextView(this); t.setText("Laboratorio: mira logcat -s LAB"); t.setTextSize(30); setContentView(t); }

  // E1 ---------------------------------------------------------------------------------------
  void e1_caracteristicas() {
    PackageManager pm = getPackageManager();
    String[] f = {"android.software.leanback", "android.software.picture_in_picture", "android.software.activities_on_secondary_displays",
      "android.software.freeform_window_management", "android.software.cant_save_state", "android.hardware.type.television", "android.software.live_tv"};
    for (String x : f) log("E1 característica " + x + " = " + pm.hasSystemFeature(x));
    for (String n : new String[]{"config_supportsSplitScreenMultiWindow", "config_supportsMultiWindow", "config_supportsMultiDisplay", "config_freeformWindowManagement", "config_supportsPictureInPicture"}) {
      int id = Resources_getSystem().getIdentifier(n, "bool", "android");
      log("E1 config interna " + n + " = " + (id == 0 ? "(no existe)" : Resources_getSystem().getBoolean(id)));
    }
    log("E1 isInMultiWindowMode(esta app) = " + isInMultiWindowMode());
    DisplayManager dm = (DisplayManager) getSystemService(DISPLAY_SERVICE);
    for (Display d : dm.getDisplays()) log("E1 display " + d.getDisplayId() + " '" + d.getName() + "' flags=" + d.getFlags());
  }
  android.content.res.Resources Resources_getSystem() { return android.content.res.Resources.getSystem(); }

  // E2 ---------------------------------------------------------------------------------------
  void e2_activityView() {
    String[] clases = {"android.app.ActivityView", "android.window.TaskView", "com.android.wm.shell.TaskView", "android.app.ActivityTaskManager", "android.app.IActivityTaskManager"};
    for (String c : clases) {
      try {
        Class<?> k = Class.forName(c);
        log("E2 clase " + c + " ENCONTRADA");
        try {
          if (c.equals("android.app.ActivityView")) {
            Constructor<?> ctor = k.getConstructor(Context.class);
            Object av = ctor.newInstance(this);
            log("E2 ActivityView instanciada: " + av);
          }
        } catch (Throwable t) { log("E2 ActivityView NO se pudo crear: " + t.getClass().getSimpleName() + ": " + (t.getCause() != null ? t.getCause() : t)); }
      } catch (Throwable t) { log("E2 clase " + c + " NO accesible: " + t.getClass().getSimpleName() + " " + t.getMessage()); }
    }
    try { Method m = Activity.class.getMethod("setLaunchDisplayId", int.class); log("E2 ?" + m); } catch (Throwable t) { log("E2 Activity.setLaunchDisplayId no existe (esperado)"); }
    try { ActivityOptions o = ActivityOptions.makeBasic(); o.setLaunchDisplayId(0); log("E2 ActivityOptions.setLaunchDisplayId(0) es API pública (nivel 26)"); } catch (Throwable t) { log("E2 " + t); }
  }

  // E4 ---------------------------------------------------------------------------------------
  void e4_censoAllowEmbedded() {
    PackageManager pm = getPackageManager();
    int total = 0, emb = 0, lean = 0, leanEmb = 0;
    List<String> lista = new ArrayList<>();
    for (PackageInfo p : pm.getInstalledPackages(PackageManager.GET_ACTIVITIES)) {
      if (p.activities == null) continue;
      for (ActivityInfo a : p.activities) {
        total++;
        boolean e = (a.flags & 0x80000000) != 0; // ActivityInfo.FLAG_ALLOW_EMBEDDED (oculta)
        if (e) { emb++; lista.add(a.packageName + "/" + a.name.replaceFirst(".*\\.", "")); }
      }
    }
    Intent li = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
    for (ResolveInfo r : pm.queryIntentActivities(li, 0)) { lean++; if ((r.activityInfo.flags & 0x80000000) != 0) leanEmb++; }
    Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
    for (ResolveInfo r : pm.queryIntentActivities(home, 0)) log("E4 HOME = " + r.activityInfo.packageName + "/" + r.activityInfo.name + " allowEmbedded=" + ((r.activityInfo.flags & 0x80000000) != 0) + " resizeable=" + ((r.activityInfo.flags & ActivityInfo.FLAG_SINGLE_USER) ));
    log("E4 actividades instaladas=" + total + "  con allowEmbedded=" + emb + "  apps del lanzador TV=" + lean + "  de ellas con allowEmbedded=" + leanEmb);
    log("E4 allowEmbedded: " + lista);
  }

  // E6 ---------------------------------------------------------------------------------------
  void e6_overlayYProyeccion() {
    log("E6 Settings.canDrawOverlays = " + Settings.canDrawOverlays(this));
    Intent ov = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:" + getPackageName()));
    log("E6 pantalla para conceder 'mostrar sobre otras apps' existe en este TV = " + (ov.resolveActivity(getPackageManager()) != null));
    try {
      android.media.projection.MediaProjectionManager mp = (android.media.projection.MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
      Intent pi = mp.createScreenCaptureIntent();
      log("E6 diálogo de captura de pantalla (MediaProjection) existe = " + (pi.resolveActivity(getPackageManager()) != null) + " -> " + pi.resolveActivity(getPackageManager()));
    } catch (Throwable t) { log("E6 MediaProjection: " + t); }
  }

  // E3 ---------------------------------------------------------------------------------------
  final String[] nombresVar = {"PUBLIC|OWN_CONTENT_ONLY", "solo OWN_CONTENT_ONLY (privada)", "PUBLIC|OWN_CONTENT_ONLY|PRESENTATION", "PUBLIC|OWN_CONTENT_ONLY|SUPPORTS_TOUCH|ROTATES_WITH_CONTENT"};
  final int[] banderasVar = {
    DisplayManager.VIRTUAL_DISPLAY_FLAG_PUBLIC | DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY,
    DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY,
    DisplayManager.VIRTUAL_DISPLAY_FLAG_PUBLIC | DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY | DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION,
    DisplayManager.VIRTUAL_DISPLAY_FLAG_PUBLIC | DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY | (1 << 6) | (1 << 7)};
  void e3_pantallaVirtual() {
    long t = 0;
    for (int v = 0; v < banderasVar.length; v++) {
      final int vv = v;
      h.postDelayed(() -> probarVariante(vv), t);
      t += 24000;
    }
    h.postDelayed(this::fin, t + 1000);
  }

  void probarVariante(int v) {
    if (vd != null) { vd.release(); vd = null; }
    if (lector != null) lector.close();
    vdId = -1;
    DisplayManager dm = (DisplayManager) getSystemService(DISPLAY_SERVICE);
    lector = ImageReader.newInstance(960, 540, PixelFormat.RGBA_8888, 2);
    log("E3 ---- variante " + v + ": " + nombresVar[v]);
    try {
      vd = dm.createVirtualDisplay("cuadro-onn-" + v, 960, 540, 213, lector.getSurface(), banderasVar[v]);
      vdId = vd.getDisplay().getDisplayId();
      log("E3 pantalla virtual creada: id=" + vdId + " flags de la pantalla=0x" + Integer.toHexString(vd.getDisplay().getFlags()));
    } catch (Throwable th) { log("E3 NO se pudo crear: " + th.getClass().getSimpleName() + ": " + th.getMessage()); return; }
    final List<Object[]> casos = new ArrayList<>();
    casos.add(new Object[]{"PROPIA (misma app, mismo uid)", new Intent(this, Invitada.class)});
    casos.add(new Object[]{"PROPIA con android:allowEmbedded=true", new Intent(this, InvitadaEmbebible.class)});
    PackageManager pm = getPackageManager();
    casos.add(new Object[]{"AJENA: inicio del Onn (HOME)", new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)});
    Intent li = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
    int n = 0;
    for (ResolveInfo r : pm.queryIntentActivities(li, 0)) {
      if (r.activityInfo.packageName.equals(getPackageName())) continue;
      casos.add(new Object[]{"AJENA: " + r.activityInfo.packageName, new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER).setComponent(new ComponentName(r.activityInfo.packageName, r.activityInfo.name))});
      if (++n >= 2) break;
    }
    for (int k = 0; k < casos.size(); k++) { final Object[] c = casos.get(k); h.postDelayed(() -> lanzar((String) c[0], (Intent) c[1]), 800 + 4500L * k); }
  }

  void lanzar(String que, Intent in) {
    try {
      in.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_MULTIPLE_TASK);
      ActivityOptions o = ActivityOptions.makeBasic(); o.setLaunchDisplayId(vdId);
      startActivity(in, o.toBundle());
      log("E3 startActivity(" + que + ") en display " + vdId + " -> llamada aceptada (no lanzó excepción)");
    } catch (Throwable t) { log("E3 startActivity(" + que + ") en display " + vdId + " -> EXCEPCIÓN " + t.getClass().getSimpleName() + ": " + t.getMessage()); }
    h.postDelayed(() -> medir(que), 2500);
  }

  void medir(String que) {
    try {
      Image im = lector.acquireLatestImage();
      if (im == null) { log("E3 [" + que + "] la pantalla virtual NO produjo ningún cuadro"); return; }
      Image.Plane p = im.getPlanes()[0]; java.nio.ByteBuffer bb = p.getBuffer(); int rs = p.getRowStride(), ps = p.getPixelStride();
      long no = 0, tot = 0, r = 0, g = 0, bl = 0;
      for (int y = 0; y < im.getHeight(); y += 6) for (int x = 0; x < im.getWidth(); x += 6) {
        int o = y * rs + x * ps; int rr = bb.get(o) & 255, gg = bb.get(o + 1) & 255, b2 = bb.get(o + 2) & 255; tot++; if (rr + gg + b2 > 30) { no++; r += rr; g += gg; bl += b2; }
      }
      im.close();
      log("E3 [" + que + "] píxeles NO negros en la pantalla virtual = " + (100 * no / Math.max(1, tot)) + "%  color medio=" + (no > 0 ? (r / no) + "," + (g / no) + "," + (bl / no) : "-"));
    } catch (Throwable t) { log("E3 medir " + t); }
  }

  /** Control: lo mismo, pero en la pantalla real (display 0). Debe funcionar; así sabemos que los rechazos de arriba son por la pantalla virtual. */
  void control() {
    vdId = 0;
    lanzar("CONTROL en display 0: actividad propia", new Intent(this, Invitada.class));
    h.postDelayed(() -> lanzar("CONTROL en display 0: Ajustes del Onn", new Intent(Intent.ACTION_MAIN).setComponent(new ComponentName("com.android.tv.settings", "com.android.tv.settings.MainSettings")).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)), 4000);
    h.postDelayed(this::fin, 9000);
  }

  void fin() { log("=== FIN LAB ==="); }
}
