/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.partition;

import java.io.IOException;
import java.io.InputStream;
import java.lang.classfile.ClassFile;
import java.lang.classfile.constantpool.ClassEntry;
import java.lang.classfile.constantpool.PoolEntry;
import java.lang.classfile.constantpool.StringEntry;
import java.lang.constant.ClassDesc;
import java.net.URL;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.SmartLifecycle;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

/**
 * Loads and links every class of the server before the world runs, and every class of a library or the JDK they name,
 * and what those name in turn, a library also in a string for {@link Class#forName(String)}. Otherwise the JVM does it
 * when a class is first used, or when it compiles a method that has the class in its signature: it reads the jar, and the
 * world stands still for as long as the disk takes.
 */
@Slf4j
@RequiredArgsConstructor
class LinkedClasses implements SmartLifecycle {
    static final int PHASE = PartitionRuntime.PHASE - 128;

    private static final String ROOT = "app/l2nx/";
    private static final String SUFFIX = ".class";
    private static final String JDK = "jrt:";
    private static final Pattern CLASS_NAME = Pattern.compile("(?:[\\w$]+\\.)+[A-Z][\\w$]*");

    private final ClassLoader classLoader;
    private volatile boolean running;

    @Override
    public void start() {
        final long start = System.nanoTime();
        final Set<String> known = new HashSet<>();
        final Deque<String> toLink = new ArrayDeque<>();
        int linked = 0;
        int failed = 0;
        try {
            for (Resource file : new PathMatchingResourcePatternResolver(classLoader)
                    .getResources("classpath*:" + ROOT + "**/*" + SUFFIX)) {
                final String name = nameOf(file);
                if (known.add(name)) {
                    toLink.add(name);
                }
            }
            while (!toLink.isEmpty()) {
                final String type = toLink.poll();
                if (!link(type)) {
                    failed++;
                    continue;
                }
                linked++;
                for (String named : namesIn(type)) {
                    if (known.add(named)) {
                        toLink.add(named);
                    }
                }
            }
        } catch (IOException e) {
            log.warn("Classes are linked at their first use: the files of the classes cannot be read", e);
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

    /** {@code false} for a class that is not there or names one of an optional library that is not; nothing uses it then. */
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

    private Set<String> namesIn(String type) throws IOException {
        final Set<String> names = new HashSet<>();
        try (InputStream file = classLoader.getResourceAsStream(fileOf(type))) {
            if (file == null) {
                return names;
            }
            for (PoolEntry entry : ClassFile.of().parse(file.readAllBytes()).constantPool()) {
                if (entry instanceof ClassEntry named) {
                    final ClassDesc element = elementOf(named.asSymbol());
                    if (element.isClassOrInterface()) {
                        final String descriptor = element.descriptorString();
                        names.add(
                                descriptor.substring(1, descriptor.length() - 1).replace('/', '.'));
                    }
                } else if (entry instanceof StringEntry text && isItsOwn(type, text.stringValue())) {
                    names.add(text.stringValue());
                }
            }
        }
        return names;
    }

    /** A library names a class of its own jar to make it, one of another jar mostly to learn whether that is there. */
    private boolean isItsOwn(String type, String text) {
        if (!CLASS_NAME.matcher(text).matches()) {
            return false;
        }
        final String place = placeOf(type);
        return !place.startsWith(JDK) && place.equals(placeOf(text));
    }

    /** @return the jar or the directory, {@code null} when there is no such class */
    private String placeOf(String type) {
        final String file = fileOf(type);
        final URL found = classLoader.getResource(file);
        if (found == null) {
            return null;
        }
        final String url = found.toString();
        return url.substring(0, url.length() - file.length());
    }

    private static String fileOf(String type) {
        return type.replace('.', '/') + SUFFIX;
    }

    private static ClassDesc elementOf(ClassDesc type) {
        ClassDesc element = type;
        while (element.isArray()) {
            element = element.componentType();
        }
        return element;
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
