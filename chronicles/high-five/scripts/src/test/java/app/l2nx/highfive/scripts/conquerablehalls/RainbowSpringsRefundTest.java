/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.conquerablehalls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.mechanics.siege.SiegeClan;
import app.l2nx.highfive.mechanics.siege.SiegeClanType;
import app.l2nx.highfive.mechanics.siege.clanhalls.ClanHallSiegeEngine;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.scripts.conquerablehalls.RainbowSpringsChateau.RainbowSpringsChateau;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class RainbowSpringsRefundTest {
    private static final int MESSENGER = 35_604;
    private static final int WAR_DECREES = 8_034;
    private static final int CLAN_ID = 7;

    /** A stop of the server between the two would leave a clan with half its decrees back and still registered. */
    @ParameterizedTest
    @ValueSource(strings = {"Cancel", "Unregister"})
    void onEvent_shouldSaveTheRefundWithTheWithdrawal(String link) throws ReflectiveOperationException {
        assertThat(withdraw(link, 0)).containsExactly(5L, false, false, true, true);
    }

    /** It is enlisted without paying. */
    @Test
    void onEvent_shouldGiveTheOwnerOfTheHallNothing_whenItWithdraws() throws ReflectiveOperationException {
        assertThat(withdraw("Unregister", CLAN_ID)).startsWith(0L, false, false);
    }

    /**
     * @return what the clan has back, whether it still plays, whether it is an attacker, and whether the leader and the
     *     hall are stored in one commit
     */
    private static List<Object> withdraw(String link, int ownerId) throws ReflectiveOperationException {
        final UUID hallId = new UUID(0, 1);
        final SiegableHall hall = mock(SiegableHall.class);
        when(hall.getPersistentId()).thenReturn(hallId);
        when(hall.isRegistering()).thenReturn(true);
        when(hall.getOwnerId()).thenReturn(ownerId);
        final Clan clan = mock(Clan.class);
        when(clan.getId()).thenReturn(CLAN_ID);
        final Npc messenger = mock(Npc.class);
        when(messenger.getId()).thenReturn(MESSENGER);

        // Rainbow Springs looks its skills up when the class is loaded.
        try (MockedStatic<SkillData> skills = mockStatic(SkillData.class);
                MockedStatic<ClanTable> clans = mockStatic(ClanTable.class);
                HeldItems items = new HeldItems()) {
            skills.when(SkillData::getInstance).thenReturn(mock(SkillData.class));
            final RainbowSpringsChateau siege = mock(RainbowSpringsChateau.class, CALLS_REAL_METHODS);
            hallOf(siege, hall);
            clans.when(ClanTable::getInstance).thenReturn(mock(ClanTable.class));
            ReflectionTestUtils.setField(
                    siege, "attackers", new HashMap<>(Map.of(CLAN_ID, new SiegeClan(CLAN_ID, SiegeClanType.ATTACKER))));
            final Map<Integer, Long> decrees = decrees();
            decrees.put(CLAN_ID, 10L);
            items.template(WAR_DECREES, "is_stackable", true);
            final Player leader = items.player(80, 20, 1_000);
            when(leader.getClan()).thenReturn(clan);
            when(leader.isClanLeader()).thenReturn(true);

            return WorldLoopExtension.callInPass(() -> {
                siege.onEvent(link, messenger, leader);
                return List.of(
                        leader.getInventory().getInventoryItemCount(WAR_DECREES, -1),
                        decrees.containsKey(CLAN_ID),
                        siege.checkIsAttacker(clan),
                        WorldPartition.writeBehind()
                                .isLinked(items.registry()
                                        .findId(leader.getObjectId())
                                        .orElseThrow()),
                        WorldPartition.writeBehind().isLinked(hallId));
            });
        }
    }

    private static void hallOf(RainbowSpringsChateau siege, SiegableHall hall) throws ReflectiveOperationException {
        final Field field = ClanHallSiegeEngine.class.getDeclaredField("hall");
        field.setAccessible(true);
        field.set(siege, hall);
    }

    @SuppressWarnings("unchecked")
    private static Map<Integer, Long> decrees() throws ReflectiveOperationException {
        final Field field = RainbowSpringsChateau.class.getDeclaredField("warDecreesCount");
        field.setAccessible(true);
        return (Map<Integer, Long>) field.get(null);
    }
}
