/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.territory;

import app.l2nx.highfive.repository.territory.model.TerritoryWarHeadquarters;
import org.springframework.data.repository.ListCrudRepository;

public interface TerritoryWarHeadquartersRepository
        extends ListCrudRepository<TerritoryWarHeadquarters, TerritoryWarHeadquarters.Key> {}
