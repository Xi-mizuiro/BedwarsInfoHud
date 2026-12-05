package com.ximizuiro.bwinfohud;

import com.google.common.collect.Multimap;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads protection / sharpness levels from an ItemStack.
 *
 * Primary source is the real NBT enchantment list (what vanilla and Hypixel send for
 * your own items). If a server keeps the enchantment server side and only writes it
 * into the item name / lore, the text is parsed as a fallback.
 */
public final class EnchantScanner {

    private static final Pattern PROTECTION_PATTERN =
            Pattern.compile("(?i)(?:protection|保护)\\s*[:\\-]?\\s*(IV|III|II|V|I|\\d+)");
    private static final Pattern SHARPNESS_PATTERN =
            Pattern.compile("(?i)(?:sharpness|锋利)\\s*[:\\-]?\\s*(IV|III|II|V|I|\\d+)");
    private static final Pattern COLOR_CODES = Pattern.compile("(?i)\u00a7[0-9a-fk-or]");

    /** Pre-1.9 sharpness adds a flat 1.25 damage per level. */
    public static final float SHARPNESS_DAMAGE_PER_LEVEL = 1.25F;

    private EnchantScanner() {
    }

    public static int protection(ItemStack stack) {
        if (stack == null) {
            return 0;
        }
        int level = EnchantmentHelper.getEnchantmentLevel(Enchantment.getEnchantmentByLocation("protection"), stack);
        if (level > 0) {
            return level;
        }
        return scan(textOf(stack), PROTECTION_PATTERN);
    }

    public static int sharpness(ItemStack stack) {
        if (stack == null) {
            return 0;
        }
        int level = EnchantmentHelper.getEnchantmentLevel(Enchantment.getEnchantmentByLocation("sharpness"), stack);
        if (level > 0) {
            return level;
        }
        return scan(textOf(stack), SHARPNESS_PATTERN);
    }

    /**
     * @return estimated attack damage including the sharpness bonus, or -1 when unknown.
     */
    public static float sharpenedDamage(ItemStack stack, int sharpnessLevel) {
        float base = attackDamage(stack);
        if (base <= 0.0F) {
            return -1.0F;
        }
        return base + SHARPNESS_DAMAGE_PER_LEVEL * Math.max(0, sharpnessLevel);
    }

    /**
     * Base attack damage of the item, read from its attribute modifiers.
     * In 1.12.2 the weapon modifier is 6.0 for a diamond sword (the player's
     * innate 1.0 is added by the combat code), so this returns the item part.
     */
    public static float attackDamage(ItemStack stack) {
        if (stack == null) {
            return -1.0F;
        }
        try {
            double damage = 0.0D;
            boolean found = false;
            Multimap<String, AttributeModifier> modifiers = stack.getAttributeModifiers(EntityEquipmentSlot.MAINHAND);
            String key = SharedMonsterAttributes.ATTACK_DAMAGE.getName();
            for (AttributeModifier modifier : modifiers.get(key)) {
                if (modifier.getOperation() == 0) {
                    damage += modifier.getAmount();
                    found = true;
                }
            }
            return found ? (float) damage : -1.0F;
        } catch (Throwable ignored) {
            return -1.0F;
        }
    }

    public static String cleanName(ItemStack stack) {
        if (stack == null) {
            return null;
        }
        String name = rawName(stack);
        if (name == null) {
            return null;
        }
        return COLOR_CODES.matcher(name).replaceAll("").trim();
    }

    /**
     * Reads the custom name straight from NBT first: it never touches the localization
     * table and keeps working for servers that send unusual display names.
     */
    private static String rawName(ItemStack stack) {
        NBTTagCompound tag = stack.getTagCompound();
        if (tag != null && tag.hasKey("display", 10)) {
            NBTTagCompound display = tag.getCompoundTag("display");
            if (display.hasKey("Name", 8)) {
                return display.getString("Name");
            }
        }
        try {
            return stack.getDisplayName();
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static List<String> textOf(ItemStack stack) {
        List<String> lines = new ArrayList<String>();
        String name = rawName(stack);
        if (name != null) {
            lines.add(name);
        }
        NBTTagCompound tag = stack.getTagCompound();
        if (tag != null && tag.hasKey("display", 10)) {
            NBTTagCompound display = tag.getCompoundTag("display");
            if (display.hasKey("Lore", 9)) {
                NBTTagList lore = display.getTagList("Lore", 8);
                for (int i = 0; i < lore.tagCount(); i++) {
                    lines.add(lore.getStringTagAt(i));
                }
            }
        }
        return lines;
    }

    private static int scan(List<String> lines, Pattern pattern) {
        for (String line : lines) {
            Matcher matcher = pattern.matcher(COLOR_CODES.matcher(line).replaceAll(""));
            if (matcher.find()) {
                int level = toLevel(matcher.group(1));
                if (level > 0) {
                    return level;
                }
            }
        }
        return 0;
    }

    private static int toLevel(String raw) {
        if (raw == null) {
            return 0;
        }
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException ignored) {
            // fall through to roman numerals
        }
        String value = raw.toUpperCase();
        if ("I".equals(value)) {
            return 1;
        }
        if ("II".equals(value)) {
            return 2;
        }
        if ("III".equals(value)) {
            return 3;
        }
        if ("IV".equals(value)) {
            return 4;
        }
        if ("V".equals(value)) {
            return 5;
        }
        return 0;
    }
}
