/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.partition;

import static org.assertj.core.api.Assertions.assertThat;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.net.URL;
import java.net.URLClassLoader;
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

    static final class WithANameInAString {
        private WithANameInAString() {}

        static String name() {
            return "it.unimi.dsi.fastutil.io.FastBufferedOutputStream";
        }
    }

    @Test
    void start_shouldLoadTheClassesOfALibrary_onlyThoseNamedAlongTheWay() throws Exception {
        try (OwnLoader loader = new OwnLoader(placeOf(LinkedClassesTest.class), placeOf(Int2ObjectOpenHashMap.class))) {
            new LinkedClasses(loader).start();

            final String map = Int2ObjectOpenHashMap.class.getName();
            assertThat(loader.hasLoaded(map)).isTrue();
            assertThat(loader.hasLoaded(map + "$ValueIterator")).isTrue();
            // As a name with dots it would be loaded: this class is read as well.
            assertThat(loader.hasLoaded("it/unimi/dsi/fastutil/io/FastBufferedReader".replace('/', '.')))
                    .isFalse();
        }
    }

    /** A library that makes its class by {@link Class#forName(String)} names it nowhere else. */
    @Test
    void start_shouldLoadAClass_namedOnlyInAString() throws Exception {
        try (OwnLoader loader = new OwnLoader(placeOf(LinkedClassesTest.class), placeOf(Int2ObjectOpenHashMap.class))) {
            new LinkedClasses(loader).start();

            assertThat(loader.hasLoaded(WithANameInAString.name())).isTrue();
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

        private boolean hasLoaded(String name) {
            return findLoadedClass(name) != null;
        }
    }
}
