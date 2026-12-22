/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.Mockito.mock;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.cursedweapon.view.CursedWeaponsListed;
import app.l2nx.highfive.cursedweapon.view.CursedWeaponsLocated;
import app.l2nx.highfive.message.Surroundings;
import app.l2nx.highfive.message.view.MapShown;
import app.l2nx.highfive.message.view.SurroundingsShown;
import app.l2nx.highfive.message.view.TownMapShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.residence.view.CastlesShown;
import app.l2nx.highfive.residence.view.ClanHallsShown;
import app.l2nx.highfive.residence.view.FortressMapShown;
import app.l2nx.highfive.residence.view.FortressesShown;
import app.l2nx.highfive.residence.view.SeedsShown;
import app.l2nx.highfive.residence.view.SeedsShown.Entrance;
import app.l2nx.highfive.residence.view.SeedsShown.Seed;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class MapMappersTest {
    @ParameterizedTest(name = "{argumentSetName}")
    @MethodSource("frames")
    void map_shouldWriteTheFrame(ViewEvent event, String expected) {
        final ByteBuf frame = new P267Mappers(
                        List.of(),
                        List.of(new MessageMappers(null, null), new ResidenceMappers(), new CursedWeaponMappers()))
                .serialize(event, mock(GameClient.class), UnpooledByteBufAllocator.DEFAULT)
                .getFirst();
        try {
            assertThat(ByteBufUtil.hexDump(frame, 2, frame.readableBytes() - 2)).isEqualTo(expected);
        } finally {
            frame.release();
        }
    }

    static Stream<Arguments> frames() {
        return Stream.of(
                argumentSet("map", new MapShown(1665, 3), "a3" + "81060000" + "03"),
                argumentSet("town map", new TownMapShown("A", 1, 2), "ea" + "41000000" + "01000000" + "02000000"),
                argumentSet("altered", new SurroundingsShown(Surroundings.ALTERED), "fe3300" + "08000000"),
                argumentSet("siege", new SurroundingsShown(Surroundings.SIEGE), "fe3300" + "0b000000"),
                argumentSet("peace", new SurroundingsShown(Surroundings.PEACE), "fe3300" + "0c000000"),
                argumentSet("seven signs", new SurroundingsShown(Surroundings.SEVEN_SIGNS), "fe3300" + "0d000000"),
                argumentSet("pvp", new SurroundingsShown(Surroundings.PVP), "fe3300" + "0e000000"),
                argumentSet("general", new SurroundingsShown(Surroundings.GENERAL), "fe3300" + "0f000000"),
                argumentSet(
                        "castles",
                        new CastlesShown(List.of(
                                new CastlesShown.Row(1, "A", 15, Instant.ofEpochSecond(256), true),
                                new CastlesShown.Row(2, null, 0, Instant.EPOCH, false))),
                        "fe1400" + "02000000" + "01000000" + "41000000" + "0f000000" + "00010000" + "02000000" + "0000"
                                + "00000000" + "00000000"),
                argumentSet(
                        "fortresses",
                        new FortressesShown(List.of(new FortressesShown.Row(101, "A", true, Duration.ofSeconds(5)))),
                        "fe1500" + "01000000" + "65000000" + "41000000" + "01000000" + "05000000"),
                argumentSet(
                        "clan halls",
                        new ClanHallsShown(List.of(
                                new ClanHallsShown.Row(21, "A", "B", 0), new ClanHallsShown.Row(22, null, null, 3))),
                        "fe1600" + "02000000" + "15000000" + "41000000" + "42000000" + "01000000" + "16000000" + "0000"
                                + "0000" + "00000000"),
                argumentSet(
                        "fortress map",
                        new FortressMapShown(101, true, 3, List.of(false, true, false)),
                        "fe7d00" + "65000000" + "01000000" + "03000000" + "00000000" + "01000000" + "00000000"),
                argumentSet(
                        "seeds",
                        new SeedsShown(List.of(
                                new Entrance(Seed.DESTRUCTION, 1, 2, 3, 1), new Entrance(Seed.INFINITY, 4, 5, 6, 1))),
                        "fea100" + "02000000" + "010000000200000003000000" + "d30a0000" + "040000000500000006000000"
                                + "ce0a0000"),
                argumentSet(
                        "cursed weapons", new CursedWeaponsListed(List.of(8190)), "fe4600" + "01000000" + "fe1f0000"),
                argumentSet(
                        "their places",
                        new CursedWeaponsLocated(List.of(new CursedWeaponsLocated.Place(8190, true, 1, 2, 3))),
                        "fe4700" + "01000000" + "fe1f0000" + "01000000" + "010000000200000003000000"));
    }
}
