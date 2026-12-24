/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.territory.repository;

import java.util.UUID;
import org.springframework.data.repository.ListCrudRepository;

public interface CharacterTerritoryPointsRepository extends ListCrudRepository<CharacterTerritoryPoints, UUID> {}
