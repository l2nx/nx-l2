/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.siege;

import app.l2nx.highfive.repository.siege.model.RainbowSpringsAttacker;
import java.util.UUID;
import org.springframework.data.repository.ListCrudRepository;

public interface RainbowSpringsAttackerRepository extends ListCrudRepository<RainbowSpringsAttacker, UUID> {}
