/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.value.item;

/**
 * The whole row of an item created since its last save, as the chronicle's store would write it; the module hands it
 * from {@link MailItems} to the store unread.
 */
public interface UnstoredRow {}
