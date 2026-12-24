package com.elementalregalia.client.state;

import com.elementalregalia.core.combat.CombatStyleProvider;
import com.elementalregalia.core.combat.IaijutsuCombatStyle;
import com.elementalregalia.core.combat.SpawnWindSlashVfxPayload;
import com.elementalregalia.registry.ModAttachments;
import com.elementalregalia.registry.ModItems;
import com.elementalregalia.set.wind.RoninPlayerData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Client-only procedural attack animation tracker keyed by player {@link UUID}.
 * Synchronizes both instant local attacks and server-broadcast {@link SpawnWindSlashVfxPayload}
 * events without modifying any server-side damage or hitbox logic.
 */
public final class ClientCombatAnimState {
    public static final int BATTO_DURATION_TICKS = 6;
    public static final int STANDARD_STEP_DURATION_TICKS = 7;
    public static final int FINISHER_STEP_DURATION_TICKS = 10;

    private static final Map<UUID, PlayerAnimEntry> ACTIVE_ANIMS = new HashMap<>();

    // Local prediction bookkeeping to keep rapid combo clicks aligned before S2C sync arrives
    private static long lastLocalAttackGameTime = -100L;
    private static int localPredictedNextStep = 0;
    private static boolean localAwaitingServerSync = false;

    private ClientCombatAnimState() {
    }

    public record Snapshot(
            int activeStep,
            boolean isBatto,
            float progress
    ) {
    }

    private static final class PlayerAnimEntry {
        int activeStep;
        boolean isBatto;
        int animTicksElapsed;
        int animDurationTicks;
        boolean startedThisTick;
        boolean locallyPredicted;

        PlayerAnimEntry(int activeStep, boolean isBatto, int animDurationTicks, boolean locallyPredicted) {
            this.activeStep = Mth.clamp(activeStep, 0, 3);
            this.isBatto = isBatto;
            this.animTicksElapsed = 0;
            this.animDurationTicks = Math.max(1, animDurationTicks);
            this.startedThisTick = true;
            this.locallyPredicted = locallyPredicted;
        }
    }

    public static int resolveDurationTicks(int step, boolean isBatto) {
        if (isBatto) {
            return BATTO_DURATION_TICKS;
        }
        return step == 3 ? FINISHER_STEP_DURATION_TICKS : STANDARD_STEP_DURATION_TICKS;
    }

    /**
     * Triggered immediately when the local client initiates a left-click attack (entity or air swing)
     * while holding Typhoon Whisper so 1st- and 3rd-person animations start with zero latency.
     */
    public static void onLocalAttackInitiated(@Nullable LocalPlayer localPlayer) {
        if (localPlayer == null || !localPlayer.isAlive() || localPlayer.isSpectator() || localPlayer.level() == null) {
            return;
        }

        ItemStack mainHand = localPlayer.getMainHandItem();
        if (!mainHand.is(ModItems.TYPHOON_WHISPER) && !(mainHand.getItem() instanceof CombatStyleProvider)) {
            return;
        }

        RoninPlayerData data = ModAttachments.getRoninData(localPlayer);
        if (data.getDashTicksRemaining() > 0 || data.getSheathingTicks() > 0) {
            return;
        }

        long gameTime = localPlayer.level().getGameTime();
        if (gameTime == lastLocalAttackGameTime) {
            return;
        }

        int resetWindow = (mainHand.getItem() instanceof CombatStyleProvider provider)
                ? provider.getCombatStyle().comboResetTicks()
                : IaijutsuCombatStyle.INSTANCE.comboResetTicks();

        boolean comboExpired = lastLocalAttackGameTime < 0L || (gameTime - lastLocalAttackGameTime) > resetWindow;
        // If we haven't received the sync for a just-fired local strike yet, we already unsheathed locally
        boolean isBatto = data.isSheathed() && (!localAwaitingServerSync || comboExpired);

        int step;
        if (isBatto || comboExpired) {
            step = 0;
        } else if (localAwaitingServerSync) {
            step = localPredictedNextStep;
        } else {
            step = data.getComboIndex();
        }
        step = Mth.clamp(step, 0, 3);

        lastLocalAttackGameTime = gameTime;
        localPredictedNextStep = (step + 1) % 4;
        localAwaitingServerSync = true;

        int duration = resolveDurationTicks(step, isBatto);
        ACTIVE_ANIMS.put(localPlayer.getUUID(), new PlayerAnimEntry(step, isBatto, duration, true));
    }

