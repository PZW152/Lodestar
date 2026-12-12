package dev.lodestar.client.mixin.network.fast_ip_ping;

import com.google.common.net.InetAddresses;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.UnknownHostException;
import java.util.Optional;
import net.minecraft.client.multiplayer.resolver.ResolvedServerAddress;
import net.minecraft.client.multiplayer.resolver.ServerAddressResolver;
import net.minecraft.client.multiplayer.resolver.ServerNameResolver;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Bug fix: a server entered as a literal IP ("192.168.1.5") is resolved with InetAddress.getByName, which records
 * no host name. The address block-list check then calls getHostName(), forcing a blocking reverse-DNS lookup
 * that can take several seconds per server on networks without PTR records, so the server list pings slowly
 * and "Connecting..." hangs. For IP literals we create the InetAddress with the literal as its host name,
 * exactly what the user typed, so no reverse lookup ever happens. Host names are resolved as before.
 */
@Mixin(ServerNameResolver.class)
public abstract class ServerNameResolverMixin {
	@Shadow @Final @Mutable private ServerAddressResolver resolver;

	@Inject(method = "<init>", at = @At("TAIL"))
	private void lodestar$wrapResolver(CallbackInfo ci) {
		final ServerAddressResolver delegate = this.resolver;
		this.resolver = address -> {
			String host = address.getHost();
			if (InetAddresses.isInetAddress(host)) {
				try {
					InetAddress literal = InetAddress.getByAddress(host, InetAddresses.forString(host).getAddress());
					return Optional.of(ResolvedServerAddress.from(new InetSocketAddress(literal, address.getPort())));
				} catch (UnknownHostException | IllegalArgumentException e) {
					// fall through to vanilla behaviour
				}
			}
			return delegate.resolve(address);
		};
	}
}
