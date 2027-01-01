package cn.duanju.assistant;

import java.util.regex.Pattern;

/** Match the player's resume hint across short-video apps, never ad copy or a general "swipe" label. */
enum Prompt {
    NONE, READY, COUNTDOWN;

    static final String SEARCH_TEXT = "上滑";
    private static final Pattern SPACES = Pattern.compile("[\\s\\p{Z}\\u200b]+");
    private static final Pattern WAIT = Pattern.compile(
            "[0-9０-９]*(?:秒|[sS])后可继续上滑(?:观看|播放|看)(?:短剧|剧集)?");
    // Some countdown labels drop "可"; any digit-prefixed N-second countdown mentioning
    // 上滑 is still a wait, never a ready hint.
    private static final Pattern WAIT_LOOSE = Pattern.compile(
            "[0-9０-９]+(?:秒|[sS])后.*上滑.*");
    private static final String[] AD_WORDS = {
            "详情", "商品", "评论", "购物车", "直播", "红包", "奖励", "金币", "广告", "免流", "下载"};
    private static final String[] RESUME_WORDS = {
            "继续观看", "继续播放", "继续看", "接着看", "再看", "下一集", "下一个", "观看下", "看全片"};

    static Prompt classify(CharSequence label, int x, int y, int width, int height) {
        if (label == null || label.length() > 64 || x < 0 || x >= width || y < 0 || y >= height) {
            return NONE;
        }
        if (width > height) {
            if (x < width * 0.50 || y > height * 0.25) return NONE;
        } else if (y < height * 0.80) return NONE;
        String text = SPACES.matcher(label).replaceAll("");
        if (WAIT.matcher(text).matches()) return COUNTDOWN;
        if (WAIT_LOOSE.matcher(text).matches()) return COUNTDOWN;
        // Other players phrase the same hint differently; ad CTAs also say "swipe up"
        // but lead to a product page, so keep only resume phrasing.
        if (text.contains("上滑") || text.contains("向上滑")) {
            for (String ad : AD_WORDS) if (text.contains(ad)) return NONE;
            for (String resume : RESUME_WORDS) if (text.contains(resume)) return READY;
        }
        switch (text) {
            case "上滑继续观看短剧":
            case "上滑继续播放短剧":
            case "上滑继续看短剧":
            case "上滑继续观看剧集":
                return READY;
            default:
                return NONE;
        }
    }

    Prompt merge(Prompt other) {
        if (this == COUNTDOWN || other == COUNTDOWN) return COUNTDOWN;
        if (this == READY || other == READY) return READY;
        return NONE;
    }
}
