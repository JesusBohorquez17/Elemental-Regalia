package com.elementalregalia.set.wind;

import com.elementalregalia.ElementalRegalia;
import com.elementalregalia.config.ModConfig;
import com.elementalregalia.core.combat.CombatStyle;
import com.elementalregalia.core.combat.CombatStyleHandler;
import com.elementalregalia.core.combat.CombatStyleProvider;
import com.elementalregalia.core.combat.IaijutsuCombatStyle;
import com.elementalregalia.registry.GeoRenderBridge;
import com.elementalregalia.registry.ModAttachments;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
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
 * Typhoon Whisper (Katana Susurro de Tifon) - Signature weapon of the Wind Ronin set.
 * Stats: 7.5 base damage (+6.5 modifier), 1.9 attack speed (-2.1 modifier),
 * +0.5 entity interaction range, 1650 durability.
 */
public class TyphoonWhisperItem extends SwordItem implements GeoItem, CombatStyleProvider {
    private static final RawAnimation IDLE_ANIM =
            RawAnimation.begin().thenLoop("animation.typhoon_whisper.idle");

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private final DataComponentMap enhancedComponents;

    public TyphoonWhisperItem(
            ToolMaterial material,
            float attackDamageModifier,
            float attackSpeedModifier,
            double bonusEntityReach,
            Item.Properties properties
    ) {
        super(material, attackDamageModifier, attackSpeedModifier, properties);

        if (bonusEntityReach > 0.0) {
            ItemAttributeModifiers baseModifiers = super.components()
                    .getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
            ItemAttributeModifiers.Builder builder = ItemAttributeModifiers.builder();
            for (ItemAttributeModifiers.Entry entry : baseModifiers.modifiers()) {
                builder.add(entry.attribute(), entry.modifier(), entry.slot());
            }
            builder.add(
                    Attributes.ENTITY_INTERACTION_RANGE,
                    new AttributeModifier(
                            ElementalRegalia.id("typhoon_whisper_reach"),
                            bonusEntityReach,
                            AttributeModifier.Operation.ADD_VALUE
                    ),
                    EquipmentSlotGroup.MAINHAND
            );
            this.enhancedComponents = DataComponentMap.builder()
                    .addAll(super.components())
                    .set(DataComponents.ATTRIBUTE_MODIFIERS, builder.build())
                    .build();
        } else {
            this.enhancedComponents = null;
        }
    }

    @Override
    public CombatStyle getCombatStyle() {
        return IaijutsuCombatStyle.INSTANCE;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        ItemStack stack = player.getItemInHand(hand);
        if (!WindRoninSet.INSTANCE.canUseActiveAbility(player) || player.getCooldowns().isOnCooldown(stack)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer serverPlayer && CycloneSlashHandler.tryActivate(serverPlayer, stack)) {
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    public float getAttackDamageBonus(Entity target, float damage, DamageSource damageSource) {
        // Weapon Passive: Aerial Execution (+35% final damage against airborne targets)
        if (target instanceof LivingEntity living && !living.onGround() && !living.isInWater()) {
            float bonusMultiplier = Math.max(0.0f, ModConfig.get().aerialExecutionBonus);
            if (bonusMultiplier > 0.0f) {
                if (damageSource.getEntity() instanceof ServerPlayer serverPlayer) {
                    ModAttachments.getRoninData(serverPlayer)
                            .markPendingAerialHit(serverPlayer.serverLevel().getGameTime());
                }
                return damage * bonusMultiplier;
            }
        }
        return 0.0f;
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        boolean result = super.hurtEnemy(stack, target, attacker);
        if (attacker instanceof ServerPlayer serverPlayer && !CombatStyleHandler.isExecutingStyleAttack()) {
            WindRoninMechanics.onTyphoonWhisperHit(serverPlayer, target);
        }
        return result;
    }

    @Override
    public DataComponentMap components() {
        return enhancedComponents != null ? enhancedComponents : super.components();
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
