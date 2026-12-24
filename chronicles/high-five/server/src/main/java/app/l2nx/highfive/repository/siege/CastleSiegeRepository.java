/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.siege;

import app.l2nx.highfive.repository.siege.model.CastleSiege;
import org.springframework.data.repository.ListCrudRepository;

public interface CastleSiegeRepository extends ListCrudRepository<CastleSiege, Integer> {}
