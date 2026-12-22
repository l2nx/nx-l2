/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Defender;
import app.l2nx.highfive.entity.actor.instance.Door;
import app.l2nx.highfive.entity.actor.instance.FriendlyMob;
import app.l2nx.highfive.entity.actor.instance.Guard;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GeneralConfig")
class WorldRegionsOnDemandTest {
    private static final int SIDE = 1 << World.SHIFT_BY;
    // The middle of a region, so one side to the east is the middle of the next.
    private static final int X = SIDE / 2;
    private static final int Y = SIDE / 2;
    private static final int Z = World.Z_REGION_SIZE / 2;

    private final List<Object> sent = new ArrayList<>();
    private final int turnOnTime = GeneralConfig.GRID_NEIGHBOR_TURNON_TIME;
    private final int turnOffTime = GeneralConfig.GRID_NEIGHBOR_TURNOFF_TIME;
    private int nextObjectId = 0x7ffe_0700;

    @BeforeEach
    void emptyWorld() {
        GeneralConfig.GRID_NEIGHBOR_TURNON_TIME = 1;
        GeneralConfig.GRID_NEIGHBOR_TURNOFF_TIME = 90;
        WorldLoopExtension.runInPass(World::init);
    }

    @AfterEach
    void restore() {
        GeneralConfig.GRID_NEIGHBOR_TURNON_TIME = turnOnTime;
        GeneralConfig.GRID_NEIGHBOR_TURNOFF_TIME = turnOffTime;
        WorldLoopExtension.runInPass(World::init);
    }

    private class Thing extends WorldObject {
        private Thing() {
            super(nextObjectId++);
        }

        @Override
        public void sendInfo(Player player) {
            sent.add("info");
        }
    }

    private static void enter(WorldObject object, WorldRegion region) {
        region.addVisibleObject(object);
        World.addVisibleObject(object, region);
    }

    private Thing thingAt(int x, int y, int z) {
        final Thing thing = new Thing();
        thing.setXYZInvisible(x, y, z);
        thing.setSpawned(true);
        final WorldRegion region = World.regionAt(thing);
        thing.setWorldRegion(region);
        enter(thing, region);
        return thing;
    }

    private Player playerAt(int x, int y, int z) {
        final Player player = WorldTestObjects.player(nextObjectId++);
        final ClientPort port = mock(ClientPort.class);
        when(player.isSpawned()).thenReturn(true);
        when(player.getX()).thenReturn(x);
        when(player.getY()).thenReturn(y);
        when(player.getZ()).thenReturn(z);
        when(player.getPort()).thenReturn(port);
        doAnswer(call -> sent.add(call.<ViewEvent>getArgument(0))).when(port).emit(any());
        final WorldRegion region = World.regionAt(player);
        when(player.getWorldRegion()).thenReturn(region);
        enter(player, region);
        return player;
    }

    private Monster monsterAt(int x, int y, int z) {
        final Monster monster = mock(Monster.class);
        final CreatureAI ai = mock(CreatureAI.class);
        when(ai.getIntention()).thenReturn(Intention.IDLE);
        when(monster.getObjectId()).thenReturn(nextObjectId++);
        when(monster.isSpawned()).thenReturn(true);
        when(monster.isVisibleFor(any())).thenReturn(true);
        when(monster.isMonster()).thenReturn(true);
        when(monster.isCreature()).thenReturn(true);
        when(monster.asCreature()).thenReturn(monster);
        when(monster.getAI()).thenReturn(ai);
        when(monster.getX()).thenReturn(x);
        when(monster.getY()).thenReturn(y);
        when(monster.getZ()).thenReturn(z);
        enter(monster, World.regionAt(monster));
        return monster;
    }

    @Test
    void enter_shouldShowAndWakeAMonster_whenItsRegionAppearsNextToThePlayers() {
        WorldLoopExtension.runInPass(() -> playerAt(X, Y, Z));
        WorldLoopExtension.passAfter(Duration.ofSeconds(1));

        final Monster monster = WorldLoopExtension.callInPass(() -> monsterAt(X + SIDE, Y, Z));

        verify(monster).sendInfo(any());
        WorldLoopExtension.runInPass(() -> {
            verify(monster.getAI()).setIntentionActive();
            final WorldRegion region = World.findRegion(X + SIDE, Y, Z);
            assertThat(region.isActive()).isTrue();
            assertThat(region.areNeighborsActive()).isTrue();
            assertThat(World.findRegion(X, Y, Z).getSurroundingRegions()).contains(region);
        });
    }

