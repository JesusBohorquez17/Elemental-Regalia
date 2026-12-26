package com.elementalregalia.client.hud;

import com.elementalregalia.client.state.ClientCombatAnimState;
import com.elementalregalia.config.ModConfig;
import com.elementalregalia.core.set.SetTracker;
import com.elementalregalia.registry.ModAttachments;
import com.elementalregalia.registry.ModItems;
import com.elementalregalia.set.thunder.StormJarlPlayerData;
import com.elementalregalia.set.thunder.StormJarlSet;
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

import java.util.Locale;

/**
 * Adaptive minimalist elemental combat HUD for Elemental Regalia.
 * Automatically switches visual theme based on equipped set:
 * - Set 1 (Wind Ronin): Cyan/gold Gust Charge diamonds, Battō badge, 4 Iaijutsu combo pips.
 * - Set 2 (Storm Jarl): Nordic forged steel & electric gold (#FFD166 / #FFF6CC) runic Overload diamonds,
 *   Lightning Judgement status/cooldown badge, brief Contraataque Trueno badge, and 3 Berserker combo pips.
 */
public final class RoninHudOverlay {
    private static final int MAX_CHARGES = RoninPlayerData.MAX_GUST_CHARGES;
    private static final int RONIN_COMBO_STEPS = 4;
    private static final int JARL_COMBO_STEPS = 3;

    // --- Wind Ronin palette (ARGB) ---
    private static final int COLOR_CYAN = 0xFF5EF2FF;
    private static final int COLOR_CYAN_BRIGHT = 0xFFD8FFFF;
    private static final int COLOR_GOLD = 0xFFFFD86B;
    private static final int COLOR_EMPTY_FILL = 0x8816222E;
    private static final int COLOR_EMPTY_BORDER = 0xB80A1118;
    private static final int COLOR_CYAN_BORDER = 0xCC186D7A;
    private static final int COLOR_BADGE_BG = 0xB808141E;
    private static final int COLOR_PIP_INACTIVE = 0x70233442;
    private static final int COLOR_PIP_ACTIVE = 0xFF5EF2FF;

    // --- Storm Jarl Nordic palette (ARGB) ---
    private static final int JARL_STEEL_DARK = 0xDD141A21;
    private static final int JARL_STEEL_BORDER = 0xDD5A6775;
    private static final int JARL_STEEL_EMPTY = 0xAA1C242E;
    private static final int JARL_GOLD = 0xFFFFD166;
    private static final int JARL_AMBER = 0xFFE59A24;
    private static final int JARL_CORE_WHITE = 0xFFFFF6CC;
    private static final int JARL_SPARK_BLUE = 0xFF7CE8FF;
    private static final int JARL_PIP_INACTIVE = 0x88242C36;

    private static final Component BATTO_LABEL = Component.translatable("hud.elemental_regalia.batto");
    private static final Component THUNDER_COUNTER_LABEL = Component.translatable("hud.elemental_regalia.thunder_counter");
    private static final Component JUDGEMENT_READY_LABEL = Component.translatable("hud.elemental_regalia.judgement_ready");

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

        boolean hasStormSet = SetTracker.isWearingSet(player, StormJarlSet.ID);
        boolean holdingAxe = player.getMainHandItem().is(ModItems.THUNDERFANG_AXE);
        boolean hasRoninSet = SetTracker.isWearingSet(player, WindRoninSet.ID);
        boolean holdingKatana = player.getMainHandItem().is(ModItems.TYPHOON_WHISPER);

        float partialTick = tickCounter.getGameTimeDeltaPartialTick(true);
        float timeTicks = client.level.getGameTime() + partialTick;

        int screenWidth = graphics.guiWidth();
        int screenHeight = graphics.guiHeight();
        int centerX = screenWidth / 2;
        boolean hasSurvivalBars = client.gameMode != null && client.gameMode.canHurtPlayer();
        int baseY = hasSurvivalBars ? (screenHeight - 60) : (screenHeight - 36);

        // Adaptive theme switch: prioritize full Storm Jarl set (or holding Thunderfang without full Ronin set)
        if (hasStormSet || (!hasRoninSet && holdingAxe)) {
            renderStormJarlHud(graphics, client.font, player, hasStormSet, holdingAxe, centerX, baseY, timeTicks, partialTick);
            return;
        }

