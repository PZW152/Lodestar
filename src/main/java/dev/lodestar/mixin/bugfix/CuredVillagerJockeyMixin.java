package dev.lodestar.mixin.bugfix;

import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ConversionParams;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** MC-200418: curing a baby zombie villager riding a chicken leaves a baby villager riding the chicken forever. */
@Mixin(Mob.class)
public abstract class CuredVillagerJockeyMixin {
	@Inject(method = "convertTo(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/entity/ConversionParams;Lnet/minecraft/world/entity/EntitySpawnReason;Lnet/minecraft/world/entity/ConversionParams$AfterConversion;)Lnet/minecraft/world/entity/Mob;", at = @At("RETURN"))
	private void lodestar$dismountChicken(EntityType<?> type, ConversionParams params, EntitySpawnReason reason, ConversionParams.AfterConversion<?> after,
		CallbackInfoReturnable<Mob> cir) {
		if ((Object) this instanceof ZombieVillager && cir.getReturnValue() instanceof Villager villager && villager.getVehicle() instanceof Chicken) {
			villager.stopRiding();
		}
	}
}
