/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.load.app.integration.crash.model.AskedDeposit;
import app.l2nx.load.app.integration.crash.model.Holder;
import app.l2nx.load.app.integration.crash.model.PaidLines;
import app.l2nx.load.app.integration.crash.model.PaidLines.Growth;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class HiddenDepositsTest {
    private static final Duration WITHIN = Duration.ofSeconds(4);
    private static final Holder SHELF = new Holder(Holder.Place.WAREHOUSE, "ann");
    private static final int STEMS = 1_864;
    private static final int SWORD = 74;

    private final HiddenDeposits deposits = new HiddenDeposits();

    @Test
    void unexplained_shouldTakeTwoFeesForOnePile_whenBothPartsMakeItUp() {
        put(at(10), STEMS, 300);
        put(at(11), STEMS, 304);

        assertThat(deposits.unexplained(List.of(commit(at(12), 1, growth(STEMS, 604)))))
                .isEmpty();
    }

    @Test
    void unexplained_shouldTellOfAFee_whenThePartsDoNotMakeThePileUp() {
        put(at(10), STEMS, 300);
        put(at(11), STEMS, 304);

        assertThat(deposits.unexplained(List.of(commit(at(12), 1, growth(STEMS, 300)))))
                .containsExactly(at(12));
    }

    @Test
    void unexplained_shouldTellOfAFee_takenTwiceForOneLine() {
        put(at(10), SWORD, 1);

        assertThat(deposits.unexplained(List.of(commit(at(11), 1, growth(SWORD, 1)))))
                .containsExactly(at(11));
    }

    @Test
    void unexplained_shouldTakeAFee_forWhatWasTakenOutAtOnce() {
        deposits.add(List.of(taken(at(10), "ann")), WITHIN);

        assertThat(deposits.unexplained(List.of(commit(at(12), 1)))).isEmpty();
    }

    @Test
    void unexplained_shouldTellOfAFee_whenAnotherOnesDepositWasTakenOut() {
        deposits.add(List.of(taken(at(10), "ben")), WITHIN);

        assertThat(deposits.unexplained(List.of(commit(at(12), 1)))).containsExactly(at(12));
    }

    @Test
    void unexplained_shouldTellOfAFee_whoseDepositWasShownBefore() {
        deposits.add(List.of(taken(at(10), "ann")), WITHIN);

        assertThat(deposits.unexplained(List.of(commit(at(11), 0, growth(SWORD, 1)), commit(at(12), 1))))
                .containsExactly(at(12));
    }

    @Test
    void unexplained_shouldTellOfAFee_whoseDepositsAreOfAnotherTime() {
        deposits.add(List.of(taken(at(10), "ann")), WITHIN);

        assertThat(deposits.unexplained(List.of(commit(at(9), 1), commit(at(15), 1))))
                .containsExactly(at(9), at(15));
    }

    private void put(Instant at, int templateId, long pieces) {
        deposits.add(
                List.of(AskedDeposit.builder()
                        .at(at)
                        .by("ann")
                        .templateId(templateId)
                        .shelf(SHELF)
                        .pieces(pieces)
                        .build()),
                WITHIN);
    }

    private static AskedDeposit taken(Instant at, String by) {
        return AskedDeposit.builder()
                .at(at)
                .by(by)
                .templateId(SWORD)
                .shelf(SHELF)
                .pieces(1)
                .takenFrom(true)
                .build();
    }

    private static PaidLines commit(Instant at, int feesWithoutAGrowth, Growth... growths) {
        return PaidLines.builder()
                .at(at)
                .payers(Set.of("ann"))
                .growths(List.of(growths))
                .feesWithoutAGrowth(feesWithoutAGrowth)
                .build();
    }

    private static Growth growth(int templateId, long pieces) {
        return new Growth(templateId, SHELF, pieces);
    }

    private static Instant at(long second) {
        return Instant.ofEpochSecond(second);
    }
}
