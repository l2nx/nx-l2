/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.RecordingPort;
import app.l2nx.highfive.character.view.OwnStateShown;
import app.l2nx.highfive.character.view.OwnVitalsShown;
import app.l2nx.highfive.combat.Vitals;
import app.l2nx.highfive.entity.Crowd;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.status.CreatureStatus;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.PartyTestObjects;
import app.l2nx.highfive.party.view.PartyMemberChanged;
import app.l2nx.highfive.replication.RelationUpdates;
import app.l2nx.highfive.replication.StateChange;
import app.l2nx.highfive.replication.view.HealthShown;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class StateViewsTest {
    private final StateViews packets = new StateViews();

    @Nested
    class OwnState {
        @Test
        void send_shouldShowThePlayerItsWholeState() {
            final Player player = mock(Player.class);
            final ClientPort port = mock(ClientPort.class);
            when(player.controller()).thenReturn(player);
            when(player.getPort()).thenReturn(port);
            when(player.getObjectId()).thenReturn(7);

            WorldLoopExtension.runInPass(() -> packets.send(player, Set.of(StateChange.OWN_STATE)));

            verify(port).emit(argThat(event -> (event instanceof OwnStateShown state) && (state.handle() == 7)));
        }
    }

    @Nested
    class Appearance {
        private final Player player = mock(Player.class);
        private final Crowd crowd = mock(Crowd.class);
        private final ClientPort all = mock(ClientPort.class);
        private final ClientPort whole = mock(ClientPort.class);

        @BeforeEach
        void ports() {
            doAnswer(call -> {
                        call.<Consumer<ClientPort>>getArgument(0).accept(all);
                        return null;
                    })
                    .when(player)
                    .forEachViewerPort(any());
            doAnswer(call -> {
                        call.<Consumer<ClientPort>>getArgument(0).accept(whole);
                        return null;
                    })
                    .when(crowd)
                    .forEachWholePort(any());
        }

        @ParameterizedTest(name = "crowd {0}, new shape {1}: everybody {2}")
        @CsvSource({"false, false, true", "true, false, false", "true, true, true"})
        void send_shouldGoToEverybody_withoutACrowdOrWithANewShape(
                boolean crowded, boolean newShape, boolean everybody) {
            when(player.crowd()).thenReturn(crowded ? crowd : null);
            when(crowd.changeShape(player)).thenReturn(newShape);

            WorldLoopExtension.runInPass(() -> packets.send(player, Set.of(StateChange.APPEARANCE)));

            verify(everybody ? all : whole).emitShared(any());
            verify(everybody ? whole : all, never()).emitShared(any());
        }

        @ParameterizedTest(name = "crowd {0}")
        @ValueSource(booleans = {true, false})
        void send_shouldKeepAChangedAttackSpeedFromFarViewers(boolean crowded) {
            when(player.crowd()).thenReturn(crowded ? crowd : null);

            WorldLoopExtension.runInPass(() -> packets.send(player, Set.of(StateChange.SPEED)));

            verify(crowded ? whole : all).emitShared(any());
            verify(crowded ? all : whole, never()).emitShared(any());
        }
    }

    @Nested
    class RelationToViewers {
        private final Player player = mock(Player.class);

        @ParameterizedTest(name = "together with {0}")
        @EnumSource(
                value = StateChange.class,
                names = {"RELATION_TO_VIEWERS", "SPEED", "APPEARANCE"})
        void send_shouldAskTheViewersOnce_whateverElseHasChanged(StateChange other) {
            when(player.asPlayable()).thenReturn(player);

            try (MockedStatic<RelationUpdates> relations = mockStatic(RelationUpdates.class)) {
                WorldLoopExtension.runInPass(
                        () -> packets.send(player, EnumSet.of(StateChange.RELATION_TO_VIEWERS, other)));

                relations.verify(() -> RelationUpdates.tellViewersIfChanged(player));
            }
        }

        /** 2,500 who look different were 6 million questions without a new answer. */
        @Test
        void send_shouldAskNobody_whenOnlyTheLooksHaveChanged() {
            try (MockedStatic<RelationUpdates> relations = mockStatic(RelationUpdates.class)) {
                WorldLoopExtension.runInPass(() -> packets.send(player, Set.of(StateChange.APPEARANCE)));

                relations.verifyNoInteractions();
            }
        }

        @Test
        void send_shouldNotShowThePlayerAnew() {
            when(player.asPlayable()).thenReturn(player);

            try (MockedStatic<RelationUpdates> _ = mockStatic(RelationUpdates.class)) {
                WorldLoopExtension.runInPass(() -> packets.send(player, Set.of(StateChange.RELATION_TO_VIEWERS)));
            }

            verify(player, never()).forEachViewerPort(any());
        }
    }

    @Nested
    class TargetHealth {
        @ParameterizedTest(name = "HP bar moved {0}")
        @ValueSource(booleans = {true, false})
        void send_shouldTellThoseWhoHaveTheCreatureAsTarget_whenTheHpBarMoved(boolean moved) {
            final Creature monster = mock(Creature.class);
            when(monster.vitals()).thenReturn(vitals(moved));
            final CreatureStatus status = new CreatureStatus(monster);
            final Player selecting = mock(Player.class);
            final RecordingPort port = new RecordingPort();
            when(selecting.getPort()).thenReturn(port);
            when(monster.getStatus()).thenReturn(status);
            when(monster.getObjectId()).thenReturn(7);
            when(monster.getCurrentHp()).thenReturn(150.7);
            when(monster.getMaxHp()).thenReturn(1000);

            WorldLoopExtension.runInPass(() -> {
                status.addStatusListener(selecting);
                packets.send(monster, Set.of(StateChange.STATUS));
            });

            assertThat(port.events()).isEqualTo(moved ? List.of(new HealthShown(7, 150, 1000)) : List.of());
        }
    }

    @Nested
    class PlayerStatus {
        @ParameterizedTest(name = "HP bar moved {0}")
        @ValueSource(booleans = {true, false})
        void send_shouldTellThePlayerAlways_andThePartyWhenTheHpBarMoved(boolean moved) {
            final Player player = mock(Player.class);
            final ClientPort port = mock(ClientPort.class);
            when(player.getPort()).thenReturn(port);
            when(player.getObjectId()).thenReturn(7);
            final Party party = mock(Party.class);
            when(player.getParty()).thenReturn(party);
            PartyTestObjects.shownInAParty(player);
            when(player.vitals()).thenReturn(vitals(moved));
            when(player.getMaxHp()).thenReturn(1000);
            when(player.getMaxMp()).thenReturn(1000);
            when(player.getMaxCp()).thenReturn(1000);

            WorldLoopExtension.runInPass(() -> packets.send(player, Set.of(StateChange.STATUS)));

            verify(port).emit(argThat(event -> (event instanceof OwnVitalsShown shown) && (shown.handle() == 7)));
            verify(party, times(moved ? 1 : 0)).broadcastToPartyMembers(eq(player), any(PartyMemberChanged.class));
        }
    }

    /** Everything is full but for the HP, which have fallen by half or by less than a step of the bar. */
    private static Vitals vitals(boolean hpBarMoved) {
        return WorldLoopExtension.callInPass(() -> {
            final Vitals vitals = new Vitals();
            vitals.beginBars(1000, 1000, 1000);
            vitals.setHp(1000, 1000);
            vitals.setMp(1000, 1000);
            vitals.setCp(1000, 1000);
            vitals.hasHpBarMoved(1000);
            vitals.hasMpBarMoved(1000);
            vitals.hasCpBarMoved(1000);
            vitals.setHp(hpBarMoved ? 500 : 999, 1000);
            return vitals;
        });
    }
}
