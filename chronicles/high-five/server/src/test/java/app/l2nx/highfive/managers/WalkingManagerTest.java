/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class WalkingManagerTest {
    // A walk leaves loop timers behind, so each test gets a loop of its own.
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private static final int TARGET = 80_000;

    @TempDir
    Path dir;

    @Nested
    class ScheduledTasks {
        @Test
        void cancelMoving_shouldDropAndCancelThePendingArrival() throws IOException {
            final File file = routes("first.xml", "first", TARGET);
            final Npc walker = walker(TARGET);

            final List<Object> actual = withWalking(file, manager -> {
                final boolean tasksLeft = WorldLoopExtension.callInPass(() -> {
                    manager.startMoving(walker, "first");
                    manager.onArrived(walker);
                    manager.cancelMoving(walker);
                    return manager.hasScheduledTasks(walker);
                });
                WorldLoopExtension.passAfter(Duration.ofSeconds(1));
                return Arrays.asList(tasksLeft, WorldLoopExtension.callInPass(() -> manager.getRouteName(walker)));
            });

            assertThat(actual).containsExactly(false, null);
            verify(walker).setWalker(false);
        }

        @Test
        void cancelMoving_shouldDropAndCancelThePendingStartRetry() throws IOException {
            final File file = routes("first.xml", "first", TARGET);
            final Npc walker = walker(TARGET);
            final CreatureAI ai = walker.getAI();
            when(ai.getIntention()).thenReturn(Intention.MOVE_TO);

            final List<Object> actual = withWalking(file, manager -> {
                final boolean tasksLeft = WorldLoopExtension.callInPass(() -> {
                    manager.startMoving(walker, "first");
                    manager.cancelMoving(walker);
                    return manager.hasScheduledTasks(walker);
                });
                when(ai.getIntention()).thenReturn(Intention.ACTIVE);
                WorldLoopExtension.passAfter(Duration.ofSeconds(10));
                return Arrays.asList(tasksLeft, WorldLoopExtension.callInPass(() -> manager.getRouteName(walker)));
            });

            assertThat(actual).containsExactly(false, null);
        }

        @Test
        void onArrived_shouldDropTheArrival_whenItRan() throws IOException {
            final File file = routes("first.xml", "first", TARGET);
            final Npc walker = walker(TARGET);

            final boolean actual = withWalking(file, manager -> {
                WorldLoopExtension.runInPass(() -> {
                    manager.startMoving(walker, "first");
                    manager.onArrived(walker);
                });
                WorldLoopExtension.passAfter(Duration.ofSeconds(1));
                return WorldLoopExtension.callInPass(() -> manager.hasScheduledTasks(walker));
            });

            assertThat(actual).isFalse();
        }

        @Test
        void startMoving_shouldDropTheStartRetry_whenItRan() throws IOException {
            final File file = routes("first.xml", "first", TARGET);
            final Npc walker = walker(TARGET);
            final CreatureAI ai = walker.getAI();
            when(ai.getIntention()).thenReturn(Intention.MOVE_TO);

            final boolean actual = withWalking(file, manager -> {
                WorldLoopExtension.runInPass(() -> manager.startMoving(walker, "first"));
                when(ai.getIntention()).thenReturn(Intention.ACTIVE);
                WorldLoopExtension.passAfter(Duration.ofSeconds(10));
                return WorldLoopExtension.callInPass(() -> manager.hasScheduledTasks(walker));
            });

            assertThat(actual).isFalse();
        }
    }

    @Nested
    class OnArrived {
        @Test
        void onArrived_shouldScheduleNoArrival_whenTheLastNodeEndedAWalkThatDoesNotRepeat() throws IOException {
            final File file = routes("once.xml", "once", TARGET, 2, false);
            final Npc walker = walker(TARGET);

            final List<Object> actual = withWalking(file, manager -> {
                WorldLoopExtension.runInPass(() -> {
                    manager.startMoving(walker, "once");
                    manager.onArrived(walker);
                });
                WorldLoopExtension.passAfter(Duration.ofSeconds(1));
                final boolean tasksLeft = WorldLoopExtension.callInPass(() -> {
                    manager.onArrived(walker);
                    return manager.hasScheduledTasks(walker);
                });
                WorldLoopExtension.passAfter(Duration.ofSeconds(1));
                return Arrays.asList(tasksLeft, WorldLoopExtension.callInPass(() -> manager.getRouteName(walker)));
            });

            assertThat(actual).containsExactly(false, null);
        }
    }

    private static WalkingManager manager(File file) {
        return new WalkingManager() {
            @Override
            public void parseDatapackFile(String path) {
                parseFile(file);
            }
        };
    }

    private File routes(String fileName, String routeName, int targetId) throws IOException {
        return routes(fileName, routeName, targetId, 2, true);
    }

    private File routes(String fileName, String routeName, int targetId, int nodes, boolean repeat) throws IOException {
        final String schema = new File("data/xsd/Routes.xsd").toURI().toString();
        final Path file = dir.resolve(fileName);
        Files.writeString(file, """
            <?xml version="1.0" encoding="UTF-8"?>
            <routes xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xsi:noNamespaceSchemaLocation="%s">
                <route name="%s" repeat="%b" repeatStyle="cycle">
                    <target id="%d" spawnX="0" spawnY="0" spawnZ="0" />
                    %s
                </route>
            </routes>
            """.formatted(schema, routeName, repeat, targetId, points(nodes)));
        return file.toFile();
    }

    private static String points(int nodes) {
        final StringBuilder points = new StringBuilder();
        for (int i = 1; i <= nodes; i++) {
            points.append("<point X=\"%d\" Y=\"%d\" Z=\"0\" delay=\"0\" run=\"false\" />".formatted(i * 100, i * 100));
        }
        return points.toString();
    }

    // Loop passes run on the test thread, so the static mocks also reach the tasks a pass fires.
    private static <T> T withWalking(File file, Function<WalkingManager, T> body) {
        final NpcData npcData = npcData();
        try (MockedStatic<NpcData> npcs = mockStatic(NpcData.class);
                MockedStatic<WalkingManager> walking = mockStatic(WalkingManager.class)) {
            npcs.when(NpcData::getInstance).thenReturn(npcData);
            final WalkingManager manager = WorldLoopExtension.callInPass(() -> manager(file));
            walking.when(WalkingManager::getInstance).thenReturn(manager);
            return body.apply(manager);
        }
    }

    private static NpcData npcData() {
        final NpcData npcData = mock(NpcData.class);
        when(npcData.getTemplate(anyInt())).thenReturn(mock(NpcTemplate.class));
        return npcData;
    }

    private static Npc npc(int id) {
        final Npc npc = mock(Npc.class);
        when(npc.getId()).thenReturn(id);
        return npc;
    }

    private static Npc walker(int id) {
        final Npc npc = npc(id);
        final CreatureAI ai = mock(CreatureAI.class);
        when(ai.getIntention()).thenReturn(Intention.ACTIVE);
        when(npc.getAI()).thenReturn(ai);
        when(npc.getObjectId()).thenReturn(1_000_000);
        when(npc.isInsideRadius3D(any(), anyInt())).thenReturn(true);
        when(npc.isInsideRadius2D(any(), anyInt())).thenReturn(true);
        return npc;
    }
}
