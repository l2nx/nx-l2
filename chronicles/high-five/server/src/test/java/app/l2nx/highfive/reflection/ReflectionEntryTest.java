/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.reflection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.Parting;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.Replication;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ReflectionEntryTest {
    private static final int OF_BEFORE = 142;
    private static final int WANTED = 143;

    private final MockedStatic<InstanceManager> managers = mockStatic(InstanceManager.class);
    private final InstanceManager manager = mock(InstanceManager.class);
    private final Player player = mock(Player.class);
    private final ClientPort port = mock(ClientPort.class);
    private final List<String> arrivals = new ArrayList<>();

    @BeforeEach
    void setUp() {
        managers.when(InstanceManager::getInstance).thenReturn(manager);
        when(player.getPort()).thenReturn(port);
        final Instance made = instance(WANTED);
        when(manager.createDynamicInstance(WANTED)).thenReturn(made);
        when(manager.getInstance(WANTED)).thenReturn(made);
        final Instance before = instance(OF_BEFORE);
        when(manager.getInstance(OF_BEFORE)).thenReturn(before);
    }

    @AfterEach
    void close() {
        managers.close();
    }

    @Nested
    class Enter {
        @Test
        void enter_shouldOpenTheWantedRun_whenEverybodyHasLeftTheOneOfBefore() {
            belongsTo(OF_BEFORE, 0);

            enter();

            verify(manager).destroyInstance(OF_BEFORE);
            assertThat(arrivals).containsExactly(WANTED + " first true");
        }

        @Test
        void enter_shouldBeRefused_whileSomebodyIsInTheRunOfBefore() {
            belongsTo(OF_BEFORE, 1);

            enter();

            verify(port).emit(MessageShown.of(MessageKey.IN_ANOTHER_INSTANCE_ZONE));
            verify(manager, never()).destroyInstance(anyInt());
            assertThat(arrivals).isEmpty();
        }

        @Test
        void enter_shouldLeadBackIntoTheOwnRun() {
            belongsTo(WANTED, 0);

            enter();

            verify(manager, never()).createDynamicInstance(anyInt());
            assertThat(arrivals).containsExactly(WANTED + " first false");
        }
    }

    /** A leader with a second and a third member, whom the parting brings in as soon as it is asked. */
    @Nested
    class EnterTogether {
        private static final Location PLACE = new Location(1, 2, 3);

        private final Player second = member("Second");
        private final Player third = member("Third");
        private final List<Player> group = List.of(player, second, third);
        private final MockedStatic<Reentries> reentries = mockStatic(Reentries.class);
        private final MockedStatic<Replication> replication = mockStatic(Replication.class);
        private final MockedStatic<Parting> partings = mockStatic(Parting.class);

        @BeforeEach
        void bringThemAtOnce() {
            final GameClient client = mock(GameClient.class, RETURNS_DEEP_STUBS);
            when(client.getFloodProtectors().admits(any())).thenReturn(true);
            when(player.getClient()).thenReturn(client);
            partings.when(() -> Parting.sendAway(any(), any(), any())).thenAnswer(call -> {
                final Predicate<Player> stillDue = call.getArgument(1);
                final Consumer<Player> piece = call.getArgument(2);
                call.<Iterable<Player>>getArgument(0).forEach(member -> {
                    if (stillDue.test(member)) {
                        piece.accept(member);
                    }
                });
                return null;
            });
        }

        @AfterEach
        void closeStatics() {
            partings.close();
            replication.close();
            reentries.close();
        }

        private Player member(String name) {
            final Player member = mock(Player.class, RETURNS_DEEP_STUBS);
            when(member.getObjectId()).thenReturn(name.hashCode());
            when(member.getAppearance().getVisibleName()).thenReturn(name);
            return member;
        }

        private EntryOutcome enter(EntryRule... rules) {
            return WorldLoopExtension.callInPass(
                    () -> ReflectionEntry.enterTogether(player, group, WANTED, _ -> PLACE, _ -> true, rules));
        }

        @Test
        void group_shouldEnterOneRun() {
            assertThat(enter()).isEqualTo(EntryOutcome.NEW);

            verify(manager, times(1)).createDynamicInstance(WANTED);
            for (Player member : group) {
                verify(member, times(1)).teleToLocation(PLACE, WANTED, 0);
            }
        }

        @Test
        void leader_shouldGoBackAlone_intoTheOwnRun() {
            belongsTo(player, WANTED, 1);

            assertThat(enter((_, _) -> new Refusal())).isEqualTo(EntryOutcome.RETURNED);

            verify(player).teleToLocation(PLACE, WANTED, 0);
            verify(second, never()).teleToLocation(any(), anyInt(), anyInt());
            verify(manager, never()).createDynamicInstance(anyInt());
        }

        @Test
        void group_shouldStayOutside_whenTheScriptDoesNotLetItBegin() {
            final EntryOutcome outcome = WorldLoopExtension.callInPass(
                    () -> ReflectionEntry.enterTogether(player, group, WANTED, _ -> PLACE, _ -> false));

            assertThat(outcome).isEqualTo(EntryOutcome.REFUSED);
            nobodyEntered();
        }

        @Test
        void group_shouldStayOutside_whileOneOfThemIsInAnotherRunWithSomebody() {
            belongsTo(third, OF_BEFORE, 1);

            assertThat(enter()).isEqualTo(EntryOutcome.REFUSED);

            isTold(MessageShown.of(MessageKey.IN_ANOTHER_INSTANCE_ZONE));
            nobodyEntered();
        }

        @Test
        void run_shouldBeForgotten_whenEverybodyHasLeftTheOneOfAMember() {
            belongsTo(third, OF_BEFORE, 0);

            assertThat(enter()).isEqualTo(EntryOutcome.NEW);

            verify(manager).destroyInstance(OF_BEFORE);
        }

        @Test
        void group_shouldStayOutside_untilTheResetOfAMember() {
            reentries.when(() -> Reentries.lockedNow(second)).thenReturn(List.of(WANTED));

            assertThat(enter()).isEqualTo(EntryOutcome.REFUSED);

            isTold(MessageShown.builder(MessageKey.C1_MAY_NOT_RE_ENTER_YET)
                    .player("Second")
                    .build());
            nobodyEntered();
        }

        @Test
        void gameMaster_shouldBeKeptOutByNoResetAndNoRule() {
            when(second.isGM()).thenReturn(true);
            reentries.when(() -> Reentries.lockedNow(second)).thenReturn(List.of(WANTED));

            assertThat(enter((_, member) -> member == second ? new Refusal() : null))
                    .isEqualTo(EntryOutcome.NEW);
        }

        @Test
        void gameMaster_shouldStayOutside_whileInAnotherRunWithSomebody() {
            when(second.isGM()).thenReturn(true);
            belongsTo(second, OF_BEFORE, 1);

            assertThat(enter()).isEqualTo(EntryOutcome.REFUSED);

            isTold(MessageShown.of(MessageKey.IN_ANOTHER_INSTANCE_ZONE));
            nobodyEntered();
        }

        @Test
        void groupOfAGameMaster_shouldStayOutside_untilTheResetOfAPlayer() {
            when(player.isGM()).thenReturn(true);
            reentries.when(() -> Reentries.lockedNow(second)).thenReturn(List.of(WANTED));

            assertThat(enter()).isEqualTo(EntryOutcome.REFUSED);

            nobodyEntered();
        }

        @Test
        void group_shouldHearOfTheFirstMemberOnly_whoDoesNotMeetARule() {
            when(player.getLevel()).thenReturn(80);
            when(second.getLevel()).thenReturn(74);
            when(third.getLevel()).thenReturn(73);

            assertThat(enter(EntryRule.fromLevel(75))).isEqualTo(EntryOutcome.REFUSED);

            isTold(MessageShown.builder(MessageKey.C1_S_LEVEL_DOES_NOT_CORRESPOND_TO_THE_REQUIREMENTS_FOR_ENTRY)
                    .player("Second")
                    .build());
            nobodyEntered();
        }

        private void isTold(ViewEvent refusal) {
            replication.verify(() -> Replication.tell(group, refusal));
            replication.verifyNoMoreInteractions();
        }

        private void nobodyEntered() {
            verify(manager, never()).createDynamicInstance(anyInt());
            verify(manager, never()).destroyInstance(anyInt());
            for (Player member : group) {
                verify(member, never()).teleToLocation(any(), anyInt(), anyInt());
            }
        }

        private record Refusal() implements ViewEvent {}
    }

    private void belongsTo(int template, int playersInside) {
        belongsTo(player, template, playersInside);
    }

    private void belongsTo(Player player, int template, int playersInside) {
        final InstanceWorld run = mock(InstanceWorld.class);
        when(run.getTemplateId()).thenReturn(template);
        when(run.getInstanceId()).thenReturn(template);
        when(run.getPlayersCount()).thenReturn(playersInside);
        when(manager.getPlayerWorld(player)).thenReturn(run);
    }

    private static Instance instance(int template) {
        final Instance instance = mock(Instance.class);
        when(instance.getId()).thenReturn(template);
        when(instance.getTemplateId()).thenReturn(template);
        return instance;
    }

    private void enter() {
        WorldLoopExtension.runInPass(() -> ReflectionEntry.enter(
                player,
                WANTED,
                any -> true,
                (who, run, first) -> arrivals.add(run.getTemplateId() + " first " + first)));
    }
}
