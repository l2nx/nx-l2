/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.trade.view;

import app.l2nx.highfive.item.view.ItemView;

/**
 * @param item its count is what the store sells or asks for
 * @param price of one piece
 */
public record PricedItem(ItemView item, long price) {}
