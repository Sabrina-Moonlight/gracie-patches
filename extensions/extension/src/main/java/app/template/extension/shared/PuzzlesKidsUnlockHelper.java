package app.template.extension.shared;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.json.JSONArray;
import org.json.JSONObject;

@SuppressWarnings("unused")
public final class PuzzlesKidsUnlockHelper {

    private static final String TAG = "PuzzlesKidsUnlock";
    private static final String PKG = "com.gamesforkids.animals.puzzles.jigsaw";
    private static final String PURCHASE_CLASS = "com.android.billingclient.api.Purchase";

    private static final String[] PRODUCT_IDS = new String[] {
        "full_version",
        "full_version_playpass",
        "fullversion",
        "FullVersion",
        "remove_ads",
        "removeads",
        "RemoveAds",
        "no_ads",
        "NoAds",
        "adfree",
        "ad_free",
        "premium",
        "unlock_all",
        "unlockall",
        "kProductIDNonConsumableFullVersion",
        "kProductIDNonConsumableRemoveAds",
        "kProductIDNonConsumableUpgradeVersion",
        "kProductIDNonConsumablePlaypass",
        "com.gamesforkids.animals.puzzles.jigsaw.full",
        "com.gamesforkids.animals.puzzles.jigsaw.premium",
        "com.gamesforkids.animals.puzzles.jigsaw.removeads",
    };

    private static final String[] BOOL_KEYS = new String[] {
        "isFullVersion", "isAdFree", "is_full_version", "is_ad_free",
        "FullVersion", "AdFree", "RemoveAds", "remove_ads", "no_ads", "NoAds",
        "premium", "isPremium", "unlocked", "isUnlocked", "hasFullVersion",
        "hasRemoveAds", "full_version",
        "full_version_playpass", "GotFullVersion", "got_full_version",
        "IsPurchased", "isPurchased", "allUnlocked", "AllUnlocked",
        "coloringUnlocked", "isColoringUnlocked", "UnlockAllColoring",
        "UnlockAllLevels", "unlock_all_levels", "ShopOpened",
    };

    private PuzzlesKidsUnlockHelper() {}

    public static void activate(Context ctx) {
        if (ctx == null) return;
        Context app = ctx.getApplicationContext();
        for (String name : new String[] {
            PKG + ".v2.playerprefs", PKG, "GameData", "Unity", "unity", "IAP", "iap",
            PKG + ".v2.playerprefs.xml"
        }) {
            try {
                SharedPreferences.Editor ed =
                        app.getSharedPreferences(name.replace(".xml", ""), Context.MODE_PRIVATE).edit();
                for (String key : BOOL_KEYS) {
                    ed.putInt(key, 1);
                    ed.putBoolean(key, true);
                }
                ed.apply();
            } catch (Throwable ignored) {}
        }
        try {
            File dir = new File(app.getApplicationInfo().dataDir, "shared_prefs");
            if (!dir.exists()) dir.mkdirs();
            writePrefsXml(new File(dir, PKG + ".v2.playerprefs.xml"));
            writePrefsXml(new File(dir, PKG + ".xml"));
        } catch (Throwable ignored) {}
        Log.i(TAG, "activate ok");
    }

    private static void writePrefsXml(File f) throws Exception {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n");
        for (String key : BOOL_KEYS) {
            sb.append("    <int name=\"").append(key).append("\" value=\"1\" />\n");
        }
        sb.append("</map>\n");
        try (FileOutputStream out = new FileOutputStream(f)) {
            out.write(sb.toString().getBytes(StandardCharsets.UTF_8));
        }
    }

    public static List<Object> withSyntheticPurchases(List<Object> purchases) {
        try {
            List<Object> result = new ArrayList<>();
            if (purchases != null) result.addAll(purchases);
            long purchaseTime = System.currentTimeMillis() - 86_400_000L;
            for (String productId : PRODUCT_IDS) {
                Object purchase = Class.forName(PURCHASE_CLASS)
                        .getConstructor(String.class, String.class)
                        .newInstance(purchaseJson(productId, purchaseTime), "");
                result.add(purchase);
            }
            return result;
        } catch (Throwable t) {
            Log.w(TAG, "synthetic failed", t);
            return purchases;
        }
    }

    private static String purchaseJson(String productId, long purchaseTime) throws Exception {
        return new JSONObject()
                .put("orderId", "GPA.3370-" + Math.abs(productId.hashCode()))
                .put("packageName", PKG)
                .put("productId", productId)
                .put("productIds", new JSONArray().put(productId))
                .put("purchaseTime", purchaseTime)
                .put("purchaseState", 0)
                .put("purchaseToken", UUID.randomUUID().toString())
                .put("quantity", 1)
                .put("acknowledged", true)
                .toString();
    }
}
