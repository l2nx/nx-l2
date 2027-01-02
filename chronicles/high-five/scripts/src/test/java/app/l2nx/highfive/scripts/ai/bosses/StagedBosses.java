/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.bosses;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.raidboss.BossStatus;
import app.l2nx.highfive.raidboss.GrandBosses;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** The bosses of one script in a test: what is stored of them, and when the script wants them back. */
public final class StagedBosses {
    public final GrandBosses service = mock(GrandBosses.class);
    /** Those that have come, also when they are gone by now. */
    public final List<Attackable> came = new ArrayList<>();
    /** Where each of them has come. */
    public final List<Location> places = new ArrayList<>();

    public BossStatus status = BossStatus.ALIVE;
    public Instant comesBack;
    public Consumer<Attackable> whenOneComes = _ -> {};
    private Runnable comeBack;

    public StagedBosses(Supplier<ScriptPlay> play) {
        when(service.status(anyInt())).thenAnswer(_ -> status);
        doAnswer(call -> status = call.getArgument(1)).when(service).setStatus(anyInt(), any());
        when(service.find(anyInt())).thenAnswer(_ -> came.isEmpty() ? null : came.getLast());
        when(service.storedReturn(anyInt())).thenAnswer(_ -> comesBack);
        when(service.spawn(anyInt(), any()))
                .thenAnswer(call -> bring(play.get(), call.getArgument(0), call.getArgument(1)));
        when(service.restore(anyInt(), any()))
                .thenAnswer(call -> bring(play.get(), call.getArgument(0), call.getArgument(1)));
        doAnswer(call -> {
                    comesBack = call.getArgument(1);
                    comeBack = call.getArgument(2);
                    return null;
                })
                .when(service)
                .returnAt(anyInt(), any(), any());
        doAnswer(call -> {
                    status = BossStatus.DEAD;
                    comesBack = call.getArgument(1);
                    comeBack = call.getArgument(2);
                    return null;
                })
                .when(service)
                .died(anyInt(), any(), any());
    }

    private Attackable bring(ScriptPlay play, int id, Location place) {
        final Attackable boss = play.npc(id);
        Lives.begin(boss);
        whenOneComes.accept(boss);
        came.add(boss);
        places.add(place);
        return boss;
    }

    /** The time has come. */
    public void comeBack() {
        WorldLoopExtension.runInPass(comeBack);
    }

    /** From now on. */
    public Duration away() {
        return WorldLoopExtension.callInPass(
                () -> Duration.between(Instant.ofEpochMilli(ClockBridge.wallMillis()), comesBack));
    }
}
