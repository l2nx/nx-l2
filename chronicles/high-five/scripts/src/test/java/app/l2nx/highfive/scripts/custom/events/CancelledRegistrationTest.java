/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.custom.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.character.PlayersPerAddressSettings;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.AntiFeedManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.script.Event;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.scripts.custom.events.CaptureTheFlag.CtF;
import app.l2nx.highfive.scripts.custom.events.Deathmatch.Deathmatch;
import app.l2nx.highfive.scripts.custom.events.TeamVsTeam.TvT;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

/** A page with the link stays open in the client, also for a player who has registered for another event since. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.PLAYERS_PER_ADDRESS")
class CancelledRegistrationTest {
    private final ChangedSetting<PlayersPerAddressSettings> perAddress = ChangedSetting.of(
            GameSettings.PLAYERS_PER_ADDRESS, new PlayersPerAddressSettings(0, 0, 1, 0, 0, false, List.of()));
    private final AntiFeedManager addresses = mock(AntiFeedManager.class);
    private final Player player = mock(Player.class);
    private MockedStatic<AntiFeedManager> managers;
    private MockedStatic<ZoneManager> zones;

    @BeforeEach
    void oneForEachAddress() {
        managers = mockStatic(AntiFeedManager.class);
        managers.when(AntiFeedManager::getInstance).thenReturn(addresses);
        final ZoneManager everyZone = mock(ZoneManager.class, RETURNS_DEEP_STUBS);
        zones = mockStatic(ZoneManager.class);
        zones.when(ZoneManager::getInstance).thenReturn(everyZone);
        WorldLoopExtension.runInPass(() -> EventPlayers.register(player));
    }

    @AfterEach
    void restore() {
        zones.close();
        managers.close();
        perAddress.close();
    }

    @ParameterizedTest
    @ValueSource(classes = {Deathmatch.class, TvT.class, CtF.class})
    void cancel_shouldKeepThePlaceInAnotherEvent_whenThePlayerIsNotInThisOne(Class<? extends Event> type) {
        assertThat(cancel(type, Set.of())).isNull();

        verifyNoInteractions(addresses);
        assertThat(isRegistered()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(classes = {Deathmatch.class, TvT.class, CtF.class})
    void cancel_shouldFreeThePlaceOfTheAddress_whenThePlayerHasRegistered(Class<? extends Event> type) {
        assertThat(cancel(type, Set.of(player))).isEqualTo("registration-canceled.html");

        verify(addresses).removePlayer(AntiFeedManager.L2EVENT_ID, player);
        assertThat(isRegistered()).isFalse();
    }

    private boolean isRegistered() {
        return WorldLoopExtension.callInPass(() -> EventPlayers.isRegistered(player));
    }

    @SuppressWarnings("unchecked")
    private String cancel(Class<? extends Event> type, Set<Player> registered) {
        final Event event = mock(type, CALLS_REAL_METHODS);
        final Set<Player> players = (Set<Player>) ReflectionTestUtils.getField(type, "PLAYER_LIST");
        open(type, true);
        players.addAll(registered);
        try {
            return WorldLoopExtension.callInPass(() -> event.onEvent("CancelParticipation", null, player));
        } finally {
            players.clear();
            open(type, false);
        }
    }

    private static void open(Class<? extends Event> type, boolean open) {
        if (type == Deathmatch.class) {
            ReflectionTestUtils.setField(type, "EVENT_ACTIVE", open);
        } else {
            final Object state = ReflectionTestUtils.getField(type, "state");
            final Object[] states = state.getClass().getEnumConstants();
            assertThat(states[1]).hasToString("PARTICIPATING");
            ReflectionTestUtils.setField(type, "state", states[open ? 1 : 0]);
        }
    }
}