    /** Else it fights only whom it has been hit by. */
    @ParameterizedTest(name = "{0}")
    @ValueSource(classes = {Defender.class, Guard.class, FriendlyMob.class})
    void enter_shouldWakeWhoLooksForEnemies_whenAPlayerSeesIt(Class<? extends Attackable> kind) {
        final Attackable guard = mock(kind);
        final CreatureAI ai = mock(CreatureAI.class);
        when(ai.getIntention()).thenReturn(Intention.IDLE);
        WorldLoopExtension.runInPass(() -> {
            playerAt(X, Y, Z);
            when(guard.getObjectId()).thenReturn(nextObjectId++);
            when(guard.isSpawned()).thenReturn(true);
            when(guard.isVisibleFor(any())).thenReturn(true);
            when(guard.isCreature()).thenReturn(true);
            when(guard.asCreature()).thenReturn(guard);
            when(guard.getAI()).thenReturn(ai);
            when(guard.getX()).thenReturn(X);
            when(guard.getY()).thenReturn(Y);
            when(guard.getZ()).thenReturn(Z);
            enter(guard, World.regionAt(guard));
        });

        verify(ai).setIntentionActive();
    }

    @Test
    void enter_shouldWakeTheRegionsAhead_whenAPlayerWalksOnIntoRegionsThatDidNotExist() {
        WorldLoopExtension.runInPass(() -> playerAt(X, Y, Z));
        WorldLoopExtension.passAfter(Duration.ofSeconds(1));

        WorldLoopExtension.runInPass(() -> {
            thingAt(X + (3 * SIDE), Y, Z);
            playerAt(X + SIDE, Y, Z);
            playerAt(X + (2 * SIDE), Y, Z);
        });
        WorldLoopExtension.passAfter(Duration.ofSeconds(1));

        WorldLoopExtension.runInPass(() ->
                assertThat(World.findRegion(X + (3 * SIDE), Y, Z).isActive()).isTrue());
    }

    @Test
    void enter_shouldWakeTheRegionsNextToTheFarEdge_whenThePlayerIsOnIt() {
        WorldLoopExtension.runInPass(() -> playerAt(World.WORLD_X_MAX, Y, Z));

        WorldLoopExtension.passAfter(Duration.ofSeconds(1));

        WorldLoopExtension.runInPass(() -> assertThat(
                        World.findRegion(World.WORLD_X_MAX - 1, Y, Z).isActive())
                .isTrue());
    }

    @Test
    void enter_shouldCountNobodyAroundARegionOnTheFarEdge_asNobodyCountsItsSleep() {
        WorldLoopExtension.runInPass(() -> playerAt(World.WORLD_X_MAX - 1, Y, Z));
        WorldLoopExtension.passAfter(Duration.ofSeconds(1));

        WorldLoopExtension.runInPass(() -> {
            thingAt(World.WORLD_X_MAX, Y, Z);

            final WorldRegion edge = World.findRegion(World.WORLD_X_MAX, Y, Z);
            assertThat(edge.isActive()).isFalse();
            assertThat(edge.areNeighborsActive()).isFalse();
        });
    }

    @Test
    void regionAt_shouldTakeTheHighestRegion_atAndAboveTheTopOfTheWorld() {
        WorldLoopExtension.runInPass(() -> {
            final Thing atTheTop = thingAt(X, Y, World.WORLD_Z_MAX);
            final Thing above = thingAt(X, Y, World.WORLD_Z_MAX + 1);

            assertThat(World.getVisibleObjects(atTheTop, Thing.class)).containsExactly(above);
        });
    }

    @Test
    void enter_shouldWakeANewRegionWithTheOthers_whenThePlayerHasJustCome() {
        final WorldRegion region = WorldLoopExtension.callInPass(() -> {
            playerAt(X, Y, Z);
            thingAt(X + SIDE, Y, Z);
            return World.findRegion(X + SIDE, Y, Z);
        });

        assertThat(WorldLoopExtension.callInPass(region::isActive)).isFalse();
        assertThat(WorldLoopExtension.callInPass(region::areNeighborsActive))
                .as("the region of the player is awake already")
                .isTrue();
        WorldLoopExtension.passAfter(Duration.ofSeconds(1));
        assertThat(WorldLoopExtension.callInPass(region::isActive)).isTrue();
    }

    @Test
    void enter_shouldFindTheRegionAwake_whenThePlayerComesBackBeforeItSleeps() {
        final Player player = WorldLoopExtension.callInPass(() -> playerAt(X, Y, Z));
        WorldLoopExtension.passAfter(Duration.ofSeconds(1));
        WorldLoopExtension.runInPass(() -> World.findRegion(X, Y, Z).removeVisibleObject(player));
        WorldLoopExtension.passAfter(Duration.ofSeconds(30));

        WorldLoopExtension.runInPass(() -> thingAt(X + SIDE, Y, Z));
        WorldLoopExtension.runInPass(() -> World.findRegion(X, Y, Z).addVisibleObject(player));
        WorldLoopExtension.passAfter(Duration.ofSeconds(90));

        WorldLoopExtension.runInPass(
                () -> assertThat(World.findRegion(X + SIDE, Y, Z).isActive()).isTrue());
    }

