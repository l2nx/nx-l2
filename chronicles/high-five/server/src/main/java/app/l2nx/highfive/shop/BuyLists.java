/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.xml;

import app.l2nx.highfive.mechanics.buylist.BuyListHolder;
import app.l2nx.highfive.mechanics.buylist.Product;
import java.util.List;
import java.util.Map;

/** @param limited the few products that run out, so that nobody walks all of them for their stock */
public record BuyLists(Map<Integer, BuyListHolder> byId, List<Product> limited) {}
