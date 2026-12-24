/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.partition;

import static org.assertj.core.api.Assertions.assertThat;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.net.URLConnection;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.assertj.core.api.AbstractAssert;
import org.junit.jupiter.api.Test;

class LinkedClassesTest {
    private static final String RAN = LinkedClassesTest.class.getName() + ".ran";

    /** Its static code would run on the wrong thread and before the world is there. */
    static final class WithStaticCode {
        static {
            System.setProperty(RAN, "yes");
        }

        private WithStaticCode() {}
    }

    static final class WithoutItsLibrary {
        private WithoutItsLibrary() {}

        static AbstractAssert<?, ?> assertion() {
            return null;
        }
    }

    static final class WithItsLibrary {
        private WithItsLibrary() {}

        static Object map() {
            return new Int2ObjectOpenHashMap<>();
        }
    }

    static final class WithALogger {
        private WithALogger() {}

        static Log logger() {
            return LogFactory.getLog(WithALogger.class);
        }
    }

    @Test
    void start_shouldLoadTheClassesOfALibrary_onlyThoseNamedAlongTheWay() throws Exception {
        try (OwnLoader loader = new OwnLoader(placeOf(LinkedClassesTest.class), placeOf(Int2ObjectOpenHashMap.class))) {
            new LinkedClasses(loader).start();

            final String map = Int2ObjectOpenHashMap.class.getName();
            assertThat(loader.hasLoaded(map)).isTrue();
            assertThat(loader.hasLoaded(map + "$ValueIterator")).isTrue();
            // This class names it in a string, and it is of another jar.
            assertThat(loader.hasLoaded("it.unimi.dsi.fastutil.io.FastBufferedInputStream"))
                    .isFalse();
        }
    }

    @Test
    void start_shouldLoadAClass_itsLibraryNamesOnlyInAString() throws Exception {
        try (OwnLoader loader = new OwnLoader(placeOf(LinkedClassesTest.class), placeOf(LogFactory.class))) {
            new LinkedClasses(loader).start();

            assertThat(loader.hasLoaded("org.apache.commons.logging.impl.WeakHashtable$1"))
                    .isTrue();
        }
    }

    @Test
    void start_shouldLoadTheClassesAndRunNothingOfThem_alsoWhenALibraryIsMissing() throws Exception {
        try (OwnLoader loader = new OwnLoader(placeOf(LinkedClassesTest.class))) {
            final LinkedClasses classes = new LinkedClasses(loader);

            classes.start();

            assertThat(classes.isRunning()).isTrue();
            assertThat(loader.hasLoaded(WithStaticCode.class.getName())).isTrue();
            assertThat(loader.hasLoaded(WithoutItsLibrary.class.getName())).isTrue();
            assertThat(System.getProperty(RAN)).isNull();
        }
    }

    private static URL placeOf(Class<?> type) {
        return type.getProtectionDomain().getCodeSource().getLocation();
    }

    /** Sees what it is given and the JDK only, nothing of what this JVM has loaded already. */
    private static final class OwnLoader extends URLClassLoader {
        private OwnLoader(URL... classes) {
            super(classes, ClassLoader.getPlatformClassLoader());
        }

        /** The JVM shares the jar files it caches, and the end of this loader would close them under a test beside it. */
        @Override
        public InputStream getResourceAsStream(String name) {
            final URL found = getResource(name);
            if (found == null) {
                return null;
            }
            try {
                final URLConnection connection = found.openConnection();
                connection.setUseCaches(false);
                return connection.getInputStream();
            } catch (IOException e) {
                return null;
            }
        }

        private boolean hasLoaded(String name) {
            return findLoadedClass(name) != null;
        }
    }
}
