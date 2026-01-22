package dev.recode.astro.module.modules.misc;

import dev.recode.astro.api.utils.Globals;
import dev.recode.astro.module.Category;
import dev.recode.astro.module.Module;
import dev.recode.astro.module.ModuleManager;
import dev.recode.astro.module.settings.BooleanSetting;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;

public class NoRenderModule extends Module implements Globals {
    public static BooleanSetting nohurtcam = new BooleanSetting("NoHurtCam", true);
    public static BooleanSetting nofire = new BooleanSetting("NoFire", true);
    
    public NoRenderModule() {
        super("NoRender", Category.MISC);
        setDescription("Отключает различные визуальные эффекты");
        
        addSetting(nohurtcam);
        addSetting(nofire);
        
        ClientTickEvents.START_CLIENT_TICK.register(this::onTick);
    }

    private void onTick(Minecraft mc) {
        if (!isEnabled() || mc.player == null || mc.level == null) return;
        
        // Обработка NoHurtCam - сброс параметров получения урона
        if (nohurtcam.getValue() && mc.player.hurtTime > 0) {
            mc.player.hurtTime = 0;
            mc.player.hurtMarked = false;
            // Note: hurtDir might not be directly accessible, 
            // but the main hurt effect will be reduced
        }
        
        // Обработка NoFire - предотвращение отображения оверлея огня
        if (nofire.getValue()) {
            // Сбрасываем время горения игрока для предотвращения отображения оверлея
            if (mc.player.isOnFire()) {
                // В Minecraft 1.21.11, оверлей огня может быть связан с различными параметрами
                // Попробуем сбросить несколько связанных значений
                try {
                    // Доступ к приватным полям через рефлексию (если возможно)
                    java.lang.reflect.Field fireImmuneField = mc.player.getClass().getDeclaredField("fireImmuneTicks");
                    fireImmuneField.setAccessible(true);
                    fireImmuneField.setInt(mc.player, 20);
                } catch (Exception ignored) {
                    // Игнорируем ошибки рефлексии
                }
            }
        }
    }
    
    // Метод для проверки состояния модуля из других классов
    public static boolean isNoHurtCamEnabled() {
        NoRenderModule module = (NoRenderModule) ModuleManager.getInstance()
            .getModuleByClass(NoRenderModule.class);
        return module != null && module.isEnabled() && nohurtcam.getValue();
    }
    
    public static boolean isNoFireEnabled() {
        NoRenderModule module = (NoRenderModule) ModuleManager.getInstance()
            .getModuleByClass(NoRenderModule.class);
        return module != null && module.isEnabled() && nofire.getValue();
    }
}