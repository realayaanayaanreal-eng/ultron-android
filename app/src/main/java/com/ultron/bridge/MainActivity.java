package com.ultron.bridge;
import android.app.Activity;
import android.content.Context;
import android.Manifest; import android.content.Intent; import android.content.pm.PackageManager;
import android.net.Uri; import android.os.*; import android.provider.Settings; import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity; import androidx.core.app.ActivityCompat;
public class MainActivity extends AppCompatActivity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        TextView tv = new TextView(this); tv.setText("ULTRON ACTIVE"); tv.setPadding(48,96,48,48); setContentView(tv);
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED)
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.RECORD_AUDIO}, 101);
        if (Build.VERSION.SDK_INT >= 30 && !Environment.isExternalStorageManager())
            startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_DIR, Uri.parse("package:" + getPackageName())));
        startForegroundService(new Intent(this, UltronService.class));
    }
}
