/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.world;

import app.l2nx.highfive.repository.world.model.FishingChampionshipEntry;
import org.springframework.data.repository.ListCrudRepository;

public interface FishingChampionshipRepository
        extends ListCrudRepository<FishingChampionshipEntry, FishingChampionshipEntry.Key> {}
