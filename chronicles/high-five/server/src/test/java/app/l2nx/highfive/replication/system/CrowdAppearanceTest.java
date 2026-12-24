/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.system;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.RecordingPort;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.status.PlayerStatus;
import app.l2nx.highfive.entity.actor.transform.Transform;
import app.l2nx.highfive.mechanics.stats.Stats;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.CrowdEvent.Kind;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.shape.Shapes;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.util.ReflectionTestUtils;

/** The risk the design names: a viewer that keeps an old appearance for ever, since nobody told it on becoming near. */
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CrowdAppearanceTest {
    private static final int VIEWERS = 9;
    private static final int NEAR = 3;
    private static final int STEPS = 120;
    private static final Duration REFRESH = Duration.ofSeconds(2);

    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private final Player shown = player(1);
    private final List<Player> viewers = new ArrayList<>();
    private final Map<ClientPort, Player> byPort = new IdentityHashMap<>();
    // The appearance each client has been sent last.
    private final Map<Player, Integer> known = new IdentityHashMap<>();
    private int current;
    private int transformation;

    @BeforeEach
    void world(Loop world) {
        doAnswer(call -> known.put(call.getArgument(0), current)).when(shown).sendInfo(any());
        for (int i = 0; i < VIEWERS; i++) {
            final Player viewer = player(10 + i);
            viewers.add(viewer);
            byPort.put(viewer.getPort(), viewer);
        }
        final CrowdProperties properties =
                CrowdProperties.builder().nearViewers(NEAR).nearRefresh(REFRESH).build();
        WorldLoopExtension.runInPass(() -> {
            World.addObject(shown);
            viewers.forEach(World::addObject);
            new CrowdReplication(
                            properties,
                            new ReplicationMetrics(new SimpleMeterRegistry()),
                            () -> 0,
                            (_, behind) -> behind.forEach(viewer -> known.put(viewer, current)))
                    .install(world);
        });
    }

    @AfterEach
    void leaveTheWorld() {
        WorldLoopExtension.runInPass(() -> {
            viewers.forEach(viewer -> WorldTestObjects.forget(viewer, shown));
            viewers.forEach(World::removeObject);
            World.removeObject(shown);
        });
    }

    @ParameterizedTest(name = "seed {0}")
    @ValueSource(ints = {1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12})
    void everyViewerThatSeesThePlayerWhole_shouldHaveItsCurrentAppearance_whateverHappened(int seed) {
        final Random random = new Random(seed);
        for (int step = 0; step < STEPS; step++) {
            WorldLoopExtension.runInPass(() -> act(random));
            assertNobodyWholeIsBehind("step " + step);
            if (random.nextInt(3) == 0) {
                WorldLoopExtension.passAfter(Duration.ofMillis(100L + random.nextInt(900)));
                assertNobodyWholeIsBehind("time after step " + step);
            }
        }
    }

    private void act(Random random) {
        final Player viewer = viewers.get(random.nextInt(VIEWERS));
        switch (random.nextInt(9)) {
            case 0, 1 -> WorldTestObjects.show(viewer, shown);
            case 2 -> WorldTestObjects.forget(viewer, shown);
            // Its number goes to the next one who sees something.
            case 8 -> viewer.clientView().clear();
            case 3, 4 -> stand(viewer, random.nextInt(4_000));
            case 5 -> Replication.showWhole(shown, viewer);
            case 6 -> changeAppearance(Kind.APPEARANCE);
            default -> {
                transformation++;
                final Transform next = mock(Transform.class);
                when(next.getDisplayId()).thenReturn(transformation);
                Shapes.set(shown, next);
                changeAppearance(
                        shown.crowd() != null && shown.crowd().changeShape(shown) ? Kind.SHAPE : Kind.APPEARANCE);
            }
        }
    }

    private void changeAppearance(Kind kind) {
        current++;
        Replication.toViewers(shown, kind, port -> known.put(byPort.get(port), current));
    }

    private void assertNobodyWholeIsBehind(String when) {
        WorldLoopExtension.runInPass(() -> {
            for (Player viewer : viewers) {
                if (viewer.clientView().contains(shown)
                        && (shown.crowd() == null || !shown.crowd().isFar(viewer))) {
                    assertThat(known.get(viewer))
                            .as("%s, viewer %d", when, viewer.getObjectId())
                            .isEqualTo(current);
                }
            }
        });
    }

    private static void stand(Player player, int x) {
        ReflectionTestUtils.setField(player, "location", new Location(x, 0, 0));
    }

    private static Player player(int objectId) {
        final Player player = mock(Player.class, withSettings().stubOnly().defaultAnswer(CALLS_REAL_METHODS));
        ReflectionTestUtils.setField(player, "objectId", objectId);
        ReflectionTestUtils.setField(player, "spawned", true);
        stand(player, 0);
        WorldTestObjects.giveView(player, objectId);
        doReturn(new RecordingPort()).when(player).getPort();
        doReturn(mock(PlayerStatus.class, withSettings().stubOnly()))
                .when(player)
                .getStatus();
        doReturn(null).when(player).getAI();
        doReturn(new Stats()).when(player).getStats();
        doReturn(false).when(player).isInOfflineMode();
        doReturn(false).when(player).isGM();
        doReturn(false).when(player).isTeleporting();
        doReturn(false).when(player).hasSummon();
        doReturn(true).when(player).isVisibleFor(any());
        return player;
    }
}
