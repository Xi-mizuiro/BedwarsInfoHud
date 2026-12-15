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
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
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
        failures += trackerTests();
        failures += layoutTests();
        failures += colorTests();
        failures += labelStyleTests();
        failures += languageTests();
        failures += animatorTests();
        failures += debugTests();
        failures += sliderTests();
        failures += anchorTests();

        System.out.println(failures == 0 ? "SMOKE TEST PASSED" : ("SMOKE TEST FAILED: " + failures));
        if (failures != 0) {
            System.exit(1);
        }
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
        failures += check("default vertical anchor id", 4, HudConfig.ANCHOR_DEFAULT_VERTICAL);
        failures += check("default vertical x", 625, HudConfig.DEFAULT_VERTICAL_OFFSET_X);
        failures += check("default vertical y", 295, HudConfig.DEFAULT_VERTICAL_OFFSET_Y);
        failures += check("default horizontal anchor id", 5, HudConfig.ANCHOR_DEFAULT_HORIZONTAL);
        failures += check("default horizontal x", 332, HudConfig.DEFAULT_HORIZONTAL_OFFSET_X);
        failures += check("default horizontal y", 352, HudConfig.DEFAULT_HORIZONTAL_OFFSET_Y);
        return failures;
    }

    private static int sliderTests() {
        int failures = 0;
        failures += checkFloat("scale clamp low", 0.3F, GuiScaleSlider.snapScale(0.2F));
        failures += checkFloat("scale clamp high", 3.0F, GuiScaleSlider.snapScale(4.2F));
        failures += checkFloat("scale round down", 1.0F, GuiScaleSlider.snapScale(1.04F));
        failures += checkFloat("scale round up", 1.1F, GuiScaleSlider.snapScale(1.06F));
        failures += checkFloat("scale exact", 2.0F, GuiScaleSlider.snapScale(2.0F));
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
                "bwinfohud.gui.reset",
                "bwinfohud.gui.reset.confirm",
                "bwinfohud.gui.done"
        };
        for (String key : required) {
            failures += check("English menu key " + key, 1, en.containsKey(key) ? 1 : 0);
        }

        // A language file can look complete while a translation silently drops
        // a %s placeholder, which would make the button throw at runtime.
        for (Map.Entry<String, String> entry : en.entrySet()) {
            String other = zh.get(entry.getKey());
            if (other != null) {
                failures += check("placeholder parity " + entry.getKey(),
                        placeholderCount(entry.getValue()), placeholderCount(other));
            }
        }
        return failures;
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
            if (value.charAt(i) == '%' && value.charAt(i + 1) == 's') {
                count++;
                i++;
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
        failures += check("round end 游戏失败", 1,
                UpgradeParser.isRoundEnd("游戏失败！") ? 1 : 0);
        failures += check("round end 你输了", 1,
                UpgradeParser.isRoundEnd("你输了") ? 1 : 0);
        failures += check("purchase failure is not round end", 0,
                UpgradeParser.isRoundEnd("经验不足，购买失败") ? 1 : 0);
        failures += check("bare 胜利 is not round end", 0,
                UpgradeParser.isRoundEnd("胜利") ? 1 : 0);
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
