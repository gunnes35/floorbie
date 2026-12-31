package com.floorbie.app;

import android.app.Activity;

import com.android.billingclient.api.AcknowledgePurchaseParams;
import com.android.billingclient.api.BillingClient;
import com.android.billingclient.api.BillingClientStateListener;
import com.android.billingclient.api.BillingFlowParams;
import com.android.billingclient.api.BillingResult;
import com.android.billingclient.api.ConsumeParams;
import com.android.billingclient.api.PendingPurchasesParams;
import com.android.billingclient.api.ProductDetails;
import com.android.billingclient.api.Purchase;
import com.android.billingclient.api.QueryProductDetailsParams;
import com.android.billingclient.api.QueryPurchasesParams;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Google Play satın almaları. Play Console'da hangi ürün açıksa uygulamada o görünür:
 * cikti_1 (tek çıktı, tekrar alınabilir) ve sinirsiz (bir kez alınır).
 */
class Satis {
    static final String TEK = "cikti_1";
    static final String SINIRSIZ = "sinirsiz";

    private final Activity a;
    private final Hak hak;
    private final Olay haber;
    private final BillingClient play;
    private final Map<String, ProductDetails> urunler = new ConcurrentHashMap<>();
    private boolean baglaniyor;

    interface Olay {
        void ver(String olay);
    }

    Satis(Activity a, Hak hak, Olay haber) {
        this.a = a;
        this.hak = hak;
        this.haber = haber;
        play = BillingClient.newBuilder(a)
                .setListener((r, alinanlar) -> {
                    int k = r.getResponseCode();
                    if (k == BillingClient.BillingResponseCode.OK && alinanlar != null) {
                        for (Purchase p : alinanlar) isle(p, true);
                    } else if (k == BillingClient.BillingResponseCode.USER_CANCELED) {
                        haber.ver("cancel");
                    } else if (k == BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED) {
                        yokla();
                        haber.ver("cancel");
                    } else {
                        haber.ver("error");
                    }
                })
                .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
                .enableAutoServiceReconnection()
                .build();
    }

    void baglan() {
        if (baglaniyor || play.isReady()) return;
        baglaniyor = true;
        play.startConnection(new BillingClientStateListener() {
            @Override
            public void onBillingSetupFinished(BillingResult r) {
                baglaniyor = false;
                if (r.getResponseCode() == BillingClient.BillingResponseCode.OK) yokla();
            }

            @Override
            public void onBillingServiceDisconnected() {
                baglaniyor = false;
            }
        });
    }

    /** Fiyatları ve daha önce alınanları Google Play'den okur. */
    void yokla() {
        if (!play.isReady()) {
            baglan();
            return;
        }
        if (urunler.size() < 2) {
            List<QueryProductDetailsParams.Product> l = Arrays.asList(urun(TEK), urun(SINIRSIZ));
            play.queryProductDetailsAsync(QueryProductDetailsParams.newBuilder().setProductList(l).build(), (r, sonuc) -> {
                if (r.getResponseCode() != BillingClient.BillingResponseCode.OK) return;
                for (ProductDetails d : sonuc.getProductDetailsList()) urunler.put(d.getProductId(), d);
                haber.ver("products");
            });
        }
        play.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build(), (r, l) -> {
            if (r.getResponseCode() != BillingClient.BillingResponseCode.OK) return;
            boolean var = false;
            for (Purchase p : l) {
                if (p.getProducts().contains(SINIRSIZ) && p.getPurchaseState() == Purchase.PurchaseState.PURCHASED) var = true;
                isle(p, false);
            }
            // İade edilen satın alma burada düşer.
            if (!var && hak.sinirsiz()) hak.sinirsiz(false);
        });
    }

    private static QueryProductDetailsParams.Product urun(String id) {
        return QueryProductDetailsParams.Product.newBuilder().setProductId(id).setProductType(BillingClient.ProductType.INAPP).build();
    }

    /** Play'deki güncel fiyat, ürün yoksa null. */
    String fiyat(String id) {
        ProductDetails d = urunler.get(id);
        ProductDetails.OneTimePurchaseOfferDetails o = d == null ? null : d.getOneTimePurchaseOfferDetails();
        return o == null ? null : o.getFormattedPrice();
    }

    void al(String id) {
        ProductDetails d = urunler.get(id);
        if (d == null) {
            haber.ver("error");
            yokla();
            return;
        }
        BillingFlowParams.ProductDetailsParams.Builder b = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(d);
        ProductDetails.OneTimePurchaseOfferDetails o = d.getOneTimePurchaseOfferDetails();
        if (o != null && o.getOfferToken() != null && !o.getOfferToken().isEmpty()) b.setOfferToken(o.getOfferToken());
        BillingResult r = play.launchBillingFlow(a, BillingFlowParams.newBuilder()
                .setProductDetailsParamsList(Collections.singletonList(b.build())).build());
        if (r.getResponseCode() != BillingClient.BillingResponseCode.OK) haber.ver("error");
    }

    private void isle(Purchase p, boolean yeni) {
        if (p.getPurchaseState() == Purchase.PurchaseState.PENDING) {
            if (yeni) haber.ver("pending");
            return;
        }
        if (p.getPurchaseState() != Purchase.PurchaseState.PURCHASED) return;
        if (p.getProducts().contains(SINIRSIZ)) {
            boolean once = hak.sinirsiz();
            hak.sinirsiz(true);
            if (!p.isAcknowledged()) {
                play.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(p.getPurchaseToken()).build(), r -> { });
            }
            if (!once) haber.ver("unlimited");
        } else if (p.getProducts().contains(TEK)) {
            // Hak önce telefona yazılır, sonra ürün harcanır: araya kesinti girse de hak kaybolmaz ya da iki kez verilmez.
            boolean verildi = hak.satisIsle(p.getPurchaseToken(), Math.max(1, p.getQuantity()));
            play.consumeAsync(ConsumeParams.newBuilder().setPurchaseToken(p.getPurchaseToken()).build(), (r, jeton) -> {
                int k = r.getResponseCode();
                if (k == BillingClient.BillingResponseCode.OK || k == BillingClient.BillingResponseCode.ITEM_NOT_OWNED) hak.jetonSil(jeton);
            });
            if (verildi) haber.ver("credit");
        }
    }

    void kapat() {
        play.endConnection();
    }
}
