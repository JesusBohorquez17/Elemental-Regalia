package com.elementalregalia.set.ember;

import com.elementalregalia.registry.GeoRenderBridge;
import com.elementalregalia.registry.ModAttachments;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Signature recurve bow for the Ember Ranger (Colmillo de Ascua),
 * rendered in 3D via GeckoLib 4.8.5 with emissive volcanic cracks and articulated draw animation.
 * Firing and thermal charging are handled via Left Click; Right Click is intentionally left clean
 * and reserved for the active ability "Marca de Presa" (Milestone 10).
 */
public class EmberRecurveBowItem extends BowItem implements GeoItem {
    public static final RawAnimation IDLE_ANIM =
            RawAnimation.begin().thenLoop("animation.ember_recurve_bow.idle");
    public static final RawAnimation DRAW_ANIM =
            RawAnimation.begin().thenPlayAndHold("animation.ember_recurve_bow.draw");

    private static volatile Predicate<ItemDisplayContext> drawStatePredicate = ctx -> false;
    private static volatile Runnable clientEvadeCallback = () -> {
    };

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

    public EmberRecurveBowItem(Properties properties) {
        super(properties);
    }

    public static void setDrawStatePredicate(Predicate<ItemDisplayContext> predicate) {
        drawStatePredicate = predicate != null ? predicate : (ctx -> false);
    }

    public static void setClientEvadeCallback(Runnable callback) {
        clientEvadeCallback = callback != null ? callback : (() -> {
        });
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        ItemStack stack = player.getItemInHand(hand);
        if (!EmberRangerSet.INSTANCE.canUseActiveAbility(player)
                || ModAttachments.getEmberData(player).getAbilityCooldownTicks() > 0) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            clientEvadeCallback.run();
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer serverPlayer && PreyMarkHandler.tryActivate(serverPlayer, stack)) {
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        return false;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 0;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.NONE;
    }

    @Override
    public void createGeoRenderer(Consumer<GeoRenderProvider> consumer) {
        GeoRenderBridge.accept(this, consumer);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "bow_controller", 2, state -> {
            ItemDisplayContext perspective = state.getData(DataTickets.ITEM_RENDER_PERSPECTIVE);
            if (perspective != null && drawStatePredicate.test(perspective)) {
                return state.setAndContinue(DRAW_ANIM);
            }
            return state.setAndContinue(IDLE_ANIM);
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
