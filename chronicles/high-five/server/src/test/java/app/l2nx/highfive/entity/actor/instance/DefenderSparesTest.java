/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.instance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.FortSiege;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.mechanics.siege.clanhalls.ClanHallSiegeEngine;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class DefenderSparesTest {
    private static final int HIRED = 7;

    private final Defender guard = mock(Defender.class, CALLS_REAL_METHODS);
    private final Castle castle = mock(Castle.class);
    private final Fort fort = mock(Fort.class);
    private final SiegableHall hall = mock(SiegableHall.class);
    private final Clan holder = mock(Clan.class);

    @BeforeEach
    void residences() {
        ReflectionTestUtils.setField(guard, "allies", new HashSet<>());
        final Siege siege = mock(Siege.class);
        when(siege.checkIsDefender(holder)).thenReturn(true);
        when(castle.getSiege()).thenReturn(siege);
        final FortSiege fortSiege = mock(FortSiege.class);
        when(fortSiege.checkIsDefender(holder)).thenReturn(true);
        when(fort.getSiege()).thenReturn(fortSiege);
        final ClanHallSiegeEngine hallSiege = mock(ClanHallSiegeEngine.class);
        when(hall.getSiege()).thenReturn(hallSiege);
        guards(null, null);
    }

    @Test
    void spares_shouldSpareTheClanThatHoldsTheCastle() {
        guards(castle, null);

        assertThat(spares(holder, 1)).isTrue();
        assertThat(spares(mock(Clan.class), 1)).isFalse();
    }

    @Test
    void spares_shouldSpareTheClanThatHoldsTheFort_whenNoCastleIsNear() {
        assertThat(spares(holder, 1)).isTrue();
        assertThat(spares(null, 1)).isFalse();
    }

    @Test
    void spares_shouldSpareOnlyThoseAHallHasHiredItFor() {
        guards(castle, hall);
        WorldLoopExtension.runInPass(() -> guard.serve(List.of(HIRED)));

        assertThat(spares(null, HIRED)).isTrue();
        assertThat(spares(holder, 1)).isFalse();
    }

    @Test
    void spares_shouldGoByTheFortItStandsIn_whenAHallIsNear() {
        guards(null, hall);
        ReflectionTestUtils.setField(guard, "fort", fort);

        assertThat(spares(holder, 1)).isTrue();
    }

    private void guards(Castle nearCastle, SiegableHall nearHall) {
        doReturn(nearCastle).when(guard).getCastle(anyLong());
        doReturn(nearHall).when(guard).getConquerableHall();
        doReturn(fort).when(guard).getFort();
    }

    private boolean spares(Clan clan, int objectId) {
        final Player player = mock(Player.class);
        when(player.getClan()).thenReturn(clan);
        when(player.getObjectId()).thenReturn(objectId);
        return WorldLoopExtension.callInPass(() -> guard.spares(player));
    }
}
