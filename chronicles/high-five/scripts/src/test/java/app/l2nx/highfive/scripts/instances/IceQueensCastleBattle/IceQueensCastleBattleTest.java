/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.instances.IceQueensCastleBattle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.chat.view.TimerShown;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.FreyaHallShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.replication.view.EmitterSwitched;
import app.l2nx.highfive.script.Scene;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.instances.IceQueensCastleBattle.Run.Stage;
import app.l2nx.highfive.scripts.quests.Q10286_ReunionWithSirra.Q10286_ReunionWithSirra;
import app.l2nx.highfive.scripts.quests.warden.DungeonStage;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.random.RandomGenerator;
import java.util.stream.IntStream;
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
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

/** The course of the battle. What its monsters do is tested with {@link IceHall}, {@link FreyaSkills} and {@link Glakias}. */
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class IceQueensCastleBattleTest {
    private static final int JINIA_BEFORE_THE_CASTLE = 32_781;
    private static final int SIRRA = 32_762;
    private static final int ON_THE_THRONE = 29_177;
    private static final int AT_HER_SPELL = 29_178;
    private static final int JINIA = 18_850;
    private static final int KEGOR = 18_851;
    private static final int DOOR = 23_140_101;

    private static final int JINIAS_PRAYER = 6_288;
    private static final int KEGORS_COURAGE = 6_289;
    private static final int HOLY_BALL = 6_641;
    private static final int HOLY_STRIKE = 6_643;

    private static final Location IN_THE_HALL = new Location(114_694, -113_700, -11_200);
    private static final Location LAST_ENTRANCE = new Location(113_865, -112_276, -11_210);
    private static final Location MIDDLE = new Location(114_730, -114_805, -11_200);

    private static final Duration STEP = Duration.ofMillis(100);
    private static final Duration A_SECOND = Duration.ofSeconds(1);
    private static final Duration A_MINUTE = Duration.ofMinutes(1);
    private static final Duration UNTIL_THE_KILL_IS_TOLD = Duration.ofMillis(2_500);

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private enum Battle {
        EASY("enterEasy", 139, 29_179, 18_855, 25_699),
        HARD("enterHardcore", 144, 29_180, 18_856, 25_700);

        private final String link;
        private final int template;
        private final int freya;
        private final int knight;
        private final int glakias;

        Battle(String link, int template, int freya, int knight, int glakias) {
            this.link = link;
            this.template = template;
            this.freya = freya;
            this.knight = knight;
            this.glakias = glakias;
        }
    }

    private final ManualGameClock time = new ManualGameClock(WorldLoopExtension.WALL_START, ZoneOffset.UTC);
    private final IceHall hall = mock(IceHall.class);
    private final FreyaSkills skills = mock(FreyaSkills.class);
    private final Glakias glakias = mock(Glakias.class);
    private final Quests quests = mock(Quests.class);
    private final Movements movements = mock(Movements.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Casting casting = mock(Casting.class);
    private final Death death = mock(Death.class);
    private final Scenes scenes = mock(Scenes.class);
    private final Map<Player, Integer> steps = new HashMap<>();
    private final Set<Npc> untouchable = new HashSet<>();
    private final Set<Door> openDoors = new HashSet<>();
    private final List<Player> audience = new ArrayList<>();
    /** What was seen of the run since the door was opened, each with its second. */
    private final List<String> course = new ArrayList<>();

    private final List<Integer> emitters = new ArrayList<>();
    private final List<AutoCloseable> bindings = new ArrayList<>();
    private MockedStatic<Reentries> locks;
    private MockedStatic<Health> health;
    private DungeonStage stage;
    private Spawns spawns;
    private ScriptPlay play;
    private Battle battle;
    private Player leader;
    private Player mate;
    private Attackable sirra;
    private long openedAt;
    private int lastRaider;

    @BeforeEach
    void setUp() {
        final RandomGenerator dice = mock(RandomGenerator.class);
        when(dice.nextInt(anyInt())).thenAnswer(call -> call.<Integer>getArgument(0) - 1);
        when(dice.nextInt(anyInt(), anyInt())).thenAnswer(call -> call.<Integer>getArgument(1) - 1);
        bind(FixedClockBinding.bind(time, () -> dice));
        health = bind(mockStatic(Health.class));
        locks = bind(mockStatic(Reentries.class));
        locks.when(() -> Reentries.lockedNow(any())).thenReturn(List.of());
        locks.when(() -> Reentries.lockRunOf(any())).then(_ -> tell("locked"));
        final MockedStatic<Doors> doors = bind(mockStatic(Doors.class));
        doors.when(() -> Doors.open(any())).then(call -> {
            openDoors.add(call.getArgument(0));
            return tell("door opens");
        });
        doors.when(() -> Doors.close(any())).then(call -> {
            openDoors.remove(call.<Door>getArgument(0));
            return tell("door closes");
        });
        bind(mockStatic(Replication.class))
                .when(() -> Replication.tell(any(Iterable.class), any(ViewEvent.class)))
                .then(call -> hear(call.getArgument(1)));

        stage = bind(new DungeonStage());
        stage.group("general", SIRRA);
        spawns = stage.spawns();
        play = stage.play(new IceQueensCastleBattle(
                new CastleRuns(new Reflections()),
                hall,
                skills,
                glakias,
                quests,
                new Parties(),
                ScriptPlay.timers(),
                spawns,
                movements,
                ai,
                casting,
                death,
                scenes));
        stageTheServices();
        stageTheParts();
    }

    private void stageTheServices() {
        when(spawns.spawn(anyInt(), any(), anyInt(), eq(false), eq(true))).thenAnswer(call -> {
            final Attackable npc = stage.bring(call.getArgument(0), call.getArgument(2));
            when(npc.isInvul()).thenAnswer(_ -> untouchable.contains(npc));
            when(npc.isInsideRadius2D(any(ILocational.class), anyInt())).thenReturn(true);
            life(npc, 1_000);
            tell("comes " + npc.getId());
            return npc;
        });
        doAnswer(call -> {
                    final Npc npc = call.getArgument(0);
                    final int handle = npc.getObjectId();
                    // Nobody is found under it any more.
                    when(npc.getObjectId()).thenReturn(-handle);
                    return tell("goes " + npc.getId());
                })
                .when(spawns)
                .despawn(any());
        doAnswer(call -> untouchable.add(call.getArgument(0))).when(death).prevent(any());
        doAnswer(call -> untouchable.remove(call.<Npc>getArgument(0)))
                .when(death)
                .allow(any());
        when(casting.canCast(any(), any())).thenReturn(true);
        doAnswer(call -> {
                    final Npc npc = call.getArgument(0);
                    if (!isAHelper(npc) && !npc.isMoving()) {
                        tell("casts " + call.<SkillHolder>getArgument(1).getSkillId());
                    }
                    return !npc.isMoving();
                })
                .when(casting)
                .cast(any(), any(SkillHolder.class));
        final Scene film = mock(Scene.class);
        when(scenes.forPlayers(any())).thenAnswer(call -> {
            audience.clear();
            audience.addAll(call.<Collection<Player>>getArgument(0));
            return film;
        });
        doAnswer(call -> tell("film " + call.getArgument(0))).when(film).movie(any());
    }

    private static boolean isAHelper(Npc npc) {
        return (npc.getId() == JINIA) || (npc.getId() == KEGOR);
    }

    private void stageTheParts() {
        doAnswer(_ -> tell("hall begins")).when(hall).begin(any());
        doAnswer(_ -> tell("hall ends")).when(hall).clear(any());
        doAnswer(_ -> tell("statues above")).when(hall).wakeTheStatuesAbove(any());
        doAnswer(_ -> tell("hall roused")).when(hall).rouse(any());
        doAnswer(call -> tell("fights " + call.<Npc>getArgument(0).getId()))
                .when(glakias)
                .appear(any());
    }

    private Object tell(String what) {
        course.add("%.1f %s"
                .formatted((time.gameMillis() - openedAt) / 1_000.0, what)
                .replace(',', '.'));
        return null;
    }

    private Object hear(ViewEvent event) {
        switch (event) {
            case FreyaHallShown(boolean destroyed) -> tell(destroyed ? "hall destroyed" : "hall whole");
            case EmitterSwitched(int emitter, boolean on) -> emitters.add(on ? emitter : -emitter);
            case ScreenLineShown line -> tell("line " + nameOf(line));
            case TimerShown clock -> tell("clock " + clock.from());
            default -> throw new IllegalStateException("Nobody has to see " + event);
        }
        return null;
    }

    private static NpcStringId nameOf(ScreenLineShown line) {
        return Stream.of(
                        NpcStringId.BEGIN_STAGE_1,
                        NpcStringId.BEGIN_STAGE_2,
                        NpcStringId.BEGIN_STAGE_3,
                        NpcStringId.BEGIN_STAGE_4,
                        NpcStringId.FREYA_HAS_STARTED_TO_MOVE,
                        NpcStringId.STRONG_MAGIC_POWER_CAN_BE_FELT_FROM_SOMEWHERE,
                        NpcStringId
                                .MAGIC_POWER_SO_STRONG_THAT_IT_COULD_MAKE_YOU_LOSE_YOUR_MIND_CAN_BE_FELT_FROM_SOMEWHERE)
                .filter(name -> line.equals(ScreenLineShown.of(name, Duration.ofSeconds(6))))
                .findFirst()
                .orElseThrow();
    }

    private <T extends AutoCloseable> T bind(T binding) {
        bindings.add(binding);
        return binding;
    }

    @AfterEach
    void tearDown() throws Exception {
        for (AutoCloseable binding : bindings.reversed()) {
            binding.close();
        }
    }

    private static void life(Attackable npc, int of1000) {
        when(npc.getMaxHp()).thenReturn(1_000);
        when(npc.getCurrentHp()).thenReturn((double) of1000);
    }

    /** Every timer at its own time. */
    private void pass(Duration duration) {
        for (Duration left = duration; left.isPositive(); left = left.minus(STEP)) {
            time.advance(STEP);
            stage.pass(STEP);
        }
    }

    private void passUntil(double second) {
        pass(Duration.ofMillis(openedAt + Math.round(second * 1_000) - time.gameMillis()));
    }

    private Player person(String name) {
        final Player person = stage.player(name);
        when(person.getLevel()).thenReturn(82);
        final QuestProgress progress = mock(QuestProgress.class);
        when(progress.isAtStep(anyInt())).thenAnswer(call -> call.getArgument(0).equals(steps.get(person)));
        doAnswer(call -> steps.put(person, call.getArgument(0))).when(progress).advanceTo(anyInt());
        when(quests.of(person, Q10286_ReunionWithSirra.class)).thenReturn(progress);
        doAnswer(call -> person == leader ? hear(call.getArgument(0)) : null)
                .when(person)
                .tell(any(TimerShown.class));
        return person;
    }

    private List<Player> persons(int count) {
        return IntStream.range(0, count)
                .mapToObj(_ -> person("Raider " + ++lastRaider))
                .toList();
    }

    private void channel(List<Player> raiders) {
        final Party party = stage.party(
                raiders.getFirst(), raiders.subList(1, raiders.size()).toArray(Player[]::new));
        final CommandChannel channel = mock(CommandChannel.class);
        when(channel.isLeader(raiders.getFirst())).thenReturn(true);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(raiders))
                .when(channel)
                .collectMembers(any());
        when(party.isInCommandChannel()).thenReturn(true);
        when(party.getCommandChannel()).thenReturn(channel);
    }

    private void ask(Player player) {
        play.click(player, JINIA_BEFORE_THE_CASTLE, battle.link);
        pass(STEP);
    }

    private void enter(Battle chosen) {
        battle = chosen;
        final List<Player> raiders = persons(10);
        channel(raiders);
        leader = raiders.get(0);
        mate = raiders.get(1);
        ask(leader);
        sirra = stage.last(SIRRA);
        final Door door = mock(Door.class);
        when(door.isOpen()).thenAnswer(_ -> openDoors.contains(door));
        when(stage.dungeon().getDoor(DOOR)).thenReturn(door);
        doAnswer(call -> tell("closes in " + call.getArgument(0)))
                .when(stage.dungeon())
                .setDuration(anyInt());
    }

    private void openTheDoor() {
        openedAt = time.gameMillis();
        course.clear();
        play.click(leader, sirra, "openDoor");
    }

    private void comeTo(Battle chosen, Stage goal) {
        enter(chosen);
        openTheDoor();
        if (goal.compareTo(Stage.THRONE) >= 0) {
            passUntil(115.5);
        }
        if (goal.compareTo(Stage.KNIGHTS) >= 0) {
            strike(stage.last(ON_THE_THRONE), 19);
            pass(Duration.ofMillis(83_100));
        }
        if (goal.compareTo(Stage.GLAKIAS) >= 0) {
            slayKnights(10);
            pass(Duration.ofSeconds(7));
        }
        if (goal.compareTo(Stage.HERSELF) >= 0) {
            stage.kill(leader, stage.last(chosen.glakias));
            pass(Duration.ofMillis(81_500));
        }
        course.clear();
        clearInvocations(movements, ai, skills, hall);
    }

    private void strike(Attackable npc, int leaves) {
        life(npc, leaves);
        play.attack(leader, npc, false);
    }

    private void slayKnights(int count) {
        for (int i = 0; i < count; i++) {
            stage.kill(leader, stage.bring(battle.knight, stage.dungeon().getId()));
        }
    }

    private Attackable freya() {
        return stage.last(battle.freya);
    }

    private void callTheHelpers() {
        strike(freya(), 199);
        pass(Duration.ofSeconds(27));
    }

    private void win() {
        stage.dieUntold(freya());
        pass(UNTIL_THE_KILL_IS_TOLD);
    }

    private List<String> whatHappened() {
        return course.stream()
                .map(what -> what.substring(what.indexOf(' ') + 1))
                .toList();
    }

    private static SkillHolder skillOf(int id) {
        return argThat(holder -> (holder != null) && (holder.getSkillId() == id));
    }

    @Nested
    class TheEntry {
        @ParameterizedTest(name = "{0}")
        @EnumSource
        void raid_shouldEnterTheBattleItHasChosen(Battle chosen) {
            enter(chosen);

            assertThat(stage.templatesOfTheRuns()).containsExactly(chosen.template);
            assertThat(mate.getInstanceId()).isEqualTo(stage.dungeon().getId());
            verify(leader).teleToLocation(LAST_ENTRANCE, stage.dungeon().getId(), 0);
            verify(mate).teleToLocation(LAST_ENTRANCE, stage.dungeon().getId(), 0);
        }

        @ParameterizedTest(name = "{0} players: {1}")
        @CsvSource({"9, 0", "10, 1", "27, 1", "28, 0"})
        void raid_shouldHaveTenToTwentySevenPlayers(int players, int runs) {
            battle = Battle.EASY;
            final List<Player> raiders = persons(players);
            channel(raiders);

            ask(raiders.getFirst());

            assertThat(stage.templatesOfTheRuns()).hasSize(runs);
            verify(raiders.getFirst(), times(1 - runs))
                    .tell(MessageKey.YOU_CANNOT_ENTER_DUE_TO_THE_PARTY_HAVING_EXCEEDED_THE_LIMIT);
        }

        @Test
        void player_shouldBeRefused_whoLeadsNoCommandChannel() {
            battle = Battle.HARD;
            final Player alone = person("Alone");
            ask(alone);
            verify(alone).tell(MessageKey.YOU_ARE_NOT_CURRENTLY_IN_A_PARTY_SO_YOU_CANNOT_ENTER);

            final List<Player> raiders = persons(10);
            stage.party(raiders.getFirst(), raiders.get(1));
            ask(raiders.getFirst());
            verify(raiders.getFirst())
                    .tell(MessageKey.YOU_CANNOT_ENTER_BECAUSE_YOU_ARE_NOT_ASSOCIATED_WITH_THE_CURRENT_COMMAND_CHANNEL);

            channel(raiders);
            ask(raiders.get(1));
            verify(raiders.get(1)).tell(MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);
            assertThat(stage.templatesOfTheRuns()).isEmpty();
        }

        @Test
        void gameMaster_shouldEnterAlone() {
            battle = Battle.HARD;
            final Player master = person("Master");
            when(master.isGM()).thenReturn(true);

            ask(master);

            assertThat(stage.templatesOfTheRuns()).containsExactly(144);
        }

        @ParameterizedTest(name = "level {0}, {1} away, locked: {2}")
        @CsvSource({"81, 0, 0", "82, 1001, 0", "82, 0, 139", "82, 0, 144"})
        void raid_shouldStayOutside_withAMemberWhoMayNotEnter(int level, int distance, int locked) {
            for (Battle chosen : Battle.values()) {
                battle = chosen;
                final List<Player> raiders = persons(10);
                channel(raiders);
                final Player last = raiders.getLast();
                when(last.getLevel()).thenReturn(level);
                when(last.getX()).thenReturn(distance);
                locks.when(() -> Reentries.lockedNow(last)).thenReturn(locked == 0 ? List.of() : List.of(locked));

                ask(raiders.getFirst());
            }

            assertThat(stage.templatesOfTheRuns()).isEmpty();
        }

        @ParameterizedTest(name = "{0}")
        @EnumSource
        void whoComesBack_shouldStandInTheHall_onceSheFightsHerself(Stage now) {
            comeTo(Battle.EASY, now);
            final int run = stage.dungeon().getId();
            stage.put(mate, 0);
            clearInvocations(mate);

            ask(mate);

            verify(mate).teleToLocation(now == Stage.HERSELF ? IN_THE_HALL : LAST_ENTRANCE, run, 0);
            assertThat(stage.templatesOfTheRuns()).hasSize(1);
        }
    }

    @Nested
    class AtSirra {
        @ParameterizedTest(name = "{0}, {1}")
        @CsvSource({
            "EASY, ENTRANCE, 32762-easy.html",
            "EASY, THRONE, 32762-easyfight.html",
            "EASY, HERSELF, 32762-easyfight.html",
            "HARD, ENTRANCE, 32762-hard.html",
            "HARD, THRONE, 32762-hardfight.html",
            "HARD, HERSELF, 32762-hardfight.html"
        })
        void sirra_shouldSpeakByTheBattle_andByWhetherItHasBegun(Battle chosen, Stage now, String page) {
            comeTo(chosen, now);

            play.firstTalk(leader, sirra);

            assertThat(play.pagesOf(leader)).containsExactly(page);
        }

        @Test
        void sirra_shouldHaveOneLine_outsideOfTheCastle() {
            final Player visitor = person("Visitor");

            play.firstTalk(visitor, play.npc(SIRRA));

            assertThat(play.pagesOf(visitor)).containsExactly("32762.html");
        }

        @Test
        void sirra_shouldLeadInside() {
            comeTo(Battle.EASY, Stage.THRONE);

            play.click(mate, sirra, "portInside");

            final Location place =
                    new Location(114_694, -113_700, -11_200, 0, stage.dungeon().getId());
            verify(movements).teleportNear(mate, place);
        }

        @Test
        void door_shouldOpenOnce() {
            enter(Battle.EASY);
            openTheDoor();
            pass(Duration.ofSeconds(30));
            play.click(mate, sirra, "openDoor");
            passUntil(120);

            assertThat(whatHappened())
                    .containsOnlyOnce("door opens", "hall whole", "door closes", "film SC_BOSS_FREYA_OPENING");
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource({"EASY, 6", "HARD, 5"})
        void door_shouldLeadTheQuestOn_ofWhoIsAliveAndHasComeForIt(Battle chosen, int step) {
            enter(chosen);
            final Player dead = person("Dead");
            stage.put(dead, stage.dungeon().getId());
            when(dead.isDead()).thenReturn(true);
            steps.putAll(Map.of(leader, 5, mate, 4, dead, 5));

            openTheDoor();

            assertThat(steps).containsExactlyInAnyOrderEntriesOf(Map.of(leader, step, mate, 4, dead, 5));
        }
    }

    @Nested
    class TheCourse {
        @Test
        void easyBattle_shouldTakeItsCourse() {
            enter(Battle.EASY);
            openTheDoor();
            passUntil(165);
            strike(stage.last(ON_THE_THRONE), 19);
            passUntil(250);
            slayKnights(10);
            passUntil(260);
            stage.kill(leader, stage.last(25_699));
            passUntil(395);
            callTheHelpers();
            passUntil(430);
            win();
            passUntil(450);
            play.click(leader, stage.last(KEGOR), "killFreya");
            passUntil(600);

            assertThat(course)
                    .containsExactly(
                            "0.0 door opens",
                            "0.0 hall whole",
                            "60.0 door closes",
                            "60.0 film SC_BOSS_FREYA_OPENING",
                            "113.5 comes 29177",
                            "113.5 line BEGIN_STAGE_1",
                            "115.5 hall begins",
                            "163.5 casts 6274",
                            "163.5 line STRONG_MAGIC_POWER_CAN_BE_FELT_FROM_SOMEWHERE",
                            "163.5 hall roused",
                            "165.0 line FREYA_HAS_STARTED_TO_MOVE",
                            "165.0 hall ends",
                            "165.0 goes 29177",
                            "165.0 film SC_BOSS_FREYA_PHASECH_A",
                            "188.1 comes 29178",
                            "188.1 clock 60",
                            "248.1 hall begins",
                            "248.1 line BEGIN_STAGE_2",
                            "250.0 film SC_ICE_HEAVYKNIGHT_SPAWN",
                            "257.0 statues above",
                            "257.0 comes 25699",
                            "257.0 fights 25699",
                            "260.0 hall ends",
                            "260.0 clock 60",
                            "320.0 goes 29178",
                            "320.0 film SC_BOSS_FREYA_PHASECH_B",
                            "341.5 hall destroyed",
                            "341.5 comes 29179",
                            "341.5 hall begins",
                            "341.5 line BEGIN_STAGE_3",
                            "391.5 casts 6274",
                            "391.5 line STRONG_MAGIC_POWER_CAN_BE_FELT_FROM_SOMEWHERE",
                            "391.5 hall roused",
                            "395.0 film SC_BOSS_KEGOR_INTRUSION",
                            "422.0 line BEGIN_STAGE_4",
                            "422.0 comes 18850",
                            "422.0 comes 18851",
                            "430.0 locked",
                            "432.5 hall ends",
                            "432.5 film SC_BOSS_FREYA_ENDING_A",
                            "448.5 goes 18850",
                            "450.0 goes 18851",
                            "450.0 goes 29179",
                            "450.0 film SC_BOSS_FREYA_ENDING_B",
                            "508.5 hall whole",
                            "508.5 locked",
                            "508.5 closes in 300000");
            assertThat(audience).hasSize(10);
            verify(stage.dungeon()).setEmptyDestroyTime(0);
        }

        @Test
        void hardBattle_shouldHaveAClock_andHerBuffs() {
            comeTo(Battle.HARD, Stage.KNIGHTS);
            assertThat(time.gameMillis() - openedAt).isEqualTo(198_600);
            passUntil(200);
            slayKnights(10);
            passUntil(220);
            stage.kill(leader, stage.last(25_700));
            passUntil(333);

            assertThat(course)
                    .containsExactly(
                            "200.0 film SC_ICE_HEAVYKNIGHT_SPAWN",
                            "207.0 statues above",
                            "207.0 comes 25700",
                            "207.0 fights 25700",
                            "210.0 clock 348",
                            "220.0 hall ends",
                            "220.0 clock 60",
                            "280.0 goes 29178",
                            "280.0 film SC_BOSS_FREYA_PHASECH_B",
                            "301.5 hall destroyed",
                            "301.5 comes 29180",
                            "301.5 hall begins",
                            "301.5 line BEGIN_STAGE_3",
                            "301.5 casts 6285",
                            "316.5 casts 6284",
                            "331.5 casts 6284");
        }

        @Test
        void blessing_shouldWaitForTheEndOfHerCast() {
            comeTo(Battle.HARD, Stage.HERSELF);
            when(freya().isCastingNow()).thenReturn(true);
            pass(Duration.ofSeconds(17));
            assertThat(whatHappened()).doesNotContain("casts 6284");

            when(freya().isCastingNow()).thenReturn(false);
            pass(A_SECOND);
            assertThat(whatHappened()).containsOnlyOnce("casts 6284");
            pass(Duration.ofSeconds(15));

            assertThat(whatHappened()).filteredOn("casts 6284"::equals).hasSize(2);
        }

        @Test
        void blessing_shouldBeTriedAgain_whenSheWalksAtItsTime() {
            comeTo(Battle.HARD, Stage.HERSELF);
            when(freya().isMoving()).thenReturn(true);
            pass(Duration.ofSeconds(17));
            when(freya().isMoving()).thenReturn(false);

            pass(A_SECOND);

            assertThat(whatHappened()).containsOnlyOnce("casts 6284");
        }

        @Test
        void blessing_shouldFollowTheEndOfHerCastAtOnce() {
            comeTo(Battle.HARD, Stage.HERSELF);
            when(freya().isCastingNow()).thenReturn(true);
            pass(Duration.ofSeconds(17));
            when(freya().isCastingNow()).thenReturn(false);

            play.finishCast(freya(), mock(Skill.class));
            play.finishCast(freya(), mock(Skill.class));

            assertThat(whatHappened()).containsOnlyOnce("casts 6284");
        }

        @Test
        void hardSecondAct_shouldBeginWithTheClock() {
            comeTo(Battle.HARD, Stage.THRONE);
            strike(stage.last(ON_THE_THRONE), 19);
            course.clear();
            pass(Duration.ofMillis(83_100));

            assertThat(whatHappened())
                    .containsExactly("comes 29178", "clock 60", "hall begins", "line BEGIN_STAGE_2", "clock 360");
        }

        @Test
        void hall_shouldSwitchItsEmitters() {
            comeTo(Battle.EASY, Stage.HERSELF);

            final List<Integer> all =
                    List.of(23_140_202, 23_140_204, 23_140_206, 23_140_208, 23_140_212, 23_140_214, 23_140_216);
            assertThat(emitters.subList(0, 7))
                    .isEqualTo(all.stream().map(emitter -> -emitter).toList());
            assertThat(emitters.subList(7, 14)).isEqualTo(all);
        }

        @Test
        void twoRuns_shouldGoOnSideBySide() {
            comeTo(Battle.EASY, Stage.THRONE);
            final Attackable first = stage.last(ON_THE_THRONE);
            comeTo(Battle.HARD, Stage.THRONE);
            clearInvocations(hall);

            strike(first, 19);
            pass(Duration.ofMillis(23_100));

            verify(hall, times(1)).clear(any());
            assertThat(stage.last(AT_HER_SPELL).getInstanceId()).isEqualTo(first.getInstanceId());
            pass(A_MINUTE);
            assertThat(whatHappened()).contains("line BEGIN_STAGE_2").doesNotContain("clock 360");
        }
    }

    @Nested
    class TheFirstAct {
        @BeforeEach
        void begin() {
            comeTo(Battle.EASY, Stage.THRONE);
        }

        @Test
        void freya_shouldNotBeKilled_andAnswerBlows() {
            final Attackable freya = stage.last(ON_THE_THRONE);
            strike(freya, 20);

            verify(death).survive(freya);
            verify(skills).answer(argThat(blow -> blow.npc() == freya));
            assertThat(whatHappened()).doesNotContain("hall ends");
        }

        @ParameterizedTest(name = "by a slain knight: {0}")
        @ValueSource(booleans = {true, false})
        void freya_shouldLeaveTheThroneOnce(boolean byAKnight) {
            final Attackable freya = stage.last(ON_THE_THRONE);

            if (byAKnight) {
                slayKnights(2);
            }
            strike(freya, 900);
            strike(freya, 900);

            verify(movements).runTo(freya, MIDDLE);
            assertThat(whatHappened()).containsExactly("line FREYA_HAS_STARTED_TO_MOVE");
        }

        @Test
        void freya_shouldStayWhereSheFights() {
            final Attackable freya = stage.last(ON_THE_THRONE);
            when(freya.isInCombat()).thenReturn(true);

            strike(freya, 900);

            verify(movements, never()).runTo(any(), any());
            assertThat(course).isEmpty();
        }

        @Test
        void act_shouldEndOnce() {
            final Attackable freya = stage.last(ON_THE_THRONE);
            strike(freya, 19);
            strike(freya, 19);
            pass(Duration.ofMinutes(1));

            assertThat(whatHappened())
                    .containsExactly(
                            "line FREYA_HAS_STARTED_TO_MOVE",
                            "hall ends",
                            "goes 29177",
                            "film SC_BOSS_FREYA_PHASECH_A",
                            "comes 29178",
                            "clock 60");
            verifyNoInteractions(skills);
        }

        @Test
        void freyaAtHerSpell_shouldStandThereUntouched() {
            strike(stage.last(ON_THE_THRONE), 19);
            pass(Duration.ofMillis(23_100));

            final Attackable freya = stage.last(AT_HER_SPELL);
            assertThat(untouchable).containsExactly(freya);
            verify(ai).pause(freya);
            verify(ai).letWander(freya, false);
        }
    }

    @Nested
    class TheSecondAct {
        @Test
        void tenthKnight_shouldBringGlakias_andNoneBefore() {
            comeTo(Battle.EASY, Stage.KNIGHTS);

            slayKnights(9);
            pass(Duration.ofSeconds(10));
            assertThat(course).isEmpty();
            slayKnights(3);
            pass(Duration.ofSeconds(10));

            assertThat(whatHappened())
                    .containsExactly("film SC_ICE_HEAVYKNIGHT_SPAWN", "statues above", "comes 25699", "fights 25699");
        }

        @Test
        void audience_shouldBeProtectedForTheFilm() {
            comeTo(Battle.EASY, Stage.KNIGHTS);
            slayKnights(10);
            verify(death).protect(leader);
            verify(death).protect(mate);
            pass(Duration.ofSeconds(7).minus(STEP));
            verify(death, never()).unprotect(any());

            pass(STEP);

            verify(death).unprotect(leader);
            verify(death).unprotect(mate);
        }

        @Test
        void knight_shouldNotCount_betweenTheActs() {
            comeTo(Battle.EASY, Stage.THRONE);
            strike(stage.last(ON_THE_THRONE), 19);
            pass(Duration.ofSeconds(30));
            slayKnights(5);
            pass(A_MINUTE);

            slayKnights(9);

            assertThat(whatHappened()).doesNotContain("film SC_ICE_HEAVYKNIGHT_SPAWN");
        }

        @ParameterizedTest(name = "with Glakias: {0}")
        @ValueSource(booleans = {true, false})
        void hardBattle_shouldBeLost_whenTheTimeIsUp(boolean glakiasHasCome) {
            comeTo(Battle.HARD, glakiasHasCome ? Stage.GLAKIAS : Stage.KNIGHTS);
            passUntil(198.5 + 360);
            assertThat(whatHappened()).doesNotContain("film SC_BOSS_FREYA_DEFEAT");
            course.clear();
            pass(STEP);
            assertThat(whatHappened()).containsExactly("film SC_BOSS_FREYA_DEFEAT");

            slayKnights(10);
            if (glakiasHasCome) {
                stage.kill(leader, stage.last(25_700));
            }
            pass(Duration.ofSeconds(22).minus(STEP));
            assertThat(course).hasSize(1);
            pass(Duration.ofMinutes(2));

            assertThat(whatHappened()).containsExactly("film SC_BOSS_FREYA_DEFEAT", "locked", "closes in 300000");
        }

        @Test
        void clock_shouldStop_whenGlakiasHasFallen() {
            comeTo(Battle.HARD, Stage.GLAKIAS);
            stage.kill(leader, stage.last(25_700));
            pass(Duration.ofMinutes(7));

            assertThat(whatHappened()).doesNotContain("film SC_BOSS_FREYA_DEFEAT");
        }

        @Test
        void hardBattle_shouldGoOn_whenGlakiasFallsInTheLastSecond() {
            comeTo(Battle.HARD, Stage.GLAKIAS);
            final Attackable captain = stage.last(25_700);
            passUntil(198.5 + 359);
            course.clear();

            stage.dieUntold(captain);
            pass(UNTIL_THE_KILL_IS_TOLD);
            assertThat(course).isEmpty();
            play.kill(leader, captain);
            pass(Duration.ofMillis(81_500));

            assertThat(whatHappened())
                    .startsWith("hall ends", "clock 60", "goes 29178", "film SC_BOSS_FREYA_PHASECH_B")
                    .contains("comes 29180")
                    .doesNotContain("film SC_BOSS_FREYA_DEFEAT");
        }
    }

    @Nested
    class TheBlizzard {
        /** Four in a run: those of the throne are missing later. */
        @Test
        void strongBlizzard_shouldTakeItsPlaceFourTimesInARun() {
            comeTo(Battle.HARD, Stage.THRONE);
            final Attackable onTheThrone = stage.last(ON_THE_THRONE);
            life(onTheThrone, 800);
            passUntil(163.5);
            assertThat(casts()).containsExactly("6275");
            life(onTheThrone, 799);
            pass(Duration.ofSeconds(40));
            pass(Duration.ofSeconds(40));
            assertThat(casts()).containsExactly("6275", "6697", "6275");
            life(onTheThrone, 590);
            pass(Duration.ofSeconds(40));
            assertThat(casts()).containsExactly("6275", "6697", "6275", "6697");

            course.clear();
            strike(onTheThrone, 19);
            pass(Duration.ofMillis(83_100));
            slayKnights(10);
            pass(Duration.ofSeconds(7));
            stage.kill(leader, stage.last(25_700));
            pass(Duration.ofMillis(81_500));
            course.clear();
            life(freya(), 390);
            pass(Duration.ofSeconds(50));
            life(freya(), 190);
            pass(Duration.ofSeconds(40));
            pass(Duration.ofSeconds(40));

            assertThat(casts()).containsExactly("6697", "6697", "6275");
        }

        private List<String> casts() {
            return whatHappened().stream()
                    .filter(what -> what.startsWith("casts ") && !what.equals("casts 6284"))
                    .map(what -> what.substring("casts ".length()))
                    .toList();
        }

        @Test
        void easyBattle_shouldHaveNoStrongBlizzard() {
            comeTo(Battle.EASY, Stage.THRONE);
            life(stage.last(ON_THE_THRONE), 100);

            pass(Duration.ofSeconds(108));

            assertThat(casts()).containsExactly("6274", "6274");
        }

        @ParameterizedTest(name = "the act is over meanwhile: {0}")
        @ValueSource(booleans = {true, false})
        void strongBlizzard_shouldTakeTheMana_alsoWhenTheActIsOver(boolean isOver) {
            comeTo(Battle.HARD, Stage.THRONE);
            life(stage.last(ON_THE_THRONE), 700);
            passUntil(163.5);
            if (isOver) {
                strike(stage.last(ON_THE_THRONE), 19);
            }
            pass(Duration.ofSeconds(7).minus(STEP));
            health.verifyNoInteractions();

            pass(STEP);

            health.verify(() -> Health.setMp(leader, 0));
            health.verify(() -> Health.setMp(mate, 0));
        }

        /** On her way she begins no cast. */
        @Test
        void blizzard_shouldNeitherBeToldNorCount_whenSheDoesNotCastIt() {
            comeTo(Battle.HARD, Stage.THRONE);
            final Attackable onTheThrone = stage.last(ON_THE_THRONE);
            life(onTheThrone, 700);
            when(onTheThrone.isMoving()).thenReturn(true);
            course.clear();

            passUntil(163.5);
            pass(Duration.ofSeconds(7));
            assertThat(whatHappened())
                    .contains("hall roused")
                    .noneMatch(what -> what.startsWith("line ") || what.startsWith("casts "));
            health.verifyNoInteractions();

            when(onTheThrone.isMoving()).thenReturn(false);
            for (int blizzard = 0; blizzard < 2; blizzard++) {
                pass(Duration.ofSeconds(40));
            }
            assertThat(casts()).startsWith("6697");
        }

        @Test
        void blizzard_shouldBeSkipped_whileNothingHurtsHer_andTheHallBeRousedAllTheSame() {
            comeTo(Battle.EASY, Stage.HERSELF);
            pass(Duration.ofSeconds(30));
            strike(freya(), 199);
            course.clear();
            pass(Duration.ofSeconds(20));
            assertThat(whatHappened()).containsExactly("hall roused");

            pass(A_MINUTE);

            assertThat(casts()).containsExactly("6274");
        }
    }

    @Nested
    class TheThirdAct {
        @Test
        void freya_shouldLeaveTheThroneByHerself() {
            comeTo(Battle.EASY, Stage.HERSELF);
            pass(Duration.ofSeconds(10).minus(STEP));
            verify(movements, never()).runTo(any(), any());

            pass(STEP);
            strike(freya(), 900);

            verify(movements).runTo(freya(), MIDDLE);
            assertThat(course).isEmpty();
            verify(skills).answer(argThat(blow -> blow.npc() == freya()));
        }

        @Test
        void freya_shouldLeaveTheThroneWithTheFirstBlow() {
            comeTo(Battle.EASY, Stage.HERSELF);

            strike(freya(), 900);
            pass(Duration.ofSeconds(20));

            verify(movements).runTo(freya(), MIDDLE);
        }

        @Test
        void helpers_shouldCome_onceShyOfAFifthOfHerHealth() {
            comeTo(Battle.EASY, Stage.HERSELF);
            strike(freya(), 200);
            assertThat(course).isEmpty();

            strike(freya(), 199);
            strike(freya(), 198);
            assertThat(whatHappened()).containsExactly("film SC_BOSS_KEGOR_INTRUSION");
            assertThat(untouchable).contains(freya());
            verify(ai).pause(freya());
            pass(Duration.ofSeconds(27).minus(STEP));
            verify(ai, never()).resume(any());
            pass(STEP);

            verify(ai).resume(freya());
            assertThat(untouchable).doesNotContain(freya()).contains(stage.last(JINIA), stage.last(KEGOR));
            verify(movements).run(stage.last(JINIA));
            verify(ai).neverReturn(stage.last(KEGOR));
            strike(freya(), 100);
            pass(Duration.ofSeconds(30));
            assertThat(whatHappened()).containsOnlyOnce("film SC_BOSS_KEGOR_INTRUSION", "comes 18850");
        }

        @Test
        void audience_shouldBeProtectedForTheFilm_alsoWhoHasLeftTheRun() {
            comeTo(Battle.EASY, Stage.HERSELF);
            clearInvocations(death);
            strike(freya(), 199);
            verify(death).protect(leader);
            verify(death).protect(mate);
            stage.put(mate, 0);
            pass(Duration.ofSeconds(27).minus(STEP));
            verify(death, never()).unprotect(any());

            pass(STEP);

            verify(death).unprotect(leader);
            verify(death).unprotect(mate);
        }

        @Test
        void helpers_shouldStrikeHerAndSupportTheRaid() {
            comeTo(Battle.EASY, Stage.HERSELF);
            callTheHelpers();
            final Attackable freya = freya();
            final Attackable jinia = stage.last(JINIA);
            final Attackable kegor = stage.last(KEGOR);
            when(kegor.isInsideRadius2D(freya, 100)).thenReturn(false);

            pass(A_SECOND);
            verify(casting).cast(eq(jinia), skillOf(JINIAS_PRAYER));
            verify(casting).cast(eq(kegor), skillOf(KEGORS_COURAGE));
            pass(Duration.ofSeconds(4));
            verify(casting).cast(eq(jinia), eq(freya), skillOf(HOLY_BALL));
            verify(movements).follow(kegor, freya);
            when(kegor.isInsideRadius2D(freya, 100)).thenReturn(true);
            pass(Duration.ofSeconds(5));
            verify(casting).cast(eq(kegor), eq(freya), skillOf(HOLY_STRIKE));
            when(casting.canCast(eq(jinia), any())).thenReturn(false);
            pass(Duration.ofSeconds(15));
            verify(casting).cast(eq(jinia), eq(freya), skillOf(HOLY_BALL));
            when(casting.canCast(eq(jinia), any())).thenReturn(true);
            pass(Duration.ofSeconds(5));

            verify(casting, times(2)).cast(eq(jinia), eq(freya), skillOf(HOLY_BALL));
            verify(casting, times(2)).cast(eq(jinia), skillOf(JINIAS_PRAYER));
            verify(casting, times(2)).cast(eq(kegor), skillOf(KEGORS_COURAGE));
            verify(movements, times(1)).follow(any(), any());
        }
    }

    @Nested
    class HerDeath {
        @BeforeEach
        void begin() {
            comeTo(Battle.EASY, Stage.HERSELF);
        }

        /** Jinia and Kegor fight her too. */
        @Test
        void death_shouldLockTheRunAtOnce_whoeverStruckLast() {
            callTheHelpers();
            course.clear();

            stage.dieUntold(freya());
            assertThat(whatHappened()).containsExactly("locked");
            pass(UNTIL_THE_KILL_IS_TOLD.minus(STEP));
            assertThat(course).hasSize(1);
            pass(STEP);

            assertThat(whatHappened()).containsExactly("locked", "hall ends", "film SC_BOSS_FREYA_ENDING_A");
            verify(death).keepTheBody(freya());
            clearInvocations(casting);
            pass(A_MINUTE);
            verifyNoInteractions(casting);
        }

        /** One blow from above a fifth of her health. */
        @Test
        void death_shouldBringNoHelpersAnyMore() {
            stage.dieUntold(freya());
            strike(freya(), 0);
            pass(Duration.ofMinutes(4));

            assertThat(whatHappened()).containsExactly("locked", "hall ends", "film SC_BOSS_FREYA_ENDING_A");
            verify(skills, never()).answer(any());
            course.clear();
            pass(Duration.ofMinutes(2));
            assertThat(whatHappened()).containsExactly("goes 29179", "hall whole", "locked", "closes in 300000");
        }

        @Test
        void kegor_shouldSayNothing_beforeSheIsDead_andJiniaNever() {
            callTheHelpers();
            final Attackable kegor = stage.last(KEGOR);
            course.clear();

            play.firstTalk(leader, kegor);
            play.click(leader, kegor, "killFreya");
            play.firstTalk(leader, stage.last(JINIA));

            assertThat(play.pagesOf(leader)).isEmpty();
            assertThat(course).isEmpty();
        }

        @Test
        void kegor_shouldSpeakWhenTheActIsOver() {
            callTheHelpers();
            win();
            final Attackable kegor = stage.last(KEGOR);

            play.firstTalk(leader, kegor);
            play.click(leader, kegor, "18851-01.html");

            assertThat(play.pagesOf(leader)).containsExactly("18851.html", "18851-01.html");
        }

        @Test
        void kegorAndHerBody_shouldTakeTheirPlaces_afterTheFilm() {
            callTheHelpers();
            win();
            pass(Duration.ofSeconds(16).minus(STEP));
            verify(movements, never()).teleport(any(), any());

            pass(STEP);

            verify(movements).teleport(freya(), new Location(114_767, -114_795, -11_200));
            verify(movements).teleport(stage.last(KEGOR), new Location(114_659, -114_796, -11_205));
        }

        @Test
        void farewell_shouldEndTheRun_alsoDuringTheFilm() {
            callTheHelpers();
            win();
            steps.putAll(Map.of(leader, 6, mate, 6));
            course.clear();

            play.click(leader, stage.last(KEGOR), "killFreya");
            pass(Duration.ofMinutes(6));

            assertThat(steps).containsExactlyInAnyOrderEntriesOf(Map.of(leader, 7, mate, 6));
            assertThat(whatHappened())
                    .containsExactly(
                            "goes 18851",
                            "goes 29179",
                            "film SC_BOSS_FREYA_ENDING_B",
                            "goes 18850",
                            "hall whole",
                            "locked",
                            "closes in 300000");
            verify(movements, never()).teleport(any(), any());
        }

        @Test
        void run_shouldCloseAfterFiveMinutes_whenNobodySpeaksToKegor() {
            callTheHelpers();
            win();
            course.clear();
            pass(Duration.ofMinutes(5).minus(STEP));
            assertThat(whatHappened()).containsExactly("goes 18850");

            pass(STEP);

            assertThat(whatHappened())
                    .containsExactly("goes 18850", "goes 29179", "hall whole", "locked", "closes in 300000");
        }

        /** As a game master can bring her. */
        @Test
        void anotherFreya_shouldOnlyLockTheRun() {
            comeTo(Battle.EASY, Stage.KNIGHTS);
            course.clear();
            final Attackable stray = stage.bring(29_179, stage.dungeon().getId());

            stage.dieUntold(stray);
            pass(Duration.ofSeconds(10));

            assertThat(whatHappened()).containsExactly("locked");
        }
    }
}
