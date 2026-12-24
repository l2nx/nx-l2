/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.sevensigns.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.repository.sevensigns.model.SevenSignsPeriod;

/** A page of the window of the Seven Signs. */
public sealed interface SevenSignsPage extends ViewEvent
        permits StandingsShown, FestivalsShown, SealVotesShown, SealForecastShown {
    SevenSignsPeriod period();
}
