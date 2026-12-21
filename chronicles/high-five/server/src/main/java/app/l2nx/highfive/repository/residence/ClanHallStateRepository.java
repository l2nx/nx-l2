/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.residence;

import app.l2nx.highfive.repository.residence.model.ClanHallState;
import org.springframework.data.repository.ListCrudRepository;

/** State of the auctionable clan halls. A hall without a row is free and unpaid. */
public interface ClanHallStateRepository extends ListCrudRepository<ClanHallState, Integer> {}
