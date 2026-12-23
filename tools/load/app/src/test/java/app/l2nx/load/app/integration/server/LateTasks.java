/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.server;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.SplittableRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.task.TaskDecorator;

/**
 * Runs inside the server: one in four tasks off the world loop, saves among them, begins a moment late, as on a busy
 * machine. A writer that reads something of the live world is otherwise as good as never seen: it is done with it before
 * the game changes anything.
 */
@AutoConfiguration
@Slf4j
public class LateTasks {
    static final Pattern IN_FORCE = Pattern.compile("(One of \\d+) background tasks begins late");
    static final String SEED = "l2nx.crash.late-tasks-seed";

    private static final long LATE_MILLIS = 40;
    private static final int ONE_OF = 4;

    /** Spring Boot hands it to the pool of the background tasks. */
    @Bean
    public TaskDecorator lateTasksDecorator(@Value("${" + SEED + "}") long seed) {
        final SplittableRandom random = new SplittableRandom(seed);
        final AtomicBoolean inForce = new AtomicBoolean();
        return task -> {
            // Of the first task, not of the start: a pool that does not ask would leave the test without late tasks.
            if (!inForce.getAndSet(true)) {
                log.info("One of {} background tasks begins late", ONE_OF);
            }
            final boolean late;
            synchronized (random) {
                late = random.nextInt(ONE_OF) == 0;
            }
            return late ? () -> runLate(task) : task;
        };
    }

    private static void runLate(Runnable task) {
        try {
            TimeUnit.MILLISECONDS.sleep(LATE_MILLIS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        task.run();
    }

    /** For the class path of a server: this class alone, so that nothing else of the test gets into it. */
    static void installInto(Path classes) throws IOException {
        final String name = LateTasks.class.getName();
        final Path file = classes.resolve(name.replace('.', '/') + ".class");
        Files.createDirectories(file.getParent());
        try (InputStream compiled = LateTasks.class.getResourceAsStream(LateTasks.class.getSimpleName() + ".class")) {
            Files.write(file, compiled.readAllBytes());
        }
        final Path imports = classes.resolve("META-INF/spring/" + AutoConfiguration.class.getName() + ".imports");
        Files.createDirectories(imports.getParent());
        Files.writeString(imports, name);
    }
}
