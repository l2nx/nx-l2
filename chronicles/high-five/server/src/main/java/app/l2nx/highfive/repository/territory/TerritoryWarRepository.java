/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.territory;

import app.l2nx.highfive.repository.territory.model.TerritoryWar;
import java.time.Instant;
import org.springframework.data.repository.ListCrudRepository;

public interface TerritoryWarRepository extends ListCrudRepository<TerritoryWar, Instant> {}
