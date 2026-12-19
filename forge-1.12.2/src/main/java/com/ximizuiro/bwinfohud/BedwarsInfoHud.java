package com.ximizuiro.bwinfohud;

import java.io.File;

import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import org.lwjgl.input.Keyboard;

/**
 * Bedwars Info HUD - client side only.
 *
 * Shows the team protection tier, the sharpness tier of the held sword and,
 * once detected, the mining and forge tiers. The tiers come from the actual
 * item enchantments when the server sends them, otherwise from the team
 * upgrade messages in chat and the sidebar scoreboard.
 */
@Mod(modid = BedwarsInfoHud.MODID, name = BedwarsInfoHud.NAME, version = BedwarsInfoHud.VERSION,
        clientSideOnly = true, acceptedMinecraftVersions = "[1.12.2]",
        guiFactory = "com.ximizuiro.bwinfohud.GuiFactory")
public class BedwarsInfoHud {

    public static final String MODID = "bwinfohud";
    public static final String NAME = "Bedwars Info HUD";
    public static final String VERSION = "2.3.0-beta2";

    @Mod.Instance(MODID)
    public static BedwarsInfoHud instance;

    public static HudConfig config;
    public static KeyBinding keyToggle;
    public static KeyBinding keySettings;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        config = new HudConfig(new Configuration(event.getSuggestedConfigurationFile()));
        UpgradeAliases.load(new File(event.getModConfigurationDirectory(), "bwinfohud/aliases.txt"));
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        keyToggle = new KeyBinding("key.bwinfohud.toggle", Keyboard.KEY_NONE, "key.categories.bwinfohud");
        keySettings = new KeyBinding("key.bwinfohud.settings", Keyboard.KEY_H, "key.categories.bwinfohud");
        ClientRegistry.registerKeyBinding(keyToggle);
        ClientRegistry.registerKeyBinding(keySettings);

        MinecraftForge.EVENT_BUS.register(new HudRenderer());
        MinecraftForge.EVENT_BUS.register(new UpgradeTracker());
        MinecraftForge.EVENT_BUS.register(new DamageTracker.ConnectionWatcher());
        new DamageTracker();
        DamageTracker.syncRegistration();

        // Client commands are best effort: some clients do not wire the handler.
        try {
            ClientCommandHandler.instance.registerCommand(new CommandBwih());
        } catch (Throwable ignored) {
            // HUD still works, only /bwih is unavailable.
        }
    }
}
