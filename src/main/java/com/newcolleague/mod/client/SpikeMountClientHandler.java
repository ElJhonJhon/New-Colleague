package com.newcolleague.mod.client;

import com.newcolleague.mod.NewColleagueMod;
import com.newcolleague.mod.entity.boss.SpikeBeastEntity;
import com.newcolleague.mod.network.SpikeAbilityPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

@EventBusSubscriber(modid = NewColleagueMod.MODID, value = Dist.CLIENT)
public class SpikeMountClientHandler {

    private static int mountTicks = 0;
    private static float animSlide = 0.0f; // 0.0f = Expandido, 1.0f = Minimizado

    /**
     * Intercepta clics de ataque (L-Click) y uso secundario (R-Click) mientras se monta a Spike
     * para ejecutar sus habilidades correspondientes de forma instantánea.
     */
    @SubscribeEvent
    public static void onKeyInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !(mc.player.getVehicle() instanceof SpikeBeastEntity spike)) {
            return;
        }

        if (spike.isSleeping() || spike.isStunned()) {
            return;
        }

        if (event.isAttack()) {
            // [L-Click]: Combo Attack 1 (Doble golpe y avance)
            if (spike.getAttackState() == SpikeBeastEntity.AttackState.NONE && spike.getComboCooldown() <= 0) {
                ClientPacketDistributor.sendToServer(new SpikeAbilityPayload(SpikeAbilityPayload.ABILITY_COMBO));
            }
            event.setCanceled(true);
            event.setSwingHand(false);
        } else if (event.isUseItem()) {
            // [R-Click]: Habilidad Especial (Ondas concéntricas de espinas telúricas)
            if (spike.getAttackState() == SpikeBeastEntity.AttackState.NONE && spike.getSpecialCooldown() <= 0) {
                ClientPacketDistributor.sendToServer(new SpikeAbilityPayload(SpikeAbilityPayload.ABILITY_SPECIAL));
            }
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    /**
     * Monitorea la barra espaciadora para la embestida (Attack 2) y gestiona el
     * temporizador de minimizado (5 segundos = 100 ticks tras montar).
     */
    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;

        if (!(mc.player.getVehicle() instanceof SpikeBeastEntity spike)) {
            mountTicks = 0;
            animSlide = 0.0f;
            return;
        }

        // Contador de montura para minimizar al cabo de 5 segundos (100 ticks)
        mountTicks++;
        if (mountTicks > 100) {
            if (animSlide < 1.0f) {
                animSlide = Math.min(1.0f, animSlide + 0.08f); // Transición suave (~12 ticks)
            }
        } else {
            animSlide = 0.0f;
        }

        if (mc.gui.screen() != null) return;

        // [Espacio]: Embestida (Attack 2 - sprint veloz invulnerable durante 3.42s)
        if (mc.options.keyJump.consumeClick()) {
            if (spike.getAttackState() == SpikeBeastEntity.AttackState.NONE && spike.getChargeCooldown() <= 0) {
                ClientPacketDistributor.sendToServer(new SpikeAbilityPayload(SpikeAbilityPayload.ABILITY_CHARGE));
            }
        }
    }

    /**
     * Dibuja los carteles de habilidades en el lateral derecho de la pantalla
     * apilados verticalmente. Al cabo de 5 segundos se minimizan deslizándose hacia la derecha,
     * ocultando la tecla y dejando visible el nombre y el estado/recarga.
     */
    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !(mc.player.getVehicle() instanceof SpikeBeastEntity spike)) {
            return;
        }

        if (mc.gui.hud.isHidden()) {
            return;
        }

        GuiGraphicsExtractor graphics = event.getGuiGraphics();
        Font font = mc.font;

        int screenWidth = graphics.guiWidth();
        int screenHeight = graphics.guiHeight();

        // Interpolación suave del ancho y margen lateral
        float smoothSlide = animSlide * animSlide * (3.0f - 2.0f * animSlide); // Smoothstep easing
        int fullWidth = 150;
        int minWidth = 98;
        int cardWidth = (int) (fullWidth - smoothSlide * (fullWidth - minWidth));
        int rightMargin = (int) (8 - smoothSlide * 3); // 8px a 5px
        int cardX = screenWidth - cardWidth - rightMargin;

        int cardHeight = 20;
        int cardGap = 5;
        int totalHeight = 3 * cardHeight + 2 * cardGap;
        int startY = (screenHeight - totalHeight) / 2;

        int comboCd = spike.getComboCooldown();
        int chargeCd = spike.getChargeCooldown();
        int specialCd = spike.getSpecialCooldown();

        // 1. Combo
        renderCompactAbilityCard(graphics, font, cardX, startY, cardWidth, cardHeight, smoothSlide,
                "[L-CLK]",
                net.minecraft.network.chat.Component.translatable("hud.newcolleaguemod.spike.ability.combo").getString(),
                comboCd, 25, 0xFFFFB300);

        // 2. Embestida
        renderCompactAbilityCard(graphics, font, cardX, startY + cardHeight + cardGap, cardWidth, cardHeight, smoothSlide,
                net.minecraft.network.chat.Component.translatable("hud.newcolleaguemod.spike.key.space").getString(),
                net.minecraft.network.chat.Component.translatable("hud.newcolleaguemod.spike.ability.charge").getString(),
                chargeCd, 120, 0xFFFF5722);

        // 3. Espinas Telúricas
        renderCompactAbilityCard(graphics, font, cardX, startY + (cardHeight + cardGap) * 2, cardWidth, cardHeight, smoothSlide,
                "[R-CLK]",
                net.minecraft.network.chat.Component.translatable("hud.newcolleaguemod.spike.ability.spikes").getString(),
                specialCd, 160, 0xFF00E5FF);
    }

    private static void renderCompactAbilityCard(GuiGraphicsExtractor graphics, Font font,
                                                 int x, int y, int width, int height, float slide,
                                                 String keyText, String title,
                                                 int cd, int maxCd, int themeColor) {
        boolean isReady = cd <= 0;

        // Fondo oscuro translúcido
        graphics.fill(x, y, x + width, y + height, 0xC0111319);
        // Borde fino
        graphics.outline(x, y, width, height, isReady ? 0x60FFFFFF : 0x25FFFFFF);

        // Franja indicadora izquierda (3px) con el color temático de la habilidad
        int stripeColor = isReady ? themeColor : 0xFF555555;
        graphics.fill(x, y, x + 3, y + height, stripeColor);

        // Botón/Badge con el símbolo de la tecla (se desvanece suavemente al minimizar)
        if (slide < 0.85f) {
            float badgeAlpha = 1.0f - (slide / 0.85f);
            int alphaInt = (int) (badgeAlpha * 255.0f);

            int badgeW = font.width(keyText) + 6;
            int badgeH = 12;
            int badgeX = x + 6;
            int badgeY = y + 4;

            int bgCol = ((int) (alphaInt * 0.85f) << 24) | 0x00282C3D;
            int borderCol = ((int) (alphaInt * (isReady ? 0.9f : 0.4f)) << 24) | (themeColor & 0x00FFFFFF);
            int textCol = (alphaInt << 24) | 0x00FFFFFF;

            graphics.fill(badgeX, badgeY, badgeX + badgeW, badgeY + badgeH, bgCol);
            graphics.outline(badgeX, badgeY, badgeW, badgeH, borderCol);
            graphics.centeredText(font, keyText, badgeX + badgeW / 2, badgeY + 2, textCol);
        }

        // Título de la habilidad (se desplaza suavemente hacia la izquierda al minimizar)
        int fullTitleX = x + font.width(keyText) + 16;
        int minTitleX = x + 7;
        int titleX = (int) (fullTitleX * (1.0f - slide) + minTitleX * slide);
        int textY = y + 5;
        graphics.text(font, title, titleX, textY, isReady ? 0xFFFFFFFF : 0xFF888888, true);

        // Estado a la derecha (LISTO o cuenta regresiva de recarga)
        String statusText = isReady
                ? net.minecraft.network.chat.Component.translatable("hud.newcolleaguemod.spike.status.ready").getString()
                : (cd < 20 ? String.format("%.1fs", cd / 20.0f) : (cd / 20 + 1) + "s");
        int statusColor = isReady ? 0xFF55FF55 : 0xFFFF5555;
        int statusX = x + width - font.width(statusText) - 6;
        graphics.text(font, statusText, statusX, textY, statusColor, true);

        // Barra de recarga en el borde inferior (2px)
        int barY = y + height - 2;
        if (isReady) {
            graphics.fill(x + 1, barY, x + width - 1, y + height - 1, 0xFF44FF44);
        } else {
            float progress = Math.max(0.0f, Math.min(1.0f, (float) (maxCd - cd) / (float) maxCd));
            int fillW = (int) ((width - 2) * progress);
            graphics.fill(x + 1, barY, x + 1 + fillW, y + height - 1, 0xFFFF7700);
        }
    }
}
