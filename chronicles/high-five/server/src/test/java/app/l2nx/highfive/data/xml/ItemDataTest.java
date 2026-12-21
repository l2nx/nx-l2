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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Isolated;

// Static singletons read the datapack root on first use; a test running meanwhile would load them from this one.
@ExtendWith(WorldLoopExtension.class)
@Isolated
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
        @Test
        void load_shouldFailNamingTheLure_whenALureHasNoGutsCheckMultiplier() throws IOException {
            final Path items = Files.createDirectories(datapack.resolve("data/stats/items"));
            Files.writeString(items.resolve("06500-06599.xml"), """
                <?xml version="1.0" encoding="UTF-8"?>
                <list>
                	<item id="6528" type="EtcItem" name="Event bait">
                		<set name="etcitem_type" val="LURE" />
                	</item>
                </list>
                """);

            assertThatThrownBy(() -> WorldLoopExtension.runInPass(() -> new ItemData().load()))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("guts_check_multiplier")
                    .hasMessageContaining("6528");
        }
    }
}
