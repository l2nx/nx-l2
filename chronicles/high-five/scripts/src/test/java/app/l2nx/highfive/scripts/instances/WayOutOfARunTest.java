/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.scripts.instances;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.CharacterValue;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.ai.areas.Hellbound.Instances.UrbanArea.UrbanArea;
import app.l2nx.highfive.scripts.instances.ChambersOfDelusion.Chamber;
import app.l2nx.highfive.util.LocationUtil;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

/** Two of a party have entered; the third one of it is somewhere else. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class WayOutOfARunTest {
    private static final int RUN = 7;
    private static final int OTHER_RUN = 8;
    private static final int TOMBSTONE = 32343;

    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private final InstanceManager manager = mock(InstanceManager.class);
    private final Instance instance = instance(RUN);
    private final InstanceWorld run = new InstanceWorld();
    private final InstanceWorld otherRun = new InstanceWorld();
    private final Npc npc = mock(Npc.class);
    private final Player leader = player(1, RUN);
    private final Player member = player(2, RUN);
    private final Player elsewhere = player(3, OTHER_RUN);

    @BeforeEach
    void enter() {
        when(manager.timersOf(anyInt())).thenAnswer(_ -> ScriptPlay.timers().with(Lives.begin()));
        open(InstanceManager.class).when(InstanceManager::getInstance).thenReturn(manager);
        final MockedStatic<World> world = open(World.class);
        for (Player player : List.of(leader, member, elsewhere)) {
            final int handle = player.getObjectId();
            world.when(() -> World.getPlayer(handle)).thenReturn(player);
        }
        final Instance other = instance(OTHER_RUN);
        when(manager.getInstance(RUN)).thenReturn(instance);
        when(manager.getInstance(OTHER_RUN)).thenReturn(other);
        when(manager.getWorld(npc)).thenReturn(run);
        when(manager.getPlayerWorld(any())).thenAnswer(call -> run.isAllowed(call.getArgument(0)) ? run : otherRun);
        WorldLoopExtension.runInPass(() -> {
            run.setInstance(instance);
            otherRun.setInstance(other);
            run.addAllowed(leader);
            run.addAllowed(member);
            otherRun.addAllowed(elsewhere);
        });
        final Party party = mock(Party.class);
        doAnswer(call -> call.<Collection<Player>>getArgument(0).addAll(List.of(leader, member, elsewhere)))
                .when(party)
                .collectMembers(any());
        when(party.getLeaderObjectId()).thenReturn(1);
        when(leader.getParty()).thenReturn(party);
    }

    @AfterEach
    void close() {
        statics.forEach(MockedStatic::close);
    }

    private <T> MockedStatic<T> open(Class<T> type) {
        final MockedStatic<T> opened = mockStatic(type);
        statics.add(opened);
        return opened;
    }

    private static Instance instance(int id) {
        final Instance instance = mock(Instance.class);
        when(instance.getId()).thenReturn(id);
        when(instance.getExitLoc()).thenReturn(new Location(1, 2, 3));
        return instance;
    }

    private static Player player(int objectId, int instanceId) {
        final Player player = mock(Player.class);
        when(player.getObjectId()).thenReturn(objectId);
        when(player.getInstanceId()).thenReturn(instanceId);
        when(player.isInInstance()).thenReturn(true);
        when(player.isOnline()).thenReturn(true);
        return player;
    }

    private void isOutOfTheRun(Player player) {
        verify(player).teleToLocation(any(), eq(0), anyInt());
        assertThat(WorldLoopExtension.<Boolean>callInPass(() -> run.isAllowed(player)))
                .isFalse();
    }

    private void isLeftAlone() {
        verify(elsewhere, never()).teleToLocation(any(), anyInt(), anyInt());
        assertThat(WorldLoopExtension.<Boolean>callInPass(() -> otherRun.isAllowed(elsewhere)))
                .isTrue();
    }

    /** Nobody here has a place to go back to, and the instance has no exit point: it puts them out itself, to town. */
    @Test
    void chamber_shouldLetTheInstanceEjectWhoIsInIt_whenTheyHaveNoPlaceToGoBackTo() {
        // Without a constructor the ids of its gatekeepers are 0, as that of the NPC.
        final Chamber chamber = mock(Chamber.class, CALLS_REAL_METHODS);
        when(instance.getExitLoc()).thenReturn(null);

        WorldLoopExtension.runInPass(() -> chamber.onEvent("go_out", npc, leader));

        for (Player player : List.of(leader, member)) {
            verify(instance).eject(player);
            verify(player, never()).teleToLocation(any(), anyInt(), anyInt());
            assertThat(WorldLoopExtension.<Boolean>callInPass(() -> run.isAllowed(player)))
                    .isFalse();
        }
        isLeftAlone();
    }

    @Test
    void chamber_shouldLeaveTheExitOfTheInstanceAlone_whenAPlayerGoesBackToWhereItCameFrom() {
        final Chamber chamber = mock(Chamber.class, CALLS_REAL_METHODS);
        WorldLoopExtension.runInPass(() -> {
            CharacterValue.named("ChambersOfDelusion", "returnX").set(leader, 100);
            CharacterValue.named("ChambersOfDelusion", "returnY").set(leader, 200);
            CharacterValue.named("ChambersOfDelusion", "returnZ").set(leader, 300);
        });

        WorldLoopExtension.runInPass(() -> chamber.onEvent("go_out", npc, leader));

        verify(leader).teleToLocation(eq(new Location(100, 200, 300)), eq(0), anyInt());
        assertThat(instance.getExitLoc()).isEqualTo(new Location(1, 2, 3));
    }

    /** The end of the instance puts out the dead. */
    @ParameterizedTest(name = "one of them is dead: {0}")
    @ValueSource(booleans = {true, false})
    void urbanArea_shouldSendAwayWhoIsInIt(boolean dead) {
        final UrbanArea area = mock(UrbanArea.class, CALLS_REAL_METHODS);
        final PlayerInventory bag = mock(PlayerInventory.class);
        when(npc.getId()).thenReturn(TOMBSTONE);
        when(leader.getInventory()).thenReturn(bag);
        when(bag.getInventoryItemCount(anyInt(), anyInt(), anyBoolean())).thenReturn(1L);
        when(member.isDead()).thenReturn(dead);
        open(LocationUtil.class)
                .when(() -> LocationUtil.checkIfInRange(anyInt(), any(), any(), eq(true)))
                .thenReturn(true);
        open(Items.class)
                .when(() -> Items.charge(any(), any(), anyInt(), anyLong(), any()))
                .thenReturn(true);

        WorldLoopExtension.runInPass(() -> area.onTalk(npc, leader));
        WorldLoopExtension.passAfter(Duration.ofSeconds(286));

        isOutOfTheRun(leader);
        if (dead) {
            verify(member, never()).teleToLocation(any(), anyInt(), anyInt());
        } else {
            isOutOfTheRun(member);
        }
        isLeftAlone();
        verify(instance).setDuration(300_000);
    }
}
