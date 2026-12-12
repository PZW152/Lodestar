package dev.lodestar.mixin.bugfix;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.boss.enderdragon.phases.DragonDeathPhase;
import net.minecraft.world.entity.boss.enderdragon.phases.DragonHoldingPatternPhase;
import net.minecraft.world.entity.boss.enderdragon.phases.DragonLandingApproachPhase;
import net.minecraft.world.entity.boss.enderdragon.phases.DragonLandingPhase;
import net.minecraft.world.entity.boss.enderdragon.phases.DragonTakeoffPhase;
import net.minecraft.world.level.levelgen.Heightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * MC-88371: the dragon steers to the top block of the exit portal column. If players dig the portal out, that column
 * is empty down to the void and the dragon dives into the void (and dies there with no drops).
 * An empty column now resolves to y=64, the height of the vanilla island surface.
 */
@Mixin({DragonDeathPhase.class, DragonHoldingPatternPhase.class, DragonLandingApproachPhase.class, DragonLandingPhase.class, DragonTakeoffPhase.class})
public abstract class DragonVoidPodiumMixin {
	@WrapOperation(method = "*", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;getHeightmapPos(Lnet/minecraft/world/level/levelgen/Heightmap$Types;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/BlockPos;"))
	private BlockPos lodestar$notIntoTheVoid(ServerLevel level, Heightmap.Types type, BlockPos pos, Operation<BlockPos> original) {
		BlockPos top = original.call(level, type, pos);
		return top.getY() <= level.getMinY() ? top.atY(64) : top;
	}
}
