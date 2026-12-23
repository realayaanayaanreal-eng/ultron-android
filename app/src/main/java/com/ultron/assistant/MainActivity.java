package com.ultron.assistant;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import java.util.Random;

public final class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_FULLSCREEN |
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        );
        setContentView(new CoreView(this));
        requestUltronPermissions();
    }

    private void requestUltronPermissions() {
        if (Build.VERSION.SDK_INT >= 23) {
            boolean mic = checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED;
            boolean termux = checkSelfPermission("com.termux.permission.RUN_COMMAND")
                == PackageManager.PERMISSION_GRANTED;

            if (!mic || !termux) {
                requestPermissions(new String[]{
                    android.Manifest.permission.RECORD_AUDIO,
                    "com.termux.permission.RUN_COMMAND"
                }, 701);
                return;
            }
        }
        startUltronService();
    }

    private void startUltronService() {
        try {
            android.util.Log.i("ULTRON", "Requesting service start");
            Intent intent = new Intent(this, UltronService.class);
            if (Build.VERSION.SDK_INT >= 26) {
                startForegroundService(intent);
            } else {
                startService(intent);
            }
            android.util.Log.i("ULTRON", "Service start request sent");
        } catch (Exception e) {
            android.util.Log.e("ULTRON", "Service start failed", e);
            Toast.makeText(this, "ULTRON start failed: " + e.getMessage(),
                Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onRequestPermissionsResult(
        int requestCode, String[] permissions, int[] grantResults
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 701) {
            boolean mic = checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED;
            boolean termux = checkSelfPermission("com.termux.permission.RUN_COMMAND")
                == PackageManager.PERMISSION_GRANTED;

            if (mic && termux) {
                startUltronService();
            } else {
                android.util.Log.e("ULTRON",
                    "Permission denied: microphone=" + mic + ", runCommand=" + termux);
            }
        }
    }

    final class CoreView extends View {
        Paint p = new Paint(3);
        Random random = new Random(7);
        float rotation = 0;
        float pulse = 0;
        float voiceGlow = 0;
        float[] px = new float[100];
        float[] py = new float[100];
        float[] speed = new float[100];

        CoreView(Context c) {
            super(c);
            for (int i=0;i<100;i++) {
                px[i] = random.nextFloat();
                py[i] = random.nextFloat();
                speed[i] = 0.001f + random.nextFloat()*0.004f;
            }
        }

        void paint(int color, float width, Paint.Style style) {
            p.setColor(color);
            p.setStrokeWidth(width);
            p.setStyle(style);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setShader(null);
            p.setMaskFilter(null);
        }

        @Override
        protected void onDraw(Canvas c) {
            super.onDraw(c);
            float w=getWidth(), h=getHeight();
            float cx=w/2, cy=h*0.43f;
            float unit=Math.min(w,h)*0.39f;
            float targetVoice = VoiceReceiver.voiceActive ? 1f : 0f;
            voiceGlow += (targetVoice - voiceGlow) * 0.30f;
            c.drawColor(Color.rgb(3,5,12));

            // Background grid
            paint(Color.argb(22,255,35,45),1,Paint.Style.STROKE);
            for(int i=0;i<12;i++) {
                float y=h*i/12f;
                c.drawLine(0,y,w,y,p);
            }
            for(int i=0;i<12;i++) {
                float x=w*i/12f;
                c.drawLine(x,0,x,h,p);
            }

            // Ambient energy glow
            p.setStyle(Paint.Style.FILL);
            p.setShader(new RadialGradient(cx,cy,unit*1.8f,
                new int[]{Color.argb(90+(int)(150*voiceGlow),255,0,25),
                    Color.argb(35+(int)(65*voiceGlow),180,0,20),Color.TRANSPARENT},
                null,Shader.TileMode.CLAMP));
            c.drawCircle(cx,cy,unit*1.8f,p);
            p.setShader(null);

            // Floating particles
            for(int i=0;i<100;i++) {
                float twinkle = (float)(0.5 + 0.5*Math.sin(pulse*2.2f+i*0.73f));
                px[i]+=speed[i]*(1f+voiceGlow*1.8f);
                if(px[i]>1) px[i]=0;
                float x=px[i]*w;
                float y=py[i]*h;
                float particleSize=1.2f+(i%3)+voiceGlow*2.0f*twinkle;
                paint(Color.argb(65+(int)(175*voiceGlow*twinkle),255,35,55),1,Paint.Style.FILL);
                c.drawCircle(x,y,particleSize*2.2f,p);
                paint(Color.argb(100+(int)(155*voiceGlow*twinkle),255,105,115),1,Paint.Style.FILL);
                c.drawCircle(x,y,particleSize,p);
            }

            c.save();
            c.translate(cx,cy);
            c.rotate(rotation);

            // Outer rotating segmented rings
            for(int ring=0;ring<5;ring++) {
                float r=unit*(0.58f+ring*0.115f);
                paint(Color.argb(Math.min(255,190-ring*22+(int)(55*voiceGlow)),255,35,48),2.2f,Paint.Style.STROKE);
                RectF oval=new RectF(-r,-r,r,r);
                for(int a=0;a<360;a+=30) {
                    c.drawArc(oval,a+ring*12,17,false,p);
                }
            }

            // Technical radial lines
            paint(Color.argb(125,255,65,75),1.2f,Paint.Style.STROKE);
            for(int i=0;i<48;i++) {
                c.save();
                c.rotate(i*7.5f);
                float r1=unit*0.48f;
                float r2=unit*(i%4==0?0.59f:0.53f);
                c.drawLine(0,-r1,0,-r2,p);
                c.restore();
            }
            c.restore();

            // Powerful voice-synchronized red core halo
            float wave=(float)Math.sin(pulse*2.0f);
            p.setStyle(Paint.Style.FILL);
            p.setShader(new RadialGradient(cx,cy,unit*(0.72f+0.12f*voiceGlow),
                new int[]{Color.argb(105+(int)(125*voiceGlow),255,15,30),
                    Color.argb(55+(int)(100*voiceGlow),255,0,20),Color.TRANSPARENT},
                null,Shader.TileMode.CLAMP));
            c.drawCircle(cx,cy,unit*(0.72f+0.12f*voiceGlow),p);
            p.setShader(null);

            // Central plasma sphere
            float radius=unit*(0.39f+0.018f*(float)Math.sin(pulse)+
                0.10f*voiceGlow+0.025f*voiceGlow*wave);
            p.setStyle(Paint.Style.FILL);
            p.setShader(new RadialGradient(cx-unit*.10f,cy-unit*.12f,radius*1.4f,
                new int[]{Color.rgb(255,125,130),Color.rgb(255,20,35),
                    Color.rgb(105,0,15),Color.rgb(12,0,8)},
                new float[]{0f,.24f,.68f,1f},Shader.TileMode.CLAMP));
            c.drawCircle(cx,cy,radius,p);
            p.setShader(null);

            // Core energy bands
            paint(Color.argb(190+(int)(65*voiceGlow),255,115,125),
                2.0f+voiceGlow*1.8f,Paint.Style.STROKE);
            c.drawOval(new RectF(cx-radius*.86f,cy-radius*.30f,
                cx+radius*.86f,cy+radius*.30f),p);
            c.save();
            c.rotate(-35,cx,cy);
            c.drawOval(new RectF(cx-radius*.88f,cy-radius*.27f,
                cx+radius*.88f,cy+radius*.27f),p);
            c.restore();

            // Inner bright nucleus
            p.setStyle(Paint.Style.FILL);
            p.setShader(new RadialGradient(cx,cy,radius*.38f,
                new int[]{Color.WHITE,Color.rgb(255,75,80),
                    Color.rgb(255,0,20),Color.TRANSPARENT},
                null,Shader.TileMode.CLAMP));
            c.drawCircle(cx,cy,radius*.38f,p);
            p.setShader(null);

            // HUD text
            paint(Color.rgb(255,45,58),2,Paint.Style.STROKE);
            p.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(17);
            c.drawText("U L T R O N",cx,h*.79f,p);

            paint(Color.LTGRAY,1,Paint.Style.FILL);
            p.setTextSize(10);
            p.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));
            c.drawText("ARTIFICIAL INTELLIGENCE CORE",cx,h*.79f+25,p);

            paint(Color.rgb(255,65,75),1,Paint.Style.FILL);
            p.setTextSize(11);
            c.drawText("● SYSTEM ONLINE",cx,h*.79f+53,p);
            paint(Color.GRAY,1,Paint.Style.FILL);
            p.setTextSize(9);
            c.drawText("NEURAL ENGINE  //  ACTIVE",cx,h*.79f+72,p);

            rotation += VoiceReceiver.voiceActive ? 5.0f : 0.45f;
            pulse += VoiceReceiver.voiceActive ? 0.32f : 0.055f;
            postInvalidateDelayed(33);
        }
    }
}
