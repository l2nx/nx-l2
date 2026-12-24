/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.geo.GeoEngine;
import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.ai.SummonAI;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.ClientView;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldRegion;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.stat.SummonStat;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.actor.templates.PlayerTemplate;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.movement.system.MovementSystems;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.taskmanagers.CreatureFollowTaskManager;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.RepetitionInfo;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.springframework.test.util.ReflectionTestUtils;

/** {@link ToldOfItsWayTest} for a summon: its owner hears every word at once, somebody beside them the last of each interval. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SummonOnItsWayTest {
    private static final int SPEED = 120;
    private static final int TICK_MILLIS = 100;
    private static final int BODY = 10;
    private static final int REACH = 36;
    private static final int TOLERANCE = 12;

    private final Summon summon = mock(Summon.class, withSettings().stubOnly().defaultAnswer(CALLS_REAL_METHODS));
    private final Player owner = mock(Player.class, withSettings().stubOnly());
    private final WalkingClient ownersClient = new WalkingClient();
    private final WalkingClient viewer = new WalkingClient();
    private final List<String> story = new ArrayList<>();
    private boolean registered;
    private boolean held;

    @BeforeEach
    void summonBesideItsOwner() {
        final SummonStat stat = mock(SummonStat.class, withSettings().stubOnly());
        when(stat.getMoveSpeed()).thenReturn((double) SPEED);
        ReflectionTestUtils.setField(summon, "stat", stat);
        ReflectionTestUtils.setField(summon, "owner", owner);
        ReflectionTestUtils.setField(summon, "location", new Location((int) viewer.x, (int) viewer.y, 0));
        final WorldRegion region = mock(WorldRegion.class, withSettings().stubOnly());
        when(region.isActive()).thenReturn(true);
        doReturn(region).when(summon).getWorldRegion();
        final NpcTemplate template = mock(NpcTemplate.class, withSettings().stubOnly());
        when(template.getCollisionRadius()).thenReturn(BODY);
        doReturn(template).when(summon).getTemplate();
        doReturn(true).when(summon).isSpawned();
        doReturn(true).when(summon).getFollowStatus();
        doReturn(false).when(summon).isInsideZone(any());
        doReturn(false).when(summon).isAllSkillsDisabled();
        doReturn(false).when(summon).isAttackingNow();
        doReturn(false).when(summon).isCastingNow();
        doReturn(false).when(summon).isDead();
        doReturn(false).when(summon).isAlikeDead();
        doAnswer(_ -> held).when(summon).isMovementDisabled();
        doAnswer(_ -> held).when(summon).isControlBlocked();
        doNothing().when(summon).revalidateZone(anyBoolean());
        doNothing().when(summon).abortAttack();
        doAnswer(call -> {
                    final Consumer<ClientPort> send = call.getArgument(0);
                    send.accept(ownersClient);
                    send.accept(viewer);
                    return null;
                })
                .when(summon)
                .forEachViewerPort(any());

        final ClientView view = mock(ClientView.class, withSettings().stubOnly());
        when(view.contains(summon)).thenReturn(true);
        when(owner.clientView()).thenReturn(view);
        when(owner.getPort()).thenReturn(ownersClient);
        when(owner.getX()).thenReturn(1_080);
        when(owner.getY()).thenReturn(1_174);
        when(owner.isCreature()).thenReturn(true);
        when(owner.asCreature()).thenReturn(owner);
        final CreatureAI ownersMind = mock(CreatureAI.class, withSettings().stubOnly());
        doReturn(ownersMind).when(owner).getAI();
        final PlayerTemplate body = mock(PlayerTemplate.class, withSettings().stubOnly());
        when(body.getCollisionRadius()).thenReturn(BODY);
        doReturn(body).when(owner).getTemplate();
        // Flat and open.
        final GeoEngine geo = mock(GeoEngine.class, withSettings().stubOnly());
        when(geo.canMove(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt()))
                .thenReturn(true);
        when(geo.reachable(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt()))
                .thenAnswer(call -> new GeoPoint(call.getArgument(3), call.getArgument(4), call.getArgument(5)));
        final MovementSystems systems =
                mock(MovementSystems.class, withSettings().stubOnly());
        doAnswer(_ -> registered = true).when(systems).registerMovingObject(any());
        WorldLoopExtension.runInPass(() -> {
            Geo.bind(geo, null);
            Movement.bind(systems);
            ReflectionTestUtils.setField(summon, "ai", new SummonAI(summon));
        });
    }

    @AfterEach
    void unbind() {
        WorldLoopExtension.runInPass(() -> {
            summon.getAI().stopFollow();
            Movement.bind(null);
            Geo.bind(null, null);
        });
    }

    private void pass() {
        WorldLoopExtension.passAfter(Duration.ofMillis(TICK_MILLIS));
        WorldLoopExtension.runInPass(() -> {
            // As MovementSystems does.
            if (registered && summon.updatePosition()) {
                registered = false;
                summon.getAI().notifyActionArrived();
            }
            if (summon.getAI().isFollowing()) {
                ReflectionTestUtils.invokeMethod(
                        CreatureFollowTaskManager.getInstance(), "follow", (Creature) summon, REACH);
            }
        });
        ownersClient.walks();
        viewer.walks();
    }

    private void order(String told, Runnable order) {
        final Location at = (Location) ReflectionTestUtils.getField(summon, "location");
        ownersClient.heard.clear();
        WorldLoopExtension.runInPass(order);
        story.add("%s at %d %d, heard %s".formatted(told, at.getX(), at.getY(), ownersClient.heard));
    }

    private void anything(Random random) {
        final int x = 1_000 + random.nextInt(-20, 100);
        final int y = 1_000 + random.nextInt(-20, 200);
        switch (random.nextInt(10)) {
            case 0, 1, 2 ->
                order("go to %d %d".formatted(x, y), () -> summon.getAI().setIntentionMoveTo(new Location(x, y, 0)));
            case 3 -> order("come back", () -> summon.getAI().setIntentionFollow(owner));
            case 4 -> order("stop", summon::cancelAction);
            case 5 -> order("stay", () -> summon.getAI().setIntentionIdle());
            case 6 -> order("stand", () -> summon.stopMove(null));
            case 7, 8 -> {
                final GroundItem item = mock(GroundItem.class, withSettings().stubOnly());
                when(item.getX()).thenReturn(x);
                when(item.getY()).thenReturn(y);
                order("pick up at %d %d".formatted(x, y), () -> summon.getAI().setIntentionPickUp(item));
            }
            default ->
                order(held ? "free" : "root", () -> {
                    held = !held;
                    if (held) {
                        summon.getAI().notifyActionRooted();
                    }
                });
        }
    }

    @RepeatedTest(200)
    void anyOrders_shouldLeaveEveryClientWhereTheServerHasTheSummon(RepetitionInfo repetition) {
        final Random random = new Random(repetition.getCurrentRepetition());
        for (int i = 0; i < 12; i++) {
            anything(random);
            for (int passes = random.nextInt(8); passes > 0; passes--) {
                pass();
            }
        }
        held = false;
        for (int i = 0; i < 60; i++) {
            pass();
        }

        assertThatItStandsWithTheSummon("the owner's client", ownersClient);
        assertThatItStandsWithTheSummon("a viewer", viewer);
    }

    private void assertThatItStandsWithTheSummon(String whose, WalkingClient copy) {
        final Location server = (Location) ReflectionTestUtils.getField(summon, "location");
        assertThat(Math.hypot(copy.x - server.getX(), copy.y - server.getY()))
                .as(
                        "the server at %d %d, %s at %.0f %.0f after %s",
                        server.getX(), server.getY(), whose, copy.x, copy.y, String.join("; ", story))
                .isLessThan(TOLERANCE);
    }
}
