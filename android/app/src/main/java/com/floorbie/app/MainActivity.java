package com.floorbie.app;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import androidx.activity.ComponentActivity;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.webkit.WebViewAssetLoader;

import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

/** Floorbie'nin sayfasını açar; dosya kaydetme, paylaşma ve çıktı hakkını telefona bağlar. */
public class MainActivity extends ComponentActivity {
    private static final String ANA = "https://appassets.androidplatform.net/assets/www/index.html";

    private WebView web;
    private Hak hak;
    private Satis satis;
    private Reklam reklam;
    private ValueCallback<Uri[]> secici;
    private ActivityResultLauncher<String[]> dosyaAc;
    private ActivityResultLauncher<Intent> dosyaYaz;
    private File yazilacak;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        boolean acik = getResources().getBoolean(R.bool.acik);
        WindowInsetsControllerCompat c = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        c.setAppearanceLightStatusBars(acik);
        c.setAppearanceLightNavigationBars(acik);

        dosyaAc = registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
            if (secici != null) secici.onReceiveValue(uri == null ? null : new Uri[]{uri});
            secici = null;
        });
        dosyaYaz = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), r -> {
            Uri uri = r.getResultCode() == Activity.RESULT_OK && r.getData() != null ? r.getData().getData() : null;
            if (uri == null || yazilacak == null) return;
            try (OutputStream o = getContentResolver().openOutputStream(uri)) {
                aktar(yazilacak, o);
            } catch (Exception e) {
                // Dosya yazılamadı
            }
        });

        FrameLayout kok = new FrameLayout(this);
        kok.setBackgroundColor(getColor2(R.color.zemin));
        web = new WebView(this);
        web.setBackgroundColor(Color.TRANSPARENT);
        kok.addView(web, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(kok);
        ViewCompat.setOnApplyWindowInsetsListener(kok, (v, in) -> {
            Insets i = in.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            v.setPadding(i.left, i.top, i.right, i.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setAllowContentAccess(false);
        web.getSettings().setTextZoom(100);
        WebViewAssetLoader yukleyici = new WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this)).build();
        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                return yukleyici.shouldInterceptRequest(r.getUrl());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if (u.toString().startsWith(ANA)) return false;
                if ("https".equals(u.getScheme())) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, u));
                    } catch (Exception e) {
                        // Tarayıcı yok
                    }
                }
                return true;
            }

            @Override
            public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) {
                recreate();
                return true;
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (secici != null) secici.onReceiveValue(null);
                secici = cb;
                try {
                    dosyaAc.launch(new String[]{"*/*"});
                } catch (Exception e) {
                    secici = null;
                    cb.onReceiveValue(null);
                }
                return true;
            }
        });
        hak = new Hak(this);
        satis = new Satis(this, hak, this::bildir);
        reklam = new Reklam(this, hak, this::bildir);
        web.addJavascriptInterface(new Kopru(), "FloorbieNative");
        web.loadUrl(ANA);

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                web.evaluateJavascript("!!(window.fbBack&&fbBack())", v -> {
                    if (!"true".equals(v)) moveTaskToBack(true);
                });
            }
        });
        satis.baglan();
        if (!hak.sinirsiz()) reklam.basla();
    }

    @SuppressWarnings("deprecation")
    private int getColor2(int id) {
        return getResources().getColor(id, getTheme());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (satis != null) satis.yokla();
    }

    @Override
    protected void onDestroy() {
        if (satis != null) satis.kapat();
        if (web != null) {
            ((ViewGroup) web.getParent()).removeView(web);
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }

    /** Sayfaya haber verir: credit, unlimited, products, ready, noad, noreward, error, pending, cancel. */
    private void bildir(String olay) {
        runOnUiThread(() -> {
            if (web != null) web.evaluateJavascript("window.fbNative&&fbNative('" + olay + "')", null);
        });
    }

    private static void aktar(File f, OutputStream o) throws Exception {
        try (InputStream i = new FileInputStream(f)) {
            byte[] b = new byte[65536];
            int n;
            while ((n = i.read(b)) > 0) o.write(b, 0, n);
        }
    }

    private class Kopru {
        private File dosya;
        private FileOutputStream yazar;
        private String tur;

        @JavascriptInterface
        public String state() {
            JSONObject o = new JSONObject();
            try {
                o.put("unlimited", hak.sinirsiz());
                o.put("credits", hak.adet());
                o.put("one", satis.fiyat(Satis.TEK));
                o.put("all", satis.fiyat(Satis.SINIRSIZ));
                o.put("adPrivacy", reklam.tercihGerekli());
            } catch (Exception e) {
                // Boş durum döner
            }
            return o.toString();
        }

        @JavascriptInterface
        public void prepare() {
            runOnUiThread(() -> {
                reklam.basla();
                satis.yokla();
            });
        }

        @JavascriptInterface
        public void ad() {
            runOnUiThread(() -> reklam.goster());
        }

        @JavascriptInterface
        public void buy(String hangisi) {
            runOnUiThread(() -> satis.al("all".equals(hangisi) ? Satis.SINIRSIZ : Satis.TEK));
        }

        @JavascriptInterface
        public void adPrivacy() {
            runOnUiThread(() -> reklam.tercihler());
        }

        @JavascriptInterface
        public void spend() {
            hak.harca();
        }

        @JavascriptInterface
        public void fileBegin(String ad, String mime) {
            try {
                if (yazar != null) yazar.close();
                File k = new File(getCacheDir(), "cikti");
                k.mkdirs();
                File[] eski = k.listFiles();
                // Paylaşılan dosyayı diğer uygulama hâlâ okuyor olabilir, bu yüzden yalnızca eskiler silinir.
                if (eski != null) for (File f : eski) if (System.currentTimeMillis() - f.lastModified() > 86400000L) f.delete();
                dosya = new File(k, ad.replaceAll("[\\\\/:*?\"<>|]", "_"));
                tur = mime;
                yazar = new FileOutputStream(dosya);
            } catch (Exception e) {
                yazar = null;
            }
        }

        @JavascriptInterface
        public void fileChunk(String b64) {
            try {
                if (yazar != null) yazar.write(Base64.decode(b64, Base64.DEFAULT));
            } catch (Exception e) {
                yazar = null;
            }
        }

        /** "saved": İndirilenler'e yazıldı. "open": sistem penceresi açıldı. "error": olmadı. */
        @JavascriptInterface
        public String fileEnd(String kip, String baslik, String yazi) {
            if (yazar == null) return "error";
            try {
                yazar.close();
                yazar = null;
                if ("share".equals(kip)) {
                    Uri u = FileProvider.getUriForFile(MainActivity.this, getPackageName() + ".dosya", dosya);
                    Intent i = new Intent(Intent.ACTION_SEND).setType(tur).putExtra(Intent.EXTRA_STREAM, u)
                            .putExtra(Intent.EXTRA_SUBJECT, baslik).putExtra(Intent.EXTRA_TEXT, yazi)
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    i.setClipData(android.content.ClipData.newRawUri(baslik, u));
                    startActivity(Intent.createChooser(i, null));
                    return "open";
                }
                if (Build.VERSION.SDK_INT >= 29) {
                    ContentResolver r = getContentResolver();
                    ContentValues v = new ContentValues();
                    v.put(MediaStore.MediaColumns.DISPLAY_NAME, dosya.getName());
                    v.put(MediaStore.MediaColumns.MIME_TYPE, tur);
                    v.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Floorbie");
                    v.put(MediaStore.MediaColumns.IS_PENDING, 1);
                    Uri u = r.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
                    if (u == null) return "error";
                    try (OutputStream o = r.openOutputStream(u)) {
                        aktar(dosya, o);
                    } catch (Exception e) {
                        r.delete(u, null, null);
                        return "error";
                    }
                    v.clear();
                    v.put(MediaStore.MediaColumns.IS_PENDING, 0);
                    r.update(u, v, null, null);
                    return "saved";
                }
                yazilacak = dosya;
                Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                        .setType(tur).putExtra(Intent.EXTRA_TITLE, dosya.getName());
                runOnUiThread(() -> dosyaYaz.launch(i));
                return "open";
            } catch (Exception e) {
                return "error";
            }
        }
    }
}
