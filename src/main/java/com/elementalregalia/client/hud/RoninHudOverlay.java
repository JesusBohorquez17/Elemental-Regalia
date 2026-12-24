package com.elementalregalia.client.hud;

import com.elementalregalia.client.state.ClientCombatAnimState;
import com.elementalregalia.config.ModConfig;
import com.elementalregalia.core.set.SetTracker;
import com.elementalregalia.registry.ModAttachments;
import com.elementalregalia.registry.ModItems;
import com.elementalregalia.set.wind.RoninPlayerData;
import com.elementalregalia.set.wind.WindRoninSet;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * Minimalist combat HUD for the Wind Ronin set and Typhoon Whisper katana.
 * Displays:
 * - 5 Gust Charge diamonds (0..5) in cyan (#5EF2FF), pulsing gold/cyan at 5 charges.
 * - Compact "Battō" badge when the katana is sheathed and ready for a lightning draw.
 * - 4 discreet Iaijutsu combo pips (1..4) while the combo window is active.
 */
public final class RoninHudOverlay {
    private static final int MAX_CHARGES = RoninPlayerData.MAX_GUST_CHARGES;
    private static final int COMBO_STEPS = 4;

    // Color palette (ARGB)
    private static final int COLOR_CYAN = 0xFF5EF2FF;
    private static final int COLOR_CYAN_BRIGHT = 0xFFD8FFFF;
    private static final int COLOR_GOLD = 0xFFFFD86B;
    private static final int COLOR_EMPTY_FILL = 0x8816222E;
    private static final int COLOR_EMPTY_BORDER = 0xB80A1118;
    private static final int COLOR_CYAN_BORDER = 0xCC186D7A;
    private static final int COLOR_BADGE_BG = 0xB808141E;
    private static final int COLOR_PIP_INACTIVE = 0x70233442;
    private static final int COLOR_PIP_ACTIVE = 0xFF5EF2FF;

    private static final Component BATTO_LABEL = Component.translatable("hud.elemental_regalia.batto");

    private RoninHudOverlay() {
    }

    public static void init() {
        HudRenderCallback.EVENT.register(RoninHudOverlay::onHudRender);
    }

    private static void onHudRender(GuiGraphics graphics, DeltaTracker tickCounter) {
        if (!ModConfig.get().showRoninHud) {
            return;
        }

        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (player == null || client.level == null || client.options.hideGui || player.isSpectator()) {
            return;
        }

        boolean hasFullSet = SetTracker.isWearingSet(player, WindRoninSet.ID);
        boolean holdingKatana = player.getMainHandItem().is(ModItems.TYPHOON_WHISPER);
        if (!hasFullSet && !holdingKatana) {
            return;
        }

        RoninPlayerData data = ModAttachments.getRoninData(player);
        int gustCharges = Mth.clamp(data.getGustCharges(), 0, MAX_CHARGES);
        boolean battoReady = holdingKatana && data.isSheathed();
        int activeComboStep = holdingKatana
                ? ClientCombatAnimState.getActiveHudComboStep(player, data)
                : 0;

        float partialTick = tickCounter.getGameTimeDeltaPartialTick(true);
        float timeTicks = client.level.getGameTime() + partialTick;

        int screenWidth = graphics.guiWidth();
        int screenHeight = graphics.guiHeight();
        int centerX = screenWidth / 2;

        // Place cleanly above survival status bars (armor/air end at height - 49) or above creative hotbar
        boolean hasSurvivalBars = client.gameMode != null && client.gameMode.canHurtPlayer();
        int baseY = hasSurvivalBars ? (screenHeight - 60) : (screenHeight - 36);

        // 1. Five Gust Charge diamonds (7x7 px each, 11 px center-to-center spacing)
        int diamondRadius = 3;
        int diamondSpacing = 11;
        int totalDiamondSpan = (MAX_CHARGES - 1) * diamondSpacing;
        int firstCenterX = centerX - (totalDiamondSpan / 2);
        int diamondCenterY = baseY + diamondRadius;

        boolean maxCharges = gustCharges >= MAX_CHARGES;
        float maxPulse = maxCharges ? (0.5f + 0.5f * Mth.sin(timeTicks * 0.24f)) : 0.0f;

        for (int i = 0; i < MAX_CHARGES; i++) {
            int cx = firstCenterX + i * diamondSpacing;
            boolean filled = i < gustCharges;
            drawChargeDiamond(graphics, cx, diamondCenterY, diamondRadius, filled, maxCharges, maxPulse);
        }

        // 2. Batto / Sheathed badge to the right of the 5 charge diamonds
        if (battoReady) {
            int badgeX = firstCenterX + totalDiamondSpan + diamondRadius + 6;
            drawBattoBadge(graphics, client.font, badgeX, diamondCenterY, timeTicks);
        }

        // 3. Discreet 4-step Iaijutsu combo indicator directly below the diamonds when active
        if (activeComboStep > 0) {
            int pipY = baseY + (diamondRadius * 2) + 3;
            drawComboPips(graphics, centerX, pipY, activeComboStep, timeTicks);
        }
    }

    private static void drawChargeDiamond(
            GuiGraphics graphics,
            int cx,
            int cy,
            int radius,
            boolean filled,
            boolean maxCharges,
            float maxPulse
    ) {
        int borderColor;
        int fillColor;
        int coreColor;

        if (!filled) {
            borderColor = COLOR_EMPTY_BORDER;
            fillColor = COLOR_EMPTY_FILL;
            coreColor = 0x00000000;
        } else if (maxCharges) {
            borderColor = lerpArgb(COLOR_CYAN, COLOR_GOLD, 0.35f + 0.55f * maxPulse);
            fillColor = lerpArgb(COLOR_CYAN, COLOR_GOLD, 0.20f + 0.45f * maxPulse);
            coreColor = COLOR_CYAN_BRIGHT;
        } else {
            borderColor = COLOR_CYAN_BORDER;
            fillColor = COLOR_CYAN;
            coreColor = COLOR_CYAN_BRIGHT;
        }

        // Outer diamond border
        fillDiamond(graphics, cx, cy, radius, borderColor);
        // Inner diamond fill
        fillDiamond(graphics, cx, cy, radius - 1, fillColor);
        // Crisp center specular pixel when lit
        if (filled) {
            graphics.fill(cx, cy, cx + 1, cy + 1, coreColor);
        }
    }

    private static void fillDiamond(GuiGraphics graphics, int cx, int cy, int radius, int argb) {
        if (radius < 0) {
            return;
        }
        for (int dy = -radius; dy <= radius; dy++) {
            int halfWidth = radius - Math.abs(dy);
            graphics.fill(cx - halfWidth, cy + dy, cx + halfWidth + 1, cy + dy + 1, argb);
        }
    }

    private static void drawBattoBadge(GuiGraphics graphics, Font font, int leftX, int centerY, float timeTicks) {
        float pulse = 0.5f + 0.5f * Mth.sin(timeTicks * 0.20f);
        int borderColor = lerpArgb(0xB029A8B8, COLOR_CYAN, pulse);
        int textColor = lerpArgb(COLOR_CYAN, COLOR_CYAN_BRIGHT, pulse * 0.65f);

        float scale = 0.75f;
        int textWidth = font.width(BATTO_LABEL);
        int scaledTextWidth = Mth.ceil(textWidth * scale);
        int badgeWidth = scaledTextWidth + 6;
        int badgeHeight = 9;
        int topY = centerY - (badgeHeight / 2);

        // Minimal translucent pill with crisp 1px border
        graphics.fill(leftX, topY, leftX + badgeWidth, topY + badgeHeight, COLOR_BADGE_BG);
        graphics.fill(leftX, topY, leftX + badgeWidth, topY + 1, borderColor);
        graphics.fill(leftX, topY + badgeHeight - 1, leftX + badgeWidth, topY + badgeHeight, borderColor);
        graphics.fill(leftX, topY + 1, leftX + 1, topY + badgeHeight - 1, borderColor);
        graphics.fill(leftX + badgeWidth - 1, topY + 1, leftX + badgeWidth, topY + badgeHeight - 1, borderColor);

        graphics.pose().pushPose();
        graphics.pose().translate(leftX + 3.0f, topY + 2.0f, 0.0f);
        graphics.pose().scale(scale, scale, 1.0f);
        graphics.drawString(font, BATTO_LABEL, 0, 0, textColor, false);
        graphics.pose().popPose();
    }

    private static void drawComboPips(GuiGraphics graphics, int centerX, int y, int activeStep, float timeTicks) {
        int pipWidth = 5;
        int pipHeight = 2;
        int gap = 3;
        int totalWidth = (COMBO_STEPS * pipWidth) + ((COMBO_STEPS - 1) * gap);
        int startX = centerX - (totalWidth / 2);

        boolean finisher = activeStep >= COMBO_STEPS;
        float pulse = finisher ? (0.5f + 0.5f * Mth.sin(timeTicks * 0.45f)) : 0.0f;

        for (int i = 0; i < COMBO_STEPS; i++) {
            int px = startX + i * (pipWidth + gap);
            boolean lit = i < activeStep;
            boolean isCurrent = i == (activeStep - 1);

            int color;
            if (!lit) {
                color = COLOR_PIP_INACTIVE;
            } else if (finisher) {
                color = lerpArgb(COLOR_CYAN, COLOR_GOLD, 0.35f + 0.45f * pulse);
            } else if (isCurrent) {
                color = COLOR_CYAN_BRIGHT;
            } else {
                color = COLOR_PIP_ACTIVE;
            }

            graphics.fill(px - 1, y - 1, px + pipWidth + 1, y + pipHeight + 1, 0x77091118);
            graphics.fill(px, y, px + pipWidth, y + pipHeight, color);
        }
    }

    private static int lerpArgb(int colorA, int colorB, float t) {
        float clamped = Mth.clamp(t, 0.0f, 1.0f);
        int aA = (colorA >>> 24) & 0xFF;
        int rA = (colorA >>> 16) & 0xFF;
        int gA = (colorA >>> 8) & 0xFF;
        int bA = colorA & 0xFF;

        int aB = (colorB >>> 24) & 0xFF;
        int rB = (colorB >>> 16) & 0xFF;
        int gB = (colorB >>> 8) & 0xFF;
        int bB = colorB & 0xFF;

        int a = Mth.floor(Mth.lerp(clamped, aA, aB));
        int r = Mth.floor(Mth.lerp(clamped, rA, rB));
        int g = Mth.floor(Mth.lerp(clamped, gA, gB));
        int b = Mth.floor(Mth.lerp(clamped, bA, bB));
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
