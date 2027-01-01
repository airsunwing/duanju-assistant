package cn.duanju.assistant;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.SystemClock;
import android.provider.Settings;

import java.util.Calendar;
import java.util.LinkedHashSet;
import java.util.Set;

/** Shared by the activity, tile and accessibility service in the same process. */
final class Assistant {
    static final String TARGET = "com.phoenix.read";
    static final String ENABLED = "enabled";
    static final String FLOATING = "floating";
    static final String DEADLINE = "deadline";
    static final String TARGETS = "targets";

    // Short-video apps the assistant can watch. Detection stays strict everywhere;
    // only the red app also gets the self-drawn pill shape fallback.
    static final String[][] PRESETS = {
            {"红果短剧", "com.phoenix.read"},
            {"抖音", "com.ss.android.ugc.aweme"},
            {"抖音极速版", "com.ss.android.ugc.aweme.lite"},
            {"快手", "com.smile.gifmaker"},
            {"快手极速版", "com.kuaishou.nebula"},
            {"哔哩哔哩", "tv.danmaku.bili"},
            {"小红书", "com.xingin.xhs"},
    };
    static final String MODE = "mode";
    private static final String BOOT = "boot";
    private static final String DAY = "day";
    private static final String COUNT = "count";

    final SharedPreferences prefs;
    private final int boot;

    Assistant(Context context) {
        prefs = context.getSharedPreferences("assistant", Context.MODE_PRIVATE);
        boot = Settings.Global.getInt(context.getContentResolver(), Settings.Global.BOOT_COUNT, -1);
    }

    boolean enabled() { return prefs.getBoolean(ENABLED, false); }
    boolean floating() { return prefs.getBoolean(FLOATING, false); }
    long end() { return prefs.getLong(DEADLINE, 0); }
    boolean sameBoot() { return boot == prefs.getInt(BOOT, -1); }

    void enable(boolean value) {
        SharedPreferences.Editor editor = prefs.edit().putBoolean(ENABLED, value);
        if (!value) editor.remove(DEADLINE);
        editor.apply();
    }

    SleepTimer.Mode mode() {
        return SleepTimer.Mode.available(prefs.getString(MODE, ""), Build.VERSION.SDK_INT);
    }

    long remaining() {
        return sameBoot() ? Math.max(0, end() - SystemClock.elapsedRealtime()) : 0;
    }

    void startTimer(int minutes) {
        prefs.edit().putInt(BOOT, boot)
                .putLong(DEADLINE, SleepTimer.deadline(SystemClock.elapsedRealtime(), minutes)).apply();
    }

    void extendTimer() {
        if (remaining() > 0) prefs.edit().putLong(DEADLINE,
                SleepTimer.extend(SystemClock.elapsedRealtime(), end())).apply();
    }

    void cancelTimer() { prefs.edit().remove(DEADLINE).apply(); }

    private String watchRawCache;
    private Set<String> watchCache;

    /** Packages to observe. Unset keeps the historical red-app-only behaviour. */
    Set<String> watches() {
        String raw = prefs.getString(TARGETS, null);
        if (raw == null ? watchRawCache == null : raw.equals(watchRawCache)) {
            if (watchCache != null) return watchCache;
        }
        Set<String> set = new LinkedHashSet<>();
        if (raw == null) set.add(TARGET);
        else for (String pkg : raw.split("\\|")) if (!pkg.isEmpty()) set.add(pkg);
        watchRawCache = raw;
        watchCache = set;
        return set;
    }

    boolean watches(String pkg) { return pkg != null && watches().contains(pkg); }

    void watch(String pkg, boolean on) {
        Set<String> next = new LinkedHashSet<>(watches());
        if (on) next.add(pkg); else next.remove(pkg);
        prefs.edit().putString(TARGETS, String.join("|", next)).apply();
    }

    static String presetName(String pkg) {
        for (String[] preset : PRESETS) if (preset[1].equals(pkg)) return preset[0];
        return pkg;
    }

    static int day(Calendar date) {
        return date.get(Calendar.YEAR) * 1000 + date.get(Calendar.DAY_OF_YEAR);
    }

    int today() {
        return count(day(Calendar.getInstance()));
    }

    private int count(int day) {
        return day == prefs.getInt(DAY, 0) ? prefs.getInt(COUNT, 0) : 0;
    }

    void completed() {
        int day = day(Calendar.getInstance());
        prefs.edit().putInt(DAY, day).putInt(COUNT, count(day) + 1).apply();
        record("上滑手势已完成");
    }

    void record(String status) {
        long now = System.currentTimeMillis();
        if (status.equals(prefs.getString("last", "")) &&
                now - prefs.getLong("time", 0) < 15000) return;
        prefs.edit().putString("last", status).putLong("time", now).apply();
    }
}
