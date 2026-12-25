/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.lordship;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Stream;
import lombok.Builder;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class RingleadersTest {
    private static final int HUNT = 6;
    private static final int REPORT = 7;

    /** @param captain who has sent the lord on the hunt */
    @Builder(toBuilder = true)
    private record Hunt(
            Supplier<LordPlay> castle,
            List<Integer> followers,
            int ringleader,
            int trophy,
            int captain,
            String goOn,
            String wellDone,
            String handOver) {
        @Override
        public String toString() {
            return "ringleader " + ringleader;
        }

        private LordPlay withTheRingleaderCalled() {
            final LordPlay play = castle.get();
            play.lordStandsAt(HUNT);
            play.play.kill(play.lord, followers.getFirst());
            return play;
        }
    }

    static Stream<Hunt> hunts() {
        return Stream.of(
                Hunt.builder()
                        .castle(LordPlay::gludio)
                        .followers(List.of(20045, 20051, 20099))
                        .ringleader(20280)
                        .trophy(13848)
                        .captain(30332)
                        .goOn("30332-03.html")
                        .wellDone("30332-04.html")
                        .handOver("30332-05.html")
                        .build(),
                Hunt.builder()
                        .castle(LordPlay::dion)
                        .followers(List.of(20208, 20209, 20210, 20211))
                        .ringleader(27392)
                        .trophy(13850)
                        .captain(30735)
                        .goOn("30735-03.html")
                        .wellDone("30735-04.html")
                        .handOver("30735-05.html")
                        .build());
    }

    @ParameterizedTest
    @MethodSource("hunts")
    void ringleader_shouldComeForOneOfNineFollowers(Hunt hunt) {
        try (LordPlay castle = hunt.castle().get()) {
            castle.lordStandsAt(HUNT);
            for (int follower : hunt.followers()) {
                castle.spawned.clear();
                when(castle.random.nextInt(9)).thenReturn(1);
                castle.play.kill(castle.lord, follower);
                assertThat(castle.spawned).isEmpty();

                when(castle.random.nextInt(9)).thenReturn(0);
                castle.play.kill(castle.first, follower);
                assertThat(castle.spawned).isEmpty();
                castle.play.kill(castle.lord, follower);
                assertThat(castle.spawned).extracting(Attackable::getId).containsExactly(hunt.ringleader());
            }
        }
    }

    @ParameterizedTest
    @MethodSource("hunts")
    void trophy_shouldBeHandedOverOnce(Hunt hunt) {
        try (LordPlay castle = hunt.withTheRingleaderCalled()) {
            castle.play.talk(castle.lord, hunt.captain());
            castle.play.kill(castle.lord, castle.spawned.getFirst());
            assertThat(castle.bag.content()).isEqualTo(Map.of(hunt.trophy(), 1L));
            assertThat(castle.step()).isEqualTo(REPORT);
            castle.play.kill(castle.lord, hunt.followers().getFirst());
            assertThat(castle.spawned).hasSize(1);

            castle.play.talk(castle.lord, hunt.captain());
            castle.play.click(castle.lord, hunt.captain(), hunt.handOver());
            castle.play.click(castle.lord, hunt.captain(), hunt.handOver());

            assertThat(castle.play.pagesOf(castle.lord)).containsExactly(hunt.goOn(), hunt.wellDone(), hunt.handOver());
            assertThat(castle.bag.content()).isEmpty();
            assertThat(castle.step()).isEqualTo(REPORT + 1);
        }
    }

    @ParameterizedTest
    @MethodSource("hunts")
    void lostTrophy_shouldBeWonAgain(Hunt hunt) {
        try (LordPlay castle = hunt.castle().get()) {
            castle.lordStandsAt(REPORT);
            castle.play.talk(castle.lord, hunt.captain());
            castle.play.click(castle.lord, hunt.captain(), hunt.handOver());
            assertThat(castle.play.pagesOf(castle.lord)).containsExactly(hunt.goOn(), LordPlay.NOTHING_HERE);
            assertThat(castle.step()).isEqualTo(REPORT);

            castle.play.kill(castle.lord, hunt.followers().getFirst());
            castle.play.kill(castle.lord, castle.spawned.getFirst());

            assertThat(castle.bag.content()).isEqualTo(Map.of(hunt.trophy(), 1L));
            assertThat(castle.step()).isEqualTo(REPORT);
        }
    }

    @ParameterizedTest
    @MethodSource("hunts")
    void trophy_shouldBeOfWhoHasCalled_whenTheirPartyKills(Hunt hunt) {
        try (LordPlay castle = hunt.withTheRingleaderCalled()) {
            final Attackable ringleader = castle.spawned.getFirst();
            castle.play.kill(castle.stranger, ringleader);
            castle.play.kill(castle.first, ringleader);
            assertThat(castle.bag.content()).isEmpty();
            assertThat(castle.step()).isEqualTo(HUNT);

            castle.together(castle.stranger, castle.lord);
            castle.play.kill(castle.stranger, ringleader);

            assertThat(castle.bag.content()).isEqualTo(Map.of(hunt.trophy(), 1L));
            assertThat(castle.step()).isEqualTo(REPORT);
        }
    }

    @ParameterizedTest
    @MethodSource("hunts")
    void ringleader_shouldLeaveAfterFiveMinutes(Hunt hunt) {
        try (LordPlay castle = hunt.withTheRingleaderCalled()) {
            final Attackable ringleader = castle.spawned.getFirst();
            castle.play.pass(Duration.ofSeconds(299));
            verify(castle.spawns, never()).despawn(any());
            castle.play.pass(Duration.ofSeconds(1));
            verify(castle.spawns).despawn(ringleader);
        }
    }

    @ParameterizedTest
    @MethodSource("hunts")
    void kill_shouldCount_whenTheRingleaderDiesInItsLastSeconds(Hunt hunt) {
        try (LordPlay castle = hunt.withTheRingleaderCalled()) {
            final Attackable ringleader = castle.spawned.getFirst();
            when(ringleader.isDead()).thenReturn(true);
            castle.play.pass(Duration.ofMinutes(5));
            verify(castle.spawns, never()).despawn(any());

            castle.play.kill(castle.lord, ringleader);

            assertThat(castle.step()).isEqualTo(REPORT);
        }
    }
}
