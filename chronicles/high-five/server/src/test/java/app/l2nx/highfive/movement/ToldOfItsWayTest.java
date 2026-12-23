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

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.LegacyPacket;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.ai.PlayerAI;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.WorldRegion;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.stat.PlayerStat;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.actor.templates.PlayerTemplate;
import app.l2nx.highfive.movement.system.MovementSystems;
import app.l2nx.highfive.movement.view.MovementStarted;
import app.l2nx.highfive.movement.view.MovementStopped;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.taskmanagers.CreatureFollowTaskManager;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.RepetitionInfo;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.springframework.test.util.ReflectionTestUtils;

/** An order that has gone to the client is carried out or called off by a word: whatever was ordered, both end at one place. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ToldOfItsWayTest {
    private static final int SPEED = 120;
    private static final int TICK_MILLIS = 100;
    private static final int BODY = 10;
    private static final int REACH = 36;
    /** Where the server ends a way before a target, and the client before the distance it was told. */
    private static final int TOLERANCE = 12;

    private final Player player = mock(Player.class, CALLS_REAL_METHODS);
    private final Client client = new Client();
    private final Npc keeper = npc(1_080, 1_174);
    private final Npc merchant = npc(1_000, 1_000);
    private final List<String> story = new ArrayList<>();
    private boolean registered;
    private boolean held;
    private boolean casts;

    /** Walks as it is told, at the speed of the server, and does nothing by itself. */
    private static final class Client implements ClientPort {
        double x = 1_000;
        double y = 1_040;
        double goalX = x;
        double goalY = y;
        final List<String> heard = new ArrayList<>();

        @Override
        public void emit(ViewEvent event) {
            switch (event) {
                case MovementStarted started -> {
                    x = started.place().x();
                    y = started.place().y();
                    switch (started.destination()) {
                        case Destination.Point point -> {
                            goalX = point.x();
                            goalY = point.y();
                        }
                        case Destination.Target target -> {
                            final double left = Math.hypot(
                                    target.place().x() - x, target.place().y() - y);
                            final double part = left == 0 ? 0 : Math.max(0, left - target.distance()) / left;
                            goalX = x + ((target.place().x() - x) * part);
                            goalY = y + ((target.place().y() - y) * part);
                        }
                    }
                    heard.add("go to %.0f %.0f".formatted(goalX, goalY));
                }
                case MovementStopped stopped -> {
                    x = stopped.place().x();
                    y = stopped.place().y();
                    goalX = x;
                    goalY = y;
                    heard.add("stand at %.0f %.0f".formatted(x, y));
                }
                default -> heard.add(event.getClass().getSimpleName());
            }
        }

        @Override
        public void emitAndClose(ViewEvent event) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void legacy(LegacyPacket packet) {}

        @Override
        public void legacyAndClose(LegacyPacket packet) {
            throw new UnsupportedOperationException();
        }

        void walks() {
            final double left = Math.hypot(goalX - x, goalY - y);
            final double step = SPEED * TICK_MILLIS / 1_000.0;
            final double part = left <= step ? 1 : step / left;
            x += (goalX - x) * part;
            y += (goalY - y) * part;
        }
    }

    private static Npc npc(int x, int y) {
        final Npc npc = mock(Npc.class);
        when(npc.getX()).thenReturn(x);
        when(npc.getY()).thenReturn(y);
        when(npc.isCreature()).thenReturn(true);
        when(npc.asCreature()).thenReturn(npc);
        when(npc.isNpc()).thenReturn(true);
        when(npc.getObjectId()).thenReturn(x);
        final NpcTemplate template = mock(NpcTemplate.class);
        when(template.getCollisionRadius()).thenReturn(BODY);
        when(npc.getTemplate()).thenReturn(template);
        return npc;
    }

    @BeforeEach
    void playerBetweenTwoNpcs() {
        final PlayerStat stat = mock(PlayerStat.class);
        when(stat.getMoveSpeed()).thenReturn((double) SPEED);
        ReflectionTestUtils.setField(player, "stat", stat);
        ReflectionTestUtils.setField(player, "location", new Location((int) client.x, (int) client.y, 0));
        final WorldRegion region = mock(WorldRegion.class);
        when(region.isActive()).thenReturn(true);
        doReturn(region).when(player).getWorldRegion();
        final PlayerTemplate template = mock(PlayerTemplate.class);
        when(template.getCollisionRadius()).thenReturn(BODY);
        doReturn(template).when(player).getTemplate();
        doReturn(true).when(player).isSpawned();
        doReturn(client).when(player).getPort();
        doReturn(false).when(player).isInsideZone(any());
        doReturn(false).when(player).isAllSkillsDisabled();
        doReturn(false).when(player).isAttackingNow();
        doReturn(false).when(player).isTransformed();
        doReturn(false).when(player).isDead();
        doReturn(false).when(player).isAlikeDead();
        doAnswer(_ -> held).when(player).isMovementDisabled();
        doAnswer(_ -> held).when(player).isControlBlocked();
        doAnswer(_ -> casts).when(player).isCastingNow();
        doNothing().when(player).setLastServerPosition(anyInt(), anyInt(), anyInt());
        doNothing().when(player).revalidateZone(anyBoolean());
        doNothing().when(player).forEachViewerPort(any());
        doNothing().when(player).doInteract(any());
        doNothing().when(player).abortAttack();
        final MovementSystems systems = mock(MovementSystems.class);
        doAnswer(_ -> registered = true).when(systems).registerMovingObject(any());
        WorldLoopExtension.runInPass(() -> {
            Movement.bind(systems);
            ReflectionTestUtils.setField(player, "ai", new PlayerAI(player));
        });
    }

    @AfterEach
    void unbind() {
        WorldLoopExtension.runInPass(() -> {
            player.getAI().stopFollow();
            Movement.bind(null);
        });
    }

    private void pass() {
        WorldLoopExtension.passAfter(Duration.ofMillis(TICK_MILLIS));
        WorldLoopExtension.runInPass(() -> {
            // As MovementSystems does.
            if (registered && player.updatePosition()) {
                registered = false;
                player.getAI().notifyActionArrived();
            }
            if (player.getAI().isFollowing()) {
                ReflectionTestUtils.invokeMethod(
                        CreatureFollowTaskManager.getInstance(), "follow", (Creature) player, REACH);
            }
        });
        client.walks();
    }

    private void order(String told, Runnable order) {
        final Location at = (Location) ReflectionTestUtils.getField(player, "location");
        client.heard.clear();
        WorldLoopExtension.runInPass(order);
        story.add("%s at %d %d, heard %s".formatted(told, at.getX(), at.getY(), client.heard));
    }

    private void anything(Random random) {
        final int x = 1_000 + random.nextInt(-20, 100);
        final int y = 1_000 + random.nextInt(-20, 200);
        final Npc npc = random.nextBoolean() ? keeper : merchant;
        switch (random.nextInt(12)) {
            case 0, 1 ->
                order("walk to %d %d".formatted(x, y), () -> player.getAI().setIntentionMoveTo(new Location(x, y, 0)));
            case 2, 3 ->
                order("go to the npc at " + npc.getX(), () -> player.getAI().setIntentionInteract(npc));
            case 4 ->
                order("follow the npc at " + npc.getX(), () -> player.getAI().setIntentionFollow(npc));
            case 9, 10 -> {
                final WorldObject item = mock(WorldObject.class);
                when(item.getX()).thenReturn(x);
                when(item.getY()).thenReturn(y);
                order("pick up at %d %d".formatted(x, y), () -> player.getAI().setIntentionPickUp(item));
            }
            case 11 ->
                order("sit or stand", () -> {
                    if (player.getAI().getIntention() == Intention.REST) {
                        player.getAI().setIntentionIdle();
                    } else {
                        player.getAI().setIntentionRest();
                    }
                });
            case 5 -> order("nothing more", () -> player.getAI().setIntentionIdle());
            case 6 -> order("stop", () -> player.stopMove(null));
            case 7 ->
                order(held ? "free" : "root", () -> {
                    held = !held;
                    if (held) {
                        player.getAI().notifyActionRooted();
                    }
                });
            default ->
                order(casts ? "the cast ends" : "cast", () -> {
                    casts = !casts;
                    if (casts) {
                        player.getAI().clientStopMoving(null);
                    } else {
                        player.getAI().notifyActionThink();
                    }
                });
        }
    }

    @RepeatedTest(300)
    void anyOrders_shouldLeaveTheClientWhereTheServerHasThePlayer(RepetitionInfo repetition) {
        final Random random = new Random(repetition.getCurrentRepetition());
        for (int i = 0; i < 12; i++) {
            anything(random);
            for (int passes = random.nextInt(8); passes > 0; passes--) {
                pass();
            }
        }
        held = false;
        casts = false;
        for (int i = 0; i < 60; i++) {
            pass();
        }

        final Location server = (Location) ReflectionTestUtils.getField(player, "location");
        assertThat(Math.hypot(client.x - server.getX(), client.y - server.getY()))
                .as(
                        "the server at %d %d, the client at %.0f %.0f after %s",
                        server.getX(), server.getY(), client.x, client.y, String.join("; ", story))
                .isLessThan(TOLERANCE);
    }
}
