/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.RecordingPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.stats.Stats;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.view.Despawned;
import app.l2nx.highfive.replication.view.PlayerShown;
import app.l2nx.highfive.world.combat.Relations;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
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
class ClientViewTest {
    private static final int OBJECT_ID = 0x7ffe_0501;
    private static final int INSTANCE = 7;

    private final WorldRegion near = new WorldRegion(0, 0, 0);
    private final WorldRegion far = new WorldRegion(5, 0, 0);
    private final List<Object> sent = new ArrayList<>();

    ClientViewTest() {
        WorldLoopExtension.runInPass(() -> {
            near.setSurroundingRegions(new WorldRegion[] {near});
            far.setSurroundingRegions(new WorldRegion[] {far});
        });
    }

    // The regions of the test replace the map: an object lies in the region it was put into.
    private static void inWorld(Runnable body) {
        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<World> ignored = mockStatic(World.class, call -> {
                final boolean around = call.getMethod().getName().equals("regionsAround");
                return around
                        ? call.<WorldObject>getArgument(0).getWorldRegion().surroundingRegionsArray()
                        : call.callRealMethod();
            })) {
                body.run();
            }
        });
    }

    private static void inWorldWithInstances(Runnable body) {
        final InstanceManager instances = mock(InstanceManager.class);
        final Instance instance = mock(Instance.class);
        when(instances.getInstance(anyInt())).thenReturn(instance);
        inWorld(() -> {
            try (MockedStatic<InstanceManager> manager = mockStatic(InstanceManager.class)) {
                manager.when(InstanceManager::getInstance).thenReturn(instances);
                body.run();
            }
        });
    }

    private Player viewerIn(WorldRegion region) {
        final Player viewer = WorldTestObjects.player(0x7ffe_0500);
        final ClientPort port = mock(ClientPort.class);
        when(viewer.isSpawned()).thenReturn(true);
        when(viewer.getWorldRegion()).thenReturn(region);
        when(viewer.getPort()).thenReturn(port);
        doAnswer(call -> sent.add(call.<ViewEvent>getArgument(0))).when(port).emit(any());
        doCallRealMethod().when(port).emitShared(any());
        region.addVisibleObject(viewer);
        return viewer;
    }

    private class Seen extends WorldObject {
        private boolean seen = true;

        private Seen() {
            this(OBJECT_ID);
        }

        private Seen(int objectId) {
            super(objectId);
        }

        @Override
        public boolean isVisibleFor(Player player) {
            return seen && super.isVisibleFor(player);
        }

        @Override
        public void sendInfo(Player player) {
            sent.add("info");
        }
    }

    @Test
    void hide_shouldLeaveTheTableOfAnIdleViewerToAPieceOfItsOwn_whenACrowdLeaves() {
        final AtomicReference<ClientView> idle = new AtomicReference<>();

        try (BusyMassWork work = new BusyMassWork()) {
            inWorld(() -> {
                final ClientView view = new ClientView(viewerIn(near), OBJECT_ID - 1);
                idle.set(view);
                final List<Seen> crowd = new ArrayList<>();
                for (int i = 0; i < 100; i++) {
                    final Seen object = new Seen(OBJECT_ID + i);
                    object.setSpawned(true);
                    crowd.add(object);
                    view.show(object);
                }
                assertThat(view.objects()).hasSize(100);
                crowd.forEach(view::hide);
                assertThat(view.objects()).isEmpty();
                assertThat(view.isTooLarge()).isTrue();
            });

            work.end();

            WorldLoopExtension.runInPass(
                    () -> assertThat(idle.get().isTooLarge()).isFalse());
        }
    }

    private Seen spawnedIn(WorldRegion region) {
        return show(new Seen(), region);
    }

    private static Seen show(Seen object, WorldRegion region) {
        object.setSpawned(true);
        object.setWorldRegion(region);
        region.addVisibleObject(object);
        World.addVisibleObject(object, region);
        return object;
    }

    @Nested
    class Spawn {
        @Test
        void addVisibleObject_shouldSendTheObjectAgain_whenItIsSpawnedAgain() {
            inWorld(() -> {
                viewerIn(near);
                final Seen object = spawnedIn(near);

                World.addVisibleObject(object, near);
            });

            assertThat(sent).containsExactly("info", new Despawned(OBJECT_ID), "info");
        }

        @Test
        void addVisibleObject_shouldShowTheObjectBeforeItsMovement() {
            final CreatureAI ai = mock(CreatureAI.class);
            doAnswer(_ -> sent.add("movement")).when(ai).describeStateTo(any());
            final Creature moving = mock(Creature.class);
            when(moving.getAI()).thenReturn(ai);
            inWorld(() -> {
                viewerIn(near);
                show(
                        new Seen() {
                            @Override
                            public boolean isCreature() {
                                return true;
                            }

                            @Override
                            public Creature asCreature() {
                                return moving;
                            }
                        },
                        near);
            });

            assertThat(sent).containsExactly("info", "movement");
        }

        @Test
        void addVisibleObject_shouldShowTheObject_whenOnlyTheNeighbourRegionIsActiveYet() {
            inWorld(() -> {
                final WorldRegion neighbour = new WorldRegion(1, 0, 0);
                near.setSurroundingRegions(new WorldRegion[] {near, neighbour});
                neighbour.setSurroundingRegions(new WorldRegion[] {neighbour, near});
                viewerIn(near);

                spawnedIn(neighbour);
            });

            assertThat(sent).containsExactly("info");
        }
    }

    @Nested
    class WithoutClient {
        @Test
        void addVisibleObject_shouldSendNothing_whenThePlayerHasNoClient() {
            final List<Player> viewers = new ArrayList<>();

            inWorld(() -> {
                final Player viewer = viewerIn(near);
                when(viewer.isInOfflineMode()).thenReturn(true);

                spawnedIn(near).forEachViewer(viewers::add);
            });

            assertThat(sent).isEmpty();
            assertThat(viewers).isEmpty();
        }
    }

    @Nested
    class Leaving {
        @Test
        void decayMe_shouldDespawnTheObjectOnce() {
            inWorld(() -> {
                viewerIn(near);
                final Seen object = spawnedIn(near);
                sent.clear();

                object.decayMe();
                object.decayMe();
            });

            assertThat(sent).containsExactly(new Despawned(OBJECT_ID));
        }

        @Test
        void switchRegion_shouldDespawnTheObject_whenItLeavesTheSurroundingRegions() {
            inWorld(() -> {
                viewerIn(near);
                final Seen object = spawnedIn(near);
                sent.clear();

                World.switchRegion(object, near, far);
            });

            assertThat(sent).containsExactly(new Despawned(OBJECT_ID));
        }

        @Test
        void removeVisibleObject_shouldEmptyTheViewOfThePlayer_whenThePlayerLeaves() {
            final List<Boolean> actual = new ArrayList<>();

            inWorld(() -> {
                final Player viewer = viewerIn(near);
                final Seen object = spawnedIn(near);
                sent.clear();

                World.removeVisibleObject(viewer, near);
                actual.add(viewer.clientView().contains(object));
                object.forEachViewer(ignored -> actual.add(true));
            });

            assertThat(sent).containsExactly(new Despawned(OBJECT_ID));
            assertThat(actual).containsExactly(false);
        }
    }

    @Nested
    class Teleport {
        @Test
        void clientView_shouldStayEmptyUntilThePlayerAppears_thenHoldEveryObjectOnce() {
            inWorld(() -> {
                final Player viewer = viewerIn(near);
                final Seen object = spawnedIn(near);
                sent.clear();

                when(viewer.isSpawned()).thenReturn(false);
                World.removeVisibleObject(viewer, near);
                World.updateVisibility(object);
                object.forEachViewer(ignored -> sent.add("event"));
                sent.add("appearing");
                when(viewer.isSpawned()).thenReturn(true);
                near.addVisibleObject(viewer);
                World.addVisibleObject(viewer, near);
            });

            assertThat(sent).containsExactly(new Despawned(OBJECT_ID), "appearing", "info");
        }
    }

    @Nested
    class Visibility {
        @Test
        void setInvisible_shouldDespawnTheObject_whenThePlayerIsNoGm() {
            inWorld(() -> {
                viewerIn(near);
                final Seen object = spawnedIn(near);
                sent.clear();

                object.setInvisible(true);
            });

            assertThat(sent).containsExactly(new Despawned(OBJECT_ID));
        }

        @Test
        void setInvisible_shouldTellEveryViewerButTheGm() {
            final List<Player> players = new ArrayList<>();
            final AtomicReference<Player> gm = new AtomicReference<>();
            inWorld(() -> {
                gm.set(viewerIn(near));
                when(gm.get().isGM()).thenReturn(true);
                players.addAll(List.of(viewerIn(near), viewerIn(near)));
                final Seen object = spawnedIn(near);

                object.setInvisible(true);
            });

            final Despawned despawned = new Despawned(OBJECT_ID);
            assertThat(players).allSatisfy(player -> verify(player.getPort()).emit(despawned));
            verify(gm.get().getPort(), never()).emit(despawned);
        }

        @Test
        void setInvisible_shouldShowTheObjectOnce_whenItBecomesVisible() {
            inWorld(() -> {
                viewerIn(near);
                final Seen object = spawnedIn(near);
                object.setInvisible(true);
                sent.clear();

                object.setInvisible(false);
            });

            assertThat(sent).containsExactly("info");
        }

        @Test
        void setInstanceId_shouldOnlyDespawnTheObject_untilItIsShownAgain() {
            inWorldWithInstances(() -> {
                viewerIn(near);
                final Seen object = spawnedIn(near);
                sent.clear();

                object.setInstanceId(INSTANCE);
                object.setInstanceId(0);
                sent.add("back");
                World.updateVisibility(object);
            });

            assertThat(sent).containsExactly(new Despawned(OBJECT_ID), "back", "info");
        }
    }

    @Nested
    class ChangedRule {
        @Test
        void updateVisibility_shouldFollowTheRuleOfTheObject_whenItChanges() {
            inWorld(() -> {
                viewerIn(near);
                final Seen object = spawnedIn(near);
                sent.clear();

                object.seen = false;
                World.updateVisibility(object);
                object.seen = true;
                World.updateVisibility(object);
            });

            assertThat(sent).containsExactly(new Despawned(OBJECT_ID), "info");
        }

        @Test
        void updateVisibility_shouldFollowTheRuleForThePlayer_whenThePlayerChanged() {
            inWorld(() -> {
                final Player viewer = viewerIn(near);
                final Seen object = spawnedIn(near);
                sent.clear();

                object.seen = false;
                World.updateVisibility(viewer);
                object.seen = true;
                World.updateVisibility(viewer);
            });

            assertThat(sent).containsExactly(new Despawned(OBJECT_ID), "info");
        }
    }

    @Nested
    class ForEachViewer {
        @Test
        void forEachViewer_shouldSkipAViewer_whenAnEarlierOneRemovedIt() {
            final List<Player> visited = new ArrayList<>();

            inWorld(() -> {
                final Player first = viewerIn(near);
                final Player second = viewerIn(near);
                final Seen object = spawnedIn(near);

                object.forEachViewer(viewer -> {
                    visited.add(viewer);
                    World.removeVisibleObject((viewer == first) ? second : first, near);
                });
            });

            assertThat(visited).hasSize(1);
        }
    }

    @Nested
    class LearnRelation {
        @Test
        void learnRelation_shouldBeNew_onlyWhenTheAnswerHasChanged() {
            inWorld(() -> {
                final Player viewer = viewerIn(near);
                final Player shown = WorldTestObjects.player(OBJECT_ID);
                when(shown.isSpawned()).thenReturn(true);
                when(shown.isVisibleFor(viewer)).thenReturn(true);
                WorldTestObjects.show(viewer, shown);
                final Relations stranger = new Relations(0);
                final ClientView view = viewer.clientView();

                assertThat(view.learnRelation(shown, stranger, false)).isTrue();
                assertThat(view.learnRelation(shown, stranger, false)).isFalse();
                assertThat(view.learnRelation(shown, stranger, true)).isTrue();
                assertThat(view.learnRelation(shown, new Relations(1), true)).isTrue();
                WorldTestObjects.forget(viewer, shown);
                WorldTestObjects.show(viewer, shown);
                assertThat(view.learnRelation(shown, new Relations(1), true)).isTrue();
            });
        }

        @Test
        void learnRelation_shouldKeepNothing_ofAPlayerWhoIsNotInView() {
            inWorld(() -> {
                final ClientView view = viewerIn(near).clientView();
                final Player shown = WorldTestObjects.player(OBJECT_ID);

                assertThat(view.learnRelation(shown, new Relations(0), false)).isTrue();
                assertThat(view.learnRelation(shown, new Relations(0), false)).isTrue();
            });
        }
    }

    @Nested
    class ViewersOf {
        @Test
        void viewersOf_shouldBeEverybodyWhoSeesOneOfThem_once() {
            inWorld(() -> {
                final Player viewer = viewerIn(near);
                final Player nobody = WorldTestObjects.player(0x7ffe_0600);
                final Seen first = spawnedIn(near);
                final Seen second = show(new Seen(OBJECT_ID + 1), near);

                when(World.getPlayers()).thenReturn(List.of(viewer, nobody));

                assertThat(World.viewersOf(List.of(first, second))).containsExactly(viewer);
            });
        }
    }

    @Nested
    class Newcomer {
        private final Player newcomer = WorldTestObjects.player(OBJECT_ID);

        private void appear() {
            when(newcomer.isSpawned()).thenReturn(true);
            when(newcomer.getWorldRegion()).thenReturn(near);
            when(newcomer.isVisibleFor(any())).thenReturn(true);
            when(newcomer.getStats()).thenReturn(new Stats());
            doCallRealMethod().when(newcomer).showTo(any());
            doCallRealMethod().when(newcomer).sendInfo(any());
            World.addVisibleObject(newcomer, near);
        }

        private RecordingPort anotherViewer(int handle) {
            final Player viewer = WorldTestObjects.player(handle);
            final RecordingPort port = new RecordingPort();
            when(viewer.isSpawned()).thenReturn(true);
            when(viewer.getWorldRegion()).thenReturn(near);
            when(viewer.getPort()).thenReturn(port);
            doCallRealMethod().when(viewer).tell(any(ViewEvent.class));
            near.addVisibleObject(viewer);
            return port;
        }

        @Test
        void addVisibleObject_shouldShowAPlayerInOneEvent_toAllWhoBeginToSeeIt() {
            inWorldWithInstances(() -> {
                final RecordingPort one = anotherViewer(0x7ffe_0501);
                final RecordingPort other = anotherViewer(0x7ffe_0502);

                appear();

                assertThat(one.events().getFirst())
                        .isInstanceOf(PlayerShown.class)
                        .isSameAs(other.events().getFirst());
                assertThat(one.events())
                        .filteredOn(PlayerShown.class::isInstance)
                        .hasSize(1);
            });
        }

        @Test
        void broadcastInfo_shouldShowAPlayerInOneEvent_toAllItsViewers() {
            inWorldWithInstances(() -> {
                final RecordingPort one = anotherViewer(0x7ffe_0501);
                final RecordingPort other = anotherViewer(0x7ffe_0502);
                doCallRealMethod().when(newcomer).broadcastInfo();
                appear();
                doAnswer(call -> {
                            near.visibleObjectsView().forEach(call.<Consumer<WorldObject>>getArgument(0)::accept);
                            return null;
                        })
                        .when(newcomer)
                        .forEachViewer(any());

                newcomer.broadcastInfo();

                final List<ViewEvent> shown = one.events().stream()
                        .filter(PlayerShown.class::isInstance)
                        .toList();
                assertThat(shown).hasSize(2);
                assertThat(other.events()).contains(shown.getLast());
            });
        }

        @Test
        void addVisibleObject_shouldStillShowThePlayer_whenSomethingFailsInTheWalk() {
            inWorldWithInstances(() -> {
                final RecordingPort one = anotherViewer(0x7ffe_0501);
                near.addVisibleObject(new Seen(OBJECT_ID + 1) {
                    @Override
                    public boolean isSpawned() {
                        throw new IllegalStateException("broken");
                    }
                });

                assertThatThrownBy(this::appear).hasMessage("broken");

                assertThat(one.events()).hasAtLeastOneElementOfType(PlayerShown.class);
            });
        }

        @Test
        void addVisibleObject_shouldNotShowAPlayer_toWhoLosesItInTheSameWalk() {
            inWorldWithInstances(() -> {
                final RecordingPort one = anotherViewer(0x7ffe_0501);
                final Player viewer =
                        (Player) near.visibleObjectsView().iterator().next();
                near.addVisibleObject(new Seen(OBJECT_ID + 1) {
                    @Override
                    public boolean isSpawned() {
                        viewer.clientView().forget(newcomer);
                        return false;
                    }
                });

                appear();

                assertThat(one.events()).noneMatch(PlayerShown.class::isInstance);
            });
        }
    }
}
