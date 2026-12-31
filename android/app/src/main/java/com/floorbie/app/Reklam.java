package com.floorbie.app;

import android.app.Activity;

import com.google.android.gms.ads.AdError;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.FullScreenContentCallback;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.rewarded.RewardedAd;
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback;
import com.google.android.ump.ConsentInformation;
import com.google.android.ump.ConsentRequestParameters;
import com.google.android.ump.UserMessagingPlatform;

/** Ödüllü reklam: sonuna kadar izleyene bir çıktı hakkı verir. */
class Reklam {
    private static final long OMUR = 55 * 60 * 1000L; // Yüklenen reklam bir saat sonra geçersiz olur

    private final Activity a;
    private final Hak hak;
    private final Satis.Olay haber;
    private final ConsentInformation izin;
    private RewardedAd reklam;
    private long yuklendi;
    private boolean basladi, izinSoruluyor, yukleniyor, bekleyen;

    Reklam(Activity a, Hak hak, Satis.Olay haber) {
        this.a = a;
        this.hak = hak;
        this.haber = haber;
        izin = UserMessagingPlatform.getConsentInformation(a);
    }

    /** Gerekiyorsa reklam iznini sorar, sonra reklamı önceden yükler. */
    void basla() {
        if (basladi) {
            yukle();
            return;
        }
        if (izinSoruluyor) return;
        izinSoruluyor = true;
        izin.requestConsentInfoUpdate(a, new ConsentRequestParameters.Builder().build(),
                () -> UserMessagingPlatform.loadAndShowConsentFormIfRequired(a, h -> hazir()),
                h -> hazir());
    }

    private void hazir() {
        izinSoruluyor = false;
        if (!izin.canRequestAds()) {
            olmadi();
            return;
        }
        if (!basladi) {
            basladi = true;
            new Thread(() -> MobileAds.initialize(a.getApplicationContext(), s -> { })).start();
        }
        yukle();
    }

    private void olmadi() {
        if (bekleyen) {
            bekleyen = false;
            haber.ver("noad");
        }
    }

    private boolean varMi() {
        return reklam != null && System.currentTimeMillis() - yuklendi < OMUR;
    }

    private void yukle() {
        if (yukleniyor || varMi() || a.isDestroyed()) return;
        yukleniyor = true;
        RewardedAd.load(a, BuildConfig.ODUL, new AdRequest.Builder().build(), new RewardedAdLoadCallback() {
            @Override
            public void onAdLoaded(RewardedAd r) {
                yukleniyor = false;
                reklam = r;
                yuklendi = System.currentTimeMillis();
                if (bekleyen) goster();
            }

            @Override
            public void onAdFailedToLoad(LoadAdError e) {
                yukleniyor = false;
                reklam = null;
                olmadi();
            }
        });
    }

    void goster() {
        if (!varMi()) {
            bekleyen = true;
            basla();
            return;
        }
        bekleyen = false;
        RewardedAd r = reklam;
        reklam = null;
        boolean[] kazandi = {false};
        r.setFullScreenContentCallback(new FullScreenContentCallback() {
            @Override
            public void onAdDismissedFullScreenContent() {
                haber.ver(kazandi[0] ? "credit" : "noreward");
                yukle();
            }

            @Override
            public void onAdFailedToShowFullScreenContent(AdError e) {
                haber.ver("noad");
                yukle();
            }
        });
        r.show(a, o -> {
            if (!kazandi[0]) {
                kazandi[0] = true;
                hak.ekle();
            }
        });
    }

    boolean tercihGerekli() {
        return izin.getPrivacyOptionsRequirementStatus() == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED;
    }

    void tercihler() {
        UserMessagingPlatform.showPrivacyOptionsForm(a, h -> { });
    }
}
