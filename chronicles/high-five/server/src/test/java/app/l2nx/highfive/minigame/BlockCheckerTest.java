/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.session.outbound.RecordingPort;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.ArenaParticipantsHolder;
import app.l2nx.highfive.managers.HandysBlockCheckerManager;
import app.l2nx.highfive.mechanics.olympiad.OlympiadManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.minigame.view.BlockCheckerShown.Left;
import app.l2nx.highfive.minigame.view.BlockCheckerShown.ReadyAsked;
import app.l2nx.highfive.minigame.view.BlockCheckerShown.StartsIn;
import app.l2nx.highfive.minigame.view.BlockCheckerShown.Teams;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.trade.OfflineTradeStarted;
import app.l2nx.highfive.trade.StoreObstacle;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class BlockCheckerTest {
    private final Player player = WorldTestObjects.player(1);
    private final HandysBlockCheckerManager manager = mock(HandysBlockCheckerManager.class);

    @Nested
    class NoStore {
        @Test
        void isFighting_shouldBeForWhoPlays_notForWhoWaits() {
            final StoreObstacle obstacle = new NoStoreInABlockCheckerMatch();

            final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
                final boolean waiting = obstacle.isFighting(player);
                BlockChecker.enter(player, 0);
                return List.of(waiting, obstacle.isFighting(player));
            });

            assertThat(actual).containsExactly(false, true);
        }
    }

    @Nested
    class Leaving {
        @Test
        void leaving_shouldTakeThePlayerOutOfTheMatch_whenThePlayerIsPlaying() {
            leave(() -> BlockChecker.enter(player, 0));

            verify(manager).onDisconnect(player);
        }

        private void leave(Runnable before) {
            WorldLoopExtension.runInPass(() -> {
                try (MockedStatic<HandysBlockCheckerManager> managers = mockStatic(HandysBlockCheckerManager.class)) {
                    managers.when(HandysBlockCheckerManager::getInstance).thenReturn(manager);
                    before.run();
                    new BlockChecker().leaving(player);
                }
            });
        }
    }

    @Nested
    class Arenas {
        private static final int ARENA = 1;
        private static final int RED = 0;
        private static final int BLUE = 1;
        private static final int MIN_TEAM = 3;

        private final BlockChecker blockChecker = new BlockChecker();
        private final List<Player> waiting = new ArrayList<>();
        private final ChangedSetting<BlockCheckerSettings> settings =
                ChangedSetting.of(GameSettings.BLOCK_CHECKER, "min-team=" + MIN_TEAM);

        @BeforeEach
        void open() {
            WorldLoopExtension.runInPass(blockChecker::openArenas);
        }

        @AfterEach
        void close() {
            settings.close();
            WorldLoopExtension.runInPass(() -> {
                HandysBlockCheckerManager.getInstance().setArenaFree(ARENA);
                HandysBlockCheckerManager.getInstance().removePenalty(player.getObjectId());
                blockChecker.openArenas();
            });
        }

        @Test
        void openArenas_shouldEmptyTheListsOfAllFourArenas() {
            final List<Integer> sizes = WorldLoopExtension.callInPass(() -> {
                final HandysBlockCheckerManager arenas = HandysBlockCheckerManager.getInstance();
                for (int arena = 0; arena < 4; arena++) {
                    arenas.getHolder(arena).addPlayer(WorldTestObjects.player(arena), RED);
                }

                blockChecker.openArenas();

                return List.of(sizeOf(0), sizeOf(1), sizeOf(2), sizeOf(3));
            });

            assertThat(sizes).containsExactly(0, 0, 0, 0);
        }

        @Test
        void register_shouldSayThatTheListIsFull_evenWhenAMatchRuns() {
            wait(6, 6);
            beginAMatch();

            register(player);

            verify(player).tell(MessageKey.YOU_CANNOT_REGISTER_BECAUSE_CAPACITY_HAS_BEEN_EXCEEDED);
            verify(player, never()).tell(MessageKey.THE_MATCH_IS_BEING_PREPARED_PLEASE_TRY_AGAIN_LATER);
            assertThat(inArena(ArenaParticipantsHolder::getAllPlayers)).doesNotContain(player);
        }

        @Test
        void register_shouldSendThePlayerAway_whileAMatchRuns() {
            wait(MIN_TEAM, MIN_TEAM);
            beginAMatch();

            register(player);

            verify(player).tell(MessageKey.THE_MATCH_IS_BEING_PREPARED_PLEASE_TRY_AGAIN_LATER);
            assertThat(inArena(ArenaParticipantsHolder::getAllPlayers)).doesNotContain(player);
        }

        @Test
        void register_shouldShowNothing_whenTheManagerRefusesThePlayer() {
            wait(MIN_TEAM, MIN_TEAM);
            final Player again = waiting.getFirst();

            register(again);

            verify(again, never()).tell(any(Teams.class));
            assertThat(waiting).allSatisfy(each -> assertThat(seenBy(each)).isEmpty());
        }

        @ParameterizedTest(name = "red {0}, blue {1} and one more: asked {2}")
        @CsvSource({"2, 2, false", "1, 3, false", "2, 3, true", "3, 2, true", "3, 3, true", "6, 5, true"})
        void register_shouldAskBothTeams_onceEachHasTheLeastNumberOfPlayers(int red, int blue, boolean asked) {
            wait(red, blue);
            when(player.getPort()).thenReturn(new RecordingPort());

            register(player);

            final Teams teams = Teams.of(
                    ARENA,
                    inArena(ArenaParticipantsHolder::getBluePlayers),
                    inArena(ArenaParticipantsHolder::getRedPlayers));
            verify(player).tell(teams);
            assertThat(inArena(ArenaParticipantsHolder::getAllPlayers))
                    .hasSize(red + blue + 1)
                    .contains(player)
                    .allSatisfy(each -> assertThat(seenBy(each)).isEqualTo(questionIf(asked)));
        }

        @Test
        void leaving_shouldTakeWhoWaitsOffTheList_withTheVote() {
            wait(1, 1);
            final int votes = WorldLoopExtension.callInPass(() -> {
                final HandysBlockCheckerManager arenas = HandysBlockCheckerManager.getInstance();
                arenas.getHolder(ARENA).addPlayer(player, RED);
                arenas.vote(player, ARENA);

                blockChecker.leaving(player);

                return arenas.votes(ARENA);
            });

            assertThat(votes).isZero();
            assertThat(inArena(ArenaParticipantsHolder::getAllPlayers)).containsExactlyElementsOf(waiting);
            assertThat(waiting)
                    .allSatisfy(each -> assertThat(((RecordingPort) each.getPort()).events())
                            .contains(new Left(player.getObjectId(), true)));
        }

        @Test
        void leaving_shouldChangeNoList_whenThePlayerIsOnNone() {
            wait(1, 1);

            WorldLoopExtension.runInPass(() -> blockChecker.leaving(player));

            assertThat(inArena(ArenaParticipantsHolder::getAllPlayers)).containsExactlyElementsOf(waiting);
            assertThat(waiting)
                    .allSatisfy(each -> assertThat(((RecordingPort) each.getPort()).events())
                            .isEmpty());
        }

        @ParameterizedTest(name = "plays already: {0}")
        @ValueSource(booleans = {false, true})
        void offlineTrade_shouldTakeThePlayerOffTheList_butNotOutOfAMatch(boolean plays) {
            wait(1, 1);

            try (AnnotationConfigApplicationContext events =
                    new AnnotationConfigApplicationContext(BlockChecker.class)) {
                WorldLoopExtension.runInPass(() -> {
                    HandysBlockCheckerManager.getInstance().getHolder(ARENA).addPlayer(player, RED);
                    if (plays) {
                        BlockChecker.enter(player, ARENA);
                    }

                    events.publishEvent(new OfflineTradeStarted(player));
                });
            }

            assertThat(inArena(ArenaParticipantsHolder::getAllPlayers).contains(player))
                    .isEqualTo(plays);
            assertThat(inArena(ArenaParticipantsHolder::getAllPlayers)).containsAll(waiting);
        }

        private List<Object> questionIf(boolean asked) {
            return asked ? List.of(ReadyAsked.INSTANCE, new StartsIn(10)) : List.of();
        }

        private List<Object> seenBy(Player each) {
            return ((RecordingPort) each.getPort())
                    .events().stream()
                            .filter(event -> event instanceof ReadyAsked || event instanceof StartsIn)
                            .map(Object.class::cast)
                            .toList();
        }

        private void wait(int red, int blue) {
            WorldLoopExtension.runInPass(() -> {
                final ArenaParticipantsHolder holder =
                        HandysBlockCheckerManager.getInstance().getHolder(ARENA);
                for (int i = 0; i < red + blue; i++) {
                    final Player each = WorldTestObjects.player(100 + i);
                    when(each.getPort()).thenReturn(new RecordingPort());
                    waiting.add(each);
                    holder.addPlayer(each, i < red ? RED : BLUE);
                }
            });
        }

        private void beginAMatch() {
            WorldLoopExtension.runInPass(
                    () -> HandysBlockCheckerManager.getInstance().setArenaBeingUsed(ARENA));
        }

        private void register(Player player) {
            try (MockedStatic<OlympiadManager> olympiad = mockStatic(OlympiadManager.class)) {
                olympiad.when(OlympiadManager::getInstance).thenReturn(mock(OlympiadManager.class));
                WorldLoopExtension.runInPass(() -> blockChecker.register(player, ARENA));
            }
        }

        private List<Player> inArena(Function<ArenaParticipantsHolder, List<Player>> players) {
            return WorldLoopExtension.callInPass(
                    () -> players.apply(HandysBlockCheckerManager.getInstance().getHolder(ARENA)));
        }

        private int sizeOf(int arena) {
            return HandysBlockCheckerManager.getInstance()
                    .getHolder(arena)
                    .getAllPlayers()
                    .size();
        }
    }
}
