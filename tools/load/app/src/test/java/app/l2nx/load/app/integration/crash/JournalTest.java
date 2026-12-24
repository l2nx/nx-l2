/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.load.app.integration.crash.model.AskedDeposit;
import app.l2nx.load.app.integration.crash.model.Holder;
import app.l2nx.load.app.integration.crash.model.Holder.Place;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class JournalTest {
    private static final int SWORD = 2;
    private static final Duration ALLOWANCE = Duration.ofSeconds(5);
    private static final Holder FIRST = new Holder(Place.BAG, "first");
    private static final Holder SECOND = new Holder(Place.BAG, "second");

    private Instant now = Instant.EPOCH;
    private final Journal journal = new Journal(() -> now, Map.of(SWORD, FIRST));

    @Nested
    class Deposits {
        private static final Holder SHELF = new Holder(Place.WAREHOUSE, "first");
        private static final Holder OTHER_SHELF = new Holder(Place.WAREHOUSE, "second");

        @Test
        void deposits_shouldTellOfALineTakenFrom_whenItWasTakenFromAtOnce() {
            journal.askedToPutIn("ann", SWORD, SHELF, 1);
            pass(4);
            journal.askedToTakeOut(SWORD, SHELF);

            assertThat(journal.deposits(ALLOWANCE)).singleElement().matches(AskedDeposit::takenFrom);
        }

        @Test
        void deposits_shouldTellOfNoLineTakenFrom_thatALaterSaveShows() {
            journal.askedToPutIn("ann", SWORD, SHELF, 1);
            journal.askedToTakeOut(SWORD, OTHER_SHELF);
            journal.askedToTakeOut(SWORD + 1, SHELF);
            pass(6);
            journal.askedToTakeOut(SWORD, SHELF);

            assertThat(journal.deposits(ALLOWANCE)).singleElement().matches(deposit -> !deposit.takenFrom());
        }
    }

    @Nested
    class IsAskedAway {
        @Test
        void isAskedAway_shouldBeTrue_whenAskedSinceItCame() {
            pass(10);
            journal.requested(SWORD, SECOND);
            pass(4);

            assertThat(journal.isAskedAway(SWORD, FIRST, ALLOWANCE)).isTrue();
        }

        @Test
        void isAskedAway_shouldBeFalse_whenNobodyAsked() {
            assertThat(journal.isAskedAway(SWORD, FIRST, ALLOWANCE)).isFalse();
        }

        @Test
        void isAskedAway_shouldBeFalse_whenAskedTooLongAgo() {
            journal.requested(SWORD, SECOND);
            pass(6);

            assertThat(journal.isAskedAway(SWORD, FIRST, ALLOWANCE)).isFalse();
        }

        @Test
        void isAskedAway_shouldBeFalse_whenAskedBeforeItCameBack() {
            journal.requested(SWORD, SECOND);
            pass(1);
            journal.seen(SWORD, SECOND);
            pass(1);
            journal.seen(SWORD, FIRST);

            assertThat(journal.isAskedAway(SWORD, FIRST, ALLOWANCE)).isFalse();
        }

        @Test
        void isAskedAway_shouldBeFalse_whenOnlyItsHolderWantsIt() {
            journal.requested(SWORD, FIRST);

            assertThat(journal.isAskedAway(SWORD, FIRST, ALLOWANCE)).isFalse();
        }
    }

    @Nested
    class Contradictions {
        @Test
        void contradictions_shouldBeEmpty_whenTheLastMoveIsStored() {
            pass(10);
            journal.seen(SWORD, SECOND);
            pass(10);

            assertThat(contradictions(SECOND)).isEmpty();
        }

        @Test
        void contradictions_shouldBeEmpty_whenARecentMoveIsLost() {
            pass(10);
            journal.seen(SWORD, SECOND);
            pass(4);

            assertThat(contradictions(FIRST)).isEmpty();
        }

        @Test
        void contradictions_shouldNameTheItem_whenAnOldMoveIsLost() {
            pass(10);
            journal.seen(SWORD, SECOND);
            pass(6);

            assertThat(contradictions(FIRST)).singleElement().asString().contains("item 2 is stored at", "first");
        }

        @Test
        void contradictions_shouldBeFound_whenAnOldMoveIsLostBeforeARecentOne() {
            journal.seen(SWORD, SECOND);
            pass(10);
            journal.seen(SWORD, Holder.GROUND);

            assertThat(contradictions(SECOND)).isEmpty();
            assertThat(contradictions(FIRST)).hasSize(1);
        }

        @Test
        void contradictions_shouldBeFound_whenAMoveIntoAMailIsLost_howeverRecent() {
            pass(10);
            journal.requested(SWORD, FIRST);
            pass(1);
            journal.moved(SWORD, FIRST, Holder.MAIL);
            pass(1);

            assertThat(contradictions(Holder.MAIL)).isEmpty();
            assertThat(contradictions(FIRST)).hasSize(1);
        }

        @Test
        void contradictions_shouldBeFound_whenAMoveOutOfAMailIsLost_howeverRecent() {
            journal.moved(SWORD, FIRST, Holder.MAIL);
            pass(10);
            journal.requested(SWORD, Holder.MAIL);
            pass(1);
            journal.seen(SWORD, SECOND);
            pass(1);

            assertThat(contradictions(Holder.MAIL)).hasSize(1);
        }

        @Test
        void contradictions_shouldBeEmpty_whenTheClientWasNotToldYet() {
            pass(10);
            journal.requested(SWORD, SECOND);
            pass(1);

            assertThat(contradictions(SECOND)).isEmpty();
        }

        @Test
        void contradictions_shouldBeFound_whenNobodyAskedForTheMove() {
            assertThat(contradictions(SECOND)).hasSize(1);
        }

        private List<String> contradictions(Holder stored) {
            return journal.contradictions(Map.of(SWORD, stored), now, ALLOWANCE);
        }
    }

    @Test
    void moves_shouldCountWhereItemsWent_andNotASecondSightOfOneMove() {
        journal.seen(SWORD, Holder.GROUND);
        journal.seen(SWORD, Holder.GROUND);
        journal.seen(SWORD, SECOND);
        journal.seen(SWORD, FIRST);

        assertThat(journal.moves()).isEqualTo(Map.of("BAG to GROUND", 1L, "GROUND to BAG", 1L, "BAG to BAG", 1L));
    }

    private void pass(int seconds) {
        now = now.plusSeconds(seconds);
    }
}
