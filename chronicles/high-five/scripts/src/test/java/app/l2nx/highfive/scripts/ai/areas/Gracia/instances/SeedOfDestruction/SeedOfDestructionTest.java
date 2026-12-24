/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Gracia.instances.SeedOfDestruction;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.ai.PlayerAI;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.ScriptText;
import java.util.List;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class SeedOfDestructionTest {
    private final Party party = mock(Party.class);
    private final CommandChannel channel = mock(CommandChannel.class);
    private final Player leader = member();
    private final Player member = member();

    private Player member() {
        final Player player = mock(Player.class);
        when(player.getParty()).thenReturn(party);
        when(player.getAI()).thenReturn(mock(PlayerAI.class));
        return player;
    }

    @ParameterizedTest(name = "a command channel: {0}")
    @ValueSource(booleans = {true, false})
    void enterInstance_shouldWelcomeEachOfTheGroupOnce(boolean inAChannel) {
        // A game master enters without the conditions, also with a party of no channel.
        when(leader.isGM()).thenReturn(true);
        when(party.getCommandChannel()).thenReturn(inAChannel ? channel : null);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(leader, member)))
                .when(inAChannel ? channel : party)
                .collectMembers(any());
        final SeedOfDestruction script = mock(
                SeedOfDestruction.class,
                call -> "spawnState".equals(call.getMethod().getName()) ? null : call.callRealMethod());
        final Instance instance = mock(Instance.class);
        final InstanceManager manager = mock(InstanceManager.class);
        when(manager.createDynamicInstance(anyInt())).thenReturn(instance);
        when(manager.getInstance(anyInt())).thenReturn(instance);

        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<InstanceManager> managers = mockStatic(InstanceManager.class)) {
                managers.when(InstanceManager::getInstance).thenReturn(manager);
                script.enterInstance(leader, script.new teleCoord());
            }
        });

        verify(leader).tell(ScriptText.WELCOME_TO_SEED_OF_DESTRUCTION);
        verify(member).tell(ScriptText.WELCOME_TO_SEED_OF_DESTRUCTION);
    }
}
