/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.scripts.quests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.RatesSettings;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.scripts.quests.Q00694_BreakThroughTheHallOfSuffering.Q00694_BreakThroughTheHallOfSuffering;
import app.l2nx.highfive.scripts.quests.Q00695_DefendTheHallOfSuffering.Q00695_DefendTheHallOfSuffering;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.Parameter;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

/** Two have played the hall together and stand before Tepios. */
@ParameterizedClass(name = "{0}")
@MethodSource("halls")
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.RATES")
class HallOfSufferingQuestTest {
    private static final int TEPIOS = 32530;
    private static final int TEPIOS_IN_TOWN = 32603;
    private static final int HALL = 7;
    private static final int CHEST = 13780;
    private static final int SCROLL = 736;
    private static final int MARK = 13691;
    private static final String REWARDED = "32530-03.html";
    private static final String NOTHING_LEFT = "32530-11.html";

    @Parameter(0)
    private Class<? extends Quest> type;

    @Parameter(1)
    private int template;

    @Parameter(2)
    private int marks;

    private final ChangedSetting<RatesSettings> rateSettings = ChangedSetting.of(GameSettings.RATES, new String[0]);
    private final HeldItems items = new HeldItems();
    private final MockedStatic<HtmCache> pages = mockStatic(HtmCache.class);
    private final MockedStatic<InstanceManager> managers = mockStatic(InstanceManager.class);
    private final MockedStatic<Reentries> reentries = mockStatic(Reentries.class);
    private final InstanceManager manager = mock(InstanceManager.class);
    private final Instance hall = mock(Instance.class);
    private final InstanceWorld run = new InstanceWorld();
    private final Npc tepios = mock(Npc.class);
    private final List<Integer> locked = new ArrayList<>();
    private Quest quest;
    private Player leader;
    private Player member;

    static Stream<Arguments> halls() {
        return Stream.of(
                arguments(Q00694_BreakThroughTheHallOfSuffering.class, 115, 1),
                arguments(Q00695_DefendTheHallOfSuffering.class, 116, 0));
    }

    @BeforeEach
    void winTheHall() {
        pages.when(HtmCache::getInstance).thenReturn(mock(HtmCache.class));
        for (int chest = 13777; chest <= 13786; chest++) {
            items.template(chest, "is_stackable", true);
        }
        items.template(SCROLL, "is_stackable", true);
        items.template(MARK);
        quest = mock(type, CALLS_REAL_METHODS);
        managers.when(InstanceManager::getInstance).thenReturn(manager);
        when(hall.getId()).thenReturn(HALL);
        when(hall.getTemplateId()).thenReturn(template);
        when(manager.getInstance(HALL)).thenReturn(hall);
        when(manager.getWorld(tepios)).thenReturn(run);
        when(tepios.getId()).thenReturn(TEPIOS);
        reentries.when(() -> Reentries.lockAll(run)).thenAnswer(_ -> {
            for (int handle : run.allowedHandles()) {
                locked.add(handle);
            }
            return null;
        });
        leader = player();
        member = player();
        WorldLoopExtension.runInPass(() -> {
            run.setInstance(hall);
            run.setParameter("tag", CHEST);
            run.addAllowed(leader);
            run.addAllowed(member);
        });
        party(leader, member);
    }

    @AfterEach
    void close() {
        rateSettings.close();
        reentries.close();
        managers.close();
        items.close();
        pages.close();
    }

    /** With the quest begun, inside the hall, in no party. */
    private Player player() {
        final Player player = items.player(80, 80, 1_000);
        when(player.getInstanceId()).thenReturn(HALL);
        begin(player);
        return player;
    }

    private static void begin(Player player) {
        final QuestState state = mock(QuestState.class);
        when(state.isStarted()).thenReturn(true);
        when(state.getState()).thenReturn(State.STARTED);
        doAnswer(_ -> {
                    when(player.getQuestState(anyString())).thenReturn(null);
                    return null;
                })
                .when(state)
                .exitQuest(true);
        when(player.getQuestState(anyString())).thenReturn(state);
    }

    private static void party(Player... members) {
        final Party party = mock(Party.class);
        doAnswer(call -> call.<Collection<Player>>getArgument(0).addAll(List.of(members)))
                .when(party)
                .collectMembers(any());
        when(party.isLeader(members[0])).thenReturn(true);
        final int leaderHandle = members[0].getObjectId();
        when(party.getLeaderObjectId()).thenReturn(leaderHandle);
        for (Player member : members) {
            when(member.getParty()).thenReturn(party);
        }
    }

    private String talk(Player speaker) {
        return WorldLoopExtension.callInPass(() -> quest.onTalk(tepios, speaker));
    }

