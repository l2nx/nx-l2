/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.PaganTemple;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.combat.StandIns;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.view.CameraMoved;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.message.view.SoundPlayedAt;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
class AndreasVanHalterTest {
    // A loop per test: a raid leaves its timers scheduled.
    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private static final int ANDREAS = 29062;
    private static final int OFFERING = 32038;
    private static final int GATEKEEPER = 32051;
    private static final int CAMERA = 13014;
    private static final int[] GUARDS = {22175, 22176, 22188, 22189};
    private static final int BALCONY_DOOR = 19160014;
    private static final int OTHER_BALCONY_DOOR = 19160015;
    private static final int RIGHT_ALTAR_DOOR = 19160016;
    private static final int LEFT_ALTAR_DOOR = 19160017;
    private static final Duration A_MINUTE = Duration.ofMinutes(1);

    private final Spawns spawns = mock(Spawns.class);
    private final Movements movements = mock(Movements.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Casting casting = mock(Casting.class);
    private final Map<Integer, Door> doors = new HashMap<>();
    private final Map<Integer, Boolean> open = new HashMap<>();
    private final List<Attackable> brought = new ArrayList<>();
    private final Map<Npc, Location> places = new HashMap<>();
    private final Map<Integer, Npc> byHandle = new HashMap<>();
    private final List<Npc> gone = new ArrayList<>();
    private final List<Object> shown = new ArrayList<>();
    private final List<AutoCloseable> bindings = new ArrayList<>();
    private int nextHandle = 1_000;
    private ScriptPlay play;
    private Player player;
    private Attackable andreas;

    @BeforeEach
    void setUp() {
        final MockedStatic<World> world = bind(mockStatic(World.class));
        world.when(() -> World.findObject(anyInt())).thenAnswer(call -> byHandle.get(call.<Integer>getArgument(0)));
        final MockedStatic<Doors> doorMoves = bind(mockStatic(Doors.class));
        doorMoves
                .when(() -> Doors.get(anyInt()))
                .thenAnswer(call -> doors.computeIfAbsent(call.getArgument(0), _ -> mock(Door.class)));
        doorMoves.when(() -> Doors.open(any())).thenAnswer(call -> open.put(numberOf(call.getArgument(0)), true));
        doorMoves.when(() -> Doors.close(any())).thenAnswer(call -> open.put(numberOf(call.getArgument(0)), false));
        final MockedStatic<Replication> sight = bind(mockStatic(Replication.class));
        sight.when(() -> Replication.emit(any(), any())).thenAnswer(call -> shown.add(call.getArgument(1)));

        play = bind(new ScriptPlay(new AndreasVanHalter(ScriptPlay.timers(), spawns, movements, ai, casting)));
        when(spawns.spawn(anyInt(), any())).thenAnswer(call -> {
            final Attackable npc = npc(call.getArgument(0));
            brought.add(npc);
            places.put(npc, call.getArgument(1));
            return npc;
        });
        doAnswer(call -> {
                    gone.add(call.getArgument(0));
                    byHandle.remove(call.<Npc>getArgument(0).getObjectId());
                    Lives.end(call.<Npc>getArgument(0));
                    return null;
                })
                .when(spawns)
                .despawn(any());
        player = play.player();
        andreas = npc(ANDREAS);
        when(andreas.calculateDistance2D(any(Door.class))).thenReturn(1_000.0);
        when(spawns.find(ANDREAS)).thenReturn(andreas);
        play.spawn(andreas);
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

    private int numberOf(Door door) {
        return doors.entrySet().stream()
                .filter(known -> known.getValue() == door)
                .findFirst()
                .orElseThrow()
                .getKey();
    }

    private Attackable npc(int npcId) {
        final Attackable npc = StandIns.withVitals(play.npc(npcId));
        final int handle = nextHandle++;
        when(npc.getObjectId()).thenReturn(handle);
        when(npc.getMaxHp()).thenReturn(1_000);
        when(npc.getLocation()).thenReturn(new Location(1, 2, 3));
        byHandle.put(handle, npc);
        return npc;
    }

    private void slayGuards(int number) {
        for (int i = 0; i < number; i++) {
            play.kill(player, GUARDS[i % GUARDS.length]);
        }
    }

    private List<Integer> kindsBrought() {
        return brought.stream().map(Npc::getId).toList();
    }

    private Attackable theOnly(int npcId) {
        return brought.stream()
                .filter(npc -> npc.getId() == npcId)
                .reduce((_, _) -> {
                    throw new AssertionError("two of " + npcId);
                })
                .orElseThrow();
    }

    private void assertAltarIsOpen(boolean isOpen) {
        assertThat(open)
                .containsExactlyInAnyOrderEntriesOf(Map.of(
                        BALCONY_DOOR,
                        !isOpen,
                        OTHER_BALCONY_DOOR,
                        !isOpen,
                        RIGHT_ALTAR_DOOR,
                        isOpen,
                        LEFT_ALTAR_DOOR,
                        isOpen));
    }

    @Test
    void ritual_shouldBeginWithThe16thGuard() {
        assertAltarIsOpen(false);
        slayGuards(15);
        assertThat(brought).isEmpty();

        slayGuards(1);

        assertThat(kindsBrought()).containsExactly(GATEKEEPER, GATEKEEPER, GATEKEEPER, GATEKEEPER, OFFERING);
        assertThat(brought.stream().limit(4).map(places::get))
                .containsExactly(
                        new Location(-17248, -54832, -10424, 16384),
                        new Location(-15547, -54835, -10424, 16384),
                        new Location(-18116, -54831, -10579, 16384),
                        new Location(-14645, -54836, -10577, 16384));
        assertThat(places.get(theOnly(OFFERING))).isEqualTo(new Location(-16384, -53197, -10439, 15992));
        assertAltarIsOpen(true);
    }

    @Test
    void guard_shouldNotCount_whileAndreasIsDead() {
        when(andreas.isDead()).thenReturn(true);
        slayGuards(15);
        when(andreas.isDead()).thenReturn(false);

        slayGuards(15);

        assertThat(brought).isEmpty();
    }

    @Test
    void guard_shouldNotCount_onceTheRitualHasBegun() {
        slayGuards(16);

        slayGuards(32);

        assertThat(kindsBrought()).hasSize(5);
    }

    @Test
    void ritual_shouldRunByItsTimes() {
        slayGuards(16);
        final Attackable offering = theOnly(OFFERING);

        play.pass(Duration.ofMillis(2_999));
        verifyNoInteractions(casting, movements);
        play.pass(Duration.ofMillis(1));
        final Attackable camera = theOnly(CAMERA);
        assertThat(places.get(camera)).isEqualTo(new Location(-16362, -53754, -10439));
        verify(movements).turn(andreas, 16384);
        verify(movements).immobilize(andreas);
        verify(casting).cast(andreas, offering, new SkillHolder(1168, 7));
        assertShown(
                SoundPlayedAt.effectFrom(andreas, new Location(1, 2, 3), "BS04_A"),
                picture(CameraMoved.of(camera, 1500, 88, 89, 0, 5000)));
        WorldLoopExtension.runInPass(() -> offering.vitals().setHp(1_000, 1_000));

        play.pass(Duration.ofMillis(300));
        assertShown(GestureShown.of(offering, 1), picture(CameraMoved.of(camera, 1500, 88, 89, 0, 5000)));
        assertThat(WorldLoopExtension.callInPass(() -> offering.vitals().hp())).isZero();

        play.pass(Duration.ofMillis(300));
        assertThat(gone).containsExactly(offering);
        assertShown(picture(CameraMoved.of(camera, 450, 88, 3, 5500, 5000)));

        play.pass(Duration.ofMillis(9_400));
        assertShown(picture(CameraMoved.of(camera, 500, 88, 4, 5000, 5000)));
        play.pass(Duration.ofSeconds(5));
        assertShown(picture(CameraMoved.of(camera, 3000, 88, 4, 6000, 5000)));

        play.pass(Duration.ofMillis(5_999));
        verify(movements, never()).letGo(any());
        play.pass(Duration.ofMillis(1));
        verify(movements).letGo(andreas);
        assertThat(gone).containsExactly(offering, camera);
        assertShown();
    }

    private static CameraMoved picture(CameraMoved picture) {
        return picture.inWidescreen();
    }

    private void assertShown(Object... events) {
        assertThat(shown).containsExactly(events);
        shown.clear();
    }

    @Test
    void death_shouldEndTheRitual_andShutTheAltar() {
        slayGuards(16);
        play.pass(Duration.ofSeconds(4));
        shown.clear();
        final Attackable fallenGatekeeper = brought.getFirst();
        when(fallenGatekeeper.isDead()).thenReturn(true);
        final List<Attackable> standing = brought.subList(1, 4);

        when(andreas.isDead()).thenReturn(true);
        play.kill(player, andreas);

        assertThat(gone).containsAll(standing).contains(theOnly(CAMERA)).doesNotContain(fallenGatekeeper);
        assertAltarIsOpen(false);
        play.pass(A_MINUTE);
        assertShown();
    }

    /** A handle names somebody else some time after its NPC is gone. */
    @Test
    void death_shouldLeaveAlone_whomTheRitualHasNotBrought() {
        slayGuards(16);
        final Attackable stranger = npc(GUARDS[0]);
        byHandle.put(brought.getFirst().getObjectId(), stranger);

        play.kill(player, andreas);

        assertThat(gone).containsExactlyElementsOf(brought.subList(1, 5));
    }

    @Test
    void ritual_shouldNotGoOn_whenAndreasDiesBeforeTheCurse() {
        slayGuards(16);
        when(andreas.isDead()).thenReturn(true);

        play.pass(Duration.ofSeconds(30));

        verifyNoInteractions(casting, movements);
        assertThat(kindsBrought()).doesNotContain(CAMERA);
    }

    @ParameterizedTest(name = "height {0}, {1} from the right door, {2} from the left: to {3}")
    @CsvSource({"-10500, 1, 1, -16393", "-10499, 200, 200, -15690", "-10499, 201, 200, -17150", "-10499, 201, 201, 0"})
    void blow_shouldFetchHim_fromWhereNobodyCanFightHim(int height, double right, double left, int x) {
        stands(height, right, left);

        play.attack(player, andreas, false);

        final Location place = switch (x) {
            case -16393 -> new Location(-16393, -53433, -10439);
            case -15690 -> new Location(-15690, -54030, -10439);
            case -17150 -> new Location(-17150, -54064, -10439);
            default -> null;
        };
        if (place == null) {
            verifyNoInteractions(movements);
        } else {
            verify(movements).teleport(andreas, place);
        }
    }

    @Test
    void blowThatKills_shouldLeaveHimWhereHeFell() {
        stands(-11_000, 0, 0);
        when(andreas.isDead()).thenReturn(true);

        play.attack(player, andreas, false);

        verifyNoInteractions(movements);
    }

    private void stands(int height, double right, double left) {
        when(andreas.getZ()).thenReturn(height);
        final Door rightDoor = doors.get(RIGHT_ALTAR_DOOR);
        final Door leftDoor = doors.get(LEFT_ALTAR_DOOR);
        when(andreas.calculateDistance2D(rightDoor)).thenReturn(right);
        when(andreas.calculateDistance2D(leftDoor)).thenReturn(left);
    }

    @Test
    void raid_shouldBeginAnew_afterFiveHoursWithoutABlow() {
        slayGuards(16);
        play.pass(Duration.ofSeconds(30));
        play.pass(Duration.ofHours(4));
        play.attack(player, andreas, false);
        gone.clear();

        play.pass(Duration.ofHours(4).plusMinutes(59));
        verify(ai, never()).giveUp(any());
        assertAltarIsOpen(true);

        play.pass(A_MINUTE);
        verify(ai).giveUp(andreas);
        assertThat(gone).containsExactlyInAnyOrderElementsOf(brought.subList(0, 4));
        assertAltarIsOpen(false);
        brought.clear();
        slayGuards(15);
        assertThat(brought).isEmpty();
        slayGuards(1);
        assertThat(brought).hasSize(5);

        clearInvocations(ai);
        play.pass(Duration.ofHours(4).plusMinutes(58));
        verifyNoInteractions(ai);
    }

    /** The five hours run anew from the ritual, or its end would never let him go. */
    @Test
    void ritual_shouldComeToItsEnd_whenFiveHoursAreNearlyOver() {
        play.pass(Duration.ofHours(4).plusMinutes(59).plusSeconds(50));
        slayGuards(16);

        play.pass(Duration.ofSeconds(3));
        play.pass(Duration.ofSeconds(21));
        verify(ai, never()).giveUp(any());
        verify(movements).letGo(andreas);
        assertAltarIsOpen(true);

        play.pass(Duration.ofHours(5));
        verify(ai).giveUp(andreas);
        assertAltarIsOpen(false);
    }

    @Test
    void raid_shouldGoOn_whileHeStrikes() {
        when(andreas.isAttackingNow()).thenReturn(true);

        play.pass(Duration.ofHours(5));

        verifyNoInteractions(ai);
    }

    @Test
    void nextRaid_shouldBeginFresh() {
        slayGuards(15);
        WorldLoopExtension.runInPass(() -> Lives.end(andreas));
        play.spawn(andreas);

        slayGuards(15);
        assertThat(brought).isEmpty();
        slayGuards(1);

        assertThat(brought).hasSize(5);
    }
}
