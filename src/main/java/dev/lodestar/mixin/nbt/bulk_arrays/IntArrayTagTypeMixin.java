package dev.lodestar.mixin.nbt.bulk_arrays;

import dev.lodestar.util.BulkArrays;
import java.io.DataInput;
import java.io.IOException;
import net.minecraft.nbt.NbtAccounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

@Mixin(targets = "net.minecraft.nbt.IntArrayTag$1")
public abstract class IntArrayTagTypeMixin {
	/**
	 * @author Lodestar
	 * @reason bulk big-endian read, same accounting before reading
	 */
	@Overwrite
	private static int[] readAccounted(final DataInput input, final NbtAccounter accounter) throws IOException {
		accounter.accountBytes(24L);
		int length = input.readInt();
		accounter.accountBytes(4L, length);
		int[] data = new int[length];
		BulkArrays.readInts(input, data);
		return data;
	}
}
