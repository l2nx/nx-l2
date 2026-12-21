/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.residence;

import app.l2nx.highfive.repository.residence.model.FortState;
import org.springframework.data.repository.ListCrudRepository;

/** A fort without a state row has its initial values. */
public interface FortStateRepository extends ListCrudRepository<FortState, Integer> {}
