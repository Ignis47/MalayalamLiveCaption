package com.malayalam.livecaption;

import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {

    private static final int OVERLAY_REQUEST_CODE = 1001;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        android.widget.LinearLayout layout = new android.widget.LinearLayout(this);
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        layout.setPadding(48, 80, 48, 48);

        TextView title = new TextView(this);
        title.setText("Malayalam Live Caption");
        title.setTextSize(24f);
        title.setPadding(0, 0, 0, 24);

        TextView desc = new TextView(this);
        desc.setText("ഏത് ആപ്പിലെയും ഓൺലൈൻ വീഡിയോയ്ക്ക് മുകളിൽ ഫ്ലോട്ടിംഗ് മലയാളം സബ്‌ടൈറ്റിൽ കാണിക്കാൻ ആദ്യം Overlay Permission നൽകുക.");
        desc.setTextSize(16f);
        desc.setPadding(0, 0, 0, 36);

        Button btnPermission = new Button(this);
        btnPermission.setText("1. Allow Overlay Permission");
        btnPermission.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
                Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName()));
                startActivityForResult(intent, OVERLAY_REQUEST_CODE);
            } else {
                Toast.makeText(this, "Overlay Permission ഇതിനകം അനുവദിച്ചിട്ടുണ്ട്", Toast.LENGTH_SHORT).show();
            }
        });

        Button btnStart = new Button(this);
        btnStart.setText("2. Start Floating Subtitle");
        btnStart.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "ആദ്യം Overlay Permission നൽകുക", Toast.LENGTH_SHORT).show();
                return;
            }
            Intent serviceIntent = new Intent(this, CaptionOverlayService.class);
            startService(serviceIntent);
            Toast.makeText(this, "ഫ്ലോട്ടിംഗ് സബ്‌ടൈറ്റിൽ വിൻഡോ ആരംഭിച്ചു", Toast.LENGTH_SHORT).show();
        });

        layout.addView(title);
        layout.addView(desc);
        layout.addView(btnPermission);
        layout.addView(btnStart);
        setContentView(layout);
    }
}
