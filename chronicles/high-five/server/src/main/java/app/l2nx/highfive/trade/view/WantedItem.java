/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.trade.view;

import app.l2nx.highfive.item.view.ItemView;

/**
 * @param item of the customer, its count is what they can sell; without one the count and the handle are 0
 * @param price of one piece
 * @param wanted how many the store asks for
 */
public record WantedItem(ItemView item, long price, long wanted) {}
