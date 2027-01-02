/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.bosses.Valakas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeast;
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

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.enums.player.MountType;
import app.l2nx.highfive.entity.zone.type.BossZone;
import app.l2nx.highfive.entity.zone.type.NoRestartZone;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.view.CameraMoved;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.message.view.MusicPlayed;
import app.l2nx.highfive.mount.Mounts;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.raidboss.BossStatus;
import app.l2nx.highfive.raidboss.RaidBossSettings;
import app.l2nx.highfive.rank.Ranks;
import app.l2nx.highfive.script.CharacterValue;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.ai.bosses.StagedBosses;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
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
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.RAID_BOSS")
class ValakasTest {
    private static final int VALAKAS = 29_028;
    private static final int KLEIN = 31_540;
    private static final int HEART_OF_VOLCANO = 31_385;
    private static final int CUBE = 31_759;
    private static final int FLOATING_STONE = 7_267;
    private static final int LAIR = 12_010;
    private static final int GROUND = 13_010;
    private static final int MOST = 200;

    private static final Location FAR_PLACE = new Location(-105_200, -253_104, -15_264);
    private static final Location HIDING_PLACE = new Location(220_963, -104_895, -1_620);
    private static final Location MIDDLE = new Location(212_852, -114_842, -1_632);
    private static final Location THROWN_OUT = new Location(150_037, -57_255, -2_976);
    private static final Location WHERE_HE_STOOD = new Location(213_000, -115_000, -1_632, 123);

    private static final int RECOVERY = 4_691;
    private static final int LAVA_SKIN = 4_680;
    private static final int HINDER_STRIDER = 4_258;
    private static final int FIRST_BREATH = 4_683;
    private static final int FAR_BREATH = 4_684;

    private static final Duration GATHERING = Duration.ofMinutes(30);
    private static final Duration FILM = Duration.ofSeconds(26);
    private static final Duration A_MINUTE = Duration.ofMinutes(1);
    private static final Duration A_SECOND = Duration.ofSeconds(1);
    private static final Duration A_TURN = Duration.ofSeconds(2);

    private static final CharacterValue MAY_ENTER = CharacterValue.named("Valakas", "mayEnter");

