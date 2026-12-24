/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.network.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.repository.sevensigns.model.SevenSignsPeriod;
import app.l2nx.highfive.sevensigns.view.SealForecastShown.Reason;
import org.junit.jupiter.api.Test;

class SevenSignsNumbersTest {
    @Test
    void of_shouldBeTheMessageThatNamesThePeriod_andItsEnd() {
        assertThat(SevenSignsNumbers.of(SevenSignsPeriod.COMP_RECRUITING)).isEqualTo(1_183);
        assertThat(SevenSignsNumbers.of(SevenSignsPeriod.COMPETITION)).isEqualTo(1_176);
        assertThat(SevenSignsNumbers.of(SevenSignsPeriod.COMP_RESULTS)).isEqualTo(1_184);
        assertThat(SevenSignsNumbers.of(SevenSignsPeriod.SEAL_VALIDATION)).isEqualTo(1_177);
        assertThat(SevenSignsNumbers.endOf(SevenSignsPeriod.COMP_RECRUITING))
                .isEqualTo(SevenSignsNumbers.endOf(SevenSignsPeriod.COMP_RESULTS))
                .isEqualTo(1_287);
        assertThat(SevenSignsNumbers.endOf(SevenSignsPeriod.COMPETITION))
                .isEqualTo(SevenSignsNumbers.endOf(SevenSignsPeriod.SEAL_VALIDATION))
                .isEqualTo(1_286);
    }

    @Test
    void of_shouldBeTheMessageThatGivesTheReason() {
        assertThat(SevenSignsNumbers.of(Reason.TIE)).isEqualTo(1_294);
        assertThat(SevenSignsNumbers.of(Reason.KEPT)).isEqualTo(1_289);
        assertThat(SevenSignsNumbers.of(Reason.LOST)).isEqualTo(1_291);
        assertThat(SevenSignsNumbers.of(Reason.TAKEN)).isEqualTo(1_290);
        assertThat(SevenSignsNumbers.of(Reason.NOT_TAKEN)).isEqualTo(1_292);
    }
}
