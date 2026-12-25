/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.zone.type;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.WorldLoader;
import app.l2nx.highfive.character.PlayTimes;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.data.xml.MapRegionData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.ZoneTestObjects;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ServerValuesFixture;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class NoRestartZoneTest {
    private static final Location TOWN = new Location(1, 2, 3);

    private final Player player = ZoneTestObjects.player(268_500_001);
    private MockedStatic<MapRegionData> regions;
    private MockedStatic<WorldLoader> loader;

    @BeforeEach
    void setUp() {
        ServerValuesFixture.startEmpty();
        final MapRegionData map = mock(MapRegionData.class);
        when(map.getTeleToLocation(any(), any())).thenReturn(TOWN);
        regions = mockStatic(MapRegionData.class);
        regions.when(MapRegionData::getInstance).thenReturn(map);
        loader = mockStatic(WorldLoader.class);
    }

    @AfterEach
    void close() {
        loader.close();
        regions.close();
    }

    /** Half an hour is granted, and any time in the first ten minutes of the server. */
    @ParameterizedTest(name = "away for {0} min, cleared {1} min ago, server up for {2} min")
    @CsvSource(
            nullValues = "-",
            value = {
                "29, -, 60, true",
                "31, -, 60, false",
                "31, -, 9, true",
                "5, 4, 60, false",
                "5, 5, 60, false",
                "5, 6, 60, true",
                "31, 1, 9, false",
                "31, 32, 9, true"
            })
    void wayOutAtEntry_shouldLetNobodyBackWhoLeftBeforeItWasCleared(
            int away, Integer cleared, int serverUp, boolean staysInside) {
        final Location wayOut = WorldLoopExtension.callInPass(() -> {
            final Instant now = Instant.ofEpochMilli(ClockBridge.wallMillis());
            serverUpFor(Duration.ofMinutes(serverUp));
            if (cleared != null) {
                at(now.minus(Duration.ofMinutes(cleared)), zone()::letNobodyBack);
            }
            PlayTimes.startWith(player, 0, now.minus(Duration.ofMinutes(away)));
            // The one that was cleared may have gone with its server.
            return zone().wayOutAtEntry(player);
        });

        assertThat(wayOut).isEqualTo(staysInside ? null : TOWN);
    }

    /** Whoever paid for the way in after the clearing keeps the place, though the login of that session is older. */
    @ParameterizedTest(name = "came in after the clearing: {0}")
    @ValueSource(booleans = {true, false})
    void wayOutAtEntry_shouldLeaveWhoCameInAfterTheClearing_whenTheServerCrashed(boolean cameInAfter) {
        final Location wayOut = WorldLoopExtension.callInPass(() -> {
            final Instant login = Instant.ofEpochMilli(ClockBridge.wallMillis());
            at(login, () -> PlayTimes.startWith(player, 0, login));
            at(login.plusSeconds(cameInAfter ? 60 : 120), zone()::letNobodyBack);
            at(login.plusSeconds(cameInAfter ? 120 : 60), () -> zone().onEnter(player));
            final Instant saved = PlayTimes.lastAccessOf(player);

            serverUpFor(Duration.ofMinutes(1));
            PlayTimes.startWith(player, 0, saved);
            return zone().wayOutAtEntry(player);
        });

        assertThat(wayOut).isEqualTo(cameInAfter ? null : TOWN);
    }

    private static NoRestartZone zone() {
        final NoRestartZone zone = new NoRestartZone(70_051);
        zone.setParameter("restartTime", "1800");
        zone.setParameter("restartAllowedTime", "600");
        return zone;
    }

    private void serverUpFor(Duration time) {
        loader.when(WorldLoader::getStartTime).thenReturn(ClockBridge.gameMillis() - time.toMillis());
    }

    private static void at(Instant wall, Runnable what) {
        try (MockedStatic<ClockBridge> clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS)) {
            clock.when(ClockBridge::wallMillis).thenReturn(wall.toEpochMilli());
            what.run();
        }
    }
}
