package id.mil.tniau.skadik204.tacticalptt;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

public class TacticalBackgroundService extends Service {

    public static final String CHANNEL_ID = "tactical_netcomm_ptt_bg_channel";
    public static final int NOTIFICATION_ID = 20401;

    public static final String ACTION_START_OR_UPDATE = "id.mil.tniau.skadik204.action.START_OR_UPDATE";
    public static final String ACTION_STOP = "id.mil.tniau.skadik204.action.STOP";

    public static final String EXTRA_CALLSIGN = "extra_callsign";
    public static final String EXTRA_CHANNEL = "extra_channel";
    public static final String EXTRA_STATUS = "extra_status";

    public static volatile boolean isRunning = false;

    private PowerManager.WakeLock wakeLock;
    private WifiManager.WifiLock wifiLock;
    private WifiManager.MulticastLock multicastLock;

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        acquireBackgroundLocks();
        isRunning = true;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            releaseBackgroundLocks();
            isRunning = false;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE);
            } else {
                stopForeground(true);
            }
            stopSelf();
            return START_NOT_STICKY;
        }

        String callsign = intent != null && intent.getStringExtra(EXTRA_CALLSIGN) != null
                ? intent.getStringExtra(EXTRA_CALLSIGN)
                : "UNIT";
        int channel = intent != null ? intent.getIntExtra(EXTRA_CHANNEL, 12) : 12;
        String status = intent != null && intent.getStringExtra(EXTRA_STATUS) != null
                ? intent.getStringExtra(EXTRA_STATUS)
                : "SIAGA LATAR BELAKANG • PTT/VOX AKTIF";

        Notification notification = buildPersistentNotification(callsign, channel, status);
        startForegroundCompat(notification);
        isRunning = true;

        return START_STICKY;
    }

    private void startForegroundCompat(Notification notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            boolean hasMic = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                    == PackageManager.PERMISSION_GRANTED;
            int serviceTypes = hasMic
                    ? (ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE | ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
                    : ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK;
            startForeground(NOTIFICATION_ID, notification, serviceTypes);
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            boolean hasMic = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                    == PackageManager.PERMISSION_GRANTED;
            int serviceTypes = hasMic
                    ? (ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE | ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
                    : ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK;
            startForeground(NOTIFICATION_ID, notification, serviceTypes);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
    }

    private Notification buildPersistentNotification(String callsign, int channel, String status) {
        Intent launchIntent = new Intent(this, MainActivity.class);
        launchIntent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int pendingFlags = Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                ? PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
                : PendingIntent.FLAG_UPDATE_CURRENT;
        PendingIntent contentIntent = PendingIntent.getActivity(this, 0, launchIntent, pendingFlags);

        String channelStr = String.format(java.util.Locale.US, "CH %02d", channel);
        String title = "TACTICAL NET-COMM SKADIK 204 • " + channelStr;
        String body = callsign + " • " + status;

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle(title)
                .setContentText(body)
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setCategory(NotificationCompat.CATEGORY_SERVICE)
                .setContentIntent(contentIntent)
                .build();
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "Tactical PTT Background Radio",
                    NotificationManager.IMPORTANCE_LOW
            );
            channel.setDescription("Menjaga koneksi WebSocket, WebRTC, VOX, dan pemutaran suara RX tetap aktif di latar belakang.");
            channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    private void acquireBackgroundLocks() {
        try {
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            if (pm != null && wakeLock == null) {
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "TacticalNetComm::BackgroundRadioLock");
                wakeLock.setReferenceCounted(false);
                if (!wakeLock.isHeld()) {
                    wakeLock.acquire();
                }
            }
        } catch (Exception ignored) {
        }

        try {
            WifiManager wm = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wm != null) {
                if (wifiLock == null) {
                    int mode = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                            ? WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                            : WifiManager.WIFI_MODE_FULL_HIGH_PERF;
                    wifiLock = wm.createWifiLock(mode, "TacticalNetComm::WifiRadioLock");
                    wifiLock.setReferenceCounted(false);
                    if (!wifiLock.isHeld()) {
                        wifiLock.acquire();
                    }
                }
                if (multicastLock == null) {
                    multicastLock = wm.createMulticastLock("TacticalNetComm::MulticastLock");
                    multicastLock.setReferenceCounted(false);
                    if (!multicastLock.isHeld()) {
                        multicastLock.acquire();
                    }
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void releaseBackgroundLocks() {
        try {
            if (wakeLock != null && wakeLock.isHeld()) {
                wakeLock.release();
            }
            wakeLock = null;
        } catch (Exception ignored) {
        }
        try {
            if (wifiLock != null && wifiLock.isHeld()) {
                wifiLock.release();
            }
            wifiLock = null;
        } catch (Exception ignored) {
        }
        try {
            if (multicastLock != null && multicastLock.isHeld()) {
                multicastLock.release();
            }
            multicastLock = null;
        } catch (Exception ignored) {
        }
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        // Keep service sticky when user swipes away recents or switches apps
        super.onTaskRemoved(rootIntent);
    }

    @Override
    public void onDestroy() {
        releaseBackgroundLocks();
        isRunning = false;
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
