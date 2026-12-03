package com.example.chinatalk;

import android.app.Activity;
import android.os.Bundle;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.JavascriptInterface;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import java.util.Locale;
import java.util.Set;

public class MainActivity extends Activity {
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private String voiceGender = "default";

    @Override public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                int result = tts.setLanguage(Locale.SIMPLIFIED_CHINESE);
                ttsReady = result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED;
                applyVoice();
            }
        });
        WebView web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.setWebViewClient(new WebViewClient());
        web.addJavascriptInterface(new Object() {
            @JavascriptInterface public void setVoiceGender(String gender) {
                runOnUiThread(() -> { voiceGender = gender; applyVoice(); });
            }
            @JavascriptInterface public void speak(String text) {
                runOnUiThread(() -> {
                    if (ttsReady && tts != null) {
                        applyVoice();
                        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "china-talk-utterance");
                    }
                });
            }
        }, "AndroidBridge");
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");
    }

    private void applyVoice() {
        if (tts == null || !ttsReady || "default".equals(voiceGender)) return;
        Set<Voice> voices = tts.getVoices();
        if (voices == null) return;
        for (Voice voice : voices) {
            if (!voice.getLocale().getLanguage().equals("zh")) continue;
            String name = voice.getName().toLowerCase(Locale.ROOT);
            boolean match = "female".equals(voiceGender) &&
                (name.contains("female") || name.contains("woman") || name.contains("女"));
            match = match || ("male".equals(voiceGender) &&
                (name.contains("male") || name.contains("man") || name.contains("男")));
            if (match) { tts.setVoice(voice); return; }
        }
    }

    @Override public void onDestroy() {
        if (tts != null) { tts.stop(); tts.shutdown(); }
        super.onDestroy();
    }
}
