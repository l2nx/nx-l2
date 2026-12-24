/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.repository.sevensigns.model.SevenSignsPeriod;
import app.l2nx.highfive.sevensigns.view.SealForecastShown.Reason;
import org.junit.jupiter.api.Test;

class SevenSignsNumbersTest {
    @Test
    void of_shouldBeTheMessageThatNamesThePeriod_andItsEnd() {
        assertThat(SevenSignsNumbers.of(SevenSignsPeriod.COMP_RECRUITING))
                .isEqualTo(SystemMessageId.THIS_IS_THE_INITIAL_PERIOD.getId());
        assertThat(SevenSignsNumbers.of(SevenSignsPeriod.COMPETITION))
                .isEqualTo(SystemMessageId.THE_SSQ_COMPETITION_PERIOD_IS_UNDERWAY.getId());
        assertThat(SevenSignsNumbers.of(SevenSignsPeriod.COMP_RESULTS))
                .isEqualTo(SystemMessageId.THIS_IS_A_PERIOD_WHEN_SERVER_STATISTICS_ARE_CALCULATED.getId());
        assertThat(SevenSignsNumbers.of(SevenSignsPeriod.SEAL_VALIDATION))
                .isEqualTo(SystemMessageId.THIS_IS_THE_SEAL_VALIDATION_PERIOD.getId());
        assertThat(SevenSignsNumbers.endOf(SevenSignsPeriod.COMP_RECRUITING))
                .isEqualTo(SevenSignsNumbers.endOf(SevenSignsPeriod.COMP_RESULTS))
                .isEqualTo(SystemMessageId.UNTIL_TODAY_AT_6_00_P_M.getId());
        assertThat(SevenSignsNumbers.endOf(SevenSignsPeriod.COMPETITION))
                .isEqualTo(SevenSignsNumbers.endOf(SevenSignsPeriod.SEAL_VALIDATION))
                .isEqualTo(SystemMessageId.UNTIL_NEXT_MONDAY_AT_6_00_P_M.getId());
    }

    @Test
    void of_shouldBeTheMessageThatGivesTheReason() {
        assertThat(SevenSignsNumbers.of(Reason.TIE))
                .isEqualTo(
                        SystemMessageId.THE_COMPETITION_HAS_ENDED_IN_A_TIE_THEREFORE_NOBODY_HAS_BEEN_AWARDED_THE_SEAL
                                .getId());
        assertThat(SevenSignsNumbers.of(Reason.KEPT))
                .isEqualTo(
                        SystemMessageId
                                .SINCE_THE_SEAL_WAS_OWNED_DURING_THE_PREVIOUS_PERIOD_AND_10_OR_MORE_PEOPLE_HAVE_PARTICIPATED
                                .getId());
        assertThat(SevenSignsNumbers.of(Reason.LOST))
                .isEqualTo(
                        SystemMessageId
                                .ALTHOUGH_THE_SEAL_WAS_OWNED_DURING_THE_PREVIOUS_PERIOD_LESS_THAN_10_OF_PEOPLE_HAVE_VOTED
                                .getId());
        assertThat(SevenSignsNumbers.of(Reason.TAKEN))
                .isEqualTo(SystemMessageId.ALTHOUGH_THE_SEAL_WAS_NOT_OWNED_35_OR_MORE_PEOPLE_HAVE_PARTICIPATED.getId());
        assertThat(SevenSignsNumbers.of(Reason.NOT_TAKEN))
                .isEqualTo(SystemMessageId
                        .SINCE_THE_SEAL_WAS_NOT_OWNED_DURING_THE_PREVIOUS_PERIOD_AND_SINCE_LESS_THAN_35_PERCENT_OF_PEOPLE_HAVE_VOTED
                        .getId());
    }
}
