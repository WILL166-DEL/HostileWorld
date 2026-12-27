package com.hostileworld.util;

import java.util.Comparator;
import java.util.PriorityQueue;

import net.minecraft.server.MinecraftServer;

import com.hostileworld.HostileWorld;

/** Runs small jobs a few ticks later. Costs nothing on ticks where no job is due. */
public final class TaskScheduler {
	private static final int MAX_TASKS_PER_TICK = 64;

	private record Task(long dueTick, long order, Runnable action, Runnable onShutdown) {
	}

	private static final PriorityQueue<Task> QUEUE =
			new PriorityQueue<>(Comparator.comparingLong(Task::dueTick).thenComparingLong(Task::order));
	private static long now;
	private static long nextOrder;

	private TaskScheduler() {
	}

	public static void in(int ticks, Runnable action) {
		in(ticks, action, null);
	}

	/** @param onShutdown runs instead of {@code action} if the server stops first; may be null */
	public static void in(int ticks, Runnable action, Runnable onShutdown) {
		QUEUE.add(new Task(now + Math.max(1, ticks), nextOrder++, action, onShutdown));
	}

	public static void tick(MinecraftServer server) {
		now++;

		for (int i = 0; i < MAX_TASKS_PER_TICK && !QUEUE.isEmpty() && QUEUE.peek().dueTick() <= now; i++) {
			run(QUEUE.poll().action());
		}
	}

	public static void shutdown() {
		while (!QUEUE.isEmpty()) {
			Task task = QUEUE.poll();
			if (task.onShutdown() != null) run(task.onShutdown());
		}
	}

	private static void run(Runnable action) {
		try {
			action.run();
		} catch (RuntimeException e) {
			// A failed prank must never take the server down with it.
			HostileWorld.LOGGER.error("A scheduled event failed", e);
		}
	}
}
