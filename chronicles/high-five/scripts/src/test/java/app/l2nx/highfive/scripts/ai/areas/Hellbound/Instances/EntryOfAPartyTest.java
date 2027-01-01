/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Hellbound.Instances;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.hellbound.Hellbound;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ServerValuesFixture;
import app.l2nx.highfive.scripts.ai.areas.Hellbound.Instances.UrbanArea.UrbanArea;
import app.l2nx.highfive.util.LocationUtil;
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
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class EntryOfAPartyTest {
    private static final int GATEKEEPER = 32_346;

    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private final InstanceManager instances = mock(InstanceManager.class);
    private final Player leader = mock(Player.class, RETURNS_DEEP_STUBS);
    private final Player member = mock(Player.class, RETURNS_DEEP_STUBS);

    @BeforeEach
    void bringThePartyToTheGate() {
        final MockedStatic<InstanceManager> managerOfInstances = mockStatic(InstanceManager.class);
        statics.add(managerOfInstances);
        managerOfInstances.when(InstanceManager::getInstance).thenReturn(instances);
        final Instance made = mock(Instance.class);
        when(instances.createDynamicInstance(anyInt())).thenReturn(made);
        when(instances.getInstance(anyInt())).thenReturn(made);
        final MockedStatic<LocationUtil> places = mockStatic(LocationUtil.class);
        statics.add(places);
        places.when(() -> LocationUtil.checkIfInRange(anyInt(), any(), any(), anyBoolean()))
                .thenReturn(true);
        ServerValuesFixture.startEmpty();
        WorldLoopExtension.runInPass(() -> new Hellbound().setLevel(11));

        final Party party = mock(Party.class);
        when(party.isLeader(leader)).thenReturn(true);
        doAnswer(call -> call.<Collection<Player>>getArgument(0).addAll(List.of(leader, member)))
                .when(party)
                .collectMembers(any());
        for (Player player : List.of(leader, member)) {
            when(player.getParty()).thenReturn(party);
            when(player.getLevel()).thenReturn(80);
            when(player.getInventory().getInventoryItemCount(anyInt(), anyInt(), anyBoolean()))
                    .thenReturn(1L);
        }
    }

    @AfterEach
    void closeStatics() {
        statics.forEach(MockedStatic::close);
    }

    @Test
    void enter_shouldOpenARun() {
        enter();

        verify(instances).createDynamicInstance(anyInt());
    }

    /** Such a member would belong to two runs, and come back to either. */
    @Test
    void enter_shouldBeRefused_whenAMemberBelongsToAnotherRun() {
        when(instances.getPlayerWorld(member)).thenReturn(mock(InstanceWorld.class));

        enter();

        verify(instances, never()).createDynamicInstance(anyInt());
    }

    private void enter() {
        // Everything but the way of the party inside.
        final UrbanArea script = mock(
                UrbanArea.class,
                call -> call.getMethod().getName().equals("onEnterInstance") ? null : call.callRealMethod());
        final Npc npc = mock(Npc.class);
        when(npc.getId()).thenReturn(GATEKEEPER);
        WorldLoopExtension.runInPass(() -> script.onTalk(npc, leader));
    }
}
