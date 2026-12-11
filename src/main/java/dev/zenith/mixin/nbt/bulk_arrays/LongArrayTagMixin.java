package dev.zenith.mixin.nbt.bulk_arrays;

import dev.zenith.util.BulkArrays;
import java.io.DataOutput;
import java.io.IOException;
import net.minecraft.nbt.LongArrayTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(LongArrayTag.class)
public abstract class LongArrayTagMixin {
	@Shadow private long[] data;

	/**
	 * @author Zenith
	 * @reason bulk big-endian write, identical bytes
	 */
	@Overwrite
	public void write(final DataOutput output) throws IOException {
		output.writeInt(this.data.length);
		BulkArrays.writeLongs(output, this.data);
	}
}
