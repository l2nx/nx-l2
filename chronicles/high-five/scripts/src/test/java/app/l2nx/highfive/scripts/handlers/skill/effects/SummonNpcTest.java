/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.skill.effects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SummonNpcTest {
    private static final int MERCHANT_GOLEM = 13_128;

    private final Player player = mock(Player.class);
    private final Npc golem = mock(Npc.class);
    private int instanceOfTheSpawn;
    private int instanceOfTheGolem = -1;

    @ParameterizedTest(name = "instance {0}")
    @ValueSource(ints = {7, 0})
    void onStart_shouldPlaceTheNpcInTheInstanceOfThePlayer(int instanceId) {
        summon(instanceId, golem);

        assertThat(instanceOfTheGolem).isEqualTo(instanceId);
        verify(golem).setSummoner(player);
    }

    @Test
    void onStart_shouldEnd_whenTheInstanceHasClosedMeanwhile() {
        assertThatCode(() -> summon(7, null)).doesNotThrowAnyException();
    }

    private void summon(int instanceId, Npc appearing) {
        final NpcTemplate template = mock(NpcTemplate.class);
        when(template.getType()).thenReturn("Merchant");
        final NpcData npcs = mock(NpcData.class);
        when(npcs.getTemplate(MERCHANT_GOLEM)).thenReturn(template);
        when(player.isPlayer()).thenReturn(true);
        when(player.asPlayer()).thenReturn(player);
        when(player.getInstanceId()).thenReturn(instanceId);
        final SummonNpc effect =
                new SummonNpc(new StatSet(Map.of("name", "SummonNpc")), new StatSet(Map.of("npcId", MERCHANT_GOLEM)));

        try (MockedStatic<NpcData> data = mockStatic(NpcData.class);
                MockedConstruction<Spawn> _ = mockConstruction(Spawn.class, (spawn, _) -> {
                    doAnswer(call -> instanceOfTheSpawn = call.getArgument(0))
                            .when(spawn)
                            .setInstanceId(anyInt());
                    when(spawn.doSpawn(anyBoolean())).thenAnswer(_ -> {
                        instanceOfTheGolem = instanceOfTheSpawn;
                        return appearing;
                    });
                })) {
            data.when(NpcData::getInstance).thenReturn(npcs);
            WorldLoopExtension.runInPass(() -> effect.onStart(player, player, null));
        }
    }
}
