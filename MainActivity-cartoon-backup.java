package com.ultron.assistant;

import android.app.Activity;
import android.os.Bundle;
import android.os.SystemClock;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import android.graphics.Typeface;

public final class MainActivity extends Activity {

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(20, 35, 20, 25);
        root.setBackgroundColor(Color.rgb(5, 7, 13));

        TextView title = new TextView(this);
        title.setText("U L T R O N");
        title.setTextSize(27);
        title.setTextColor(Color.rgb(235, 40, 50));
        title.setGravity(Gravity.CENTER);
        title.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));

        TextView subtitle = new TextView(this);
        subtitle.setText("ARTIFICIAL INTELLIGENCE");
        subtitle.setTextSize(10);
        subtitle.setTextColor(Color.GRAY);
        subtitle.setGravity(Gravity.CENTER);

        CoreView core = new CoreView(this);

        TextView status = new TextView(this);
        status.setText("SYSTEM ONLINE");
        status.setTextSize(13);
        status.setTextColor(Color.rgb(240, 45, 55));
        status.setGravity(Gravity.CENTER);
        status.setPadding(0, 12, 0, 8);

        TextView footer = new TextView(this);
        footer.setText("YOUR PERSONAL AI ASSISTANT");
        footer.setTextSize(10);
        footer.setTextColor(Color.GRAY);
        footer.setGravity(Gravity.CENTER);

        root.addView(title);
        root.addView(subtitle);
        root.addView(core, new LinearLayout.LayoutParams(
            -1, 0, 1
        ));
        root.addView(status);
        root.addView(footer);

        setContentView(root);
    }

    public static class CoreView extends View {
        Paint p = new Paint(3);
        long start = SystemClock.uptimeMillis();

        public CoreView(Activity context) {
            super(context);
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        }

        void circle(Canvas c, float x, float y, float r,
                    int color, float stroke) {
            p.setColor(color);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(stroke);
            p.setShader(null);
            p.clearShadowLayer();
            c.drawCircle(x, y, r, p);
        }

        @Override
        protected void onDraw(Canvas c) {
            super.onDraw(c);

            float x = getWidth() / 2f;
            float y = getHeight() / 2f;
            float base = Math.min(getWidth(), getHeight()) * 0.34f;

            float t = (SystemClock.uptimeMillis() - start) / 1000f;
            float pulse = (float)Math.sin(t * 2.5f);

            p.setStyle(Paint.Style.FILL);
            p.setShader(null);
            p.setColor(Color.rgb(100, 0, 10));
            p.setShadowLayer(45, 0, 0,
                Color.argb(150, 220, 0, 20));
            c.drawCircle(x, y, base * (1.1f + pulse * 0.025f), p);
            p.clearShadowLayer();

            c.save();
            c.rotate(t * 22, x, y);

            for (int i = 0; i < 3; i++) {
                float r = base * (1.15f + i * 0.22f);
                circle(c, x, y, r,
                    i == 1 ? Color.rgb(190, 20, 35)
                           : Color.rgb(90, 100, 115), 2);

                p.setStyle(Paint.Style.FILL);
                p.setColor(Color.rgb(255, 40, 50));
                c.drawCircle(x + r, y, 4, p);
            }
            c.restore();

            c.save();
            c.rotate(-t * 35, x, y);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3);
            p.setColor(Color.rgb(220, 35, 48));
            c.drawArc(x - base * 1.48f, y - base * 1.48f,
                x + base * 1.48f, y + base * 1.48f,
                20, 105, false, p);
            c.drawArc(x - base * 1.48f, y - base * 1.48f,
                x + base * 1.48f, y + base * 1.48f,
                200, 75, false, p);
            c.restore();

            float face = base * 0.78f;

            p.setStyle(Paint.Style.FILL);
            p.setShader(new LinearGradient(
                x - face, y - face, x + face, y + face,
                Color.rgb(230, 235, 240),
                Color.rgb(45, 50, 60),
                Shader.TileMode.CLAMP
            ));
            Path head = new Path();
            head.moveTo(x, y - face);
            head.lineTo(x + face * 0.72f, y - face * 0.55f);
            head.lineTo(x + face * 0.62f, y + face * 0.65f);
            head.lineTo(x, y + face);
            head.lineTo(x - face * 0.62f, y + face * 0.65f);
            head.lineTo(x - face * 0.72f, y - face * 0.55f);
            head.close();
            c.drawPath(head, p);
            p.setShader(null);

            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2);
            p.setColor(Color.rgb(255, 70, 75));
            c.drawPath(head, p);

            p.setStyle(Paint.Style.FILL);
            p.setColor(Color.rgb(120, 0, 8));
            c.drawOval(x - face * 0.55f, y - face * 0.15f,
                x - face * 0.08f, y + face * 0.03f, p);
            c.drawOval(x + face * 0.08f, y - face * 0.15f,
                x + face * 0.55f, y + face * 0.03f, p);

            p.setColor(Color.RED);
            p.setShadowLayer(14, 0, 0, Color.RED);
            c.drawOval(x - face * 0.48f, y - face * 0.12f,
                x - face * 0.13f, y - face * 0.02f, p);
            c.drawOval(x + face * 0.13f, y - face * 0.12f,
                x + face * 0.48f, y - face * 0.02f, p);
            p.clearShadowLayer();

            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3);
            p.setColor(Color.rgb(35, 38, 45));
            c.drawLine(x - face * 0.25f, y + face * 0.42f,
                x + face * 0.25f, y + face * 0.42f, p);

            postInvalidateDelayed(33);
        }
    }
}
