/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.bosses.Beleth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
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
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.character.CharacterSaves;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.zone.type.BossZone;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.message.view.CameraMoved;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.raidboss.BossFight;
import app.l2nx.highfive.raidboss.BossStatus;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.ai.bosses.StagedBosses;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class BelethTest {
    private static final int BELETH = 29_118;
    private static final int FALSE_BELETH = 29_119;
    private static final int CUBE = 32_376;
    private static final int COFFIN = 32_470;
    private static final int ELF = 29_128;
    private static final int RING = 10_314;
    private static final int ENTRANCE = 20_240_001;
    private static final int WAY_TO_THE_COFFIN = 20_240_002;
    private static final int MANY = 36;
    private static final Duration GATHERING = Duration.ofMinutes(5);
    private static final Duration OPENING = Duration.ofMillis(69_600);
    private static final Duration A_MINUTE = Duration.ofMinutes(1);
    private static final Duration STEP = Duration.ofMillis(50);

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final StagedBosses bosses = new StagedBosses(() -> this.play);
    private final Spawns spawns = mock(Spawns.class);
    private final Movements movements = mock(Movements.class);
    private final Death death = mock(Death.class);
    private final Parties parties = mock(Parties.class);
    private final CharacterSaves saves = mock(CharacterSaves.class);
    private final BossZone chamber = mock(BossZone.class);
    private final Bag bag = new Bag();
    private final List<Attackable> world = new ArrayList<>();
    private final List<Player> inside = new ArrayList<>();
    private final Set<Integer> open = new HashSet<>();
    private final List<ViewEvent> told = new ArrayList<>();
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private int lastHandle;
    private ScriptPlay play;
    private Beleth script;
    private Player leader;

    @BeforeEach
    void setUp() {
        stageTheWorld();
        when(spawns.spawn(anyInt(), any())).thenAnswer(call -> bring(call.getArgument(0)));
        when(spawns.spawn(anyInt(), any(), anyInt(), anyBoolean(), anyBoolean()))
                .thenAnswer(call -> bring(call.getArgument(0)));
        when(spawns.findAll(anyInt()))
                .thenAnswer(call -> world.stream()
                        .filter(npc -> npc.getId() == call.<Integer>getArgument(0))
                        .toList());
        doAnswer(call -> {
                    world.remove(call.<Attackable>getArgument(0));
                    Lives.end(call.<Npc>getArgument(0));
                    return null;
                })
                .when(spawns)
                .despawn(any());
        doAnswer(call -> {
                    final Npc fallen = call.getArgument(0);
                    when(fallen.isDead()).thenReturn(true);
                    return null;
                })
                .when(death)
                .kill(any(), any());
        bosses.whenOneComes = this::settle;

        play = newScript();
        leader = person();
        when(leader.isInParty()).thenReturn(true);
        final Party party = mock(Party.class);
        when(party.isInCommandChannel()).thenReturn(true);
        when(leader.getParty()).thenReturn(party);
        when(leader.isInsideRadius3D(any(), anyInt())).thenReturn(true);
        when(parties.leadsRaid(leader)).thenReturn(true);
        when(parties.raidOf(leader)).thenReturn(Collections.nCopies(MANY, leader));
        when(parties.leaderOfTheRaid(any())).thenReturn(leader);
        inside.add(leader);
    }

    private void stageTheWorld() {
        final ZoneManager manager = mock(ZoneManager.class);
        when(manager.getZoneById(anyInt(), eq(BossZone.class))).thenReturn(chamber);
        when(chamber.getPlayersInside()).thenAnswer(_ -> List.copyOf(inside));
        when(chamber.getCharactersInside())
                .thenAnswer(_ ->
                        Stream.<Creature>concat(world.stream(), inside.stream()).toList());
        final MockedStatic<ZoneManager> zones = mockStatic(ZoneManager.class);
        zones.when(ZoneManager::getInstance).thenReturn(manager);
        statics.add(zones);

        final MockedStatic<World> objects = mockStatic(World.class);
        objects.when(() -> World.findObject(anyInt()))
                .thenAnswer(call -> world.stream()
                        .filter(npc -> npc.getObjectId() == call.<Integer>getArgument(0))
                        .findFirst()
                        .orElse(null));
        statics.add(objects);

        final MockedStatic<Replication> replication = mockStatic(Replication.class);
        replication
                .when(() -> Replication.tell(any(Iterable.class), any(ViewEvent.class)))
                .then(call -> told.add(call.getArgument(1)));
        statics.add(replication);

        final Map<Door, Integer> ids = new HashMap<>();
        final MockedStatic<Doors> doors = mockStatic(Doors.class);
        doors.when(() -> Doors.get(anyInt())).thenAnswer(call -> {
            final Door door = mock(Door.class);
            ids.put(door, call.getArgument(0));
            return door;
        });
        doors.when(() -> Doors.open(any())).then(call -> open.add(ids.get(call.<Door>getArgument(0))));
        doors.when(() -> Doors.close(any())).then(call -> open.remove(ids.get(call.<Door>getArgument(0))));
        statics.add(doors);
    }

    private ScriptPlay newScript() {
        script = new Beleth(
                bosses.service,
                ScriptPlay.timers(),
                spawns,
                movements,
                mock(NpcAi.class),
                death,
                bag,
                parties,
                saves,
                mock(BelethSkills.class));
        return new ScriptPlay(script);
    }

    @AfterEach
    void close() {
        play.close();
        statics.forEach(MockedStatic::close);
    }

    private Player person() {
        final Player player = play.player();
        final int handle = ++lastHandle;
        when(player.getObjectId()).thenReturn(handle);
        WorldLoopExtension.runInPass(() -> Lives.begin(player));
        return player;
    }

    /** In a pass. */
    private Attackable bring(int id) {
        final Attackable npc = play.npc(id);
        Lives.begin(npc);
        settle(npc);
        return npc;
    }

    private void settle(Attackable npc) {
        final int handle = ++lastHandle;
        when(npc.getObjectId()).thenReturn(handle);
        world.add(npc);
    }

    private Attackable stand(int id) {
        return WorldLoopExtension.callInPass(() -> bring(id));
    }

    /** Every timer at its own time: one leap would run a repeated one once. */
    private void elapse(Duration time) {
        for (Duration left = time; left.isPositive(); left = left.minus(STEP)) {
            play.pass(STEP);
        }
    }

    private long alive(int id) {
        return world.stream()
                .filter(npc -> !npc.isDead() && (npc.getId() == id))
                .count();
    }

    /** With no player who has slain it. */
    private void slay(Attackable npc) {
        when(npc.isDead()).thenReturn(true);
        play.die(npc);
    }

    /**
     * One after the other, until the marked one is among the fallen.
     *
     * @return how many have fallen
     */
    private int clearAWave() {
        int fallen = 0;
        final List<Attackable> wave = world.stream()
                .filter(npc -> !npc.isDead() && (npc.getId() == FALSE_BELETH))
                .toList();
        for (Attackable falseOne : wave) {
            if (alive(FALSE_BELETH) > 0) {
                slay(falseOne);
                fallen++;
            }
        }
        assertThat(alive(FALSE_BELETH)).isZero();
        return fallen;
    }

    private void enter() {
        play.start();
        play.talk(leader, CUBE);
        assertThat(bosses.status).isEqualTo(BossStatus.WAITING);
    }

    private void reachTheFight() {
        enter();
        play.pass(GATHERING);
        elapse(OPENING);
    }

    private Attackable awaitBeleth() {
        reachTheFight();
        for (int wave = 0; wave < 5; wave++) {
            play.pass(A_MINUTE);
            clearAWave();
        }
        play.pass(A_MINUTE);
        return bosses.came.getLast();
    }

    private void win() {
        final Attackable beleth = awaitBeleth();
        slay(beleth);
        play.kill(person(), beleth);
    }

    private List<String> coffinPages(Player player) {
        clearInvocations(player);
        play.talk(player, stand(COFFIN));
        return play.pagesOf(player);
    }

    @ParameterizedTest(name = "{0}, channel: {1}, leads it: {2}, {3} players")
    @CsvSource({
        "DEAD, true, true, 36, 32376-02.htm",
        "WAITING, true, true, 36, 32376-03.htm",
        "IN_FIGHT, true, true, 36, 32376-03.htm",
        "ALIVE, false, true, 36, 32376-02a.htm",
        "ALIVE, true, false, 36, 32376-02a.htm",
        "ALIVE, true, true, 35, 32376-02a.htm"
    })
    void cube_shouldRefuse(BossStatus status, boolean channel, boolean leads, int players, String page) {
        play.start();
        bosses.status = status;
        when(leader.getParty().isInCommandChannel()).thenReturn(channel);
        when(parties.leadsRaid(leader)).thenReturn(leads);
        when(parties.raidOf(leader)).thenReturn(Collections.nCopies(players, leader));

        play.talk(leader, CUBE);

        assertThat(play.pagesOf(leader)).containsExactly(page);
        assertThat(bosses.status).isEqualTo(status);
        verify(movements, never()).teleportNear(any(), any());
    }

    @Test
    void cube_shouldLetIn_onlyWhoIsNear() {
        final Player far = person();
        final List<Player> raid = new ArrayList<>(Collections.nCopies(MANY, leader));
        raid.add(far);
        when(parties.raidOf(leader)).thenReturn(raid);

        enter();

        verify(chamber, times(MANY)).allowPlayerEntry(leader, 30);
        verify(movements, times(MANY)).teleportNear(eq(leader), any());
        verify(chamber, never()).allowPlayerEntry(eq(far), anyInt());
        assertThat(open).contains(ENTRANCE);
    }

    @Test
    void opening_shouldHoldOnlyWhoIsInside_andLetThemGoWhereverTheyAre() {
        final Player gone = person();
        enter();
        play.pass(GATHERING);
        assertThat(bosses.status).isEqualTo(BossStatus.IN_FIGHT);
        verify(movements).hold(leader);
        verify(death).protect(leader);
        verify(movements, never()).hold(gone);

        elapse(Duration.ofSeconds(14));
        assertThat(open).doesNotContain(ENTRANCE);
        inside.clear();
        elapse(Duration.ofSeconds(55));
        assertThat(alive(BELETH)).isEqualTo(1);
        assertThat(alive(FALSE_BELETH)).isEqualTo(6);
        verify(movements, never()).release(any());
        elapse(Duration.ofMillis(600));

        verify(movements).release(leader);
        verify(death).unprotect(leader);
        assertThat(alive(BELETH) + alive(FALSE_BELETH)).isZero();
        assertThat(told).filteredOn(CameraMoved.class::isInstance).hasSize(19);
    }

    @Test
    void wave_shouldEndWithTheMarkedOne_whoeverHasSlainIt() {
        reachTheFight();
        play.pass(A_MINUTE.minusSeconds(1));
        assertThat(alive(FALSE_BELETH)).isZero();
        play.pass(Duration.ofSeconds(1));
        assertThat(alive(FALSE_BELETH)).isEqualTo(32);
        verify(movements, times(16))
                .immobilize(argThat(npc -> !npc.isDead() && (npc.getId() == FALSE_BELETH) && world.contains(npc)));

        clearAWave();

        play.pass(A_MINUTE);
        assertThat(alive(FALSE_BELETH)).isEqualTo(32);
    }

    @Test
    void beleth_shouldComeHimself_afterFiveWaves() {
        reachTheFight();
        int fallen = 0;
        for (int wave = 0; wave < 5; wave++) {
            play.pass(A_MINUTE);
            assertThat(alive(FALSE_BELETH)).isEqualTo(32);
            assertThat(bosses.came).isEmpty();
            fallen += clearAWave();
        }
        assertThat(fallen).as("not the first of each wave was the marked one").isGreaterThan(5);

        play.pass(A_MINUTE);

        assertThat(bosses.came).hasSize(1);
        assertThat(alive(FALSE_BELETH)).isZero();
    }

    @Test
    void raid_shouldBeOver_afterAQuarterOfAnHourWithoutABlow() {
        reachTheFight();
        elapse(Duration.ofMinutes(15));
        assertThat(bosses.status).isEqualTo(BossStatus.IN_FIGHT);
        elapse(A_MINUTE);

        assertThat(bosses.status).isEqualTo(BossStatus.ALIVE);
        assertThat(world).isEmpty();
        assertThat(open).contains(ENTRANCE);
        verify(chamber).oustAllPlayers();
        elapse(Duration.ofMinutes(5));
        assertThat(world).isEmpty();
    }

    @Test
    void raid_shouldGoOn_whileSomebodyFights() {
        reachTheFight();
        elapse(A_MINUTE);
        for (int minute = 0; minute < 30; minute++) {
            play.attack(leader, world.getLast(), false);
            elapse(A_MINUTE);
        }

        assertThat(bosses.status).isEqualTo(BossStatus.IN_FIGHT);
    }

    @Test
    void death_shouldBeRecordedAtOnce_andOnlyOnce() {
        final Attackable beleth = awaitBeleth();
        clearInvocations(movements);
        slay(beleth);
        assertThat(bosses.status).isEqualTo(BossStatus.DEAD);
        assertThat(bosses.away()).isBetween(Duration.ofHours(96), Duration.ofHours(144));

        elapse(Duration.ofSeconds(4));
        verify(movements).hold(leader);
        play.die(world.stream().filter(npc -> npc.getId() == BELETH).findFirst().orElseThrow());
        verify(bosses.service, times(1)).died(anyInt(), any(), any());
        assertThat(open).doesNotContain(WAY_TO_THE_COFFIN);
        elapse(Duration.ofSeconds(23));

        verify(movements).release(leader);
        assertThat(open).contains(WAY_TO_THE_COFFIN);
        assertThat(world)
                .filteredOn(npc -> !npc.isDead())
                .extracting(Npc::getId)
                .containsExactlyInAnyOrder(COFFIN, ELF);
    }

    /** Of one that a game master has called. */
    @Test
    void death_shouldNotCount_ofABelethWhoIsNotOfTheRaid() {
        reachTheFight();

        slay(stand(BELETH));

        assertThat(bosses.status).isEqualTo(BossStatus.IN_FIGHT);
    }

    @Test
    void death_shouldBeRecordedWithoutARaidToo_butNotWhileHeIsDead() {
        play.start();
        slay(stand(BELETH));
        assertThat(bosses.status).isEqualTo(BossStatus.DEAD);

        slay(stand(BELETH));

        verify(bosses.service, times(1)).died(anyInt(), any(), any());
    }

    @Test
    void death_shouldNotTakeThePromisedRing_ofAnotherOneAfterTheRaid() {
        win();
        elapse(Duration.ofSeconds(28));

        slay(stand(BELETH));

        verify(bosses.service, times(1)).died(anyInt(), any(), any());
        assertThat(coffinPages(leader)).containsExactly("32470a.htm");
    }

    @Test
    void coffin_shouldGiveOneRing_toTheLeaderOfTheRaid() {
        win();
        verify(saves).saveNow(leader);

        assertThat(coffinPages(person())).containsExactly("32470b.htm");
        assertThat(bag.content()).isEmpty();
        assertThat(coffinPages(leader)).containsExactly("32470a.htm");
        assertThat(coffinPages(leader)).containsExactly("32470b.htm");

        assertThat(bag.content()).isEqualTo(Map.of(RING, 1L));
    }

    @Test
    void coffin_shouldComeBackWithAStart_andGiveTheRingOnce() {
        win();
        play.close();
        world.clear();
        open.clear();
        play = newScript();
        play.start();

        verify(bosses.service).returnAt(eq(BELETH), any(), any());
        assertThat(alive(COFFIN)).isEqualTo(1);
        assertThat(open).contains(WAY_TO_THE_COFFIN);
        assertThat(coffinPages(leader)).containsExactly("32470a.htm");
        assertThat(coffinPages(leader)).containsExactly("32470b.htm");
        assertThat(bag.content()).isEqualTo(Map.of(RING, 1L));
    }

    /** The leader was not in the game meanwhile: the promise waits, but only until Beleth has died again. */
    @Test
    void coffin_shouldOweNothing_afterTheNextDeath() {
        win();
        bosses.comeBack();
        assertThat(bosses.status).isEqualTo(BossStatus.ALIVE);
        final Player another = person();
        when(parties.leaderOfTheRaid(any())).thenReturn(another);
        play.pass(A_MINUTE);

        win();

        assertThat(coffinPages(leader)).containsExactly("32470b.htm");
        assertThat(bag.content()).isEmpty();
    }

    @Test
    void nextRaid_shouldFindNothingOfTheLast() {
        win();
        elapse(Duration.ofSeconds(28));
        bosses.comeBack();
        assertThat(alive(COFFIN)).isEqualTo(1);

        play.talk(leader, CUBE);

        assertThat(world).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"WAITING, ALIVE", "IN_FIGHT, ALIVE", "ALIVE, ALIVE"})
    void restart_shouldForgetARaidThatWasNotOver(BossStatus before, BossStatus after) {
        bosses.status = before;

        play.start();

        assertThat(bosses.status).isEqualTo(after);
        assertThat(open).contains(ENTRANCE);
        assertThat(world).isEmpty();
    }

    @Test
    void gameMaster_shouldSkipTheGathering_thenAWave_andEndTheRaid() {
        enter();
        assertThat(operate(BossFight::skipWaiting)).isTrue();
        assertThat(bosses.status).isEqualTo(BossStatus.IN_FIGHT);
        assertThat(operate(BossFight::skipWaiting)).isFalse();
        assertThat(operate(BossFight::removeMinions)).isFalse();

        elapse(OPENING.plus(A_MINUTE));
        assertThat(operate(BossFight::removeMinions)).isTrue();
        assertThat(alive(FALSE_BELETH)).isZero();
        assertThat(operate(BossFight::respawn)).isFalse();
        assertThat(operate(BossFight::abort)).isTrue();

        assertThat(bosses.status).isEqualTo(BossStatus.ALIVE);
        assertThat(operate(BossFight::abort)).isFalse();
        elapse(A_MINUTE.multipliedBy(2));
        assertThat(world).as("the next wave does not come any more").isEmpty();
    }

    @Test
    void skippedGathering_shouldNotBringTheSceneTwice() {
        enter();
        operate(BossFight::skipWaiting);

        elapse(GATHERING.plusSeconds(10));

        assertThat(told).filteredOn(CameraMoved.class::isInstance).hasSize(19);
    }

    @Test
    void gameMaster_shouldCallHimBack_onlyWhenHeIsDead() {
        win();
        assertThat(operate(BossFight::abort)).isFalse();
        assertThat(bosses.status).isEqualTo(BossStatus.DEAD);

        assertThat(operate(BossFight::respawn)).isTrue();

        verify(bosses.service).returnNow(BELETH);
    }

    private boolean operate(Predicate<BossFight> order) {
        return WorldLoopExtension.<Boolean>callInPass(() -> order.test(script));
    }
}
