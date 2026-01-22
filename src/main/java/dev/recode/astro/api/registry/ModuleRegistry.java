package dev.recode.astro.api.registry;

import dev.recode.astro.module.ModuleManager;


import dev.recode.astro.module.modules.client.*;
import dev.recode.astro.module.modules.combat.*;
import dev.recode.astro.module.modules.misc.*;



public class ModuleRegistry {
    private static ClickGuiModule clickGUIModule;

    public static void registerModules() {
        ModuleManager manager = ModuleManager.getInstance();




        // client
        //manager.register(new SettingRenderTestModule());
        clickGUIModule = new ClickGuiModule();
        manager.register(clickGUIModule);
        manager.register(new ClientSpoofModule());
        manager.register(new StreamerModule());
        manager.register(new HudModule());


        // misc
        manager.register(new NoJumpDelay());
        manager.register(new FastPlaceModule());
        manager.register(new BlinkModule());
        manager.register(new NoRenderModule());




        // combat
        manager.register(new TriggerBotModule());
        manager.register(new ShieldStunModule());
        manager.register(new AimAssistModule());
        manager.register(new AuraModule());



    }

    public static ClickGuiModule getClickGUIModule() {
        return clickGUIModule;
    }
}