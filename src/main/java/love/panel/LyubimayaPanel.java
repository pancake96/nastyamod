package love.panel;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.listener.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/** Точка входа: регистрирует клавишу и открывает панель. */
@Mod(LyubimayaPanel.MODID)
public class LyubimayaPanel {
    public static final String MODID = "lyubimayapanel";

    @Mod.EventBusSubscriber(modid = MODID, value = Dist.CLIENT)
    public static class ClientEvents {
        static KeyMapping openKey;

        @SubscribeEvent
        public static void registerKeys(RegisterKeyMappingsEvent event) {
            openKey = new KeyMapping("key.lyubimayapanel.open", GLFW.GLFW_KEY_TAB, KeyMapping.Category.MISC);
            event.register(openKey);
        }

        @SubscribeEvent
        public static void onTick(TickEvent.ClientTickEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            if (openKey == null) return;
            while (openKey.consumeClick()) {
                if (mc.screen == null && mc.player != null) mc.setScreen(new PanelScreen());
            }
        }
    }
}
