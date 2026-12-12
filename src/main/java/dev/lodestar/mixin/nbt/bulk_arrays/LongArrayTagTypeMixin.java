package dev.lodestar.mixin.nbt.bulk_arrays;

import dev.lodestar.util.BulkArrays;
import java.io.DataInput;
import java.io.IOException;
import net.minecraft.nbt.NbtAccounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

@Mixin(targets = "net.minecraft.nbt.LongArrayTag$1")
public abstract class LongArrayTagTypeMixin {
	/**
	 * @author Lodestar
	 * @reason bulk big-endian read, same accounting before reading
	 */
	@Overwrite
	private static long[] readAccounted(final DataInput input, final NbtAccounter accounter) throws IOException {
		accounter.accountBytes(24L);
		int length = input.readInt();
		accounter.accountBytes(8L, length);
		long[] data = new long[length];
		BulkArrays.readLongs(input, data);
		return data;
	}
}