    private static List<Long> held(Player player) {
        return WorldLoopExtension.callInPass(() -> Stream.of(CHEST, SCROLL, MARK)
                .map(item -> player.getInventory().getInventoryItemCount(item, -1))
                .toList());
    }

    private void hasTheReward(Player player) {
        assertThat(held(player)).containsExactly(1L, 1L, (long) marks);
    }

    private static void hasNothing(Player player) {
        assertThat(held(player)).containsExactly(0L, 0L, 0L);
    }

    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({"13777, 32530-00.html", "13781, 32530-04.html", "13786, 32530-09.html"})
    void end_shouldGiveTheChestOfTheTimeToEverybody(int chest, String page) {
        WorldLoopExtension.runInPass(() -> run.setParameter("tag", chest));

        assertThat(talk(leader)).isEqualTo(page);

        for (Player player : List.of(leader, member)) {
            assertThat(WorldLoopExtension.<Long>callInPass(
                            () -> player.getInventory().getInventoryItemCount(chest, -1)))
                    .isEqualTo(1);
        }
        assertThat(locked).containsExactly(leader.getObjectId(), member.getObjectId());
        verify(hall).setDuration(300_000);
    }

    @ParameterizedTest(name = "inside the hall: {0}")
    @CsvSource({"true", "false"})
    void end_shouldGiveNothing_toWhoHasNotPlayedTheRun(boolean inside) {
        final Player stranger = player();
        when(stranger.getInstanceId()).thenReturn(inside ? HALL : 0);
        party(leader, member, stranger);

        assertThat(talk(leader)).isEqualTo(REWARDED);

        hasTheReward(member);
        hasNothing(stranger);
        assertThat(locked).doesNotContain(stranger.getObjectId());
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"has left the hall", "has not begun the quest", "has no quest"})
    void end_shouldGiveNothing_toAMemberWho(String is) {
        switch (is) {
            case "has left the hall" -> when(member.getInstanceId()).thenReturn(0);
            case "has not begun the quest" -> {
                final QuestState created = mock(QuestState.class);
                when(member.getQuestState(anyString())).thenReturn(created);
            }
            default -> when(member.getQuestState(anyString())).thenReturn(null);
        }

        assertThat(talk(leader)).isEqualTo(REWARDED);

        hasTheReward(leader);
        hasNothing(member);
        assertThat(locked).as("the lock is for all who have entered").contains(member.getObjectId());
    }

    @ParameterizedTest(name = "in a party of strangers: {0}")
    @CsvSource({"true", "false"})
    void end_shouldGiveWhoHasLeftThePartyItsOwn(boolean amongStrangers) {
        final Player stranger = player();
        party(leader);
        when(member.getParty()).thenReturn(null);
        if (amongStrangers) {
            party(member, stranger);
        }

        talk(leader);
        hasNothing(member);
        assertThat(talk(member)).isEqualTo(REWARDED);

        hasTheReward(member);
        hasTheReward(leader);
        hasNothing(stranger);
    }

    /** The way back into the hall is open for five minutes. */
    @Test
    void end_shouldRewardOnce_alsoWhoBeginsTheQuestAnew() {
        talk(leader);
        begin(leader);

        assertThat(talk(leader)).isEqualTo(NOTHING_LEFT);

        hasTheReward(leader);
    }

    @ParameterizedTest(name = "leads the party: {0}")
    @CsvSource({"true", "false"})
    void end_shouldLeaveTheWordToTheLeader(boolean leads) {
        assertThat(talk(leads ? leader : member)).isEqualTo(leads ? REWARDED : "32530-10.html");

        assertThat(held(member).getFirst()).isEqualTo(leads ? 1 : 0);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"a stranger speaks", "the twins live", "another hall", "outside any hall", "in town"})
    void end_shouldNotCome(String when) {
        final Player speaker = when.equals("a stranger speaks") ? player() : leader;
        switch (when) {
            case "a stranger speaks" -> party(speaker, leader, member);
            case "the twins live" -> WorldLoopExtension.runInPass(() -> run.setParameter("tag", -1));
            case "another hall" -> when(hall.getTemplateId()).thenReturn(template == 115 ? 116 : 115);
            case "outside any hall" -> when(manager.getWorld(tepios)).thenReturn(null);
            default -> when(tepios.getId()).thenReturn(TEPIOS_IN_TOWN);
        }

        assertThat(talk(speaker)).isEqualTo(when.equals("in town") ? "32603-01a.html" : NOTHING_LEFT);

        List.of(speaker, leader, member).forEach(HallOfSufferingQuestTest::hasNothing);
        assertThat(locked).isEmpty();
        verify(hall, never()).setDuration(anyInt());
    }
}
