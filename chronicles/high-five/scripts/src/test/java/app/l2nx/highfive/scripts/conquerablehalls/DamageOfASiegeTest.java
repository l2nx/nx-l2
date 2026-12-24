/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.scripts.conquerablehalls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.managers.CHSiegeManager;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.siege.SiegeClan;
import app.l2nx.highfive.mechanics.siege.SiegeClanType;
import app.l2nx.highfive.mechanics.siege.clanhalls.ClanHallSiegeEngine;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.conquerablehalls.FortressOfResistance.FortressOfResistance;
import app.l2nx.highfive.scripts.conquerablehalls.FortressOfTheDead.FortressOfTheDead;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.MockedStatic;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

/** The halls that go to the clan that has hurt their lord most. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class DamageOfASiegeTest {
    private static final int BEFORE = 1;
    private static final int NOW = 2;

    private final Map<Integer, Clan> known = new HashMap<>();

    @ParameterizedTest(name = "{0}")
    @EnumSource(Hall.class)
    void getWinner_shouldForgetTheDamageOfTheSiegeBefore(Hall kind) {
        final SiegableHall hall = mock(SiegableHall.class);
        when(hall.isInSiege()).thenReturn(true);
        final ClanHallSiegeEngine siege = made(kind, hall);
        if (kind == Hall.RESISTANCE) {
            ReflectionTestUtils.setField(
                    siege, "nurkas", List.of(mock(Spawn.class), mock(Spawn.class), mock(Spawn.class)));
        }
        final Npc lord = mock(Npc.class);
        when(lord.isCastingNow()).thenReturn(true);
        final Player strong = memberOf(BEFORE);
        final Player weak = memberOf(NOW);
        final ClanTable clans = mock(ClanTable.class);
        when(clans.getClan(anyInt())).thenAnswer(call -> known.get(call.<Integer>getArgument(0)));

        try (MockedStatic<ClanTable> table = mockStatic(ClanTable.class)) {
            table.when(ClanTable::getInstance).thenReturn(clans);
            final Clan winner = WorldLoopExtension.callInPass(() -> {
                known.keySet().forEach(id -> siege.addAttacker(new SiegeClan(id, SiegeClanType.ATTACKER)));
                siege.onAttack(lord, strong, 1_000, false);
                ReflectionTestUtils.invokeMethod(siege, "onSiegeStarts");
                siege.onAttack(lord, weak, 10, false);
                return siege.getWinner();
            });

            assertThat(winner).isSameAs(known.get(NOW));
        }
    }

    private static ClanHallSiegeEngine made(Hall kind, SiegableHall hall) {
        final CHSiegeManager halls = mock(CHSiegeManager.class);
        when(halls.getSiegableHall(anyInt())).thenReturn(hall);
        try (MockedStatic<CHSiegeManager> sieges = mockStatic(CHSiegeManager.class);
                MockedStatic<ScriptManager> scripts = mockStatic(ScriptManager.class);
                MockedStatic<NpcData> npcs = mockStatic(NpcData.class);
                MockedStatic<HtmCache> pages = mockStatic(HtmCache.class)) {
            sieges.when(CHSiegeManager::getInstance).thenReturn(halls);
            scripts.when(ScriptManager::getInstance).thenReturn(mock(ScriptManager.class));
            npcs.when(NpcData::getInstance).thenReturn(mock(NpcData.class, RETURNS_DEEP_STUBS));
            pages.when(HtmCache::getInstance).thenReturn(mock(HtmCache.class));
            return WorldLoopExtension.callInPass(() -> BeanUtils.instantiateClass(kind.siege));
        }
    }

    private Player memberOf(int clanId) {
        final Clan clan = mock(Clan.class);
        when(clan.getId()).thenReturn(clanId);
        known.put(clanId, clan);
        final Player player = mock(Player.class);
        when(player.getClan()).thenReturn(clan);
        when(player.getClanId()).thenReturn(clanId);
        return player;
    }

    private enum Hall {
        RESISTANCE(FortressOfResistance.class),
        DEAD(FortressOfTheDead.class);

        private final Class<? extends ClanHallSiegeEngine> siege;

        Hall(Class<? extends ClanHallSiegeEngine> siege) {
            this.siege = siege;
        }
    }
}
