package dev.bloodmagic.item;

import net.minecraft.component.type.FoodComponent;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.world.World;

/** A condensed clot of alchemical blood that temporarily empowers its consumer. */
public final class BloodEssenceItem extends Item {
    public BloodEssenceItem(Settings settings) {
        super(settings.food(new FoodComponent.Builder()
                .nutrition(2)
                .saturationModifier(0.2F)
                .alwaysEdible()
                .build()));
    }

    @Override
    public ItemStack finishUsing(ItemStack stack, World world, LivingEntity user) {
        ItemStack result = super.finishUsing(stack, world, user);
        if (!world.isClient && user instanceof PlayerEntity player) {
            // A short, aggressive blood surge: power, speed, resistance and a quick regenerative pulse.
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, 20 * 35, 1, false, true, true));
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 20 * 35, 0, false, true, true));
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 20 * 20, 0, false, true, true));
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 20 * 5, 1, false, true, true));
            world.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.ENTITY_WARDEN_HEARTBEAT, SoundCategory.PLAYERS, 0.8F, 1.35F);
        }
        return result;
    }
}