    /** Kept over all tests: a constant of the script remembers the skill it has found once. */
    private static final Map<Integer, Skill> SKILLS = new HashMap<>();

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final StagedBosses bosses = new StagedBosses(() -> this.play);
    private final Spawns spawns = mock(Spawns.class);
    private final Movements movements = mock(Movements.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Casting casting = mock(Casting.class);
    private final Death death = mock(Death.class);
    private final Neighbours neighbours = mock(Neighbours.class);
    private final Bag bag = new Bag();
    private final BossZone lair = mock(BossZone.class);
    private final NoRestartZone ground = mock(NoRestartZone.class);
    private final ManualGameClock time = new ManualGameClock(WorldLoopExtension.WALL_START, ZoneOffset.UTC);
    private final Dice dice = new Dice();

    private final List<Player> inside = new ArrayList<>();
    private final Set<Npc> untouchable = new HashSet<>();
    private final List<Playable> inView = new ArrayList<>();
    private final List<Attackable> cubes = new ArrayList<>();
    private final List<Location> placesOfTheCubes = new ArrayList<>();
    private final List<ViewEvent> told = new ArrayList<>();
    private final Set<Integer> open = new HashSet<>();
    private final List<AutoCloseable> bindings = new ArrayList<>();
    private ChangedSetting<RaidBossSettings> settings;
    private int near;
    private MockedStatic<World> world;
    private MockedStatic<Mounts> mounts;
    private MockedStatic<Ranks> ranks;
    private MockedStatic<Health> health;
    private ScriptPlay play;
    private Player hero;
    private int lastHandle;

    /** The highest number each time, unless the test says what comes up under this bound: every chance is missed. */
    private static final class Dice implements RandomGenerator {
        private final Map<Integer, Integer> next = new HashMap<>();
        private boolean lowest;

        @Override
        public int nextInt(int bound) {
            return next.getOrDefault(bound, bound - 1);
        }

        @Override
        public int nextInt(int from, int bound) {
            return bound - 1;
        }

        @Override
        public long nextLong(long from, long bound) {
            return lowest ? from : bound - 1;
        }

        @Override
        public long nextLong() {
            throw new IllegalStateException("No number without a bound");
        }
    }

    @BeforeEach
    void setUp() {
        bindings.add(FixedClockBinding.bind(time, () -> dice));
        settings = bound(ChangedSetting.of(
                GameSettings.RAID_BOSS,
                "valakas.gathering=30m",
                "valakas.respawn=120h",
                "valakas.respawn-spread=24h",
                "valakas.greets-heroes=true"));
        stageTheLair();
        stageTheWorld();
        stageTheServices();
        bosses.whenOneComes = valakas -> {
            when(valakas.isInvul()).thenAnswer(_ -> untouchable.contains(valakas));
            when(valakas.isInSurroundingRegion(any())).thenAnswer(call -> inView.contains(call.getArgument(0)));
            life(valakas, 1_000);
        };

        play = new ScriptPlay(new Valakas(
                bosses.service, ScriptPlay.timers(), spawns, movements, ai, casting, death, neighbours, bag));
        hero = person();
        inside.add(hero);
    }

    private void stageTheLair() {
        final ZoneManager manager = mock(ZoneManager.class);
        when(manager.getZoneById(LAIR, BossZone.class)).thenReturn(lair);
        when(manager.getZoneById(GROUND, NoRestartZone.class)).thenReturn(ground);
        bound(mockStatic(ZoneManager.class)).when(ZoneManager::getInstance).thenReturn(manager);
        when(lair.getPlayersInside()).thenAnswer(_ -> List.copyOf(inside));
        when(lair.getPlayerCount()).thenAnswer(_ -> inside.size());
        when(lair.isInsideZone(any(Creature.class))).thenAnswer(call -> inside.contains(call.<Creature>getArgument(0)));
        doAnswer(call -> told.add(call.getArgument(0))).when(lair).tell(any());
        when(ground.isCharacterInZone(any())).thenReturn(true);

        final Map<Door, Integer> ids = new HashMap<>();
        final MockedStatic<Doors> doors = bound(mockStatic(Doors.class));
        doors.when(() -> Doors.get(anyInt())).thenAnswer(call -> {
            final Door door = mock(Door.class);
            ids.put(door, call.getArgument(0));
            return door;
        });
        doors.when(() -> Doors.open(any())).then(call -> open.add(ids.get(call.<Door>getArgument(0))));
    }

    private void stageTheWorld() {
        world = bound(mockStatic(World.class));
        mounts = bound(mockStatic(Mounts.class));
        ranks = bound(mockStatic(Ranks.class));
        health = bound(mockStatic(Health.class));
        final SkillData skills = mock(SkillData.class);
        when(skills.getSkill(anyInt(), anyInt()))
                .thenAnswer(call -> SKILLS.computeIfAbsent(call.getArgument(0), ValakasTest::skill));
        bound(mockStatic(SkillData.class)).when(SkillData::getInstance).thenReturn(skills);
        doAnswer(call -> {
                    inView.forEach(call.<Consumer<Playable>>getArgument(3));
                    return null;
                })
                .when(neighbours)
                .forEach(any(), anyInt(), eq(Playable.class), any());
        doAnswer(call -> {
                    Collections.nCopies(near, hero).forEach(call.<Consumer<Player>>getArgument(3));
                    return null;
                })
                .when(neighbours)
                .forEach(any(), eq(1_200), eq(Player.class), any());
    }

    private void stageTheServices() {
        when(spawns.spawn(eq(CUBE), any())).thenAnswer(call -> {
            final Attackable cube = play.npc(CUBE);
            Lives.begin(cube);
            cubes.add(cube);
            placesOfTheCubes.add(call.getArgument(1));
            return cube;
        });
        doAnswer(call -> cubes.remove(call.<Attackable>getArgument(0)))
                .when(spawns)
                .despawn(any());
        doAnswer(call -> untouchable.add(call.getArgument(0))).when(death).prevent(any());
        doAnswer(call -> untouchable.remove(call.<Npc>getArgument(0)))
                .when(death)
                .allow(any());
        when(bosses.service.storedPlace(VALAKAS)).thenReturn(WHERE_HE_STOOD);
    }

    private static Skill skill(int id) {
        final Skill skill = mock(Skill.class);
        when(skill.getCastRange()).thenReturn(id == FAR_BREATH ? 900 : 50);
        return skill;
    }

    private <T extends AutoCloseable> T bound(T binding) {
        bindings.add(binding);
        return binding;
    }

    @AfterEach
    void tearDown() throws Exception {
        play.close();
        for (AutoCloseable binding : bindings.reversed()) {
            binding.close();
        }
    }

    private Player person() {
        final Player player = handled(play.player());
        WorldLoopExtension.runInPass(() -> Lives.begin(player));
        return player;
    }

    private <T extends Playable> T handled(T playable) {
        final int handle = ++lastHandle;
        when(playable.getObjectId()).thenReturn(handle);
        world.when(() -> World.findObject(handle)).thenReturn(playable);
        return playable;
    }

    /** Somebody he can see from now on. */
    private <T extends Playable> T seen(T playable) {
        inView.add(playable);
        return playable;
    }

    private Attackable valakas() {
        return bosses.came.getLast();
    }

    private static void life(Attackable npc, int of1000) {
        when(npc.getMaxHp()).thenReturn(1_000);
        when(npc.getCurrentHp()).thenReturn((double) of1000);
    }

    /** Every timer at its own time: one leap would run a repeated one once. */
    private void pass(Duration duration) {
        for (Duration left = duration; left.isPositive(); left = left.minus(A_TURN)) {
            leap(left.compareTo(A_TURN) < 0 ? left : A_TURN);
        }
    }

    private void leap(Duration duration) {
        time.advance(duration);
        play.pass(duration);
    }

    private void startWith(BossStatus status) {
        bosses.status = status;
        play.start();
    }

    private void askKlein(Player player) {
        bag.with(FLOATING_STONE, 1);
        play.click(player, KLEIN, "ENTER");
    }

    private void enter(Player player) {
        askKlein(player);
        play.click(player, HEART_OF_VOLCANO, "ENTER_LAIR");
    }

    private static long mayEnter(Player player) {
        return WorldLoopExtension.callInPass(() -> MAY_ENTER.of(player));
    }

    private void crowd(int players) {
        inside.clear();
        inside.addAll(Collections.nCopies(players, hero));
    }

    private void reachTheFight() {
        play.start();
        enter(hero);
        pass(GATHERING.plus(FILM));
        assertThat(bosses.status).isEqualTo(BossStatus.IN_FIGHT);
        clearInvocations(movements, casting, ai, lair);
        told.clear();
    }

    private void slay() {
        when(valakas().isDead()).thenReturn(true);
        play.die(valakas());
    }

    private static SkillHolder skillOf(int id) {
        return argThat(holder -> (holder != null) && (holder.getSkillId() == id));
    }

    /** Since it was asked the last time. */
    private List<Integer> castAt(Creature target) {
        final ArgumentCaptor<SkillHolder> skills = ArgumentCaptor.forClass(SkillHolder.class);
        verify(casting, atLeast(0)).cast(any(), eq(target), skills.capture());
        final List<Integer> ids =
                skills.getAllValues().stream().map(SkillHolder::getSkillId).toList();
        clearInvocations(casting);
        return ids;
    }

    /** The pictures of a film that come after one another, each at its time and not before. */
    private List<String> watch(int... times) {
        final List<String> shown = new ArrayList<>();
        final int before = pictures().size();
        int now = 0;
        for (int at : times) {
            leap(Duration.ofMillis(at - 1 - now));
            assertThat(pictures()).as("before %d", at).hasSize(before + shown.size());
            leap(Duration.ofMillis(1));
            now = at;
            shown.add(textOf(pictures().getLast()));
        }
        return shown;
    }

    private List<CameraMoved> pictures() {
        return told.stream()
                .filter(CameraMoved.class::isInstance)
                .map(CameraMoved.class::cast)
                .toList();
    }

    private static String textOf(CameraMoved picture) {
        return "%d %d %d, %d %d, %d %d, %b %d %d"
                .formatted(
                        picture.distance(),
                        picture.yaw(),
                        picture.pitch(),
                        picture.travel().toMillis(),
                        picture.stay().toMillis(),
                        picture.turn(),
                        picture.rise(),
                        picture.wide(),
                        picture.relativeAngle(),
                        picture.unknown());
    }

    @Nested
    class TheWayToHim {
        @ParameterizedTest(name = "{0} in the lair")
        @CsvSource({
            "0, 31540-01.htm",
            "49, 31540-01.htm",
            "50, 31540-02.htm",
            "99, 31540-02.htm",
            "100, 31540-03.htm",
            "149, 31540-03.htm",
            "150, 31540-04.htm",
            "199, 31540-04.htm",
            "200, 31540-05.htm"
        })
        void klein_shouldSayHowManyAreInTheLair(int players, String page) {
            crowd(players);

            play.talk(hero, KLEIN);

            assertThat(play.pagesOf(hero)).containsExactly(page);
        }

        @Test
        void klein_shouldLetNobodyPass_withoutAFloatingStone() {
            play.click(hero, KLEIN, "ENTER");

            assertThat(play.pagesOf(hero)).containsExactly("31540-06.htm");
            verifyNoInteractions(movements);
            assertThat(mayEnter(hero)).isZero();
        }

        @Test
        void klein_shouldTakeOneStone_andLeadToTheHall() {
            bag.with(FLOATING_STONE, 2);

            play.click(hero, KLEIN, "ENTER");

            verify(movements).teleport(hero, new Location(183_813, -115_157, -3_303));
            assertThat(mayEnter(hero)).isEqualTo(1);
            assertThat(bag.content()).isEqualTo(Map.of(FLOATING_STONE, 1L));
        }

        @Test
        void klein_shouldTakeNoSecondStone_beforeTheVisit() {
            bag.with(FLOATING_STONE, 2);

            play.click(hero, KLEIN, "ENTER");
            play.click(hero, KLEIN, "ENTER");

            verify(movements, times(2)).teleport(hero, new Location(183_813, -115_157, -3_303));
            assertThat(bag.content()).isEqualTo(Map.of(FLOATING_STONE, 1L));
        }

        @ParameterizedTest(name = "{0}, may enter: {1}, {2} inside")
        @CsvSource({
            "IN_FIGHT, true, 0, 31385-02.htm",
            "IN_FIGHT, false, 200, 31385-02.htm",
            "DEAD, true, 0, 31385-04.htm",
            "ALIVE, false, 0, 31385-04.htm",
            "WAITING, false, 200, 31385-04.htm",
            "WAITING, true, 200, 31385-03.htm",
            "ALIVE, true, 200, 31385-03.htm"
        })
        void heartOfVolcano_shouldRefuse(BossStatus status, boolean mayEnter, int players, String page) {
            play.start();
            if (mayEnter) {
                askKlein(hero);
            }
            bosses.status = status;
            crowd(players);
            clearInvocations(movements);

            play.click(hero, HEART_OF_VOLCANO, "ENTER_LAIR");

            assertThat(play.pagesOf(hero)).containsExactly(page);
            assertThat(bosses.status).isEqualTo(status);
            assertThat(mayEnter(hero)).isEqualTo(mayEnter ? 1 : 0);
            verify(lair, never()).allowPlayerEntry(any(), anyInt());
            verifyNoInteractions(movements);
        }

        @ParameterizedTest(name = "{0}")
        @EnumSource(names = {"ALIVE", "WAITING"})
        void heartOfVolcano_shouldLetThePlayerInOnce_whileThereIsRoom(BossStatus status) {
            startWith(status);
            crowd(MOST - 1);
            askKlein(hero);
            clearInvocations(movements);

            play.click(hero, HEART_OF_VOLCANO, "ENTER_LAIR");

            final InOrder order = inOrder(lair, movements);
            order.verify(lair).allowPlayerEntry(hero, 30);
            order.verify(movements).teleport(hero, new Location(204_328 + 599, -111_874 + 599, 70));
            assertThat(bosses.status).isEqualTo(BossStatus.WAITING);
            assertThat(play.pagesOf(hero)).isEmpty();

            play.click(hero, HEART_OF_VOLCANO, "ENTER_LAIR");
            assertThat(play.pagesOf(hero)).containsExactly("31385-04.htm");
        }

        /** Who has left makes room for another. */
        @Test
        void lair_shouldStayOpen_howeverManyHaveBeenThereBefore() {
            play.start();

            for (int visit = 0; visit <= MOST; visit++) {
                enter(hero);
            }

            assertThat(play.pagesOf(hero)).isEmpty();
        }

        @Test
        void gathering_shouldBeginWithTheFirstWhoEnters_andNotAgainWithTheSecond() {
            play.start();
            enter(hero);
            pass(Duration.ofMinutes(20));
            enter(person());

            pass(Duration.ofMinutes(10).minus(A_SECOND));
            verify(movements, never()).teleport(valakas(), MIDDLE);
            pass(A_SECOND);

            verify(movements).teleport(valakas(), MIDDLE);
            pass(Duration.ofMinutes(14));
            assertThat(told).filteredOn(MusicPlayed.class::isInstance).hasSize(1);
        }

        /** A game master may have put up another one. */
        @Test
        void gathering_shouldEndWithTheBossTheServerKeeps() {
            play.start();
            final Attackable another = play.npc(VALAKAS);
            WorldLoopExtension.runInPass(() -> Lives.begin(another));
            when(spawns.find(VALAKAS)).thenReturn(another);

            enter(hero);
            pass(GATHERING);

            verify(movements).teleport(valakas(), MIDDLE);
            verify(movements, never()).teleport(another, MIDDLE);
        }

        @ParameterizedTest(name = "the gatekeeper {0}")
        @CsvSource({"31384, OPEN_DOOR_1, 24210004", "31686, OPEN_DOOR_2, 24210005", "31687, OPEN_DOOR_3, 24210006"})
        void gatekeeper_shouldOpenTheDoorBehind(int npcId, String link, int door) {
            play.click(hero, npcId, link);

            assertThat(open).containsExactly(door);
        }

        @Test
        void cube_shouldLeadOut() {
            play.click(hero, CUBE, "EXIT");

            verify(movements).teleport(hero, new Location(150_037 + 499, -57_720 + 499, -2_976));
        }
    }

    @Nested
    class TheStartOfTheServer {
        @Test
        void start_shouldHideHim_andLetNobodyBack_whileNobodyHasCome() {
            startWith(BossStatus.ALIVE);

            assertThat(bosses.places).containsExactly(WHERE_HE_STOOD);
            verify(movements).teleport(valakas(), HIDING_PLACE);
            verify(movements).run(valakas());
            assertThat(untouchable).containsExactly(valakas());
            verify(lair).oustAllPlayers();
            pass(Duration.ofMinutes(40));
            assertThat(told).isEmpty();
            assertThat(bosses.status).isEqualTo(BossStatus.ALIVE);
        }

        @Test
        void start_shouldGiveTheRaidAnotherHalfHour_whenItWasWaiting() {
            startWith(BossStatus.WAITING);

            verify(movements).teleport(valakas(), HIDING_PLACE);
            assertThat(untouchable).containsExactly(valakas());
            verify(lair, never()).oustAllPlayers();
            pass(GATHERING.minus(A_SECOND));
            verify(movements, never()).teleport(valakas(), MIDDLE);
            pass(A_SECOND);
            pass(FILM);
            assertThat(bosses.status).isEqualTo(BossStatus.IN_FIGHT);
        }

        @Test
        void start_shouldGoOnWithTheFight_whereHeStood() {
            startWith(BossStatus.IN_FIGHT);

            assertThat(bosses.places).containsExactly(WHERE_HE_STOOD);
            verify(movements, never()).teleport(any(), any());
            verify(movements).run(valakas());
            assertThat(untouchable).isEmpty();
            verify(lair, never()).oustAllPlayers();
            pass(A_MINUTE);
            verify(casting).cast(eq(valakas()), eq(valakas()), skillOf(RECOVERY));
            assertThat(told).isEmpty();
        }

        @Test
        void start_shouldKeepTheDateOfADeadOne() {
            final Instant date = WorldLoopExtension.WALL_START.plus(Duration.ofDays(2));
            bosses.comesBack = date;

            startWith(BossStatus.DEAD);

            verify(bosses.service).returnAt(eq(VALAKAS), eq(date), any());
            verify(lair).oustAllPlayers();
            assertThat(bosses.came).isEmpty();
            bosses.comeBack();
            assertThat(bosses.places).containsExactly(FAR_PLACE);
            verify(movements).teleport(valakas(), HIDING_PLACE);
            verify(movements).run(valakas());
            assertThat(untouchable).containsExactly(valakas());
            assertThat(bosses.status).isEqualTo(BossStatus.ALIVE);
        }

        @Test
        void he_shouldNeitherReturnNorWander_eachTimeHeAppears() {
            play.start();

            play.spawn(valakas());

            verify(ai).neverReturn(valakas());
            verify(ai).letWander(valakas(), false);
        }
    }

    @Nested
    class HisComing {
        @Test
        void film_shouldShowHim_andTheFightBeginWithItsEnd() {
            play.start();
            enter(hero);
            pass(GATHERING);
            assertThat(told).isEmpty();

            final List<String> shown = watch(1_700, 3_200, 6_500, 9_400, 12_100, 12_430, 15_430, 16_830, 23_530);

            assertThat(told.subList(0, 2)).containsExactly(new MusicPlayed("BS03_A"), GestureShown.of(valakas(), 3));
            assertThat(shown)
                    .containsExactly(
                            "1800 180 -1, 1500 10000, 0 0, true 0 0",
                            "1300 180 -5, 3000 10000, 0 -5, true 0 0",
                            "500 180 -8, 600 10000, 0 60, true 0 0",
                            "800 180 -8, 2700 10000, 0 30, true 0 0",
                            "200 250 70, 0 10000, 30 80, true 0 0",
                            "1100 250 70, 2500 10000, 30 80, true 0 0",
                            "700 150 30, 0 10000, -10 60, true 0 0",
                            "1200 150 20, 2900 10000, -10 30, true 0 0",
                            "750 170 -10, 3400 4000, 10 -15, true 0 0");
            leap(Duration.ofMillis(26_000 - 23_530 - 1));
            assertThat(bosses.status).isEqualTo(BossStatus.WAITING);
            assertThat(untouchable).containsExactly(valakas());
            leap(Duration.ofMillis(1));
            assertThat(bosses.status).isEqualTo(BossStatus.IN_FIGHT);
            assertThat(untouchable).isEmpty();
        }

        @ParameterizedTest(name = "a hero inside: {0}, greets: {1}")
        @CsvSource({"true, true, 1", "false, true, 0", "true, false, 0"})
        void hero_shouldBeNamedToEverybody(boolean isHero, boolean greets, int lines) {
            settings.to("valakas.greets-heroes=" + greets);
            final Player second = person();
            when(second.getName()).thenReturn("Second");
            inside.add(second);
            ranks.when(() -> Ranks.isHero(second)).thenReturn(isHero);
            play.start();
            enter(hero);

            pass(GATHERING.plus(FILM));

            assertThat(told)
                    .filteredOn(ScreenLineShown.class::isInstance)
                    .isEqualTo(Collections.nCopies(
                            lines,
                            ScreenLineShown.of(
                                    NpcStringId.S1_YOU_CANNOT_HOPE_TO_DEFEAT_ME_WITH_YOUR_MEAGER_STRENGTH,
                                    Duration.ofSeconds(4),
                                    "Second")));
        }
    }

    @Nested
    class ABlow {
        @ParameterizedTest(name = "one that has killed him: {0}")
        @ValueSource(booleans = {false, true})
        void blowFromOutside_shouldKillWhoStruck(boolean kills) {
            reachTheFight();
            final Player outside = person();
            if (kills) {
                slay();
            }

            play.attack(outside, valakas(), false);

            verify(death).kill(outside, outside);
        }

        /** Of the last blow the script hears after the death. */
        @Test
        void lastBlow_shouldLeaveThePlayerInTheLair() {
            reachTheFight();
            mounts.when(() -> Mounts.typeOf(hero)).thenReturn(MountType.STRIDER);
            slay();

            play.attack(hero, valakas(), false);

            verifyNoInteractions(movements, casting);
            verify(death, never()).kill(any(), any());
        }

        @Test
        void blow_shouldDoNothing_whileNothingHurtsHim() {
            play.start();
            enter(hero);
            clearInvocations(movements);

            play.attack(hero, valakas(), false);

            verifyNoInteractions(movements, casting);
            verify(death, never()).kill(any(), any());
        }

        @Test
        void blow_shouldThrowThePlayerOut_whenHeIsNotInTheFight() {
            reachTheFight();
            bosses.status = BossStatus.ALIVE;

            play.attack(hero, valakas(), false);

            verify(movements).teleport(hero, THROWN_OUT);
        }

        @ParameterizedTest(name = "on a {0}, hindered already: {1}")
        @CsvSource({"STRIDER, false, 1", "STRIDER, true, 0", "WYVERN, false, 0"})
        void rider_shouldBeHinderedOnce(MountType mount, boolean already, int casts) {
            reachTheFight();
            mounts.when(() -> Mounts.typeOf(hero)).thenReturn(mount);
            when(hero.isAffectedBySkill(HINDER_STRIDER)).thenReturn(already);

            play.attack(hero, valakas(), false);

            assertThat(castAt(hero)).isEqualTo(Collections.nCopies(casts, HINDER_STRIDER));
        }
    }

    @Nested
    class EveryMinute {
        @Test
        void fight_shouldBeGivenUp_afterMoreThanAQuarterOfAnHourWithoutABlow() {
            startWith(BossStatus.IN_FIGHT);
            pass(A_MINUTE);
            play.attack(hero, valakas(), false);

            pass(Duration.ofMinutes(15));
            assertThat(bosses.status).isEqualTo(BossStatus.IN_FIGHT);
            verify(lair, never()).oustAllPlayers();
            pass(A_MINUTE);

            assertThat(bosses.status).isEqualTo(BossStatus.ALIVE);
            verify(movements).teleport(valakas(), FAR_PLACE);
            verify(ai).giveUp(valakas());
            assertThat(untouchable).containsExactly(valakas());
            health.verify(() -> Health.fillHpMp(valakas()));
            verify(lair).oustAllPlayers();
            clearInvocations(casting, movements);
            seen(hero);
            pass(Duration.ofMinutes(5));
            verifyNoInteractions(casting, movements);
        }

        @Test
        void fight_shouldBeGivenUp_aSecondAfterAQuarterOfAnHour() {
            startWith(BossStatus.IN_FIGHT);
            pass(A_MINUTE.minus(A_SECOND));
            play.attack(hero, valakas(), false);

            pass(Duration.ofMinutes(15).plus(A_SECOND));

            assertThat(bosses.status).isEqualTo(BossStatus.ALIVE);
        }

        @Test
        void nextRaid_shouldBeginAnew_afterOneThatHasGivenUp() {
            startWith(BossStatus.IN_FIGHT);
            pass(Duration.ofMinutes(16));
            assertThat(bosses.status).isEqualTo(BossStatus.ALIVE);

            enter(hero);
            pass(GATHERING.plus(FILM));

            assertThat(bosses.status).isEqualTo(BossStatus.IN_FIGHT);
            assertThat(untouchable).isEmpty();
            verify(movements).teleport(valakas(), MIDDLE);
        }

        @ParameterizedTest(name = "{0} of 1000, level {1} on him: {2}")
        @CsvSource({
            "249, 0, 4",
            "249, 3, 4",
            "250, 4, 3",
            "499, 2, 3",
            "500, 3, 2",
            "749, 1, 2",
            "750, 2, 1",
            "750, 0, 1"
        })
        void recovery_shouldFollowHisHealth(int life, int levelOnHim, int cast) {
            reachTheFight();
            life(valakas(), life);
            when(casting.levelOn(valakas(), RECOVERY)).thenReturn(levelOnHim);

            pass(A_MINUTE);

            verify(casting).cast(valakas(), valakas(), new SkillHolder(RECOVERY, cast));
        }

        /** A lower level does not take the place of a higher one. */
        @Test
        void recovery_shouldEndTheHigherLevel_whenHeHasHealedOverABorder() {
            reachTheFight();
            life(valakas(), 250);
            when(casting.levelOn(valakas(), RECOVERY)).thenReturn(4);
            clearInvocations(movements);

            pass(A_MINUTE);

            final InOrder order = inOrder(movements, casting);
            order.verify(movements).stay(valakas());
            order.verify(casting).end(valakas(), new SkillHolder(RECOVERY, 4));
            order.verify(casting).cast(valakas(), valakas(), new SkillHolder(RECOVERY, 3));
        }

        @ParameterizedTest(name = "{0} of 1000, level {1} on him")
        @CsvSource({"249, 4", "499, 3", "749, 2", "750, 1"})
        void recovery_shouldStay_whenItIsThatOfHisHealth(int life, int levelOnHim) {
            reachTheFight();
            life(valakas(), life);
            when(casting.levelOn(valakas(), RECOVERY)).thenReturn(levelOnHim);

            pass(A_MINUTE);

            assertThat(castAt(valakas())).isEmpty();
        }
    }

    @Nested
    class EveryTwoSeconds {
        @BeforeEach
        void fight() {
            reachTheFight();
        }

        @Test
        void he_shouldStayWithWhomHeIsAfter_orDrawAnotherOneTimeInTen() {
            final Player first = seen(person());
            final Player second = seen(person());
            dice.next.put(2, 0);
            pass(A_TURN);
            assertThat(castAt(first)).hasSize(1);

            dice.next.put(2, 1);
            pass(A_TURN);
            assertThat(castAt(first)).hasSize(1);
            dice.next.put(10, 0);
            pass(A_TURN);
            assertThat(castAt(second)).hasSize(1);

            dice.next.put(2, 0);
            dice.next.put(10, 1);
            pass(A_TURN);
            assertThat(castAt(second)).hasSize(1);
        }

        private enum Loss {
            DEAD,
            OUT_OF_SIGHT,
            OFFLINE,
            ENTERED_ANEW
        }

        @ParameterizedTest(name = "{0}")
        @EnumSource
        void he_shouldDrawAnother_whenTheOneHeIsAfterIsLost(Loss loss) {
            final Player lost = seen(person());
            pass(A_TURN);
            assertThat(castAt(lost)).hasSize(1);
            final Player next = seen(person());

            switch (loss) {
                case DEAD -> when(lost.isDead()).thenReturn(true);
                case OUT_OF_SIGHT -> inView.remove(lost);
                case ENTERED_ANEW -> when(valakas().isLeavingAlone(lost)).thenReturn(true);
                case OFFLINE -> {
                    final int handle = lost.getObjectId();
                    world.when(() -> World.findObject(handle)).thenReturn(null);
                    inView.remove(lost);
                }
            }
            pass(A_TURN);

            assertThat(castAt(next)).hasSize(1);
        }

        @Test
        void he_shouldGoAfterAServitor_butNotAfterAPetAHiddenOneADeadOneOrOneWhoHasJustEntered() {
            final Summon pet = seen(handled(mock(Summon.class)));
            when(pet.isPet()).thenReturn(true);
            final Player hidden = seen(person());
            when(hidden.isInvisible()).thenReturn(true);
            final Player dead = seen(person());
            when(dead.isDead()).thenReturn(true);
            final Player arrived = seen(person());
            when(valakas().isLeavingAlone(arrived)).thenReturn(true);
            pass(A_TURN);
            verifyNoInteractions(casting);

            final Summon servitor = seen(handled(mock(Summon.class)));
            pass(A_TURN);

            assertThat(castAt(servitor)).hasSize(1);
        }

        @ParameterizedTest(name = "{0} players near, {1} of 1000")
        @CsvSource({
            "19, 510, '4681 4682 4683 4689'",
            "19, 509, '4681 4682 4683 4689 4690'",
            "0, 1000, '4681 4682 4683 4689'",
            "20, 1000, '4683 4684 4685 4686 4688 4689 4690'",
            "20, 100, '4683 4684 4685 4686 4688 4689 4690'"
        })
        void skill_shouldComeFromTheListOfTheMoment(int players, int life, String list) {
            final List<Integer> ids =
                    Arrays.stream(list.split(" ")).map(Integer::valueOf).toList();
            seen(hero);
            near = players;
            life(valakas(), life);

            final List<Integer> cast = new ArrayList<>();
            for (int number = 0; number < ids.size(); number++) {
                dice.next.put(ids.size(), number);
                pass(A_TURN);
                cast.addAll(castAt(hero));
            }

            assertThat(cast).isEqualTo(ids);
        }

        @ParameterizedTest(name = "{0} of 1000, on him already: {1}, {2} of 150")
        @CsvSource({"749, false, 0, true", "750, false, 0, false", "749, true, 0, false", "749, false, 1, false"})
        void lavaSkin_shouldComeBelowThreeQuarters(int life, boolean onHim, int drawn, boolean comes) {
            seen(hero);
            life(valakas(), life);
            when(valakas().isAffectedBySkill(LAVA_SKIN)).thenReturn(onHim);
            dice.next.put(150, drawn);

            pass(A_TURN);

            assertThat(castAt(hero).contains(LAVA_SKIN)).isEqualTo(comes);
        }

        @ParameterizedTest(name = "the skill {0} at {1}")
        @CsvSource({"4683, 600, true", "4683, 601, false", "4684, 900, true", "4684, 901, false"})
        void he_shouldFollowWhoIsOutOfReach(int skill, int distance, boolean reaches) {
            seen(hero);
            near = 20;
            dice.next.put(7, skill - FIRST_BREATH);
            when(hero.getX()).thenReturn(distance);

            pass(A_TURN);

            if (reaches) {
                final InOrder order = inOrder(movements, casting);
                order.verify(movements).stay(valakas());
                order.verify(casting).cast(eq(valakas()), eq(hero), skillOf(skill));
                verify(movements, never()).follow(any(), any());
            } else {
                verify(movements).follow(valakas(), hero);
                assertThat(castAt(hero)).isEmpty();
            }
        }

        @ParameterizedTest(name = "{0} of 10, the way is free: {1}")
        @CsvSource({"0, true, 1", "0, false, 0", "1, true, 0"})
        void he_shouldWalkAbout_whenHeSeesNobody(int drawn, boolean free, int walks) {
            final Location place = new Location(11_400, 21_400, -1_632);
            when(valakas().getX()).thenReturn(10_000);
            when(valakas().getY()).thenReturn(20_000);
            when(valakas().getZ()).thenReturn(-1_632);
            when(movements.reachable(valakas(), 11_400, 21_400))
                    .thenReturn(free ? place : new Location(10_500, 20_500, -1_632));
            dice.next.put(10, drawn);

            pass(A_TURN);

            verify(movements, times(walks)).moveTo(valakas(), place);
            verifyNoInteractions(casting);
        }

        @Test
        void he_shouldBeginNothing_whileHeCasts() {
            seen(hero);
            when(valakas().isCastingNow()).thenReturn(true);

            pass(Duration.ofSeconds(20));

            verifyNoInteractions(casting, movements);
        }

        @ParameterizedTest(name = "on his ground: {0}")
        @CsvSource({"true, 0", "false, 1"})
        void cast_shouldBringHimBack_whenHeHasLeftHisGround(boolean isOnHisGround, int returns) {
            when(ground.isCharacterInZone(valakas())).thenReturn(isOnHisGround);

            play.finishCast(valakas(), mock(Skill.class));

            verify(movements, times(returns)).teleport(valakas(), MIDDLE);
        }
    }

    @Nested
    class HisDeath {
        @Test
        void death_shouldBeShown() {
            reachTheFight();

            slay();

            assertThat(bosses.status).isEqualTo(BossStatus.DEAD);
            assertThat(told).contains(new MusicPlayed("BS03_D"));
            assertThat(textOf(pictures().getLast())).isEqualTo("1200 20 -10, 0 13000, 0 0, false 0 0");
            assertThat(watch(300, 600, 3_800, 8_200, 8_700, 13_300, 14_000, 16_500))
                    .containsExactly(
                            "2000 130 -1, 0 10000, 0 0, true 1 0",
                            "1100 210 -5, 3000 10000, -13 0, true 1 0",
                            "1300 200 -8, 3000 10000, 0 15, true 1 0",
                            "1000 190 0, 500 10000, 0 10, true 1 0",
                            "1700 120 0, 2500 10000, 12 40, true 1 0",
                            "1700 20 0, 700 10000, 10 10, true 1 0",
                            "1700 10 0, 1000 10000, 20 70, true 1 0",
                            "1700 10 0, 300 250, 20 -20, true 1 0");
        }

        @Test
        void cubes_shouldLeadOutForAQuarterOfAnHour_alsoWhenHisBodyIsGone() {
            reachTheFight();
            slay();
            leap(Duration.ofMillis(16_499));
            assertThat(cubes).isEmpty();
            leap(Duration.ofMillis(1));
            leap(A_SECOND);
            assertThat(cubes).hasSize(15);
            assertThat(placesOfTheCubes)
                    .doesNotHaveDuplicates()
                    .startsWith(new Location(214_880, -116_144, -1_644))
                    .endsWith(new Location(213_200, -118_160, -1_424));
            WorldLoopExtension.runInPass(() -> Lives.end(valakas()));

            pass(Duration.ofMinutes(15).minus(A_TURN));
            assertThat(cubes).hasSize(15);
            verify(lair, never()).oustAllPlayers();
            pass(A_TURN);

            assertThat(cubes).isEmpty();
            verify(lair).oustAllPlayers();
        }

        @Test
        void cubesAndTheClearing_shouldFollowHisDeath() {
            reachTheFight();
            slay();
            WorldLoopExtension.runInPass(() -> Lives.end(valakas()));

            pass(Duration.ofSeconds(18));
            assertThat(cubes).hasSize(15);
            pass(Duration.ofMinutes(15));

            assertThat(cubes).isEmpty();
            verify(lair).oustAllPlayers();
        }

        @Test
        void lair_shouldKeepItsPlayers_whenHeHasComeBackMeanwhile() {
            reachTheFight();
            slay();
            pass(Duration.ofSeconds(18));

            bosses.status = BossStatus.WAITING;
            pass(Duration.ofMinutes(15));

            verify(lair, never()).oustAllPlayers();
        }

        @Test
        void raid_shouldGoOn_whenAnotherValakasDies() {
            reachTheFight();
            final Attackable another = play.npc(VALAKAS);
            WorldLoopExtension.runInPass(() -> Lives.begin(another));

            when(another.isDead()).thenReturn(true);
            play.die(another);
            pass(Duration.ofMinutes(1));

            assertThat(bosses.status).isEqualTo(BossStatus.IN_FIGHT);
            assertThat(cubes).isEmpty();
            verify(lair, never()).oustAllPlayers();
        }

        @Test
        void death_shouldEndHisFight() {
            reachTheFight();
            seen(hero);

            slay();
            pass(Duration.ofMinutes(20));

            verifyNoInteractions(casting);
            verify(ai, never()).giveUp(any());
            assertThat(bosses.status).isEqualTo(BossStatus.DEAD);
        }

        @ParameterizedTest(name = "as early as he can: {0}")
        @CsvSource({"true, 96", "false, 144"})
        void return_shouldLieWithinTheSpread_alsoOfOneWhomNobodyHasFought(boolean earliest, int hours) {
            play.start();
            dice.lowest = earliest;

            slay();

            assertThat(bosses.away()).isEqualTo(Duration.ofHours(hours));
        }

        @Test
        void nextRaid_shouldBeginFresh() {
            reachTheFight();
            slay();
            pass(Duration.ofMinutes(16));
            bosses.comeBack();
            assertThat(bosses.places.getLast()).isEqualTo(FAR_PLACE);
            told.clear();

            enter(hero);
            pass(GATHERING.plus(FILM));

            assertThat(bosses.status).isEqualTo(BossStatus.IN_FIGHT);
            assertThat(pictures()).hasSize(9);
            pass(Duration.ofMinutes(14));
            assertThat(bosses.status).isEqualTo(BossStatus.IN_FIGHT);
            pass(Duration.ofMinutes(2));
            assertThat(bosses.status).isEqualTo(BossStatus.ALIVE);
        }
    }
}
