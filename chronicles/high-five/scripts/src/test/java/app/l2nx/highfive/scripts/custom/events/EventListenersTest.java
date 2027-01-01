/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.custom.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.ListenersContainer;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerLogout;
import app.l2nx.highfive.mechanics.events.listeners.AbstractEventListener;
import app.l2nx.highfive.mechanics.events.listeners.ConsumerEventListener;
import app.l2nx.highfive.mechanics.script.Event;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.custom.events.EventEntryTest.OpenEvent;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.PLAYERS_PER_ADDRESS")
class EventListenersTest {
    private static final String EVENTS = "app.l2nx.highfive.scripts.custom.events.EventEntryTest#events";

    @ParameterizedTest
    @MethodSource(EVENTS)
    void participate_shouldListenForTheLogoutOfThePlayer(Class<? extends Event> type) {
        try (OpenEvent open = new OpenEvent(type)) {
            final Player player = participant();

            open.receive("Participate", null, player);

            assertThat(ownersOf(player, EventType.ON_PLAYER_LOGOUT)).containsExactly(open.event());
            assertThat(ownersOf(player, EventType.ON_CREATURE_DEATH)).isEmpty();
            WorldLoopExtension.runInPass(() -> player.getListeners(EventType.ON_PLAYER_LOGOUT)
                    .getFirst()
                    .executeEvent(new OnPlayerLogout(player), null));
            assertThat(open.registered()).isEmpty();
        }
    }

    @ParameterizedTest
    @MethodSource(EVENTS)
    void teleportToArena_shouldListenForTheDeathOfEachPlayer(Class<? extends Event> type) {
        final InstanceManager manager = mock(InstanceManager.class);
        when(manager.createDynamicInstance(anyInt())).thenReturn(mock(Instance.class));
        try (OpenEvent open = new OpenEvent(type);
                MockedStatic<InstanceManager> managers = mockStatic(InstanceManager.class);
                MockedStatic<Quest> _ = mockStatic(Quest.class);
                MockedConstruction<InstanceWorld> _ = mockConstruction(InstanceWorld.class);
                MockedConstruction<Party> _ = mockConstruction(Party.class)) {
            managers.when(InstanceManager::getInstance).thenReturn(manager);
            final List<Player> players =
                    Stream.generate(EventListenersTest::participant).limit(4).toList();
            open.registered().addAll(players);

            open.receive("TeleportToArena", null, null);

            assertThat(players)
                    .allSatisfy(player -> assertThat(ownersOf(player, EventType.ON_CREATURE_DEATH))
                            .containsExactly(open.event()));
        }
    }

    @ParameterizedTest
    @MethodSource(EVENTS)
    void cancelParticipation_shouldEndTheListenersOfThisEventAlone(Class<? extends Event> type) {
        try (OpenEvent open = new OpenEvent(type)) {
            final Player player = participant();
            open.registered().add(player);
            final Object another = new Object();
            for (EventType listened : List.of(EventType.ON_PLAYER_LOGOUT, EventType.ON_CREATURE_DEATH)) {
                for (Object owner : List.of(open.event(), another)) {
                    WorldLoopExtension.runInPass(
                            () -> player.addListener(new ConsumerEventListener(player, listened, _ -> {}, owner)));
                }
            }

            open.receive("CancelParticipation", null, player);

            assertThat(ownersOf(player, EventType.ON_PLAYER_LOGOUT)).containsExactly(another);
            assertThat(ownersOf(player, EventType.ON_CREATURE_DEATH)).containsExactly(another);
        }
    }

    /** With the listeners of a real one, and free to take part. */
    private static Player participant() {
        final Player player = mock(Player.class);
        when(player.getLevel()).thenReturn(85);
        when(player.isInventoryUnder80(false)).thenReturn(true);
        when(player.isOnlineInt()).thenReturn(1);
        final ListenersContainer listeners = new ListenersContainer();
        when(player.addListener(any())).thenAnswer(call -> listeners.addListener(call.getArgument(0)));
        when(player.getListeners(any())).thenAnswer(call -> listeners.getListeners(call.getArgument(0)));
        doAnswer(call -> {
                    listeners.removeListener(call.getArgument(0));
                    return null;
                })
                .when(player)
                .removeListener(any());
        doAnswer(call -> {
                    listeners.removeListenerIf(call.getArgument(0), call.getArgument(1));
                    return null;
                })
                .when(player)
                .removeListenerIf(any(), any());
        return player;
    }

    private static List<Object> ownersOf(Player player, EventType type) {
        return WorldLoopExtension.callInPass(() -> player.getListeners(type).stream()
                .map(AbstractEventListener::getOwner)
                .toList());
    }
}
