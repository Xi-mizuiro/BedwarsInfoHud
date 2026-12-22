package com.ximizuiro.bwinfohud;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.init.Bootstrap;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Headless smoke test: runs the scanner against real 1.8.9 classes.
 * Bootstrap/FML is not started here, so items are created directly and every
 * stack carries an explicit display name (avoids the localization lookup).
 */
public class SmokeTest {

    public static void main(String[] args) {
        Bootstrap.register();
        int failures = 0;
        Item swordItem = new ItemSword(Item.ToolMaterial.DIAMOND);

        failures += check("sharpness from NBT", 1,
                EnchantScanner.sharpness(enchanted(namedStack(swordItem, "Test Sword"), enchantment("sharpness"), 1)));
        failures += check("protection from NBT", 3,
                EnchantScanner.protection(enchanted(namedStack(swordItem, "Test Sword"), enchantment("protection"), 3)));
        failures += check("no enchant -> 0", 0, EnchantScanner.protection(namedStack(swordItem, "Plain")));
        failures += check("null stack -> 0", 0, EnchantScanner.sharpness(null));

        ItemStack loreStack = namedStack(swordItem, "Lore Sword");
        NBTTagCompound tag = loreStack.getTagCompound();
        NBTTagCompound display = tag.getCompoundTag("display");
        NBTTagList lore = new NBTTagList();
        lore.appendTag(new NBTTagString("\u00a77Sharpness II"));
        display.setTag("Lore", lore);
        failures += check("sharpness from lore fallback", 2, EnchantScanner.sharpness(loreStack));

        ItemStack loreArmor = namedStack(swordItem, "Lore Armor");
        NBTTagCompound tag2 = loreArmor.getTagCompound();
        NBTTagCompound display2 = tag2.getCompoundTag("display");
        NBTTagList lore2 = new NBTTagList();
        lore2.appendTag(new NBTTagString("\u00a77Protection: 4"));
        display2.setTag("Lore", lore2);
        failures += check("protection from lore fallback", 4, EnchantScanner.protection(loreArmor));

        ItemStack zhArmor = namedStack(swordItem, "钻石护甲");
        NBTTagList zhLore = new NBTTagList();
        zhLore.appendTag(new NBTTagString("\u00a77保护 IV"));
        zhArmor.getTagCompound().getCompoundTag("display").setTag("Lore", zhLore);
        failures += check("chinese protection lore", 4, EnchantScanner.protection(zhArmor));

        ItemStack zhSword = namedStack(swordItem, "钻石剑");
        NBTTagList zhSwordLore = new NBTTagList();
        zhSwordLore.appendTag(new NBTTagString("\u00a77锋利 2"));
        zhSword.getTagCompound().getCompoundTag("display").setTag("Lore", zhSwordLore);
        failures += check("chinese sharpness lore", 2, EnchantScanner.sharpness(zhSword));

        ItemStack zhPlain = namedStack(swordItem, "木剑");
        NBTTagList zhPlainLore = new NBTTagList();
        zhPlainLore.appendTag(new NBTTagString("\u00a77保护你的床，别掉下去"));
        zhPlain.getTagCompound().getCompoundTag("display").setTag("Lore", zhPlainLore);
        failures += check("chinese lore without level -> 0", 0, EnchantScanner.protection(zhPlain));

        ItemStack plain = namedStack(swordItem, "Diamond Sword");
        failures += checkFloat("diamond sword base damage", 6.0F, EnchantScanner.attackDamage(plain));
        failures += checkFloat("diamond sword sharp 1 damage", 7.25F,
                EnchantScanner.sharpenedDamage(enchanted(namedStack(swordItem, "Diamond Sword"), enchantment("sharpness"), 1), 1));
        failures += checkFloat("item without attack damage -> -1", -1.0F,
                EnchantScanner.attackDamage(namedStack(new Item(), "Stick")));
        System.out.println("[info] base damage = " + EnchantScanner.attackDamage(plain));
        System.out.println("[info] sharp 1 damage = "
                + EnchantScanner.sharpenedDamage(enchanted(namedStack(swordItem, "Diamond Sword"), enchantment("sharpness"), 1), 1));
        System.out.println("[info] clean name = " + EnchantScanner.cleanName(plain));

        failures += parserTests();
        failures += aliasTests();
        failures += trackerTests();
        failures += layoutTests();
        failures += colorTests();
        failures += labelStyleTests();
        failures += languageTests();
        failures += animatorTests();
        failures += debugTests();
        failures += sliderTests();
        failures += anchorTests();
        failures += hitHintTests();
        failures += combatTests();

        System.out.println(failures == 0 ? "SMOKE TEST PASSED" : ("SMOKE TEST FAILED: " + failures));
        if (failures != 0) {
            System.exit(1);
        }
    }

    private static int hitHintTests() {
        int failures = 0;
        int[] def = HitHint.position(640, 480, 100, 14, -1.0F, -1.0F);
        failures += check("hit hint default x", 270, def[0]);
        failures += check("hit hint default y", 409, def[1]);
        int[] moved = HitHint.position(640, 480, 100, 14, 0.25F, 0.25F);
        failures += check("hit hint moved x", 110, moved[0]);
        failures += check("hit hint moved y", 113, moved[1]);
        int[] low = HitHint.position(640, 480, 100, 14, 0.0F, 0.0F);
        failures += check("hit hint clamps top-left", 0, low[0] + low[1]);
        int[] high = HitHint.position(640, 480, 100, 14, 1.0F, 1.0F);
        failures += check("hit hint clamps right", 540, high[0]);
        failures += check("hit hint clamps bottom", 466, high[1]);
        return failures;
    }

    private static int anchorTests() {
        int failures = 0;
        failures += check("anchor 0 left", 7, HudRenderer.anchorX(0, 800, 100, 3, 4));
        failures += check("anchor 1 right", 693, HudRenderer.anchorX(1, 800, 100, 3, 4));
        failures += check("anchor 2 left", 7, HudRenderer.anchorX(2, 800, 100, 3, 4));
        failures += check("anchor 3 right", 693, HudRenderer.anchorX(3, 800, 100, 3, 4));
        failures += check("anchor 4 left", 7, HudRenderer.anchorX(4, 800, 100, 3, 4));
        failures += check("anchor 5 left", 7, HudRenderer.anchorX(5, 800, 100, 3, 4));
        failures += check("anchor 0 top", 7, HudRenderer.anchorY(0, 600, 20, 3, 4));
        failures += check("anchor 1 top", 7, HudRenderer.anchorY(1, 600, 20, 3, 4));
        failures += check("anchor 2 bottom", 573, HudRenderer.anchorY(2, 600, 20, 3, 4));
        failures += check("anchor 3 bottom", 573, HudRenderer.anchorY(3, 600, 20, 3, 4));
        failures += check("anchor 4 top", 7, HudRenderer.anchorY(4, 600, 20, 3, 4));
        failures += check("anchor 5 top", 7, HudRenderer.anchorY(5, 600, 20, 3, 4));
        failures += check("anchor 4 is not right", 0, HudRenderer.isRight(4) ? 1 : 0);
        failures += check("anchor 4 is not bottom", 0, HudRenderer.isBottom(4) ? 1 : 0);
        failures += check("anchor 5 is not right", 0, HudRenderer.isRight(5) ? 1 : 0);
        failures += check("anchor 5 is not bottom", 0, HudRenderer.isBottom(5) ? 1 : 0);
        failures += check("box width trims trailing glyph blank", 60, HudRenderer.boxWidth(15.0F, 3.0F));
        failures += check("box height includes padding", 78, HudRenderer.boxHeight(2.0F, 3.0F));
        failures += check("default vertical anchor id", 4, HudConfig.ANCHOR_DEFAULT_VERTICAL);
        failures += check("default vertical x", 625, HudConfig.DEFAULT_VERTICAL_OFFSET_X);
        failures += check("default vertical y", 295, HudConfig.DEFAULT_VERTICAL_OFFSET_Y);
        failures += check("default horizontal anchor id", 5, HudConfig.ANCHOR_DEFAULT_HORIZONTAL);
        failures += check("default horizontal x", 332, HudConfig.DEFAULT_HORIZONTAL_OFFSET_X);
        failures += check("default horizontal y", 352, HudConfig.DEFAULT_HORIZONTAL_OFFSET_Y);
        failures += check("default vertical narrow stays on screen", 590,
                HudRenderer.clampToViewport(HudRenderer.anchorX(HudConfig.ANCHOR_DEFAULT_VERTICAL,
                        640, 50, 0, HudConfig.DEFAULT_VERTICAL_OFFSET_X), 50, 640));
        failures += check("default vertical wide stays on screen", 540,
                HudRenderer.clampToViewport(HudRenderer.anchorX(HudConfig.ANCHOR_DEFAULT_VERTICAL,
                        640, 100, 0, HudConfig.DEFAULT_VERTICAL_OFFSET_X), 100, 640));
        failures += check("default vertical right edge pinned", 640,
                HudRenderer.clampToViewport(HudRenderer.anchorX(HudConfig.ANCHOR_DEFAULT_VERTICAL,
                        640, 100, 0, HudConfig.DEFAULT_VERTICAL_OFFSET_X), 100, 640) + 100);
        failures += check("viewport allows flush left", 0,
                HudRenderer.clampToViewport(0, 50, 640));
        failures += check("viewport allows flush top", 0,
                HudRenderer.clampToViewport(0, 40, 400));
        failures += check("viewport leaves inner box alone", 300,
                HudRenderer.clampToViewport(300, 100, 640));
        failures += check("viewport flush bottom", 360,
                HudRenderer.clampToViewport(380, 40, 400));
        failures += check("viewport oversized box starts flush", 0,
                HudRenderer.clampToViewport(100, 700, 640));
        failures += check("nearest corner top left", 0,
                HudRenderer.nearestCornerAnchor(100, 50, 80, 30, 640, 400));
        failures += check("nearest corner top right", 1,
                HudRenderer.nearestCornerAnchor(500, 50, 80, 30, 640, 400));
        failures += check("nearest corner bottom left", 2,
                HudRenderer.nearestCornerAnchor(100, 300, 80, 30, 640, 400));
        failures += check("nearest corner bottom right", 3,
                HudRenderer.nearestCornerAnchor(500, 300, 80, 30, 640, 400));
        return failures;
    }