    /**
     * Triggered when the client receives {@link SpawnWindSlashVfxPayload} from the server.
     * Reconciles seamlessly with any already-running local prediction to avoid double-reset stutter,
     * while starting fresh animations for remote multiplayer players.
     */
    public static void onSlashPayloadReceived(SpawnWindSlashVfxPayload payload, @Nullable LocalPlayer localPlayer) {
        UUID attackerId = payload.attackerId();
        if (attackerId == null) {
            return;
        }

        int step = Mth.clamp(payload.stepIndex(), 0, 3);
        boolean isBatto = payload.batto();
        int duration = resolveDurationTicks(step, isBatto);

        boolean isLocal = localPlayer != null && attackerId.equals(localPlayer.getUUID());
        if (isLocal) {
            localPredictedNextStep = (step + 1) % 4;
            if (localPlayer.level() != null) {
                lastLocalAttackGameTime = localPlayer.level().getGameTime();
            }

            PlayerAnimEntry existing = ACTIVE_ANIMS.get(attackerId);
            if (existing != null && existing.locallyPredicted && existing.animTicksElapsed <= 3) {
                // Reconcile authoritative step/Batto flag without rewinding elapsed ticks
                existing.activeStep = step;
                existing.isBatto = isBatto;
                existing.animDurationTicks = duration;
                existing.locallyPredicted = false;
                return;
            }
        }

        ACTIVE_ANIMS.put(attackerId, new PlayerAnimEntry(step, isBatto, duration, false));
    }

    /**
     * Reconciles local prediction flags when {@code SyncCombatStatePayload} arrives.
     */
    public static void onCombatStateSynced(Player player, RoninPlayerData data) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && player.getUUID().equals(mc.player.getUUID())) {
            localAwaitingServerSync = false;
            localPredictedNextStep = Mth.clamp(data.getComboIndex(), 0, 3);
        }

        // Cancel active slash animation if the player enters Cyclone Slash prep/dash
        if (data.getSheathingTicks() > 0 || data.getDashTicksRemaining() > 0) {
            ACTIVE_ANIMS.remove(player.getUUID());
        }
    }

    /**
     * Advances {@code animTicksElapsed} once per client tick on {@code END_CLIENT_TICK}.
     */
    public static void tick(Minecraft client) {
        if (client.level == null || client.player == null) {
            clear();
            return;
        }
        if (client.isPaused() || ACTIVE_ANIMS.isEmpty()) {
            return;
        }

        Iterator<Map.Entry<UUID, PlayerAnimEntry>> it = ACTIVE_ANIMS.entrySet().iterator();
        while (it.hasNext()) {
            PlayerAnimEntry entry = it.next().getValue();
            if (entry.startedThisTick) {
                entry.startedThisTick = false;
                continue;
            }
            entry.animTicksElapsed++;
            if (entry.animTicksElapsed >= entry.animDurationTicks) {
                it.remove();
            }
        }
    }

    /**
     * Samples the interpolated normalized attack progress {@code t = clamp((elapsed + partialTick) / duration, 0, 1)}
     * for the given player {@link UUID}, or returns {@code null} when no combo animation is active.
     */
    @Nullable
    public static Snapshot sample(@Nullable UUID playerId, float partialTick) {
        if (playerId == null) {
            return null;
        }
        PlayerAnimEntry entry = ACTIVE_ANIMS.get(playerId);
        if (entry == null || entry.animDurationTicks <= 0) {
            return null;
        }
        float clampedPartial = Mth.clamp(partialTick, 0.0f, 1.0f);
        float t = Mth.clamp((entry.animTicksElapsed + clampedPartial) / (float) entry.animDurationTicks, 0.0f, 1.0f);
        return new Snapshot(entry.activeStep, entry.isBatto, t);
    }

    /**
     * Returns the current 1-based Iaijutsu combo step ({@code 1..4}) while the combo window is active
     * for the local player, or {@code 0} when no combo chain is active.
     */
    public static int getActiveHudComboStep(@Nullable LocalPlayer localPlayer, RoninPlayerData data) {
        if (localPlayer == null || localPlayer.level() == null || data.isSheathed()) {
            return 0;
        }

        PlayerAnimEntry activeAnim = ACTIVE_ANIMS.get(localPlayer.getUUID());
        if (activeAnim != null) {
            return Mth.clamp(activeAnim.activeStep + 1, 1, 4);
        }

        int syncedComboIndex = data.getComboIndex();
        if (syncedComboIndex > 0) {
            return Mth.clamp(syncedComboIndex, 1, 4);
        }

        return 0;
    }

    public static void clear() {
        ACTIVE_ANIMS.clear();
        lastLocalAttackGameTime = -100L;
        localPredictedNextStep = 0;
        localAwaitingServerSync = false;
    }

    /**
     * Fast initial blade snap decelerating cleanly into the end of the cut (zanshin).
     */
    public static float easeOutCubic(float x) {
        float c = Mth.clamp(x, 0.0f, 1.0f);
        float inv = 1.0f - c;
        return 1.0f - inv * inv * inv;
    }

    /**
     * Smooth Hermite C1 blend for wind-ups and seamless return to guard posture.
     */
    public static float smoothStep(float x) {
        float c = Mth.clamp(x, 0.0f, 1.0f);
        return c * c * (3.0f - 2.0f * c);
    }

    /**
     * Computes normalized sub-range progress {@code [0..1]} within {@code [start..end]}.
     */
    public static float subRange(float t, float start, float end) {
        if (end <= start) {
            return 1.0f;
        }
        return Mth.clamp((t - start) / (end - start), 0.0f, 1.0f);
    }
}
