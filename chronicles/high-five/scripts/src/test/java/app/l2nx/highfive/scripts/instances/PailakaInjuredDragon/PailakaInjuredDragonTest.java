/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.scripts.instances.PailakaInjuredDragon;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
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
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.entity.zone.type.ScriptZone;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.ListenersContainer;
import app.l2nx.highfive.mechanics.events.holders.IBaseEvent;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureSee;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureZoneEnter;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.view.CameraMoved;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q00144_PailakaInjuredDragon.Q00144_PailakaInjuredDragon;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;
import java.util.stream.IntStream;
import java.util.stream.Stream;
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
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PailakaInjuredDragonTest {
    private static final int TEMPLATE = 45;
    private static final int RUN = 300_001;

    private static final int LATANA = 18_660;
    private static final int MARK_OF_THE_FILM = 18_605;
    private static final int MARK_OF_THE_STUN = 18_661;
    private static final int CAMERA = 18_603;
    private static final int CAMERA_OF_HER_DEATH = 18_604;
    private static final int SUPPORTER = 32_512;
    private static final int SPEAR = 13_052;

    private static final int BEATEN = 4;
    private static final Duration A_TICK = Duration.ofMillis(1);
    private static final Location LAIR = new Location(105_785, -41_785, -1_810, 32_768);
    /** One for all tests: the script keeps the first it was given. */
    private static final Map<Integer, Skill> SKILLS = Map.of(5716, skill(1_830), 5759, skill(9_700));

    /** The timers of a fight outlive its test. */
    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final Instance reflection = mock(Instance.class);
    private final InstanceWorld run = mock(InstanceWorld.class);
    private final Quests quests = mock(Quests.class);
    private final QuestProgress quest = mock(QuestProgress.class);
    private final Spawns spawns = mock(Spawns.class);
    private final Movements movements = mock(Movements.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Casting casting = mock(Casting.class);
    private final Neighbours neighbours = mock(Neighbours.class);
    private final Drops drops = mock(Drops.class);
    private final Scenes scenes = mock(Scenes.class);
    private final Bag bag = new Bag();
    private final Dice dice = new Dice();

    private final List<AutoCloseable> bindings = new ArrayList<>();
    private final Map<Integer, ListenersContainer> zones = new HashMap<>();
    private final List<Npc> around = new ArrayList<>();
    private final Map<Integer, List<String>> diary = new TreeMap<>();

    private final Map<Integer, CameraMoved> film = new TreeMap<>();
    private final Map<Integer, Location> places = new HashMap<>();

    private int now;
    private ScriptPlay play;
    private Player player;

    private static final class Dice implements RandomGenerator {
        private int percent = 99;
        private boolean coin;
        private boolean most;

        @Override
        public long nextLong() {
            throw new UnsupportedOperationException();
        }

        @Override
        public int nextInt(int bound) {
            assertThat(bound).isEqualTo(100);
            return percent;
        }

        @Override
        public int nextInt(int origin, int bound) {
            return most ? bound - 1 : origin;
        }

        @Override
        public boolean nextBoolean() {
            return coin;
        }
    }

    private static Skill skill(int hitTime) {
        final Skill skill = mock(Skill.class);
        when(skill.getHitTime()).thenReturn(hitTime);
        return skill;
    }

    @BeforeEach
    void setUp() {
        bindings.add(FixedClockBinding.bind(
                new SystemGameClock(Clock.fixed(WorldLoopExtension.WALL_START, ZoneOffset.UTC)), () -> dice));
        stageTheReflection();
        stageTheZones();
        final SkillData skills = mock(SkillData.class);
        when(skills.getSkill(anyInt(), anyInt())).thenAnswer(call -> SKILLS.get(call.<Integer>getArgument(0)));
        bind(SkillData.class).when(SkillData::getInstance).thenReturn(skills);
        bind(World.class)
                .when(() -> World.forFirstVisibleObjectInRange(any(), eq(Npc.class), eq(700), any(), any()))
                .thenAnswer(call -> {
                    final Predicate<Npc> wanted = call.getArgument(3);
                    around.stream().filter(wanted).findFirst().ifPresent(call.<Consumer<Npc>>getArgument(4));
                    return null;
                });
        when(neighbours.of(any(), eq(700), any(int[].class))).thenAnswer(call -> {
            final List<Integer> wanted = Stream.of(call.getArguments())
                    .skip(2)
                    .map(Integer.class::cast)
                    .toList();
            return around.stream()
                    .filter(npc -> wanted.contains(npc.getId()) && !npc.isDead())
                    .toList();
        });
        when(quests.of(any(), eq(Q00144_PailakaInjuredDragon.class))).thenReturn(quest);
        when(quest.isStarted()).thenReturn(true);

        play = new ScriptPlay(new PailakaInjuredDragon(
                new Reflections(),
                quests,
                ScriptPlay.timers(),
                spawns,
                movements,
                ai,
                casting,
                neighbours,
                drops,
                bag,
                scenes));
        keepADiary();
        player = person();
    }

    private void stageTheReflection() {
        final InstanceManager manager = mock(InstanceManager.class);
        when(manager.getInstance(RUN)).thenReturn(reflection);
        when(manager.getWorld(RUN)).thenReturn(run);
        when(reflection.getTemplateId()).thenReturn(TEMPLATE);
        when(reflection.getNpc(anyInt()))
                .thenAnswer(call -> around.stream()
                        .filter(npc -> npc.getId() == call.<Integer>getArgument(0))
                        .findFirst()
                        .orElse(null));
        bind(InstanceManager.class).when(InstanceManager::getInstance).thenReturn(manager);
    }

    private void stageTheZones() {
        final ZoneManager manager = mock(ZoneManager.class);
        when(manager.getZoneById(anyInt())).thenAnswer(call -> {
            final ListenersContainer listeners =
                    zones.computeIfAbsent(call.getArgument(0), _ -> new ListenersContainer());
            final ScriptZone zone = mock(ScriptZone.class);
            when(zone.addListener(any())).thenAnswer(added -> listeners.addListener(added.getArgument(0)));
            return zone;
        });
        bind(ZoneManager.class).when(ZoneManager::getInstance).thenReturn(manager);
    }

    private <T> MockedStatic<T> bind(Class<T> type) {
        final MockedStatic<T> bridge = mockStatic(type);
        bindings.add(bridge);
        return bridge;
    }

    private void keepADiary() {
        when(spawns.spawn(anyInt(), any(), eq(RUN)))
                .thenAnswer(call -> appear(call.getArgument(0), call.getArgument(1)));
        when(spawns.spawn(anyInt(), any(), eq(RUN), eq(false), eq(true)))
                .thenAnswer(call -> appear(call.getArgument(0), call.getArgument(1)));
        doAnswer(call -> note(call.<Npc>getArgument(0).getId() + " goes"))
                .when(spawns)
                .despawn(any());
        doAnswer(_ -> note("pose")).when(scenes).takeFightingPose(any());
        doAnswer(_ -> note("resume")).when(ai).resume(any());
        doAnswer(call -> note(nameOf(call.getArgument(0)) + " attacks " + nameOf(call.getArgument(1)) + " by "
                        + call.getArgument(2)))
                .when(ai)
                .attack(any(), any(), anyInt());
        doAnswer(call -> note(nameOf(call.getArgument(0)) + " casts "
                        + call.<SkillHolder>getArgument(2).getSkillId() + " at " + nameOf(call.getArgument(1))))
                .when(casting)
                .cast(any(), any(), any());
        bind(Replication.class)
                .when(() -> Replication.emit(any(), any(SkillAnimationPlayed.class)))
                .thenAnswer(call -> {
                    final SkillAnimationPlayed look = call.getArgument(1);
                    return note("look " + look.skillId() + " at " + look.targetHandle() + " for "
                            + look.time().toMillis());
                });
    }

    private Object note(String event) {
        diary.computeIfAbsent(now, _ -> new ArrayList<>()).add(event);
        return null;
    }

    private static String nameOf(Creature creature) {
        return creature instanceof Player ? "player" : String.valueOf(creature.getId());
    }

    private Npc appear(int npcId, Location place) {
        note(npcId + " appears");
        places.put(npcId, place);
        return inside(npcId);
    }

    private Attackable inside(int npcId) {
        final Attackable npc = play.npc(npcId);
        final Spawn spawn = mock(Spawn.class);
        when(npc.getInstanceId()).thenReturn(RUN);
        when(npc.getSpawn()).thenReturn(spawn);
        when(npc.isMonster()).thenReturn(true);
        around.add(npc);
        return npc;
    }

    private Player person() {
        final Player person = play.player();
        when(person.getInstanceId()).thenReturn(RUN);
        when(person.getLocation()).thenReturn(new Location(105_600, -41_800, -1_800));
        doAnswer(call -> {
                    if (call.<ViewEvent>getArgument(0) instanceof CameraMoved picture) {
                        assertThat(film.put(now, picture)).isNull();
                    } else if (call.<ViewEvent>getArgument(0) instanceof SoundPlayed sound) {
                        note(sound.file());
                    }
                    return null;
                })
                .when(person)
                .tell(any(ViewEvent.class));
        WorldLoopExtension.runInPass(() -> Lives.begin(person));
        return person;
    }

    @AfterEach
    void tearDown() throws Exception {
        for (AutoCloseable binding : bindings.reversed()) {
            binding.close();
        }
        play.close();
    }

    private void passTo(int millis) {
        while (now < millis) {
            now++;
            play.pass(A_TICK);
        }
    }

    private void fire(Npc npc, IBaseEvent event) {
        WorldLoopExtension.runInPass(() -> npc.getTemplate()
                .getListeners(event.getType())
                .forEach(listener -> listener.executeEvent(event, null)));
        play.pass(Duration.ZERO);
    }

    private Attackable latana() {
        final Attackable latana = inside(LATANA);
        when(latana.getX()).thenReturn(LAIR.getX());
        when(latana.getY()).thenReturn(LAIR.getY());
        when(latana.getZ()).thenReturn(LAIR.getZ());
        when(latana.getMaxHp()).thenReturn(1_000);
        when(latana.getCurrentHp()).thenReturn(1_000.0);
        when(latana.calculateDistance2D(any(WorldObject.class))).thenReturn(500.0);
        inside(CAMERA);
        return latana;
    }

    private CameraMoved shot(int camera, int distance, int yaw, int pitch, int travel, int stay) {
        return CameraMoved.of(play.npc(camera), distance, yaw, pitch, travel, stay)
                .inWidescreen();
    }

    @Nested
    class Walls {
        private static final List<List<Integer>> GUARDS = List.of(
                List.of(18_635, 18_636, 18_642),
                List.of(18_653, 18_654, 18_646),
                List.of(18_649, 18_650, 18_659),
                List.of(18_655, 18_657));
        private static final List<List<Integer>> MAGES = List.of(
                List.of(18_644, 18_641), List.of(18_640, 18_648), List.of(18_645, 18_658), List.of(18_656, 18_652));

        private Attackable guard(int npcId, int heading) {
            final Attackable guard = inside(npcId);
            around.remove(guard);
            when(guard.getSpawn().getHeading()).thenReturn(heading);
            when(guard.getX()).thenReturn(122_000);
            when(guard.getY()).thenReturn(-46_000);
            when(guard.getZ()).thenReturn(-2_900);
            return guard;
        }

        @ParameterizedTest(name = "{0} is followed by {1} and drops {2} for the spear {3}")
        @CsvSource({
            "18635, 18644, 13056, 13052",
            "18636, 18644, 13056, 13052",
            "18642, 18641, 13056, 13052",
            "18653, 18640, 13056, 13052",
            "18654, 18648, 13056, 13052",
            "18646, 18648, 13056, 13052",
            "18649, 18645, 13057, 13053",
            "18650, 18645, 13057, 13053",
            "18659, 18658, 13057, 13053",
            "18655, 18656, 13057, 13053",
            "18657, 18652, 13057, 13053"
        })
        void guard_shouldBeAvenged_andSometimesLeaveAScroll(int guard, int mage, int scroll, int spear) {
            bag.with(spear, 1);
            // Another one of the same kind keeps the wall up.
            inside(guard);
            dice.percent = 25;
            play.kill(player, guard(guard, 0));
            assertThat(bag.content()).isEqualTo(Map.of(spear, 1L));

            dice.percent = 24;
            play.kill(player, guard(guard, 0));
            play.kill(player, guard(guard, 16_384));

            assertThat(bag.content()).isEqualTo(Map.of(spear, 1L, scroll, 1L));
            assertThat(diary.get(0))
                    .containsExactlyElementsOf(IntStream.range(0, 3)
                            .boxed()
                            .flatMap(_ -> Stream.of(mage + " appears", mage + " attacks player by 1000"))
                            .toList());
            assertThat(places.get(mage)).isEqualTo(new Location(122_000, -46_150, -2_900, 16_384));
        }

        @ParameterizedTest(name = "{0} with the item {1}")
        @CsvSource({"18635, 13053", "18649, 13052"})
        void guard_shouldLeaveNoScroll_forTheOtherSpear(int guard, int spear) {
            bag.with(spear, 1);
            dice.percent = 0;

            play.kill(player, guard(guard, 0));

            assertThat(bag.content()).isEqualTo(Map.of(spear, 1L));
        }

        @ParameterizedTest(name = "wall {0}")
        @ValueSource(ints = {0, 1, 2, 3})
        void mages_shouldVanish_withTheLastOfTheirWall(int wall) {
            MAGES.stream().flatMap(List::stream).forEach(PailakaInjuredDragonTest.this::inside);
            inside(GUARDS.get((wall + 1) % 4).getFirst());
            final List<Attackable> standing = GUARDS.get(wall).stream()
                    .map(PailakaInjuredDragonTest.this::inside)
                    .toList();
            for (Attackable last : standing) {
                verify(spawns, never()).despawn(any());
                around.remove(last);
                play.kill(player, last);
            }

            final List<Npc> expected = around.stream()
                    .filter(npc -> MAGES.get(wall).contains(npc.getId()))
                    .toList();
            assertThat(expected).hasSize(2 + standing.size());
            for (Npc mage : around) {
                verify(ai, expected.contains(mage) ? times(1) : never()).breakOff(mage);
                verify(spawns, expected.contains(mage) ? times(1) : never()).despawn(mage);
            }
        }

        @Test
        void guard_shouldBeNobodySpecial_outside() {
            final Attackable stray = guard(18_635, 0);
            when(stray.getInstanceId()).thenReturn(0);
            bag.with(SPEAR, 1);
            dice.percent = 0;

            play.kill(player, stray);

            assertThat(diary).isEmpty();
            assertThat(bag.content()).isEqualTo(Map.of(SPEAR, 1L));
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(ints = {18_637, 18_643, 18_647, 18_651})
        void animal_shouldDropAShieldOrAPotion(int npcId) {
            final Attackable animal = inside(npcId);
            dice.coin = true;
            play.kill(player, animal);
            verify(drops).drop(animal, player, 13_032, 1);

            dice.coin = false;
            dice.most = true;
            play.kill(player, animal);
            verify(drops).drop(animal, player, 13_033, 10);
        }
    }

    @Nested
    class WalkingPastAWall {
        private static final int FIRST_WALL = 200_001;

        private void enter(int zoneId, Creature creature) {
            WorldLoopExtension.runInPass(() -> zones.get(zoneId)
                    .getListeners(EventType.ON_CREATURE_ZONE_ENTER)
                    .forEach(listener ->
                            listener.executeEvent(new OnCreatureZoneEnter(creature, mock(ScriptZone.class)), null)));
            play.pass(Duration.ZERO);
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource({
            "200001, 123167, -45743, -3023",
            "200002, 117783, -46398, -2560",
            "200003, 116791, -51556, -2584",
            "200004, 117993, -52505, -2480",
            "200005, 113226, -44080, -2776",
            "200006, 110326, -45016, -2444",
            "200007, 118341, -55951, -2280",
            "200008, 110127, -41562, -2332"
        })
        void player_shouldBeTakenBack_whileAMonsterStands(int zone, int x, int y, int z) {
            inside(18_635);

            enter(zone, player);

            verify(movements).teleport(player, new Location(x, y, z));
        }

        @ParameterizedTest(name = "dead {0}, hidden {1}, a monster {2}")
        @CsvSource({"true, false, true", "false, true, true", "false, false, false"})
        void player_shouldPass_whenNoMonsterIsLeft(boolean dead, boolean hidden, boolean monster) {
            final Attackable npc = inside(18_635);
            when(npc.isDead()).thenReturn(dead);
            when(npc.isInvisible()).thenReturn(hidden);
            when(npc.isMonster()).thenReturn(monster);

            enter(FIRST_WALL, player);

            verifyNoInteractions(movements);
        }

        @ParameterizedTest(name = "dead {0}, teleporting {1}, online {2}, reflection {3}")
        @CsvSource({
            "true, false, true, 300001",
            "false, true, true, 300001",
            "false, false, false, 300001",
            "false, false, true, 0"
        })
        void player_shouldBeLeftAlone_whenNotOnTheWay(boolean dead, boolean teleporting, boolean online, int where) {
            inside(18_635);
            when(player.isDead()).thenReturn(dead);
            when(player.isTeleporting()).thenReturn(teleporting);
            when(player.isOnline()).thenReturn(online);
            when(player.getInstanceId()).thenReturn(where);

            enter(FIRST_WALL, player);

            verifyNoInteractions(movements);
        }

        @Test
        void monster_shouldWalkWhereItLikes() {
            enter(FIRST_WALL, inside(18_635));

            verifyNoInteractions(movements);
        }
    }

    private enum Meeting {
        SIGHT,
        BLOW
    }

    private void meet(Meeting meeting, Player who, Attackable latana) {
        if (meeting == Meeting.SIGHT) {
            see(latana, who);
        } else {
            play.attack(who, latana, false);
        }
    }

    private void see(Attackable latana, Creature creature) {
        fire(latana, new OnCreatureSee(latana, creature));
    }

    @Nested
    class Beginning {
        private static final String ROUND = "resume, pose, 18660 casts 5717 at player";

        private Map<Integer, String> diaryOfLatana() {
            final Map<Integer, String> lines = new TreeMap<>();
            diary.forEach((at, events) -> lines.put(at, String.join(", ", events)));
            return lines;
        }

        @Test
        void latana_shouldLieStill_asSheAppears() {
            final Attackable latana = latana();

            play.spawn(latana);

            verify(ai).pause(latana);
            verify(movements).immobilize(latana);
        }

        @Test
        void sight_shouldBeginTheFilmOfHerRise() {
            final Attackable latana = latana();

            see(latana, player);
            passTo(33_730);

            assertThat(diaryOfLatana())
                    .containsExactlyEntriesOf(new TreeMap<>(Map.ofEntries(
                            Map.entry(0, "BS08_A"),
                            Map.entry(1_000, "18605 appears"),
                            Map.entry(7_000, "look 5759 at 18605 for 9700, resume, 18660 attacks player by 1, pose"),
                            Map.entry(8_500, "pose"),
                            Map.entry(10_000, "pose"),
                            Map.entry(11_500, "pose"),
                            Map.entry(13_000, "pose"),
                            Map.entry(14_500, "pose"),
                            Map.entry(16_000, "pose"),
                            Map.entry(16_700, "pose, look 5716 at 18605 for 1830"),
                            Map.entry(17_500, "pose"),
                            Map.entry(19_000, "pose"),
                            Map.entry(20_500, "pose"),
                            Map.entry(22_000, "pose"),
                            Map.entry(22_240, "resume, pose"),
                            Map.entry(22_730, "pose"),
                            Map.entry(26_730, "pose"),
                            Map.entry(27_730, ROUND),
                            Map.entry(32_240, "18603 goes"),
                            Map.entry(33_730, ROUND))));
            assertThat(places.get(MARK_OF_THE_FILM)).isEqualTo(new Location(105_465, -41_817, -1_768));
            assertThat(film)
                    .containsExactlyEntriesOf(new TreeMap<>(Map.of(
                            2_010, shot(600, 200, 5, 0, 10_000).turning(-10, 8).angled(1, 1),
                            4_010,
                                    shot(400, 200, 5, 4_000, 10_000)
                                            .turning(-10, 8)
                                            .angled(1, 0),
                            8_010,
                                    shot(300, 195, 4, 1_500, 10_000)
                                            .turning(-5, 10)
                                            .angled(1, 0),
                            9_710, shot(130, 2, 5, 0, 10_000).angled(0, 1),
                            11_710, shot(220, 0, 4, 800, 10_000).turning(5, 10),
                            13_710,
                                    shot(250, 185, 5, 4_000, 10_000)
                                            .turning(-5, 10)
                                            .angled(1, 0),
                            17_710, shot(200, 0, 5, 2_000, 10_000).turning(0, 25),
                            22_240, shot(300, -3, 5, 3_500, 6_000).turning(0, 6))));
        }

        @Test
        void blow_shouldBeginTheShorterFilm() {
            final Attackable latana = latana();

            play.attack(player, latana, false);
            passTo(23_530);

            assertThat(diaryOfLatana())
                    .containsExactlyEntriesOf(new TreeMap<>(Map.ofEntries(
                            Map.entry(0, "BS08_A"),
                            Map.entry(1_000, "pose, 18605 appears"),
                            Map.entry(2_500, "pose"),
                            Map.entry(3_000, "18660 casts 5715 at 18660"),
                            Map.entry(4_000, "pose"),
                            Map.entry(5_500, "look 5716 at 18605 for 1830, pose"),
                            Map.entry(7_000, "pose"),
                            Map.entry(8_500, "pose"),
                            Map.entry(10_000, "pose"),
                            Map.entry(10_010, "resume, pose"),
                            Map.entry(13_010, "18603 goes"),
                            Map.entry(17_530, ROUND),
                            Map.entry(23_530, ROUND))));
            assertThat(film)
                    .containsExactlyEntriesOf(new TreeMap<>(Map.of(
                            4_010, shot(250, 0, 6, 0, 10_000).turning(2, 0).angled(0, 1),
                            6_010, shot(230, 0, 5, 2_000, 10_000),
                            8_510,
                                    shot(180, 175, 2, 1_500, 10_000)
                                            .turning(0, 10)
                                            .angled(1, 0),
                            10_010,
                                    shot(300, 180, 5, 1_500, 3_000)
                                            .turning(0, 6)
                                            .angled(1, 0))));
        }

        private CameraMoved shot(int distance, int yaw, int pitch, int travel, int stay) {
            return PailakaInjuredDragonTest.this.shot(CAMERA, distance, yaw, pitch, travel, stay);
        }

        @Test
        void mark_shouldStayAMinute() {
            see(latana(), player);

            passTo(60_999);
            assertThat(diary.values().stream().flatMap(List::stream)).doesNotContain("18605 goes");
            passTo(61_000);

            assertThat(diary.get(61_000)).containsExactly("18605 goes");
        }

        @ParameterizedTest(name = "again by {0}")
        @EnumSource(Meeting.class)
        void fight_shouldBeginOnce(Meeting again) {
            final Attackable latana = latana();
            see(latana, player);
            passTo(500);

            meet(again, player, latana);
            passTo(2_000);

            assertThat(diaryOfLatana()).isEqualTo(Map.of(0, "BS08_A", 1_000, "18605 appears"));
        }

        @ParameterizedTest(name = "on the quest {0}, has done it {1}, begins {2}")
        @CsvSource({"true, false, true", "false, true, true", "false, false, false"})
        void latana_shouldFightOnlyWhoHasOrHadTheQuest(boolean started, boolean completed, boolean begins) {
            when(quest.isStarted()).thenReturn(started);
            when(quest.isCompleted()).thenReturn(completed);
            final Attackable seeing = latana();
            final Attackable struck = latana();
            when(struck.getCurrentHp()).thenReturn(1.0);

            see(seeing, player);
            assertThat(diary.isEmpty()).isNotEqualTo(begins);
            diary.clear();
            play.attack(player, struck, false);

            assertThat(diary.isEmpty()).isNotEqualTo(begins);
        }

        @Test
        void latana_shouldNotRise_forASummon() {
            final Summon summon = mock(Summon.class);
            when(summon.asPlayer()).thenReturn(player);

            see(latana(), summon);
            passTo(1_000);

            assertThat(diary).isEmpty();
        }

        @ParameterizedTest(name = "by {0}")
        @EnumSource(Meeting.class)
        void latana_shouldMakeRoomForTheSupporter_whenSheIsBeatenAlready(Meeting meeting) {
            when(quest.isAtStep(BEATEN)).thenReturn(true);
            final Attackable latana = latana();
            when(latana.getCurrentHp()).thenReturn(1.0);

            meet(meeting, player, latana);
            passTo(500);
            meet(meeting, player, latana);
            passTo(3_000);

            assertThat(diaryOfLatana()).isEqualTo(Map.of(1_000, "32512 appears, 18660 goes"));
            assertThat(places.get(SUPPORTER)).isEqualTo(new Location(105_885, -41_685, -1_810));
        }

        @Test
        void fight_shouldGoOn_afterANewLogin() {
            final Attackable latana = latana();
            see(latana, player);
            passTo(9_000);
            WorldLoopExtension.runInPass(() -> Lives.end(player));
            diary.clear();
            film.clear();
            passTo(40_000);
            assertThat(diaryOfLatana()).isEqualTo(Map.of(32_240, "18603 goes"));
            assertThat(film).isEmpty();
            diary.clear();

            final Player back = person();
            see(latana, back);
            passTo(41_000);
            see(latana, back);
            passTo(49_000);

            assertThat(diaryOfLatana()).isEqualTo(Map.of(43_000, ROUND, 49_000, ROUND));
            assertThat(film).isEmpty();
        }
    }

    @Nested
    class Fighting {
        private Attackable latana;

        @BeforeEach
        void beInTheMiddleOfTheFight() {
            latana = latana();
            see(latana, player);
            WorldLoopExtension.runInPass(() -> Lives.end(player));
            player = person();
            see(latana, player);
            diary.clear();
        }

        private List<String> firstRound(double distance, int percent) {
            when(latana.calculateDistance2D(any(WorldObject.class))).thenReturn(distance);
            dice.percent = percent;
            passTo(3_000);
            return diary.get(3_000);
        }

        @ParameterizedTest(name = "at {0} with a roll of {1}: {2}")
        @CsvSource({
            "99.9, 29, 18660 casts 5715 at player",
            "99.9, 30, 18660 attacks player by 1000",
            "100, 49, 18661 appears",
            "100, 50, 18660 casts 5717 at player"
        })
        void round_shouldHangOnDistanceAndChance(double distance, int percent, String expected) {
            assertThat(firstRound(distance, percent)).containsExactly("resume", "pose", expected);
        }

        @ParameterizedTest(name = "the mark is {0} away")
        @CsvSource({"900, true", "900.1, false"})
        void mark_shouldBringAStun_nearHer(double distance, boolean stuns) {
            when(latana.getTarget()).thenReturn(player);

            assertThat(firstRound(distance, 49))
                    .containsExactly("resume", "pose", "18661 appears", "18660 attacks player by 10000000");
            assertThat(places.get(MARK_OF_THE_STUN)).isEqualTo(player.getLocation());
            passTo(8_010);

            diary.remove(3_000);
            final Map<Integer, List<String>> expected = new TreeMap<>(Map.of(8_010, List.of("18661 goes")));
            if (stuns) {
                expected.put(5_010, List.of("18660 casts 5716 at player"));
            }
            assertThat(diary).isEqualTo(expected);
        }

        @Test
        void rounds_shouldEnd_withoutThePlayer_andGoOnOnceSheSeesThemAgain() {
            when(player.getInstanceId()).thenReturn(0);
            passTo(10_000);
            assertThat(diary).isEmpty();

            when(player.getInstanceId()).thenReturn(RUN);
            passTo(15_000);
            assertThat(diary).isEmpty();
            see(latana, player);
            passTo(24_000);

            final List<String> round = List.of("resume", "pose", "18660 casts 5717 at player");
            assertThat(diary).isEqualTo(Map.of(18_000, round, 24_000, round));
        }

        @Test
        void rounds_shouldGoOn_onceThePlayerIsBackAndStrikesFromOutOfHerSight() {
            when(player.getInstanceId()).thenReturn(0);
            passTo(10_000);
            when(player.getInstanceId()).thenReturn(RUN);

            play.attack(player, latana, false);
            passTo(11_000);
            play.attack(player, latana, false);
            passTo(19_000);

            final List<String> round = List.of("resume", "pose", "18660 casts 5717 at player");
            assertThat(diary).isEqualTo(Map.of(13_000, round, 19_000, round));
        }

        @Test
        void mark_shouldBringNoStun_whenThePlayerHasLeft() {
            firstRound(500, 49);
            diary.clear();

            when(player.getInstanceId()).thenReturn(0);
            passTo(20_000);

            assertThat(diary).isEqualTo(Map.of(8_010, List.of("18661 goes")));
        }

        @Test
        void anger_shouldComeBelowThirtyPercent_onceInTwoMinutes() {
            strikeDownTo(300);
            assertThat(diary).isEmpty();

            strikeDownTo(299.9);
            strikeDownTo(200);
            assertThat(diary).isEqualTo(Map.of(0, List.of("18660 casts 5718 at player")));

            // Also when the one who has made her angry logs in anew.
            WorldLoopExtension.runInPass(() -> Lives.end(player));
            passTo(119_999);
            strikeDownTo(200);
            assertThat(angerSince(1)).isZero();
            passTo(120_000);
            strikeDownTo(200);
            assertThat(angerSince(1)).isOne();
        }

        private long angerSince(int millis) {
            return diary.entrySet().stream()
                    .filter(entry -> entry.getKey() >= millis)
                    .flatMap(entry -> entry.getValue().stream())
                    .filter("18660 casts 5718 at player"::equals)
                    .count();
        }

        @Test
        void lastBlow_shouldNotMakeHerAngry() {
            when(latana.isDead()).thenReturn(true);

            strikeDownTo(0);

            assertThat(diary).isEmpty();
        }

        private void strikeDownTo(double hp) {
            when(latana.getCurrentHp()).thenReturn(hp);
            play.attack(player, latana, false);
        }
    }

    @Nested
    class Ending {
        @ParameterizedTest(name = "begun by {0}, dead at {1}")
        @CsvSource({"SIGHT, 9000", "BLOW, 2000", "SIGHT, 28730"})
        void fight_shouldEndWithHerDeath(Meeting opening, int diesAt) {
            dice.percent = 49;
            final Attackable latana = latana();
            meet(opening, player, latana);
            passTo(diesAt);
            diary.clear();

            when(latana.isDead()).thenReturn(true);
            play.die(latana);
            see(latana, player);
            passTo(70_000);

            assertThat(diary.values().stream().flatMap(List::stream))
                    .contains("18603 goes", "18605 goes")
                    .allMatch(event -> event.endsWith(" goes"));
        }

        @ParameterizedTest(name = "by {0}")
        @EnumSource(Meeting.class)
        void latana_shouldBeginNoFight_onceDead(Meeting meeting) {
            final Attackable latana = latana();
            when(latana.isDead()).thenReturn(true);

            meet(meeting, player, latana);
            passTo(5_000);

            assertThat(diary).isEmpty();
        }

        @ParameterizedTest(name = "the film begun by {0} ends at {1}")
        @CsvSource({"SIGHT, 32240", "BLOW, 13010"})
        void camera_shouldGoWithTheOpeningFilm_afterALogout(Meeting opening, int goesAt) {
            meet(opening, player, latana());
            passTo(5_000);
            diary.clear();

            WorldLoopExtension.runInPass(() -> Lives.end(player));
            passTo(40_000);

            assertThat(diary).isEqualTo(Map.of(goesAt, List.of("18603 goes")));
        }

        @Test
        void camera_shouldGoWithTheFilmOfHerDeath_afterALogout() {
            when(run.getAllowed()).thenReturn(List.of(player));
            play.kill(player, latana());
            passTo(3_000);
            diary.clear();

            WorldLoopExtension.runInPass(() -> Lives.end(player));
            passTo(20_000);

            assertThat(diary).isEqualTo(Map.of(15_701, List.of("18604 goes")));
        }

        @Test
        void death_shouldHaveNoFilm_whenNobodyIsInTheGame() {
            when(run.getAllowed()).thenReturn(List.of());

            play.kill(player, latana());

            assertThat(diary).isEqualTo(Map.of(0, List.of("32512 appears")));
        }
    }

    @Test
    void death_shouldBeShownToTheFirstMember_andBringTheSupporter() {
        final Attackable latana = latana();
        final Player second = person();
        when(run.getAllowed()).thenReturn(List.of(player, second));

        play.kill(second, latana);
        passTo(15_701);

        assertThat(diary)
                .isEqualTo(Map.of(0, List.of("18604 appears", "32512 appears"), 15_701, List.of("18604 goes")));
        assertThat(places)
                .isEqualTo(Map.of(
                        CAMERA_OF_HER_DEATH,
                        new Location(105_974, -41_794, -1_784, 32_768),
                        SUPPORTER,
                        new Location(105_885, -41_685, -1_810)));
        assertThat(film)
                .containsExactlyEntriesOf(new TreeMap<>(Map.of(
                        1,
                        shot(CAMERA_OF_HER_DEATH, 450, 200, 3, 0, 10_000)
                                .turning(-15, 20)
                                .angled(1, 1),
                        101,
                        shot(CAMERA_OF_HER_DEATH, 350, 200, 5, 5_600, 10_000)
                                .turning(-15, 10)
                                .angled(1, 0),
                        5_701,
                        shot(CAMERA_OF_HER_DEATH, 360, 200, 5, 1_000, 2_000)
                                .turning(-15, 10)
                                .angled(1, 0))));
        verify(player, times(3)).tell(any(CameraMoved.class));
        verify(second, never()).tell(any(CameraMoved.class));
    }

    @Test
    void latana_shouldDieOfNoLethalBlow() throws Exception {
        final String mark = XPathFactory.newInstance()
                .newXPath()
                .evaluate(
                        "/list/npc[@id='18660']/status/@lethalable",
                        DocumentBuilderFactory.newInstance()
                                .newDocumentBuilder()
                                .parse(Path.of("data/stats/npcs/18600-18699.xml")
                                        .toFile()));

        assertThat(mark).isEqualTo("false");
    }
}
