/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.boss;

import app.l2nx.highfive.repository.boss.model.GrandBossState;
import org.springframework.data.repository.ListCrudRepository;

public interface GrandBossStateRepository extends ListCrudRepository<GrandBossState, Integer> {}
