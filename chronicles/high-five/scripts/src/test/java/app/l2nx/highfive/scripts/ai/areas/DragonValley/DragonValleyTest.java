/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.DragonValley;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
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
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcSkillFinished;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.attackable.OnAttackableKill;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.mockito.stubbing.Answer;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class DragonValleyTest {
    private static final int NECROMANCER = 22_858;
    private static final int EXPLODING_GHOST = 22_818;
    private static final int WRATHFUL_GHOST = 22_819;
    private static final int DRAKOS_WARRIOR = 22_822;
    private static final int ASSASSIN = 22_823;
    private static final int SELF_DESTRUCTION = 6_850;
    private static final int MORALE_BOOST = 6_885;
    private static final Duration LOOK = Duration.ofSeconds(3);
    private static final Location ABOVE_THE_CALLER = new Location(100, 200, 320, 4_000);

    private final Casting casting = mock(Casting.class);
    private final Death death = mock(Death.class);
    private final Drops drops = mock(Drops.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Parties parties = mock(Parties.class);
    private final Scenes scenes = mock(Scenes.class);
    private final Spawns spawns = mock(Spawns.class);

    private final Dice dice = new Dice();
    private final Map<Integer, Creature> byHandle = new HashMap<>();
    private final List<Attackable> called = new ArrayList<>();
    private int nextHandle = 1_000;
    private FixedClockBinding clock;
    private MockedStatic<World> world;
    private ScriptPlay play;
    private Player player;

    private static final class Dice implements RandomGenerator {
        private int of100 = 99;
        private boolean coin;
        private boolean highest;

        @Override
        public long nextLong() {
            throw new AssertionError("a draw the test does not know");
        }

        @Override
        public int nextInt(int bound) {
            assertThat(bound).isEqualTo(100);
            return of100;
        }

        @Override
        public int nextInt(int origin, int bound) {
            return highest ? bound - 1 : origin;
        }

        @Override
        public boolean nextBoolean() {
            return coin;
        }
    }

    @BeforeEach
    void setUp() {
        clock = FixedClockBinding.bind(
                new SystemGameClock(Clock.fixed(WorldLoopExtension.WALL_START, ZoneOffset.UTC)), () -> dice);
        world = mockStatic(World.class);
        world.when(() -> World.findObject(anyInt())).thenAnswer(call -> byHandle.get(call.<Integer>getArgument(0)));

        final Answer<Npc> comes = call -> {
            final Attackable npc = npc(call.getArgument(0));
            called.add(npc);
            return npc;
        };
        when(spawns.spawn(anyInt(), any())).thenAnswer(comes);
        when(spawns.spawn(anyInt(), any(), anyInt(), anyBoolean(), anyBoolean()))
                .thenAnswer(comes);
        when(spawns.summonNear(anyInt(), any())).thenAnswer(comes);

        play = new ScriptPlay(
                new DragonValley(casting, death, drops, ai, parties, scenes, spawns, ScriptPlay.timers()));
        player = play.player();
        enter(player);
    }

    @AfterEach
    void tearDown() {
        play.close();
        world.close();
        clock.close();
    }

    private void enter(Creature creature) {
        final int handle = nextHandle++;
        when(creature.getObjectId()).thenReturn(handle);
        byHandle.put(handle, creature);
    }

    private Attackable npc(int npcId) {
        final Attackable npc = play.npc(npcId);
        when(npc.getX()).thenReturn(100);
        when(npc.getY()).thenReturn(200);
        when(npc.getZ()).thenReturn(300);
        when(npc.getHeading()).thenReturn(4_000);
        when(npc.getMaxHp()).thenReturn(1_000);
        when(npc.getCurrentHp()).thenReturn(1_000.0);
        return npc;
    }

    private Summon summon() {
        final Summon summon = mock(Summon.class);
        enter(summon);
        when(player.getSummon()).thenReturn(summon);
        return summon;
    }

    private static void respawn(Npc npc) {
        WorldLoopExtension.runInPass(() -> Lives.end(npc));
    }

    private List<Integer> kindsCalled() {
        return called.stream().map(Npc::getId).toList();
    }

    @Nested
    class Appearing {
        static IntStream kinds() {
            return IntStream.concat(
                    IntStream.of(EXPLODING_GHOST, NECROMANCER, 22_860, 22_861, 22_862),
                    IntStream.rangeClosed(22_822, 22_834));
        }

        @ParameterizedTest
        @MethodSource("kinds")
        void spawn_shouldHaveTheScriptToldOfTheKillAtOnce(int npcId) {
            final Attackable npc = npc(npcId);

            play.spawn(npc);

            verify(death).tellOfTheKillAfter(npc, Duration.ZERO);
        }

        @ParameterizedTest
        @MethodSource("kinds")
        void spawn_shouldLookLikeASummoning_onlyOfThree(int npcId) {
            final Attackable npc = npc(npcId);

            play.spawn(npc);

            verify(scenes, times(List.of(ASSASSIN, 22_826, 22_828).contains(npcId) ? 1 : 0))
                    .showAsSummoned(npc);
        }
    }

    @Nested
    class NecromancerCalls {
        @ParameterizedTest(name = "a draw of {0}: {1}")
        @CsvSource({"0, 1", "1, 0"})
        void blow_shouldCallAGhost_withOnePercent(int draw, int ghosts) {
            dice.of100 = draw;

            play.attack(player, npc(NECROMANCER), false);

            assertThat(called).hasSize(ghosts);
        }

        @ParameterizedTest(name = "a draw of {0}: {1}")
        @CsvSource({"19, 1", "20, 0"})
        void death_shouldCallAGhost_withTwentyPercent(int draw, int ghosts) {
            dice.of100 = draw;

            play.kill(player, npc(NECROMANCER));

            assertThat(called).hasSize(ghosts);
        }

        @Test
        void call_shouldBringTheExplodingGhostAlone() {
            dice.of100 = 0;

            play.attack(player, npc(NECROMANCER), false);

            assertThat(kindsCalled()).containsExactly(EXPLODING_GHOST);
            verify(spawns).spawn(EXPLODING_GHOST, ABOVE_THE_CALLER, 0, false, true);
            verify(ai).attack(called.getFirst(), player);
        }

        @Test
        void call_shouldBringTheWrathfulGhostToo_inHalfOfTheCases() {
            dice.of100 = 0;
            dice.coin = true;

            play.attack(player, npc(NECROMANCER), false);

            assertThat(kindsCalled()).containsExactly(EXPLODING_GHOST, WRATHFUL_GHOST);
            verify(spawns).spawn(WRATHFUL_GHOST, ABOVE_THE_CALLER);
            verify(ai).attack(called.getLast(), player);
        }

        @Test
        void twoGhostsOfOneCall_shouldBeTheLast() {
            dice.of100 = 0;
            dice.coin = true;
            final Attackable necromancer = npc(NECROMANCER);

            play.attack(player, necromancer, false);
            play.attack(player, necromancer, false);
            play.kill(player, necromancer);

            assertThat(called).hasSize(2);
        }

        @Test
        void secondCall_shouldBringOneGhostAndBeTheLast() {
            dice.of100 = 0;
            final Attackable necromancer = npc(NECROMANCER);

            play.attack(player, necromancer, false);
            dice.coin = true;
            play.attack(player, necromancer, false);
            play.kill(player, necromancer);

            assertThat(kindsCalled()).containsExactly(EXPLODING_GHOST, EXPLODING_GHOST);
        }

        @Test
        void blowThatKills_shouldCallNobody() {
            dice.of100 = 0;
            final Attackable necromancer = npc(NECROMANCER);
            when(necromancer.isDead()).thenReturn(true);

            play.attack(player, necromancer, false);

            assertThat(called).isEmpty();
        }

        @Test
        void ghosts_shouldAttackTheSummonThatStruck() {
            dice.of100 = 0;
            dice.coin = true;
            final Summon summon = summon();

            play.attack(player, npc(NECROMANCER), true);

            verify(ai).attack(called.getFirst(), summon);
            verify(ai).attack(called.getLast(), summon);
        }

        @Test
        void ghost_shouldAttackTheSummonThatKilled() {
            dice.of100 = 0;
            final Summon summon = summon();
            final Attackable necromancer = npc(NECROMANCER);
            final OnAttackableKill kill = OnAttackableKill.builder()
                    .attacker(player)
                    .target(necromancer)
                    .summon(true)
                    .build();

            WorldLoopExtension.runInPass(() -> necromancer
                    .getTemplate()
                    .getListeners(EventType.ON_ATTACKABLE_KILL)
                    .forEach(listener -> listener.executeEvent(kill, null)));

            verify(ai).attack(called.getFirst(), summon);
        }

        @Test
        void ghosts_shouldAttackTheOwner_whenTheSummonIsGone() {
            dice.of100 = 0;

            play.attack(player, npc(NECROMANCER), true);

            verify(ai).attack(called.getFirst(), player);
        }

        @Test
        void anotherNecromancerAndARespawn_shouldBeginFresh() {
            dice.of100 = 0;
            dice.coin = true;
            final Attackable necromancer = npc(NECROMANCER);
            play.attack(player, necromancer, false);

            play.attack(player, npc(NECROMANCER), false);
            assertThat(called).hasSize(4);

            respawn(necromancer);
            play.attack(player, necromancer, false);
            assertThat(called).hasSize(6);
        }
    }

    @Nested
    class GhostExplodes {
        private boolean castBegins = true;
        private boolean casts;
        private int begun;

        @BeforeEach
        void castAndPause() {
            when(casting.cast(any(), argThat(skill -> skill.getSkillId() == SELF_DESTRUCTION)))
                    .thenAnswer(_ -> {
                        casts = castBegins;
                        begun += castBegins ? 1 : 0;
                        return castBegins;
                    });
            when(casting.isCasting(any(), argThat(skill -> skill.getSkillId() == SELF_DESTRUCTION)))
                    .thenAnswer(_ -> casts);
            doAnswer(call -> when(call.<Npc>getArgument(0).isCoreAIDisabled()).thenReturn(true))
                    .when(ai)
                    .pause(any());
            doAnswer(call -> when(call.<Npc>getArgument(0).isCoreAIDisabled()).thenReturn(false))
                    .when(ai)
                    .resume(any());
        }

        private Attackable callGhost(boolean bySummon) {
            dice.of100 = 0;
            play.attack(player, npc(NECROMANCER), bySummon);
            return called.getFirst();
        }

        private void assertExploded(Attackable ghost, int times) {
            verify(ai, times(times)).pause(ghost);
            assertThat(begun).isEqualTo(times);
        }

        @Test
        void ghost_shouldExplodeOnce_atItsFirstLookAtAnEnemyWithin250() {
            final Attackable ghost = callGhost(false);
            when(ghost.calculateDistance3D(player)).thenReturn(249.0);

            play.pass(LOOK.minusMillis(1));
            assertExploded(ghost, 0);

            play.pass(Duration.ofMillis(1));
            play.pass(LOOK);
            assertExploded(ghost, 1);
        }

        @Test
        void ghost_shouldLookAgain_whileTheEnemyIsFartherAway() {
            final Attackable ghost = callGhost(false);
            when(ghost.calculateDistance3D(player)).thenReturn(250.0);
            play.pass(LOOK);
            play.pass(LOOK);
            assertExploded(ghost, 0);

            when(ghost.calculateDistance3D(player)).thenReturn(249.0);
            play.pass(LOOK);

            assertExploded(ghost, 1);
        }

        @Test
        void ghost_shouldFightOnAndTryAgain_whenTheCastDoesNotBegin() {
            final Attackable ghost = callGhost(false);
            when(ghost.calculateDistance3D(player)).thenReturn(249.0);
            castBegins = false;
            play.pass(LOOK);
            assertExploded(ghost, 0);

            castBegins = true;
            play.pass(LOOK);

            assertExploded(ghost, 1);
        }

        @Test
        void ghost_shouldFightForOneLookAndTryAgain_afterACastThatDidNotKillIt() {
            final Attackable ghost = callGhost(false);
            when(ghost.calculateDistance3D(player)).thenReturn(249.0);
            play.pass(LOOK);
            play.pass(LOOK);
            verify(ai, never()).resume(ghost);

            casts = false;
            play.pass(LOOK);
            verify(ai).resume(ghost);
            assertExploded(ghost, 1);

            play.pass(LOOK);
            assertExploded(ghost, 2);
        }

        @Test
        void ghost_shouldFightOn_whenTheEnemyLeavesTheWorldDuringTheCast() {
            final Attackable ghost = callGhost(false);
            when(ghost.calculateDistance3D(player)).thenReturn(249.0);
            play.pass(LOOK);

            byHandle.remove(player.getObjectId());
            play.pass(LOOK);

            verify(ai).resume(ghost);
        }

        @Test
        void ghost_shouldLookForTheSummonThatStruck() {
            final Summon summon = summon();
            final Attackable ghost = callGhost(true);
            when(ghost.calculateDistance3D(player)).thenReturn(1_000.0);
            when(ghost.calculateDistance3D(summon)).thenReturn(249.0);

            play.pass(LOOK);

            assertExploded(ghost, 1);
        }

        @Test
        void ghost_shouldNeverExplode_onceTheEnemyHasLeftTheWorld() {
            final Attackable ghost = callGhost(false);
            byHandle.remove(player.getObjectId());
            play.pass(LOOK);

            byHandle.put(player.getObjectId(), player);
            play.pass(LOOK);

            assertExploded(ghost, 0);
        }

        @Test
        void ghost_shouldLookAgain_afterTheEnemyHasTeleported() {
            final Attackable ghost = callGhost(false);
            when(ghost.calculateDistance3D(player)).thenReturn(249.0);
            final int handle = player.getObjectId();
            world.when(() -> World.getPlayer(handle)).thenReturn(player);

            byHandle.remove(handle);
            play.pass(LOOK);
            assertExploded(ghost, 0);

            byHandle.put(handle, player);
            play.pass(LOOK);
            play.pass(LOOK);
            assertExploded(ghost, 1);
        }

        @Test
        void deadGhost_shouldNotExplode() {
            final Attackable ghost = callGhost(false);
            when(ghost.isDead()).thenReturn(true);

            play.pass(LOOK);

            assertExploded(ghost, 0);
        }

        @Test
        void ghostNobodyCalled_shouldNotExplode() {
            final Attackable ghost = npc(EXPLODING_GHOST);
            play.spawn(ghost);

            play.pass(LOOK);

            assertExploded(ghost, 0);
        }

        @ParameterizedTest(name = "the skill {0}: {1}")
        @CsvSource({"6850, 1", "6851, 0"})
        void selfDestruction_shouldKillTheGhost_andThePlayerGetsTheCredit(int skillId, int kills) {
            final Attackable ghost = npc(EXPLODING_GHOST);
            final Skill skill = mock(Skill.class);
            when(skill.getId()).thenReturn(skillId);
            final OnNpcSkillFinished finished = OnNpcSkillFinished.builder()
                    .caster(ghost)
                    .skill(skill)
                    .target(player)
                    .build();

            WorldLoopExtension.runInPass(() -> ghost.getTemplate()
                    .getListeners(EventType.ON_NPC_SKILL_FINISHED)
                    .forEach(listener -> listener.executeEvent(finished, null)));

            verify(death, times(kills)).kill(ghost, player);
        }
    }

    @Nested
    class DrakosCall {
        private Attackable drakos(int npcId, double hp) {
            final Attackable drakos = npc(npcId);
            when(drakos.getCurrentHp()).thenReturn(hp);
            return drakos;
        }

        @ParameterizedTest
        @ValueSource(ints = {DRAKOS_WARRIOR, 22_824, 22_862})
        void blow_shouldCallThreeAssassinsAtLeast(int npcId) {
            dice.of100 = 4;

            play.attack(player, drakos(npcId, 499), false);

            assertThat(kindsCalled()).containsExactly(ASSASSIN, ASSASSIN, ASSASSIN);
            verify(spawns, times(3)).summonNear(ASSASSIN, ABOVE_THE_CALLER);
            called.forEach(assassin -> verify(ai).attack(assassin, player));
        }

        @Test
        void blow_shouldCallFiveAssassinsAtMost() {
            dice.of100 = 4;
            dice.highest = true;

            play.attack(player, drakos(DRAKOS_WARRIOR, 499), false);

            assertThat(called).hasSize(5);
        }

        @ParameterizedTest(name = "a draw of {0} with {1} of 1000 HP")
        @CsvSource({"5, 499", "4, 500"})
        void blow_shouldCallNobody_whenItMisses(int draw, double hp) {
            dice.of100 = draw;

            play.attack(player, drakos(DRAKOS_WARRIOR, hp), false);

            assertThat(called).isEmpty();
        }

        @Test
        void blowThatKills_shouldCallNobody() {
            dice.of100 = 0;
            final Attackable drakos = drakos(DRAKOS_WARRIOR, 0);
            when(drakos.isDead()).thenReturn(true);

            play.attack(player, drakos, false);

            assertThat(called).isEmpty();
        }

        @Test
        void assassins_shouldAttackTheSummonThatStruck() {
            dice.of100 = 0;
            final Summon summon = summon();

            play.attack(player, drakos(DRAKOS_WARRIOR, 1), true);

            assertThat(called).hasSize(3);
            called.forEach(assassin -> verify(ai).attack(assassin, summon));
        }

        @Test
        void drakos_shouldCallOnce_andBeginFreshAfterARespawn() {
            dice.of100 = 0;
            final Attackable drakos = drakos(DRAKOS_WARRIOR, 1);

            play.attack(player, drakos, false);
            play.attack(player, drakos, false);
            assertThat(called).hasSize(3);

            play.attack(player, drakos(DRAKOS_WARRIOR, 1), false);
            assertThat(called).hasSize(6);

            respawn(drakos);
            play.attack(player, drakos, false);
            assertThat(called).hasSize(9);
        }
    }

    @Nested
    class SpoiledMonster {
        private Attackable monster;

        @BeforeEach
        void spoil() {
            monster = npc(DRAKOS_WARRIOR);
            when(monster.isSpoiled()).thenReturn(true);
        }

        static IntStream kinds() {
            return IntStream.concat(IntStream.rangeClosed(22_822, 22_834), IntStream.rangeClosed(22_860, 22_862));
        }

        private Player member(PlayerClass playerClass) {
            final Player member = mock(Player.class);
            when(member.getPlayerClass()).thenReturn(playerClass);
            when(member.getLevel()).thenReturn(80);
            return member;
        }

        private List<Player> party(PlayerClass... classes) {
            return Stream.of(classes).map(this::member).toList();
        }

        private void killAs(List<Player> party) {
            when(parties.partyOf(player)).thenReturn(party);
            play.kill(player, monster);
        }

        private void assertBoosted(List<Player> members, int level) {
            if (level == 0) {
                verify(casting, never()).strikeEach(any(), any());
            } else {
                verify(casting)
                        .strikeEach(
                                eq(members),
                                argThat(boost ->
                                        (boost.getSkillId() == MORALE_BOOST) && (boost.getSkillLevel() == level)));
            }
        }

        @ParameterizedTest
        @MethodSource("kinds")
        void kill_shouldLeaveAHerbForTheKiller(int npcId) {
            final Attackable spoiled = npc(npcId);
            when(spoiled.isSpoiled()).thenReturn(true);
            when(parties.partyOf(player)).thenReturn(List.of(player));

            play.kill(player, spoiled);
            dice.coin = true;
            play.kill(player, spoiled);

            verify(drops).drop(spoiled, player, 8_604, 1);
            verify(drops).drop(spoiled, player, 8_605, 1);
        }

        @Test
        void kill_shouldLeaveNothing_withoutSpoil() {
            when(monster.isSpoiled()).thenReturn(false);

            killAs(party(PlayerClass.ARCANA_LORD, PlayerClass.ARCANA_LORD, PlayerClass.ARCANA_LORD));

            verify(drops, never()).drop(any(), any(), anyInt(), anyLong());
            verifyNoInteractions(casting);
        }

        /**
         * Third members sit on a boundary: with the first the points just reach the level beside it, with the second they
         * are a tenth short of the next one.
         */
        private static final String POINTS_OF_THE_CLASSES = """
            ARCANA_LORD                                               | HIEROPHANT       3
            ELEMENTAL_MASTER SPECTRAL_MASTER                          | JUDICATOR        3 | HIEROPHANT       2
            FORTUNE_SEEKER                                            | HELL_KNIGHT      3 | TRICKSTER        2
            EVA_TEMPLAR SHILLIEN_TEMPLAR                              | MAESTRO          3 | HELL_KNIGHT      2
            DREADNOUGHT MAESTRO                                       | EVA_TEMPLAR      3 | MAESTRO          2
            HELL_KNIGHT PHOENIX_KNIGHT                                | FORTUNE_SEEKER   3 | EVA_TEMPLAR      2
            TRICKSTER                                                 | HIEROPHANT       2 | FORTUNE_SEEKER   2
            MALE_SOUL_HOUND FEMALE_SOUL_HOUND SPECTRAL_DANCER         | JUDICATOR        2 | HIEROPHANT       1
            SWORD_MUSE                                                | JUDICATOR        2 | HIEROPHANT       1
            ARCHMAGE MYSTIC_MUSE SOULTAKER STORM_SCREAMER TITAN       | DUELIST          2 | JUDICATOR        1
            ADVENTURER DOMINATOR DOOMBRINGER DUELIST GHOST_HUNTER     | TITAN            2 | DUELIST          1
            GHOST_SENTINEL GRAND_KHAVATARI MOONLIGHT_SENTINEL         | TITAN            2 | DUELIST          1
            SAGITTARIUS WIND_RIDER                                    | TITAN            2 | DUELIST          1
            DOOMCRYER JUDICATOR                                       | ELEMENTAL_MASTER 3 | TITAN            1
            HIEROPHANT                                                | ARCANA_LORD      3 | ELEMENTAL_MASTER 2
            CARDINAL EVA_SAINT SHILLIEN_SAINT                         | JUDICATOR        1 | HIEROPHANT       0
            """;

        static Stream<Arguments> pointsOfTheClasses() {
            return POINTS_OF_THE_CLASSES.lines().flatMap(line -> {
                final String[] row = line.split("\\s*\\|\\s*");
                return Stream.of(row[0].split(" "))
                        .map(PlayerClass::valueOf)
                        .flatMap(playerClass -> Stream.of(row).skip(1).map(third -> party(playerClass, third)));
            });
        }

        private static Arguments party(PlayerClass playerClass, String thirdAndLevel) {
            final String[] parts = thirdAndLevel.split(" +");
            return arguments(playerClass, PlayerClass.valueOf(parts[0]), Integer.parseInt(parts[1]));
        }

        @ParameterizedTest(name = "{0} with an Arcana Lord and {1}: {2}")
        @MethodSource("pointsOfTheClasses")
        void party_shouldBeBoosted_byThePointsOfItsClasses(PlayerClass playerClass, PlayerClass third, int level) {
            final List<Player> party = party(playerClass, PlayerClass.ARCANA_LORD, third);

            killAs(party);

            assertBoosted(party, level);
        }

        @ParameterizedTest(name = "{0}, {1}, {2}: {3}")
        @CsvSource({
            "TITAN, TITAN, TITAN, 0",
            "TRICKSTER, SWORD_MUSE, JUDICATOR, 1",
            "ARCANA_LORD, ARCANA_LORD, ARCANA_LORD, 3",
            "HELL_KNIGHT, ARCHMAGE, DOOMCRYER, 1",
            "HELL_KNIGHT, DOOMCRYER, ARCHMAGE, 1",
            "ARCHMAGE, HELL_KNIGHT, DOOMCRYER, 1",
            "ARCHMAGE, DOOMCRYER, HELL_KNIGHT, 1",
            "DOOMCRYER, HELL_KNIGHT, ARCHMAGE, 1",
            "DOOMCRYER, ARCHMAGE, HELL_KNIGHT, 1",
            "DREADNOUGHT, HELL_KNIGHT, MAESTRO, 2",
            "ELEMENTAL_MASTER, MAESTRO, FORTUNE_SEEKER, 3"
        })
        void party_shouldBeBoosted_byTheLevelItsSumReaches(
                PlayerClass first, PlayerClass second, PlayerClass third, int level) {
            final List<Player> party = party(first, second, third);

            killAs(party);

            assertBoosted(party, level);
        }

        @Test
        void partyOfTwo_shouldGetNoBoost() {
            killAs(party(PlayerClass.ARCANA_LORD, PlayerClass.ARCANA_LORD));

            assertBoosted(List.of(), 0);
        }

        @ParameterizedTest(name = "a {0} of level {1}")
        @CsvSource({"ARCANA_LORD, 79", "WARLOCK, 80"})
        void memberTooWeak_shouldNotCount_butGetTheBoost(PlayerClass playerClass, int memberLevel) {
            final Player weak = member(playerClass);
            when(weak.getLevel()).thenReturn(memberLevel);
            final List<Player> party = List.of(weak, member(PlayerClass.ARCANA_LORD), member(PlayerClass.HIEROPHANT));

            killAs(party);

            assertBoosted(party, 1);
        }

        @Test
        void memberJustWithinReach_shouldCountAndGetTheBoost() {
            final List<Player> party = party(PlayerClass.ARCANA_LORD, PlayerClass.TRICKSTER, PlayerClass.HIEROPHANT);
            when(monster.calculateDistance3D(party.getFirst())).thenReturn(1_499.0);

            killAs(party);

            assertBoosted(party, 2);
        }

        @Test
        void memberOutOfReach_shouldNeitherCountNorGetTheBoost() {
            final List<Player> party = party(PlayerClass.ARCANA_LORD, PlayerClass.ARCANA_LORD, PlayerClass.HIEROPHANT);
            when(monster.calculateDistance3D(party.getFirst())).thenReturn(1_500.0);

            killAs(party);

            assertBoosted(party.subList(1, 3), 1);
        }
    }
}
