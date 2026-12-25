/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.xml;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AdminDataTest {
    private static final int UNDEFINED_LEVEL = 12_345;

    private final AdminData levels = new AdminData();

    /** Nobody would be a game master any more, the one who asked for the reload included. */
    @Nested
    class Read {
        @Test
        void read_shouldRefuse_whenTheFilesGiveNoRights() {
            final AccessReader empty = new AccessReader() {
                @Override
                public void load() {}
            };

            assertThatThrownBy(empty::read).hasMessageContaining("AccessLevels.xml");
        }

        @Test
        void read_shouldNameTheFile_whenItIsNoXml(@TempDir Path folder) throws IOException {
            final Path broken = Files.writeString(
                    folder.resolve("AccessLevels.xml"),
                    "<list xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\" xsi:noNamespaceSchemaLocation=\""
                            + Path.of("data/xsd/AccessLevels.xsd").toUri() + "\">\n<access");
            final AccessReader reader = new AccessReader() {
                @Override
                public void load() {
                    parseFile(broken.toFile());
                }
            };

            assertThatThrownBy(reader::read)
                    .hasMessageContaining("AccessLevels.xml")
                    .hasMessageContaining("line 2");
        }
    }

    @Nested
    class GetAccessLevel {
        @Test
        void getAccessLevel_shouldLeaveTheLoadedLevelsAlone_whenTheLevelIsUndefined() {
            final boolean gm = levels.getAccessLevel(UNDEFINED_LEVEL).isGm();

            assertThat(gm).isFalse();
            assertThat(levels.hasAccessLevel(UNDEFINED_LEVEL)).isFalse();
        }
    }

    @Nested
    class IsGm {
        @ParameterizedTest(name = "level {0}")
        @CsvSource({"100, true", "70, true", "60, false", "0, false", "-1, false", UNDEFINED_LEVEL + ", false"})
        void isGm_shouldAnswerFromTheLoadedLevels(int accessLevel, boolean expected) {
            assertThat(levels.isGm(accessLevel)).isEqualTo(expected);
        }
    }

    @Nested
    class HasAccess {
        private static final String UNDEFINED_COMMAND = "admin_no_such_command";

        @Test
        void hasAccess_shouldAllowTheMasterLevelAndAskToConfirm_whenTheCommandHasNoRights() {
            final boolean actual = levels.hasAccess(UNDEFINED_COMMAND, levels.getMasterAccessLevel());

            assertThat(actual).isTrue();
            assertThat(levels.requireConfirm(UNDEFINED_COMMAND)).isTrue();
        }

        @Test
        void hasAccess_shouldRefuseALowerGmLevel_whenTheCommandHasNoRights() {
            assertThat(levels.hasAccess(UNDEFINED_COMMAND, levels.getAccessLevel(70)))
                    .isFalse();
        }
    }
}
