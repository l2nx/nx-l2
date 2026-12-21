/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.sevensigns;

import app.l2nx.highfive.repository.sevensigns.model.SevenSignsStatus;
import org.springframework.data.repository.ListCrudRepository;

/** The baseline seeds the one row. */
public interface SevenSignsStatusRepository extends ListCrudRepository<SevenSignsStatus, Integer> {}
