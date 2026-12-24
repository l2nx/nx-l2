/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.sevensigns.view;

import app.l2nx.highfive.repository.sevensigns.model.SevenSignsPeriod;
import java.util.List;

/** The best parties of the festivals of darkness. */
public record FestivalsShown(SevenSignsPeriod period, List<Festival> festivals) implements SevenSignsPage {
    /** @param worth the points its winner gets for the side */
    public record Festival(int worth, Best dusk, Best dawn) {}

    public record Best(long score, List<String> party) {}
}
