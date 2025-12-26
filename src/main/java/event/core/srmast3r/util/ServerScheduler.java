package event.core.srmast3r.util;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

public class ServerScheduler {

    private static final List<ScheduledTask> tasks = new CopyOnWriteArrayList<>();
    private static final AtomicInteger taskCounter = new AtomicInteger(0);
    private static volatile boolean initialized = false;

    public static void init() {
        if (initialized) return;
        initialized = true;

        ServerTickEvents.START_SERVER_TICK.register(server -> {
            if (tasks.isEmpty()) return;

            for (ScheduledTask task : tasks) {
                if (task.isCancelled()) {
                    tasks.remove(task);
                    continue;
                }

                task.remainingTicks--;
                if (task.remainingTicks <= 0) {
                    try {
                        task.runnable.run(); // Ejecutar en el hilo principal del servidor
                    } catch (Exception e) {
                        System.err.println("Error ejecutando tarea programada #" + task.id);
                        e.printStackTrace();
                    }

                    if (task.isRepeating()) {
                        task.remainingTicks = task.intervalTicks;
                    } else {
                        tasks.remove(task);
                    }
                }
            }
        });
    }

    public static ScheduledTask runLater(MinecraftServer server, Runnable task, int delayTicks) {
        ScheduledTask scheduledTask = new ScheduledTask(task, delayTicks, false);
        tasks.add(scheduledTask);
        return scheduledTask;
    }

    public static ScheduledTask runRepeating(MinecraftServer server, Runnable task, int intervalTicks, int i) {
        ScheduledTask scheduledTask = new ScheduledTask(task, intervalTicks, true);
        tasks.add(scheduledTask);
        return scheduledTask;
    }

    public static void cancelTask(ScheduledTask task) {
        if (task != null) task.cancel();
    }

    public static class ScheduledTask {
        private final int id;
        private final Runnable runnable;
        private int remainingTicks;
        private final int intervalTicks;
        private final boolean repeating;
        private volatile boolean cancelled;

        ScheduledTask(Runnable runnable, int ticks, boolean repeating) {
            this.id = taskCounter.incrementAndGet();
            this.runnable = runnable;
            this.remainingTicks = ticks;
            this.intervalTicks = ticks;
            this.repeating = repeating;
            this.cancelled = false;
        }

        public int getId() {
            return id;
        }
        public boolean isRepeating() {
            return repeating;
        }
        public boolean isCancelled() {
            return cancelled;
        }
        public void cancel() {
            this.cancelled = true;
        }
        public int getRemainingTicks() {
            return remainingTicks;
        }
    }
}
