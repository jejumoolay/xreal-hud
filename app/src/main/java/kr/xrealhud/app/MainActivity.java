package kr.xrealhud.app;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.webkit.WebViewAssetLoader;

import org.json.JSONObject;

import java.util.ArrayList;

/**
 * HUD 화면(assets/index.html)을 전체 화면 WebView로 띄우고,
 * 음성 인식처럼 웹에서 할 수 없는 일을 "Native" 자바스크립트 브리지로 제공해요.
 */
public class MainActivity extends Activity {
    private static final int REQ_MIC = 7;
    private static final String HOME = "https://appassets.androidplatform.net/assets/index.html";

    private WebView web;
    private SpeechRecognizer recognizer;
    private final Handler main = new Handler(Looper.getMainLooper());

    private boolean wantListening = false;   // 사용자가 마이크를 켜 둔 상태
    private boolean continuous = false;      // 번역·프롬프터: 끊겨도 다시 듣기
    private String lang = "ko-KR";
    private String pendingLang = null;
    private boolean pendingContinuous = false;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        web = new WebView(this);
        web.setBackgroundColor(0xFF000000);
        setContentView(web);
        hideSystemBars();

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);

        final WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
                .build();
        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                return loader.shouldInterceptRequest(r.getUrl());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if ("appassets.androidplatform.net".equals(u.getHost())) return false;
                openExternal(u.toString());
                return true;
            }
        });
        web.addJavascriptInterface(new Bridge(), "Native");
        web.loadUrl(HOME);
    }

    private void hideSystemBars() {
        WindowInsetsController c = getWindow().getInsetsController();
        if (c != null) {
            c.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
            c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideSystemBars();
    }

    private void openExternal(String url) {
        if (url == null || !(url.startsWith("https://") || url.startsWith("http://"))) return;
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception ignored) { }
    }

    /* ---------------- 자바스크립트로 이벤트 보내기 ---------------- */

    private void emit(String kind, String text) {
        try {
            JSONObject o = new JSONObject();
            o.put("kind", kind);
            o.put("text", text == null ? "" : text);
            final String js = "window.hudNative&&window.hudNative(" + o.toString() + ")";
            main.post(() -> web.evaluateJavascript(js, null));
        } catch (Exception ignored) { }
    }

    /* ---------------- 음성 인식 ---------------- */

    private void startListening(String language, boolean cont) {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            pendingLang = language;
            pendingContinuous = cont;
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
            return;
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            emit("error", "이 폰에서는 음성 인식을 쓸 수 없어요. Google 앱이 설치·활성화돼 있는지 확인해 주세요.");
            emit("state", "idle");
            return;
        }
        lang = language == null || language.isEmpty() ? "ko-KR" : language;
        continuous = cont;
        wantListening = true;
        if (recognizer == null) {
            recognizer = SpeechRecognizer.createSpeechRecognizer(this);
            recognizer.setRecognitionListener(listener);
        }
        listenOnce();
        emit("state", "listening");
    }

    private void listenOnce() {
        if (recognizer == null || !wantListening) return;
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang);
        i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
        i.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, continuous ? 1500L : 1200L);
        try {
            recognizer.cancel();
            recognizer.startListening(i);
        } catch (Exception e) {
            emit("error", "음성 인식을 시작하지 못했어요.");
        }
    }

    private void stopListening() {
        wantListening = false;
        if (recognizer != null) {
            try { recognizer.stopListening(); } catch (Exception ignored) { }
        }
        emit("state", "idle");
    }

    private void restartSoon() {
        main.postDelayed(() -> { if (wantListening && continuous) listenOnce(); }, 250);
    }

    private final RecognitionListener listener = new RecognitionListener() {
        @Override public void onReadyForSpeech(Bundle b) { }
        @Override public void onBeginningOfSpeech() { }
        @Override public void onRmsChanged(float v) { }
        @Override public void onBufferReceived(byte[] b) { }
        @Override public void onEndOfSpeech() { }
        @Override public void onEvent(int t, Bundle b) { }

        @Override
        public void onPartialResults(Bundle b) {
            String t = first(b);
            if (t != null && !t.isEmpty()) emit("partial", t);
        }

        @Override
        public void onResults(Bundle b) {
            String t = first(b);
            if (t != null && !t.isEmpty()) emit("final", t);
            if (continuous && wantListening) restartSoon();
            else { wantListening = false; emit("state", "idle"); }
        }

        @Override
        public void onError(int err) {
            boolean fatal = err == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS
                    || err == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED
                    || err == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE;
            if (continuous && wantListening && !fatal) { restartSoon(); return; }
            if (fatal) emit("error", "이 언어의 음성 인식을 쓸 수 없어요.");
            wantListening = false;
            emit("state", "idle");
        }
    };

    private static String first(Bundle b) {
        if (b == null) return null;
        ArrayList<String> r = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        return r == null || r.isEmpty() ? null : r.get(0);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        if (code != REQ_MIC) return;
        if (res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED) {
            startListening(pendingLang, pendingContinuous);
        } else {
            emit("error", "마이크 권한이 없어서 음성 입력을 쓸 수 없어요. 설정에서 허용해 주세요.");
            emit("state", "idle");
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (wantListening) stopListening();
    }

    @Override
    protected void onDestroy() {
        if (recognizer != null) recognizer.destroy();
        web.destroy();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        web.evaluateJavascript("window.hudBack&&window.hudBack()", v -> {
            if (!"true".equals(v)) MainActivity.super.onBackPressed();
        });
    }

    /* ---------------- 브리지 ---------------- */

    private class Bridge {
        @JavascriptInterface
        public void startListening(String language, boolean cont) {
            main.post(() -> MainActivity.this.startListening(language, cont));
        }

        @JavascriptInterface
        public void stopListening() {
            main.post(MainActivity.this::stopListening);
        }

        @JavascriptInterface
        public String version() {
            try {
                return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            } catch (Exception e) {
                return "0";
            }
        }

        @JavascriptInterface
        public void openUrl(String url) {
            main.post(() -> openExternal(url));
        }
    }
}