    private static int sliderTests() {
        int failures = 0;
        failures += checkFloat("scale clamp low", 0.3F, GuiScaleSlider.snapScale(0.2F));
        failures += checkFloat("scale clamp high", 3.0F, GuiScaleSlider.snapScale(4.2F));
        failures += checkFloat("scale round down", 1.0F, GuiScaleSlider.snapScale(1.04F));
        failures += checkFloat("scale round up", 1.1F, GuiScaleSlider.snapScale(1.06F));
        failures += checkFloat("scale exact", 2.0F, GuiScaleSlider.snapScale(2.0F));
        failures += check("window clamp low", 3, GuiWindowSlider.snapSeconds(1));
        failures += check("window clamp high", 30, GuiWindowSlider.snapSeconds(45));
        failures += check("window min ratio", 3, GuiWindowSlider.secondsFor(0.0F));
        failures += check("window max ratio", 30, GuiWindowSlider.secondsFor(1.0F));
        failures += check("window middle ratio", 17, GuiWindowSlider.secondsFor(0.5F));
        failures += check("window clamps ratio low", 3, GuiWindowSlider.secondsFor(-2.0F));
        failures += check("window clamps ratio high", 30, GuiWindowSlider.secondsFor(3.0F));
        failures += checkFloat("send interval default", 2.0F, HudConfig.DEFAULT_SEND_FULL_INTERVAL_SECONDS);
        failures += checkFloat("config send interval clamp", 5.0F, HudConfig.snapSendFullInterval(8.0F));
        failures += checkFloat("config send interval ratio", 2.8F, HudConfig.sendFullIntervalFor(0.5F));
        failures += checkFloat("send interval clamp low", 0.5F, GuiSendIntervalSlider.snapInterval(0.2F));
        failures += checkFloat("send interval clamp high", 5.0F, GuiSendIntervalSlider.snapInterval(9.0F));
        failures += checkFloat("send interval round down", 1.5F, GuiSendIntervalSlider.snapInterval(1.54F));
        failures += checkFloat("send interval round up", 1.6F, GuiSendIntervalSlider.snapInterval(1.56F));
        failures += checkFloat("send interval min ratio", 0.5F, GuiSendIntervalSlider.intervalFor(0.0F));
        failures += checkFloat("send interval max ratio", 5.0F, GuiSendIntervalSlider.intervalFor(1.0F));
        failures += checkFloat("send interval middle ratio", 2.8F, GuiSendIntervalSlider.intervalFor(0.5F));
        failures += checkFloat("send interval clamps ratio low", 0.5F, GuiSendIntervalSlider.intervalFor(-1.0F));
        failures += checkFloat("send interval clamps ratio high", 5.0F, GuiSendIntervalSlider.intervalFor(2.0F));
        return failures;
    }

    private static int colorTests() {
        int failures = 0;
        String[] expected = {"\u00a78", "\u00a7f", "\u00a76", "\u00a7b", "\u00a7c", "\u00a7d"};
        for (int level = 0; level < expected.length; level++) {
            failures += check("color level " + level, 1,
                    expected[level].equals(HudText.colorForLevel(level)) ? 1 : 0);
        }
        failures += check("color level 9 uses purple", 1,
                "\u00a7d".equals(HudText.colorForLevel(9)) ? 1 : 0);
        return failures;
    }

    private static int labelStyleTests() {
        int failures = 0;
        failures += check("label suffix chinese", 1,
                ".chinese".equals(HudText.labelSuffix(HudConfig.LABELS_CHINESE)) ? 1 : 0);
        failures += check("label suffix short", 1,
                ".short".equals(HudText.labelSuffix(HudConfig.LABELS_SHORT)) ? 1 : 0);
        failures += check("label suffix english", 1,
                ".english".equals(HudText.labelSuffix(HudConfig.LABELS_ENGLISH)) ? 1 : 0);
        return failures;
    }

    private static int languageTests() {
        int failures = 0;
        Map<String, String> en = readLang("/assets/bwinfohud/lang/en_us.lang");
        Map<String, String> zh = readLang("/assets/bwinfohud/lang/zh_cn.lang");
        Map<String, String> gb = readLang("/assets/bwinfohud/lang/en_gb.lang");

        failures += check("en_us language file present", 1, en.isEmpty() ? 0 : 1);
        failures += check("zh_cn language file present", 1, zh.isEmpty() ? 0 : 1);
        failures += check("en_gb language file present", 1, gb.isEmpty() ? 0 : 1);
        failures += check("en_us keys missing in zh_cn", 0, missingCount(en.keySet(), zh));
        failures += check("zh_cn keys missing in en_us", 0, missingCount(zh.keySet(), en));
        failures += check("en_gb keys missing", 0, missingCount(en.keySet(), gb));

        String[] required = {
                "bwinfohud.gui.title",
                "bwinfohud.gui.rebind",
                "bwinfohud.gui.hint",
                "bwinfohud.gui.enabled",
                "bwinfohud.gui.background",
                "bwinfohud.gui.anchor",
                "bwinfohud.gui.anchor.0",
                "bwinfohud.gui.anchor.1",
                "bwinfohud.gui.anchor.2",
                "bwinfohud.gui.anchor.3",
                "bwinfohud.gui.anchor.4",
                "bwinfohud.gui.anchor.5",
                "bwinfohud.gui.anchor.custom",
                "bwinfohud.gui.labels",
                "bwinfohud.gui.labels.chinese",
                "bwinfohud.gui.labels.short",
                "bwinfohud.gui.labels.english",
                "bwinfohud.gui.tracking",
                "bwinfohud.gui.layout",
                "bwinfohud.gui.layout.horizontal",
                "bwinfohud.gui.layout.vertical",
                "bwinfohud.gui.scale",
                "bwinfohud.gui.combat.sendInterval",
                "bwinfohud.gui.combat.sendInterval.tooltip.1",
                "bwinfohud.gui.combat.sendInterval.tooltip.2",
                "bwinfohud.gui.reset",
                "bwinfohud.gui.reset.confirm",
                "bwinfohud.gui.done"
        };
        for (String key : required) {
            failures += check("English menu key " + key, 1, en.containsKey(key) ? 1 : 0);
        }
        String resetZh = zh.get("bwinfohud.gui.reset.confirm");
        String resetEn = en.get("bwinfohud.gui.reset.confirm");
        failures += check("reset confirm zh no question mark", 0,
                resetZh == null ? -1 : (resetZh.contains("?") || resetZh.contains("\uFF1F") ? 1 : 0));
        failures += check("reset confirm en no question mark", 0,
                resetEn == null ? -1 : (resetEn.contains("?") || resetEn.contains("\uFF1F") ? 1 : 0));

        // A language file can look complete while a translation silently drops
        // a %s placeholder, which would make the button throw at runtime.
        for (Map.Entry<String, String> entry : en.entrySet()) {
            String other = zh.get(entry.getKey());
            if (other != null) {
                failures += check("placeholder parity " + entry.getKey(),
                        placeholderCount(entry.getValue()), placeholderCount(other));
            }
        }
        failures += check("overview format zh", 1, overviewFormatOk(zh.get("bwinfohud.combat.overview.window")));
        failures += check("overview format zh life", 1, overviewFormatOk(zh.get("bwinfohud.combat.overview.life")));
        failures += check("overview format en", 1, overviewFormatOk(en.get("bwinfohud.combat.overview.window")));
        failures += check("overview format en life", 1, overviewFormatOk(en.get("bwinfohud.combat.overview.life")));
        failures += check("overview format gb", 1, overviewFormatOk(gb.get("bwinfohud.combat.overview.window")));
        failures += check("send overview format en", 1, formatOk(en.get("bwinfohud.combat.send.overview"),
                Integer.valueOf(4), "10.0", "2.0", "5.0", "5.0"));
        failures += check("send overview format zh", 1, formatOk(zh.get("bwinfohud.combat.send.overview"),
                Integer.valueOf(4), "10.0", "2.0", "5.0", "5.0"));
        failures += check("send item format en", 1, formatOk(en.get("bwinfohud.combat.send.item"),
                "Steve", "10.0", Integer.valueOf(50)));
        failures += check("send type item format zh", 1, formatOk(zh.get("bwinfohud.combat.send.type.item"),
                "近战", Integer.valueOf(50)));
        failures += check("send full started format", 1, formatOk(en.get("bwinfohud.combat.send.full.started"),
                Integer.valueOf(5), "2.0"));
        failures += check("send full started format zh", 1, formatOk(zh.get("bwinfohud.combat.send.full.started"),
                Integer.valueOf(5), "2.0"));
        failures += check("send full done format", 1, formatOk(zh.get("bwinfohud.combat.send.full.done"),
                Integer.valueOf(5)));
        return failures;
    }

