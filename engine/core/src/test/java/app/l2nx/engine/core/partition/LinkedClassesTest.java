/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.partition;

import static org.assertj.core.api.Assertions.assertThat;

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

    @Test
    void start_shouldLoadTheClassesAndRunNothingOfThem_alsoWhenALibraryIsMissing() throws Exception {
        final URL tests =
                LinkedClassesTest.class.getProtectionDomain().getCodeSource().getLocation();
        try (OwnLoader loader = new OwnLoader(tests)) {
            final LinkedClasses classes = new LinkedClasses(loader);

            classes.start();

            assertThat(classes.isRunning()).isTrue();
            assertThat(loader.hasLoaded(WithStaticCode.class.getName())).isTrue();
            assertThat(loader.hasLoaded(WithoutItsLibrary.class.getName())).isTrue();
            assertThat(System.getProperty(RAN)).isNull();
        }
    }

    /** Sees the tests and the JDK only: neither our libraries nor what this JVM has loaded already. */
    private static final class OwnLoader extends URLClassLoader {
        private OwnLoader(URL classes) {
            super(new URL[] {classes}, ClassLoader.getPlatformClassLoader());
        }

        private boolean hasLoaded(String name) {
            return findLoadedClass(name) != null;
        }
    }
}
