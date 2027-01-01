/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Gracia.instances.SecretArea;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.movement.Movements;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SecretAreaTest {
    private static final int GINBY = 32_566;
    private static final int LELRIKIA = 32_567;
    private static final int SECRET_AREA = 117;
    private static final int ANOTHER_DUNGEON = 118;
    private static final int RUN = 300_001;
    private static final Location INSIDE = new Location(-23758, -8959, -5384);
    private static final Location FORTRESS = new Location(-185057, 242821, 1576);

    private final InstanceManager manager = mock(InstanceManager.class);
    private final Instance reflection = mock(Instance.class);
    private MockedStatic<InstanceManager> instances;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        when(reflection.getId()).thenReturn(RUN);
        when(manager.getInstance(RUN)).thenReturn(reflection);
        when(manager.getWorld(RUN)).thenReturn(mock(InstanceWorld.class));
        instances = mockStatic(InstanceManager.class);
        instances.when(InstanceManager::getInstance).thenReturn(manager);
        play = new ScriptPlay(new SecretArea(new Reflections(), new Movements()));
        player = play.player();
        doAnswer(call -> {
                    final int destination = call.getArgument(1);
                    when(player.getInstanceId()).thenReturn(destination);
                    return null;
                })
                .when(player)
                .teleToLocation(any(ILocational.class), anyInt(), anyInt());
    }

    @AfterEach
    void tearDown() {
        play.close();
        instances.close();
    }

    @Test
    void ginby_shouldLeadIntoARunOfThePlayersOwn() {
        when(manager.createDynamicInstance(SECRET_AREA)).thenReturn(reflection);
        when(reflection.getTemplateId()).thenReturn(SECRET_AREA);

        play.click(player, GINBY, "enter");

        final ArgumentCaptor<InstanceWorld> run = ArgumentCaptor.forClass(InstanceWorld.class);
        verify(manager).addWorld(run.capture());
        assertThat(WorldLoopExtension.callInPass(() -> run.getValue().isAllowed(player)))
                .isTrue();
        verify(player).teleToLocation(INSIDE, RUN, 0);
        assertThat(play.pagesOf(player)).containsExactly("32566-01.html");
    }

    @Test
    void ginby_shouldLeadBackIntoTheRunThePlayerBelongsTo() {
        belongTo(SECRET_AREA);

        play.click(player, GINBY, "enter");

        verify(manager, never()).createDynamicInstance(anyInt());
        verify(player).teleToLocation(INSIDE, RUN, 0);
        assertThat(play.pagesOf(player)).containsExactly("32566-01.html");
    }

    @Test
    void ginby_shouldLeadNowhereAndShowNoPage_whileThePlayerBelongsToAnotherDungeon() {
        belongTo(ANOTHER_DUNGEON);
        when(reflection.getPlayerCount()).thenReturn(1);

        play.click(player, GINBY, "enter");

        verify(player.getPort()).emit(MessageShown.of(MessageKey.IN_ANOTHER_INSTANCE_ZONE));
        verify(player, never()).teleToLocation(any(ILocational.class), anyInt(), anyInt());
        assertThat(play.pagesOf(player)).isEmpty();
    }

    @Test
    void lelrikia_shouldSendBackToTheFortress_andThePlayerMayReturn() {
        final InstanceWorld run = belongTo(SECRET_AREA);
        when(player.getInstanceId()).thenReturn(RUN);

        play.click(player, LELRIKIA, "exit");

        verify(player).teleToLocation(FORTRESS, true);
        assertThat(WorldLoopExtension.callInPass(() -> run.isAllowed(player))).isTrue();
        assertThat(play.pagesOf(player)).containsExactly("32567-01.html");
    }

    private InstanceWorld belongTo(int template) {
        when(reflection.getTemplateId()).thenReturn(template);
        final InstanceWorld run = WorldLoopExtension.callInPass(() -> {
            final InstanceWorld entered = new InstanceWorld();
            entered.setInstance(reflection);
            entered.addAllowed(player);
            return entered;
        });
        when(manager.getPlayerWorld(player)).thenReturn(run);
        when(manager.getWorld(RUN)).thenReturn(run);
        return run;
    }
}
