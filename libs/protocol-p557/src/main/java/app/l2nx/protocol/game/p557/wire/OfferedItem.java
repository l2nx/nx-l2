/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.game.p557.serverpackets.Item;

/** An item the owner carries, in the window that fills the list of a store. */
public record OfferedItem(Item item, long referencePrice) {}
