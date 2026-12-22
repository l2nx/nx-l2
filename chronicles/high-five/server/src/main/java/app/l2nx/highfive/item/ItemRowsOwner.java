/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item;

import app.l2nx.highfive.repository.item.model.ItemEntity;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** An aggregate that saves item rows, some of which a value transaction may write in its place. */
public interface ItemRowsOwner {
    /** The next save neither writes these rows again nor touches a row the transaction took. */
    void itemsCommittedElsewhere(Map<UUID, ItemEntity> written, Set<UUID> removed);
}
