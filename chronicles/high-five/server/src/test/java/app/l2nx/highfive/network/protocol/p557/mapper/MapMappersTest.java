/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.cursedweapon.view.CursedWeaponsListed;
import app.l2nx.highfive.cursedweapon.view.CursedWeaponsLocated;
import app.l2nx.highfive.message.Surroundings;
import app.l2nx.highfive.message.view.MapShown;
import app.l2nx.highfive.message.view.SurroundingsShown;
import app.l2nx.highfive.message.view.TownMapShown;
import app.l2nx.highfive.network.protocol.Rows;
import app.l2nx.highfive.reflection.view.ReentryLocksShown;
import app.l2nx.highfive.residence.view.CastlesShown;
import app.l2nx.highfive.residence.view.ClanHallsShown;
import app.l2nx.highfive.residence.view.FortressMapShown;
import app.l2nx.highfive.residence.view.FortressesShown;
import app.l2nx.highfive.residence.view.SeedsShown;
import app.l2nx.highfive.residence.view.SeedsShown.Entrance;
import app.l2nx.highfive.residence.view.SeedsShown.Seed;
import app.l2nx.protocol.game.p557.wire.SExCursedWeaponList;
import app.l2nx.protocol.game.p557.wire.SExExistingCursedWeaponLocation;
import app.l2nx.protocol.game.p557.wire.SExInzoneWaitingInfo;
import app.l2nx.protocol.game.p557.wire.SExSetCompassZoneCode;
import app.l2nx.protocol.game.p557.wire.SExShowAgitInfo;
import app.l2nx.protocol.game.p557.wire.SExShowCastleInfo;
import app.l2nx.protocol.game.p557.wire.SExShowFortressInfo;
import app.l2nx.protocol.game.p557.wire.SExShowFortressMapInfo;
import app.l2nx.protocol.game.p557.wire.SExShowSeedMapInfo;
import app.l2nx.protocol.game.p557.wire.SShowMinimap;
import app.l2nx.protocol.game.p557.wire.SShowTownmap;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MapMappersTest {
    @ParameterizedTest
    @CsvSource({"ALTERED, 8", "SIEGE, 11", "PEACE, 12", "SEVEN_SIGNS, 13", "PVP, 14", "GENERAL, 15"})
    void compass_shouldHaveACodeForEachPlace(Surroundings surroundings, int code) {
        assertThat(packet(new SurroundingsShown(surroundings))).isEqualTo(new SExSetCompassZoneCode(code));
    }

    @Test
    void maps_shouldBeShown() {
        assertThat(packet(new MapShown(1665, 3))).isEqualTo(new SShowMinimap(1665, 3));
        assertThat(packet(new TownMapShown("A", 1, 2))).isEqualTo(new SShowTownmap("A", 1, 2));
    }

    @Test
    void residences_shouldBeShownWithTheirOwners() {
        assertThat(packet(
                        new CastlesShown(List.of(new CastlesShown.Row(1, "A", 15, Instant.ofEpochSecond(256), true)))))
                .isEqualTo(new SExShowCastleInfo(List.of(new SExShowCastleInfo.Castle(1, "A", 15, 256, true))));
        assertThat(packet(
                        new FortressesShown(List.of(new FortressesShown.Row(101, null, true, Duration.ofSeconds(5))))))
                .isEqualTo(new SExShowFortressInfo(List.of(new SExShowFortressInfo.Fortress(101, null, true, 5))));
        assertThat(packet(new ClanHallsShown(
                        List.of(new ClanHallsShown.Row(21, "A", "B", 0), new ClanHallsShown.Row(22, null, null, 1)))))
                .isEqualTo(new SExShowAgitInfo(List.of(
                        new SExShowAgitInfo.Hall(21, "A", "B", 1), new SExShowAgitInfo.Hall(22, null, null, 0))));
        assertThat(packet(new FortressMapShown(101, true, 2, List.of(false, true))))
                .isEqualTo(new SExShowFortressMapInfo(101, true, 2, List.of(false, true)));
    }

    @Test
    void seedsAndCursedWeapons_shouldBeShown() {
        assertThat(packet(new SeedsShown(
                        List.of(new Entrance(Seed.DESTRUCTION, 1, 2, 3, 1), new Entrance(Seed.INFINITY, 4, 5, 6, 1)))))
                .isEqualTo(new SExShowSeedMapInfo(
                        List.of(new SExShowSeedMapInfo.Seed(1, 2_771), new SExShowSeedMapInfo.Seed(2, 2_766))));
        assertThat(packet(new CursedWeaponsListed(List.of(8190)))).isEqualTo(new SExCursedWeaponList(List.of(8190)));
        assertThat(packet(new CursedWeaponsLocated(List.of(new CursedWeaponsLocated.Place(8190, true, 1, 2, 3)))))
                .isEqualTo(new SExExistingCursedWeaponLocation(
                        List.of(new SExExistingCursedWeaponLocation.Weapon(8190, true, 1, 2, 3))));
    }

    @Test
    void reentryLocks_shouldBeShownInSeconds() {
        assertThat(packet(new ReentryLocksShown(
                        true, 80, List.of(new ReentryLocksShown.Lock(81, Duration.ofMillis(90_900))))))
                .isEqualTo(new SExInzoneWaitingInfo(true, 80, List.of(new SExInzoneWaitingInfo.Lock(81, 90))));
        assertThat(packet(new ReentryLocksShown(false, null, List.of())))
                .isEqualTo(new SExInzoneWaitingInfo(false, SExInzoneWaitingInfo.NONE, List.of()));
    }

    private static Object packet(ViewEvent event) {
        return Rows.packet(
                Stream.of(
                                new MessageMappers(new MessageShownMapper(null, null)),
                                new ReflectionMappers(),
                                new ResidenceMappers(),
                                new CursedWeaponMappers())
                        .flatMap(table -> table.rows().stream())
                        .toList(),
                event);
    }
}
