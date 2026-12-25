/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.boss;

import app.l2nx.highfive.repository.boss.model.RaidBossState;
import org.springframework.data.repository.ListCrudRepository;

/** A boss without a row was never killed. */
public interface RaidBossStateRepository extends ListCrudRepository<RaidBossState, Integer> {}
