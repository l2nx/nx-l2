/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.custom.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.DatapackSettings;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.partition.InTurns;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.custom.events.Elpies.Elpies;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GeneralConfig")
@ResourceLock("GameSettings.DATAPACK")
class ElpiesTest {
    private final ChangedSetting<DatapackSettings> customNpcs = ChangedSetting.of(GameSettings.DATAPACK);
    private final List<Npc> come = new ArrayList<>();
    private long nanos;

    @AfterEach
    void restore() {
        customNpcs.close();
    }

    @Test
    void onKill_shouldLeaveTheEventRunning_whenTheOthersHaveNotComeYet() {
        customNpcs.to("custom.npcs=true");
        final Elpies event = mock(Elpies.class, CALLS_REAL_METHODS);
        ReflectionTestUtils.setField(event, "turns", new InTurns());
        ReflectionTestUtils.setField(event, "elpies", new LinkedHashSet<>());
        final MassWork previous = MassWork.swap(new MassWork(() -> nanos));
        try (MockedStatic<World> _ = mockStatic(World.class);
                MockedStatic<Quest> quest = mockStatic(Quest.class, CALLS_REAL_METHODS)) {
            quest.when(() -> Quest.addSpawn(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyBoolean(), anyLong()))
                    .thenAnswer(_ -> {
                        // So long that the next one has to wait.
                        nanos += Duration.ofSeconds(1).toNanos();
                        come.add(mock(Npc.class));
                        return come.getLast();
                    });
            WorldLoopExtension.runInPass(() -> event.eventStart(null));
            assertThat(come).hasSize(1);

            WorldLoopExtension.runInPass(() -> event.onKill(come.getFirst(), mock(Player.class), false));
            WorldLoopExtension.passAfter(Duration.ofMillis(100));
            assertThat(come).as("the event goes on").hasSizeGreaterThan(1);

            WorldLoopExtension.runInPass(event::eventStop);
            final int comeBeforeTheEnd = come.size();
            WorldLoopExtension.passAfter(Duration.ofSeconds(10));
            assertThat(come).as("nobody comes after the end").hasSize(comeBeforeTheEnd);
            verify(come.getLast()).deleteMe();
        } finally {
            MassWork.swap(previous);
        }
    }
}
