package com.elementalregalia.set.storm;

import com.elementalregalia.ElementalRegalia;
import com.elementalregalia.config.ModConfig;
import com.elementalregalia.core.combat.CombatStyle;
import com.elementalregalia.core.combat.CombatStyleProvider;
import com.elementalregalia.registry.GeoRenderBridge;
import com.elementalregalia.registry.ModEffects;
import com.elementalregalia.set.thunder.BerserkerCombatStyle;
import com.elementalregalia.set.thunder.LightningJudgementHandler;
import com.elementalregalia.set.thunder.StormJarlMechanics;
import com.elementalregalia.set.thunder.StormJarlSet;
import net.fabricmc.fabric.api.item.v1.DefaultItemComponentEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.function.Consumer;

/**
 * Thunderfang bearded greataxe (Colmillo de Trueno) - Signature weapon of the Storm Jarl set.
 */
public class ThunderfangAxeItem extends AxeItem implements GeoItem, CombatStyleProvider {
    public static final double EXTRA_REACH = 0.25;
    private static final ResourceLocation REACH_MODIFIER_ID = ElementalRegalia.id("thunderfang_axe_reach");
    private static final RawAnimation IDLE_ANIM =
            RawAnimation.begin().thenLoop("animation.thunderfang_axe.idle");

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

    public ThunderfangAxeItem(ToolMaterial material, float attackDamage, float attackSpeed, Properties properties) {
        super(material, attackDamage, attackSpeed, properties);
    }

    /**
     * Appends the +0.25 block entity interaction range modifier to the registered axe item.
     */
    public static void registerReachAttribute(Item axeItem) {
        DefaultItemComponentEvents.MODIFY.register(ctx -> ctx.modify(axeItem, builder -> {
            ItemAttributeModifiers existing = axeItem.components().getOrDefault(
                    DataComponents.ATTRIBUTE_MODIFIERS,
                    ItemAttributeModifiers.EMPTY
            );
            ItemAttributeModifiers updated = existing.withModifierAdded(
                    Attributes.ENTITY_INTERACTION_RANGE,
                    new AttributeModifier(REACH_MODIFIER_ID, EXTRA_REACH, AttributeModifier.Operation.ADD_VALUE),
                    EquipmentSlotGroup.MAINHAND
            );
            builder.set(DataComponents.ATTRIBUTE_MODIFIERS, updated);
        }));
    }

    @Override
    public CombatStyle getCombatStyle() {
        return BerserkerCombatStyle.INSTANCE;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        ItemStack stack = player.getItemInHand(hand);
        if (!StormJarlSet.INSTANCE.canUseActiveAbility(player) || player.getCooldowns().isOnCooldown(stack)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer serverPlayer && LightningJudgementHandler.tryActivate(serverPlayer, stack)) {
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    public float getAttackDamageBonus(Entity target, float damage, DamageSource damageSource) {
        // Remate Berserker: +30% extra damage against Electrified targets while wearing the full Storm Jarl set
        if (target instanceof LivingEntity living
                && living.hasEffect(ModEffects.ELECTRIFIED)
                && damageSource.getEntity() instanceof Player attacker
                && StormJarlMechanics.hasFullSet(attacker)) {
            float bonus = Math.max(0.0f, ModConfig.get().electrifiedExecuteBonus);
            if (bonus > 0.0f) {
                return damage * bonus;
            }
        }
        return 0.0f;
    }

    @Override
    public void createGeoRenderer(Consumer<GeoRenderProvider> consumer) {
        GeoRenderBridge.accept(this, consumer);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "idle_controller", 5, state -> state.setAndContinue(IDLE_ANIM)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
