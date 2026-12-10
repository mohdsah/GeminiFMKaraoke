package com.geminifm.karaoke;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.TimeUnit;

/** Semak notifikasi baharu kira-kira setiap 15 minit (tanpa Firebase) dan papar di telefon. */
public class NotifWorker extends Worker {
    static final String URL_ = "https://gvwxmwhlxfnkgsmkcxmx.supabase.co/rest/v1/rpc/device_notifications";
    static final String KEY = "sb_publishable_DgxzsJAnBoB_E-aWcbn64g_L_5I7ViE";
    static final String CH = "gfm_notif", PREFS = "gfm-notif";

    public NotifWorker(@NonNull Context c, @NonNull WorkerParameters p) { super(c, p); }

    public static void schedule(Context c) {
        PeriodicWorkRequest r = new PeriodicWorkRequest.Builder(NotifWorker.class, 15, TimeUnit.MINUTES)
                .setConstraints(new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build();
        WorkManager.getInstance(c).enqueueUniquePeriodicWork("gfm-notif", ExistingPeriodicWorkPolicy.KEEP, r);
    }

    public static void channel(Context c) {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = c.getSystemService(NotificationManager.class);
            if (nm.getNotificationChannel(CH) == null)
                nm.createNotificationChannel(new NotificationChannel(CH, "Pemberitahuan GEMINIFM", NotificationManager.IMPORTANCE_DEFAULT));
        }
    }

    @NonNull @Override
    public Result doWork() {
        Context c = getApplicationContext();
        SharedPreferences p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String dev = p.getString("device", null);
        if (dev == null || !p.getBoolean("on", true)) return Result.success();
        long after = p.getLong("lastId", 0);
        try {
            HttpURLConnection h = (HttpURLConnection) new URL(URL_).openConnection();
            h.setRequestMethod("POST");
            h.setDoOutput(true);
            h.setConnectTimeout(15000); h.setReadTimeout(20000);
            h.setRequestProperty("apikey", KEY);
            h.setRequestProperty("Content-Type", "application/json");
            try (OutputStream o = h.getOutputStream()) { o.write(new JSONObject().put("k", dev).put("after", after).toString().getBytes("UTF-8")); }
            if (h.getResponseCode() >= 300) return Result.retry();
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            try (InputStream in = h.getInputStream()) { byte[] b = new byte[8192]; int n; while ((n = in.read(b)) > 0) buf.write(b, 0, n); }
            JSONArray arr = new JSONArray(buf.toString("UTF-8"));
            channel(c);
            long max = after;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject n = arr.getJSONObject(i);
                long id = n.getLong("id");
                max = Math.max(max, id);
                if (after == 0) continue; // kali pertama: jangan banjiri dengan notifikasi lama
                Intent open = new Intent(c, MainActivity.class).putExtra("notif", n.optJSONObject("data") != null ? n.getJSONObject("data").toString() : "{}")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                PendingIntent pi = PendingIntent.getActivity(c, (int) id, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                NotificationCompat.Builder b = new NotificationCompat.Builder(c, CH)
                        .setSmallIcon(R.drawable.ic_notif)
                        .setContentTitle(n.optString("title", "GEMINIFM"))
                        .setContentText(n.isNull("body") ? "" : n.optString("body", ""))
                        .setStyle(new NotificationCompat.BigTextStyle().bigText(n.isNull("body") ? "" : n.optString("body", "")))
                        .setColor(0xFFC43BFF)
                        .setAutoCancel(true)
                        .setContentIntent(pi);
                try { NotificationManagerCompat.from(c).notify((int) (id % 100000) + 100, b.build()); } catch (SecurityException ignored) {}
            }
            p.edit().putLong("lastId", max).apply();
            return Result.success();
        } catch (Exception e) {
            return Result.retry();
        }
    }
}
