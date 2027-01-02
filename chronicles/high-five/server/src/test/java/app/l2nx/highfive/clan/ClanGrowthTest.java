/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.managers.TerritoryWarManager.Territory;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.siege.SiegeManager;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class ClanGrowthTest {
    private static final int BLOOD_OATH = 9910;

    private final HeldItems items = new HeldItems();
    private final Player leader = items.player(80, 20, 1_000);
    private final Clan clan = mock(Clan.class);
    private final TerritoryWarManager territories = mock(TerritoryWarManager.class);
    private MockedStatic<ClanTable> table;
    private MockedStatic<TerritoryWarManager> manager;

    /** It has all that level 9 asks for: reputation, members and 150 Blood Oaths. */
    @BeforeEach
    void clanOfLevelEight() {
        when(leader.isClanLeader()).thenReturn(true);
        when(leader.getClan()).thenReturn(clan);
        when(clan.getLevel()).thenReturn(8);
        when(clan.getPersistentId()).thenReturn(EntityIds.next());
        when(clan.getReputationScore()).thenReturn(40_000);
        when(clan.getMembersCount()).thenReturn(120);
        final ClanTable clans = mock(ClanTable.class);
        table = mockStatic(ClanTable.class);
        table.when(ClanTable::getInstance).thenReturn(clans);
        manager = mockStatic(TerritoryWarManager.class);
        manager.when(TerritoryWarManager::getInstance).thenReturn(territories);
        hold(BLOOD_OATH, 150);
    }

    @AfterEach
    void restore() {
        manager.close();
        table.close();
        items.close();
    }

    private void hold(int itemTemplateId, long count) {
        WorldLoopExtension.runInPass(() -> items.hold(leader.getInventory(), items.template(itemTemplateId), count));
    }

    private long held(int itemTemplateId) {
        return WorldLoopExtension.<Long>callInPass(
                () -> leader.getInventory().getInventoryItemCount(itemTemplateId, -1));
    }

    private boolean raise() {
        return WorldLoopExtension.callInPass(() -> ClanGrowth.raiseLevel(leader));
    }

    @ParameterizedTest(name = "level {0}: {1} SP and an item {2}")
    @CsvSource({"2, 350000, 1419", "3, 1000000, 3874", "4, 2500000, 3870"})
    void raiseLevel_shouldTakeSpAndAnItem_fromTheLeaderOfASmallClan(int level, long sp, int itemTemplateId) {
        when(clan.getLevel()).thenReturn(level);
        when(leader.getSp()).thenReturn(sp + 5);
        hold(itemTemplateId, 1);

        assertThat(raise()).isTrue();

        verify(leader).setSp(5);
        assertThat(held(itemTemplateId)).isZero();
        verify(clan).setLevel(level + 1);
        verify(clan, never()).takeReputationScore(anyInt());
    }

    @Test
    void raiseLevel_shouldTakeReputationAndItems_inOneMove() {
        final boolean[] moving = new boolean[1];
        doAnswer(_ -> moving[0] = WorldPartition.writeBehind().isMoving())
                .when(clan)
                .setLevel(9);

        assertThat(raise()).isTrue();

        assertThat(moving[0]).isTrue();
        assertThat(held(BLOOD_OATH)).isZero();
        verify(clan).takeReputationScore(40_000);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "no leader, YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT",
        "dissolving, AS_YOU_ARE_CURRENTLY_SCHEDULE_FOR_CLAN_DISSOLUTION_YOUR_CLAN_LEVEL_CANNOT_BE_INCREASED",
        "reputation, THE_CONDITIONS_NECESSARY_TO_INCREASE_THE_CLAN_S_LEVEL_HAVE_NOT_BEEN_MET",
        "members, THE_CONDITIONS_NECESSARY_TO_INCREASE_THE_CLAN_S_LEVEL_HAVE_NOT_BEEN_MET"
    })
    void raiseLevel_shouldTakeNothing_whenItIsRefused(String why, MessageKey refusal) {
        switch (why) {
            case "no leader" -> when(leader.isClanLeader()).thenReturn(false);
            case "dissolving" -> when(clan.getDissolvingExpiryTime()).thenReturn(Long.MAX_VALUE);
            case "reputation" -> when(clan.getReputationScore()).thenReturn(39_999);
            default -> when(clan.getMembersCount()).thenReturn(119);
        }

        assertThat(raise()).isFalse();

        verify(leader).tell(refusal);
        assertThat(held(BLOOD_OATH)).isNotZero();
        verify(clan, never()).takeReputationScore(anyInt());
        verify(clan, never()).setLevel(anyInt());
    }

    @ParameterizedTest(name = "owns a territory: {0}")
    @ValueSource(booleans = {false, true})
    void raiseLevel_shouldNeedATerritory_forTheLastLevel(boolean owner) {
        final Territory territory = mock(Territory.class);
        final Clan other = mock(Clan.class);
        when(territory.getOwnerClan()).thenReturn(owner ? clan : other);
        when(territories.getAllTerritories()).thenReturn(List.of(territory));
        when(clan.getLevel()).thenReturn(10);
        when(clan.getReputationScore()).thenReturn(Integer.MAX_VALUE);
        when(clan.getMembersCount()).thenReturn(Integer.MAX_VALUE);

        assertThat(raise()).isEqualTo(owner);
    }

    @ParameterizedTest(name = "level {0}: siege skills {1}, reputation {2}")
    @CsvSource({"3, false, false", "4, true, false", "5, true, true"})
    void changeLevel_shouldBringTheSiegeSkillsToTheLeader_beforeTheClanGathersReputation(
            int level, boolean skills, boolean reputation) {
        when(clan.getLevel()).thenReturn(level - 1);
        when(clan.getLeaderPlayer()).thenReturn(leader);
        final SiegeManager sieges = mock(SiegeManager.class);
        doAnswer(_ -> when(sieges.hasSiegeSkills(clan)).thenReturn(skills))
                .when(clan)
                .setLevel(level);

        try (MockedStatic<SiegeManager> siegeManager = mockStatic(SiegeManager.class)) {
            siegeManager.when(SiegeManager::getInstance).thenReturn(sieges);
            WorldLoopExtension.runInPass(() -> ClanGrowth.changeLevel(clan, level));
        }

        verify(sieges, times(skills ? 1 : 0)).addSiegeSkills(leader);
        verify(sieges, times(skills ? 0 : 1)).removeSiegeSkills(leader);
        verify(leader, times(reputation ? 1 : 0))
                .tell(MessageKey.NOW_THAT_YOUR_CLAN_LEVEL_IS_ABOVE_LEVEL_5_IT_CAN_ACCUMULATE_CLAN_REPUTATION_POINTS);
    }

    @Test
    void changeLevel_shouldNotSayThatTheLevelHasIncreased_whenItIsLowered() {
        when(clan.getLeaderPlayer()).thenReturn(leader);

        try (MockedStatic<SiegeManager> siegeManager = mockStatic(SiegeManager.class)) {
            siegeManager.when(SiegeManager::getInstance).thenReturn(mock(SiegeManager.class));
            WorldLoopExtension.runInPass(() -> ClanGrowth.changeLevel(clan, 6));
        }

        verify(clan).setLevel(6);
        verify(clan)
                .broadcastToOnlineMembers(ServerTextShown.builder(ServerText.CLAN_LEVEL_LOWERED)
                        .number(6)
                        .build());
        verify(clan, never()).broadcastToOnlineMembers(MessageShown.of(MessageKey.YOUR_CLAN_S_LEVEL_HAS_INCREASED));
        verify(leader, never())
                .tell(MessageKey.NOW_THAT_YOUR_CLAN_LEVEL_IS_ABOVE_LEVEL_5_IT_CAN_ACCUMULATE_CLAN_REPUTATION_POINTS);
    }

    @Test
    void raiseLevel_shouldDoNothing_atTheHighestLevel() {
        when(clan.getLevel()).thenReturn(11);

        assertThat(raise()).isFalse();
    }
}
