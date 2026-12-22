package com.ximizuiro.bwinfohud;

import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;

/**
 * Persistent settings, stored in config/bwinfohud.cfg.
 */
public class HudConfig {

    public static final int LAYOUT_HORIZONTAL = 0;
    public static final int LAYOUT_VERTICAL = 1;

    public static final int LABELS_CHINESE = 0;
    public static final int LABELS_SHORT = 1;
    public static final int LABELS_ENGLISH = 2;

    public static final int SUMMARY_DETAILED = 0;
    public static final int SUMMARY_COMPACT = 1;

    public static final int ANCHOR_TOP_LEFT = 0;
    public static final int ANCHOR_TOP_RIGHT = 1;
    public static final int ANCHOR_BOTTOM_LEFT = 2;
    public static final int ANCHOR_BOTTOM_RIGHT = 3;
    /** Fifth anchor option: the tuned vertical layout position. */
    public static final int ANCHOR_DEFAULT_VERTICAL = 4;
    /** Sixth anchor option: the tuned horizontal layout position. */
    public static final int ANCHOR_DEFAULT_HORIZONTAL = 5;
    public static final int DEFAULT_VERTICAL_OFFSET_X = 625;
    public static final int DEFAULT_VERTICAL_OFFSET_Y = 295;
    public static final int DEFAULT_HORIZONTAL_OFFSET_X = 332;
    public static final int DEFAULT_HORIZONTAL_OFFSET_Y = 352;
    public static final float MIN_SEND_FULL_INTERVAL_SECONDS = 0.5F;
    public static final float MAX_SEND_FULL_INTERVAL_SECONDS = 5.0F;
    public static final float DEFAULT_SEND_FULL_INTERVAL_SECONDS = 2.0F;
    public static final int MAX_SEND_PREFIX_LENGTH = 16;

