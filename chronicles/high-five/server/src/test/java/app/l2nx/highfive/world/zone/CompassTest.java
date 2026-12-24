/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.zone;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.message.Surroundings;
import app.l2nx.highfive.message.view.SurroundingsShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.pvp.PvpFlag;
import app.l2nx.highfive.sevensigns.SevenSignsDungeon;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

@ExtendWith(WorldLoopExtension.class)
@ResourceLock(WorldLoopExtension.LOCK)
class CompassTest {
    private final Player player = mock(Player.class);
    private final Set<ZoneId> zones = EnumSet.noneOf(ZoneId.class);

    @BeforeEach
    void standInTheZones() {
        when(player.isInsideZone(any())).thenAnswer(call -> zones.contains(call.<ZoneId>getArgument(0)));
    }

    /** Zones overlap; the first of the row is the one that counts. */
    @ParameterizedTest(name = "{0} zones of the row and a Seven Signs dungeon {1}: {2}")
    @CsvSource({
        "0, false, ALTERED",
        "1, false, SIEGE",
        "2, false, PVP",
        "3, true, SEVEN_SIGNS",
        "3, false, PEACE",
        "4, false, PEACE",
        "5, false, GENERAL",
        "2, true, PVP",
        "5, true, SEVEN_SIGNS"
    })
    void read_shouldTellTheStrongestZone(int left, boolean dungeon, Surroundings expected) {
        final List<ZoneId> order = List.of(ZoneId.ALTERED, ZoneId.SIEGE, ZoneId.PVP, ZoneId.PEACE, ZoneId.NO_PVP);
        zones.addAll(order.subList(left, order.size()));
        WorldLoopExtension.runInPass(() -> SevenSignsDungeon.setInside(player, dungeon));

        read();

        verify(player).tell(new SurroundingsShown(expected));
    }

    @Test
    void read_shouldTellAPlaceOnce() {
        zones.add(ZoneId.PEACE);
        read();
        read();
        zones.remove(ZoneId.PEACE);
        zones.add(ZoneId.NO_PVP);
        read();
        verify(player, times(1)).tell(any(ViewEvent.class));

        zones.clear();
        read();
        verify(player).tell(new SurroundingsShown(Surroundings.GENERAL));
    }

    /** Who fought in the siege may not leave it into the open without a flag. */
    @ParameterizedTest
    @EnumSource(
            value = ZoneId.class,
            names = {"SIEGE", "PEACE", "PVP", "ALTERED"})
    void read_shouldFlagOnlyWhoWalksOutOfASiege(ZoneId from) {
        zones.add(from);
        read();
        assertThat(flag()).isZero();

        zones.clear();
        read();
        assertThat(flag()).isEqualTo(from == ZoneId.SIEGE ? 1 : 0);
    }

    @Test
    void read_shouldNotFlagWhoWalksFromASiegeIntoATown() {
        zones.add(ZoneId.SIEGE);
        read();
        zones.clear();
        zones.add(ZoneId.PEACE);
        read();
        assertThat(flag()).isZero();
    }

    private int flag() {
        return WorldLoopExtension.callInPass(() -> (int) PvpFlag.of(player));
    }

    private void read() {
        WorldLoopExtension.runInPass(() -> Compass.read(player));
    }
}
