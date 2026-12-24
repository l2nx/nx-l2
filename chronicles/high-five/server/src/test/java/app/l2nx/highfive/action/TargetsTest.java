/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.action;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.LegacyPacket;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.action.view.OwnTargetSelected;
import app.l2nx.highfive.action.view.TargetSelected;
import app.l2nx.highfive.entity.Crowd;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Helm;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.actor.instance.StaticObject;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.world.combat.Hostility;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class TargetsTest {
    private static final int PLAYER = 5;
    private static final int TARGET = 7;

    private final List<ViewEvent> own = new ArrayList<>();
    private final List<ViewEvent> seen = new ArrayList<>();
    private final Player player = mock(Player.class);

    @BeforeEach
    void setUp() {
        final ClientPort ownPort = collecting(own);
        final ClientPort viewerPort = collecting(seen);
        when(player.getObjectId()).thenReturn(PLAYER);
        when(player.getLevel()).thenReturn(20);
        when(player.getPort()).thenReturn(ownPort);
        doAnswer(call -> {
                    call.<Consumer<ClientPort>>getArgument(0).accept(viewerPort);
                    return null;
                })
                .when(player)
                .forEachViewerPort(any());
    }

    @Test
    void show_shouldShowTheTargetToThePlayer_andTellTheViewers() {
        final Creature target = target(Creature.class);

        show(target, true);

        assertThat(own)
                .containsExactly(OwnTargetSelected.builder()
                        .handle(TARGET)
                        .levelDifference(-9)
                        .hp(150)
                        .maxHp(300)
                        .build());
        assertThat(seen).singleElement().isInstanceOfSatisfying(TargetSelected.class, event -> {
            assertThat(event.handle()).isEqualTo(PLAYER);
            assertThat(event.targetHandle()).isEqualTo(TARGET);
        });
    }

    @Test
    void show_shouldShowAFarPlayerWhole_whenItIsSelected() {
        final Player selected = target(Player.class);
        final Crowd crowd = mock(Crowd.class);
        when(selected.crowd()).thenReturn(crowd);

        show(selected, false);

        verify(crowd).showWholeTo(player);
    }

    @Test
    void show_shouldNotColourTheName_whenAClickDoesNotAttack() {
        show(target(Creature.class), false);

        assertThat(own.getLast())
                .isInstanceOfSatisfying(
                        OwnTargetSelected.class,
                        event -> assertThat(event.levelDifference()).isZero());
    }

    @Test
    void show_shouldSelectTheHelmOfAnAirship() {
        final Vehicle ship = mock(Vehicle.class);
        final Helm helm = mock(Helm.class);
        when(helm.handle()).thenReturn(9);
        when(ship.helm()).thenReturn(helm);

        WorldLoopExtension.runInPass(() -> Targets.show(player, ship));

        assertThat(own.getLast())
                .isInstanceOfSatisfying(
                        OwnTargetSelected.class,
                        event -> assertThat(event.handle()).isEqualTo(9));
    }

    @Test
    void show_shouldSelectAThingWithoutHp() {
        final StaticObject sign = mock(StaticObject.class);
        when(sign.getObjectId()).thenReturn(TARGET);

        WorldLoopExtension.runInPass(() -> Targets.show(player, sign));

        assertThat(own)
                .containsExactly(OwnTargetSelected.builder().handle(TARGET).build());
        assertThat(seen).singleElement().isInstanceOf(TargetSelected.class);
    }

    private void show(Creature target, boolean attacks) {
        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<Hostility> hostility = mockStatic(Hostility.class)) {
                hostility.when(() -> Hostility.attacksOnClick(player, target)).thenReturn(attacks);
                Targets.show(player, target);
            }
        });
    }

    private static <T extends Creature> T target(Class<T> type) {
        final T target = mock(type);
        when(target.getObjectId()).thenReturn(TARGET);
        when(target.getLevel()).thenReturn(29);
        when(target.getCurrentHp()).thenReturn(150.7);
        when(target.getMaxHp()).thenReturn(300);
        return target;
    }

    private static ClientPort collecting(List<ViewEvent> events) {
        return new ClientPort() {
            @Override
            public void emit(ViewEvent event) {
                events.add(event);
            }

            @Override
            public void emitAndClose(ViewEvent event) {}

            @Override
            public void legacy(LegacyPacket packet) {}

            @Override
            public void legacyAndClose(LegacyPacket packet) {}
        };
    }
}
