/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.sevensigns;

import app.l2nx.highfive.repository.sevensigns.model.SevenSignsFestivalScore;
import org.springframework.data.repository.ListCrudRepository;

public interface SevenSignsFestivalScoreRepository
        extends ListCrudRepository<SevenSignsFestivalScore, SevenSignsFestivalScore.Key> {}
