package com.ximizuiro.bwinfohud;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Server independent parser for Bedwars team upgrade messages.
 *
 * Deliberately free of Minecraft classes so it can be unit tested headless.
 * Supports Chinese and English wording, Arabic / Roman / Chinese numerals and
 * messages that only say "upgraded" without a number (handled by the caller as +1).
 */
public final class UpgradeParser {

    public enum Type {
        PROTECTION("保护", "护甲保护", "protection", "reinforced armor", "reinforced armour"),
        SHARPNESS("锋利", "sharpness", "sharpened sword", "sharpened swords"),
        MINING("挖掘", "急迫", "挖掘加速", "haste", "maniac miner"),
        FORGE("熔炉", "冶炼", "forge");

        private final String[] keywords;

        Type(String... keywords) {
            this.keywords = keywords;
        }

        public String[] keywords() {
            return keywords;
        }
    }

    private static final Pattern COLOR_CODES = Pattern.compile("(?i)\u00a7[0-9a-fk-or]");
    private static final Pattern LEVEL = Pattern.compile(
            "(?:level|lv\\.?|tier|等级|级别)?\\s*[:：\\-]?\\s*([0-9]{1,2}|[IVX]{1,4}|[一二三四五六七八九十]{1,3})(?![A-Za-z0-9])",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern UPGRADE_VERB = Pattern.compile(
            "升级|升到|升至|提升|购买|已购买|解锁|已解锁|获得|强化|获得|"
                    + "upgrade|upgraded|purchased|unlocked|bought|activated|now have",
            Pattern.CASE_INSENSITIVE);
    private static final String ROUND_END_TERMS =
            "游戏(?:已|已经)?结束|对局(?:已|已经)?结束|本局(?:已|已经)?结束|"
                    + "游戏胜利|游戏失败|本局胜利|本局失败|对局胜利|对局失败|"
                    + "你赢了|你输了|你获胜|获得胜利|获得了胜利|取得胜利|获胜|落败|"
                    + "game over|victory|defeat|you win|you lose|you won|you lost";
    private static final Pattern ROUND_END = Pattern.compile(
            // Bare 胜利 / 失败 are deliberately absent: shop lines such as
            // "经验不足，购买失败" must never wipe the tracked tiers.
            "游戏开始|对局开始|本局开始|" + ROUND_END_TERMS,
            Pattern.CASE_INSENSITIVE);
    private static final Pattern MATCH_END = Pattern.compile(
            ROUND_END_TERMS, Pattern.CASE_INSENSITIVE);
    private static final Pattern MATCH_END_BARE = Pattern.compile(
            "^(?:胜利|失败|win|lose|won|lost)[\\s!！。.,，~\\-]*$",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern PLAYER_CHAT = Pattern.compile("^<[^>]+>\\s*");

    // Mining is special: Haste can come from potions, beacons or a pickaxe, so
    // a bare "急迫 I" / "挖掘加速 I" line is not proof of the team upgrade.
    private static final Pattern MINING_EFFICIENCY = Pattern.compile("效率|efficiency", Pattern.CASE_INSENSITIVE);
    private static final Pattern MINING_TOOL = Pattern.compile("稿子|稿|镐|pickaxe|drill", Pattern.CASE_INSENSITIVE);
    private static final Pattern MINING_FAILURE = Pattern.compile("失败|failed|failure", Pattern.CASE_INSENSITIVE);
    private static final Pattern MINING_TEAM_CONTEXT = Pattern.compile(
            "购买|已购买|升级|升到|升至|解锁|已解锁|队伍|团队|"
                    + "purchased|bought|upgrade|upgraded|unlocked|your team|team upgrade|now have",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern MINING_BUFF_GRANT = Pattern.compile(
            "获得|效果|buff|药水|状态|granted|effect|received", Pattern.CASE_INSENSITIVE);
    // Team traps share the "挖掘" prefix with the Haste upgrade. Buying the
    // Mining Fatigue trap ("挖掘疲劳陷阱") must never raise the mining tier.
    private static final Pattern MINING_FATIGUE_TRAP = Pattern.compile(
            "挖掘疲劳|疲劳陷阱|mining fatigue", Pattern.CASE_INSENSITIVE);

    private static final int MAX_GAP = 14;

    private UpgradeParser() {
    }

    public static String stripColor(String text) {
        return text == null ? "" : COLOR_CODES.matcher(text).replaceAll("");
    }

    public static boolean isPlayerChat(String plain) {
        return plain != null && PLAYER_CHAT.matcher(plain.trim()).find();
    }

    public static boolean isRoundEnd(String plain) {
        return plain != null && ROUND_END.matcher(stripColor(plain)).find();
    }

    /** End-only check used for the match-end damage summary (never matches start messages). */
    public static boolean isMatchEnd(String plain) {
        if (plain == null) {
            return false;
        }
        String clean = stripColor(plain).trim();
        if (clean.isEmpty() || isPlayerChat(clean)) {
            return false;
        }
        return MATCH_END.matcher(clean).find() || MATCH_END_BARE.matcher(clean).matches();
    }

    public static boolean isUpgradeMessage(String plain) {
        return plain != null && UPGRADE_VERB.matcher(stripColor(plain)).find();
    }

    public static boolean containsKeyword(String plain, Type type) {
        if (plain == null) {
            return false;
        }
        String lower = stripColor(plain).toLowerCase(Locale.ROOT);
        for (String keyword : type.keywords()) {
            if (lower.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    /**
     * True only for text that can prove the team mining upgrade.
     *
     * The pickaxe on 洛花星雨 starts with Efficiency I, and servers also grant
     * Haste through potions / effects. Therefore a line mentioning 效率 /
     * Efficiency, a buff grant, or a failed purchase is never a mining tier.
     * Explicit shop aliases (疯狂矿工 / 癫狂矿工) still count.
     */
    public static boolean isMiningUpgradeText(String plain) {
        if (plain == null) {
            return false;
        }
        String text = stripColor(plain);
        if (MINING_FAILURE.matcher(text).find()) {
            return false;
        }
        if (MINING_FATIGUE_TRAP.matcher(text).find()) {
            return false;
        }
        if (parseAliasLevel(text, Type.MINING) > 0) {
            return true;
        }
        if (MINING_EFFICIENCY.matcher(text).find() || MINING_TOOL.matcher(text).find()) {
            return false;
        }
        if (MINING_BUFF_GRANT.matcher(text).find()) {
            return false;
        }
        return MINING_TEAM_CONTEXT.matcher(text).find();
    }

    /**
     * @return the explicit level found after the type keyword, or -1 when there is none.
     */
    public static int parseLevel(String plain, Type type) {
        if (plain == null) {
            return -1;
        }
        String text = normalizeNumerals(stripColor(plain));
        if (type == Type.MINING && MINING_FAILURE.matcher(text).find()) {
            return -1;
        }
        int alias = parseAliasLevel(text, type);
        if (alias > 0) {
            return alias;
        }
        if (type == Type.MINING && !isMiningUpgradeText(text)) {
            return -1;
        }
        String lower = text.toLowerCase(Locale.ROOT);
        for (String keyword : type.keywords()) {
            int index = lower.indexOf(keyword);
            while (index >= 0) {
                int from = index + keyword.length();
                Matcher matcher = LEVEL.matcher(text);
                if (matcher.find(from) && matcher.start() - from <= MAX_GAP) {
                    int level = toLevel(matcher.group(1));
                    if (level > 0 && level <= 20) {
                        return level;
                    }
                }
                index = lower.indexOf(keyword, from);
            }
        }
        return -1;
    }

    /**
     * Maps full width / unicode Roman numerals (I, II, III ...) onto ASCII.
     */
    static String normalizeNumerals(String text) {
        if (text == null) {
            return "";
        }
        return text
                .replace("\u2160", "I").replace("\u2161", "II").replace("\u2162", "III")
                .replace("\u2163", "IV").replace("\u2164", "V").replace("\u2165", "VI")
                .replace("\u2166", "VII").replace("\u2167", "VIII").replace("\u2168", "IX")
                .replace("\u2169", "X")
                .replace("\uff11", "1").replace("\uff12", "2").replace("\uff13", "3")
                .replace("\uff14", "4").replace("\uff15", "5");
    }

    /**
     * Server specific item names that carry a tier without any number, e.g.
     * 洛花星雨 (wdsj.net) prints "xxx购买精致护甲" ... "xxx购买无敌护甲" for
     * protection I-IV and "xxx购买磨刀石" for sharpness I.
     */
    static int parseAliasLevel(String text, Type type) {
        if (text == null) {
            return -1;
        }
        if (type == Type.PROTECTION) {
            if (text.contains("精致护甲")) {
                return 1;
            }
            if (text.contains("高级护甲")) {
                return 2;
            }
            if (text.contains("特级护甲")) {
                return 3;
            }
            if (text.contains("无敌护甲")) {
                return 4;
            }
        } else if (type == Type.SHARPNESS) {
            if (text.contains("磨刀石")) {
                return 1;
            }
        } else if (type == Type.MINING) {
            // Haste is granted by several sources on this server, so the potion
            // effect cannot identify the team upgrade; the shop names are exact.
            if (text.contains("疯狂矿工")) {
                return 1;
            }
            if (text.contains("癫狂矿工")) {
                return 2;
            }
        } else if (type == Type.FORGE) {
            if (text.contains("铁熔炉")) {
                return 1;
            }
            if (text.contains("黄金熔炉")) {
                return 2;
            }
            if (text.contains("钻石熔炉")) {
                return 3;
            }
            if (text.contains("至尊熔炉")) {
                return 4;
            }
        }
        return -1;
    }

    static int toLevel(String raw) {
        if (raw == null || raw.isEmpty()) {
            return -1;
        }
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException ignored) {
            // not an Arabic number
        }
        String value = raw.toUpperCase(Locale.ROOT);
        if (value.matches("[IVX]{1,4}")) {
            return roman(value);
        }
        return chinese(raw);
    }

    private static int roman(String value) {
        int total = 0;
        int previous = 0;
        for (int i = value.length() - 1; i >= 0; i--) {
            int current;
            switch (value.charAt(i)) {
                case 'I':
                    current = 1;
                    break;
                case 'V':
                    current = 5;
                    break;
                case 'X':
                    current = 10;
                    break;
                default:
                    return -1;
            }
            if (current < previous) {
                total -= current;
            } else {
                total += current;
                previous = current;
            }
        }
        return total > 0 ? total : -1;
    }

    private static int chinese(String raw) {
        int total = 0;
        int current = 0;
        for (int i = 0; i < raw.length(); i++) {
            int digit = chineseDigit(raw.charAt(i));
            if (digit < 0) {
                return -1;
            }
            if (digit == 10) {
                total += (current == 0 ? 1 : current) * 10;
                current = 0;
            } else {
                current = digit;
            }
        }
        total += current;
        return total > 0 ? total : -1;
    }

    private static int chineseDigit(char c) {
        switch (c) {
            case '一':
                return 1;
            case '二':
                return 2;
            case '三':
                return 3;
            case '四':
                return 4;
            case '五':
                return 5;
            case '六':
                return 6;
            case '七':
                return 7;
            case '八':
                return 8;
            case '九':
                return 9;
            case '十':
                return 10;
            default:
                return -1;
        }
    }
}
