package com.example.chinatalk;

import android.app.Activity;
import android.os.Bundle;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.JavascriptInterface;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import java.util.Set;
import java.util.Locale;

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
                applyVoiceGender();
            }
        });
        WebView web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.setWebViewClient(new WebViewClient());
        web.addJavascriptInterface(new Object() {
            @JavascriptInterface public void setVoiceGender(String gender) {
                runOnUiThread(() -> { voiceGender = gender == null ? "default" : gender; applyVoiceGender(); });
            }
            @JavascriptInterface public void speak(String text) {
                runOnUiThread(() -> {
                    if (ttsReady && tts != null) { applyVoiceGender(); tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "china-talk-utterance"); }
                });
            }
        }, "AndroidBridge");
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");
    }
    private void applyVoiceGender() {
        if (tts == null) return;
        Set<Voice> voices = tts.getVoices();
        if (voices != null && !"default".equals(voiceGender)) {
            // Samsung Mandarin voice packs are labelled Voice 1 (female) and Voice 2 (male).
            // Prefer engine voice identifiers if the installed Samsung TTS exposes them.
            String wanted = "female".equals(voiceGender) ? "voice1" : "voice2";
            for (Voice voice : voices) {
                Locale locale = voice.getLocale();
                if (locale == null || !"zh".equals(locale.getLanguage())) continue;
                String name = voice.getName().toLowerCase(Locale.ROOT).replace("_", "").replace("-", "");
                if (name.contains(wanted) || name.contains("female".equals(voiceGender) ? "female" : "male")) {
                    if (tts.setVoice(voice) == TextToSpeech.SUCCESS) {
                        tts.setPitch(1.0f);
                        return;
                    }
                }
            }
        }
        // Samsung voice packs are selected by the engine's own setting screen on some versions.
        // Do not misrepresent pitch-shifted speech as a genuine gender voice.
        tts.setPitch(1.0f);
    }
    @Override public void onDestroy() {
        if (tts != null) { tts.stop(); tts.shutdown(); }
        super.onDestroy();
    }
}
