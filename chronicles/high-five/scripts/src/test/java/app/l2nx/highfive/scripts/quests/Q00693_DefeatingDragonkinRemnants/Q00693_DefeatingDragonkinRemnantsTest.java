/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.l2nx.highfive.scripts.quests.Q00693_DefeatingDragonkinRemnants;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.gracia.GraciaSeed;
import app.l2nx.highfive.gracia.GraciaSeeds;
import app.l2nx.highfive.gracia.GraciaSeedsFixture;
import app.l2nx.highfive.gracia.SeedState;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.reflection.model.ReentryLocks;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.ai.areas.Gracia.instances.SeedOfDestruction.MountedTroops.ChamblainsMountedTroop;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;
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
class Q00693_DefeatingDragonkinRemnantsTest {
    private static final String NAME = "Q00693_DefeatingDragonkinRemnants";
    private static final int EDRIC = 32527;
    private static final int REMNANT_MACHINE = 18703;
    private static final int BATTLEFIELD = 300_001;
    private static final int NEVER_LUCKY = 999;

    private final Bag bag = new Bag();
    private final InstanceManager manager = mock(InstanceManager.class);
    private final Instance reflection = mock(Instance.class);
    private MockedStatic<InstanceManager> managers;
    private ScriptPlay play;
    private Player player;
    private int people;

    @BeforeEach
    void setUp() {
        when(reflection.getId()).thenReturn(BATTLEFIELD);
        when(manager.getInstance(BATTLEFIELD)).thenReturn(reflection);
        managers = mockStatic(InstanceManager.class);
        managers.when(InstanceManager::getInstance).thenReturn(manager);
        play = new ScriptPlay(
                new Q00693_DefeatingDragonkinRemnants(new Reflections(), new Quests(), bag, new Parties()));
        player = person();
    }

    @AfterEach
    void tearDown() {
        play.close();
        managers.close();
    }

