/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.bosses.Frintezza;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.view.CameraMoved;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.reflection.EntryOutcome;
import app.l2nx.highfive.reflection.EntryRule;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Life;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.skill.view.CastCancelled;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class LastImperialTombTest {
    private static final int GUIDE = 32_011;
    private static final int CUBE = 29_061;
    private static final int ALARM = 18_328;
    private static final int KEEPER = 18_329;
    private static final int SUICIDAL_KEEPER = 18_333;
    private static final int CHOIR_PLAYER = 18_339;
    private static final int CAPTAIN = 18_334;
    private static final int LANCER = 18_336;
    private static final int FRINTEZZA = 29_045;
    private static final int FIRST_SHAPE = 29_046;
    private static final int SECOND_SHAPE = 29_047;
    private static final Set<Integer> PORTRAITS = Set.of(29_048, 29_049);
    private static final Set<Integer> DEMONS = Set.of(29_050, 29_051);
    private static final Set<Integer> DOLLS = Set.of(29_052, 29_053);
    private static final int ARROW = 8_192;
    private static final int DEWDROP = 8_556;
    private static final int SCROLL = 8_073;
    private static final int DOOR_OF_THE_FIRST_HALL = 17_130_051;
    private static final int DOOR_OF_THE_WAY_ON = 17_130_042;
    private static final int DOOR_OF_THE_SECOND_HALL = 17_130_061;
    private static final int DOOR_TO_FRINTEZZA = 17_130_045;
    private static final Map<String, List<Integer>> GROUPS = Map.of(
            "alarm", List.of(ALARM),
            "room1", List.of(KEEPER, KEEPER, SUICIDAL_KEEPER),
            "room2_part1", List.of(CHOIR_PLAYER),
            "room2_part2", List.of(CAPTAIN, LANCER));
    private static final Duration UNTIL_THE_FILM = Duration.ofMinutes(10);
    private static final Duration OPENING = Duration.ofMillis(82_250);
    private static final Duration STEP = Duration.ofMillis(50);

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final Spawns spawns = mock(Spawns.class);
    private final Movements movements = mock(Movements.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Casting casting = mock(Casting.class);
    private final Death death = mock(Death.class);
    private final Drops drops = mock(Drops.class);
    private final Parties parties = mock(Parties.class);
    private final Bag bag = new Bag();

    @SuppressWarnings("unchecked")
    private final ReflectionScope<Object> tomb = mock(ReflectionScope.class);

    /** What the script keeps of the run, which nobody else can name. */
    private Object run;

    private final List<Attackable> world = new ArrayList<>();
    private int lastHandle;
    private final List<Player> inside = new ArrayList<>();
    private final Set<Integer> open = new HashSet<>();
    private final List<ViewEvent> told = new ArrayList<>();
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private MockedStatic<Reentries> locks;
    private ScriptPlay play;
    private Player raider;

    @BeforeEach
    void setUp() {
        final Reflections reflections = mock(Reflections.class);
        when(reflections.of(eq(136), any(), any())).thenAnswer(call -> {
            run = call.<Supplier<?>>getArgument(2).get();
            return tomb;
        });
        stageTheReflection();
        when(spawns.spawn(anyInt(), any(), anyInt())).thenAnswer(call -> bring(call.getArgument(0)));
        doAnswer(call -> {
                    world.remove(call.<Attackable>getArgument(0));
                    return null;
                })
                .when(spawns)
                .despawn(any());
        doAnswer(call -> {
                    fall(call.getArgument(0));
                    return null;
                })
                .when(death)
                .kill(any(), any());
        doAnswer(call -> {
                    call.<List<Attackable>>getArgument(0).forEach(this::fall);
                    return null;
                })
                .when(death)
                .killEach(any());

        final MockedStatic<Replication> replication = mockStatic(Replication.class);
        replication
                .when(() -> Replication.tell(any(Iterable.class), any(ViewEvent.class)))
                .then(call -> told.add(call.getArgument(1)));
        statics.add(replication);
        final MockedStatic<World> objects = mockStatic(World.class);
        objects.when(() -> World.findObject(anyInt()))
                .thenAnswer(call -> world.stream()
                        .filter(npc -> npc.getObjectId() == call.<Integer>getArgument(0))
                        .findFirst()
                        .orElse(null));
        statics.add(objects);
        locks = mockStatic(Reentries.class);
        statics.add(locks);
        final SkillData skills = mock(SkillData.class, RETURNS_DEEP_STUBS);
        final MockedStatic<SkillData> skillData = mockStatic(SkillData.class);
        skillData.when(SkillData::getInstance).thenReturn(skills);
        statics.add(skillData);

        play = new ScriptPlay(new LastImperialTomb(
                reflections,
                ScriptPlay.timers(),
                spawns,
                movements,
                ai,
                casting,
                death,
                mock(Scenes.class),
                bag,
                drops,
                parties,
                mock(ScarletVanHalisha.class)));
        raider = person();
        inside.add(raider);
    }

    private void stageTheReflection() {
        when(tomb.npc(any(), any(int[].class))).thenAnswer(call -> {
            final int[] ids = Arrays.stream(call.getArguments())
                    .skip(1)
                    .mapToInt(Integer.class::cast)
                    .toArray();
            return call.<ScriptRegistration>getArgument(0).npc(ids);
        });
        when(tomb.of(any())).thenAnswer(_ -> run);
        when(tomb.playersInside(any())).thenAnswer(_ -> List.copyOf(inside));
        when(tomb.countAlive(any(), any(int[].class))).thenAnswer(call -> (int) world.stream()
                .filter(npc -> !npc.isDead())
                .filter(npc -> Arrays.stream(call.getArguments()).skip(1).anyMatch(id -> npc.getId() == (Integer) id))
                .count());
        when(tomb.spawnGroup(any(), anyString()))
                .thenAnswer(call -> GROUPS.get(call.<String>getArgument(1)).stream()
                        .map(this::bring)
                        .toList());
        final Life life = Lives.begin();
        when(tomb.timers(any())).thenAnswer(_ -> ScriptPlay.timers().with(life));
        doAnswer(call -> open.add(call.getArgument(1))).when(tomb).openDoor(any(), anyInt());
        doAnswer(call -> open.remove(call.<Integer>getArgument(1))).when(tomb).closeDoor(any(), anyInt());
    }

    @AfterEach
    void close() {
        play.close();
        statics.forEach(MockedStatic::close);
    }

    private Player person() {
        final Player player = play.player();
        WorldLoopExtension.runInPass(() -> Lives.begin(player));
        return player;
    }

    /** Every timer at its own time: one leap would run a repeated one once. */
    private void elapse(Duration time) {
        for (Duration left = time; left.isPositive(); left = left.minus(STEP)) {
            play.pass(STEP);
        }
    }

    private Attackable stand(int id) {
        return WorldLoopExtension.callInPass(() -> bring(id));
    }

    private Attackable bring(int id) {
        final Attackable npc = play.npc(id);
        Lives.begin(npc);
        final int handle = ++lastHandle;
        when(npc.getObjectId()).thenReturn(handle);
        when(npc.getMaxHp()).thenReturn(1_000);
        when(npc.getCurrentHp()).thenReturn(1_000.0);
        when(npc.getLocation()).thenReturn(new Location(1, 2, 3, 0));
        world.add(npc);
        return npc;
    }

    private void fall(Npc npc) {
        when(npc.isDead()).thenReturn(true);
    }

    /** With no player who has slain it. */
    private void slay(Attackable npc) {
        fall(npc);
        play.die(npc);
    }

    private void slayAll(int... ids) {
        List.copyOf(world).stream()
                .filter(npc -> !npc.isDead() && IntStream.of(ids).anyMatch(id -> id == npc.getId()))
                .forEach(this::slay);
    }

    private long alive(Set<Integer> ids) {
        return world.stream()
                .filter(npc -> !npc.isDead() && ids.contains(npc.getId()))
                .count();
    }

    private Attackable only(int id) {
        return world.stream()
                .filter(npc -> npc.getId() == id)
                .reduce((_, _) -> {
                    throw new AssertionError("more than one " + id);
                })
                .orElseThrow();
    }

    private void clearTheHalls() {
        slay(stand(ALARM));
        slayAll(KEEPER, SUICIDAL_KEEPER);
        slayAll(CHOIR_PLAYER);
        slayAll(CAPTAIN, LANCER);
    }

    private void reachTheFight() {
        clearTheHalls();
        play.pass(UNTIL_THE_FILM);
        elapse(OPENING);
    }

    private void wound(double part) {
        final Attackable her = only(FIRST_SHAPE);
        when(her.getCurrentHp()).thenReturn(1_000 * part);
        play.attack(raider, her, false);
    }

    private long songs() {
        return told.stream()
                .filter(ScreenLineShown.class::isInstance)
                .map(ScreenLineShown.class::cast)
                .filter(ScreenLineShown::effect)
                .count();
    }

    private void shoot(int skillId) {
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(skillId);
        play.cast(raider, only(FRINTEZZA), skill);
    }

    @Test
    void newRun_shouldTakeWhatIsFoundInside_fromEverybodyAndBeginWithTheAlarm() {
        final Player mate = person();
        when(parties.raidOf(raider)).thenReturn(List.of(raider, mate));
        when(tomb.enterTogether(any(), any(), any(Function.class), any(), any(EntryRule[].class)))
                .thenReturn(EntryOutcome.NEW);
        bag.with(DEWDROP, 3);
        bag.with(ARROW, 40);
        bag.with(SCROLL, 1);

        play.talk(raider, GUIDE);

        assertThat(bag.content()).isEqualTo(Map.of(SCROLL, 1L));
        assertThat(alive(Set.of(ALARM))).isEqualTo(1);
    }

    @ParameterizedTest
    @EnumSource(
            value = EntryOutcome.class,
            names = {"RETURNED", "REFUSED"})
    void otherEntries_shouldTakeNothing(EntryOutcome outcome) {
        when(parties.raidOf(raider)).thenReturn(List.of(raider));
        when(tomb.enterTogether(any(), any(), any(Function.class), any(), any(EntryRule[].class)))
                .thenReturn(outcome);
        bag.with(ARROW, 2);

        play.talk(raider, GUIDE);

        assertThat(bag.content()).isEqualTo(Map.of(ARROW, 2L));
        assertThat(world).extracting(Npc::getId).doesNotContain(ALARM);
    }

    @ParameterizedTest(name = "channel: {0}, leads it: {1}, scroll: {2}, {3} players")
    @CsvSource({
        "true, true, true, 9, true",
        "true, true, true, 27, true",
        "true, true, true, 8, false",
        "true, true, true, 28, false",
        "false, true, true, 9, false",
        "true, false, true, 9, false",
        "true, true, false, 9, false"
    })
    void raid_shouldBegin_onlyAsAChannelWithTheScroll(
            boolean channel, boolean leads, boolean scroll, int players, boolean begins) {
        final Party party = mock(Party.class);
        when(party.isInCommandChannel()).thenReturn(channel);
        when(raider.isInParty()).thenReturn(true);
        when(raider.getParty()).thenReturn(party);
        when(raider.getAppearance()).thenReturn(mock(PlayerAppearance.class));
        when(parties.leadsRaid(raider)).thenReturn(leads);
        when(parties.raidOf(raider)).thenReturn(Collections.nCopies(players, raider));
        if (scroll) {
            bag.with(SCROLL, 1);
        }

        play.talk(raider, GUIDE);

        assertThat(WorldLoopExtension.callInPass(() -> mayBegin().test(raider))).isEqualTo(begins);
    }

    private Predicate<Player> mayBegin() {
        final ArgumentCaptor<Predicate<Player>> mayBegin = ArgumentCaptor.captor();
        verify(tomb).enterTogether(any(), any(), any(Function.class), mayBegin.capture(), any(EntryRule[].class));
        return mayBegin.getValue();
    }

    @Test
    void whoComesBack_shouldStandWhereTheRaidIs() {
        when(parties.raidOf(raider)).thenReturn(List.of(raider));
        play.talk(raider, GUIDE);
        final ArgumentCaptor<Function<Object, Location>> place = ArgumentCaptor.captor();
        verify(tomb).enterTogether(any(), any(), place.capture(), any(), any(EntryRule[].class));

        assertThat(place.getValue().apply(run).getY()).isEqualTo(-141_153);
        clearTheHalls();

        assertThat(place.getValue().apply(run).getY()).isEqualTo(-151_624);
    }

    @Test
    void doors_shouldOpen_whoeverHasSlainTheLastOfAHall() {
        slay(stand(ALARM));
        assertThat(open).contains(DOOR_OF_THE_FIRST_HALL).doesNotContain(DOOR_OF_THE_WAY_ON);
        slayAll(KEEPER);
        assertThat(open).doesNotContain(DOOR_OF_THE_WAY_ON);
        slayAll(SUICIDAL_KEEPER);
        assertThat(open).contains(DOOR_OF_THE_WAY_ON).doesNotContain(DOOR_OF_THE_SECOND_HALL);
        slayAll(CHOIR_PLAYER);
        assertThat(open).contains(DOOR_OF_THE_SECOND_HALL).doesNotContain(DOOR_TO_FRINTEZZA);
        slayAll(CAPTAIN);
        assertThat(open).doesNotContain(DOOR_TO_FRINTEZZA);
        slayAll(LANCER);

        assertThat(open).contains(DOOR_TO_FRINTEZZA);
    }

    @Test
    void keepers_shouldGoForWhoTheySee_andElseToTheMiddle() {
        slay(stand(ALARM));
        verify(ai, times(3)).attack(any(), eq(raider), eq(500));

        slayAll(KEEPER, SUICIDAL_KEEPER);
        when(raider.isDead()).thenReturn(true);
        slayAll(CHOIR_PLAYER);

        verify(movements, times(2)).moveTo(any(), any());
    }

    @Test
    void captain_shouldLeaveTwoArrows() {
        final Attackable captain = stand(CAPTAIN);

        play.kill(raider, captain);

        verify(drops).drop(captain, raider, ARROW, 2);
    }

    @Test
    void film_shouldHoldOnlyWhoIsInside_untilTheFightBegins() {
        final Player gone = person();
        clearTheHalls();
        play.pass(UNTIL_THE_FILM);
        elapse(Duration.ofSeconds(19));
        assertThat(open).isEmpty();
        assertThat(alive(Set.of(CUBE))).isEqualTo(1);
        assertThat(alive(Set.of(FRINTEZZA))).isZero();
        verify(movements, never()).hold(any());

        elapse(Duration.ofSeconds(1));
        verify(movements).hold(raider);
        verify(movements, never()).hold(gone);
        assertThat(alive(Set.of(FRINTEZZA))).isEqualTo(1);
        assertThat(alive(DEMONS)).isEqualTo(4);
        elapse(Duration.ofSeconds(62));
        verify(death).prevent(only(FRINTEZZA));
        verify(death).prevent(only(FIRST_SHAPE));
        verify(movements, never()).release(any());
        verify(death, never()).allow(any());
        elapse(Duration.ofMillis(250));

        verify(movements).release(raider);
        verify(death).allow(only(FIRST_SHAPE));
        verify(death, never()).allow(only(FRINTEZZA));
        assertThat(alive(PORTRAITS)).isEqualTo(4);
        assertThat(alive(DOLLS)).isZero();
    }

    @Test
    void demons_shouldComeOutOfThePortraitsThatStillHang_twentyFiveAtMost() {
        reachTheFight();
        elapse(Duration.ofSeconds(20));
        assertThat(alive(DEMONS)).isEqualTo(8);
        elapse(Duration.ofMinutes(5));
        assertThat(alive(DEMONS)).isEqualTo(25);

        slayAll(29_050, 29_051);
        final Attackable portrait = world.stream()
                .filter(npc -> PORTRAITS.contains(npc.getId()))
                .findFirst()
                .orElseThrow();
        final Skill dewdrop = mock(Skill.class);
        when(dewdrop.getId()).thenReturn(2_276);
        final List<Attackable> hanging =
                world.stream().filter(npc -> PORTRAITS.contains(npc.getId())).toList();
        hanging.stream()
                .filter(witness -> witness != portrait)
                .forEach(witness -> play.castBeside(raider, witness, portrait, dewdrop));
        assertThat(alive(PORTRAITS)).isEqualTo(hanging.size()).isGreaterThan(1);
        play.cast(raider, portrait, dewdrop);
        elapse(Duration.ofSeconds(20));
        assertThat(alive(DEMONS)).isEqualTo(3);

        slayAll(29_048, 29_049);
        elapse(Duration.ofMinutes(5));
        assertThat(alive(DEMONS)).isEqualTo(3);
    }

    @Test
    void frintezza_shouldPlayEachNinetySeconds_andLoseTwoSongsToAnArrow() {
        reachTheFight();
        final long before = songs();
        elapse(Duration.ofSeconds(90));
        assertThat(songs()).isEqualTo(before + 1);

        shoot(2_234);
        assertThat(told).filteredOn(CastCancelled.class::isInstance).hasSize(1);
        elapse(Duration.ofSeconds(90));
        assertThat(songs()).isEqualTo(before + 1);
        elapse(Duration.ofSeconds(90));

        assertThat(songs()).isEqualTo(before + 2);
    }

    @Test
    void songs_shouldBeFeltFourSecondsLater_byScarletOrByEveryLivingPlayerInside() {
        final Player fallen = person();
        when(fallen.isDead()).thenReturn(true);
        final Player gone = person();
        inside.add(fallen);
        reachTheFight();
        final Attackable her = only(FIRST_SHAPE);
        elapse(Duration.ofSeconds(89));
        clearInvocations(casting);
        elapse(Duration.ofMillis(4_900));
        verify(casting, never()).strike(any(), any(), any());
        elapse(Duration.ofMillis(100));
        verify(casting, times(1)).strike(any(), any(), any());

        elapse(Duration.ofHours(1));

        final Attackable frintezza = only(FRINTEZZA);
        for (int song = 1; song <= 5; song++) {
            verify(casting, atLeastOnce()).strike(frintezza, song <= 3 ? her : raider, new SkillHolder(5_008, song));
            verify(casting, never()).strike(frintezza, song <= 3 ? raider : her, new SkillHolder(5_008, song));
        }
        verify(casting, never()).strike(any(), eq(fallen), any());
        verify(casting, never()).strike(any(), eq(gone), any());
    }

    @Test
    void brokenSong_shouldBeFeltByNobody() {
        reachTheFight();
        elapse(Duration.ofSeconds(92));
        clearInvocations(casting);

        shoot(2_234);
        elapse(Duration.ofSeconds(80));

        verify(casting, never()).strike(any(), any(), any());
    }

    @Test
    void otherSkills_shouldNotDisturbHim() {
        reachTheFight();
        final long before = songs();

        shoot(1_230);
        elapse(Duration.ofSeconds(90));

        assertThat(songs()).isEqualTo(before + 1);
    }

    @Test
    void scarlet_shouldChangeOnceAtEachWound() {
        reachTheFight();
        wound(0.8);
        elapse(Duration.ofSeconds(1));
        verify(casting, never()).cast(any(), eq(new SkillHolder(5_017, 1)));
        wound(0.79);
        wound(0.7);
        elapse(Duration.ofSeconds(1));
        verify(casting, times(1)).cast(only(FIRST_SHAPE), new SkillHolder(5_017, 1));

        clearInvocations(movements, death);
        wound(0.19);
        wound(0.1);
        elapse(Duration.ofSeconds(1));
        verify(movements, times(1)).hold(raider);
        elapse(Duration.ofMillis(39_700));
        assertThat(world).extracting(Npc::getId).doesNotContain(FIRST_SHAPE);
        verify(death, never()).allow(any());
        elapse(Duration.ofMillis(100));

        verify(movements, times(1)).release(raider);
        verify(death).allow(only(SECOND_SHAPE));
    }

    @Test
    void camera_shouldLookIntoHerFace_whileScarletChanges() {
        reachTheFight();
        final Attackable her = only(FIRST_SHAPE);
        final int handle = her.getObjectId();
        when(her.getLocation()).thenReturn(new Location(1, 2, 3, 16_384));
        told.clear();

        wound(0.19);
        elapse(Duration.ofSeconds(17));

        assertThat(told)
                .filteredOn(CameraMoved.class::isInstance)
                .map(CameraMoved.class::cast)
                .filteredOn(picture -> picture.target() == handle)
                .hasSize(3)
                .allMatch(picture -> picture.yaw() == 90);
    }

    /** Also those who come during the scene, else they would fall upon a raid that cannot move. */
    @Test
    void demons_shouldBeHeld_whileScarletChanges() {
        reachTheFight();
        elapse(Duration.ofSeconds(15));
        clearInvocations(ai);
        wound(0.19);
        elapse(Duration.ofSeconds(1));
        verify(ai, times(4)).pause(argThat(npc -> DEMONS.contains(npc.getId())));
        clearInvocations(ai);

        elapse(Duration.ofSeconds(10));

        verify(ai, times(4)).pause(argThat(npc -> DEMONS.contains(npc.getId())));
    }

    @Test
    void victory_shouldLockTheRun_andOpenTheWayOut() {
        reachTheFight();
        wound(0.19);
        elapse(Duration.ofSeconds(41));
        final Attackable her = only(SECOND_SHAPE);
        slay(her);
        play.kill(raider, her);

        locks.verify(() -> Reentries.lockRunOf(her));
        verify(tomb).endIn(her, Duration.ofMinutes(5));
        assertThat(alive(DEMONS) + alive(PORTRAITS)).isZero();
        final long songs = songs();
        elapse(Duration.ofSeconds(10));
        assertThat(alive(Set.of(FRINTEZZA))).isEqualTo(1);
        elapse(Duration.ofMillis(400));
        assertThat(alive(Set.of(FRINTEZZA))).isZero();
        assertThat(open).isEmpty();
        elapse(Duration.ofSeconds(17));

        assertThat(open).hasSize(22);
        elapse(Duration.ofMinutes(4));
        assertThat(songs()).isEqualTo(songs);
        assertThat(alive(DEMONS)).isZero();
    }

    @Test
    void cube_shouldLeadOut() {
        play.talk(raider, stand(CUBE));

        verify(movements).teleport(eq(raider), argThat(place -> place.getZ() == -2_731), eq(0));
    }
}