    @Test
    void areNeighborsActive_shouldCountEveryRegionOnce_whenTheySleepAndWakeAgain() {
        WorldLoopExtension.runInPass(() -> thingAt(X + (2 * SIDE), Y, Z));
        for (int visit = 0; visit < 3; visit++) {
            final Player player = WorldLoopExtension.callInPass(() -> playerAt(X, Y, Z));
            WorldLoopExtension.runInPass(() -> thingAt(X - SIDE, Y, Z));
            WorldLoopExtension.passAfter(Duration.ofSeconds(1));
            WorldLoopExtension.runInPass(() -> {
                assertThat(World.findRegion(X, Y, Z).areNeighborsActive()).isTrue();
                assertThat(World.findRegion(X - SIDE, Y, Z).areNeighborsActive())
                        .isTrue();
                assertThat(World.findRegion(X + (2 * SIDE), Y, Z).areNeighborsActive())
                        .as("next to an awake region that holds nothing")
                        .isTrue();
                World.findRegion(X, Y, Z).removeVisibleObject(player);
            });

            WorldLoopExtension.passAfter(Duration.ofSeconds(90));

            WorldLoopExtension.runInPass(() -> {
                assertThat(World.findRegion(X, Y, Z).areNeighborsActive()).isFalse();
                assertThat(World.findRegion(X - SIDE, Y, Z).areNeighborsActive())
                        .isFalse();
                assertThat(World.findRegion(X + (2 * SIDE), Y, Z).areNeighborsActive())
                        .isFalse();
            });
        }
    }

    @Test
    void enter_shouldLeaveTheRegionAsleep_whenNoPlayerIsNear() {
        WorldLoopExtension.runInPass(() -> {
            playerAt(X, Y, Z);
            thingAt(X + (2 * SIDE), Y, Z);

            assertThat(World.findRegion(X + (2 * SIDE), Y, Z).isActive()).isFalse();
        });
    }

    @Test
    void setXYZ_shouldKeepTheObjectShown_whenItMovesIntoARegionThatDidNotExist() {
        WorldLoopExtension.runInPass(() -> {
            final Player viewer = playerAt(X, Y, Z);
            final Thing thing = thingAt(X, Y, Z);
            sent.clear();

            thing.setXYZ(X + SIDE, Y, Z);

            assertThat(sent).isEmpty();
            assertThat(viewer.clientView().contains(thing)).isTrue();
            assertThat(World.getVisibleObjects(viewer, Thing.class)).containsExactly(thing);
        });
    }

    @Test
    void getVisibleObjects_shouldFindWhatIsAround_fromAPlaceWithoutARegion() {
        WorldLoopExtension.runInPass(() -> {
            final Thing thing = thingAt(X + SIDE, Y, Z);
            final Thing reference = new Thing();
            reference.setXYZInvisible(X, Y, Z);

            assertThat(World.getVisibleObjects(reference, Thing.class)).containsExactly(thing);
            assertThat(World.findRegion(X, Y, Z))
                    .as("a search creates no region")
                    .isNull();
        });
    }

    @Test
    void getVisibleObjects_shouldFindNobody_inAnEmptyWorld() {
        WorldLoopExtension.runInPass(() -> {
            final Thing reference = new Thing();
            reference.setXYZInvisible(X, Y, Z);

            assertThat(World.getVisibleObjects(reference, WorldObject.class)).isEmpty();
            assertThat(World.findRegion(X, Y, Z)).isNull();
        });
    }

    @Test
    void regionAt_shouldMakeADoorKnownAllAround() {
        WorldLoopExtension.runInPass(() -> {
            final Door door = mock(Door.class);
            when(door.isDoor()).thenReturn(true);
            when(door.asDoor()).thenReturn(door);
            when(door.getX()).thenReturn(X);
            when(door.getY()).thenReturn(Y);
            when(door.getZ()).thenReturn(Z);
            World.regionAt(door).addVisibleObject(door);

            assertThat(World.findRegion(X - SIDE, Y + SIDE, Z).hasDoors()).isTrue();
            assertThat(World.findRegion(X + (2 * SIDE), Y, Z)).isNull();
        });
    }

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource({
        World.WORLD_X_MIN + "," + World.WORLD_Y_MIN,
        (World.WORLD_X_MAX - 1) + "," + (World.WORLD_Y_MAX - 1),
    })
    void regionAt_shouldBelongToItsOwnSurroundings_atTheBordersOfTheWorld(int x, int y) {
        WorldLoopExtension.runInPass(() -> {
            final Thing first = thingAt(x, y, World.WORLD_Z_MIN);
            final Thing second = thingAt(x, y, World.WORLD_Z_MIN);

            assertThat(World.getVisibleObjects(first, Thing.class)).containsExactly(second);
        });
    }

    @Test
    void regionAt_shouldBelongToNobodysSurroundings_onTheFarEdge() {
        WorldLoopExtension.runInPass(() -> {
            final Thing inside = thingAt(World.WORLD_X_MAX - 1, Y, Z);
            final Thing onTheEdge = thingAt(World.WORLD_X_MAX, Y, Z);

            assertThat(World.getVisibleObjects(onTheEdge, Thing.class)).containsExactly(inside);
            assertThat(World.getVisibleObjects(inside, Thing.class)).isEmpty();
        });
    }
}