    /** Trims whitespace, drops control characters and caps a public-chat send prefix. */
    public static String normalizeSendPrefix(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim();
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < trimmed.length() && out.length() < MAX_SEND_PREFIX_LENGTH; i++) {
            char c = trimmed.charAt(i);
            if (c < 0x20 || c == 0x7F) {
                continue;
            }
            out.append(c);
        }
        return out.toString();
    }

    /** Clamps and rounds a /bwih send full line interval to 0.1 second steps. */
    public static float snapSendFullInterval(float raw) {
        float clamped = Math.max(MIN_SEND_FULL_INTERVAL_SECONDS,
                Math.min(MAX_SEND_FULL_INTERVAL_SECONDS, raw));
        return Math.round(clamped * 10.0F) / 10.0F;
    }

    /** Maps a 0..1 slider position to a valid /bwih send full line interval. */
    public static float sendFullIntervalFor(float ratio) {
        float clamped = Math.max(0.0F, Math.min(1.0F, ratio));
        return snapSendFullInterval(MIN_SEND_FULL_INTERVAL_SECONDS
                + clamped * (MAX_SEND_FULL_INTERVAL_SECONDS - MIN_SEND_FULL_INTERVAL_SECONDS));
    }

    public boolean enabled = true;
    public boolean background = true;
    /** 0 = Chinese, 1 = P / S / H / R, 2 = English. */
    public int labelStyle = LABELS_CHINESE;
    public boolean showMining = true;
    public boolean showForge = true;
    public boolean trackUpgrades = true;
    public boolean syncFromItems = true;
    public int anchor = ANCHOR_DEFAULT_VERTICAL;  // 0..3 corners, 4 = vertical preset, 5 = horizontal preset
    /** True once the player dragged the HUD by hand; the anchor button then reads "Custom". */
    public boolean customPosition = false;
    public int layout = LAYOUT_VERTICAL;  // 0 = one row, 1 = one entry per line
    public int offsetX = DEFAULT_VERTICAL_OFFSET_X;
    public int offsetY = DEFAULT_VERTICAL_OFFSET_Y;
    public float scale = 1.0F;

    /** -1 = use the tracked value, >= 0 = forced level. */
    public int protectionOverride = -1;
    public int sharpnessOverride = -1;
    public int miningOverride = -1;
    public int forgeOverride = -1;

    /** Combat review: record damage taken and print a summary on death. */
    public boolean combatLog = true;
    public boolean combatLogFile = true;
    public int combatWindowSeconds = 10;
    /** Interval between lines when /bwih send full broadcasts the summary. */
    public float sendFullIntervalSeconds = DEFAULT_SEND_FULL_INTERVAL_SECONDS;
    /** Fixed prefix added before every public summary message, e.g. "!". */
    public String publicSendPrefix = "";
    /** Death summary per-hit style: 0 = detailed timeline rows, 1 = compact grouped hits. */
    public int combatSummaryStyle = SUMMARY_DETAILED;
    /** Individual death-summary sections. */
    public boolean summaryShowOverview = true;
    public boolean summaryShowHits = true;
    public boolean summaryShowTotals = true;
    public boolean summaryShowTypes = true;
    /** Global PvP mode: record every respawn-to-death life separately, ignoring Bedwars rounds. */
    public boolean globalDamageMode = false;
    /** Short hit feedback on each recorded hit; off by default. */
    public boolean showHitHint = false;
    /** Normalized hit-hint box centre (0..1); negative = default bottom-centre spot. */
    public float hitHintX = -1.0F;
    public float hitHintY = -1.0F;

    private final Configuration configuration;
    private Property pEnabled;
    private Property pBackground;
    private Property pLabelStyle;
    private Property pLegacyShortLabels;
    private Property pShowMining;
    private Property pShowForge;
    private Property pTrackUpgrades;
    private Property pSyncFromItems;
    private Property pAnchor;
    private Property pCustomPosition;
    private Property pLayout;
    private Property pOffsetX;
    private Property pOffsetY;
    private Property pScale;
    private Property pProtectionOverride;
    private Property pSharpnessOverride;
    private Property pMiningOverride;
    private Property pForgeOverride;
    private Property pCombatLog;
    private Property pCombatLogFile;
    private Property pCombatWindow;
    private Property pSendFullInterval;
    private Property pPublicSendPrefix;
    private Property pCombatSummaryStyle;
    private Property pCombatSummaryShowOverview;
    private Property pCombatSummaryShowHits;
    private Property pCombatSummaryShowTotals;
    private Property pCombatSummaryShowTypes;
    private Property pCombatGlobal;
    private Property pCombatHitHint;
    private Property pHitHintX;
    private Property pHitHintY;

    public HudConfig(Configuration configuration) {
        this.configuration = configuration;
        load();
    }

    public void load() {
        configuration.load();

        pEnabled = configuration.get("general", "enabled", true, "Show the info HUD");
        pBackground = configuration.get("general", "background", true, "Draw a dark background panel behind the text");
        // Keep reading the old boolean so configs from 1.0 / 1.1 migrate cleanly.
        pLegacyShortLabels = configuration.get("general", "shortLabels", false,
                "Legacy option, kept in sync with labelStyle");
        pLabelStyle = configuration.get("general", "labelStyle",
                pLegacyShortLabels.getBoolean() ? LABELS_SHORT : LABELS_CHINESE,
                "Label style: 0 = Chinese, 1 = P / S / H / R, 2 = English");
        pShowMining = configuration.get("general", "showMining", true, "Show the mining (haste) tier once it is detected");
        pShowForge = configuration.get("general", "showForge", true, "Show the forge tier once it is detected");
        pAnchor = configuration.get("general", "anchor", ANCHOR_DEFAULT_VERTICAL,
                "0 = top left, 1 = top right, 2 = bottom left, 3 = bottom right, 4 = default vertical preset, 5 = default horizontal preset");
        pCustomPosition = configuration.get("general", "customPosition", false,
                "Set automatically after the HUD is dragged; the anchor label then reads Custom");
        pLayout = configuration.get("general", "layout", LAYOUT_VERTICAL,
                "0 = one horizontal row, 1 = vertical column");
        pOffsetX = configuration.get("general", "offsetX", DEFAULT_VERTICAL_OFFSET_X,
                "Horizontal offset from the anchored corner, in GUI pixels");
        pOffsetY = configuration.get("general", "offsetY", DEFAULT_VERTICAL_OFFSET_Y,
                "Vertical offset from the anchored corner, in GUI pixels");
        pScale = configuration.get("general", "scale", 1.0D, "HUD scale, 0.3 - 3.0", 0.3D, 3.0D);

        pTrackUpgrades = configuration.get("tracking", "enabled", true,
                "Read the team upgrade tiers from chat and the sidebar scoreboard");
        pSyncFromItems = configuration.get("tracking", "syncFromItems", true,
                "Cross check protection / sharpness against the actual enchantments on your armor and sword");
        pProtectionOverride = configuration.get("tracking", "protectionOverride", -1,
                "Force the protection tier, -1 = automatic", -1, 20);
        pSharpnessOverride = configuration.get("tracking", "sharpnessOverride", -1,
                "Force the sharpness tier, -1 = automatic", -1, 20);
        pMiningOverride = configuration.get("tracking", "miningOverride", -1,
                "Force the mining tier, -1 = automatic", -1, 20);
        pForgeOverride = configuration.get("tracking", "forgeOverride", -1,
                "Force the forge tier, -1 = automatic", -1, 20);

        pCombatLog = configuration.get("combat", "enabled", true,
                "Record damage taken and print a review summary on death");
        pCombatLogFile = configuration.get("combat", "writeCsv", true,
                "Write combat events to config/bwinfohud/combat as CSV");
        pCombatWindow = configuration.get("combat", "windowSeconds", 10,
                "Seconds of damage shown in the death summary", 3, 30);
        pSendFullInterval = configuration.get("combat", "sendFullInterval",
                (double) DEFAULT_SEND_FULL_INTERVAL_SECONDS,
                "Seconds between lines for /bwih send full",
                (double) MIN_SEND_FULL_INTERVAL_SECONDS,
                (double) MAX_SEND_FULL_INTERVAL_SECONDS);
        pPublicSendPrefix = configuration.get("combat", "sendPrefix", "",
                "Fixed prefix placed before every public chat summary message (e.g. ! on servers that require it)");
        pCombatSummaryStyle = configuration.get("combat", "summaryStyle", SUMMARY_DETAILED,
                "Death summary hit style: 0 = detailed timeline rows, 1 = compact grouped hits", 0, 1);
        pCombatSummaryShowOverview = configuration.get("combat", "summaryShowOverview", true,
                "Show the life overview line in the death summary");
        pCombatSummaryShowHits = configuration.get("combat", "summaryShowHits", true,
                "Show the per-hit section in the death summary");
        pCombatSummaryShowTotals = configuration.get("combat", "summaryShowTotals", true,
                "Show the damage-source totals in the death summary");
        pCombatSummaryShowTypes = configuration.get("combat", "summaryShowTypes", true,
                "Show the damage-type summary in the death summary");
        pCombatGlobal = configuration.get("combat", "globalDamageMode", false,
                "Global PvP mode: record every hit from spawn to death as one life, ignoring Bedwars rounds");
        pCombatHitHint = configuration.get("combat", "showHitHint", false,
                "Show a short hit hint for each damage event");
        pHitHintX = configuration.get("combat", "hitHintX", -1.0D,
                "Normalized hit hint horizontal centre, 0-1 (-1 = default bottom-centre)",
                -1.0D, 1.0D);
        pHitHintY = configuration.get("combat", "hitHintY", -1.0D,
                "Normalized hit hint vertical centre, 0-1 (-1 = default above hotbar)",
                -1.0D, 1.0D);

        enabled = pEnabled.getBoolean();
        background = pBackground.getBoolean();
        labelStyle = clamp(pLabelStyle.getInt(), LABELS_CHINESE, LABELS_ENGLISH);
        showMining = pShowMining.getBoolean();
        showForge = pShowForge.getBoolean();
        anchor = clamp(pAnchor.getInt(), ANCHOR_TOP_LEFT, ANCHOR_DEFAULT_HORIZONTAL);
        customPosition = pCustomPosition.getBoolean();
        layout = clamp(pLayout.getInt(), LAYOUT_HORIZONTAL, LAYOUT_VERTICAL);
        offsetX = clamp(pOffsetX.getInt(), 0, 4000);
        offsetY = clamp(pOffsetY.getInt(), 0, 4000);
        scale = (float) Math.max(GuiScaleSlider.MIN_SCALE, Math.min(GuiScaleSlider.MAX_SCALE, pScale.getDouble()));
        trackUpgrades = pTrackUpgrades.getBoolean();
        syncFromItems = pSyncFromItems.getBoolean();
        protectionOverride = clamp(pProtectionOverride.getInt(), -1, 20);
        sharpnessOverride = clamp(pSharpnessOverride.getInt(), -1, 20);
        miningOverride = clamp(pMiningOverride.getInt(), -1, 20);
        forgeOverride = clamp(pForgeOverride.getInt(), -1, 20);

        combatLog = pCombatLog.getBoolean();
        combatLogFile = pCombatLogFile.getBoolean();
        combatWindowSeconds = clamp(pCombatWindow.getInt(), 3, 30);
        sendFullIntervalSeconds = snapSendFullInterval((float) pSendFullInterval.getDouble());
        String storedSendPrefix = pPublicSendPrefix.getString();
        publicSendPrefix = normalizeSendPrefix(storedSendPrefix);
        if (!publicSendPrefix.equals(storedSendPrefix)) {
            pPublicSendPrefix.set(publicSendPrefix);
        }
        combatSummaryStyle = clamp(pCombatSummaryStyle.getInt(), SUMMARY_DETAILED, SUMMARY_COMPACT);
        summaryShowOverview = pCombatSummaryShowOverview.getBoolean();
        summaryShowHits = pCombatSummaryShowHits.getBoolean();
        summaryShowTotals = pCombatSummaryShowTotals.getBoolean();
        summaryShowTypes = pCombatSummaryShowTypes.getBoolean();
        boolean storedGlobal = pCombatGlobal.getBoolean();
        globalDamageMode = combatLog && storedGlobal;
        if (storedGlobal && !globalDamageMode) {
            pCombatGlobal.set(false);
        }
        boolean storedHitHint = pCombatHitHint.getBoolean();
        showHitHint = combatLog && storedHitHint;
        if (storedHitHint && !showHitHint) {
            pCombatHitHint.set(false);
        }
        hitHintX = clampFloat((float) pHitHintX.getDouble(), -1.0F, 1.0F);
        hitHintY = clampFloat((float) pHitHintY.getDouble(), -1.0F, 1.0F);

        if (configuration.hasChanged()) {
            configuration.save();
        }
    }

    /** Restore every option to its factory value. */
    public void resetToDefaults() {
        enabled = true;
        background = true;
        labelStyle = LABELS_CHINESE;
        showMining = true;
        showForge = true;
        trackUpgrades = true;
        syncFromItems = true;
        anchor = ANCHOR_DEFAULT_VERTICAL;
        customPosition = false;
        layout = LAYOUT_VERTICAL;
        offsetX = DEFAULT_VERTICAL_OFFSET_X;
        offsetY = DEFAULT_VERTICAL_OFFSET_Y;
        scale = 1.0F;
        protectionOverride = -1;
        sharpnessOverride = -1;
        miningOverride = -1;
        forgeOverride = -1;
        combatLog = true;
        combatLogFile = true;
        combatWindowSeconds = 10;
        sendFullIntervalSeconds = DEFAULT_SEND_FULL_INTERVAL_SECONDS;
        publicSendPrefix = "";
        combatSummaryStyle = SUMMARY_DETAILED;
        summaryShowOverview = true;
        summaryShowHits = true;
        summaryShowTotals = true;
        summaryShowTypes = true;
        globalDamageMode = false;
        showHitHint = false;
        hitHintX = -1.0F;
        hitHintY = -1.0F;
        save();
    }

    public void save() {
        if (configuration == null) {
            return;
        }
        pEnabled.set(enabled);
        pBackground.set(background);
        pLabelStyle.set(labelStyle);
        pLegacyShortLabels.set(labelStyle == LABELS_SHORT);
        pShowMining.set(showMining);
        pShowForge.set(showForge);
        pAnchor.set(anchor);
        pCustomPosition.set(customPosition);
        pLayout.set(layout);
        pOffsetX.set(offsetX);
        pOffsetY.set(offsetY);
        pScale.set(scale);
        pTrackUpgrades.set(trackUpgrades);
        pSyncFromItems.set(syncFromItems);
        pProtectionOverride.set(protectionOverride);
        pSharpnessOverride.set(sharpnessOverride);
        pMiningOverride.set(miningOverride);
        pForgeOverride.set(forgeOverride);
        pCombatLog.set(combatLog);
        pCombatLogFile.set(combatLogFile);
        pCombatWindow.set(combatWindowSeconds);
        pSendFullInterval.set(sendFullIntervalSeconds);
        pPublicSendPrefix.set(publicSendPrefix);
        pCombatSummaryStyle.set(combatSummaryStyle);
        pCombatSummaryShowOverview.set(summaryShowOverview);
        pCombatSummaryShowHits.set(summaryShowHits);
        pCombatSummaryShowTotals.set(summaryShowTotals);
        pCombatSummaryShowTypes.set(summaryShowTypes);
        pCombatGlobal.set(globalDamageMode);
        pCombatHitHint.set(showHitHint);
        pHitHintX.set(hitHintX);
        pHitHintY.set(hitHintY);
        configuration.save();
    }

    public int overrideFor(UpgradeParser.Type type) {
        switch (type) {
            case PROTECTION:
                return protectionOverride;
            case SHARPNESS:
                return sharpnessOverride;
            case MINING:
                return miningOverride;
            case FORGE:
                return forgeOverride;
            default:
                return -1;
        }
    }

    private static int clamp(int value, int min, int max) {
        return value < min ? min : (value > max ? max : value);
    }

    private static float clampFloat(float value, float min, float max) {
        if (Float.isNaN(value)) {
            return min;
        }
        return value < min ? min : (value > max ? max : value);
    }
}
