/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.instances.CrystalCaverns;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.view.CameraMoved;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.message.view.SoundPlayedAt;
import app.l2nx.highfive.movement.Flights;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q00131_BirdInACage.Q00131_BirdInACage;
import app.l2nx.highfive.scripts.quests.warden.DungeonStage;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.List;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class BaylorsLairTest {
    private static final int CAVERNS = 10;
    private static final int GUIDE_BEHIND_A_BOSS = 32_280;
    private static final int GUIDE_BEHIND_BAYLOR = 32_279;
    private static final int PARME = 32_271;
    private static final int BAYLOR = 29_099;
    private static final int GUARD = 29_104;
    private static final int CAMERA = 29_120;
    private static final int ALARM = 18_474;

    private static final int[] CRYSTALS = {9_695, 9_696, 9_697};
    private static final int WATER_DRAGON_CLAW = 2_360;
    private static final SkillHolder BERSERK = new SkillHolder(5_224, 1);
    private static final SkillHolder INVINCIBLE = new SkillHolder(5_225, 1);
    private static final SkillHolder STRONG_PUNCH = new SkillHolder(5_229, 1);

    private static final Location PLACE_OF_BAYLOR = new Location(153_572, 142_075, -12_738, 10_800);
    private static final Location PLACE_OF_THE_CAMERA = new Location(153_273, 141_400, -12_738, 10_800);

    private static final Duration A_MOMENT = Duration.ofMillis(1);
    private static final Duration A_SECOND = Duration.ofSeconds(1);
    private static final Duration BETWEEN_TWO_MOVES = Duration.ofSeconds(5);
    private static final Duration HALF_A_MINUTE = Duration.ofSeconds(30);
    private static final Duration UNTIL_THE_ALARM = Duration.ofSeconds(40);
    private static final Duration LENGTH_OF_THE_SCENE = Duration.ofMillis(57_200);

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final Caverns caverns = mock(Caverns.class);
    private final Quests quests = mock(Quests.class);
    private final Movements movements = mock(Movements.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Casting casting = mock(Casting.class);
    private final Speech speech = mock(Speech.class);
    private final Death death = mock(Death.class);

    private int percent = 99;
    private int pick;
    private boolean coin;
    private FixedClockBinding clock;
    private MockedStatic<Replication> replication;
    private MockedStatic<Flights> flights;
    private DungeonStage stage;
    private ScriptPlay play;
    private Player leader;
    private Player member;
    private Instance run;
    private Attackable guide;

    @BeforeEach
    void setUp() {
        final RandomGenerator dice = mock(RandomGenerator.class);
        when(dice.nextInt(anyInt())).thenAnswer(call -> call.<Integer>getArgument(0) == 100 ? percent : pick);
        when(dice.nextBoolean()).thenAnswer(_ -> coin);
        clock = FixedClockBinding.bind(new ManualGameClock(WorldLoopExtension.WALL_START, ZoneOffset.UTC), () -> dice);
        replication = mockStatic(Replication.class);
        flights = mockStatic(Flights.class);

        stage = new DungeonStage();
        play = stage.play(new BaylorsLair(
                new Reflections(),
                caverns,
                quests,
                new Parties(),
                ScriptPlay.timers(),
                stage.spawns(),
                movements,
                ai,
                casting,
                speech,
                death));

        leader = stage.player("Leader");
        member = stage.player("Member");
        stage.party(leader, member);
        run = makeARun();
        guide = stage.bring(GUIDE_BEHIND_A_BOSS, run.getId());
        when(caverns.mayGoOn(leader, CRYSTALS)).thenReturn(true);
        when(casting.cast(any(), eq(INVINCIBLE))).thenReturn(true);
    }

    private Instance makeARun() {
        final ReflectionScope<Object> entrance = new Reflections().of(CAVERNS, Object.class, Object::new);
        WorldLoopExtension.runInPass(() -> entrance.enter(leader, new Location(143_348, 148_707, -11_972)));
        final Instance made = stage.dungeon();
        final long now = ClockBridge.gameMillis();
        when(made.getInstanceStartTime()).thenReturn(now);
        stage.put(member, made.getId());
        return made;
    }

    @AfterEach
    void close() {
        stage.close();
        flights.close();
        replication.close();
        clock.close();
    }

    private void begin() {
        play.talk(leader, guide);
    }

    private Attackable playTheScene() {
        begin();
        play.pass(LENGTH_OF_THE_SCENE);
        return stage.last(BAYLOR);
    }

    private Attackable beginTheFight() {
        final Attackable baylor = playTheScene();
        wound(baylor, 1_000);
        when(baylor.isInCombat()).thenReturn(true);
        play.pass(A_SECOND);
        return baylor;
    }

    private static void wound(Attackable baylor, int hp) {
        when(baylor.getMaxHp()).thenReturn(1_000);
        when(baylor.getCurrentHp()).thenReturn((double) hp);
    }

    private static Skill skill(int id) {
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(id);
        return skill;
    }

    private void assertNobodyThrew(Player player) {
        flights.verify(() -> Flights.throwUp(any(), eq(player), anyInt()), never());
    }

    @Nested
    class Begin {
        @Test
        void guide_shouldLeadNobody_whenThePartyMayNot() {
            when(caverns.mayGoOn(leader, CRYSTALS)).thenReturn(false);

            begin();
            play.pass(LENGTH_OF_THE_SCENE);

            verifyNoInteractions(movements);
            assertThat(stage.npcs(BAYLOR)).isEmpty();
            verify(run, never()).setDuration(anyInt());
        }

        @Test
        void guide_shouldLeadThePartyOntoARing_whereEachIsHeld() {
            begin();

            final InOrder steps = inOrder(movements);
            steps.verify(movements).teleport(leader, new Location(153_721, 142_075, -12_737));
            steps.verify(movements).hold(leader);
            steps.verify(movements).teleport(member, new Location(153_421, 142_075, -12_737));
            steps.verify(movements).hold(member);
        }

        @Test
        void guide_shouldLeadThePartyOnce() {
            begin();
            clearInvocations(movements, caverns);

            begin();
            play.pass(LENGTH_OF_THE_SCENE);

            verify(movements, never()).teleport(any(), any());
            verifyNoInteractions(caverns);
            assertThat(stage.npcs(BAYLOR)).hasSize(1);
        }

        @ParameterizedTest(name = "begun at minute {0}: {1} minutes are left")
        @CsvSource({"20, 70", "84, 6", "89, 5", "93, 5"})
        void run_shouldLastTheRestOfItsTime_butFiveMinutesAtLeast(int age, int left) {
            final long start =
                    ClockBridge.gameMillis() - Duration.ofMinutes(age).toMillis();
            when(run.getInstanceStartTime()).thenReturn(start);

            begin();

            verify(run).setDuration((int) Duration.ofMinutes(left).toMillis());
        }

        @Test
        void visitor_shouldStayWhereTheyAre() {
            final Player visitor = stage.player("Visitor");
            stage.put(visitor, run.getId());

            playTheScene();

            verify(movements, never()).teleport(eq(visitor), any());
            verify(movements, never()).hold(visitor);
            assertNobodyThrew(visitor);
        }
    }

    @Nested
    class TheScene {
        private Duration passed = Duration.ZERO;

        private void passTo(int millis) {
            final Duration time = Duration.ofMillis(millis);
            play.pass(time.minus(passed).minus(A_MOMENT));
            replication.clearInvocations();
            play.pass(A_MOMENT);
            passed = time;
        }

        private void assertCamera(Npc at, int distance, int yaw, int pitch, int travel, int stay) {
            final CameraMoved picture =
                    CameraMoved.of(at, distance, yaw, pitch, travel, stay).inWidescreen();
            replication.verify(() -> Replication.emit(at, picture));
        }

        private void assertGesture(Npc baylor, int gesture) {
            replication.verify(() -> Replication.emit(baylor, GestureShown.of(baylor, gesture)));
        }

        @Test
        void scene_shouldBePlayed_pictureByPicture() {
            begin();

            passTo(30_000);
            final Attackable baylor = stage.last(BAYLOR);
            final Attackable camera = stage.last(CAMERA);
            verify(stage.spawns()).spawn(BAYLOR, PLACE_OF_BAYLOR, run.getId());
            verify(stage.spawns()).spawn(CAMERA, PLACE_OF_THE_CAMERA, run.getId());
            verify(ai).pause(baylor);
            assertCamera(camera, 700, -45, 160, 500, 15_200);

            passTo(32_000);
            assertTheGuardsSurroundHim();

            passTo(32_200);
            assertGesture(baylor, 1);

            passTo(43_200);
            assertCamera(baylor, 500, -45, 170, 5_000, 9_000);

            passTo(51_200);
            assertCamera(baylor, 300, 0, 120, 2_000, 5_000);
            assertGesture(baylor, 3);

            passTo(55_200);
            assertCamera(baylor, 747, 0, 160, 2_000, 3_000);
            replication.verify(() -> Replication.emit(baylor, SkillAnimationPlayed.of(baylor, 5_402, 1, 2_000)));
            verify(ai, never()).resume(any());
            verify(movements, never()).release(any());

            passTo(57_200);
            assertTheSceneIsOver(baylor, camera);
        }

        private void assertTheGuardsSurroundHim() {
            final ArgumentCaptor<Location> places = ArgumentCaptor.forClass(Location.class);
            final int reflection = run.getId();
            verify(stage.spawns(), times(10)).spawn(eq(GUARD), places.capture(), eq(reflection));
            assertThat(places.getAllValues())
                    .doesNotHaveDuplicates()
                    .startsWith(new Location(153_871, 142_075, -12_737), new Location(153_815, 142_248, -12_737))
                    .endsWith(new Location(153_796, 141_877, -12_737));
            stage.npcs(GUARD).forEach(guard -> verify(ai).pause(guard));
        }

        private void assertTheSceneIsOver(Attackable baylor, Attackable camera) {
            verify(stage.spawns()).despawn(camera);
            verify(ai).resume(baylor);
            for (Player raider : List.of(leader, member)) {
                verify(movements).release(raider);
                flights.verify(() -> Flights.throwUp(baylor, raider, 300));
            }
            verify(death).killEach(List.<Npc>copyOf(stage.npcs(GUARD).toList()));
        }

        @Test
        void summon_shouldBeThrownWithItsOwner() {
            final Summon summon = mock(Summon.class);
            when(member.getSummon()).thenReturn(summon);

            final Attackable baylor = playTheScene();

            flights.verify(() -> Flights.throwUp(baylor, summon, 300));
        }

        @Test
        void raider_whoLeavesTheLair_shouldBeReleased_andNotThrown() {
            begin();
            stage.put(member, 0);

            play.pass(LENGTH_OF_THE_SCENE);

            verify(movements).release(member);
            assertNobodyThrew(member);
            flights.verify(() -> Flights.throwUp(stage.last(BAYLOR), leader, 300));
        }

        @Test
        void raider_whoLeavesTheGame_shouldNotBreakTheScene() {
            begin();
            stage.logOut(member);

            play.pass(LENGTH_OF_THE_SCENE);

            verify(ai).resume(stage.last(BAYLOR));
            assertNobodyThrew(member);
        }
    }

    @Nested
    class TheAlarm {
        private Attackable baylor;

        @BeforeEach
        void comeToTheFight() {
            baylor = beginTheFight();
        }

        @ParameterizedTest(name = "place {0}: ({1}, {2})")
        @CsvSource({"0, 153572, 141277", "1, 153572, 142852", "2, 154358, 142075", "3, 152788, 142075"})
        void alarm_shouldSoundAtOneOfFourPlaces(int drawn, int x, int y) {
            pick = drawn;

            play.pass(UNTIL_THE_ALARM.minus(A_MOMENT));
            assertThat(stage.npcs(ALARM)).isEmpty();
            play.pass(A_MOMENT);

            verify(stage.spawns()).spawn(ALARM, new Location(x, y, -12_738, 10_800), run.getId());
            final Attackable alarm = stage.last(ALARM);
            verify(ai).pause(alarm);
            verify(movements).immobilize(alarm);
            verify(speech)
                    .sayInShoutChat(
                            alarm,
                            NpcStringId
                                    .AN_ALARM_HAS_BEEN_SET_OFF_EVERYBODY_WILL_BE_IN_DANGER_IF_THEY_ARE_NOT_TAKEN_CARE_OF_IMMEDIATELY);
        }

        @ParameterizedTest(name = "at {0} of 1,000 HP: {1} alarms")
        @CsvSource({"301, 2", "300, 1"})
        void nextAlarm_shouldFollowTheKill_whileBaylorIsStrong(int hp, int alarms) {
            play.pass(UNTIL_THE_ALARM);
            play.pass(UNTIL_THE_ALARM);
            wound(baylor, hp);

            stage.kill(leader, stage.last(ALARM));
            play.pass(UNTIL_THE_ALARM.minus(A_MOMENT));
            assertThat(stage.npcs(ALARM)).hasSize(1);
            play.pass(A_MOMENT);

            assertThat(stage.npcs(ALARM)).hasSize(alarms);
        }

        @Test
        void alarm_shouldNotSound_onceBaylorIsDead() {
            stage.dieUntold(baylor);

            play.pass(UNTIL_THE_ALARM);

            assertThat(stage.npcs(ALARM)).isEmpty();
        }

        @Test
        void killOfTheAlarm_shouldCallNoOther_onceBaylorIsGone() {
            play.pass(UNTIL_THE_ALARM);
            stage.dieUntold(baylor);
            when(run.getNpc(BAYLOR)).thenReturn(null);

            stage.kill(leader, stage.last(ALARM));
            play.pass(UNTIL_THE_ALARM);

            assertThat(stage.npcs(ALARM)).hasSize(1);
        }
    }

    @Nested
    class TheFight {
        private enum Move {
            NONE,
            INVINCIBLE,
            BERSERK,
            STRONG_PUNCH
        }

        private void act(Attackable baylor, int hp, int drawn) {
            wound(baylor, hp);
            percent = drawn;
            play.pass(BETWEEN_TWO_MOVES);
        }

        private void assertMove(Attackable baylor, Move expected) {
            verify(casting, times(expected == Move.INVINCIBLE ? 1 : 0)).cast(baylor, INVINCIBLE);
            verify(speech, times(expected == Move.INVINCIBLE ? 1 : 0))
                    .sayInShoutChat(baylor, NpcStringId.DEMON_KING_BELETH_GIVE_ME_THE_POWER_AAAHH);
            verify(casting, times(expected == Move.BERSERK ? 1 : 0)).cast(baylor, BERSERK);
            verify(casting, times(expected == Move.STRONG_PUNCH ? 1 : 0)).cast(baylor, leader, STRONG_PUNCH);
        }

        private void assertTwiceInvincible_andThenBerserk(Attackable baylor) {
            act(baylor, 149, 51);
            act(baylor, 149, 51);
            verify(casting, times(2)).cast(baylor, INVINCIBLE);
            verify(casting, never()).cast(baylor, BERSERK);

            act(baylor, 149, 51);

            verify(casting, times(2)).cast(baylor, INVINCIBLE);
            verify(casting).cast(baylor, BERSERK);
        }

        @Test
        void fight_shouldBegin_onlyWhenHeIsInCombat() {
            final Attackable baylor = playTheScene();
            wound(baylor, 1_000);
            percent = 0;

            play.pass(BETWEEN_TWO_MOVES);
            play.pass(BETWEEN_TWO_MOVES);
            assertMove(baylor, Move.NONE);

            when(baylor.isInCombat()).thenReturn(true);
            play.pass(A_SECOND);
            play.pass(BETWEEN_TWO_MOVES.minus(A_MOMENT));
            assertMove(baylor, Move.NONE);
            play.pass(A_MOMENT);
            assertMove(baylor, Move.STRONG_PUNCH);
        }

        @ParameterizedTest(name = "{0} of 1,000 HP and a draw of {1}: {2}")
        @CsvSource({
            "1000, 32, STRONG_PUNCH",
            "1000, 33, NONE",
            "300, 51, NONE",
            "299, 51, BERSERK",
            "299, 50, NONE",
            "299, 32, STRONG_PUNCH",
            "200, 9, STRONG_PUNCH",
            "199, 9, INVINCIBLE",
            "199, 10, NONE",
            "199, 51, NONE",
            "150, 10, NONE",
            "149, 99, INVINCIBLE"
        })
        void baylor_shouldChooseByHisHealthAndTheDraw(int hp, int drawn, Move expected) {
            final Attackable baylor = beginTheFight();

            act(baylor, hp, drawn);

            assertMove(baylor, expected);
        }

        @ParameterizedTest(name = "under {0} with a draw of {1}: {2}")
        @CsvSource({"5224, 51, NONE", "5224, 32, STRONG_PUNCH", "5225, 51, NONE", "5225, 32, STRONG_PUNCH"})
        void baylor_shouldOnlyPunch_whileHeIsStrengthened(int skillId, int drawn, Move expected) {
            final Attackable baylor = beginTheFight();
            when(casting.levelOn(baylor, skillId)).thenReturn(1);

            act(baylor, 149, drawn);

            assertMove(baylor, expected);
        }

        @Test
        void baylor_shouldBecomeInvincible_twiceAtMost() {
            assertTwiceInvincible_andThenBerserk(beginTheFight());
        }

        @ParameterizedTest(name = "a draw of {0}")
        @ValueSource(ints = {51, 32})
        void secondInvincibility_shouldNotBeReplaced_whileItsCastRuns(int drawn) {
            final Attackable baylor = beginTheFight();
            act(baylor, 149, 51);
            act(baylor, 149, 51);
            verify(casting, times(2)).cast(baylor, INVINCIBLE);
            when(casting.isCasting(baylor, INVINCIBLE)).thenReturn(true);

            act(baylor, 149, drawn);

            verify(casting, never()).cast(baylor, BERSERK);
            verify(casting, never()).cast(baylor, leader, STRONG_PUNCH);
        }

        @ParameterizedTest(name = "{0} of 1,000 HP and a draw of {1}: {2} after it")
        @CsvSource({"299, 51, BERSERK", "299, 32, STRONG_PUNCH", "149, 51, INVINCIBLE"})
        void nextMove_shouldWait_untilTheCastOfBerserkIsOver(int hp, int drawn, Move next) {
            final Attackable baylor = beginTheFight();
            when(casting.isCasting(baylor, BERSERK)).thenReturn(true);
            act(baylor, hp, drawn);
            assertMove(baylor, Move.NONE);
            when(casting.isCasting(baylor, BERSERK)).thenReturn(false);

            act(baylor, hp, drawn);

            assertMove(baylor, next);
        }

        @Test
        void invincibility_shouldNotCount_whenTheCastDoesNotBegin() {
            final Attackable baylor = beginTheFight();
            when(casting.cast(baylor, INVINCIBLE)).thenReturn(false);
            act(baylor, 199, 9);
            assertMove(baylor, Move.INVINCIBLE);

            percent = 99;
            play.pass(HALF_A_MINUTE);
            verify(casting, never()).end(any(), any());

            clearInvocations(casting);
            when(casting.cast(baylor, INVINCIBLE)).thenReturn(true);
            assertTwiceInvincible_andThenBerserk(baylor);
        }

        @ParameterizedTest(name = "at {0} of 1,000 HP")
        @ValueSource(ints = {149, 199})
        void firstInvincibility_shouldEndAfterHalfAMinute(int hp) {
            final Attackable baylor = beginTheFight();
            act(baylor, hp, 9);
            assertMove(baylor, Move.INVINCIBLE);
            when(casting.levelOn(baylor, INVINCIBLE.getSkillId())).thenReturn(1);

            assertItIsEnded(baylor, 1);
        }

        @ParameterizedTest(name = "at {0} of 1,000 HP: ends {1} times")
        @CsvSource({"199, 1", "149, 0"})
        void secondInvincibility_shouldLastItsOwnTime_whenClawsHaveEndedTheFirst(int hp, int ends) {
            final Attackable baylor = beginTheFight();
            act(baylor, 199, 9);
            when(baylor.isInvul()).thenReturn(true);
            play.cast(leader, baylor, skill(WATER_DRAGON_CLAW));
            play.cast(member, baylor, skill(WATER_DRAGON_CLAW));
            verify(casting).end(baylor, INVINCIBLE);
            percent = 99;
            play.pass(Duration.ofSeconds(15));
            clearInvocations(casting, speech);

            act(baylor, hp, 9);
            assertMove(baylor, Move.INVINCIBLE);

            assertItIsEnded(baylor, ends);
        }

        private void assertItIsEnded(Attackable baylor, int times) {
            play.pass(HALF_A_MINUTE.minus(A_MOMENT));
            verify(casting, never()).end(any(), any());
            play.pass(A_MOMENT);

            verify(casting, times(times)).end(baylor, INVINCIBLE);
        }

        @Test
        void punch_shouldMeetOneOfTheParty() {
            final Attackable baylor = beginTheFight();
            pick = 1;

            act(baylor, 1_000, 0);

            verify(casting).cast(baylor, member, STRONG_PUNCH);
        }

        @Test
        void punch_shouldMeetNobody_whoIsNotInside() {
            final Attackable baylor = beginTheFight();
            stage.put(leader, 0);

            act(baylor, 1_000, 0);
            verify(casting).cast(baylor, member, STRONG_PUNCH);
            stage.put(member, 0);
            act(baylor, 1_000, 0);

            verify(casting).cast(any(), any(), any());
        }

        @Test
        void baylor_shouldDoNothing_onceHeIsDead() {
            final Attackable baylor = beginTheFight();
            stage.dieUntold(baylor);

            act(baylor, 0, 0);

            assertMove(baylor, Move.NONE);
        }
    }

    @Nested
    class Claws {
        private Attackable baylor;

        @BeforeEach
        void comeToInvincibleBaylor() {
            baylor = beginTheFight();
            when(baylor.isInvul()).thenReturn(true);
        }

        private void useAClaw(Player player) {
            play.cast(player, baylor, skill(WATER_DRAGON_CLAW));
        }

        private void assertHeStaysInvincible() {
            verify(casting, never()).end(any(), any());
        }

        @Test
        void claws_shouldEndTheInvincibility_onlyWhenTheWholePartyUsesThem() {
            useAClaw(leader);
            assertHeStaysInvincible();

            useAClaw(member);

            verify(casting).end(baylor, INVINCIBLE);
            replication.verify(() -> Replication.emit(baylor, SkillAnimationPlayed.of(baylor, 5_480, 1, 4_000)));
        }

        @ParameterizedTest(name = "a game master: {0}")
        @ValueSource(booleans = {true, false})
        void claw_shouldNotCount_withoutAParty(boolean isGameMaster) {
            final Player loner = stage.player("Loner");
            when(loner.isGM()).thenReturn(isGameMaster);

            useAClaw(loner);

            assertHeStaysInvincible();
        }

        @Test
        void otherSkill_shouldNotCount() {
            useAClaw(leader);

            play.cast(member, baylor, skill(2_369));

            assertHeStaysInvincible();
        }

        @Test
        void claw_shouldNotCount_whenItIsMeantForAnotherOne() {
            useAClaw(leader);

            play.castBeside(member, baylor, guide, skill(WATER_DRAGON_CLAW));

            assertHeStaysInvincible();
        }

        @Test
        void claw_shouldNotCount_whileHeCanBeHurt() {
            when(baylor.isInvul()).thenReturn(false);
            useAClaw(leader);
            when(baylor.isInvul()).thenReturn(true);

            useAClaw(member);

            assertHeStaysInvincible();
        }
    }

    @Nested
    class TheEnd {
        @ParameterizedTest(name = "a coin of {0}: the chest {1}")
        @CsvSource({"true, 29116", "false, 29117"})
        void kill_shouldEndTheRun_andBringThoseWhoLeadOut(boolean drawn, int chest) {
            final Attackable baylor = beginTheFight();
            final Location placeOfHisDeath = new Location(153_700, 142_000, -12_738, 500, run.getId());
            when(baylor.getLocation()).thenReturn(placeOfHisDeath);
            coin = drawn;

            stage.kill(leader, baylor);

            replication.verify(() -> Replication.emit(baylor, SoundPlayedAt.musicFrom(baylor, "BS01_D")));
            verify(run).setDuration((int) Duration.ofMinutes(5).toMillis());
            verify(caverns).handOutShards(any(), eq(new Kill(leader, baylor, false)));
            play.pass(A_SECOND.minus(A_MOMENT));
            assertThat(stage.npcs(PARME, chest, GUIDE_BEHIND_BAYLOR)).isEmpty();
            play.pass(A_MOMENT);

            verify(stage.spawns()).spawn(PARME, new Location(153_572, 142_075, -9_728, 10_800), run.getId());
            verify(stage.spawns()).spawn(chest, placeOfHisDeath, run.getId());
            verify(stage.spawns()).spawn(GUIDE_BEHIND_BAYLOR, PLACE_OF_BAYLOR, run.getId());
        }
    }

    @Nested
    class WaysOut {
        @ParameterizedTest
        @ValueSource(ints = {GUIDE_BEHIND_A_BOSS, GUIDE_BEHIND_BAYLOR})
        void guide_shouldLeadOut(int npcId) {
            play.click(member, stage.bring(npcId, run.getId()), "TeleportOut");

            verify(movements).teleport(member, new Location(149_413, 173_078, -5_014), 0);
        }

        @Test
        void guideBehindBaylor_shouldLeadToParme() {
            play.click(member, stage.bring(GUIDE_BEHIND_BAYLOR, run.getId()), "TeleportParme");

            verify(movements).teleport(member, new Location(153_689, 142_226, -9_750));
        }

        @ParameterizedTest(name = "on the quest: {0}")
        @CsvSource({"true, 32279-01.htm", "false, 32279.htm"})
        void guideBehindBaylor_shouldOfferTheWayToParme_onlyOnHerQuest(boolean isOnTheQuest, String page) {
            final QuestProgress progress = mock(QuestProgress.class);
            when(progress.isStarted()).thenReturn(isOnTheQuest);
            when(quests.of(member, Q00131_BirdInACage.class)).thenReturn(progress);

            play.firstTalk(member, stage.bring(GUIDE_BEHIND_BAYLOR, run.getId()));

            assertThat(play.pagesOf(member)).containsExactly(page);
        }

        @ParameterizedTest(name = "{0}: {1}")
        @CsvSource({
            "html/default/32280.htm, BaylorsLair",
            "html/default/32280.htm, BaylorsLair TeleportOut",
            "scripts/instances/CrystalCaverns/32279.htm, BaylorsLair TeleportOut",
            "scripts/instances/CrystalCaverns/32279-01.htm, BaylorsLair TeleportParme"
        })
        void page_shouldNameTheScript(String page, String link) throws IOException {
            assertThat(Files.readString(Path.of("data", page))).contains("\"bypass -h Script " + link + "\"");
        }
    }
}
