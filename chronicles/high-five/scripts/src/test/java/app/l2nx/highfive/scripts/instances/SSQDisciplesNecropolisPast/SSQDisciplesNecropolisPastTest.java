/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.instances.SSQDisciplesNecropolisPast;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.SystemGameClock;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.Movies;
import app.l2nx.highfive.message.view.Movie;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Scene;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.warden.DungeonStage;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.logging.RecordedLogs;
import ch.qos.logback.classic.spi.ILoggingEvent;
import java.io.File;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathFactory;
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
import org.mockito.InOrder;
import org.mockito.MockedStatic;
import org.w3c.dom.Document;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SSQDisciplesNecropolisPastTest {
    private static final int PROMISE_OF_MAMMON = 32585;
    private static final int SHUNAIMAN = 32586;
    private static final int LEON = 32587;
    private static final int GATEKEEPER = 32657;
    private static final int SEAL_DEVICE = 27384;
    private static final int LILITH = 32715;
    private static final int ANAKIM = 32718;
    private static final List<Integer> SIDE_OF_LILITH = List.of(LILITH, 32716, 32717);
    private static final List<Integer> SIDE_OF_ANAKIM = List.of(ANAKIM, 32719, 32720, 32721);
    private static final int LILIM_BUTCHER = 27371;

    private static final int SEAL_OF_BINDING = 13846;
    private static final int SACRED_SWORD = 15310;
    private static final int GATE_TO_THE_BATTLE = 17240111;
    private static final SkillHolder SEAL_ISOLATION = new SkillHolder(5980, 3);

    private static final int NECROPOLIS = 112;
    private static final int OPEN_WORLD = 0;
    private static final Location ENTRANCE = new Location(-89554, 216078, -7488);
    private static final Location OUTSIDE = new Location(171895, -17501, -4903);
    private static final String QUEST = "Q00196_SevenSignsSealOfTheEmperor";
    private static final String NOTHING_HERE = "noquest.htm";

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final Bag bag = new Bag();
    private final Movements movements = mock(Movements.class);
    private final Speech speech = mock(Speech.class);
    private final Casting casting = mock(Casting.class);
    private final Death death = mock(Death.class);
    private final Scenes scenes = mock(Scenes.class);
    private final Scene film = mock(Scene.class);
    private final Map<Integer, Door> doorsById = new HashMap<>();

    private int roll = 99;
    private int drawn;

    private FixedClockBinding clock;
    private MockedStatic<Doors> doors;
    private DungeonStage stage;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        final RandomGenerator dice = mock(RandomGenerator.class);
        when(dice.nextInt(anyInt())).thenAnswer(call -> call.<Integer>getArgument(0) == 100 ? roll : drawn);
        clock = FixedClockBinding.bind(
                new SystemGameClock(Clock.fixed(WorldLoopExtension.WALL_START, ZoneOffset.UTC)), () -> dice);
        doors = mockStatic(Doors.class);
        stage = new DungeonStage();
        play = stage.play(new SSQDisciplesNecropolisPast(
                new Reflections(), new Quests(), bag, ScriptPlay.timers(), movements, speech, casting, death, scenes));
        player = stage.player("Leona");
        when(scenes.forPlayer(player)).thenReturn(film);
        WorldLoopExtension.runInPass(() -> ScriptManager.getInstance().addNewQuest(new Quest(196, QUEST)));
    }

    @AfterEach
    void close() {
        stage.close();
        doors.close();
        clock.close();
    }

    @Nested
    class Ways {
        @ParameterizedTest(name = "step {0}: {1}")
        @CsvSource({"0, false", "1, false", "2, false", "3, true", "4, true", "5, false", "6, false"})
        void promise_shouldLetIn_whoLooksForTheEmperor(int step, boolean expected) {
            beAtStep(step);

            play.talk(player, PROMISE_OF_MAMMON);

            if (expected) {
                assertThat(stage.templatesOfTheRuns()).containsExactly(NECROPOLIS);
                verify(player).teleToLocation(ENTRANCE, stage.dungeon().getId(), 0);
                assertThat(play.pagesOf(player)).isEmpty();
            } else {
                assertThat(stage.templatesOfTheRuns()).isEmpty();
                assertThat(play.pagesOf(player)).containsExactly(NOTHING_HERE);
            }
        }

        @ParameterizedTest
        @ValueSource(ints = {SHUNAIMAN, LEON, GATEKEEPER})
        void firstClick_shouldOpenThePageOfTheNpc(int npcId) {
            enter();

            play.firstTalk(player, inside(npcId));

            assertThat(play.pagesOf(player)).containsExactly(npcId + ".htm");
        }

        @ParameterizedTest
        @ValueSource(ints = {3, 4, 5, 6})
        void leon_shouldTakeTheSwordsAndLetOutForGood(int step) {
            enter();
            beAtStep(step);
            bag.with(SACRED_SWORD, 2).with(SEAL_OF_BINDING, 4);

            play.talk(player, inside(LEON));

            assertThat(bag.content()).containsExactly(Map.entry(SEAL_OF_BINDING, 4L));
            verify(player).teleToLocation(OUTSIDE, OPEN_WORLD, 0);
            assertThat(play.pagesOf(player)).containsExactly("32587-01.html");

            beAtStep(4);
            play.talk(player, PROMISE_OF_MAMMON);
            assertThat(stage.templatesOfTheRuns()).containsExactly(NECROPOLIS, NECROPOLIS);
        }

        @ParameterizedTest
        @ValueSource(ints = {1, 2})
        void leon_shouldLetNobodyOut_beforeThePromiseIsFound(int step) {
            enter();
            beAtStep(step);
            bag.with(SACRED_SWORD, 1);

            play.talk(player, inside(LEON));

            assertThat(bag.content()).containsKey(SACRED_SWORD);
            verify(player, never()).teleToLocation(any(ILocational.class), eq(OPEN_WORLD), anyInt());
            assertThat(play.pagesOf(player)).containsExactly(NOTHING_HERE);
        }

        @ParameterizedTest
        @ValueSource(ints = {3, 4, 5, 6})
        void gatekeeper_shouldOpenTheGate_withTheFirstFilm(int step) {
            final Npc gatekeeper = enterBeforeTheBattle();
            beAtStep(step);

            play.talk(player, gatekeeper);

            assertOpened(GATE_TO_THE_BATTLE);
            verify(film).movie(Movie.SSQ_SEALING_EMPEROR_1ST);
            assertThat(play.pagesOf(player)).containsExactly(NOTHING_HERE);
        }

        @ParameterizedTest
        @ValueSource(ints = {1, 2})
        void gatekeeper_shouldKeepTheGateShut_beforeThePromiseIsFound(int step) {
            final Npc gatekeeper = enterBeforeTheBattle();
            beAtStep(step);

            play.talk(player, gatekeeper);
            play.pass(Duration.ofSeconds(2));

            doors.verifyNoInteractions();
            verifyNoInteractions(film, casting, speech);
            assertThat(play.pagesOf(player)).containsExactly(NOTHING_HERE);
        }
    }

    @Nested
    class Lilim {
        @ParameterizedTest(name = "{0}")
        @CsvSource({
            "27371, THIS_PLACE_ONCE_BELONGED_TO_LORD_SHILEN,",
            "27372, WHO_DARES_ENTER_THIS_PLACE, LORD_SHILEN_SOME_DAY_YOU_WILL_ACCOMPLISH_THIS_MISSION",
            "27373, THOSE_WHO_ARE_AFRAID_SHOULD_GET_AWAY_AND_THOSE_WHO_ARE_BRAVE_SHOULD_FIGHT, WHY_ARE_YOU_GETTING_IN_OUR_WAY",
            "27374, ,",
            "27375, ,",
            "27376, THOSE_WHO_ARE_AFRAID_SHOULD_GET_AWAY_AND_THOSE_WHO_ARE_BRAVE_SHOULD_FIGHT, WHY_ARE_YOU_GETTING_IN_OUR_WAY",
            "27377, LEAVE_NOW, FOR_SHILEN",
            "27378, WHO_DARES_ENTER_THIS_PLACE, LORD_SHILEN_SOME_DAY_YOU_WILL_ACCOMPLISH_THIS_MISSION",
            "27379, THIS_PLACE_ONCE_BELONGED_TO_LORD_SHILEN, WHY_ARE_YOU_GETTING_IN_OUR_WAY"
        })
        void kind_shouldSpeakOnceOnSight_andWhenItDies(int npcId, NpcStringId onSight, NpcStringId dying) {
            enter();
            final Attackable lilim = inside(npcId);

            play.approach(player, lilim, false);
            play.approach(player, lilim, true);
            if (onSight != null) {
                verify(speech).say(lilim, onSight);
            }
            verifyNoMoreInteractions(speech);

            stage.kill(player, lilim);
            if (dying != null) {
                verify(speech).say(lilim, dying);
            }
            verifyNoMoreInteractions(speech);
        }

        @Test
        void sight_shouldMakeEachOneSpeak() {
            enter();
            final Attackable other = inside(LILIM_BUTCHER);
            play.approach(player, inside(LILIM_BUTCHER), false);

            play.approach(player, other, false);

            verify(speech).say(other, NpcStringId.THIS_PLACE_ONCE_BELONGED_TO_LORD_SHILEN);
        }

        @Test
        void kills_shouldOpenTheDoorsOfTheRooms_countedTogether() {
            enter();
            final Map<Integer, Integer> expected =
                    Map.of(4, 17240102, 10, 17240104, 18, 17240106, 28, 17240108, 40, 17240110);

            for (int kills = 1; kills <= 41; kills++) {
                stage.kill(player, inside(LILIM_BUTCHER + (kills % 9)));

                if (expected.containsKey(kills)) {
                    assertOpened(expected.get(kills));
                }
                doors.verifyNoMoreInteractions();
            }
        }

        @Test
        void kill_shouldNotCount_outsideTheNecropolis() {
            enter();
            for (int kills = 1; kills <= 3; kills++) {
                stage.kill(player, inside(LILIM_BUTCHER));
            }

            play.kill(player, LILIM_BUTCHER);

            doors.verifyNoInteractions();
        }
    }

    @Nested
    class Battle {
        @Test
        void battle_shouldBeginASecondAfterTheTalk_andGoOnEverySecond() {
            play.talk(player, enterBeforeTheBattle());

            play.pass(Duration.ofMillis(999));
            verifyNoInteractions(casting);
            play.pass(Duration.ofMillis(1));
            verify(casting, times(7)).cast(any(), any(), any());
            play.pass(Duration.ofSeconds(1));

            verify(casting, times(14)).cast(any(), any(), any());
        }

        @ParameterizedTest(name = "{0} casts {1}")
        @CsvSource({
            "32715, 6187",
            "32716, 6188",
            "32717, 6190",
            "32718, 6191",
            "32719, 6192",
            "32720, 6194",
            "32721, 6195"
        })
        void fighter_shouldCastItsSkill_atEachOfTheOtherSide(int npcId, int skillId) {
            play.talk(player, enterBeforeTheBattle());
            final List<Integer> others = SIDE_OF_LILITH.contains(npcId) ? SIDE_OF_ANAKIM : SIDE_OF_LILITH;

            for (int target : List.of(0, 1, 2)) {
                drawn = target;
                play.pass(Duration.ofSeconds(1));

                verify(casting).cast(stage.last(npcId), stage.last(others.get(target)), new SkillHolder(skillId, 1));
            }
        }

        @Test
        void fighter_shouldFinishItsCast_beforeTheNext() {
            play.talk(player, enterBeforeTheBattle());
            final Npc anakim = stage.last(ANAKIM);
            when(anakim.isCastingNow()).thenReturn(true);

            play.pass(Duration.ofSeconds(1));

            verify(casting, never()).cast(eq(anakim), any(), any());
            verify(casting, times(6)).cast(any(), any(), any());
            verify(speech).shout(anakim, NpcStringId.FOR_THE_ETERNITY_OF_EINHASAD);
        }

        @Test
        void anakimAndLilith_shouldBeginWithTheirFirstLines_once() {
            play.talk(player, enterBeforeTheBattle());

            play.pass(Duration.ofSeconds(1));
            play.pass(Duration.ofSeconds(1));

            final InOrder spoken = inOrder(speech);
            spoken.verify(speech).shout(stage.last(ANAKIM), NpcStringId.FOR_THE_ETERNITY_OF_EINHASAD);
            spoken.verify(speech)
                    .whisper(
                            stage.last(ANAKIM),
                            player,
                            NpcStringId.MY_POWER_S_WEAKENING_HURRY_AND_TURN_ON_THE_SEALING_DEVICE);
            spoken.verify(speech)
                    .shout(
                            stage.last(LILITH),
                            NpcStringId.YOU_SUCH_A_FOOL_THE_VICTORY_OVER_THIS_WAR_BELONGS_TO_SHILIEN);
            verifyNoMoreInteractions(speech);
        }

        @ParameterizedTest(name = "line {0}")
        @CsvSource({
            "0, HOW_DARE_YOU_TRY_TO_CONTEND_AGAINST_ME_IN_STRENGTH_RIDICULOUS, DEAR_SHILLIEN_S_OFFSPRINGS_YOU_ARE_NOT_CAPABLE_OF_CONFRONTING_US, ALL_4_SEALING_DEVICES_MUST_BE_TURNED_ON",
            "1, ANAKIM_IN_THE_NAME_OF_GREAT_SHILIEN_I_WILL_CUT_YOUR_THROAT, I_LL_SHOW_YOU_THE_REAL_POWER_OF_EINHASAD, LILITH_S_ATTACK_IS_GETTING_STRONGER_GO_AHEAD_AND_TURN_IT_ON"
        })
        void laterLines_shouldComeOneOfThree(int line, NpcStringId lilith, NpcStringId anakim, NpcStringId whisper) {
            beInTheBattle();
            drawn = line;
            roll = 9;

            play.pass(Duration.ofSeconds(1));

            final InOrder spoken = inOrder(speech);
            spoken.verify(speech).shout(stage.last(ANAKIM), anakim);
            spoken.verify(speech).whisper(stage.last(ANAKIM), player, whisper);
            spoken.verify(speech).shout(stage.last(LILITH), lilith);
            verifyNoMoreInteractions(speech);
        }

        @Test
        void lastOfTheLaterLines_shouldNameThePlayer() {
            beInTheBattle();
            drawn = 2;
            roll = 9;

            play.pass(Duration.ofSeconds(1));

            verify(speech)
                    .shout(stage.last(LILITH), NpcStringId.YOU_CANNOT_BE_THE_MATCH_OF_LILITH_I_LL_TEACH_YOU_A_LESSON);
            verify(speech)
                    .shout(
                            stage.last(ANAKIM),
                            NpcStringId.DEAR_MILITARY_FORCE_OF_LIGHT_GO_DESTROY_THE_OFFSPRINGS_OF_SHILLIEN);
            verify(speech).whisper(stage.last(ANAKIM), player, NpcStringId.DEAR_S1_GIVE_ME_MORE_STRENGTH, "Leona");
        }

        @Test
        void laterLines_shouldNotCome_aboveTenPercent() {
            beInTheBattle();
            roll = 10;

            play.pass(Duration.ofSeconds(1));

            verifyNoInteractions(speech);
        }

        @ParameterizedTest(name = "{0} away: {1}")
        @CsvSource({"2000, 1", "2001, 0"})
        void anakim_shouldWhisper_onlyToAPlayerNear(int distance, int whispers) {
            play.talk(player, enterBeforeTheBattle());
            when(player.getX()).thenReturn(distance);

            play.pass(Duration.ofSeconds(1));

            verify(speech).shout(stage.last(ANAKIM), NpcStringId.FOR_THE_ETERNITY_OF_EINHASAD);
            verify(speech, times(whispers)).whisper(any(), any(), any());
        }

        @Test
        void secondTalk_shouldShowTheFilmAgain_butBeginNoSecondBattle() {
            final Npc gatekeeper = enterBeforeTheBattle();
            play.talk(player, gatekeeper);

            play.talk(player, gatekeeper);
            play.pass(Duration.ofSeconds(1));

            verify(film, times(2)).movie(Movie.SSQ_SEALING_EMPEROR_1ST);
            verify(casting, times(7)).cast(any(), any(), any());
        }

        @Test
        void battle_shouldEnd_whenLeonLetsThePlayerOut() {
            beInTheBattle();

            play.talk(player, inside(LEON));
            play.pass(Duration.ofSeconds(5));

            verifyNoInteractions(casting);
        }

        @Test
        void battle_shouldEndWithThePlayer_andGoOnWithoutTheFirstLinesAfterATalk() {
            final Npc gatekeeper = beInTheBattle();
            WorldLoopExtension.runInPass(() -> Lives.end(player));
            play.pass(Duration.ofSeconds(5));
            verifyNoInteractions(casting);

            WorldLoopExtension.runInPass(() -> Lives.begin(player));
            play.talk(player, gatekeeper);
            play.pass(Duration.ofSeconds(1));

            verify(casting, times(7)).cast(any(), any(), any());
            verifyNoInteractions(speech);
        }

        @Test
        void battle_shouldEndWithTheNecropolis() {
            beInTheBattle();

            stage.close(stage.dungeon());
            play.pass(Duration.ofSeconds(5));

            verifyNoInteractions(casting);
        }

        @Test
        void round_shouldDoNothing_whileTheNecropolisCloses() {
            beInTheBattle();
            when(stage.dungeon().getNpc(anyInt())).thenReturn(null);

            try (RecordedLogs failures = RecordedLogs.of("app.l2nx.highfive.script.ScriptGuard")) {
                play.pass(Duration.ofSeconds(1));

                assertThat(failures.events())
                        .extracting(ILoggingEvent::getFormattedMessage)
                        .noneMatch(line -> line.contains("SSQDisciplesNecropolisPast"));
            }
            verifyNoInteractions(casting, speech);
        }

        @ParameterizedTest(name = "{0} turned on")
        @ValueSource(ints = {1, 2, 3})
        void battle_shouldGoOn_untilAllDevicesAreTurnedOn(int devices) {
            beInTheBattle();

            turnOnOneByOne(devices);
            clearInvocations(casting, speech);
            roll = 9;
            play.pass(Duration.ofSeconds(1));

            verify(casting, times(7)).cast(any(), any(), any());
            verify(speech, times(2)).shout(any(), any());
        }

        @Test
        void battle_shouldEnd_withTheFilmAfterTheFourthDevice() {
            beInTheBattle();

            turnOnOneByOne(4);
            verify(film).movie(Movie.SSQ_SEALING_EMPEROR_2ND);
            clearInvocations(casting, speech);
            roll = 9;
            play.pass(Duration.ofMinutes(1));

            verifyNoInteractions(casting, speech);
        }

        @Test
        void talkAfterTheBattle_shouldOpenTheGateWithTheFilm_butBeginNoBattle() {
            final Npc gatekeeper = beInTheBattle();
            turnOnOneByOne(4);
            clearInvocations(casting, speech, film);
            doors.clearInvocations();

            play.talk(player, gatekeeper);
            play.pass(Duration.ofMinutes(1));

            assertOpened(GATE_TO_THE_BATTLE);
            verify(film).movie(Movie.SSQ_SEALING_EMPEROR_1ST);
            verifyNoInteractions(casting, speech);
        }

        @Test
        void battle_shouldNotBeginAgain_forWhoComesBackBeforeTheLastFilm() {
            final Npc gatekeeper = beInTheBattle();
            turnOnTheLastDevice();
            leaveTheGame();
            final Player returned = comeBackIntoTheGame();

            play.talk(returned, gatekeeper);
            // Outside there is no film, which would end a battle.
            stage.put(returned, OPEN_WORLD);
            play.pass(Duration.ofSeconds(5));
            verify(film, never()).movie(Movie.SSQ_SEALING_EMPEROR_2ND);
            verifyNoInteractions(casting, speech);

            stage.put(returned, stage.dungeon().getId());
            play.pass(Duration.ofSeconds(1));

            verify(film).movie(Movie.SSQ_SEALING_EMPEROR_2ND);
            verifyNoInteractions(casting, speech);
        }

        private void turnOnOneByOne(int devices) {
            for (int device = 1; device <= devices; device++) {
                play.attack(player, deviceWith(1), false);
                play.pass(Duration.ofSeconds(1));
            }
        }

        /** The first lines are said. */
        private Npc beInTheBattle() {
            final Npc gatekeeper = enterBeforeTheBattle();
            play.talk(player, gatekeeper);
            play.pass(Duration.ofSeconds(1));
            clearInvocations(casting, speech);
            return gatekeeper;
        }
    }

    @Nested
    class SealingDevices {
        @Test
        void device_shouldNotDie() {
            enter();
            final Npc device = inside(SEAL_DEVICE);

            play.spawn(device);

            verify(death).survive(device);
        }

        @Test
        void blow_shouldTurnTheDeviceOn_onceItIsBelowTenPercent() {
            enter();
            final Attackable device = deviceWith(100);

            play.attack(player, device, false);
            assertThat(bag.content()).isEmpty();
            when(device.getCurrentHp()).thenReturn(99.9);
            play.attack(player, device, false);
            play.attack(player, device, true);

            assertThat(bag.content()).containsExactly(Map.entry(SEAL_OF_BINDING, 1L));
            verify(player).tell(MessageKey.THE_SEALING_DEVICE_GLITTERS_AND_MOVES_ACTIVATION_COMPLETE_NORMALLY);
        }

        @ParameterizedTest(name = "a roll of {0}: {1}")
        @CsvSource({"49, 1", "50, 0"})
        void blow_shouldMakeTheDeviceCast_halfOfTheTime(int rolled, int casts) {
            enter();
            final Attackable device = deviceWith(1_000);
            roll = rolled;

            play.attack(player, device, false);

            verify(casting, times(casts)).cast(device, SEAL_ISOLATION);
        }

        @Test
        void lastSeal_shouldShowTheFilm_andLeadBackToTheEntrance() {
            enter();
            bag.with(SEAL_OF_BINDING, 3);

            play.attack(player, deviceWith(1), false);
            play.pass(Duration.ofMillis(999));
            verifyNoInteractions(film);
            play.pass(Duration.ofMillis(1));
            verify(film).movie(Movie.SSQ_SEALING_EMPEROR_2ND);

            play.pass(Duration.ofMillis(26_999));
            verifyNoInteractions(movements);
            play.pass(Duration.ofMillis(1));
            verify(movements).teleport(player, ENTRANCE);
        }

        @Test
        void thirdSeal_shouldShowNoFilm() {
            enter();
            bag.with(SEAL_OF_BINDING, 2);

            play.attack(player, deviceWith(1), false);
            play.pass(Duration.ofMinutes(1));

            verifyNoInteractions(film, movements);
        }

        @Test
        void sealDuringTheFilm_shouldNotLeadBackASecondTime() {
            enter();
            bag.with(SEAL_OF_BINDING, 3);
            play.attack(player, deviceWith(1), false);
            play.pass(Duration.ofSeconds(1));
            play.pass(Duration.ofSeconds(10));

            play.attack(player, deviceWith(1), false);
            play.pass(Duration.ofSeconds(1));
            play.pass(Duration.ofMinutes(1));

            verify(film).movie(Movie.SSQ_SEALING_EMPEROR_2ND);
            verify(movements).teleport(player, ENTRANCE);
        }

        @Test
        void film_shouldComeOnce_whenAllDevicesAreTurnedOnWithinASecond() {
            enter();

            for (int device = 1; device <= 4; device++) {
                play.attack(player, deviceWith(1), false);
            }
            play.pass(Duration.ofSeconds(1));
            play.pass(Duration.ofMinutes(1));

            verify(film).movie(Movie.SSQ_SEALING_EMPEROR_2ND);
            verify(movements).teleport(player, ENTRANCE);
        }

        @Test
        void film_shouldWaitForWhoHasLeftTheGame_andThenLeadThemBack() {
            enter();
            turnOnTheLastDevice();
            leaveTheGame();
            play.pass(Duration.ofSeconds(5));
            verifyNoInteractions(film);

            final Player returned = comeBackIntoTheGame();
            play.pass(Duration.ofSeconds(1));
            verify(film).movie(Movie.SSQ_SEALING_EMPEROR_2ND);
            play.pass(Duration.ofMillis(26_999));
            verifyNoInteractions(movements);
            play.pass(Duration.ofMillis(1));

            verify(film).movie(Movie.SSQ_SEALING_EMPEROR_2ND);
            verify(movements).teleport(returned, ENTRANCE);
        }

        @Test
        void film_shouldNotBeSpentOnTheBodyOfALostConnection_butWaitForThePlayer() {
            enter();
            turnOnTheLastDevice();
            when(player.isInOfflineMode()).thenReturn(true);
            play.pass(Duration.ofSeconds(5));
            verifyNoInteractions(film);

            leaveTheGame();
            final Player returned = comeBackIntoTheGame();
            play.pass(Duration.ofSeconds(1));
            play.pass(Duration.ofMillis(26_999));
            verifyNoInteractions(movements);
            play.pass(Duration.ofMillis(1));

            verify(film).movie(Movie.SSQ_SEALING_EMPEROR_2ND);
            verify(movements).teleport(returned, ENTRANCE);
        }

        @Test
        void film_shouldWaitForTheEndOfATeleport() {
            enter();
            turnOnTheLastDevice();
            when(player.isTeleporting()).thenReturn(true);
            play.pass(Duration.ofSeconds(5));
            verifyNoInteractions(film);

            when(player.isTeleporting()).thenReturn(false);
            play.pass(Duration.ofSeconds(1));

            verify(film).movie(Movie.SSQ_SEALING_EMPEROR_2ND);
        }

        @Test
        void film_shouldNotLeadBack_whomLeonHasLetOut() {
            enter();
            bag.with(SEAL_OF_BINDING, 3);
            play.attack(player, deviceWith(1), false);
            play.pass(Duration.ofSeconds(1));

            play.talk(player, inside(LEON));
            play.pass(Duration.ofMinutes(1));

            verifyNoInteractions(movements);
        }

        @Test
        void film_shouldNotLeadBack_whoHasLeftTheNecropolis() {
            enter();
            bag.with(SEAL_OF_BINDING, 3);
            play.attack(player, deviceWith(1), false);
            play.pass(Duration.ofSeconds(1));
            verify(film).movie(Movie.SSQ_SEALING_EMPEROR_2ND);

            stage.put(player, OPEN_WORLD);
            play.pass(Duration.ofMinutes(1));
            stage.put(player, stage.dungeon().getId());
            play.pass(Duration.ofMinutes(1));

            verifyNoInteractions(movements);
        }

        @Test
        void film_shouldWaitForTheEndOfAnother_andThenLeadBack() {
            final Npc gatekeeper = enterBeforeTheBattle();
            doAnswer(call -> {
                        Movies.play(player, call.getArgument(0));
                        return null;
                    })
                    .when(film)
                    .movie(any());
            turnOnTheLastDevice();

            play.talk(player, gatekeeper);
            play.pass(Duration.ofSeconds(5));
            verify(film).movie(Movie.SSQ_SEALING_EMPEROR_1ST);
            verifyNoMoreInteractions(film);

            WorldLoopExtension.runInPass(() -> Movies.end(player, Movie.SSQ_SEALING_EMPEROR_1ST.getClientId()));
            play.pass(Duration.ofSeconds(1));
            verify(film).movie(Movie.SSQ_SEALING_EMPEROR_2ND);
            play.pass(Duration.ofMillis(26_999));
            verifyNoInteractions(movements);
            play.pass(Duration.ofMillis(1));

            verify(movements).teleport(player, ENTRANCE);
        }

        @Test
        void wayBack_shouldKeepItsTime_forWhoComesBackIntoTheGameBeforeIt() {
            enter();
            turnOnTheLastDevice();
            play.pass(Duration.ofSeconds(1));
            play.pass(Duration.ofSeconds(10));
            leaveTheGame();

            final Player returned = comeBackIntoTheGame();
            play.pass(Duration.ofMillis(16_999));
            verifyNoInteractions(movements);
            play.pass(Duration.ofMillis(1));

            verify(movements).teleport(returned, ENTRANCE);
        }

        @Test
        void wayBack_shouldWaitForWhoHasLeftTheGame_andComeOnce() {
            enter();
            turnOnTheLastDevice();
            play.pass(Duration.ofSeconds(1));
            play.pass(Duration.ofSeconds(10));
            leaveTheGame();
            play.pass(Duration.ofSeconds(50));

            final Player returned = comeBackIntoTheGame();
            play.pass(Duration.ofSeconds(1));
            verify(movements).teleport(returned, ENTRANCE);
            play.pass(Duration.ofMinutes(1));

            verifyNoMoreInteractions(movements);
            verify(film).movie(Movie.SSQ_SEALING_EMPEROR_2ND);
        }

        @Test
        void wayBack_shouldWait_whileThePlayerIsOfflineOrTeleporting() {
            enter();
            turnOnTheLastDevice();
            play.pass(Duration.ofSeconds(1));
            when(player.isInOfflineMode()).thenReturn(true);
            play.pass(Duration.ofSeconds(27));
            when(player.isInOfflineMode()).thenReturn(false);
            when(player.isTeleporting()).thenReturn(true);
            play.pass(Duration.ofSeconds(1));
            verifyNoInteractions(movements);

            when(player.isTeleporting()).thenReturn(false);
            play.pass(Duration.ofSeconds(1));

            verify(movements).teleport(player, ENTRANCE);
        }
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "32715, -83175, 217021, -7504, 49151",
        "32716, -83327, 216938, -7492, 50768",
        "32717, -83003, 216909, -7492, 4827",
        "32718, -83179, 216479, -7504, 16384",
        "32719, -83321, 216507, -7492, 16166",
        "32720, -83086, 216519, -7495, 15910",
        "32721, -83031, 216604, -7492, 17071"
    })
    void template_shouldPlaceTheFighterFromTheBeginning(int npcId, int x, int y, int z, int heading) throws Exception {
        final Document template = DocumentBuilderFactory.newInstance()
                .newDocumentBuilder()
                .parse(new File("data/instances/SSQDisciplesNecropolisPast.xml"));

        final String found = XPathFactory.newInstance()
                .newXPath()
                .evaluate(
                        "count(//npc[@id=%d]) = 1 and //group[@name='general']/npc[@id=%d and @x=%d and @y=%d and @z=%d and @heading=%d]"
                                .formatted(npcId, npcId, x, y, z, heading),
                        template);

        assertThat(found).isEqualTo("true");
    }

    private void beAtStep(int step) {
        if (step > 0) {
            play.startQuest(player, QUEST, step);
        }
    }

    private void enter() {
        beAtStep(3);
        play.talk(player, PROMISE_OF_MAMMON);
        when(stage.dungeon().getDoor(anyInt()))
                .thenAnswer(call -> doorsById.computeIfAbsent(call.getArgument(0), _ -> mock(Door.class)));
    }

    private Npc enterBeforeTheBattle() {
        enter();
        SIDE_OF_LILITH.forEach(this::inside);
        SIDE_OF_ANAKIM.forEach(this::inside);
        return inside(GATEKEEPER);
    }

    private Attackable inside(int npcId) {
        return stage.bring(npcId, stage.dungeon().getId());
    }

    private Attackable deviceWith(double hp) {
        final Attackable device = inside(SEAL_DEVICE);
        when(device.getMaxHp()).thenReturn(1_000);
        when(device.getCurrentHp()).thenReturn(hp);
        return device;
    }

    private void turnOnTheLastDevice() {
        bag.with(SEAL_OF_BINDING, 3);
        play.attack(player, deviceWith(1), false);
    }

    private void leaveTheGame() {
        stage.logOut(player);
        WorldLoopExtension.runInPass(() -> Lives.end(player));
    }

    private Player comeBackIntoTheGame() {
        final Player returned = stage.player("Leona");
        assertThat(returned.getObjectId()).isEqualTo(player.getObjectId());
        when(scenes.forPlayer(returned)).thenReturn(film);
        play.startQuest(returned, QUEST, 4);
        stage.put(returned, stage.dungeon().getId());
        return returned;
    }

    private void assertOpened(int doorId) {
        doors.verify(() -> Doors.open(doorsById.get(doorId)));
    }
}
