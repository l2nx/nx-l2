/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.scripts.quests.suffering;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.gracia.GraciaSeedsFixture;
import app.l2nx.highfive.gracia.SeedOfInfinity;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.quest.QuestPlay;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.quest.repository.CharacterQuestVariable;
import app.l2nx.highfive.quest.repository.QuestTable;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q00694_BreakThroughTheHallOfSuffering.Q00694_BreakThroughTheHallOfSuffering;
import app.l2nx.highfive.scripts.quests.Q00695_DefendTheHallOfSuffering.Q00695_DefendTheHallOfSuffering;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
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
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ParameterizedClass(name = "{0}")
@MethodSource("halls")
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SufferingCourseTest {
    private static final int TEPIOS = 32530;
    private static final int TEPIOS_IN_TOWN = 32603;
    private static final int HALL = 7;
    private static final int CHEST = 13780;
    private static final int SCROLL = 736;
    private static final int MARK = 13691;
    private static final int STAGE_OF_DEFENCE = 4;
    private static final String REWARDED = "32530-03.html";
    private static final String NOTHING_LEFT = "32530-11.html";

    @Parameter(0)
    private String name;

    @Parameter(1)
    private Function<SufferingCourse, Script> script;

    @Parameter(2)
    private int template;

    @Parameter(3)
    private boolean givesTheMark;

    private final Quests quests = new Quests();
    private final Bags bags = new Bags();
    private final InstanceManager manager = mock(InstanceManager.class);
    private final Instance hall = mock(Instance.class);
    private final InstanceWorld run = new InstanceWorld();
    private final Map<Integer, Player> players = new HashMap<>();
    private final List<Integer> locked = new ArrayList<>();
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private boolean paidBeforeTheLock;
    private SufferingCourse course;
    private ScriptPlay play;
    private Attackable tepios;
    private Player leader;
    private Player member;

    private static final class Bags extends Items {
        private final Map<Integer, Bag> byPlayer = new HashMap<>();

        private Bag of(Player player) {
            return byPlayer.computeIfAbsent(player.getObjectId(), _ -> new Bag());
        }

        private boolean areEmpty() {
            return byPlayer.values().stream().allMatch(bag -> bag.content().isEmpty());
        }

        @Override
        public boolean has(Player player, int itemId) {
            return of(player).has(player, itemId);
        }

        @Override
        public Item give(Player player, int itemId, long count) {
            return of(player).give(player, itemId, count);
        }
    }

    static Stream<Arguments> halls() {
        final Function<SufferingCourse, Script> attack = Q00694_BreakThroughTheHallOfSuffering::new;
        final Function<SufferingCourse, Script> defence = Q00695_DefendTheHallOfSuffering::new;
        return Stream.of(
                arguments("Q00694_BreakThroughTheHallOfSuffering", attack, 115, true),
                arguments("Q00695_DefendTheHallOfSuffering", defence, 116, false));
    }

    @BeforeEach
    void winTheHall() {
        GraciaSeedsFixture.infinityIsAt(STAGE_OF_DEFENCE);
        when(hall.getId()).thenReturn(HALL);
        when(hall.getTemplateId()).thenReturn(template);
        when(manager.getInstance(HALL)).thenReturn(hall);
        when(manager.getWorld(HALL)).thenReturn(run);
        final MockedStatic<InstanceManager> managers = mockStatic(InstanceManager.class);
        statics.add(managers);
        managers.when(InstanceManager::getInstance).thenReturn(manager);
        final MockedStatic<World> world = mockStatic(World.class);
        statics.add(world);
        world.when(() -> World.getPlayer(anyInt())).thenAnswer(call -> players.get(call.<Integer>getArgument(0)));
        final MockedStatic<Reentries> reentries = mockStatic(Reentries.class);
        statics.add(reentries);
        reentries.when(() -> Reentries.lockRunOf(any())).thenCallRealMethod();
        reentries.when(() -> Reentries.lockAll(run)).thenAnswer(_ -> {
            for (int handle : run.allowedHandles()) {
                locked.add(handle);
            }
            paidBeforeTheLock = !bags.areEmpty();
            return null;
        });

        course = new SufferingCourse(quests, bags, new Parties(), new Reflections(), new SeedOfInfinity());
        play = new ScriptPlay(script.apply(course));
        tepios = tepiosInTheHall();
        leader = player();
        member = player();
        WorldLoopExtension.runInPass(() -> {
            run.setInstance(hall);
            run.addAllowed(leader);
            run.addAllowed(member);
        });
        winAfter(Duration.ofMinutes(26));
        party(leader, member);
    }

    @AfterEach
    void close() {
        if (play != null) {
            play.close();
        }
        statics.forEach(MockedStatic::close);
    }

    private Attackable tepiosInTheHall() {
        final Attackable npc = play.npc(TEPIOS);
        when(npc.getInstanceId()).thenReturn(HALL);
        when(manager.getWorld(npc)).thenReturn(run);
        return npc;
    }

    private void winAfter(Duration time) {
        WorldLoopExtension.runInPass(() -> course.setPrize(tepios, time));
    }

    private Player newcomer() {
        final Player player = play.player();
        final int handle = players.size() + 1;
        players.put(handle, player);
        when(player.getObjectId()).thenReturn(handle);
        when(player.getLevel()).thenReturn(80);
        when(player.getInstanceId()).thenReturn(HALL);
        return player;
    }

    private Player player() {
        final Player player = newcomer();
        play.startQuest(player, name, 1);
        return player;
    }

    private static void party(Player... members) {
        final Party party = mock(Party.class);
        when(party.getMembers()).thenReturn(List.of(members));
        when(party.isLeader(members[0])).thenReturn(true);
        for (Player member : members) {
            when(member.getParty()).thenReturn(party);
        }
    }

    private String talk(Player speaker) {
        play.talk(speaker, tepios);
        return play.pagesOf(speaker).getLast();
    }

    private void hasTheReward(Player player) {
        assertThat(bags.of(player).content())
                .isEqualTo(givesTheMark ? Map.of(CHEST, 1L, SCROLL, 1L, MARK, 1L) : Map.of(CHEST, 1L, SCROLL, 1L));
    }

    private void hasNothing(Player player) {
        assertThat(bags.of(player).content()).isEmpty();
    }

    private boolean isOnTheQuest(Player player) {
        return WorldLoopExtension.callInPass(() -> quests.byName(player, name).isInTheLog());
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"74, 32603-00.html", "75, 32603-01.htm", "82, 32603-01.htm", "83, 32603-00.html"})
    void tepios_shouldOfferTheQuest_fromLevel75To82(int level, String page) {
        final Player player = newcomer();
        when(player.getLevel()).thenReturn(level);

        play.talk(player, TEPIOS_IN_TOWN);
        play.click(player, TEPIOS_IN_TOWN, "32603-02.html");

        final boolean fits = page.equals("32603-01.htm");
        assertThat(play.pagesOf(player)).containsExactly(page, fits ? "32603-02.html" : page);
        assertThat(isOnTheQuest(player)).isEqualTo(fits);
    }

    @ParameterizedTest(name = "stage {0}")
    @ValueSource(ints = {1, 2, 3, 4, 5})
    void tepios_shouldOfferTheDefence_onlyAtItsStage(int stage) {
        GraciaSeedsFixture.infinityIsAt(stage);
        final Player player = newcomer();

        play.talk(player, TEPIOS_IN_TOWN);

        final boolean fits = givesTheMark || (stage == STAGE_OF_DEFENCE);
        assertThat(play.pagesOf(player)).containsExactly(fits ? "32603-01.htm" : "32603-04.html");
    }

    @Test
    void tepiosInTheHall_shouldHaveNothing_forAPlayerWithoutTheQuest() {
        final Player player = newcomer();
        WorldLoopExtension.runInPass(() -> run.addAllowed(player));

        assertThat(talk(player)).isEqualTo("noquest.htm");
        play.click(player, tepios, "32603-02.html");

        assertThat(isOnTheQuest(player)).isFalse();
        hasNothing(player);
        assertThat(locked).isEmpty();
    }

    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({
        "PT20M59.999S, 13777, 32530-00.html",
        "PT21M, 13778, 32530-01.html",
        "PT22M59.999S, 13778, 32530-01.html",
        "PT23M, 13779, 32530-02.html",
        "PT24M59.999S, 13779, 32530-02.html",
        "PT25M, 13780, 32530-03.html",
        "PT26M59.999S, 13780, 32530-03.html",
        "PT27M, 13781, 32530-04.html",
        "PT28M59.999S, 13781, 32530-04.html",
        "PT29M, 13782, 32530-05.html",
        "PT30M59.999S, 13782, 32530-05.html",
        "PT31M, 13783, 32530-06.html",
        "PT32M59.999S, 13783, 32530-06.html",
        "PT33M, 13784, 32530-07.html",
        "PT34M59.999S, 13784, 32530-07.html",
        "PT35M, 13785, 32530-08.html",
        "PT36M59.999S, 13785, 32530-08.html",
        "PT37M, 13786, 32530-09.html",
        "PT60M, 13786, 32530-09.html"
    })
    void end_shouldGiveTheChestOfTheTimeToEverybody(Duration time, int chest, String page) {
        winAfter(time);

        assertThat(talk(leader)).isEqualTo(page);

        for (Player player : List.of(leader, member)) {
            assertThat(bags.of(player).content()).containsEntry(chest, 1L).containsEntry(SCROLL, 1L);
            assertThat(isOnTheQuest(player)).isFalse();
        }
        verify(hall).setDuration(300_000);
        verify(hall).setEmptyDestroyTime(0);
    }

    @Test
    void end_shouldLockTheRunForAll_beforeAnybodyIsPaid() {
        talk(leader);

        assertThat(locked).containsExactly(leader.getObjectId(), member.getObjectId());
        assertThat(paidBeforeTheLock).isFalse();
        hasTheReward(leader);
        hasTheReward(member);
    }

    @Test
    void end_shouldGiveTheMark_onlyToWhoHasNone() {
        bags.of(member).with(MARK, 1);

        talk(leader);

        assertThat(bags.of(member).content()).isEqualTo(Map.of(CHEST, 1L, SCROLL, 1L, MARK, 1L));
        hasTheReward(leader);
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
        assertThat(isOnTheQuest(stranger)).isTrue();
        assertThat(locked).doesNotContain(stranger.getObjectId());
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"has left the hall", "has not begun the quest", "has no quest"})
    void end_shouldGiveNothing_toAMemberWho(String is) {
        final Player other = is.equals("has left the hall") ? player() : newcomer();
        WorldLoopExtension.runInPass(() -> run.addAllowed(other));
        party(leader, member, other);
        if (is.equals("has left the hall")) {
            when(other.getInstanceId()).thenReturn(0);
        } else if (is.equals("has not begun the quest")) {
            final CharacterQuestVariable notYetStarted = CharacterQuestVariable.builder()
                    .id(CharacterQuestVariable.Key.builder()
                            .questName(name)
                            .name(QuestTable.STATE)
                            .build())
                    .content("Start")
                    .build();
            WorldLoopExtension.runInPass(() -> QuestPlay.openLog(other, List.of(notYetStarted)));
        }

        assertThat(talk(leader)).isEqualTo(REWARDED);

        hasTheReward(leader);
        hasTheReward(member);
        hasNothing(other);
        assertThat(locked).as("the lock is for all who have entered").contains(other.getObjectId());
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

    @Test
    void end_shouldPayOnce() {
        talk(leader);

        assertThat(talk(leader)).isEqualTo("noquest.htm");
        assertThat(talk(member)).isEqualTo("noquest.htm");

        hasTheReward(leader);
        hasTheReward(member);
    }

    @Test
    void end_shouldRewardOnce_alsoWhoBeginsTheQuestAnew() {
        talk(leader);
        play.click(leader, TEPIOS_IN_TOWN, "32603-02.html");
        assertThat(isOnTheQuest(leader)).isTrue();

        assertThat(talk(leader)).isEqualTo(NOTHING_LEFT);

        hasTheReward(leader);
    }

    @ParameterizedTest(name = "leads the party: {0}")
    @CsvSource({"true", "false"})
    void end_shouldLeaveTheWordToTheLeader(boolean leads) {
        assertThat(talk(leads ? leader : member)).isEqualTo(leads ? REWARDED : "32530-10.html");

        for (Player player : List.of(leader, member)) {
            if (leads) {
                hasTheReward(player);
            } else {
                hasNothing(player);
            }
        }
        assertThat(locked).hasSize(leads ? 2 : 0);
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"a stranger speaks", "nobody has won", "another hall", "outside any hall", "in town"})
    void end_shouldNotCome(String when) {
        final Player speaker = when.equals("a stranger speaks") ? player() : leader;
        Attackable asked = tepios;
        switch (when) {
            case "a stranger speaks" -> party(speaker, leader, member);
            case "nobody has won" -> asked = tepiosInTheHall();
            case "another hall" -> when(hall.getTemplateId()).thenReturn(template == 115 ? 116 : 115);
            case "outside any hall" -> when(tepios.getInstanceId()).thenReturn(0);
            default -> asked = play.npc(TEPIOS_IN_TOWN);
        }

        play.talk(speaker, asked);

        assertThat(play.pagesOf(speaker)).containsExactly(when.equals("in town") ? "32603-01a.html" : NOTHING_LEFT);
        List.of(speaker, leader, member).forEach(this::hasNothing);
        assertThat(locked).isEmpty();
        verify(hall, never()).setDuration(anyInt());
    }
}
