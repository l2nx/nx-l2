/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.conquerablehalls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.mechanics.siege.clanhalls.ClanHallSiegeEngine;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.siege.model.FlagWarAttacker;
import app.l2nx.highfive.scripts.conquerablehalls.BanditStronghold.BanditStronghold;
import app.l2nx.highfive.scripts.conquerablehalls.WildBeastReserve.WildBeastReserve;
import java.lang.reflect.Field;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class FlagWarRegistrationTest {
    private static final int FIRST = 268_439_201;
    private static final int SECOND = 268_439_202;
    private static final int THIRD = 268_439_203;

    private final HeldItems items = new HeldItems();
    private final SiegableHall hall = mock(SiegableHall.class);

    @AfterEach
    void releaseTheItems() {
        WorldLoopExtension.runInPass(items::forgetTheItems);
        items.close();
    }

    /** Two rows with one flag are refused by the database, and the hall would no longer be saved. */
    @ParameterizedTest(name = "{0}")
    @ValueSource(classes = {BanditStronghold.class, WildBeastReserve.class})
    void removeAttacker_shouldFreeTheFlag_forTheNextClan(Class<? extends ClanHallSiegeEngine> type)
            throws ReflectiveOperationException {
        final ClanHallSiegeEngine siege = siege(type);
        final ClanTable clans = mock(ClanTable.class);
        when(clans.findPersistentId(anyInt()))
                .thenAnswer(call -> Optional.of(new UUID(0, call.<Integer>getArgument(0))));

        final List<Integer> actual = WorldLoopExtension.callInPass(() -> {
            try (MockedStatic<ClanTable> table = mockStatic(ClanTable.class)) {
                table.when(ClanTable::getInstance).thenReturn(clans);
                register(siege, FIRST);
                register(siege, SECOND);
                siege.removeAttacker(FIRST);
                register(siege, THIRD);
                final List<Integer> held = flags(siege);
                siege.clearAttackers();
                return held;
            }
        });

        assertThat(actual).hasSize(2).doesNotHaveDuplicates();
    }

    /** Of two clans one is dissolved in the middle of the war: nobody is left for the other to beat. */
    @ParameterizedTest(name = "{0}")
    @ValueSource(classes = {BanditStronghold.class, WildBeastReserve.class})
    void removeAttacker_shouldEndTheWar_whenOneClanIsLeft(Class<? extends ClanHallSiegeEngine> type)
            throws ReflectiveOperationException {
        final ClanHallSiegeEngine siege = siege(type);
        final Field firstPhase = type.getDeclaredField("firstPhase");
        firstPhase.setAccessible(true);
        firstPhase.set(siege, true);
        doNothing().when(siege).endSiege();
        doNothing().when(siege).cancelSiegeTask();

        WorldLoopExtension.runInPass(() -> {
            register(siege, FIRST);
            register(siege, SECOND);
            when(hall.isInSiege()).thenReturn(true);
            siege.removeAttacker(FIRST);
            siege.clearAttackers();
        });

        verify(siege).endSiege();
    }

    private ClanHallSiegeEngine siege(Class<? extends ClanHallSiegeEngine> type) throws ReflectiveOperationException {
        final ClanHallSiegeEngine siege = mock(type, CALLS_REAL_METHODS);
        when(hall.isRegistering()).thenReturn(true);
        set(siege, "hall", hall);
        set(siege, "attackers", new LinkedHashMap<>());
        return siege;
    }

    private static List<Integer> flags(ClanHallSiegeEngine siege) {
        return siege.flagWarAttackerRows().stream()
                .map(FlagWarAttacker::flagNpcId)
                .toList();
    }

    private void register(ClanHallSiegeEngine siege, int clanId) {
        final Clan clan = mock(Clan.class);
        when(clan.getId()).thenReturn(clanId);
        final Player leader = items.player(80, 20, 1_000);
        when(leader.getClan()).thenReturn(clan);
        when(leader.isClanLeader()).thenReturn(true);
        for (int questReward : new int[] {5009, 8293}) {
            items.hold(leader.getInventory(), items.template(questReward), 1);
        }
        siege.onEvent("Register wQuest", null, leader);
    }

    private static void set(ClanHallSiegeEngine siege, String name, Object value) throws ReflectiveOperationException {
        final Field field = ClanHallSiegeEngine.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(siege, value);
    }
}
