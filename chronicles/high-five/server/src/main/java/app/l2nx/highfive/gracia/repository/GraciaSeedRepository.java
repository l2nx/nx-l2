/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.gracia.repository;

import app.l2nx.highfive.gracia.GraciaSeed;
import org.springframework.data.repository.ListCrudRepository;

public interface GraciaSeedRepository extends ListCrudRepository<GraciaSeedRow, GraciaSeed> {}
