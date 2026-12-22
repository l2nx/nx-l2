/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.serverpackets;

import app.l2nx.highfive.entity.item.holders.ItemInfo;

/**
 * @param price of one piece
 * @param count of the list of the store; that of the item can be less, what a customer has of it
 */
public record StoreEntry(ItemInfo item, long price, long count) {}
