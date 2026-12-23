/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00511_AwlUnderFoot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.config.RatesConfig;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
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

/** The marks come from the last raid of a dungeon of a fortress, where the record of the quests never is. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00511_AwlUnderFootTest {
    private static final int WARDEN = 35666;
    private static final int DUNGEON = 22;
    private static final int FORTRESS = 101;
    private static final int LAST_RAID = 25589;
    private static final int DUNGEON_LEADERS_MARK = 9797;
    private static final int KNIGHTS_EPAULETTE = 9912;
    private static final int MARKS_OF_A_RAID = 140;

    private final float itemRate = RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER;
    private final float rewardRate = RatesConfig.RATE_QUEST_REWARD;
    private final HeldItems items = new HeldItems();
    private final MockedStatic<HtmCache> pages = mockStatic(HtmCache.class);
    private final Q00511_AwlUnderFoot quest = mock(Q00511_AwlUnderFoot.class, CALLS_REAL_METHODS);
    private final Player killer = items.player(80, 80, 1_000);
    private final Player member = items.player(80, 80, 1_000);
    private final Player withoutTheQuest = items.player(80, 80, 1_000);
    private final Instance dungeon = mock(Instance.class);
    private final List<Player> entered = new ArrayList<>(List.of(killer, member, withoutTheQuest));

    @BeforeEach
    void enterTheDungeon() {
        pages.when(HtmCache::getInstance).thenReturn(mock(HtmCache.class));
        // Nothing has loaded the rates, and 0 would let a test of nothing pass.
        RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER = 1;
        RatesConfig.RATE_QUEST_REWARD = 1;
        items.template(DUNGEON_LEADERS_MARK, "is_stackable", true, "is_questitem", true);
        items.template(KNIGHTS_EPAULETTE, "is_stackable", true);
        when(dungeon.getId()).thenReturn(DUNGEON);
        entered.forEach(player -> when(player.getInstanceId()).thenReturn(DUNGEON));
        for (Player player : List.of(killer, member)) {
            final QuestState progress = mock(QuestState.class);
            when(progress.isCond(1)).thenReturn(true);
            when(progress.getCond()).thenReturn(1);
            when(progress.getState()).thenReturn(State.STARTED);
            when(player.getQuestState(anyString())).thenReturn(progress);
        }
    }

    @AfterEach
    void close() {
        RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER = itemRate;
        RatesConfig.RATE_QUEST_REWARD = rewardRate;
        items.close();
        pages.close();
    }

    @ParameterizedTest(name = "rate {0}")
    @ValueSource(ints = {1, 3})
    void lastRaid_shouldGiveMarksToEveryMemberOnTheQuest(int multiplier) {
        RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER = multiplier;
        formAParty();

        kill();

        assertThat(count(killer, DUNGEON_LEADERS_MARK)).isEqualTo(MARKS_OF_A_RAID * multiplier);
        assertThat(count(member, DUNGEON_LEADERS_MARK)).isEqualTo(MARKS_OF_A_RAID * multiplier);
        assertThat(count(withoutTheQuest, DUNGEON_LEADERS_MARK)).isZero();
        verify(dungeon).removeNpcs();
    }

    @Test
    void lastRaid_shouldGiveMarks_toWhoIsLeftAlone() {
        kill();

        assertThat(count(killer, DUNGEON_LEADERS_MARK)).isEqualTo(MARKS_OF_A_RAID);
    }

    /** The rate has counted when the marks came. */
    @Test
    void warden_shouldGiveAnEpauletteForEachMark() throws ReflectiveOperationException {
        RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER = 3;
        formAParty();
        kill();
        // No constructor has run for the mock.
        final Field dungeons = Q00511_AwlUnderFoot.class.getDeclaredField("fortDungeons");
        dungeons.setAccessible(true);
        dungeons.set(quest, Map.of(WARDEN, new Q00511_AwlUnderFoot.FortDungeon(DUNGEON)));
        final Fort fortress = mock(Fort.class);
        when(fortress.getResidenceId()).thenReturn(FORTRESS);
        when(fortress.getFortState()).thenReturn(1);
        final Npc warden = mock(Npc.class);
        when(warden.getId()).thenReturn(WARDEN);
        when(warden.getFort()).thenReturn(fortress);

        final String page = WorldLoopExtension.callInPass(() -> quest.onTalk(warden, killer));

        assertThat(page).isEqualTo("FortressWarden-14.htm");
        assertThat(count(killer, DUNGEON_LEADERS_MARK)).isZero();
        assertThat(count(killer, KNIGHTS_EPAULETTE)).isEqualTo(MARKS_OF_A_RAID * 3);
    }

    /** A party may take in others until the last blow. */
    @ParameterizedTest(name = "has entered: {0}, is inside: {1}")
    @CsvSource({"false, true", "true, false", "false, false"})
    void lastRaid_shouldGiveNothing_toAMemberWhoHasNotFoughtThere(boolean hasEntered, boolean inside) {
        formAParty();
        if (!hasEntered) {
            entered.remove(member);
        }
        when(member.getInstanceId()).thenReturn(inside ? DUNGEON : 0);

        kill();

        assertThat(count(killer, DUNGEON_LEADERS_MARK)).isEqualTo(MARKS_OF_A_RAID);
        assertThat(count(member, DUNGEON_LEADERS_MARK)).isZero();
    }

    private void formAParty() {
        final Clan clan = mock(Clan.class);
        when(clan.getFortId()).thenReturn(FORTRESS);
        final List<Player> members = List.of(killer, member, withoutTheQuest);
        final Party party = mock(Party.class);
        doAnswer(call -> call.<Collection<Player>>getArgument(0).addAll(members))
                .when(party)
                .collectMembers(any());
        for (Player player : members) {
            when(player.getParty()).thenReturn(party);
            when(player.getClan()).thenReturn(clan);
        }
    }

    private void kill() {
        final Npc raid = mock(Npc.class);
        when(raid.getId()).thenReturn(LAST_RAID);
        final InstanceManager instances = mock(InstanceManager.class);
        when(instances.getInstance(anyInt())).thenReturn(dungeon);
        try (MockedStatic<InstanceManager> manager = mockStatic(InstanceManager.class)) {
            manager.when(InstanceManager::getInstance).thenReturn(instances);
            WorldLoopExtension.runInPass(() -> {
                final Q00511_AwlUnderFoot.FAUWorld world = quest.new FAUWorld();
                world.setInstance(dungeon);
                entered.forEach(world::addAllowed);
                when(instances.getWorld(raid)).thenReturn(world);
                quest.onKill(raid, killer, false);
            });
        }
    }

    private static long count(Player player, int itemId) {
        return WorldLoopExtension.<Long>callInPass(() -> player.getInventory().getInventoryItemCount(itemId, -1));
    }
}