    private static int formatOk(String pattern, Object... args) {
        if (pattern == null) {
            return 0;
        }
        try {
            String out = String.format(Locale.ROOT, pattern, args);
            return !out.contains("%s") && !out.contains("%d") && !out.contains("%.") ? 1 : 0;
        } catch (RuntimeException e) {
            return 0;
        }
    }

    private static int overviewFormatOk(String pattern) {
        if (pattern == null) {
            return 0;
        }
        try {
            String out = String.format(Locale.ROOT, pattern, "8.50", Integer.valueOf(4),
                    "17.0", "5.0", "2.0");
            return out.contains("8.50") && out.contains("17.0") && out.contains("2.0")
                    && !out.contains("%") ? 1 : 0;
        } catch (RuntimeException e) {
            return 0;
        }
    }

    private static Map<String, String> readLang(String resourcePath) {
        Map<String, String> values = new LinkedHashMap<String, String>();
        InputStream stream = SmokeTest.class.getResourceAsStream(resourcePath);
        if (stream == null) {
            return values;
        }
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                int split = line.indexOf('=');
                if (split > 0) {
                    values.put(line.substring(0, split), line.substring(split + 1));
                }
            }
        } catch (Exception e) {
            System.out.println("[FAIL] could not read " + resourcePath + ": " + e);
        }
        return values;
    }

    private static int missingCount(Set<String> expected, Map<String, String> actual) {
        int missing = 0;
        for (String key : expected) {
            if (!actual.containsKey(key)) {
                missing++;
            }
        }
        return missing;
    }

    private static int placeholderCount(String value) {
        int count = 0;
        for (int i = 0; i + 1 < value.length(); i++) {
            if (value.charAt(i) != '%') {
                continue;
            }
            char next = value.charAt(i + 1);
            if (next == '%') {
                i++;
                continue;
            }
            int j = i + 1;
            while (j < value.length() && "0123456789.-+# ".indexOf(value.charAt(j)) >= 0) {
                j++;
            }
            if (j < value.length()) {
                char conversion = value.charAt(j);
                if (conversion == 's' || conversion == 'd' || conversion == 'f') {
                    count++;
                    i = j;
                }
            }
        }
        return count;
    }

    private static int animatorTests() {
        int failures = 0;
        HudAnimator.reset();

        // First value after joining snaps, no startup animation.
        HudAnimator.setTarget(UpgradeParser.Type.PROTECTION, 2, 1000L);
        HudAnimator.Frame frame = HudAnimator.frame(UpgradeParser.Type.PROTECTION, 1000L);
        failures += check("animator first value snaps", 2, frame.to);
        failures += check("animator first value inactive", 0, frame.animating ? 1 : 0);

        // 2 -> 3 takes 250 ms.
        HudAnimator.setTarget(UpgradeParser.Type.PROTECTION, 3, 2000L);
        frame = HudAnimator.frame(UpgradeParser.Type.PROTECTION, 2125L);
        failures += check("animator from", 2, frame.from);
        failures += check("animator to", 3, frame.to);
        failures += checkFloat("animator half progress", 0.5F, frame.progress);
        frame = HudAnimator.frame(UpgradeParser.Type.PROTECTION, 2250L);
        failures += check("animator settles on target", 3, frame.to);
        failures += check("animator stops", 0, frame.animating ? 1 : 0);

        // Multi level jumps walk through every intermediate step.
        HudAnimator.reset();
        HudAnimator.setTarget(UpgradeParser.Type.MINING, 0, 0L);
        HudAnimator.setTarget(UpgradeParser.Type.MINING, 2, 0L);
        frame = HudAnimator.frame(UpgradeParser.Type.MINING, 0L);
        failures += check("jump starts at 0", 0, frame.from);
        failures += check("jump first step", 1, frame.to);
        frame = HudAnimator.frame(UpgradeParser.Type.MINING, 250L);
        failures += check("jump second step from", 1, frame.from);
        failures += check("jump second step to", 2, frame.to);
        frame = HudAnimator.frame(UpgradeParser.Type.MINING, 500L);
        failures += check("jump settles", 2, frame.to);
        failures += check("jump stops", 0, frame.animating ? 1 : 0);

        // Retargeting mid step keeps the current step and drops to the new value after it.
        HudAnimator.reset();
        HudAnimator.setTarget(UpgradeParser.Type.PROTECTION, 1, 0L);
        HudAnimator.setTarget(UpgradeParser.Type.PROTECTION, 3, 0L);
        HudAnimator.setTarget(UpgradeParser.Type.PROTECTION, 2, 100L);
        frame = HudAnimator.frame(UpgradeParser.Type.PROTECTION, 250L);
        failures += check("retarget settles on new target", 2, frame.to);
        failures += check("retarget stops", 0, frame.animating ? 1 : 0);

        // Mining / Forge rows fade and slide in with the first 0 -> 1 step.
        HudAnimator.reset();
        HudAnimator.setTarget(UpgradeParser.Type.MINING, 0, 0L);
        HudAnimator.setTarget(UpgradeParser.Type.MINING, 1, 0L);
        failures += checkFloat("row reveal starts hidden", 0.0F,
                HudAnimator.reveal(UpgradeParser.Type.MINING, 0L));
        failures += checkFloat("row reveal halfway", 0.5F,
                HudAnimator.reveal(UpgradeParser.Type.MINING, 125L));
        failures += checkFloat("row reveal fully visible", 1.0F,
                HudAnimator.reveal(UpgradeParser.Type.MINING, 250L));

        HudAnimator.setTarget(UpgradeParser.Type.MINING, 0, 250L);
        failures += checkFloat("row exit starts visible", 1.0F,
                HudAnimator.reveal(UpgradeParser.Type.MINING, 250L));
        failures += checkFloat("row exit halfway", 0.5F,
                HudAnimator.reveal(UpgradeParser.Type.MINING, 375L));
        failures += checkFloat("row exit hidden", 0.0F,
                HudAnimator.reveal(UpgradeParser.Type.MINING, 500L));
        failures += check("row exit stops", 0,
                HudAnimator.isAnimating(UpgradeParser.Type.MINING, 500L) ? 1 : 0);
        return failures;
    }

    private static int layoutTests() {
        int failures = 0;
        java.util.List<String> entries = java.util.Arrays.asList("A", "B", "C");
        failures += check("horizontal rows", 1, HudText.layout(entries, false).size());
        failures += check("horizontal joined", 1,
                "A   B   C".equals(HudText.layout(entries, false).get(0)) ? 1 : 0);
        failures += check("vertical rows", 3, HudText.layout(entries, true).size());
        failures += check("vertical keeps order", 1,
                "C".equals(HudText.layout(entries, true).get(2)) ? 1 : 0);
        failures += check("empty layout", 0, HudText.layout(new java.util.ArrayList<String>(), true).size());
        return failures;
    }

    private static int debugTests() {
        int failures = 0;
        HudDebug.begin();
        failures += check("debug active", 1, HudDebug.isActive() ? 1 : 0);
        failures += check("debug starts at zero", 0,
                HudDebug.level(UpgradeParser.Type.PROTECTION));
        HudDebug.setLevel(UpgradeParser.Type.PROTECTION, 5);
        failures += check("debug set level", 5,
                HudDebug.level(UpgradeParser.Type.PROTECTION));
        HudDebug.adjust(UpgradeParser.Type.PROTECTION, -2);
        failures += check("debug adjust down", 3,
                HudDebug.level(UpgradeParser.Type.PROTECTION));
        HudDebug.adjust(UpgradeParser.Type.PROTECTION, 99);
        failures += check("debug clamps high", HudDebug.MAX_LEVEL,
                HudDebug.level(UpgradeParser.Type.PROTECTION));
        HudDebug.reset();
        failures += check("debug reset", 0,
                HudDebug.level(UpgradeParser.Type.PROTECTION));
        HudDebug.end();
        failures += check("debug inactive", 0, HudDebug.isActive() ? 1 : 0);
        return failures;
    }

    private static int trackerTests() {
        int failures = 0;
        UpgradeTracker.reset();
        UpgradeTracker.observe(UpgradeParser.Type.PROTECTION, 2);
        failures += check("observe raises protection", 2, UpgradeTracker.raw(UpgradeParser.Type.PROTECTION));
        UpgradeTracker.observe(UpgradeParser.Type.PROTECTION, 1);
        failures += check("observe never lowers", 2, UpgradeTracker.raw(UpgradeParser.Type.PROTECTION));
        UpgradeTracker.observe(UpgradeParser.Type.SHARPNESS, 0);
        failures += check("observe ignores zero", 0, UpgradeTracker.raw(UpgradeParser.Type.SHARPNESS));
        UpgradeTracker.reset();
        failures += check("reset clears levels", 0, UpgradeTracker.raw(UpgradeParser.Type.PROTECTION));
        return failures;
    }

    private static int parserTests() {
        int failures = 0;
        failures += check("zh chat sharpness roman", 2,
                UpgradeParser.parseLevel("\u00a7a你的队伍已升级 \u00a7b锋利 II", UpgradeParser.Type.SHARPNESS));
        failures += check("zh chat protection chinese numeral", 3,
                UpgradeParser.parseLevel("队伍升级：保护 三", UpgradeParser.Type.PROTECTION));
        failures += check("zh purchase arabic", 2,
                UpgradeParser.parseLevel("你购买了 挖掘 2", UpgradeParser.Type.MINING));
        failures += check("zh forge level wording", 4,
                UpgradeParser.parseLevel("熔炉等级提升至 IV", UpgradeParser.Type.FORGE));
        failures += check("en sharpened swords", 1,
                UpgradeParser.parseLevel("Your team purchased Sharpened Swords I!", UpgradeParser.Type.SHARPNESS));
        failures += check("en reinforced armor", 2,
                UpgradeParser.parseLevel("Your team unlocked Reinforced Armor II", UpgradeParser.Type.PROTECTION));
        failures += check("en level wording", 3,
                UpgradeParser.parseLevel("Protection Level 3 unlocked", UpgradeParser.Type.PROTECTION));
        failures += check("unrelated sentence ignored", -1,
                UpgradeParser.parseLevel("保护你的床，别掉下去", UpgradeParser.Type.PROTECTION));
        failures += check("player chat detected", 1,
                UpgradeParser.isPlayerChat("<Steve> 锋利 II 好用") ? 1 : 0);
        failures += check("round start detected", 1,
                UpgradeParser.isRoundEnd("游戏开始！") ? 1 : 0);
        failures += check("round start-only 游戏开始", 1,
                UpgradeParser.isRoundStart("游戏开始！") ? 1 : 0);
        failures += check("round start-only 游戏已开始", 1,
                UpgradeParser.isRoundStart("游戏已开始") ? 1 : 0);
        failures += check("round start-only 比赛开始", 1,
                UpgradeParser.isRoundStart("比赛开始！") ? 1 : 0);
        failures += check("round start ignores upcoming countdown", 0,
                UpgradeParser.isRoundStart("游戏即将开始") ? 1 : 0);
        failures += check("round start ignores purchase fail", 0,
                UpgradeParser.isRoundStart("经验不足，购买失败") ? 1 : 0);
        failures += check("round start ignores player chat", 0,
                UpgradeParser.isRoundStart("<Steve> 游戏开始") ? 1 : 0);
        failures += check("round start ignores click prompt", 0,
                UpgradeParser.isRoundStart("[点击这里开始游戏]") ? 1 : 0);
        failures += check("round start ignores match end", 0,
                UpgradeParser.isRoundStart("游戏结束！") ? 1 : 0);
        failures += check("round end 游戏失败", 1,
                UpgradeParser.isRoundEnd("游戏失败！") ? 1 : 0);
        failures += check("round end 你输了", 1,
                UpgradeParser.isRoundEnd("你输了") ? 1 : 0);
        failures += check("purchase failure is not round end", 0,
                UpgradeParser.isRoundEnd("经验不足，购买失败") ? 1 : 0);
        failures += check("bare 胜利 is not round end", 0,
                UpgradeParser.isRoundEnd("胜利") ? 1 : 0);
        failures += check("match end 游戏结束", 1,
                UpgradeParser.isMatchEnd("游戏结束！") ? 1 : 0);
        failures += check("match end team win", 1,
                UpgradeParser.isMatchEnd("红队获胜！") ? 1 : 0);
        failures += check("match end bare 胜利", 1,
                UpgradeParser.isMatchEnd("胜利!") ? 1 : 0);
        failures += check("match end ignores start", 0,
                UpgradeParser.isMatchEnd("游戏开始！") ? 1 : 0);
        failures += check("match end ignores purchase fail", 0,
                UpgradeParser.isMatchEnd("经验不足，购买失败") ? 1 : 0);
        failures += check("match end ignores player chat", 0,
                UpgradeParser.isMatchEnd("<Steve> 游戏结束") ? 1 : 0);
        failures += check("match end ignores Chinese server player chat", 0,
                UpgradeParser.isMatchEnd("[VIP]Steve > 红队胜利！") ? 1 : 0);
        failures += check("match end 比赛结束", 1,
                UpgradeParser.isMatchEnd("比赛结束！") ? 1 : 0);
        failures += check("match end 本场比赛已经结束", 1,
                UpgradeParser.isMatchEnd("本场比赛已经结束") ? 1 : 0);
        failures += check("match end 红队胜利", 1,
                UpgradeParser.isMatchEnd("红队胜利！") ? 1 : 0);
        failures += check("match end 你们赢了", 1,
                UpgradeParser.isMatchEnd("恭喜，你们赢了！") ? 1 : 0);
        failures += check("match end sentence with win phrase", 1,
                UpgradeParser.isMatchEnd("恭喜VIPXXXi所在的队伍获得了本局起床战争的胜利！") ? 1 : 0);
        failures += check("match end English win phrase", 1,
                UpgradeParser.isMatchEnd("Blue Team wins!") ? 1 : 0);
        failures += check("match end bare Victory", 1,
                UpgradeParser.isMatchEnd("Victory!") ? 1 : 0);
        failures += check("match end ignores victory cosmetic", 0,
                UpgradeParser.isMatchEnd("你购买了胜利特效") ? 1 : 0);
        failures += check("match end ignores victory condition", 0,
                UpgradeParser.isMatchEnd("获胜条件：摧毁所有敌人的床") ? 1 : 0);
        failures += check("match end ignores countdown hint", 0,
                UpgradeParser.isMatchEnd("游戏将在 5 秒后结束") ? 1 : 0);
        failures += check("victory own name", 1,
                UpgradeParser.isVictoryMessage("XXXi 获胜了", "XXXi") ? 1 : 0);
        failures += check("victory own name English", 1,
                UpgradeParser.isVictoryMessage("XXXi wins the duel!", "XXXi") ? 1 : 0);
        failures += check("victory self phrase", 1,
                UpgradeParser.isVictoryMessage("你赢了！", "XXXi") ? 1 : 0);
        failures += check("victory game phrase", 1,
                UpgradeParser.isVictoryMessage("游戏胜利", "XXXi") ? 1 : 0);
        failures += check("victory ignores other player", 0,
                UpgradeParser.isVictoryMessage("AYEAR 获胜了", "XXXi") ? 1 : 0);
        failures += check("victory ignores death message", 0,
                UpgradeParser.isVictoryMessage("Reboting 击杀了 XXXi", "XXXi") ? 1 : 0);
        failures += check("victory ignores loss", 0,
                UpgradeParser.isVictoryMessage("XXXi 输了", "XXXi") ? 1 : 0);
        failures += check("victory ignores player chat", 0,
                UpgradeParser.isVictoryMessage("<Steve> 我们赢了", "XXXi") ? 1 : 0);
        failures += check("victory winner label own", 1,
                UpgradeParser.isVictoryMessage("胜者 XXXi", "XXXi") ? 1 : 0);
        failures += check("victory winner label other", 0,
                UpgradeParser.isVictoryMessage("胜者 Zylowh", "XXXi") ? 1 : 0);
        failures += check("victory ignores loser label", 0,
                UpgradeParser.isVictoryMessage("败者 XXXi", "XXXi") ? 1 : 0);
        failures += check("roman 10", 10, UpgradeParser.toLevel("X"));
        failures += check("chinese 12", 12, UpgradeParser.toLevel("十二"));
        failures += check("unicode roman", 3,
                UpgradeParser.parseLevel("\u00a7a保护 \u2162", UpgradeParser.Type.PROTECTION));
        failures += check("full width digit", 2,
                UpgradeParser.parseLevel("\u00a7a保护 \uff12", UpgradeParser.Type.PROTECTION));
        failures += check("luohua protection 1", 1,
                UpgradeParser.parseLevel("\u00a7bSteve购买精致护甲", UpgradeParser.Type.PROTECTION));
        failures += check("luohua protection 2", 2,
                UpgradeParser.parseLevel("\u00a7bSteve购买了高级护甲", UpgradeParser.Type.PROTECTION));
        failures += check("luohua protection 3", 3,
                UpgradeParser.parseLevel("\u00a7bxxx购买特级护甲", UpgradeParser.Type.PROTECTION));
        failures += check("luohua protection 4", 4,
                UpgradeParser.parseLevel("\u00a7bxxx购买无敌护甲", UpgradeParser.Type.PROTECTION));
        failures += check("luohua sharpness 1", 1,
                UpgradeParser.parseLevel("\u00a7bxxx购买磨刀石", UpgradeParser.Type.SHARPNESS));
        failures += check("luohua mining 1", 1,
                UpgradeParser.parseLevel("\u00a7bxxx购买疯狂矿工", UpgradeParser.Type.MINING));
        failures += check("luohua mining 2", 2,
                UpgradeParser.parseLevel("\u00a7bxxx购买了癫狂矿工", UpgradeParser.Type.MINING));
        failures += check("luohua mining alias not protection", -1,
                UpgradeParser.parseLevel("\u00a7bxxx购买疯狂矿工", UpgradeParser.Type.PROTECTION));
        failures += check("luohua forge 1", 1,
                UpgradeParser.parseLevel("\u00a7bxxx购买铁熔炉", UpgradeParser.Type.FORGE));
        failures += check("luohua forge 2", 2,
                UpgradeParser.parseLevel("\u00a7bxxx购买了黄金熔炉", UpgradeParser.Type.FORGE));
        failures += check("luohua forge 3", 3,
                UpgradeParser.parseLevel("\u00a7bxxx购买钻石熔炉", UpgradeParser.Type.FORGE));
        failures += check("luohua forge 4", 4,
                UpgradeParser.parseLevel("\u00a7bxxx购买至尊熔炉", UpgradeParser.Type.FORGE));
        failures += check("luohua alias ignored for mining", -1,
                UpgradeParser.parseLevel("\u00a7bxxx购买精致护甲", UpgradeParser.Type.MINING));
        failures += check("mining ignores pickaxe efficiency", -1,
                UpgradeParser.parseLevel("挖掘稿 效率 I", UpgradeParser.Type.MINING));
        failures += check("mining ignores bare pickaxe tier", -1,
                UpgradeParser.parseLevel("挖掘稿 I", UpgradeParser.Type.MINING));
        failures += check("mining ignores english efficiency", -1,
                UpgradeParser.parseLevel("Mining Pickaxe Efficiency I", UpgradeParser.Type.MINING));
        failures += check("mining ignores buff grant", -1,
                UpgradeParser.parseLevel("你获得了急迫 I", UpgradeParser.Type.MINING));
        failures += check("mining ignores bare effect line", -1,
                UpgradeParser.parseLevel("急迫 I", UpgradeParser.Type.MINING));
        failures += check("mining accepts team upgrade", 2,
                UpgradeParser.parseLevel("队伍升级：挖掘加速 II", UpgradeParser.Type.MINING));
        failures += check("mining rejects failed purchase", -1,
                UpgradeParser.parseLevel("购买疯狂矿工失败", UpgradeParser.Type.MINING));
        failures += check("mining ignores fatigue trap purchase", -1,
                UpgradeParser.parseLevel("队友购买了挖掘疲劳陷阱", UpgradeParser.Type.MINING));
        failures += check("mining ignores fatigue trap wording", -1,
                UpgradeParser.parseLevel("队伍已升级 挖掘疲劳陷阱", UpgradeParser.Type.MINING));
        failures += check("mining fatigue trap is not upgrade text", 0,
                UpgradeParser.isMiningUpgradeText("队友购买了挖掘疲劳陷阱") ? 1 : 0);
        failures += check("mining ignores english fatigue trap", -1,
                UpgradeParser.parseLevel("Your team purchased Mining Fatigue Trap", UpgradeParser.Type.MINING));
        System.out.println("[info] scoreboard line = "
                + UpgradeParser.parseLevel("\u00a7e保护: \u00a7b\u00a7lIII", UpgradeParser.Type.PROTECTION));
        return failures;
    }

    private static int aliasTests() {
        int failures = 0;
        File testDir = new File(System.getProperty("java.io.tmpdir"),
                "bwih-aliases-" + System.nanoTime());
        testDir.mkdirs();
        File aliasFile = new File(testDir, "aliases.txt");
        UpgradeAliases.load(aliasFile);
        try {
            failures += check("alias starts empty", 1, UpgradeAliases.isEmpty() ? 1 : 0);

            failures += check("alias add auto result", 1,
                    UpgradeAliases.add(UpgradeParser.Type.PROTECTION, "圣盾", 0)
                            == UpgradeAliases.AddResult.ADDED ? 1 : 0);
            failures += check("alias auto parses roman level", 3,
                    UpgradeParser.parseLevel("\u00a7a队伍升级：圣盾 III", UpgradeParser.Type.PROTECTION));
            failures += check("alias auto keyword match", 1,
                    UpgradeParser.containsKeyword("队伍解锁了圣盾", UpgradeParser.Type.PROTECTION) ? 1 : 0);
            failures += check("alias color codes stripped", 1,
                    "圣盾".equals(UpgradeAliases.normalizeAliasText("\u00a7a 圣盾 ")) ? 1 : 0);

            failures += check("alias add fixed result", 1,
                    UpgradeAliases.add(UpgradeParser.Type.PROTECTION, "铁壁核心", 2)
                            == UpgradeAliases.AddResult.ADDED ? 1 : 0);
            failures += check("alias fixed ignores number absence", 2,
                    UpgradeParser.parseLevel("xxx购买了铁壁核心", UpgradeParser.Type.PROTECTION));
            failures += check("alias fixed wrong type ignored", -1,
                    UpgradeParser.parseLevel("xxx购买了铁壁核心", UpgradeParser.Type.MINING));

            UpgradeAliases.add(UpgradeParser.Type.PROTECTION, "护盾", 1);
            UpgradeAliases.add(UpgradeParser.Type.PROTECTION, "超级护盾", 3);
            failures += check("alias fixed longest match wins", 3,
                    UpgradeParser.parseLevel("队伍解锁了超级护盾", UpgradeParser.Type.PROTECTION));

            failures += check("alias add english auto", 1,
                    UpgradeAliases.add(UpgradeParser.Type.SHARPNESS, "Aegis Blade", 0)
                            == UpgradeAliases.AddResult.ADDED ? 1 : 0);
            failures += check("alias english case insensitive", 2,
                    UpgradeParser.parseLevel("Your team upgraded aegis blade II", UpgradeParser.Type.SHARPNESS));
            int beforeUpdate = UpgradeAliases.all().size();
            failures += check("alias update result", 1,
                    UpgradeAliases.add(UpgradeParser.Type.SHARPNESS, "AEGIS BLADE", 3)
                            == UpgradeAliases.AddResult.UPDATED ? 1 : 0);
            failures += check("alias update no duplicate", 1,
                    UpgradeAliases.all().size() == beforeUpdate ? 1 : 0);
            failures += check("alias updated fixed level", 3,
                    UpgradeParser.parseLevel("Your team upgraded Aegis Blade", UpgradeParser.Type.SHARPNESS));

            failures += check("alias replace rename result", 1,
                    UpgradeAliases.replace(UpgradeParser.Type.PROTECTION, "铁壁核心",
                            UpgradeParser.Type.PROTECTION, "铁壁核心改", 4)
                            == UpgradeAliases.AddResult.UPDATED ? 1 : 0);
            failures += check("alias replace new name parses", 4,
                    UpgradeParser.parseLevel("队伍解锁了铁壁核心改", UpgradeParser.Type.PROTECTION));
            failures += check("alias replace old name removed", -1,
                    UpgradeParser.parseLevel("队伍解锁了铁壁核心", UpgradeParser.Type.PROTECTION));
            failures += check("alias replace keeps count", beforeUpdate,
                    UpgradeAliases.all().size());

            failures += check("alias validation empty", 1,
                    UpgradeAliases.add(UpgradeParser.Type.FORGE, "   ", 0)
                            == UpgradeAliases.AddResult.EMPTY ? 1 : 0);
            failures += check("alias validation short", 1,
                    UpgradeAliases.add(UpgradeParser.Type.FORGE, "炉", 0)
                            == UpgradeAliases.AddResult.TOO_SHORT ? 1 : 0);
            failures += check("alias validation long", 1,
                    UpgradeAliases.add(UpgradeParser.Type.FORGE, "123456789012345678901234567890123", 0)
                            == UpgradeAliases.AddResult.TOO_LONG ? 1 : 0);
            failures += check("alias validation delimiter", 1,
                    UpgradeAliases.add(UpgradeParser.Type.FORGE, "bad=alias", 0)
                            == UpgradeAliases.AddResult.INVALID_CHAR ? 1 : 0);
            failures += check("alias validation level", 1,
                    UpgradeAliases.add(UpgradeParser.Type.FORGE, "炉心", 21)
                            == UpgradeAliases.AddResult.INVALID_LEVEL ? 1 : 0);

            // Mining: custom aliases are explicit evidence, but failures/traps stay ignored.
            UpgradeAliases.add(UpgradeParser.Type.MINING, "矿工核心", 1);
            UpgradeAliases.add(UpgradeParser.Type.MINING, "深掘", 0);
            failures += check("alias mining fixed parse", 1,
                    UpgradeParser.parseLevel("Steve购买了矿工核心", UpgradeParser.Type.MINING));
            failures += check("alias mining auto parse", 2,
                    UpgradeParser.parseLevel("队伍升级：深掘 II", UpgradeParser.Type.MINING));
            failures += check("alias mining evidence", 1,
                    UpgradeParser.isMiningUpgradeText("Steve购买了矿工核心") ? 1 : 0);
            failures += check("alias mining grant evidence", 1,
                    UpgradeParser.isMiningUpgradeText("你获得了矿工核心") ? 1 : 0);
            failures += check("alias mining failure rejected", -1,
                    UpgradeParser.parseLevel("Steve购买矿工核心失败", UpgradeParser.Type.MINING));
            failures += check("alias mining fatigue still rejected", -1,
                    UpgradeParser.parseLevel("队友购买了挖掘疲劳陷阱", UpgradeParser.Type.MINING));
            failures += check("alias mining bare effect still rejected", -1,
                    UpgradeParser.parseLevel("急迫 I", UpgradeParser.Type.MINING));

            // Tracker integration: level, +1 fallback, failures and scoreboard evidence.
            UpgradeTracker.reset();
            new UpgradeTracker().apply("\u00a7a队伍升级：圣盾 III", true);
            failures += check("alias tracker chat level", 3,
                    UpgradeTracker.raw(UpgradeParser.Type.PROTECTION));
            new UpgradeTracker().apply("购买圣盾失败", true);
            failures += check("alias tracker failure ignored", 3,
                    UpgradeTracker.raw(UpgradeParser.Type.PROTECTION));
            new UpgradeTracker().apply("Your team upgrade failed: 圣盾 III", true);
            failures += check("alias tracker english failure ignored", 3,
                    UpgradeTracker.raw(UpgradeParser.Type.PROTECTION));
            failures += check("alias failure wording rejected", -1,
                    UpgradeParser.parseLevel("Not enough coins to unlock 圣盾 III", UpgradeParser.Type.PROTECTION));

            UpgradeAliases.add(UpgradeParser.Type.PROTECTION, "守护纹章", 0);
            UpgradeTracker.reset();
            new UpgradeTracker().apply("队伍解锁了守护纹章", true);
            failures += check("alias tracker auto +1", 1,
                    UpgradeTracker.raw(UpgradeParser.Type.PROTECTION));
            new UpgradeTracker().apply("队伍解锁了守护纹章", true);
            failures += check("alias tracker auto +1 again", 2,
                    UpgradeTracker.raw(UpgradeParser.Type.PROTECTION));

            UpgradeTracker.reset();
            new UpgradeTracker().apply("Steve购买了矿工核心", true);
            failures += check("alias tracker mining chat", 1,
                    UpgradeTracker.raw(UpgradeParser.Type.MINING));
            new UpgradeTracker().apply("Steve购买矿工核心失败", true);
            failures += check("alias tracker mining failure ignored", 1,
                    UpgradeTracker.raw(UpgradeParser.Type.MINING));
            UpgradeTracker.reset();
            new UpgradeTracker().apply("矿工核心", false);
            failures += check("alias tracker mining scoreboard", 1,
                    UpgradeTracker.raw(UpgradeParser.Type.MINING));
            UpgradeTracker.reset();
            new UpgradeTracker().apply("队伍升级：深掘 II", true);
            failures += check("alias tracker mining auto level", 2,
                    UpgradeTracker.raw(UpgradeParser.Type.MINING));

            // Persistence: reload from disk, then remove / clear.
            UpgradeAliases.add(UpgradeParser.Type.FORGE, "星火熔炉", 3);
            int savedCount = UpgradeAliases.all().size();
            UpgradeAliases.load(aliasFile);
            failures += check("alias reload count", savedCount, UpgradeAliases.all().size());
            failures += check("alias reload parse", 3,
                    UpgradeParser.parseLevel("xxx购买了星火熔炉", UpgradeParser.Type.FORGE));
            failures += check("alias remove result", 1,
                    UpgradeAliases.remove(UpgradeParser.Type.FORGE, "星火熔炉")
                            == UpgradeAliases.RemoveResult.REMOVED ? 1 : 0);
            failures += check("alias remove missing", 1,
                    UpgradeAliases.remove(UpgradeParser.Type.FORGE, "星火熔炉")
                            == UpgradeAliases.RemoveResult.NOT_FOUND ? 1 : 0);
            failures += check("alias removed no longer parses", -1,
                    UpgradeParser.parseLevel("xxx购买了星火熔炉", UpgradeParser.Type.FORGE));
            int cleared = UpgradeAliases.clearAll();
            failures += check("alias clear count", savedCount - 1, cleared);
            failures += check("alias clear empties snapshot", 1,
                    UpgradeAliases.isEmpty() ? 1 : 0);

            UpgradeAliases.ImportResult imported = UpgradeAliases.importText(
                    "# exported aliases\r\n"
                            + "protection=新护甲|4\r\n"
                            + "sharpness=新锋刃|2\r\n"
                            + "not a valid line\r\n"
                            + "mining=深掘\r\n"
                            + "mining=深掘|3\r\n");
            failures += check("alias import added", 3, imported.added);
            failures += check("alias import updated", 1, imported.updated);
            failures += check("alias import ignored", 1, imported.ignored);
            failures += check("alias import fixed parse", 4,
                    UpgradeParser.parseLevel("xxx购买了新护甲", UpgradeParser.Type.PROTECTION));
            failures += check("alias import duplicate update", 3,
                    UpgradeParser.parseLevel("xxx购买了深掘", UpgradeParser.Type.MINING));
            String exported = UpgradeAliases.exportText();
            failures += check("alias export line count", 3, exported.split("\\r\\n").length);
            failures += check("alias export format", 1,
                    exported.contains("protection=新护甲|4")
                            && exported.contains("mining=深掘|3") ? 1 : 0);
            failures += check("alias replace rename type", 1,
                    UpgradeAliases.replace(UpgradeParser.Type.MINING, "深掘",
                            UpgradeParser.Type.FORGE, "新熔炉", 5)
                            == UpgradeAliases.AddResult.UPDATED ? 1 : 0);
            failures += check("alias replace old type removed", -1,
                    UpgradeParser.parseLevel("xxx购买了深掘", UpgradeParser.Type.MINING));
            failures += check("alias replace new type parses", 5,
                    UpgradeParser.parseLevel("xxx购买了新熔炉", UpgradeParser.Type.FORGE));
            failures += check("alias replace type keeps count", 3,
                    UpgradeAliases.all().size());
        } finally {
            UpgradeAliases.load(null);
            UpgradeTracker.reset();
            deleteTree(testDir);
        }
        return failures;
    }

    private static void deleteTree(File file) {
        if (file == null) {
            return;
        }
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (int i = 0; i < children.length; i++) {
                    deleteTree(children[i]);
                }
            }
        }
        file.delete();
    }

    private static int combatTests() {
        int failures = 0;
        List<CombatEvent> events = new ArrayList<CombatEvent>();
        events.add(melee(1000L, "Steve", 4.0F));
        events.add(melee(1500L, "Steve", 4.0F));
        events.add(melee(2000L, "Steve", 4.0F));
        events.add(new CombatEvent(2100L, null, 5.0F, 8.0F, 3.0F, -1.0D,
                CombatEvent.Source.ARROW, ""));
        events.add(melee(3000L, "Steve", 4.0F));

        CombatStats.Combo combo = CombatStats.longestMeleeCombo(events, 0L, 4000L);
        failures += check("combo attacker", 1, combo != null && "Steve".equals(combo.attacker) ? 1 : 0);
        failures += check("combo hits", 3, combo == null ? -1 : combo.hits);
        failures += check("combo duration", 1000, combo == null ? -1 : (int) combo.durationMs);
        failures += checkFloat("combo damage", 12.0F, combo == null ? -1.0F : combo.damage);
        failures += check("combo first index", 0, combo == null ? -1 : combo.firstIndex);
        failures += check("combo last index", 2, combo == null ? -1 : combo.lastIndex);
        List<CombatEvent> listEvents = new ArrayList<CombatEvent>();
        listEvents.add(melee(1000L, "Steve", 4.0F));
        listEvents.add(melee(1500L, "Steve", 4.0F));
        listEvents.add(melee(2000L, "Steve", 4.0F));
        listEvents.add(melee(2200L, "Alex", 5.0F));
        listEvents.add(melee(2500L, "Steve", 4.0F));
        CombatStats.Combo listCombo = CombatStats.longestMeleeCombo(listEvents, 0L, 4000L);
        List<String> damageLines = CombatReport.hitLines(listEvents, 0L, 4000L, listCombo, null);
        StringBuilder joinedBuilder = new StringBuilder();
        for (int i = 0; i < damageLines.size(); i++) {
            if (i > 0) {
                joinedBuilder.append('\n');
            }
            joinedBuilder.append(damageLines.get(i));
        }
        String damageList = joinedBuilder.toString();
        failures += check("hit list line per attacker", 3, damageLines.size());
        failures += check("hit list underline count", 3, damageList.split("\u00a7n\u00a7c", -1).length - 1);
        failures += check("hit list uses arrows", 1, damageList.contains("\u00a78 \u2192 ") ? 1 : 0);

        List<String> detailLines = CombatReport.detailedHitLines(listEvents, 0L, 4000L, 4000L, listCombo, null);
        StringBuilder detailBuilder = new StringBuilder();
        for (int i = 0; i < detailLines.size(); i++) {
            detailBuilder.append(detailLines.get(i));
        }
        String detailList = detailBuilder.toString();
        failures += check("detail hit line per hit", 5, detailLines.size());
        failures += check("detail hit lines populated", 1, detailList.length() > 0 ? 1 : 0);

        List<CombatEvent> many = new ArrayList<CombatEvent>();
        for (int i = 0; i < 20; i++) {
            many.add(melee(1000L + i * 500L, "Steve", 1.0F));
        }
        List<String> wrapped = CombatReport.hitLines(many, 0L, 20000L, null, null);
        failures += check("hit list wraps long group", 1, wrapped.size() > 1 ? 1 : 0);
        failures += check("page count empty", 1, CombatReport.pageCount(0));
        failures += check("page count exact", 1, CombatReport.pageCount(12));
        failures += check("page count overflow", 2, CombatReport.pageCount(13));
        failures += check("page count many", 3, CombatReport.pageCount(26));
        failures += check("clamp page low", 1, CombatReport.clampPage(0, 26));
        failures += check("clamp page mid", 2, CombatReport.clampPage(2, 26));
        failures += check("clamp page high", 3, CombatReport.clampPage(99, 26));
        List<String> compactEnd = CombatReport.hitLines(listEvents, 0L, 4000L, listCombo, null, 8.3F);
        failures += check("compact end marker appended", damageLines.size() + 1, compactEnd.size());
        List<String> detailed = CombatReport.detailedHitLines(listEvents, 0L, 4000L, 4000L, listCombo, null);
        List<String> detailedEnd = CombatReport.detailedHitLines(listEvents, 0L, 4000L, 4000L, listCombo, null, 8.3F);
        failures += check("detailed end marker appended", detailed.size() + 1, detailedEnd.size());
        failures += check("observed lethal adds no end marker", detailed.size(),
                CombatReport.detailedHitLines(listEvents, 0L, 4000L, 4000L, listCombo, null, -1.0F).size());
        List<String> detailMany = CombatReport.detailedHitLines(many, 0L, 20000L, 20000L, null, null);
        failures += check("detail caps recent hits", 13, detailMany.size());

        Map<String, CombatStats.Totals> reportTotals = new HashMap<String, CombatStats.Totals>();
        CombatStats.Totals steveTotal = new CombatStats.Totals();
        steveTotal.damage = 10.0F;
        reportTotals.put("Steve", steveTotal);
        CombatStats.Totals alexTotal = new CombatStats.Totals();
        alexTotal.damage = 5.0F;
        reportTotals.put("Alex", alexTotal);
        List<String> totalLines = CombatReport.totalLines(reportTotals);
        failures += check("total lines per attacker", 2, totalLines.size());

        List<CombatEvent> boundary = new ArrayList<CombatEvent>();
        boundary.add(melee(0L, "Steve", 4.0F));
        boundary.add(melee(650L, "Steve", 4.0F));
        boundary.add(melee(1301L, "Steve", 4.0F));
        CombatStats.Combo edge = CombatStats.longestMeleeCombo(boundary, 0L, 2000L);
        failures += check("combo gap boundary", 2, edge == null ? -1 : edge.hits);

        List<CombatEvent> mixed = new ArrayList<CombatEvent>();
        mixed.add(melee(1000L, "Steve", 4.0F));
        mixed.add(melee(1200L, "Alex", 3.0F));
        mixed.add(melee(1500L, "Steve", 4.0F));
        CombatStats.Combo mixedBest = CombatStats.longestMeleeCombo(mixed, 0L, 2000L);
        failures += check("mixed combo attacker", 1,
                mixedBest != null && "Steve".equals(mixedBest.attacker) ? 1 : 0);
        failures += check("mixed combo interrupted", 1, mixedBest == null ? -1 : mixedBest.hits);

        List<CombatEvent> uninterrupted = new ArrayList<CombatEvent>();
        uninterrupted.add(melee(1000L, "Steve", 4.0F));
        uninterrupted.add(melee(1500L, "Steve", 4.0F));
        CombatStats.Combo two = CombatStats.longestMeleeCombo(uninterrupted, 0L, 2000L);
        failures += check("uninterrupted combo", 2, two == null ? -1 : two.hits);

        failures += check("window hits", 2, CombatStats.hitsInWindow(events, 1900L, 2500L));
        failures += checkFloat("window damage", 9.0F, CombatStats.damageInWindow(events, 1900L, 2500L));

        List<CombatStats.Tally> tallies = CombatStats.tallies(events, 0L, 4000L);
        failures += check("tally rows", 1, tallies.size());
        failures += check("tally first name", 1, "Steve".equals(tallies.get(0).name) ? 1 : 0);
        failures += check("tally hits", 4, tallies.get(0).hits);
        failures += checkFloat("tally damage", 16.0F, tallies.get(0).damage);
        failures += check("tally longest combo", 3, tallies.get(0).longestCombo);

        List<CombatStats.SourceTally> typeTallies = CombatStats.sourceTallies(events, 0L, 4000L);
        failures += check("source tally rows", 2, typeTallies.size());
        failures += check("source tally top melee", 1,
                typeTallies.get(0).source == CombatEvent.Source.MELEE ? 1 : 0);
        failures += check("source tally melee hits", 4, typeTallies.get(0).hits);
        failures += checkFloat("source tally melee damage", 16.0F, typeTallies.get(0).damage);
        failures += check("source tally arrow source", 1,
                typeTallies.get(1).source == CombatEvent.Source.ARROW ? 1 : 0);
        failures += check("source tally arrow hits", 1, typeTallies.get(1).hits);
        failures += checkFloat("source tally arrow damage", 5.0F, typeTallies.get(1).damage);
        failures += check("strip color codes", 1,
                "abc".equals(CombatReport.stripColors("\u00a7aab\u00a7lc")) ? 1 : 0);
        failures += check("public sanitize strips colors", 1,
                "A B C".equals(CombatReport.sanitizePublicLine("\u00a7cA\u00a7r\nB\tC")) ? 1 : 0);
        failures += check("public sanitize escapes leading slash", 1,
                " /bwih log".equals(CombatReport.sanitizePublicLine("/bwih log")) ? 1 : 0);
        StringBuilder longLine = new StringBuilder();
        for (int i = 0; i < 150; i++) {
            longLine.append('x');
        }
        String capped = CombatReport.sanitizePublicLine(longLine.toString());
        failures += check("public sanitize caps length", CombatReport.PUBLIC_CHAT_LIMIT, capped.length());
        failures += check("public sanitize ends ellipsis", 1, capped.endsWith("\u2026") ? 1 : 0);
        StringBuilder longSources = new StringBuilder("\u6765\u6e90 ");
        for (int i = 0; i < 40; i++) {
            longSources.append('A');
        }
        longSources.append(", ");
        for (int i = 0; i < 40; i++) {
            longSources.append('B');
        }
        StringBuilder longTypes = new StringBuilder("\u7c7b\u578b ");
        for (int i = 0; i < 30; i++) {
            longTypes.append('C');
        }
        longTypes.append(", ");
        for (int i = 0; i < 10; i++) {
            longTypes.append('D');
        }
        String compact = CombatReport.assemblePublicCompact("[Combat]", "16 hits 24.1 dmg 8.0s max 5.0 3.0/s",
                longSources.toString(), longTypes.toString());
        failures += check("public compact within limit", 1,
                compact.length() <= CombatReport.PUBLIC_CHAT_LIMIT ? 1 : 0);
        failures += check("public compact keeps both sections", 1,
                compact.contains("\u6765\u6e90") && compact.contains("\u7c7b\u578b") ? 1 : 0);
        failures += check("public compact marks clipping", 1,
                compact.indexOf('\u2026') >= 0 ? 1 : 0);
        failures += check("send prefix trim", 1,
                "!".equals(HudConfig.normalizeSendPrefix("  !  ")) ? 1 : 0);
        failures += check("send prefix strips control", 1,
                "!!".equals(HudConfig.normalizeSendPrefix(" !\u0001! ")) ? 1 : 0);
        StringBuilder longPrefix = new StringBuilder();
        for (int i = 0; i < 30; i++) {
            longPrefix.append('!');
        }
        failures += check("send prefix caps length", HudConfig.MAX_SEND_PREFIX_LENGTH,
                HudConfig.normalizeSendPrefix(longPrefix.toString()).length());
        failures += check("public send text no prefix", 1,
                "hello".equals(CombatReport.publicSendText("", "hello")) ? 1 : 0);
        failures += check("public send text prefix", 1,
                "!hello".equals(CombatReport.publicSendText(" ! ", "hello")) ? 1 : 0);
        String prefixedLong = CombatReport.publicSendText("!", longLine.toString());
        failures += check("public send text caps prefixed length", CombatReport.PUBLIC_CHAT_LIMIT,
                prefixedLong.length());
        failures += check("public send text prefixed ellipsis", 1,
                prefixedLong.startsWith("!") && prefixedLong.endsWith("\u2026") ? 1 : 0);

        CombatStats.Overview overview = CombatStats.overview(events, 0L, 4000L);
        failures += check("overview hits", 5, overview == null ? -1 : overview.hits);
        failures += checkFloat("overview damage", 21.0F, overview == null ? -1.0F : overview.damage);
        failures += checkFloat("overview max hit", 5.0F, overview == null ? -1.0F : overview.maxHit);
        failures += check("overview duration", 3000, overview == null ? -1 : (int) overview.durationMs);
        failures += checkFloat("overview dps", 7.0F, overview == null ? -1.0F : overview.dps);
        CombatStats.Overview windowOverview = CombatStats.overview(events, 1900L, 2500L);
        failures += check("window overview hits", 2, windowOverview == null ? -1 : windowOverview.hits);
        failures += check("window overview duration", 500, windowOverview == null ? -1 : (int) windowOverview.durationMs);
        failures += checkFloat("window overview dps", 18.0F, windowOverview == null ? -1.0F : windowOverview.dps);
        failures += check("empty overview is null", 1,
                CombatStats.overview(events, 5000L, 6000L) == null ? 1 : 0);

        Map<String, CombatStats.Totals> totals = new HashMap<String, CombatStats.Totals>();
        for (int i = 0; i < events.size(); i++) {
            CombatStats.add(totals, events.get(i));
        }
        failures += check("session hits", 4, totals.get("Steve").hits);
        failures += check("session longest combo", 3, totals.get("Steve").longestCombo);
        failures += checkFloat("session damage", 21.0F, CombatStats.totalDamage(totals));
        failures += check("session total hits", events.size(), CombatStats.totalHits(totals));
        failures += checkFloat("session unknown bucket", 0.0F,
                CombatStats.bucketDamage(totals, CombatStats.KEY_UNKNOWN));
        failures += checkFloat("session arrow bucket", 5.0F,
                CombatStats.bucketDamage(totals, CombatStats.KEY_SOURCE_PREFIX + "arrow"));
        failures += check("projectile uses own bucket", 1,
                (CombatStats.KEY_SOURCE_PREFIX + "arrow").equals(CombatStats.keyOf(events.get(3))) ? 1 : 0);
        failures += check("bucket key detected", 1, CombatStats.isBucketKey("#source.arrow") ? 1 : 0);
        failures += check("player key is not bucket", 0, CombatStats.isBucketKey("Steve") ? 1 : 0);
        failures += check("sorted totals skips buckets", 1, CombatStats.sortedTotals(totals).size());

        failures += check("absorption expiry ignored", 1,
                DamageTracker.isAbsorptionExpiry(20.0F, 4.0F, 20.0F, 0.0F, false) ? 1 : 0);
        failures += check("absorption expiry with regen ignored", 1,
                DamageTracker.isAbsorptionExpiry(19.0F, 4.0F, 20.0F, 0.0F, false) ? 1 : 0);
        failures += check("absorption damage counted", 0,
                DamageTracker.isAbsorptionExpiry(20.0F, 4.0F, 20.0F, 0.0F, true) ? 1 : 0);
        failures += check("health damage not expiry", 0,
                DamageTracker.isAbsorptionExpiry(20.0F, 4.0F, 16.0F, 0.0F, false) ? 1 : 0);
        failures += check("no absorption drop", 0,
                DamageTracker.isAbsorptionExpiry(20.0F, 4.0F, 20.0F, 4.0F, false) ? 1 : 0);

        failures += check("respawn heal from low", 1,
                DamageTracker.isRespawnHeal(0.6F, 20.0F, 20.0F) ? 1 : 0);
        failures += check("respawn heal from half", 1,
                DamageTracker.isRespawnHeal(10.0F, 20.0F, 20.0F) ? 1 : 0);
        failures += check("potion heal is not respawn", 0,
                DamageTracker.isRespawnHeal(11.5F, 20.0F, 20.0F) ? 1 : 0);
        failures += check("partial heal is not respawn", 0,
                DamageTracker.isRespawnHeal(6.0F, 14.0F, 20.0F) ? 1 : 0);
        failures += check("already full is not respawn", 0,
                DamageTracker.isRespawnHeal(20.0F, 20.0F, 20.0F) ? 1 : 0);

        failures += checkFloat("score clean melee", 7.2F,
                AttackerResolver.score(true, 0.3F, 3.0D, 0.9D, true, 0.7D));
        failures += checkFloat("score blocked melee", 3.6F,
                AttackerResolver.score(true, 0.3F, 3.0D, 0.9D, false, -1.0D));
        failures += check("blocked score rejected", 1,
                AttackerResolver.score(true, 0.3F, 3.0D, 0.9D, false, -1.0D) < AttackerResolver.MIN_SCORE ? 1 : 0);

        List<AttackerResolver.Candidate> candidates = new ArrayList<AttackerResolver.Candidate>();
        candidates.add(new AttackerResolver.Candidate("Steve", 3.0D, 6.5F, "Diamond Sword"));
        AttackerResolver.Candidate single = AttackerResolver.pick(candidates);
        failures += check("pick single", 1, single != null && "Steve".equals(single.name) ? 1 : 0);
        candidates.add(new AttackerResolver.Candidate("Alex", 3.1D, 6.0F, "Iron Sword"));
        failures += check("pick ambiguous", 1, AttackerResolver.pick(candidates) == null ? 1 : 0);
        candidates.clear();
        candidates.add(new AttackerResolver.Candidate("Steve", 3.0D, 6.5F, ""));
        candidates.add(new AttackerResolver.Candidate("Alex", 3.1D, 5.0F, ""));
        AttackerResolver.Candidate clear = AttackerResolver.pick(candidates);
        failures += check("pick clear margin", 1, clear != null && "Steve".equals(clear.name) ? 1 : 0);
        candidates.clear();
        candidates.add(new AttackerResolver.Candidate("Steve", 4.6D, 4.7F, ""));
        failures += check("pick weak candidate", 1, AttackerResolver.pick(candidates) == null ? 1 : 0);

        failures += check("csv plain", 1, "plain".equals(CombatLog.escape("plain")) ? 1 : 0);
        failures += check("csv comma", 1, "\"a,b\"".equals(CombatLog.escape("a,b")) ? 1 : 0);
        failures += check("csv quote", 1, "\"a\"\"b\"".equals(CombatLog.escape("a\"b")) ? 1 : 0);
        failures += check("csv empty", 1, "".equals(CombatLog.escape("")) ? 1 : 0);

        System.out.println("[info] combo = " + (combo == null ? "null" : combo.attacker + " x" + combo.hits));
        return failures;
    }

    private static CombatEvent melee(long time, String attacker, float damage) {
        return new CombatEvent(time, attacker, damage, damage + 8.0F, 8.0F, 3.0D,
                CombatEvent.Source.MELEE, "Diamond Sword");
    }

    private static ItemStack namedStack(Item item, String name) {
        ItemStack stack = new ItemStack(item);
        stack.setStackDisplayName(name);
        return stack;
    }

    private static ItemStack enchanted(ItemStack stack, Enchantment enchantment, int level) {
        stack.addEnchantment(enchantment, level);
        return stack;
    }

    private static Enchantment enchantment(String name) {
        return Enchantment.getEnchantmentByLocation(name);
    }

    private static int check(String label, int expected, int actual) {
        boolean ok = expected == actual;
        System.out.println((ok ? "[ok]   " : "[FAIL] ") + label + ": expected " + expected + ", got " + actual);
        return ok ? 0 : 1;
    }

    private static int checkFloat(String label, float expected, float actual) {
        boolean ok = Math.abs(expected - actual) < 0.001F;
        System.out.println((ok ? "[ok]   " : "[FAIL] ") + label + ": expected " + expected + ", got " + actual);
        return ok ? 0 : 1;
    }
}