        if (hasRoninSet || holdingKatana) {
            renderWindRoninHud(graphics, client.font, player, holdingKatana, centerX, baseY, timeTicks);
        }
    }

    // =========================================================================
    // SET 2: NORDIC STORM JARL HUD (Forged Steel & Electric Gold)
    // =========================================================================

    private static void renderStormJarlHud(
            GuiGraphics graphics,
            Font font,
            LocalPlayer player,
            boolean hasFullSet,
            boolean holdingAxe,
            int centerX,
            int baseY,
            float timeTicks,
            float partialTick
    ) {
        StormJarlPlayerData data = ModAttachments.getStormData(player);
        int overloadCharges = Mth.clamp(data.getOverloadCharges(), 0, StormJarlPlayerData.MAX_OVERLOAD_CHARGES);
        int counterTicks = data.getCounterWindowTicks();
        int activeComboStep = holdingAxe ? data.getComboIndex() : 0;

        int runeRadius = 3;
        int runeSpacing = 11;
        int totalSpan = (StormJarlPlayerData.MAX_OVERLOAD_CHARGES - 1) * runeSpacing;
        int firstCenterX = centerX - (totalSpan / 2);
        int runeCenterY = baseY + runeRadius;

        // Subtle forged-steel backing plate framing the 5 Nordic runes
        graphics.fill(
                firstCenterX - runeRadius - 4,
                runeCenterY - runeRadius - 2,
                firstCenterX + totalSpan + runeRadius + 5,
                runeCenterY + runeRadius + 3,
                0x660D1218
        );

        boolean maxCharges = overloadCharges >= StormJarlPlayerData.MAX_OVERLOAD_CHARGES;
        float maxPulse = maxCharges ? (0.5F + 0.5F * Mth.sin(timeTicks * 0.28F)) : 0.0F;

        // 1. Five Overload Static Nordic runic diamonds (0..5)
        for (int i = 0; i < StormJarlPlayerData.MAX_OVERLOAD_CHARGES; i++) {
            int cx = firstCenterX + i * runeSpacing;
            boolean filled = i < overloadCharges;
            drawNordicRuneDiamond(graphics, cx, runeCenterY, runeRadius, filled, maxCharges, maxPulse);
        }

        // 2. Lightning Judgement status / cooldown badge (left of the 5 runes)
        int cdTicks = data.getJudgementCooldownTicks();
        int cdMaxTicks = data.getJudgementCooldownMaxTicks();
        if (holdingAxe && player.getCooldowns().isOnCooldown(player.getMainHandItem())) {
            float vanillaFrac = player.getCooldowns().getCooldownPercent(player.getMainHandItem(), partialTick);
            int estimated = Mth.ceil(vanillaFrac * cdMaxTicks);
            if (estimated > cdTicks) {
                cdTicks = estimated;
            }
        }
        if (hasFullSet || cdTicks > 0) {
            int judgementRightX = firstCenterX - runeRadius - 7;
            drawJudgementStatusBadge(graphics, font, judgementRightX, runeCenterY, hasFullSet && holdingAxe, cdTicks, cdMaxTicks, timeTicks);
        }

        // 3. Brief Contraataque Trueno indicator (right of the 5 runes)
        if (counterTicks > 0) {
            int counterLeftX = firstCenterX + totalSpan + runeRadius + 7;
            drawThunderCounterBadge(graphics, font, counterLeftX, runeCenterY, counterTicks, timeTicks);
        }

        // 4. Discreet 3-step Berserker combo pips directly below the 5 runes
        if (activeComboStep > 0) {
            int pipY = baseY + (runeRadius * 2) + 4;
            drawNordicComboPips(graphics, centerX, pipY, activeComboStep, timeTicks);
        }
    }

    private static void drawNordicRuneDiamond(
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
        int staveColor;

        if (!filled) {
            borderColor = JARL_STEEL_BORDER;
            fillColor = JARL_STEEL_EMPTY;
            staveColor = 0x55424F5E;
        } else if (maxCharges) {
            borderColor = lerpArgb(JARL_GOLD, JARL_SPARK_BLUE, 0.20F + 0.35F * maxPulse);
            fillColor = lerpArgb(JARL_AMBER, JARL_GOLD, 0.45F + 0.55F * maxPulse);
            staveColor = JARL_CORE_WHITE;
        } else {
            borderColor = lerpArgb(JARL_STEEL_BORDER, JARL_AMBER, 0.72F);
            fillColor = JARL_GOLD;
            staveColor = JARL_CORE_WHITE;
        }

        // Outer forged-steel / golden diamond frame
        fillDiamond(graphics, cx, cy, radius, borderColor);
        // Inner diamond body
        fillDiamond(graphics, cx, cy, radius - 1, fillColor);
        // Vertical Nordic runic stave through the center
        graphics.fill(cx, cy - 1, cx + 1, cy + 2, staveColor);
    }

    private static void drawJudgementStatusBadge(
            GuiGraphics graphics,
            Font font,
            int rightX,
            int centerY,
            boolean synergyActive,
            int cdTicks,
            int cdMaxTicks,
            float timeTicks
    ) {
        boolean onCooldown = cdTicks > 0;
        float pulse = (!onCooldown && synergyActive) ? (0.5F + 0.5F * Mth.sin(timeTicks * 0.22F)) : 0.0F;

        Component label = onCooldown
                ? Component.literal(String.format(Locale.ROOT, "%.1fs", cdTicks / 20.0F))
                : JUDGEMENT_READY_LABEL;

        float scale = 0.72F;
        int scaledTextW = Mth.ceil(font.width(label) * scale);
        int iconWidth = 6;
        int badgeWidth = iconWidth + scaledTextW + 7;
        int badgeHeight = 11;
        int leftX = rightX - badgeWidth;
        int topY = centerY - (badgeHeight / 2);

        int borderColor = onCooldown
                ? JARL_STEEL_BORDER
                : (synergyActive ? lerpArgb(JARL_AMBER, JARL_GOLD, 0.4F + 0.6F * pulse) : JARL_STEEL_BORDER);
        int textColor = onCooldown
                ? 0xFFB8C4D0
                : (synergyActive ? lerpArgb(JARL_GOLD, JARL_CORE_WHITE, pulse * 0.65F) : 0xFF8B99A8);
        int boltColor = onCooldown
                ? 0xFF6B7987
                : (synergyActive ? lerpArgb(JARL_GOLD, JARL_CORE_WHITE, 0.35F + 0.65F * pulse) : 0xFF778594);

        // Forged steel background + 1px border
        graphics.fill(leftX, topY, leftX + badgeWidth, topY + badgeHeight, JARL_STEEL_DARK);
        drawRectBorder(graphics, leftX, topY, badgeWidth, badgeHeight, borderColor);

        // Crisp 5x7 pixel lightning bolt icon
        int ix = leftX + 3;
        int iy = topY + 2;
        graphics.fill(ix + 2, iy, ix + 4, iy + 1, boltColor);
        graphics.fill(ix + 1, iy + 1, ix + 3, iy + 2, boltColor);
        graphics.fill(ix, iy + 2, ix + 4, iy + 3, boltColor);
        graphics.fill(ix + 2, iy + 3, ix + 4, iy + 4, boltColor);
        graphics.fill(ix + 1, iy + 4, ix + 3, iy + 5, boltColor);
        graphics.fill(ix, iy + 5, ix + 2, iy + 6, boltColor);

        // Label text
        graphics.pose().pushPose();
        graphics.pose().translate(leftX + iconWidth + 4.0F, topY + 2.5F, 0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        graphics.drawString(font, label, 0, 0, textColor, false);
        graphics.pose().popPose();

        // Bottom cooldown recharge bar
        if (onCooldown) {
            float readyFrac = 1.0F - Mth.clamp((float) cdTicks / Math.max(1, cdMaxTicks), 0.0F, 1.0F);
            int barInnerW = badgeWidth - 2;
            int filledW = Mth.floor(barInnerW * readyFrac);
            graphics.fill(leftX + 1, topY + badgeHeight - 2, leftX + 1 + barInnerW, topY + badgeHeight - 1, JARL_STEEL_EMPTY);
            if (filledW > 0) {
                graphics.fill(leftX + 1, topY + badgeHeight - 2, leftX + 1 + filledW, topY + badgeHeight - 1, JARL_GOLD);
            }
        }
    }

    private static void drawThunderCounterBadge(
            GuiGraphics graphics,
            Font font,
            int leftX,
            int centerY,
            int counterTicks,
            float timeTicks
    ) {
        float pulse = 0.5F + 0.5F * Mth.sin(timeTicks * 0.42F);
        int borderColor = lerpArgb(JARL_GOLD, JARL_CORE_WHITE, 0.35F + 0.65F * pulse);
        int textColor = lerpArgb(JARL_GOLD, JARL_CORE_WHITE, 0.40F + 0.60F * pulse);

        float scale = 0.72F;
        int scaledTextW = Mth.ceil(font.width(THUNDER_COUNTER_LABEL) * scale);
        int badgeWidth = scaledTextW + 8;
        int badgeHeight = 11;
        int topY = centerY - (badgeHeight / 2);

        graphics.fill(leftX, topY, leftX + badgeWidth, topY + badgeHeight, JARL_STEEL_DARK);
        drawRectBorder(graphics, leftX, topY, badgeWidth, badgeHeight, borderColor);

        graphics.pose().pushPose();
        graphics.pose().translate(leftX + 4.0F, topY + 2.0F, 0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        graphics.drawString(font, THUNDER_COUNTER_LABEL, 0, 0, textColor, false);
        graphics.pose().popPose();

        // Shrinking golden window timer bar (40 ticks -> 0)
        float remainingFrac = Mth.clamp((float) counterTicks / StormJarlPlayerData.COUNTER_WINDOW_DURATION_TICKS, 0.0F, 1.0F);
        int barInnerW = badgeWidth - 2;
        int filledW = Mth.ceil(barInnerW * remainingFrac);
        graphics.fill(leftX + 1, topY + badgeHeight - 2, leftX + 1 + barInnerW, topY + badgeHeight - 1, JARL_STEEL_EMPTY);
        if (filledW > 0) {
            int barColor = lerpArgb(JARL_AMBER, JARL_SPARK_BLUE, pulse * 0.45F);
            graphics.fill(leftX + 1, topY + badgeHeight - 2, leftX + 1 + filledW, topY + badgeHeight - 1, barColor);
        }
    }

    private static void drawNordicComboPips(GuiGraphics graphics, int centerX, int y, int activeStep, float timeTicks) {
        int pipWidth = 7;
        int pipHeight = 2;
        int gap = 3;
        int totalWidth = (JARL_COMBO_STEPS * pipWidth) + ((JARL_COMBO_STEPS - 1) * gap);
        int startX = centerX - (totalWidth / 2);

        // comboIndex is next step (1 after step 0, 2 after step 1)
        int litSteps = Mth.clamp(activeStep, 1, JARL_COMBO_STEPS);
        boolean readyForFinisher = litSteps >= (JARL_COMBO_STEPS - 1);
        float pulse = readyForFinisher ? (0.5F + 0.5F * Mth.sin(timeTicks * 0.42F)) : 0.0F;

        for (int i = 0; i < JARL_COMBO_STEPS; i++) {
            int px = startX + i * (pipWidth + gap);
            boolean lit = i < litSteps;
            boolean isFinisherPip = (i == JARL_COMBO_STEPS - 1);

            int color;
            if (!lit) {
                color = isFinisherPip && readyForFinisher
                        ? lerpArgb(JARL_PIP_INACTIVE, JARL_AMBER, 0.35F + 0.35F * pulse)
                        : JARL_PIP_INACTIVE;
            } else if (readyForFinisher) {
                color = lerpArgb(JARL_GOLD, JARL_CORE_WHITE, 0.35F + 0.55F * pulse);
            } else {
                color = JARL_GOLD;
            }

            graphics.fill(px - 1, y - 1, px + pipWidth + 1, y + pipHeight + 1, 0x9910161D);
            graphics.fill(px, y, px + pipWidth, y + pipHeight, color);
        }
    }

    // =========================================================================
    // SET 1: WIND RONIN HUD (Cyan & Gold)
    // =========================================================================

    private static void renderWindRoninHud(
            GuiGraphics graphics,
            Font font,
            LocalPlayer player,
            boolean holdingKatana,
            int centerX,
            int baseY,
            float timeTicks
    ) {
        RoninPlayerData data = ModAttachments.getRoninData(player);
        int gustCharges = Mth.clamp(data.getGustCharges(), 0, MAX_CHARGES);
        boolean battoReady = holdingKatana && data.isSheathed();
        int activeComboStep = holdingKatana
                ? ClientCombatAnimState.getActiveHudComboStep(player, data)
                : 0;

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

        if (battoReady) {
            int badgeX = firstCenterX + totalDiamondSpan + diamondRadius + 6;
            drawBattoBadge(graphics, font, badgeX, diamondCenterY, timeTicks);
        }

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

        fillDiamond(graphics, cx, cy, radius, borderColor);
        fillDiamond(graphics, cx, cy, radius - 1, fillColor);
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

    private static void drawRectBorder(GuiGraphics graphics, int x, int y, int width, int height, int color) {
        graphics.fill(x, y, x + width, y + 1, color);
        graphics.fill(x, y + height - 1, x + width, y + height, color);
        graphics.fill(x, y + 1, x + 1, y + height - 1, color);
        graphics.fill(x + width - 1, y + 1, x + width, y + height - 1, color);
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

        graphics.fill(leftX, topY, leftX + badgeWidth, topY + badgeHeight, COLOR_BADGE_BG);
        drawRectBorder(graphics, leftX, topY, badgeWidth, badgeHeight, borderColor);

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
        int totalWidth = (RONIN_COMBO_STEPS * pipWidth) + ((RONIN_COMBO_STEPS - 1) * gap);
        int startX = centerX - (totalWidth / 2);

        boolean finisher = activeStep >= RONIN_COMBO_STEPS;
        float pulse = finisher ? (0.5f + 0.5f * Mth.sin(timeTicks * 0.45f)) : 0.0f;

        for (int i = 0; i < RONIN_COMBO_STEPS; i++) {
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