    @ParameterizedTest(name = "stage {0} of the seed")
    @CsvSource({"1, 32527-00a.html", "2, 32527-00.html"})
    void edric_shouldSpeakOfTheBattle_onlyWhileTheSeedIsStable(int stage, String page) {
        GraciaSeedsFixture.startAnew();
        WorldLoopExtension.runInPass(() -> GraciaSeeds.set(
                GraciaSeed.DESTRUCTION, SeedState.FIRST.toBuilder().stage(stage).build()));

        play.firstTalk(player, play.npc(EDRIC));

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"74, 32527-lowlevel.html", "75, 32527-01.htm"})
    void edric_shouldOfferTheBattle_fromLevel75(int level, String page) {
        when(player.getLevel()).thenReturn(level);

        play.talk(player, EDRIC);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void registration_shouldComeAfterTheRules() {
        for (String page : List.of("32527-02.html", "32527-03.html", "32527-04.htm", "32527-05.htm")) {
            play.click(player, EDRIC, page);
        }

        assertThat(play.pagesOf(player))
                .containsExactly("32527-02.html", "32527-03.html", "32527-04.htm", "32527-05.htm");
        assertThat(play.stepOf(player, NAME)).isEqualTo(1);
    }

    @ParameterizedTest(name = "battle {0}")
    @ValueSource(ints = {123, 124, 125, 126})
    void registration_shouldBeRefused_onTheDayOfAnyOfTheBattles(int battle) {
        lock(battle, 1);
        play.click(player, EDRIC, "32527-05.htm");
        assertThat(play.pagesOf(player)).containsExactly("32527-12.html");
        assertThat(isOnTheQuest(player)).isFalse();

        lock(battle, 0);
        play.click(player, EDRIC, "32527-05.htm");

        assertThat(isOnTheQuest(player)).isTrue();
    }

    @Test
    void edric_shouldSendAwayWhoComesAlone() {
        register(player);

        play.talk(player, EDRIC);

        assertThat(play.pagesOf(player)).containsExactly("32527-noparty.html");
    }

    @Test
    void edric_shouldAskForTheLeader() {
        final Player leader = person();
        when(leader.getName()).thenReturn("Leona");
        register(player);
        party(leader, player);
        play.write("32527-noleader.html", "Call %leader%");

        play.talk(player, EDRIC);

        assertThat(play.pagesOf(player)).containsExactly("Call Leona");
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"has no quest", "has been in a battle"})
    void edric_shouldNameTheMemberWhoIsNotRegistered(String who) {
        final Player member = person();
        when(member.getName()).thenReturn("Marcus");
        register(player);
        if (who.equals("has been in a battle")) {
            register(member);
            note(member, "difficulty", 1);
        }
        party(player, member);
        play.write("32527-noquest.html", "%member% is missing");

        play.talk(player, EDRIC);

        assertThat(play.pagesOf(player)).containsExactly("Marcus is missing");
    }

    @Test
    void leader_shouldChooseTheBattle_whenEverybodyIsRegistered() {
        final Player member = person();
        register(player);
        register(member);
        party(player, member);

        play.talk(player, EDRIC);
        for (int page = 7; page <= 10; page++) {
            play.click(player, EDRIC, "32527-%02d.html".formatted(page));
        }

        assertThat(play.pagesOf(player))
                .containsExactly("32527-06.htm", "32527-07.html", "32527-08.html", "32527-09.html", "32527-10.html");
    }

    @ParameterizedTest(name = "difficulty {0}, {1} members")
    @CsvSource({
        "1, 9, 333, 14635",
        "2, 9, 555, 14636",
        "3, 9, 777, 14637",
        "4, 9, 999, 14638",
        "1, 6, 498, 14635",
        "2, 7, 710, 14636"
    })
    void victory_shouldPayAChest_byDifficultyAndMembers(int difficulty, int members, int chance, int chest) {
        win(difficulty, members);
        talkDrawing(chance);
        assertThat(bag.content()).isEmpty();

        win(difficulty, members);
        talkDrawing(chance - 1);

        assertThat(bag.content()).isEqualTo(Map.of(chest, 1L));
        assertThat(play.pagesOf(player)).containsExactly("32527-noreward.html", "32527-reward.html");
    }

    @Test
    void victory_shouldBePaidOnce_andTheQuestIsOpenAgain() {
        win(1, 2);

        talkDrawing(NEVER_LUCKY);
        talkDrawing(NEVER_LUCKY);

        assertThat(bag.content()).as("two members have three chances of two").isEqualTo(Map.of(14635, 1L));
        assertThat(play.pagesOf(player)).containsExactly("32527-reward.html", "32527-01.htm");
    }

    @Test
    void victory_shouldWait_forWhoHasLostTheLevel() {
        win(1, 2);
        when(player.getLevel()).thenReturn(74);

        talkDrawing(0);

        assertThat(play.pagesOf(player)).containsExactly("32527-lowlevel.html");
        assertThat(bag.content()).isEmpty();
        assertThat(isOnTheQuest(player)).isTrue();
    }

    @Test
    void victory_shouldPayNothing_inABattleBegunWithoutTheQuest() {
        register(player);
        note(player, "won", 1);

        talkDrawing(0);

        assertThat(play.pagesOf(player)).containsExactly("32527-noreward.html");
        assertThat(isOnTheQuest(player)).isFalse();
    }

    /** What the old script of the battle writes is what the quest reads. */
    @Test
    void victory_shouldBeOfEverybodyLetInAndInside_whateverTheirParty() {
        final Player inside = person();
        final Player outside = person();
        final Player notLetIn = person();
        final List<Player> everybody = List.of(player, inside, outside, notLetIn);
        for (Player each : everybody) {
            register(each);
            note(each, "difficulty", 1);
            note(each, "members", 2);
        }
        List.of(player, inside, notLetIn)
                .forEach(each -> when(each.getInstanceId()).thenReturn(BATTLEFIELD));
        final InstanceWorld battle = battle(123);
        WorldLoopExtension.runInPass(() -> List.of(inside, outside).forEach(battle::addAllowed));
        when(manager.getWorld(BATTLEFIELD)).thenReturn(battle);
        final Npc machine = play.npc(REMNANT_MACHINE);
        when(machine.getInstanceId()).thenReturn(BATTLEFIELD);
        final ChamblainsMountedTroop troop = mock(ChamblainsMountedTroop.class, CALLS_REAL_METHODS);

        try (MockedStatic<World> online = mockStatic(World.class, CALLS_REAL_METHODS)) {
            everybody.forEach(each -> {
                final int id = each.getObjectId();
                online.when(() -> World.getPlayer(id)).thenReturn(each);
            });
            WorldLoopExtension.runInPass(() -> troop.onKill(machine, player, false));
        }
        everybody.forEach(each -> play.talk(each, EDRIC));

        assertThat(play.pagesOf(player)).as("the killer").containsExactly("32527-reward.html");
        assertThat(play.pagesOf(inside)).as("inside").containsExactly("32527-reward.html");
        assertThat(play.pagesOf(outside)).as("outside").containsExactly("32527-11.html");
        assertThat(play.pagesOf(notLetIn)).as("not let in").containsExactly("32527-11.html");
    }

    @ParameterizedTest(name = "difficulty {0}")
    @CsvSource({"1, 123", "2, 124", "3, 125", "4, 126"})
    void whoLeftTheBattle_shouldComeBack_whileItGoesOn(int difficulty, int template) {
        fight(difficulty);
        final InstanceWorld battle = battle(template);
        when(manager.getPlayerWorld(player)).thenReturn(battle);

        play.talk(player, EDRIC);
        play.click(player, EDRIC, "reenter");

        verify(player).teleToLocation(any(ILocational.class), eq(BATTLEFIELD), eq(0));
        assertThat(play.pagesOf(player)).containsExactly("32527-11.html");
        assertThat(isOnTheQuest(player)).isTrue();
    }

    @Test
    void whoLeftTheBattle_shouldLoseTheQuest_whenItIsOver() {
        fight(1);

        play.click(player, EDRIC, "reenter");
        play.talk(player, EDRIC);

        assertThat(play.pagesOf(player)).containsExactly("32527-noreward.html", "32527-01.htm");
        verify(manager, never()).createDynamicInstance(anyInt());
    }

    @Test
    void whoLeftTheBattle_shouldStayOutside_whileInAnotherInstance() {
        fight(1);
        final InstanceWorld another = battle(115);
        when(reflection.getPlayerCount()).thenReturn(1);
        when(manager.getPlayerWorld(player)).thenReturn(another);

        play.click(player, EDRIC, "reenter");

        verify(player, never()).teleToLocation(any(ILocational.class), anyInt(), anyInt());
        assertThat(isOnTheQuest(player)).isTrue();
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"the battle has not begun", "the battle is won"})
    void wayBack_shouldLeadNowhere_when(String when) {
        if (when.equals("the battle is won")) {
            win(1, 2);
        } else {
            register(player);
        }

        play.click(player, EDRIC, "reenter");

        assertThat(play.pagesOf(player)).containsExactly("noquest.htm");
        assertThat(isOnTheQuest(player)).isTrue();
    }

    private Player person() {
        final Player person = play.player();
        final int id = ++people;
        when(person.getObjectId()).thenReturn(id);
        when(person.getLevel()).thenReturn(80);
        WorldLoopExtension.runInPass(() -> ReentryLocks.KEY.attach(person, new ReentryLocks()));
        return person;
    }

    private static void party(Player leader, Player member) {
        final List<Player> members = List.of(leader, member);
        final Party party = mock(Party.class);
        when(party.getLeader()).thenReturn(leader);
        when(party.isLeader(leader)).thenReturn(true);
        when(party.getMembers()).thenReturn(members);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(members))
                .when(party)
                .collectMembers(any());
        members.forEach(each -> when(each.getParty()).thenReturn(party));
    }

    private void register(Player person) {
        play.startQuest(person, NAME, 1);
    }

    private void fight(int difficulty) {
        register(player);
        note(player, "difficulty", difficulty);
    }

    private void win(int difficulty, int members) {
        fight(difficulty);
        note(player, "members", members);
        note(player, "won", 1);
    }

    /** As the script of the battle does. */
    private static void note(Player person, String name, int value) {
        WorldLoopExtension.runInPass(() -> person.getQuestState(NAME).set(name, value));
    }

    private static boolean isOnTheQuest(Player person) {
        return WorldLoopExtension.callInPass(() -> person.getQuestState(NAME) != null);
    }

    /** The player belongs to it. */
    private InstanceWorld battle(int template) {
        when(reflection.getTemplateId()).thenReturn(template);
        return WorldLoopExtension.callInPass(() -> {
            final InstanceWorld battle = new InstanceWorld();
            battle.setInstance(reflection);
            battle.addAllowed(player);
            return battle;
        });
    }

    private void lock(int template, int hours) {
        WorldLoopExtension.runInPass(
                () -> Reentries.lock(player, template, ClockBridge.wallMillis() + (hours * 3_600_000L)));
    }

    private void talkDrawing(int number) {
        final RandomGenerator random = mock(RandomGenerator.class);
        when(random.nextInt(1000)).thenReturn(number);
        try (MockedStatic<ClockBridge> clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS)) {
            clock.when(ClockBridge::random).thenReturn(random);
            play.talk(player, EDRIC);
        }
    }
}
