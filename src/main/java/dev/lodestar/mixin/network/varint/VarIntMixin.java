package dev.lodestar.mixin.network.varint;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.VarInt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

/**
 * VarInts prefix every packet and most fields. Size is computed branch-free from the bit length,
 * and the common 1- and 2-byte encodings are written with a single buffer call (as Krypton/Velocity do).
 * The produced bytes are identical to vanilla's.
 */
@Mixin(VarInt.class)
public abstract class VarIntMixin {
	/**
	 * @author Lodestar
	 * @reason branch-free size: ceil(bits / 7), with 0 needing one byte
	 */
	@Overwrite
	public static int getByteSize(final int value) {
		return (31 - Integer.numberOfLeadingZeros(value | 1)) / 7 + 1;
	}

	/**
	 * @author Lodestar
	 * @reason single writeByte/writeShort for the 1- and 2-byte cases
	 */
	@Overwrite
	public static ByteBuf write(final ByteBuf output, int value) {
		if ((value & 0xFFFFFF80) == 0) {
			output.writeByte(value);
		} else if ((value & 0xFFFFC000) == 0) {
			output.writeShort((value & 0x7F | 0x80) << 8 | (value >>> 7));
		} else {
			while ((value & -128) != 0) {
				output.writeByte(value & 127 | 128);
				value >>>= 7;
			}
			output.writeByte(value);
		}
		return output;
	}
}
