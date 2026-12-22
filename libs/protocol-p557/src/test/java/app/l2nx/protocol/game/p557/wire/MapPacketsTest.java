/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** Not confirmed by a client: no capture has these frames, and the layouts come from servers of protocols near 557. */
class MapPacketsTest {
    @ParameterizedTest(name = "{argumentSetName}")
    @MethodSource("frames")
    void write_shouldBeTheFrame(WirePacket packet, String expected) {
        final ByteBuf out = Unpooled.buffer();
        packet.write(out);

        assertThat(ByteBufUtil.hexDump(out)).isEqualTo(expected);
    }

    static Stream<Arguments> frames() {
        return Stream.of(
                argumentSet("map", new SShowMinimap(1665, 3), "a3" + "81060000" + "03"),
                argumentSet("town map", new SShowTownmap("A", 1, 2), "ea" + "41000000" + "01000000" + "02000000"),
                argumentSet("compass", new SExSetCompassZoneCode(12), "fe3300" + "0c000000"),
                argumentSet(
                        "castles",
                        new SExShowCastleInfo(List.of(new SExShowCastleInfo.Castle(1, null, 15, 256, true))),
                        "fe1400" + "01000000" + "01000000" + "0000" + "0f000000" + "00010000" + "01" + "00"),
                argumentSet(
                        "fortresses",
                        new SExShowFortressInfo(List.of(new SExShowFortressInfo.Fortress(101, "A", true, 5))),
                        "fe1500" + "01000000" + "65000000" + "41000000" + "01000000" + "05000000"),
                argumentSet(
                        "clan halls",
                        new SExShowAgitInfo(List.of(new SExShowAgitInfo.Hall(21, "A", "B", 1))),
                        "fe1600" + "01000000" + "15000000" + "41000000" + "42000000" + "01000000"),
                argumentSet(
                        "fortress map",
                        new SExShowFortressMapInfo(101, true, 2, List.of(false, true)),
                        "fe7e00" + "65000000" + "01000000" + "02000000" + "00000000" + "01000000"),
                argumentSet(
                        "cursed weapons", new SExCursedWeaponList(List.of(8190)), "fe4700" + "01000000" + "fe1f0000"),
                argumentSet(
                        "their places",
                        new SExExistingCursedWeaponLocation(
                                List.of(new SExExistingCursedWeaponLocation.Weapon(8190, true, 1, 2, 3))),
                        "fe4800" + "01000000" + "fe1f0000" + "01000000" + "010000000200000003000000"),
                argumentSet(
                        "seeds",
                        new SExShowSeedMapInfo(List.of(new SExShowSeedMapInfo.Seed(1, 2771))),
                        "fea200" + "01000000" + "01000000" + "d30a0000"),
                argumentSet("ask for a fortress map", new CExShowFortressMapInfo(101), "d04500" + "65000000"));
    }
}
