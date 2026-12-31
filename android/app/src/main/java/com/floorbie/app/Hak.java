package com.floorbie.app;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

/** Telefondaki çıktı hakları: sınırsız mı, değilse kaç çıktı kaldı. */
class Hak {
    private final SharedPreferences p;

    Hak(Context c) {
        p = c.getSharedPreferences("hak", Context.MODE_PRIVATE);
    }

    synchronized boolean sinirsiz() {
        return p.getBoolean("sinirsiz", false);
    }

    synchronized void sinirsiz(boolean v) {
        p.edit().putBoolean("sinirsiz", v).commit();
    }

    synchronized int adet() {
        return p.getInt("adet", 0);
    }

    synchronized void ekle() {
        p.edit().putInt("adet", adet() + 1).commit();
    }

    synchronized void harca() {
        if (!sinirsiz() && adet() > 0) p.edit().putInt("adet", adet() - 1).commit();
    }

    /** Aynı satın almanın hakkı iki kez verilmesin. Yeni verildiyse true. */
    synchronized boolean satisIsle(String jeton, int kac) {
        Set<String> s = new HashSet<>(p.getStringSet("jetonlar", new HashSet<>()));
        if (!s.add(jeton)) return false;
        p.edit().putStringSet("jetonlar", s).putInt("adet", adet() + kac).commit();
        return true;
    }

    synchronized void jetonSil(String jeton) {
        Set<String> s = new HashSet<>(p.getStringSet("jetonlar", new HashSet<>()));
        s.remove(jeton);
        p.edit().putStringSet("jetonlar", s).commit();
    }
}
