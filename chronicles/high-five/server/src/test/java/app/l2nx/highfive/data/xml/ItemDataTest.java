/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.xml;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Isolated;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

// Static singletons read the datapack root on first use; a test running meanwhile would load them from this one.
@ExtendWith(WorldLoopExtension.class)
@Isolated
@ResourceLock("ServerConfig")
class ItemDataTest {
    @TempDir
    private Path datapack;

    private File datapackRoot;

    @BeforeEach
    void pointAtTheDatapack() {
        datapackRoot = ServerConfig.DATAPACK_ROOT;
        ServerConfig.DATAPACK_ROOT = datapack.toFile();
    }

    @AfterEach
    void restoreTheDatapack() {
        ServerConfig.DATAPACK_ROOT = datapackRoot;
    }

    @Nested
    class Load {
        private static final String GUTS = set("guts_check_multiplier", "100");

        @ParameterizedTest(name = "{0}")
        @MethodSource("incompleteLures")
        void load_shouldFailNamingTheLure_whenALureLacksItsFishingData(String defect, String sets) throws IOException {
            final Path items = Files.createDirectories(datapack.resolve("data/stats/items"));
            Files.writeString(
                    items.resolve("06500-06599.xml"), """
                <?xml version="1.0" encoding="UTF-8"?>
                <list xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xsi:noNamespaceSchemaLocation="%s">
                	<item id="6528" type="EtcItem" name="Event bait">
                		<set name="etcitem_type" val="LURE" />
                		%s
                	</item>
                </list>
                """.formatted(new File("data/xsd/items.xsd").toURI(), sets));

            assertThatThrownBy(() -> WorldLoopExtension.runInPass(() -> new ItemData().load()))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("guts_check_multiplier")
                    .hasMessageContaining("fish_groups")
                    .hasMessageContaining("6528");
        }

        static Stream<Arguments> incompleteLures() {
            return Stream.of(
                    Arguments.of("no guts check multiplier", set("fish_groups", "swift:1")),
                    Arguments.of("no fish groups", GUTS),
                    Arguments.of("unknown group", GUTS + set("fish_groups", "swift:1;shark:1")),
                    Arguments.of("group without a weight", GUTS + set("fish_groups", "swift:1;ugly")),
                    Arguments.of("zero weight", GUTS + set("fish_groups", "swift:1;ugly:0")),
                    Arguments.of("repeated group", GUTS + set("fish_groups", "swift:1;swift:2")));
        }

        private static String set(String name, String value) {
            return "<set name=\"%s\" val=\"%s\" />".formatted(name, value);
        }
    }
}
