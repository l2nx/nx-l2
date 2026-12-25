/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.raidboss.repository;

import org.springframework.data.repository.ListCrudRepository;

/** A boss without a row was never killed. */
public interface RaidBossStateRepository extends ListCrudRepository<RaidBossState, Integer> {}
