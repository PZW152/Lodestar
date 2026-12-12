package dev.lodestar.client.util;

import dev.lodestar.Lodestar;
import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.util.concurrent.locks.LockSupport;

/**
 * Precise short sleeps on Windows. LockSupport.parkNanos waits in whole ticks of the system timer, 15.6 ms unless
 * a high timer resolution is in effect, and Windows 11 ignores the 1 ms request SDL makes as soon as the game window
 * is covered, minimised or on a screen that is off: a 2 ms frame-limiter sleep then takes 16-31 ms and the game
 * runs at ~30 fps with the settings at 260. A high-resolution waitable timer (Windows 10 1803+) wakes within a
 * fraction of a millisecond regardless. Anything else, or any failure: parkNanos as before.
 */
public final class HighResTimer {
	private static final MethodHandle CREATE;
	private static final MethodHandle SET;
	private static final MethodHandle WAIT;

	static {
		MethodHandle create = null, set = null, wait = null;
		if (System.getProperty("os.name", "").startsWith("Windows")) {
			try {
				Linker linker = Linker.nativeLinker();
				SymbolLookup k32 = SymbolLookup.libraryLookup("kernel32", Arena.global());
				create = linker.downcallHandle(k32.find("CreateWaitableTimerExW").orElseThrow(),
					FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));
				set = linker.downcallHandle(k32.find("SetWaitableTimer").orElseThrow(),
					FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS,
						ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
				wait = linker.downcallHandle(k32.find("WaitForSingleObject").orElseThrow(),
					FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
			} catch (Throwable t) {
				Lodestar.LOGGER.warn("High-resolution timer unavailable, frame limiter keeps parkNanos: {}", t.toString());
				create = set = wait = null;
			}
		}
		CREATE = create;
		SET = set;
		WAIT = wait;
	}

	private static final class PerThread {
		final MemorySegment handle;
		final MemorySegment due = Arena.global().allocate(ValueLayout.JAVA_LONG);

		PerThread(MemorySegment handle) {
			this.handle = handle;
		}
	}

	private static final ThreadLocal<PerThread> TIMER = ThreadLocal.withInitial(() -> {
		if (CREATE == null) return null;
		try {
			// CREATE_WAITABLE_TIMER_HIGH_RESOLUTION = 2, TIMER_ALL_ACCESS = 0x1F0003
			MemorySegment handle = (MemorySegment) CREATE.invokeExact(MemorySegment.NULL, MemorySegment.NULL, 2, 0x1F0003);
			return handle.address() == 0 ? null : new PerThread(handle);
		} catch (Throwable t) {
			return null;
		}
	});

	private HighResTimer() {
	}

	public static void sleepNanos(long nanos) {
		if (nanos <= 0) return;
		PerThread timer = TIMER.get();
		if (timer != null) {
			try {
				timer.due.set(ValueLayout.JAVA_LONG, 0, -Math.max(1, nanos / 100)); // relative, 100 ns units
				int ok = (int) SET.invokeExact(timer.handle, timer.due, 0, MemorySegment.NULL, MemorySegment.NULL, 0);
				if (ok != 0) {
					int ignored = (int) WAIT.invokeExact(timer.handle, -1);
					return;
				}
			} catch (Throwable ignored) {
				// fall through
			}
		}
		LockSupport.parkNanos(nanos);
	}
}
