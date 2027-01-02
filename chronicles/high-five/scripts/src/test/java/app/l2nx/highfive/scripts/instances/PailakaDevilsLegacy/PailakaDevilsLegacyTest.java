/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.instances.PailakaDevilsLegacy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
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
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.SystemGameClock;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.zone.type.ScriptZone;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.ListenersContainer;
import app.l2nx.highfive.mechanics.events.holders.IBaseEvent;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureZoneEnter;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureZoneExit;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q00129_PailakaDevilsLegacy.Q00129_PailakaDevilsLegacy;
import app.l2nx.highfive.scripts.quests.warden.DungeonStage;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;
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

/** {@code PailakaDevilsLegacyTemplateTest} knows who stands in the groups of the template. */
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PailakaDevilsLegacyTest {
    private static final int TEMPLATE = 44;
    private static final int SURVIVOR = 32_498;
    private static final int LEMATAN = 18_633;
    private static final int FOLLOWER = 18_634;
    private static final int KEG = 18_622;
    private static final int CHEST = 32_495;
    private static final int WATER = 20_109;
    private static final int ISLE = 200_000;
    private static final Location ENTRANCE = new Location(76_427, -219_045, -3_780);
    private static final Location SHORE = new Location(86_116, -209_117, -3_774);
    private static final Location SHIP = new Location(85_000, -208_699, -3_336);
    private static final SkillHolder WATER_CANNON = new SkillHolder(5_708, 1);
    private static final SkillHolder WHIRLPOOL = new SkillHolder(5_709, 1);
    private static final SkillHolder TRIPLE_SWORD = new SkillHolder(5_710, 1);
    private static final SkillHolder RAGE = new SkillHolder(5_711, 1);
    private static final SkillHolder ENERGY = new SkillHolder(5_712, 1);
    private static final SkillHolder BOOM = new SkillHolder(5_714, 1);
    private static final SkillHolder CALL = new SkillHolder(5_756, 1);
    private static final Duration A_MOMENT = Duration.ofMillis(1);
    private static final Duration A_SECOND = Duration.ofSeconds(1);
    private static final Duration FIVE_SECONDS = Duration.ofSeconds(5);
    private static final Duration A_ROUND = Duration.ofSeconds(15);

    // A loop per test: a run leaves its timers scheduled.
    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final RandomGenerator dice = mock(RandomGenerator.class);
    private final Quests quests = mock(Quests.class);
    private final QuestProgress quest = mock(QuestProgress.class);
    private final Movements movements = mock(Movements.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Casting casting = mock(Casting.class);
    private final Death death = mock(Death.class);
    private final Drops drops = mock(Drops.class);
    private final Neighbours neighbours = mock(Neighbours.class);
    private final Map<Integer, ListenersContainer> zones = new HashMap<>();
    private final List<AutoCloseable> bindings = new ArrayList<>();
    private MockedStatic<Replication> sights;
    private DungeonStage stage;
    private ScriptPlay play;
    private Spawns spawns;
    private Player player;

    @BeforeEach
    void setUp() {
        bindings.add(FixedClockBinding.bind(
                new SystemGameClock(Clock.fixed(WorldLoopExtension.WALL_START, ZoneOffset.UTC)), () -> dice));
        openTheZones();
        when(dice.nextInt(100)).thenReturn(99);
        when(quests.of(any(), eq(Q00129_PailakaDevilsLegacy.class))).thenReturn(quest);
        when(quest.isStarted()).thenReturn(true);
        stage = new DungeonStage();
        bindings.add(stage);
        spawns = stage.spawns();
        stage.group("general", LEMATAN, KEG, CHEST);
        stage.group("followers", FOLLOWER, FOLLOWER);
        play = stage.play(new PailakaDevilsLegacy(
                new Reflections(),
                quests,
                ScriptPlay.timers(),
                spawns,
                movements,
                ai,
                casting,
                death,
                drops,
                neighbours));
        player = stage.player("Leona");
        sights = mockStatic(Replication.class);
        bindings.add(sights);
    }

    private void openTheZones() {
        final ZoneManager manager = mock(ZoneManager.class);
        for (int zoneId : List.of(WATER, ISLE)) {
            final ListenersContainer listeners = new ListenersContainer();
            final ScriptZone zone = mock(ScriptZone.class);
            when(zone.addListener(any())).thenAnswer(call -> listeners.addListener(call.getArgument(0)));
            when(manager.getZoneById(zoneId)).thenReturn(zone);
            zones.put(zoneId, listeners);
        }
        final MockedStatic<ZoneManager> managers = mockStatic(ZoneManager.class);
        managers.when(ZoneManager::getInstance).thenReturn(manager);
        bindings.add(managers);
    }

    @AfterEach
    void tearDown() throws Exception {
        for (AutoCloseable binding : bindings.reversed()) {
            binding.close();
        }
    }

    private void enter() {
        play.click(player, SURVIVOR, "enter");
    }

    private void tell(int zoneId, EventType type, IBaseEvent visit) {
        WorldLoopExtension.runInPass(
                () -> zones.get(zoneId).getListeners(type).forEach(listener -> listener.executeEvent(visit)));
    }

    @Nested
    class Entry {
        @ParameterizedTest(name = "at the first step: {0}")
        @CsvSource({"true, 32498-01.htm, 1", "false, 32498-02.htm, 0"})
        void player_shouldEnterAlone_whateverTheStepOfTheQuest(boolean first, String page, int advances) {
            when(quest.isAtStep(1)).thenReturn(first);
            final Player friend = stage.player("Marcus");
            stage.party(player, friend);

            enter();

            assertThat(stage.templatesOfTheRuns()).containsExactly(TEMPLATE);
            verify(player).teleToLocation(ENTRANCE, stage.dungeon().getId(), 0);
            assertThat(friend.getInstanceId()).isZero();
            assertThat(play.pagesOf(player)).containsExactly(page);
            verify(quest, times(advances)).advanceTo(2);
        }

        @Test
        void player_shouldStayOutside_withoutTheQuest() {
            when(quest.isStarted()).thenReturn(false);

            enter();

            assertThat(stage.templatesOfTheRuns()).isEmpty();
            assertThat(play.pagesOf(player)).isEmpty();
        }

        @Test
        void quest_shouldStayWhereItIs_whenTheEntryIsRefused() {
            when(quest.isAtStep(1)).thenReturn(true);
            final Location elsewhere = new Location(1, 2, 3);
            WorldLoopExtension.runInPass(
                    () -> new Reflections().of(43, Object.class, Object::new).enter(player, elsewhere));

            enter();

            assertThat(stage.templatesOfTheRuns()).containsExactly(43);
            assertThat(play.pagesOf(player)).isEmpty();
            verify(quest, never()).advanceTo(anyInt());
        }

        @Test
        void return_shouldCallNobody() {
            enter();
            stage.put(player, 0);

            enter();

            assertThat(player.getInstanceId()).isEqualTo(stage.dungeon().getId());
            assertThat(stage.templatesOfTheRuns()).hasSize(1);
            assertThat(stage.calledGroups()).containsExactly("isle");
            verify(stage.dungeon()).spawnGroupInTurn(eq("isle"), any(), any());
        }
    }

    @Nested
    class Lematan {
        private Attackable lematan;

        @BeforeEach
        void meet() {
            enter();
            lematan = stage.last(LEMATAN);
            when(lematan.getMaxHp()).thenReturn(1_001);
            when(ai.enemyOf(lematan)).thenReturn(player);
            leave(1_001);
        }

        private void leave(double hp) {
            when(lematan.getCurrentHp()).thenReturn(hp);
        }

        private void strike() {
            play.attack(player, lematan, false);
        }

        private void sendToTheShip() {
            leave(500);
            strike();
        }

        private void boardTheShip() {
            sendToTheShip();
            play.finishMove(lematan);
            play.pass(Duration.ofSeconds(2));
        }

        private void isCast(int times, SkillHolder skill) {
            verify(casting, times(times)).cast(eq(lematan), any(), eq(skill));
        }

        @ParameterizedTest(name = "drawn {0}")
        @CsvSource({"29, 1", "30, 0"})
        void onTheGround_shouldCastTheWaterCannon_aSecondAfterTheFirstBlowAndEvery5(int drawn, int each) {
            when(dice.nextInt(100)).thenReturn(drawn);
            play.pass(A_ROUND);

            strike();
            strike();
            play.pass(A_SECOND.minus(A_MOMENT));
            isCast(0, WATER_CANNON);
            play.pass(A_MOMENT);
            verify(casting, times(each)).cast(lematan, player, WATER_CANNON);
            play.pass(FIVE_SECONDS.minus(A_MOMENT));
            isCast(each, WATER_CANNON);
            play.pass(A_MOMENT);

            isCast(2 * each, WATER_CANNON);
        }

        @Test
        void onTheGround_shouldCastNothing_withoutAnEnemy() {
            when(dice.nextInt(100)).thenReturn(0);
            when(ai.enemyOf(lematan)).thenReturn(null);

            strike();
            play.pass(A_ROUND);

            verifyNoInteractions(casting);
        }

        @Test
        void onTheGround_shouldNotGo_whileHeHasHalfOfHisHealth_norWhenHeStops() {
            leave(500.5);

            strike();
            play.finishMove(lematan);
            play.pass(A_ROUND);

            verify(ai, never()).pause(any());
            verifyNoInteractions(movements);
            sights.verifyNoInteractions();
        }

        @Test
        void onHisWay_shouldBeSentAgainEvery5Seconds_andDoNothingElse() {
            when(dice.nextInt(100)).thenReturn(0);

            sendToTheShip();

            verify(ai).pause(lematan);
            verify(movements).runTo(lematan, SHORE);
            strike();
            play.pass(FIVE_SECONDS.minus(A_MOMENT));
            verify(movements).runTo(lematan, SHORE);
            play.pass(A_MOMENT);
            play.pass(FIVE_SECONDS);
            verify(movements, times(3)).runTo(lematan, SHORE);
            verifyNoInteractions(casting);
        }

        /** What was dealt to him on the ground counts for the drop and the experience: he forgets the hate alone. */
        @Test
        void onTheShip_shouldBegin2SecondsAfterHeHasStopped_withHisFollowers() {
            sendToTheShip();
            play.finishMove(lematan);

            sights.verify(() -> Replication.emit(lematan, SkillAnimationPlayed.of(lematan, 4_671, 1, 2_000)));
            play.pass(Duration.ofSeconds(2).minus(A_MOMENT));
            verify(ai, never()).resume(any());
            play.pass(A_MOMENT);

            final InOrder order = inOrder(ai, movements, spawns, casting, stage.dungeon());
            order.verify(ai).forgetHate(lematan);
            order.verify(ai).resume(lematan);
            order.verify(movements).teleport(lematan, SHIP);
            order.verify(spawns).moveSpawnPoint(lematan, SHIP);
            order.verify(casting).cast(lematan, lematan, CALL);
            order.verify(stage.dungeon()).spawnGroup("followers");
            stage.npcs(FOLLOWER).forEach(follower -> {
                verify(ai).pause(follower);
                verify(movements).immobilize(follower);
            });
            verify(ai, never()).giveUp(any());

            play.finishMove(lematan);
            strike();
            play.pass(A_ROUND);
            verify(movements).runTo(lematan, SHORE);
            assertThat(stage.calledGroups()).containsExactly("isle", "followers");
        }

        @Test
        void followers_shouldStrengthenHim_after4SecondsAndEvery15_whileTheyLive() {
            boardTheShip();
            final Attackable fallen = stage.npcs(FOLLOWER).findFirst().orElseThrow();
            final Attackable living = stage.last(FOLLOWER);

            play.pass(Duration.ofSeconds(4).minus(A_MOMENT));
            verify(casting, never()).cast(any(), any(), eq(ENERGY));
            play.pass(A_MOMENT);
            verify(casting).cast(fallen, lematan, ENERGY);
            verify(casting).cast(living, lematan, ENERGY);
            when(fallen.isDead()).thenReturn(true);
            play.pass(A_ROUND);

            verify(casting).cast(fallen, lematan, ENERGY);
            verify(casting, times(2)).cast(living, lematan, ENERGY);
        }

        @Test
        void round_shouldComeAfter10MillisecondsAndEvery15Seconds() {
            when(dice.nextInt(100)).thenReturn(9);
            boardTheShip();

            play.pass(Duration.ofMillis(9));
            isCast(0, RAGE);
            play.pass(A_MOMENT);
            verify(casting).cast(lematan, lematan, RAGE);
            play.pass(A_ROUND.minus(A_MOMENT));
            isCast(1, RAGE);
            play.pass(A_MOMENT);

            isCast(2, RAGE);
        }

        @ParameterizedTest(name = "drawn {0} and {1}: rage {2}, whirlpool {3}, triple sword {4}")
        @CsvSource({"9, 0, 1, 1, 0", "10, 0, 0, 1, 0", "49, 1, 0, 0, 1", "50, 0, 0, 0, 0"})
        void round_shouldHaveItsSkillsByChance(int drawn, int coin, int rage, int whirlpool, int tripleSword) {
            when(dice.nextInt(100)).thenReturn(drawn);
            when(dice.nextInt(2)).thenReturn(coin);

            boardTheShip();
            play.pass(Duration.ofMillis(10));

            isCast(rage, RAGE);
            verify(casting, times(whirlpool)).cast(lematan, player, WHIRLPOOL);
            verify(casting, times(tripleSword)).cast(lematan, player, TRIPLE_SWORD);
        }

        @Test
        void round_shouldHaveRageAlone_withoutAnEnemy() {
            when(dice.nextInt(100)).thenReturn(0);
            when(ai.enemyOf(lematan)).thenReturn(null);

            boardTheShip();
            play.pass(Duration.ofMillis(10));

            isCast(1, RAGE);
            isCast(0, WHIRLPOOL);
            verify(movements).teleport(lematan, SHIP);
        }

        @ParameterizedTest(name = "{0} away")
        @CsvSource({"800, 0", "800.1, 1"})
        void round_shouldBringHimBack_fromAnEnemyBeyondTheShip(double distance, int fetched) {
            when(lematan.calculateDistance3D(player)).thenReturn(distance);
            boardTheShip();
            clearInvocations(movements);

            play.pass(Duration.ofMillis(10));

            verify(movements, times(fetched)).teleport(lematan, SHIP);
        }

        @ParameterizedTest
        @ValueSource(strings = {"ON_THE_GROUND", "ON_HIS_WAY", "ON_THE_SHIP"})
        void death_shouldEndWhatHeDoes(String where) {
            when(dice.nextInt(100)).thenReturn(0);
            switch (where) {
                case "ON_HIS_WAY" -> sendToTheShip();
                case "ON_THE_SHIP" -> boardTheShip();
                default -> strike();
            }
            clearInvocations(casting, movements);

            stage.dieUntold(lematan);
            strike();
            play.pass(Duration.ofMinutes(1));

            verifyNoInteractions(casting, movements);
        }

        @Test
        void death_shouldKeepHimFromTheShip_betweenHisStopAndTheTeleport() {
            sendToTheShip();
            play.finishMove(lematan);

            stage.dieUntold(lematan);
            play.pass(FIVE_SECONDS);

            verify(ai, never()).resume(any());
            assertThat(stage.calledGroups()).containsExactly("isle");
        }

        @Test
        void kill_shouldBringTheAdventurer_andSendTheFollowersAway() {
            boardTheShip();

            stage.kill(player, lematan);

            stage.npcs(FOLLOWER).forEach(follower -> verify(spawns).despawn(follower));
            assertThat(stage.calledGroups()).containsExactly("isle", "followers", "adventurer");
        }
    }

    @Nested
    class Keg {
        private Attackable keg;

        @BeforeEach
        void meet() {
            enter();
            keg = stage.last(KEG);
        }

        private Monster near(boolean isDead) {
            final Monster monster = mock(Monster.class);
            when(monster.isDead()).thenReturn(isDead);
            doAnswer(call -> {
                        call.<Consumer<Monster>>getArgument(3).accept(monster);
                        return null;
                    })
                    .when(neighbours)
                    .forEach(eq(keg), eq(600), eq(Monster.class), any());
            return monster;
        }

        @ParameterizedTest(name = "drawn {0}: {1} HP")
        @CsvSource({"0, 500", "200, 700"})
        void keg_shouldBurnThoseAround_andDrawThemToItself(int drawn, double harm) {
            final Monster monster = near(false);
            when(dice.nextInt(201)).thenReturn(drawn);

            play.attack(player, keg, false);

            verify(ai).attack(monster, keg);
            verify(death).wound(monster, harm, keg);
            verify(casting).cast(keg, BOOM);
        }

        @Test
        void keg_shouldLeaveTheDeadAlone() {
            final Monster monster = near(true);

            play.attack(player, keg, false);

            verify(ai, never()).attack(eq(monster), any());
            verify(death, never()).wound(any(), anyDouble(), any());
        }

        @Test
        void keg_shouldExplodeOnce_withTheFirstBlowThatHurtsIt_andVanish2SecondsLater() {
            play.attack(player, keg, 0, null);
            verifyNoInteractions(casting);

            play.attack(player, keg, false);
            play.attack(player, keg, false);

            verify(casting).cast(keg, BOOM);
            play.pass(Duration.ofSeconds(2).minus(A_MOMENT));
            verify(spawns, never()).despawn(any());
            play.pass(A_MOMENT);
            verify(spawns).despawn(keg);
        }
    }

    @Nested
    class Chest {
        @ParameterizedTest(name = "row {0}: up to {2} of {1}")
        @CsvSource({
            "0, 13048, 10",
            "1, 13048, 10",
            "2, 13049, 5",
            "3, 13150, 2",
            "4, 13059, 7",
            "5, 13032, 10",
            "6, 13033, 10"
        })
        void chest_shouldDropOneRow(int row, int itemId, int most) {
            enter();
            final int run = stage.dungeon().getId();
            final Attackable poor = stage.bring(CHEST, run);
            final Attackable rich = stage.bring(CHEST, run);
            when(dice.nextInt(anyInt())).thenReturn(row, 0, row, most - 1);

            play.attack(player, poor, false);
            play.attack(player, rich, false);

            verify(drops).drop(poor, player, itemId, 1);
            verify(drops).drop(rich, player, itemId, most);
            verify(dice, times(most == 7 ? 4 : 2)).nextInt(most);
        }

        @Test
        void chest_shouldOpenOnce_andVanish3SecondsLater() {
            enter();
            final Attackable chest = stage.last(CHEST);

            play.attack(player, chest, 0, null);
            play.attack(player, chest, false);

            verify(drops).drop(chest, player, 13_048, 1);
            play.pass(Duration.ofSeconds(3).minus(A_MOMENT));
            verify(spawns, never()).despawn(any());
            play.pass(A_MOMENT);
            verify(spawns).despawn(chest);
        }
    }

    @Nested
    class Water {
        private void step(Creature creature) {
            tell(WATER, EventType.ON_CREATURE_ZONE_ENTER, new OnCreatureZoneEnter(creature, null));
        }

        @Test
        void water_shouldBringThePlayerBackToTheEntrance_onceASecondLater() {
            enter();

            step(player);
            play.pass(A_SECOND.minus(A_MOMENT));
            step(player);
            verifyNoInteractions(movements);
            play.pass(A_MOMENT);
            play.pass(A_SECOND);

            verify(movements).teleport(player, ENTRANCE);
            step(player);
            play.pass(A_SECOND);
            verify(movements, times(2)).teleport(player, ENTRANCE);
        }

        @Test
        void water_shouldLeaveAlone_whoIsInTheOpenWorldByThen() {
            enter();

            step(player);
            stage.put(player, 0);
            play.pass(A_SECOND);

            verifyNoInteractions(movements);
        }

        @ParameterizedTest
        @ValueSource(strings = {"dead", "in a teleport", "in the open world", "no player"})
        void water_shouldLeaveAlone_whoIs(String what) {
            enter();
            when(player.isDead()).thenReturn(what.equals("dead"));
            when(player.isTeleporting()).thenReturn(what.equals("in a teleport"));
            if (what.equals("in the open world")) {
                stage.put(player, 0);
            }

            step(what.equals("no player") ? stage.last(KEG) : player);
            play.pass(A_SECOND);

            verifyNoInteractions(movements);
        }
    }

    @Nested
    class WayOffTheIsle {
        private void leave(Creature creature) {
            tell(ISLE, EventType.ON_CREATURE_ZONE_EXIT, new OnCreatureZoneExit(creature, null));
        }

        @ParameterizedTest(name = "summon {0}")
        @CsvSource({"14916, 1", "14917, 1", "14918, 0"})
        void tigressOfTheSword_shouldGoAlone(int summonId, int dismissed) {
            final Summon summon = mock(Summon.class);
            when(summon.getId()).thenReturn(summonId);
            when(player.getSummon()).thenReturn(summon);

            leave(player);

            verify(spawns, times(dismissed)).dismiss(summon);
        }

        @Test
        void nobody_shouldBeDismissed_withoutASummon() {
            final Npc monster = play.npc(KEG);

            Stream.of(player, monster).forEach(this::leave);

            verify(spawns, never()).dismiss(any());
        }
    }
}
