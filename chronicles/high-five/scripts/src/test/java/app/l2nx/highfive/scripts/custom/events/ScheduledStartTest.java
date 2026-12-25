/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.custom.events;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.DatapackSettings;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.mechanics.script.Event;
import app.l2nx.highfive.mechanics.script.timers.TimerExecutor;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.schedule.RecurrenceSchedule;
import app.l2nx.highfive.scripts.custom.events.Elpies.Elpies;
import app.l2nx.highfive.scripts.custom.events.Rabbits.Rabbits;
import app.l2nx.highfive.scripts.custom.events.Race.Race;
import app.l2nx.highfive.util.StatSet;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GeneralConfig")
@ResourceLock("GameSettings.DATAPACK")
class ScheduledStartTest {
    private final ChangedSetting<DatapackSettings> customNpcs = ChangedSetting.of(GameSettings.DATAPACK);

    @AfterEach
    void restore() {
        customNpcs.close();
    }

    /** Nobody is there to be told, and an event that failed at it never came again. */
    @ParameterizedTest
    @ValueSource(classes = {Elpies.class, Rabbits.class, Race.class})
    void onTimerEvent_shouldPlanTheNextStart_whenThisOneIsRefused(Class<? extends Event> type) {
        customNpcs.to("custom.npcs=false");
        final Event event = mock(type, CALLS_REAL_METHODS);
        doReturn(type.getSimpleName()).when(event).getName();
        final TimerExecutor<String> timers = mock();
        doReturn(timers).when(event).getTimers();
        final StatSet params = new StatSet();
        params.set("Name", type.getSimpleName());
        params.set("Schedule", new RecurrenceSchedule("FREQ=DAILY;BYHOUR=20;BYMINUTE=0"));

        WorldLoopExtension.runInPass(() -> event.onTimerEvent("Schedule1", params, null, null));

        verify(timers).addTimer(eq("Schedule1"), eq(params), anyLong(), isNull(), isNull());
    }
}
