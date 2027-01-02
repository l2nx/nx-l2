/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.cache;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.reload.Reload;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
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
@ResourceLock("GameSettings.OLYMPIAD")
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
        reload(WorldLoopExtension.callInPass(pages::all));
        assertThat(WorldLoopExtension.callInPass(() -> pages.getHtm(null, later)))
                .isNotNull();
    }

    @Test
    void only_shouldReplaceThePageAndLeaveTheOthers() throws IOException {
        final HtmCache pages = WorldLoopExtension.callInPass(HtmCache::new);
        final Path other = file.resolveSibling("30002.htm");
        Files.writeString(other, "<html>New</html>");
        Files.delete(file);

        reload(WorldLoopExtension.callInPass(() -> pages.only(other.toFile())));

        assertThat(WorldLoopExtension.callInPass(() -> pages.getHtm(null, "data/html/default/30002.htm")))
                .isEqualTo("<html>New</html>");
        assertThat(WorldLoopExtension.<Boolean>callInPass(() -> pages.contains(PAGE)))
                .isTrue();
    }

    @Test
    void only_shouldRefuseWithTheName_whenThereIsNoSuchPage() {
        final HtmCache pages = WorldLoopExtension.callInPass(HtmCache::new);

        final Reload<?> missing = WorldLoopExtension.callInPass(
                () -> pages.only(file.resolveSibling("30003.htm").toFile()));

        assertThatThrownBy(missing::read).hasMessageContaining("30003.htm");
    }

    @Test
    void pagesIn_shouldNameThePagesOfTheFolder_andNoneOfAnother() throws IOException {
        final Path guide = Files.createDirectories(file.resolveSibling("guide/map"));
        for (String page : List.of("guide/one.htm", "guide/two.html", "guide/map/three.htm", "guides.htm")) {
            Files.writeString(file.resolveSibling(page), "<html></html>");
        }
        Files.writeString(guide.resolveSibling("readme.txt"), "No page");

        final HtmCache pages = WorldLoopExtension.callInPass(HtmCache::new);

        assertThat(WorldLoopExtension.callInPass(() -> pages.pagesIn("data/html/default/guide")))
                .containsExactlyInAnyOrder("one.htm", "two.html");
    }

    @Test
    void getHtm_shouldShowTheNewValue_afterTheSettingsHaveChanged() throws IOException {
        Files.writeString(file, "<html>Select %l2nx.olympiad.match.buffs% buffs</html>");
        try (ChangedSetting<?> buffs = ChangedSetting.of(GameSettings.OLYMPIAD, "match.buffs=3")) {
            final HtmCache pages = WorldLoopExtension.callInPass(HtmCache::new);
            assertThat(shown(pages)).isEqualTo("<html>Select 3 buffs</html>");

            buffs.to("match.buffs=8");
            WorldLoopExtension.runInPass(pages::settingsChanged);

            assertThat(shown(pages)).isEqualTo("<html>Select 8 buffs</html>");
        }
    }

    @Test
    void settingsChanged_shouldKeepThePage_thatNamesNoSettingAnyMore() throws IOException {
        Files.writeString(file, "<html>Select %l2nx.olympiad.match.buffs% buffs</html>");
        final HtmCache pages = WorldLoopExtension.callInPass(HtmCache::new);
        Files.writeString(file, "<html>Select some buffs</html>");
        reload(WorldLoopExtension.callInPass(() -> pages.only(file.toFile())));

        WorldLoopExtension.runInPass(pages::settingsChanged);

        assertThat(shown(pages)).isEqualTo("<html>Select some buffs</html>");
    }

    @Test
    void load_shouldRefuseAPage_thatNamesAnUnknownSetting() throws IOException {
        Files.writeString(file, "<html>%l2nx.olympiad.match.buff%</html>");

        assertThatThrownBy(() -> WorldLoopExtension.callInPass(HtmCache::new))
                .hasStackTraceContaining("30001.htm")
                .hasStackTraceContaining("l2nx.olympiad.match.buff");
    }

    private static String shown(HtmCache pages) {
        return WorldLoopExtension.callInPass(() -> pages.getHtm(null, PAGE));
    }

    private static <T> void reload(Reload<T> reload) {
        try {
            final T read = reload.read();
            WorldLoopExtension.runInPass(() -> reload.swap(read));
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }
}
