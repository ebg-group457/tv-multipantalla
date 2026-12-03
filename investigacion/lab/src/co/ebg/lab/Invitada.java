package co.ebg.lab;
import android.app.Activity; import android.graphics.Color; import android.os.Bundle; import android.view.Gravity; import android.widget.TextView;
public class Invitada extends Activity {
  @Override protected void onCreate(Bundle b){ super.onCreate(b);
    TextView t=new TextView(this); t.setText("ACTIVIDAD PROPIA en display "+getDisplay().getDisplayId()); t.setTextSize(40); t.setTextColor(Color.WHITE); t.setBackgroundColor(Color.rgb(200,30,30)); t.setGravity(Gravity.CENTER);
    setContentView(t); }
}
