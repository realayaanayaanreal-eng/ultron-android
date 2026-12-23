package com.ultron.assistant;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

public final class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        layout.setBackgroundColor(Color.rgb(15, 20, 32));
        layout.setPadding(24, 24, 24, 24);

        TextView title = new TextView(this);
        title.setText("ULTRON");
        title.setTextSize(34);
        title.setTextColor(Color.WHITE);
        title.setGravity(Gravity.CENTER);

        TextView message = new TextView(this);
        message.setText("Namaste! Main ULTRON hoon.");
        message.setTextSize(18);
        message.setTextColor(Color.LTGRAY);
        message.setGravity(Gravity.CENTER);
        message.setPadding(0, 20, 0, 0);

        layout.addView(title);
        layout.addView(message);

        setContentView(layout);
    }
}
