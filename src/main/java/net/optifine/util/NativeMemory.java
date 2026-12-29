package net.optifine.util;

import com.sun.management.HotSpotDiagnosticMXBean;

import java.lang.management.BufferPoolMXBean;
import java.lang.management.ManagementFactory;

// direct buffer stats for F3. OptiFine reflected into sun.misc / jdk.internal.misc for these, which newer JDKs
// block anyway, the public management API gives the same numbers
public class NativeMemory {
	private static final BufferPoolMXBean directPool = findDirectPool();
	private static final long bufferMaximum = findMaxDirectMemory();

	public static long getBufferAllocated() {
		return directPool == null ? -1L : directPool.getMemoryUsed();
	}

	public static long getBufferMaximum() {
		return bufferMaximum;
	}

	private static BufferPoolMXBean findDirectPool() {
		for (BufferPoolMXBean pool : ManagementFactory.getPlatformMXBeans(BufferPoolMXBean.class)) {
			if ("direct".equals(pool.getName())) {
				return pool;
			}
		}

		return null;
	}

	private static long findMaxDirectMemory() {
		try {
			HotSpotDiagnosticMXBean hotspot = ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class);
			long max = Long.parseLong(hotspot.getVMOption("MaxDirectMemorySize").getValue());

			// 0 means it wasn't set, the JVM then allows as much direct memory as the max heap size
			return max > 0L ? max : Runtime.getRuntime().maxMemory();
		} catch (Throwable throwable) {
			return Runtime.getRuntime().maxMemory();
		}
	}
}
