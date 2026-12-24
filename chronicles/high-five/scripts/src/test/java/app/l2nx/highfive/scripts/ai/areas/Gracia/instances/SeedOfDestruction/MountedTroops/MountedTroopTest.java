/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Gracia.instances.SeedOfDestruction.MountedTroops;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.holders.InstanceReenterTimeHolder;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceReenterType;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.PlayerPersistenceManager;
import app.l2nx.highfive.mechanics.script.InstanceScript;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.reflection.model.ReentryLocks;
import app.l2nx.highfive.reflection.repository.CharacterInstanceTimeRepository;
import app.l2nx.highfive.reflection.repository.ReentryTable;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import java.time.DayOfWeek;
import java.time.Instant;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;
import org.mockito.invocation.InvocationOnMock;

/** The four battles share one way in. The clock stands at noon of a Monday, the lock ends at 6:30. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class MountedTroopTest {
    private static final int EDRIC = 32527;
    private static final String GOOD_LUCK = "32527-entrance.html";
    private static final Instant NEXT_RESET = Instant.parse("2026-01-06T06:30:00Z");

    private final InstanceManager manager = mock(InstanceManager.class);
    private final Instance instance = mock(Instance.class);
    private final Party party = mock(Party.class);
    private final Player leader = member(1);
    private final Player member = member(2);
    private final Npc edric = mock(Npc.class);
    private final FloodProtectors limits = mock(FloodProtectors.class, _ -> true);
    private MockedStatic<InstanceManager> managers;
    private MockedStatic<World> world;
    private MockedStatic<PlayerPersistenceManager> persistences;

    private Player member(int handle) {
        final Player player = mock(Player.class);
        when(player.getObjectId()).thenReturn(handle);
        when(player.getLevel()).thenReturn(80);
        when(player.getParty()).thenReturn(party);
        when(player.getPort()).thenReturn(mock(ClientPort.class));
        when(player.getAppearance()).thenReturn(mock(PlayerAppearance.class));
        WorldLoopExtension.runInPass(() -> ReentryLocks.KEY.attach(player, new ReentryLocks()));
        return player;
    }

    @BeforeEach
    void setUp() {
        when(edric.getId()).thenReturn(EDRIC);
        final GameClient client = mock(GameClient.class);
        when(client.getFloodProtectors()).thenReturn(limits);
        when(leader.getClient()).thenReturn(client);
        when(party.getLeader()).thenReturn(leader);
        when(party.getMemberCount()).thenReturn(2);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(leader, member)))
                .when(party)
                .collectMembers(any());
        when(instance.getReenterType()).thenReturn(InstanceReenterType.ON_ENTER);
        when(instance.getReenterData())
                .thenReturn(Stream.of(DayOfWeek.values())
                        .map(day -> new InstanceReenterTimeHolder(day, 6, 30))
                        .toList());
        when(manager.createDynamicInstance(anyInt())).thenAnswer(call -> {
            when(instance.getTemplateId()).thenReturn(call.getArgument(0));
            return instance;
        });
        when(manager.getInstance(anyInt())).thenReturn(instance);
        managers = mockStatic(InstanceManager.class);
        managers.when(InstanceManager::getInstance).thenReturn(manager);
        new Reentries(mock(ReentryTable.class), mock(CharacterInstanceTimeRepository.class));
        final PlayerPersistenceManager persistence = mock(PlayerPersistenceManager.class);
        doAnswer(call -> {
                    call.<Consumer<Player>>getArgument(1).accept(World.getPlayer(call.<Integer>getArgument(0)));
                    return null;
                })
                .when(persistence)
                .applyToCharacter(anyInt(), any(), any());
        persistences = mockStatic(PlayerPersistenceManager.class);
        persistences.when(PlayerPersistenceManager::getInstance).thenReturn(persistence);
        world = mockStatic(World.class);
        world.when(() -> World.getPlayer(1)).thenReturn(leader);
        world.when(() -> World.getPlayer(2)).thenReturn(member);
    }

    @AfterEach
    void closeStatics() {
        persistences.close();
        world.close();
        managers.close();
    }

    /** The real {@code onEnterInstance} also fills the halls, which needs the world. */
    private Object answer(InvocationOnMock call) throws Throwable {
        return switch (call.getMethod().getName()) {
            case "onEnterInstance" -> {
                final InstanceWorld entered = call.getArgument(1);
                entered.addAllowed(leader);
                entered.addAllowed(member);
                yield null;
            }
            case "getHtm" -> "";
            default -> call.callRealMethod();
        };
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"Chamblains, 123", "Soldiers, 124", "Warriors, 125", "GreatWarriors, 126"})
    void enter_shouldTakeThePartyIntoOneInstance_andLockItUntilTheNextReset(String troop, int template)
            throws ReflectiveOperationException {
        final InstanceScript script = mock(
                Class.forName(getClass().getPackageName() + "." + troop + "MountedTroop")
                        .asSubclass(InstanceScript.class),
                this::answer);

        WorldLoopExtension.runInPass(() -> {
            assertThat(script.onEvent("enter", edric, leader)).isEqualTo(GOOD_LUCK);
            assertThat(Reentries.lockedUntil(leader, template)).isEqualTo(NEXT_RESET.toEpochMilli());
            assertThat(Reentries.lockedUntil(member, template)).isEqualTo(NEXT_RESET.toEpochMilli());

            assertThat(script.onEvent("enter", edric, leader))
                    .as("the second try of the day")
                    .isNull();
        });

        verify(manager).createDynamicInstance(template);
        verify(manager).addWorld(any());
    }

    @Test
    void enter_shouldTellThePartyTheReason_onlyWhileTheLeaderDoesNotAskTooFast() {
        final InstanceScript script = mock(ChamblainsMountedTroop.class, this::answer);
        when(member.getLevel()).thenReturn(1);
        when(limits.admits(PacketLimit.GROUP_CHANGE)).thenReturn(true, false);

        WorldLoopExtension.runInPass(() -> {
            script.onEvent("enter", edric, leader);
            script.onEvent("enter", edric, leader);
        });

        verify(party).tell(any(ViewEvent.class));
        verify(leader).tell(any(ViewEvent.class));
        verify(manager, never()).createDynamicInstance(anyInt());
    }
}
