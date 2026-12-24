/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.action.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.actor.holders.creature.EffectList;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.session.GameContexts;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SelectTargetHandlerTest {
    private static final int OBJECT = 7;

    private final Player player = mock(Player.class);
    private final ClientPort port = mock(ClientPort.class);
    private final Creature monster = visible(mock(Creature.class));
    private final SelectTargetHandler handler = new SelectTargetHandler();
    private final MockedStatic<Vehicle> ships = mockStatic(Vehicle.class);

    @AfterEach
    void closeVehicle() {
        ships.close();
    }

    @BeforeEach
    void setUp() {
        when(player.getPort()).thenReturn(port);
        when(player.getEffectList()).thenReturn(mock(EffectList.class));
    }

    @Test
    void context_shouldBeThePlayerInTheWorld() {
        assertThat(handler.context()).isSameAs(GameContexts.WORLD);
    }

    @Test
    void handle_shouldSelectTheCreatureAndDoNothingWithIt() {
        select(monster);

        verify(monster).onAction(player, false);
        verify(monster, never()).onAction(player);
    }

    @Test
    void handle_shouldKeepTheProtectionAfterATeleport() {
        select(monster);

        verify(player, never()).onActionRequest();
    }

    @Test
    void handle_shouldDoNothing_whenTheCreatureIsTheTargetAlready() {
        when(player.getTargetId()).thenReturn(OBJECT);
        when(player.getTarget()).thenReturn(monster);

        select(monster);

        verifyCancelled(monster);
    }

    @Test
    void handle_shouldNotTouchWhatIsNoCreature() {
        final WorldObject item = visible(mock(WorldObject.class));

        select(item);

        verifyCancelled(item);
    }

    @Test
    void handle_shouldCancel_whenTheHandleNamesNothing() {
        select(null);

        verify(port).emit(ActionCancelled.INSTANCE);
    }

    @Test
    void handle_shouldCancel_whenThePlayerDoesNotSeeTheCreature() {
        when(monster.isVisibleFor(player)).thenReturn(false);

        select(monster);

        verifyCancelled(monster);
    }

    private void select(WorldObject found) {
        try (MockedStatic<World> world = Mockito.mockStatic(World.class)) {
            world.when(() -> World.findObject(OBJECT)).thenReturn(found);
            WorldLoopExtension.runInPass(() -> handler.handle(player, new SelectTarget(OBJECT)));
        }
    }

    private void verifyCancelled(WorldObject object) {
        verify(port).emit(ActionCancelled.INSTANCE);
        verify(object, never()).onAction(any(), anyBoolean());
        verify(object, never()).onAction(any());
    }

    private <T extends WorldObject> T visible(T object) {
        when(object.isTargetable()).thenReturn(true);
        when(object.isVisibleFor(player)).thenReturn(true);
        return object;
    }
}
