package com.geminifm.karaoke;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Kemas kini automatik:
 *  - Kandungan app (HTML/JS) dimuat turun senyap dari GitHub Releases dan dipakai serta-merta.
 *  - Jika kod Android berubah, pengguna ditawarkan pasang APK baharu (Android wajibkan pengguna tekan "Pasang").
 */
public class Updater {
    static final String LATEST = "https://api.github.com/repos/mohdsah/GeminiFMKaraoke/releases/latest";
    static final String PREFS = "gfm-update";

    public interface Listener { void onWebUpdated(int version, File dir); }

    /** Folder kandungan web terkini yang dimuat turun, atau null jika guna yang dibundel dalam APK. */
    public static File activeWebDir(Context c) {
        SharedPreferences p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        int webVer = p.getInt("webVer", 0);
        String dir = p.getString("webDir", null);
        if (webVer <= BuildConfig.VERSION_CODE || dir == null) {
            // APK yang dipasang sudah lebih baharu: buang salinan lama
            for (File f : c.getFilesDir().listFiles()) if (f.getName().startsWith("www_")) deleteTree(f);
            p.edit().remove("webVer").remove("webDir").apply();
            return null;
        }
        File d = new File(c.getFilesDir(), dir);
        return new File(d, "index.html").isFile() ? d : null;
    }

    public static int webVersion(Context c) {
        return Math.max(BuildConfig.VERSION_CODE, c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("webVer", 0));
    }

    public static void check(final Activity act, final Listener l) {
        new Thread(() -> {
            try {
                JSONObject rel = new JSONObject(new String(get(LATEST), "UTF-8"));
                String tag = rel.optString("tag_name", "");
                if (!tag.startsWith("b")) return;
                int n = Integer.parseInt(tag.substring(1));
                if (n <= webVersion(act)) return;
                String body = rel.optString("body", "");
                String hash = body.contains("native:") ? body.substring(body.indexOf("native:") + 7).trim().split("\\s")[0] : "";
                String webUrl = null, apkUrl = null;
                JSONArray as = rel.optJSONArray("assets");
                for (int i = 0; as != null && i < as.length(); i++) {
                    JSONObject a = as.getJSONObject(i);
                    String name = a.optString("name");
                    if (name.equals("web.zip")) webUrl = a.optString("browser_download_url");
                    if (name.endsWith(".apk")) apkUrl = a.optString("browser_download_url");
                }
                if (!hash.equals(BuildConfig.NATIVE_HASH)) {
                    if (apkUrl != null && n > BuildConfig.VERSION_CODE) offerApk(act, apkUrl, n);
                    return; // kandungan web baharu perlukan APK baharu
                }
                if (webUrl == null) return;
                File dir = new File(act.getFilesDir(), "www_" + n), tmp = new File(act.getFilesDir(), "tmp_" + n);
                deleteTree(tmp);
                unzip(get(webUrl), tmp);
                if (!new File(tmp, "index.html").isFile()) { deleteTree(tmp); return; }
                deleteTree(dir);
                if (!tmp.renameTo(dir)) return;
                SharedPreferences p = act.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
                String old = p.getString("webDir", null);
                p.edit().putInt("webVer", n).putString("webDir", dir.getName()).apply();
                if (old != null && !old.equals(dir.getName())) deleteTree(new File(act.getFilesDir(), old));
                act.runOnUiThread(() -> l.onWebUpdated(n, dir));
            } catch (Exception ignored) { /* tiada internet atau GitHub sibuk: cuba lagi lain kali */ }
        }).start();
    }

    static void offerApk(final Activity act, final String url, final int n) {
        act.runOnUiThread(() -> new AlertDialog.Builder(act)
                .setTitle("Versi baharu GEMINIFM tersedia")
                .setMessage("Kemas kini ke build " + n + " sekarang? App akan dimuat turun dan anda hanya perlu tekan \"Pasang\".")
                .setPositiveButton("Kemas Kini", (d, w) -> downloadApk(act, url))
                .setNegativeButton("Nanti", null)
                .show());
    }

    static void downloadApk(final Activity act, final String url) {
        Toast.makeText(act, "Memuat turun kemas kini…", Toast.LENGTH_LONG).show();
        new Thread(() -> {
            try {
                File f = new File(act.getExternalFilesDir(null), "GEMINIFM-update.apk");
                try (FileOutputStream fo = new FileOutputStream(f)) { fo.write(get(url)); }
                act.runOnUiThread(() -> {
                    if (Build.VERSION.SDK_INT >= 26 && !act.getPackageManager().canRequestPackageInstalls()) {
                        Toast.makeText(act, "Benarkan GEMINIFM memasang app, kemudian tekan Kembali.", Toast.LENGTH_LONG).show();
                        act.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + act.getPackageName())));
                    }
                    Uri u = FileProvider.getUriForFile(act, act.getPackageName() + ".files", f);
                    Intent i = new Intent(Intent.ACTION_VIEW).setDataAndType(u, "application/vnd.android.package-archive")
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                    act.startActivity(i);
                });
            } catch (Exception e) {
                act.runOnUiThread(() -> Toast.makeText(act, "Muat turun kemas kini gagal", Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    static byte[] get(String u) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
        c.setRequestProperty("User-Agent", "GEMINIFM-Karaoke");
        c.setRequestProperty("Accept", u.contains("api.github.com") ? "application/vnd.github+json" : "application/octet-stream");
        c.setConnectTimeout(15000);
        c.setReadTimeout(60000);
        c.setInstanceFollowRedirects(true);
        if (c.getResponseCode() >= 300) throw new Exception("HTTP " + c.getResponseCode());
        try (InputStream in = new BufferedInputStream(c.getInputStream())) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[65536];
            int r;
            while ((r = in.read(b)) > 0) out.write(b, 0, r);
            return out.toByteArray();
        }
    }

    static void unzip(byte[] data, File dest) throws Exception {
        String root = dest.getCanonicalPath() + File.separator;
        try (ZipInputStream z = new ZipInputStream(new java.io.ByteArrayInputStream(data))) {
            ZipEntry e;
            byte[] b = new byte[65536];
            while ((e = z.getNextEntry()) != null) {
                File f = new File(dest, e.getName());
                if (!f.getCanonicalPath().startsWith(root)) throw new SecurityException("zip tidak sah");
                if (e.isDirectory()) { f.mkdirs(); continue; }
                f.getParentFile().mkdirs();
                try (FileOutputStream fo = new FileOutputStream(f)) {
                    int r;
                    while ((r = z.read(b)) > 0) fo.write(b, 0, r);
                }
            }
        }
    }

    static void deleteTree(File f) {
        if (f == null || !f.exists()) return;
        File[] k = f.listFiles();
        if (k != null) for (File c : k) deleteTree(c);
        f.delete();
    }
}
