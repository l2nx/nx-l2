/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.item;

import app.l2nx.highfive.repository.item.model.GroundItem;
import java.util.UUID;
import org.springframework.data.repository.ListCrudRepository;

public interface GroundItemRepository extends ListCrudRepository<GroundItem, UUID> {}
