/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vitality.repository;

import java.util.UUID;
import org.springframework.data.repository.ListCrudRepository;

public interface CharacterNevitProgressRepository extends ListCrudRepository<CharacterNevitProgress, UUID> {}
