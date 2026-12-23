/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.partition;

import java.io.IOException;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.SmartLifecycle;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

/**
 * Loads and links every class of the server before the world runs. Otherwise the JVM does it when a class is first used,
 * and the first player to log in uses so many that the world stands still meanwhile.
 */
@Slf4j
@RequiredArgsConstructor
class LinkedClasses implements SmartLifecycle {
    static final int PHASE = PartitionRuntime.PHASE - 128;

    private static final String ROOT = "app/l2nx/";
    private static final String SUFFIX = ".class";

    private final ClassLoader classLoader;
    private volatile boolean running;

    @Override
    public void start() {
        final long start = System.nanoTime();
        int linked = 0;
        int failed = 0;
        try {
            for (Resource file : new PathMatchingResourcePatternResolver(classLoader)
                    .getResources("classpath*:" + ROOT + "**/*" + SUFFIX)) {
                if (link(nameOf(file))) {
                    linked++;
                } else {
                    failed++;
                }
            }
        } catch (IOException e) {
            log.warn("The classes of the server are linked at their first use: they cannot be listed", e);
        }
        log.info(
                "Linked {} classes in {} ms, {} lack a library",
                linked,
                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start),
                failed);
        running = true;
    }

    private static String nameOf(Resource file) throws IOException {
        final String url = file.getURL().toString();
        return url.substring(url.lastIndexOf(ROOT), url.length() - SUFFIX.length())
                .replace('/', '.');
    }

    /** {@code false} for a class that names one of an optional library which is not there; nothing uses it then. */
    private boolean link(String name) {
        try {
            // Asked for its methods, the JVM links a class and runs none of its code, not even the static one.
            Class.forName(name, false, classLoader).getDeclaredMethods();
            return true;
        } catch (ClassNotFoundException | LinkageError e) {
            log.debug("{} is not linked", name, e);
            return false;
        }
    }

    @Override
    public void stop() {
        running = false;
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    @Override
    public int getPhase() {
        return PHASE;
    }
}
