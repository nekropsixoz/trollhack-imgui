package dev.recode.astro.module.modules.client;

import dev.recode.astro.api.utils.Globals;
import dev.recode.astro.module.Category;
import dev.recode.astro.module.Module;
import dev.recode.astro.module.ModuleManager;
import dev.recode.astro.module.settings.BooleanSetting;
import dev.recode.astro.module.settings.ColorSetting;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

import java.util.Comparator;
import java.util.concurrent.atomic.AtomicInteger;

public class HudModule extends Module implements Globals {
    // Настройки Watermark
    public static BooleanSetting watermark = new BooleanSetting("Watermark", true);
    public static ColorSetting watermarkColor = new ColorSetting("Watermark Color", 0xFF00FFFF, 0xFF00FFFF);
    
    // Настройки ArrayList
    public static BooleanSetting arrayList = new BooleanSetting("ArrayList", true);
    public static ColorSetting arrayListColor = new ColorSetting("ArrayList Color", 0xFFFFFFFF, 0xFFFFFFFF);
    
    // Настройки Potions
    public static BooleanSetting potions = new BooleanSetting("Potions", true);
    public static ColorSetting potionsColor = new ColorSetting("Potions Color", 0xFFFFFF00, 0xFFFFFF00);
    
    private Font fontRenderer;
    
    public HudModule() {
        super("HUD", Category.CLIENT);
        setDescription("Отображает информацию на экране");
        
        addSetting(watermark);
        addSetting(watermarkColor);
        addSetting(arrayList);
        addSetting(arrayListColor);
        addSetting(potions);
        addSetting(potionsColor);
        
        HudRenderCallback.EVENT.register((guiGraphics, tickDelta) -> onHudRender(guiGraphics));
    }
    
    private void onHudRender(net.minecraft.client.gui.GuiGraphics guiGraphics) {
        if (!isEnabled() || MC.player == null || MC.level == null) return;
        
        fontRenderer = MC.font;
        
        // Отрисовка Watermark
        if (watermark.getValue()) {
            drawWatermark(guiGraphics);
        }
        
        // Отрисовка ArrayList
        if (arrayList.getValue()) {
            drawArrayList(guiGraphics);
        }
        
        // Отрисовка Potions
        if (potions.getValue()) {
            drawPotions(guiGraphics);
        }
    }
    
    private void drawWatermark(net.minecraft.client.gui.GuiGraphics guiGraphics) {
        String line1 = "TROLLHACK";
        String line2 = "Recode";
        
        int x = 2;
        int y = 2;
        
        // Основной текст
        guiGraphics.drawString(fontRenderer, line1, x + 1, y + 1, 
            darkenColor(watermarkColor.getValue()), false);
        guiGraphics.drawString(fontRenderer, line1, x, y, 
            watermarkColor.getValue(), false);
            
        guiGraphics.drawString(fontRenderer, line2, x + 1, y + 12, 
            darkenColor(watermarkColor.getValue()), false);
        guiGraphics.drawString(fontRenderer, line2, x, y + 11, 
            watermarkColor.getValue(), false);
    }
    
    private void drawArrayList(net.minecraft.client.gui.GuiGraphics guiGraphics) {
        // Не показываем в режиме F3 (когда открыт экран отладки)
        if (MC.screen != null && MC.screen.getClass().getSimpleName().contains("Debug")) return;
        
        AtomicInteger y = new AtomicInteger(2);
        int x = MC.getWindow().getGuiScaledWidth() - 2;
        
        // Получаем все активные модули
        ModuleManager.getInstance().getModules().stream()
            .filter(Module::isEnabled)
            .filter(m -> m.getCategory() != Category.CLIENT) // Исключаем клиентские модули
            .sorted(Comparator.comparing(m -> -fontRenderer.width(m.getName())))
            .forEach(module -> {
                String text = module.getName();
                int textWidth = fontRenderer.width(text);
                
                // Тень
                guiGraphics.drawString(fontRenderer, text, x - textWidth + 1, y.get() + 1,
                    0xFF000000, false);
                // Основной текст
                guiGraphics.drawString(fontRenderer, text, x - textWidth, y.get(),
                    arrayListColor.getValue(), false);
                
                y.addAndGet(10);
            });
    }
    
    private void drawPotions(net.minecraft.client.gui.GuiGraphics guiGraphics) {
        if (MC.player.getActiveEffects().isEmpty()) return;

        final int[] y = {MC.getWindow().getGuiScaledHeight() - 2};
        int x = 2;
        
        MC.player.getActiveEffects().forEach(effectInstance -> {
            String effectName = Component.translatable(effectInstance.getEffect().value().getDescriptionId()).getString();
            int amplifier = effectInstance.getAmplifier();
            String amplifierText = "";
            
            if (amplifier == 0) amplifierText = "I";
            else if (amplifier == 1) amplifierText = "II";
            else if (amplifier == 2) amplifierText = "III";
            else amplifierText = "IV";
            
            String text = effectName + " " + amplifierText;
            
            int duration = effectInstance.getDuration();
            String durationText = formatDuration(duration);
            String fullText = text + " " + durationText;
            
            // Тень
            guiGraphics.drawString(fontRenderer, fullText, x + 1, y[0] + 1,
                0xFF000000, false);
            // Основной текст
            guiGraphics.drawString(fontRenderer, fullText, x, y[0],
                potionsColor.getValue(), false);
            
            y[0] -= 10;
        });
    }
    
    private String formatDuration(int ticks) {
        int seconds = ticks / 20;
        int minutes = seconds / 60;
        seconds = seconds % 60;
        
        if (minutes > 0) {
            return String.format("%d:%02d", minutes, seconds);
        } else {
            return String.format("%ds", seconds);
        }
    }
    
    private int darkenColor(int color) {
        int a = (color >> 24) & 0xFF;
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        
        r = Math.max(0, r - 50);
        g = Math.max(0, g - 50);
        b = Math.max(0, b - 50);
        
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}