/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.bot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import app.l2nx.load.bot.model.Position;
import app.l2nx.load.bot.observation.ObjectSeen;
import app.l2nx.load.report.model.KnownNearestStats;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Load bot 0 asks; number n stands n units away from it. */
class KnownNearestTest {
    private static final int NOBODY = 0;

    private final KnownNearest known = new KnownNearest(1_000);

    @Nested
    class Ask {
        @Test
        void ask_shouldSayHowLongTheHundredNearestWereMissing() {
            stand(150);

            ask(0, NOBODY);
            ask(1, 98);
            ask(3, 99);
            ask(4, 150);

            final KnownNearestStats actual = known.stats().get(100);
            assertThat(actual.asked()).isEqualTo(4);
            assertThat(actual.knownShare())
                    .as("one of a hundred may be missing, two may not")
                    .isEqualTo(0.5);
            assertThat(actual.gaps()).isEqualTo(1);
            assertThat(actual.maxSeconds()).isCloseTo(3, within(0.01));
            assertThat(actual.openGaps()).isZero();
        }

        @Test
        void ask_shouldNotTakeTheFarOnesForTheNearest() {
            stand(500);

            known.ask(0, at(0), shown(101, 500), 0);

            assertThat(known.stats().get(100).knownShare()).isZero();
            assertThat(known.stats().get(400).knownShare()).isZero();
            assertThat(known.stats().get(400).openGaps()).isEqualTo(1);
        }

        @Test
        void ask_shouldAskForNoMoreThanStandInView() {
            stand(150);
            IntStream.rangeClosed(200, 999).forEach(bot -> known.stand(bot, at(3_000 + bot)));

            ask(0, 150);

            assertThat(known.stats().get(100).asked()).isEqualTo(1);
            assertThat(known.stats().get(400).asked()).isZero();
        }

        @Test
        void ask_shouldNotMissWhoHasLeft() {
            stand(101);
            known.leave(1);

            known.ask(0, at(0), shown(2, 101), 0);

            assertThat(known.stats().get(100).knownShare()).isEqualTo(1);
        }

        private void ask(int second, int shownUpTo) {
            known.ask(0, at(0), shown(1, shownUpTo), TimeUnit.SECONDS.toNanos(second));
        }

        private void stand(int last) {
            IntStream.rangeClosed(1, last).forEach(bot -> known.stand(bot, at(bot)));
        }
    }

    private static List<ObjectSeen> shown(int first, int last) {
        return IntStream.rangeClosed(first, last)
                .mapToObj(bot -> ObjectSeen.builder()
                        .objectId(1_000 + bot)
                        .kind(ObjectSeen.Kind.CHARACTER)
                        .position(at(bot))
                        .loadBot(bot)
                        .build())
                .toList();
    }

    private static Position at(int x) {
        return Position.builder().x(x).build();
    }
}
