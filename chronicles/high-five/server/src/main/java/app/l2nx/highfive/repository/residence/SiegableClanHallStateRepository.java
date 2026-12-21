/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.residence;

import app.l2nx.highfive.repository.residence.model.SiegableClanHallState;
import org.springframework.data.repository.ListCrudRepository;

/** A siegable hall without a row has no owner and no stored siege date, so the hall schedules its next siege. */
public interface SiegableClanHallStateRepository extends ListCrudRepository<SiegableClanHallState, Integer> {}
