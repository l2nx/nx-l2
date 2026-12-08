/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.serverpackets;

import static app.l2nx.codec.test.GoldenBytes.read;
import static app.l2nx.codec.test.GoldenBytes.written;
import static app.l2nx.codec.test.WireHex.d;
import static app.l2nx.codec.test.WireHex.h;
import static app.l2nx.codec.test.WireHex.s;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Frames captured from an Essence 557 server, the own character's object id replaced by 0x1079efa5. */
class TeleportPacketsTest {
    private static final int OWN = 0x1079efa5;
    private static final String OWN_HEX = "a5ef7910";

    private static ExGetBookMarkInfo.TeleportBookmark bookmark(
            int id, int x, int y, int z, String name, int icon, String tag) {
        return ExGetBookMarkInfo.TeleportBookmark.builder()
                .id(id)
                .x(x)
                .y(y)
                .z(z)
                .name(name)
                .icon(icon)
                .tag(tag)
                .build();
    }

    @Nested
    class ExGetBookMarkInfoCodec {
        @Test
        void read_shouldMatchTheCapturedFrame_whenTheCharacterHasNoSlots() {
            final String captured = "fe8500000000000000000000000000";

            final ExGetBookMarkInfo actual = read(captured.substring(6), ExGetBookMarkInfo::read);

            assertThat(actual)
                    .isEqualTo(ExGetBookMarkInfo.builder()
                            .slots(0)
                            .bookmarks(List.of())
                            .build());
            assertThat(written(actual::write)).isEqualTo(captured);
        }

        @Test
        void read_shouldMatchTheMobiusLayout_whenBookmarksFollow_notVerifiedAgainstACapture() {
            final String frame = "fe8500" + d(0) + d(3) + d(2)
                    + d(1) + d(16337) + d(51207) + d(-12712) + s("Town") + d(1) + s("hunt")
                    + d(2) + d(-71338) + d(258271) + d(-3104) + s("") + d(4) + s("");

            final ExGetBookMarkInfo actual = read(frame.substring(6), ExGetBookMarkInfo::read);

            assertThat(actual)
                    .isEqualTo(ExGetBookMarkInfo.builder()
                            .slots(3)
                            .bookmarks(List.of(
                                    bookmark(1, 16337, 51207, -12712, "Town", 1, "hunt"),
                                    bookmark(2, -71338, 258271, -3104, null, 4, null)))
                            .build());
            assertThat(written(actual::write)).isEqualTo(frame);
        }

        @Test
        void constructor_shouldRefuseAnEmptyName() {
            assertThatIllegalArgumentException().isThrownBy(() -> bookmark(1, 0, 0, 0, "", 1, null));
        }
    }

    @Nested
    class MagicSkillUseCodec {
        @Test
        void read_shouldMatchTheCapturedFrame_whenTheOwnCharacterCastsTeleport() {
            final String captured = "4800000000" + OWN_HEX + OWN_HEX
                    + "9c9e000001000000a00f0000ffffffff000000006f440000cbb70000d0cfffff000000006f440000cbb70000"
                    + "d0cfffff0000000000000000ffffffff";
            final MagicSkillUse.Point position =
                    MagicSkillUse.Point.builder().x(17519).y(47051).z(-12336).build();

            final MagicSkillUse actual = read(captured.substring(2), MagicSkillUse::read);

            assertThat(actual)
                    .isEqualTo(MagicSkillUse.builder()
                            .castingType(0)
                            .objectId(OWN)
                            .targetId(OWN)
                            .skillId(40604)
                            .skillLevel(1)
                            .hitTime(4000)
                            .reuseGroup(-1)
                            .reuseDelay(0)
                            .position(position)
                            .targetPosition(position)
                            .build());
            assertThat(written(actual::write)).isEqualTo(captured);
        }

        @Test
        void read_shouldMatchTheCapturedFrame_whenAnotherCreatureCasts() {
            final String captured = "48000000004d1901104d190110d6b8000001000000f4010000ffffffffca0f0100c53f0000b5b20000"
                    + "07d0ffff00000000c53f0000b5b2000007d0ffff0000000000000000ffffffff";

            final MagicSkillUse actual = read(captured.substring(2), MagicSkillUse::read);

            assertThat(actual.objectId()).isEqualTo(0x1001194d);
            assertThat(actual.skillId()).isEqualTo(47318);
            assertThat(actual.hitTime()).isEqualTo(500);
            assertThat(actual.reuseDelay()).isEqualTo(69578);
            assertThat(written(actual::write)).isEqualTo(captured);
        }

        @Test
        void read_shouldMatchTheMobiusLayout_whenAGroundPointAndAnActionFollow_notVerifiedAgainstACapture() {
            final String frame = "48" + d(0) + OWN_HEX + OWN_HEX + d(1) + d(2) + d(1500) + d(-1) + d(0)
                    + d(17519) + d(47051) + d(-12336) + h(0xFFFF) + h(1) + d(17600) + d(47100) + d(-12330)
                    + d(17519) + d(47051) + d(-12336) + d(1) + d(1016);

            final MagicSkillUse actual = read(frame.substring(2), MagicSkillUse::read);

            assertThat(actual.groundTarget()).isEqualTo(0xFFFF);
            assertThat(actual.groundPoint())
                    .isEqualTo(MagicSkillUse.Point.builder()
                            .x(17600)
                            .y(47100)
                            .z(-12330)
                            .build());
            assertThat(actual.actionId()).isEqualTo(1016);
            assertThat(written(actual::write)).isEqualTo(frame);
        }
    }

    @Test
    void magicSkillCanceled_shouldMatchTheCapturedFrame() {
        final String captured = "493cd22910";

        final MagicSkillCanceled actual = read(captured.substring(2), MagicSkillCanceled::read);

        assertThat(actual).isEqualTo(new MagicSkillCanceled(0x1029d23c));
        assertThat(written(actual::write)).isEqualTo(captured);
    }

    @Test
    void teleportToLocation_shouldMatchTheCapturedFrame() {
        final String captured = "22" + OWN_HEX + "d13f000007c8000058ceffff000000000000000000000000";

        final TeleportToLocation actual = read(captured.substring(2), TeleportToLocation::read);

        assertThat(actual).isEqualTo(new TeleportToLocation(OWN, 16337, 51207, -12712, 0));
        assertThat(written(actual::write)).isEqualTo(captured);
    }
}
