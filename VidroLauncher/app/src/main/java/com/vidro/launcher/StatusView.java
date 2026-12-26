package com.vidro.launcher;

import android.content.*;
import android.graphics.*;
import android.net.*;
import android.os.*;
import android.telephony.TelephonyManager;
import android.view.View;
import java.text.SimpleDateFormat;
import java.util.*;

public class StatusView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float d;

    public StatusView(Context c) {
        super(c);
        d = getResources().getDisplayMetrics().density;
    }

    @Override protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), Math.round(48 * d));
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), mid = 24 * d, x = w - 96 * d;

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.WHITE);
        paint.setTextSize(17 * d);
        paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        c.drawText(new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date()),
                28 * d, mid + 6 * d, paint);

        // Pilula central
        paint.setColor(Color.BLACK);
        c.drawRoundRect(w / 2 - 56 * d, mid - 17 * d, w / 2 + 56 * d, mid + 17 * d,
                17 * d, 17 * d, paint);

        // Sinal do chip
        int level = 0;
        if (Build.VERSION.SDK_INT >= 28) {
            TelephonyManager phone = getContext().getSystemService(TelephonyManager.class);
            if (phone.getSignalStrength() != null) level = phone.getSignalStrength().getLevel();
        }
        for (int i = 0; i < 4; i++) {
            paint.setColor(i < level ? Color.WHITE : 0x66FFFFFF);
            float left = x + i * 5 * d;
            c.drawRoundRect(left, mid + 6 * d - (i + 2) * 2.4f * d, left + 3 * d, mid + 6 * d,
                    d, d, paint);
        }

        // Wi-Fi
        ConnectivityManager net = getContext().getSystemService(ConnectivityManager.class);
        NetworkCapabilities cap = net.getNetworkCapabilities(net.getActiveNetwork());
        boolean wifi = cap != null && cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
        paint.setColor(wifi ? Color.WHITE : 0x66FFFFFF);
        float cx = x + 32 * d, cy = mid + 6 * d;
        c.drawArc(cx - 4 * d, cy - 4 * d, cx + 4 * d, cy + 4 * d, 225, 90, true, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2.4f * d);
        for (float r = 7; r <= 11; r += 4) {
            c.drawArc(cx - r * d, cy - r * d, cx + r * d, cy + r * d, 225, 90, false, paint);
        }

        // Bateria
        Intent b = getContext().registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        float pct = b == null ? 0 : b.getIntExtra("level", 0) / (float) b.getIntExtra("scale", 100);
        float bx = x + 47 * d;
        paint.setStrokeWidth(d);
        paint.setColor(0x99FFFFFF);
        c.drawRoundRect(bx, mid - 6 * d, bx + 24 * d, mid + 6 * d, 4 * d, 4 * d, paint);
        paint.setStyle(Paint.Style.FILL);
        c.drawRect(bx + 25.5f * d, mid - 2 * d, bx + 27 * d, mid + 2 * d, paint);
        paint.setColor(Color.WHITE);
        c.drawRoundRect(bx + 2 * d, mid - 4 * d, bx + (2 + 20 * pct) * d, mid + 4 * d,
                2 * d, 2 * d, paint);

        postInvalidateDelayed(5000);
    }
}
