package id.mil.tniau.skadik204.tacticalptt;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;

import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.getcapacitor.BridgeActivity;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends BridgeActivity {

    private static final int REQ_TACTICAL_PERMISSIONS = 20402;
    private String lastCallsign = "UNIT";
    private int lastChannel = 12;
    private String lastStatus = "SIAGA LATAR BELAKANG";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        configureWebViewForBackgroundAudio();
        requestEssentialRuntimePermissions();
        startTacticalBackgroundService(lastCallsign, lastChannel, lastStatus);
    }

    private void configureWebViewForBackgroundAudio() {
        if (this.bridge == null) return;
        WebView webView = this.bridge.getWebView();
        if (webView == null) return;

        WebSettings settings = webView.getSettings();
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);

        webView.addJavascriptInterface(new TacticalNativeBridge(), "TacticalNativeBridge");

        // Keep speaker routing ready for PTT/VOX communication
        try {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am != null) {
                am.setMode(AudioManager.MODE_NORMAL);
            }
        } catch (Exception ignored) {
        }
    }

    private void requestEssentialRuntimePermissions() {
        List<String> needed = new ArrayList<>();
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.RECORD_AUDIO);
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.CAMERA);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS);
        }
        if (!needed.isEmpty()) {
            ActivityCompat.requestPermissions(this, needed.toArray(new String[0]), REQ_TACTICAL_PERMISSIONS);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_TACTICAL_PERMISSIONS) {
            // Re-start foreground service so Android 14+ upgrades type to microphone|mediaPlayback
            startTacticalBackgroundService(lastCallsign, lastChannel, lastStatus);
        }
    }

    private void startTacticalBackgroundService(String callsign, int channel, String status) {
        lastCallsign = callsign;
        lastChannel = channel;
        lastStatus = status;

        Intent serviceIntent = new Intent(this, TacticalBackgroundService.class);
        serviceIntent.setAction(TacticalBackgroundService.ACTION_START_OR_UPDATE);
        serviceIntent.putExtra(TacticalBackgroundService.EXTRA_CALLSIGN, callsign);
        serviceIntent.putExtra(TacticalBackgroundService.EXTRA_CHANNEL, channel);
        serviceIntent.putExtra(TacticalBackgroundService.EXTRA_STATUS, status);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ContextCompat.startForegroundService(this, serviceIntent);
        } else {
            startService(serviceIntent);
        }
    }

    private void stopTacticalBackgroundService() {
        Intent serviceIntent = new Intent(this, TacticalBackgroundService.class);
        serviceIntent.setAction(TacticalBackgroundService.ACTION_STOP);
        startService(serviceIntent);
    }

    @Override
    public void onPause() {
        super.onPause();
        // Keep WebView JS timers, WebSockets, MQTT, WebRTC & Web Audio VOX alive while user opens another APK
        if (TacticalBackgroundService.isRunning && this.bridge != null && this.bridge.getWebView() != null) {
            WebView wv = this.bridge.getWebView();
            wv.onResume();
            wv.resumeTimers();
        }
    }

    @Override
    public void onStop() {
        super.onStop();
        if (TacticalBackgroundService.isRunning && this.bridge != null && this.bridge.getWebView() != null) {
            WebView wv = this.bridge.getWebView();
            wv.onResume();
            wv.resumeTimers();
        }
    }

    public class TacticalNativeBridge {
        @JavascriptInterface
        public boolean isNativeAndroid() {
            return true;
        }

        @JavascriptInterface
        public void startBackgroundService(String callsign, int channel, String status) {
            runOnUiThread(() -> startTacticalBackgroundService(
                    callsign != null && !callsign.isEmpty() ? callsign : "UNIT",
                    channel > 0 ? channel : 12,
                    status != null && !status.isEmpty() ? status : "SIAGA LATAR BELAKANG"
            ));
        }

        @JavascriptInterface
        public void updateBackgroundStatus(String callsign, int channel, String status) {
            runOnUiThread(() -> startTacticalBackgroundService(
                    callsign != null && !callsign.isEmpty() ? callsign : lastCallsign,
                    channel > 0 ? channel : lastChannel,
                    status != null && !status.isEmpty() ? status : lastStatus
            ));
        }

        @JavascriptInterface
        public void stopBackgroundService() {
            runOnUiThread(() -> stopTacticalBackgroundService());
        }

        @JavascriptInterface
        public boolean isIgnoringBatteryOptimizations() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
                return pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
            }
            return true;
        }

        @JavascriptInterface
        public void requestIgnoreBatteryOptimizations() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                runOnUiThread(() -> {
                    try {
                        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
                        if (pm != null && !pm.isIgnoringBatteryOptimizations(getPackageName())) {
                            Intent intent = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
                            intent.setData(Uri.parse("package:" + getPackageName()));
                            startActivity(intent);
                        }
                    } catch (Exception ignored) {
                    }
                });
            }
        }

        @JavascriptInterface
        public void requestRuntimePermissions() {
            runOnUiThread(() -> requestEssentialRuntimePermissions());
        }
    }
}
