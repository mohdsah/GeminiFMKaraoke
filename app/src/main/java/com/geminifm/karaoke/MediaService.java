package com.geminifm.karaoke;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.IBinder;

/** Pemain di skrin kunci & panel notifikasi; mengekalkan lagu bermain bila skrin mati. */
public class MediaService extends Service {
    static final String CH = "gfm_player";
    static final int ID = 7001;
    static MediaSession session;
    static String title = "", artist = "";
    static boolean playing = false;
    static MediaService inst;

    public static void update(Context c, String t, String a, boolean p) {
        title = t == null ? "" : t; artist = a == null ? "" : a; playing = p;
        if (inst != null) { try { inst.show(); return; } catch (Exception ignored) {} }
        Intent i = new Intent(c, MediaService.class).setAction("UPDATE");
        try {
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
        } catch (Exception ignored) {}
    }

    public static void stop(Context c) { c.stopService(new Intent(c, MediaService.class)); }

    @Override
    public void onCreate() {
        super.onCreate();
        inst = this;
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CH) == null) {
            NotificationChannel ch = new NotificationChannel(CH, "Pemain lagu", NotificationManager.IMPORTANCE_LOW);
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }
        session = new MediaSession(this, "GEMINIFM");
        session.setCallback(new MediaSession.Callback() {
            @Override public void onPlay() { MainActivity.media("play"); }
            @Override public void onPause() { MainActivity.media("pause"); }
            @Override public void onSkipToNext() { MainActivity.media("next"); }
            @Override public void onSkipToPrevious() { MainActivity.media("prev"); }
            @Override public void onStop() { MainActivity.media("pause"); }
        });
        session.setActive(true);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String a = intent != null ? intent.getAction() : null;
        if ("PREV".equals(a)) MainActivity.media("prev");
        else if ("TOGGLE".equals(a)) MainActivity.media(playing ? "pause" : "play");
        else if ("NEXT".equals(a)) MainActivity.media("next");
        else if ("CLOSE".equals(a)) { MainActivity.media("pause"); stopForeground(true); stopSelf(); return START_NOT_STICKY; }
        show();
        return START_NOT_STICKY;
    }

    private PendingIntent act(String action, int code) {
        return PendingIntent.getService(this, code, new Intent(this, MediaService.class).setAction(action),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private void show() {
        session.setMetadata(new MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, artist)
                .putString(MediaMetadata.METADATA_KEY_ALBUM, "GEMINIFM Karaoke").build());
        session.setPlaybackState(new PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE
                        | PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_SKIP_TO_PREVIOUS)
                .setState(playing ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1f).build());
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Bitmap big = BitmapFactory.decodeResource(getResources(), R.drawable.ic_notif);
        Notification.Builder b = (Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CH) : new Notification.Builder(this))
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle(title.isEmpty() ? "GEMINIFM Karaoke" : title)
                .setContentText(artist)
                .setContentIntent(open)
                .setDeleteIntent(act("CLOSE", 5))
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setOngoing(playing)
                .setColor(0xFFC43BFF)
                .addAction(new Notification.Action.Builder(android.R.drawable.ic_media_previous, "Sebelum", act("PREV", 1)).build())
                .addAction(new Notification.Action.Builder(playing ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play, playing ? "Jeda" : "Main", act("TOGGLE", 2)).build())
                .addAction(new Notification.Action.Builder(android.R.drawable.ic_media_next, "Seterusnya", act("NEXT", 3)).build())
                .setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()).setShowActionsInCompactView(0, 1, 2));
        if (big != null) b.setLargeIcon(big);
        Notification n = b.build();
        if (Build.VERSION.SDK_INT >= 29) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        else startForeground(ID, n);
        if (!playing) stopForeground(false);
    }

    @Override
    public void onDestroy() {
        inst = null;
        if (session != null) { session.setActive(false); session.release(); session = null; }
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
