/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.cache;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("ServerConfig")
class HtmCacheTest {
    private static final String PAGE = "data/html/default/30001.htm";

    private final File root = ServerConfig.DATAPACK_ROOT;
    private Path file;

    @BeforeEach
    void write(@TempDir Path datapack) throws IOException {
        ServerConfig.DATAPACK_ROOT = datapack.toFile();
        file = datapack.resolve(PAGE);
        Files.createDirectories(file.getParent());
        Files.writeString(file, "<html><!-- who -->\n\tHello</html>");
    }

    @AfterEach
    void restore() {
        ServerConfig.DATAPACK_ROOT = root;
    }

    /** The world would stand still while a page is read. */
    @Test
    void getHtm_shouldReadNoFile_afterTheLoad() throws IOException {
        final HtmCache pages = WorldLoopExtension.callInPass(HtmCache::new);
        Files.delete(file);

        assertThat(WorldLoopExtension.callInPass(() -> pages.getHtm(null, PAGE)))
                .isEqualTo("<html>Hello</html>");
        assertThat(WorldLoopExtension.<Boolean>callInPass(() -> pages.contains(PAGE)))
                .isTrue();
    }

    @Test
    void getHtm_shouldFindNothing_whenThePageCameAfterTheLoad() throws IOException {
        final HtmCache pages = WorldLoopExtension.callInPass(HtmCache::new);
        final String later = "data/html/default/30002.htm";
        Files.writeString(file.resolveSibling("30002.htm"), "<html></html>");

        assertThat(WorldLoopExtension.callInPass(() -> pages.getHtm(null, later)))
                .isNull();
        WorldLoopExtension.runInPass(pages::reload);
        assertThat(WorldLoopExtension.callInPass(() -> pages.getHtm(null, later)))
                .isNotNull();
    }
}
