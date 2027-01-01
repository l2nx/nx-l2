/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Gracia.instances.HallOfSuffering;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.highfive.chat.view.TimerShown;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q00694_BreakThroughTheHallOfSuffering.Q00694_BreakThroughTheHallOfSuffering;
import app.l2nx.highfive.scripts.quests.Q00695_DefendTheHallOfSuffering.Q00695_DefendTheHallOfSuffering;
import app.l2nx.highfive.scripts.quests.suffering.SufferingCourse;
import app.l2nx.highfive.scripts.quests.warden.DungeonStage;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.random.RandomGenerator;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.Parameter;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

@ParameterizedClass(name = "{0}")
@EnumSource
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class HallOfSufferingTest {
    private static final int MOUTH_OF_EKIMUS = 32_537;
    private static final int TUMOR = 18_704;
    private static final int DESTROYED_TUMOR = 32_531;
    private static final int KLODEKUS = 25_665;
    private static final int KLANIKUS = 25_666;
    private static final int TEPIOS = 32_530;
    private static final int[] GUARDS = {22_509, 22_510, 22_511, 22_512, 22_513};
    private static final Location PLACE_OF_KLODEKUS = new Location(-173_727, 218_169, -9_536);
    private static final Location PLACE_OF_KLANIKUS = new Location(-173_727, 218_049, -9_536);
    private static final int HP = 1_000;
    private static final Duration LOOK = Duration.ofSeconds(10);

    @Parameter
    private Side side;

    private final ManualGameClock time = new ManualGameClock(WorldLoopExtension.WALL_START, ZoneOffset.UTC);
    private final Quests quests = mock(Quests.class);
    private final SufferingCourse course = mock(SufferingCourse.class);
    private final Death death = mock(Death.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Casting casting = mock(Casting.class);
    private final Queue<Integer> draws = new ArrayDeque<>();
    private final List<AutoCloseable> bindings = new ArrayList<>();
    private MockedStatic<Health> health;
    private DungeonStage stage;
    private ScriptPlay play;
    private Player leader;
    private Player member;

    @RequiredArgsConstructor
    private enum Side {
        ATTACK("attack", 115, new Location(-187_567, 205_570, -9_538), Q00694_BreakThroughTheHallOfSuffering.class),
        DEFENCE("defence", 116, new Location(-174_701, 218_109, -9_592), Q00695_DefendTheHallOfSuffering.class);

        private final String link;
        private final int template;
        private final Location entrance;
        private final Class<?> quest;
    }

    @BeforeEach
    void setUp() {
        final RandomGenerator dice = mock(RandomGenerator.class);
        when(dice.nextInt(anyInt())).thenAnswer(_ -> draws.remove());
        bindings.add(FixedClockBinding.bind(time, () -> dice));
        health = mockStatic(Health.class);
        bindings.add(health);
        stageTheDeaths();

        stage = new DungeonStage();
        bindings.add(stage);
        play = stage.play(new HallOfSuffering(
                new Reflections(), new Parties(), quests, course, stage.spawns(), death, ai, casting));
        for (int room = 1; room <= 5; room++) {
            stage.group("room" + room, 22_509, 22_510, TUMOR);
        }
        stage.group("twins", KLODEKUS, KLANIKUS);
        stage.group("tepios", TEPIOS);
        leader = person("Leona");
        member = person("Marcus");
    }

    private void stageTheDeaths() {
        doAnswer(call -> setDead(call.getArgument(0), true)).when(death).fall(any());
        doAnswer(call -> setDead(call.getArgument(0), true)).when(death).killFallen(any(), any());
        doAnswer(call -> setDead(call.getArgument(0), true)).when(death).kill(any(), any());
        doAnswer(call -> setDead(call.getArgument(0), false)).when(death).getUp(any(), anyDouble());
    }

    private static Object setDead(Npc npc, boolean dead) {
        when(npc.isDead()).thenReturn(dead);
        return null;
    }

    @AfterEach
    void tearDown() throws Exception {
        for (AutoCloseable binding : bindings.reversed()) {
            binding.close();
        }
    }

    private Player person(String name) {
        final Player person = stage.player(name);
        setAtTheFirstStep(person, true);
        return person;
    }

    private void setAtTheFirstStep(Player player, boolean isThere) {
        final QuestProgress progress = mock(QuestProgress.class);
        when(progress.isAtStep(1)).thenReturn(isThere);
        when(quests.of(player, side.quest)).thenReturn(progress);
    }

    private void ask(Player player) {
        play.click(player, MOUTH_OF_EKIMUS, side.link);
    }

    private int enter() {
        stage.party(leader, member);
        ask(leader);
        return stage.dungeon().getId();
    }

    private List<Attackable> npcs(int run, int... npcIds) {
        return stage.npcs(npcIds).filter(npc -> npc.getInstanceId() == run).toList();
    }

    private Attackable last(int run, int npcId) {
        return npcs(run, npcId).getLast();
    }

    private int reachTheTwins() {
        final int run = enter();
        clearTheRooms(run);
        return run;
    }

    private void clearTheRooms(int run) {
        while (npcs(run, KLODEKUS).isEmpty()) {
            npcs(run, 22_509, 22_510, TUMOR).stream()
                    .filter(npc -> !npc.isDead())
                    .toList()
                    .forEach(npc -> stage.kill(leader, npc));
        }
        for (int twin : List.of(KLODEKUS, KLANIKUS)) {
            final Attackable npc = last(run, twin);
            when(npc.getCurrentHp()).thenReturn((double) HP);
            when(npc.isInCombat()).thenReturn(true);
        }
    }

    /** @param left the HP the blow has left the twin */
    private void strike(Attackable twin, double left) {
        when(twin.getCurrentHp()).thenReturn(left);
        play.attack(member, twin, 1, null);
    }

    /** The first blow has fallen, so the next one may bring a twin down. */
    private int fight() {
        final int run = reachTheTwins();
        strike(last(run, KLODEKUS), HP);
        return run;
    }

    private void leaveInPeace(int run) {
        when(last(run, KLODEKUS).isInCombat()).thenReturn(false);
        when(last(run, KLANIKUS).isInCombat()).thenReturn(false);
    }

    private void tellOfTheDeaths(int run) {
        play.kill(member, last(run, KLANIKUS));
        play.kill(member, last(run, KLODEKUS));
    }

    private void win(int run) {
        strike(last(run, KLODEKUS), 0);
        strike(last(run, KLANIKUS), 0);
        tellOfTheDeaths(run);
    }

    /** In steps, since a timer that repeats runs once in a pass. */
    private void passSeconds(int seconds) {
        for (int second = 0; second < seconds; second++) {
            play.pass(Duration.ofSeconds(1));
        }
    }

    @Nested
    class Entry {
        @Test
        void mouth_shouldAnswerOnlyTheLeaderOfAParty() {
            ask(leader);
            verify(leader).tell(MessageKey.YOU_ARE_NOT_CURRENTLY_IN_A_PARTY_SO_YOU_CANNOT_ENTER);

            stage.party(leader, member);
            ask(member);
            verify(member).tell(MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);

            assertThat(stage.templatesOfTheRuns()).isEmpty();
        }

        @Test
        void party_shouldEnterARunOfThisSide_withTheFirstRoom() {
            final int run = enter();

            assertThat(stage.templatesOfTheRuns()).containsExactly(side.template);
            verify(leader).teleToLocation(side.entrance, run, 0);
            verify(member).teleToLocation(side.entrance, run, 0);
            assertThat(stage.calledGroups()).containsExactly("room1");
        }

        @Test
        void gameMaster_shouldEnterAlone() {
            when(leader.isGM()).thenReturn(true);
            setAtTheFirstStep(leader, false);

            ask(leader);

            assertThat(leader.getInstanceId()).isEqualTo(stage.dungeon().getId());
        }

        @Test
        void member_shouldComeBackToTheEntrance_whateverHasChanged() {
            final int run = enter();
            stage.put(member, 0);
            when(member.getParty()).thenReturn(null);
            when(member.getLevel()).thenReturn(83);

            ask(member);

            assertThat(member.getInstanceId()).isEqualTo(run);
            assertThat(stage.calledGroups()).containsExactly("room1");
        }

        @ParameterizedTest(name = "level {0}: {1}")
        @CsvSource({"74, false", "75, true", "82, true", "83, false"})
        void party_shouldBeOfLevel75To82(int level, boolean fits) {
            stage.party(leader, member);
            when(member.getLevel()).thenReturn(level);

            ask(leader);

            assertEnters(fits, MessageKey.C1_S_LEVEL_DOES_NOT_CORRESPOND_TO_THE_REQUIREMENTS_FOR_ENTRY);
        }

        @ParameterizedTest(name = "{0} above: {1}")
        @CsvSource({"1000, true", "1001, false"})
        void party_shouldStandWithin1000OfItsLeader(int height, boolean fits) {
            stage.party(leader, member);
            when(member.getZ()).thenReturn(height);

            ask(leader);

            assertEnters(fits, MessageKey.C1_IS_IN_A_LOCATION_WHICH_CANNOT_BE_ENTERED_THEREFORE_IT_CANNOT_BE_PROCESSED);
        }

        @Test
        void party_shouldBeRefused_whenAMemberIsNotAtTheFirstStepOfTheQuest() {
            stage.party(leader, member);
            setAtTheFirstStep(member, false);

            ask(leader);

            assertEnters(false, MessageKey.C1_S_QUEST_REQUIREMENT_IS_NOT_SUFFICIENT_AND_CANNOT_BE_ENTERED);
        }

        @Test
        void party_shouldBeRefused_whileAMemberIsLocked() {
            stage.party(leader, member);
            final long now = WorldLoopExtension.WALL_START.toEpochMilli();
            WorldLoopExtension.runInPass(() -> Reentries.lock(member, side.template, now + 1));

            ask(leader);

            assertEnters(false, MessageKey.C1_MAY_NOT_RE_ENTER_YET);
        }

        private void assertEnters(boolean fits, MessageKey refusal) {
            assertThat(stage.templatesOfTheRuns()).hasSize(fits ? 1 : 0);
            verify(leader, times(fits ? 0 : 1))
                    .tell(MessageShown.builder(refusal).player("Marcus").build());
        }
    }

    @Nested
    class Rooms {
        @Test
        void room_shouldBringTheNext_withTheNewsOfItsLastKill() {
            final int run = enter();
            final List<Attackable> room = npcs(run, 22_509, 22_510, TUMOR);
            room.forEach(stage::dieUntold);

            play.kill(leader, room.get(0));
            play.kill(leader, room.get(1));
            assertThat(stage.calledGroups()).containsExactly("room1");
            play.kill(leader, room.get(2));

            assertThat(stage.calledGroups()).containsExactly("room1", "room2");
        }

        @Test
        void rooms_shouldBeFive_andTheTwinsBehindThem() {
            final int run = reachTheTwins();

            assertThat(stage.calledGroups()).containsExactly("room1", "room2", "room3", "room4", "room5", "twins");
            verify(death).survive(last(run, KLODEKUS));
            verify(death).survive(last(run, KLANIKUS));
        }

        @Test
        void tumor_shouldDoNothing_andHaveHalfOfItsHp() {
            final int run = enter();
            final Attackable tumor = play.npc(TUMOR);
            when(tumor.getMaxHp()).thenReturn(900);
            final Attackable monster = play.npc(22_509);
            doReturn(List.of(monster, tumor)).when(stage.dungeon()).spawnGroup("room2");

            npcs(run, 22_509, 22_510, TUMOR).forEach(npc -> stage.kill(leader, npc));

            verify(ai).pause(tumor);
            health.verify(() -> Health.setHp(tumor, 450));
            verify(ai, never()).pause(monster);
        }

        @Test
        void tumor_shouldLeaveADestroyedOne_inItsPlace() {
            final int run = enter();
            final Attackable tumor = last(run, TUMOR);
            final Location place = new Location(1, 2, 3, 4);
            when(tumor.getLocation()).thenReturn(place);

            stage.kill(leader, tumor);

            verify(stage.spawns()).despawn(tumor);
            verify(stage.spawns()).spawn(DESTROYED_TUMOR, place, run);
        }

        @ParameterizedTest(name = "{0}: {1}")
        @CsvSource({"100, 400", "1, 4", "0, 2000", "-5, 2000"})
        void healer_shouldDrawTheHateOfAMonster_andNothingMore(int effectPoint, int hate) {
            final Attackable monster = npcs(enter(), 22_509).getFirst();
            clearInvocations(ai);

            play.castBeside(member, monster, monster, skill(true, effectPoint));

            verify(ai).hate(monster, member, hate);
            verify(ai, never()).attack(any(), any());
            verify(ai, never()).attack(any(), any(), anyInt());
        }

        @Test
        void skillThatHealsNobody_shouldDrawNoHate() {
            final Attackable monster = npcs(enter(), 22_509).getFirst();

            play.castBeside(member, monster, monster, skill(false, 100));

            verify(ai, never()).hate(any(), any(), anyInt());
        }

        private static Skill skill(boolean heals, int effectPoint) {
            final Skill skill = mock(Skill.class);
            when(skill.hasEffectType(EffectType.REBALANCE_HP, EffectType.HEAL)).thenReturn(heals);
            when(skill.getEffectPoint()).thenReturn(effectPoint);
            return skill;
        }
    }

    @Nested
    class Fight {
        @Test
        void firstBlow_shouldTakeTheRunOfTheDay_andBringNobodyDown() {
            final int run = reachTheTwins();
            final Attackable klodekus = last(run, KLODEKUS);

            try (MockedStatic<Reentries> locks = mockStatic(Reentries.class)) {
                strike(klodekus, 0);
                strike(klodekus, HP);

                locks.verify(() -> Reentries.lockRunOf(klodekus));
            }
            verify(death, never()).fall(any());
        }

        @ParameterizedTest(name = "{0} HP left: {1}")
        @CsvSource({"1, 0", "0.4, 1", "0, 1"})
        void twin_shouldFall_whenItsHpHaveRunOut(double left, int falls) {
            final Attackable klanikus = last(fight(), KLANIKUS);

            strike(klanikus, left);

            verify(death, times(falls)).fall(klanikus);
        }

        @Test
        void twin_shouldStand_whenABlowIsLargerThanWhatItHasLeft_butTookNothing() {
            final Attackable klanikus = last(fight(), KLANIKUS);

            play.attack(member, klanikus, 2 * HP, null);

            verify(death, never()).fall(any());
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(ints = {KLODEKUS, KLANIKUS})
        void fallen_shouldGetUpAfter20Seconds_likeTheOther(int fallen) {
            final int run = fight();
            final Attackable lying = last(run, fallen);
            final Attackable standing = last(run, otherThan(fallen));
            when(standing.getCurrentHp()).thenReturn(321.0);
            when(ai.enemyOf(standing)).thenReturn(leader);
            strike(lying, 0);

            passSeconds(19);
            verify(death, never()).getUp(any(), anyDouble());
            passSeconds(1);

            final InOrder order = inOrder(death, casting, ai);
            order.verify(death).getUp(lying, 321);
            order.verify(casting).cast(eq(lying), eq(lying), any(SkillHolder.class));
            order.verify(ai).attack(lying, leader, 1_000);
            order.verify(death).prevent(standing);
            verify(death, never()).prevent(lying);
        }

        @Test
        void fallen_shouldGoForNobody_whenTheOtherHatesNobody() {
            final int run = fight();

            strike(last(run, KLODEKUS), 0);
            passSeconds(20);

            verify(death).getUp(last(run, KLODEKUS), HP);
            verify(ai, never()).attack(any(), any(), anyInt());
        }

        @Test
        void other_shouldBeSparedFor30Seconds_whenTheFallenGetsUp() {
            final int run = fight();
            final Attackable standing = last(run, KLANIKUS);
            // Or the look at their distance, every 10 seconds, would end it.
            when(last(run, KLODEKUS).getX()).thenReturn(600);
            strike(last(run, KLODEKUS), 0);
            passSeconds(20);

            passSeconds(29);
            verify(death, never()).allow(standing);
            passSeconds(1);

            verify(death).allow(standing);
        }

        @ParameterizedTest(name = "{0} lies")
        @ValueSource(ints = {KLODEKUS, KLANIKUS})
        void twins_shouldBothDie_whenTheSecondIsBroughtDownWhileTheFirstLies(int fallen) {
            final int run = fight();
            final Attackable lying = last(run, fallen);
            final Attackable standing = last(run, otherThan(fallen));
            strike(lying, 0);

            strike(standing, HP);
            verify(death, never()).kill(any(), any());
            strike(standing, 0);

            final InOrder order = inOrder(death);
            order.verify(death).killFallen(lying, member);
            order.verify(death).kill(standing, member);
        }

        @Test
        void blow_shouldDoNothing_toATwinThatLies() {
            final int run = fight();
            strike(last(run, KLODEKUS), 0);

            strike(last(run, KLODEKUS), 0);

            verify(death).fall(any());
            verify(death, never()).killFallen(any(), any());
            verify(death, never()).kill(any(), any());
        }

        @Test
        void twins_shouldStayDead_whenTheSecondDiesJustBeforeTheFirstWouldGetUp() {
            final int run = fight();
            strike(last(run, KLODEKUS), 0);
            passSeconds(19);

            strike(last(run, KLANIKUS), 0);
            passSeconds(2);
            tellOfTheDeaths(run);

            verify(death, never()).getUp(any(), anyDouble());
            assertThat(npcs(run, TEPIOS)).hasSize(1);
        }

        @Test
        void blow_shouldDoNothing_afterBothHaveDied() {
            final int run = fight();
            strike(last(run, KLODEKUS), 0);
            strike(last(run, KLANIKUS), 0);
            clearInvocations(death);

            strike(last(run, KLANIKUS), 0);
            strike(last(run, KLODEKUS), 0);

            verifyNoInteractions(death);
        }

        @ParameterizedTest(name = "{0} apart: {1}")
        @CsvSource({"500, false", "501, true"})
        void twins_shouldBeSpared_whileTheyAreApart(int distance, boolean spared) {
            final int run = fight();
            when(last(run, KLANIKUS).getX()).thenReturn(distance);

            passSeconds(9);
            verify(death, never()).prevent(any());
            verify(death, never()).allow(any());
            passSeconds(1);

            for (int twin : List.of(KLODEKUS, KLANIKUS)) {
                verify(death, times(spared ? 1 : 0)).prevent(last(run, twin));
                verify(death, times(spared ? 0 : 1)).allow(last(run, twin));
            }
        }

        @Test
        void look_shouldGoOnEvery10Seconds_alsoWhenTheFightPauses() {
            final int run = fight();
            leaveInPeace(run);
            passSeconds(70);

            strike(last(run, KLANIKUS), HP);
            passSeconds(50);

            verify(death, times(12)).allow(last(run, KLODEKUS));
        }

        private static int otherThan(int twin) {
            return twin == KLODEKUS ? KLANIKUS : KLODEKUS;
        }
    }

    @Nested
    class Guards {
        @ParameterizedTest(name = "a draw of {0}: {1}")
        @CsvSource({"32, 2", "33, 1"})
        void guards_shouldComeAfterAMinute_asTheDrawSays(int draw, int expected) {
            final int run = fight();
            final int before = guards(run).size();
            when(ai.enemyOf(last(run, KLODEKUS))).thenReturn(member);

            passSeconds(59);
            assertThat(guards(run)).hasSize(before);
            draws.addAll(List.of(4, draw, 1));
            passSeconds(1);

            final List<Attackable> come =
                    guards(run).subList(before, guards(run).size());
            assertThat(come)
                    .extracting(Npc::getId)
                    .containsExactlyElementsOf(List.of(22_513, 22_510).subList(0, expected));
            verify(stage.spawns()).spawn(22_513, PLACE_OF_KLODEKUS, run);
            verify(stage.spawns(), times(expected - 1)).spawn(22_510, PLACE_OF_KLANIKUS, run);
            come.forEach(guard -> verify(ai).hate(guard, member, 1));
            come.forEach(guard -> verify(ai, never()).attack(eq(guard), any(Creature.class)));
        }

        @Test
        void guards_shouldComeAgainEachMinute() {
            final int run = fight();
            final int before = guards(run).size();
            draws.addAll(List.of(0, 99, 0, 99));

            passSeconds(120);

            assertThat(guards(run)).hasSize(before + 2);
        }

        @Test
        void guards_shouldStayAway_whenNeitherTwinFights_andTheNextBlowIsTheFirstAgain() {
            final int run = fight();
            final int before = guards(run).size();
            leaveInPeace(run);

            passSeconds(120);
            assertThat(guards(run)).hasSize(before);

            when(last(run, KLANIKUS).isInCombat()).thenReturn(true);
            strike(last(run, KLANIKUS), 0);
            verify(death, never()).fall(any());
            draws.addAll(List.of(0, 99));
            passSeconds(60);

            assertThat(guards(run)).hasSize(before + 1);
        }

        private List<Attackable> guards(int run) {
            return npcs(run, GUARDS);
        }
    }

    @Nested
    class Victory {
        @Test
        void victory_shouldBringTepios_andCloseTheHall() {
            final int run = fight();
            final Instance hall = stage.dungeon();
            final long start = time.gameMillis();
            when(hall.getInstanceStartTime()).thenReturn(start);
            time.advance(Duration.ofMinutes(25));

            win(run);

            assertThat(npcs(run, TEPIOS)).hasSize(1);
            verify(course).setPrize(last(run, TEPIOS), Duration.ofMinutes(25));
            verify(hall).setDuration(300_000);
            verify(hall).setEmptyDestroyTime(0);
            for (Player player : List.of(leader, member)) {
                final TimerShown gone = TimerShown.builder()
                        .handle(player.getObjectId())
                        .gone(true)
                        .countsUp(true)
                        .build();
                verify(player).tell(gone);
            }
        }

        @Test
        void victory_shouldNotCome_whileATwinLies() {
            final int run = fight();
            strike(last(run, KLODEKUS), 0);

            assertThat(npcs(run, TEPIOS)).isEmpty();
            verify(stage.dungeon(), never()).setDuration(anyInt());
        }

        @Test
        void fight_shouldEndWithTheDeathOfBoth() {
            final int run = fight();
            final int before = npcs(run, GUARDS).size();
            win(run);
            clearInvocations(death);

            passSeconds(90);

            assertThat(npcs(run, GUARDS)).hasSize(before);
            verifyNoInteractions(death);
        }

        @Test
        void run_shouldGoOn_whenAnotherIsWon() {
            final int first = fight();
            final Player other = person("Petra");
            stage.party(other, person("Quentin"));
            ask(other);
            final int second = stage.dungeon().getId();
            clearTheRooms(second);
            strike(last(second, KLANIKUS), HP);

            win(first);
            passSeconds((int) LOOK.toSeconds());

            assertThat(npcs(first, TEPIOS)).hasSize(1);
            assertThat(npcs(second, TEPIOS)).isEmpty();
            verify(death).allow(last(second, KLODEKUS));
            verify(death, never()).allow(last(first, KLODEKUS));
        }
    }
}
