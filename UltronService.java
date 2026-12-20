package com.ultron.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.ContactsContract;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class UltronService extends Service {
    private static final String CH = "ultron_channel";
    private static final String[] WAKE = {
            "ultron", "अल्ट्रॉन", "अल्ट्रोन", "अल्ट्रान", "अल्ट्रौन", "अल्ट्रॉण", "अल्ट्रोण"
    };
    private static final List<String> STOP = Arrays.asList(
            "call", "dial", "कॉल", "फोन", "फ़ोन", "करो", "करना", "लगाओ", "लगा", "दो",
            "को", "मुझे", "please", "प्लीज", "प्लीज़", "खोलो", "open");

    private final Handler h = new Handler(Looper.getMainLooper());
    private SpeechRecognizer sr;
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private PowerManager.WakeLock wl;
    private boolean awaiting = false;
    private boolean alive = false;

    @Override
    public void onCreate() {
        super.onCreate();
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        nm.createNotificationChannel(
                new NotificationChannel(CH, "Ultron", NotificationManager.IMPORTANCE_LOW));
        PendingIntent pi = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class), 0);
        Notification n = new Notification.Builder(this, CH)
                .setContentTitle("अल्ट्रॉन चालू है")
                .setContentText("\"हे अल्ट्रॉन\" बोलिए")
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentIntent(pi)
                .build();
        startForeground(1, n);

        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ultron:wl");
        wl.acquire();

        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                tts.setLanguage(new Locale("hi", "IN"));
                ttsReady = true;
            }
        });
        alive = true;
        listen();
    }

    private void listen() {
        if (!alive) return;
        try {
            if (sr != null) sr.destroy();
            sr = SpeechRecognizer.createSpeechRecognizer(this);
            sr.setRecognitionListener(new RecognitionListener() {
                public void onReadyForSpeech(Bundle p) {}
                public void onBeginningOfSpeech() {}
                public void onRmsChanged(float v) {}
                public void onBufferReceived(byte[] b) {}
                public void onEndOfSpeech() {}
                public void onPartialResults(Bundle p) {}
                public void onEvent(int t, Bundle p) {}

                public void onError(int e) {
                    h.postDelayed(UltronService.this::listen,
                            e == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ? 1500 : 600);
                }

                public void onResults(Bundle r) {
                    handle(r.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION));
                    h.postDelayed(UltronService.this::listen, 400);
                }
            });
            Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN");
            i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5);
            i.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, getPackageName());
            sr.startListening(i);
        } catch (Exception e) {
            h.postDelayed(this::listen, 2000);
        }
    }

    private void handle(ArrayList<String> list) {
        if (list == null || list.isEmpty()) return;
        if (awaiting) {
            awaiting = false;
            run(list.get(0).toLowerCase(Locale.ROOT));
            return;
        }
        for (String s : list) {
            String t = s.toLowerCase(Locale.ROOT);
            for (String w : WAKE) {
                int idx = t.indexOf(w);
                if (idx >= 0) {
                    String rest = t.substring(idx + w.length()).trim();
                    if (rest.isEmpty()) {
                        awaiting = true;
                        h.postDelayed(() -> awaiting = false, 10000);
                        say("जी, बोलिए");
                    } else {
                        run(rest);
                    }
                    return;
                }
            }
        }
    }

    private boolean has(String c, String... keys) {
        for (String k : keys) if (c.contains(k)) return true;
        return false;
    }

    private void run(String c) {
        if (has(c, "youtube", "यूट्यूब", "यूटयूब", "यू ट्यूब")) {
            openApp("com.google.android.youtube");
        } else if (has(c, "whatsapp", "व्हाट्सऐप", "व्हाट्सएप", "वाट्सएप", "व्हाट्सअप", "वॉट्सऐप", "व्हाट्स ऐप")) {
            openApp("com.whatsapp");
        } else if (has(c, "call", "कॉल", "फोन", "फ़ोन", "dial")) {
            String digits = c.replaceAll("[^0-9]", "");
            if (digits.length() >= 5) {
                call(digits);
                return;
            }
            StringBuilder sb = new StringBuilder();
            for (String t : c.split("\\s+")) {
                if (!STOP.contains(t)) sb.append(t).append(' ');
            }
            String name = sb.toString().trim();
            if (name.isEmpty()) {
                Intent d = new Intent(Intent.ACTION_DIAL);
                d.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(d);
                return;
            }
            String num = findNumber(name);
            if (num != null) {
                say(name + " को कॉल कर रहा हूँ");
                call(num);
            } else {
                say("कॉन्टैक्ट नहीं मिला");
            }
        } else {
            say("समझ नहीं आया");
        }
    }

    private String findNumber(String name) {
        try (Cursor cu = getContentResolver().query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                new String[]{ContactsContract.CommonDataKinds.Phone.NUMBER},
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " LIKE ?",
                new String[]{"%" + name + "%"}, null)) {
            if (cu != null && cu.moveToFirst()) return cu.getString(0);
        } catch (Exception ignored) {
        }
        return null;
    }

    private void call(String num) {
        try {
            Intent i = new Intent(Intent.ACTION_CALL, Uri.parse("tel:" + Uri.encode(num)));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Exception e) {
            say("कॉल नहीं हो पाया");
        }
    }

    private void openApp(String pkg) {
        Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
        if (i == null) {
            say("ऐप नहीं मिला");
            return;
        }
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(i);
    }

    private void say(String s) {
        if (ttsReady) tts.speak(s, TextToSpeech.QUEUE_FLUSH, null, "u");
    }

    @Override
    public int onStartCommand(Intent i, int f, int id) {
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        alive = false;
        h.removeCallbacksAndMessages(null);
        if (sr != null) sr.destroy();
        if (tts != null) tts.shutdown();
        if (wl != null && wl.isHeld()) wl.release();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent i) {
        return null;
    }
}
