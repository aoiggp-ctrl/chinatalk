package com.example.chinatalk;

import android.app.Activity;
import android.os.Bundle;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.JavascriptInterface;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class MainActivity extends Activity {
    private static final String SAMSUNG_TTS_ENGINE = "com.samsung.SMT";
    private TextToSpeech tts;
    private WebView web;
    private boolean ttsReady = false;
    private String activeEnginePackage = SAMSUNG_TTS_ENGINE;
    private final List<Voice> chineseVoices = new ArrayList<>();

    @Override public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                int result = tts.setLanguage(Locale.SIMPLIFIED_CHINESE);
                ttsReady = result != TextToSpeech.LANG_MISSING_DATA
                        && result != TextToSpeech.LANG_NOT_SUPPORTED;
                refreshVoiceList();
            } else {
                ttsReady = false;
            }
        }, SAMSUNG_TTS_ENGINE);

        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.setWebViewClient(new WebViewClient());
        web.addJavascriptInterface(new Object() {
            @JavascriptInterface public String getChineseVoices() {
                return getChineseVoicesJson();
            }

            @JavascriptInterface public void testChineseVoice(int index) {
                runOnUiThread(() -> {
                    if (!ttsReady || tts == null) {
                        Toast.makeText(MainActivity.this, "음성 엔진을 초기화하는 중입니다.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    refreshVoiceList();
                    if (index < 0 || index >= chineseVoices.size()) return;
                    Voice voice = chineseVoices.get(index);
                    int result = tts.setVoice(voice);
                    if (result == TextToSpeech.SUCCESS) {
                        tts.setPitch(1.0f);
                        tts.speak("你好，我是中国人。", TextToSpeech.QUEUE_FLUSH, null,
                                "china-talk-voice-preview");
                    } else {
                        Toast.makeText(MainActivity.this, "이 음성을 선택하지 못했습니다.", Toast.LENGTH_LONG).show();
                    }
                });
            }

            @JavascriptInterface public void speak(String text, String voiceName) {
                runOnUiThread(() -> {
                    if (!ttsReady || tts == null) {
                        Toast.makeText(MainActivity.this, "중국어 음성 엔진을 사용할 수 없습니다.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (voiceName != null && !voiceName.isEmpty()) {
                        Voice requested = findChineseVoice(voiceName);
                        if (requested == null || tts.setVoice(requested) != TextToSpeech.SUCCESS) {
                            Toast.makeText(MainActivity.this, "저장된 음성을 찾지 못했습니다. 설정에서 음성을 다시 지정해 주세요.",
                                    Toast.LENGTH_LONG).show();
                            return;
                        }
                    }
                    tts.setPitch(1.0f);
                    tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "china-talk-utterance");
                });
            }
        }, "AndroidBridge");
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");
    }

    private void refreshVoiceList() {
        chineseVoices.clear();
        if (tts == null || !ttsReady) return;
        Set<Voice> voices = tts.getVoices();
        if (voices == null) return;
        for (Voice voice : voices) {
            Locale locale = voice.getLocale();
            if (locale != null && "zh".equalsIgnoreCase(locale.getLanguage())) {
                chineseVoices.add(voice);
            }
        }
        Collections.sort(chineseVoices, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
    }

    private Voice findChineseVoice(String name) {
        refreshVoiceList();
        for (Voice voice : chineseVoices) {
            if (voice.getName().equals(name)) return voice;
        }
        return null;
    }

    private String getChineseVoicesJson() {
        JSONObject result = new JSONObject();
        JSONArray list = new JSONArray();
        try {
            result.put("ready", ttsReady);
            result.put("engine", activeEnginePackage);
            if (ttsReady && tts != null) {
                refreshVoiceList();
                Voice active = tts.getVoice();
                result.put("activeVoice", active == null ? "" : active.getName());
                result.put("activeLocale", active == null || active.getLocale() == null ? "" : active.getLocale().toString());
                for (Voice voice : chineseVoices) {
                    JSONObject item = new JSONObject();
                    item.put("name", voice.getName());
                    item.put("locale", voice.getLocale().toString());
                    item.put("quality", voice.getQuality());
                    item.put("latency", voice.getLatency());
                    item.put("networkRequired", voice.isNetworkConnectionRequired());
                    Set<String> features = voice.getFeatures();
                    item.put("features", features == null ? new JSONArray() : new JSONArray(features));
                    list.put(item);
                }
            } else {
                result.put("activeVoice", "");
                result.put("message", "TTS 초기화가 완료되지 않았습니다.");
            }
            result.put("voices", list);
        } catch (Exception e) {
            try { result.put("error", e.toString()); } catch (Exception ignored) { }
        }
        return result.toString();
    }

    @Override public void onDestroy() {
        if (tts != null) { tts.stop(); tts.shutdown(); }
        if (web != null) web.destroy();
        super.onDestroy();
    }
}
