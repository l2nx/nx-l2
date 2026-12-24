/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;

/** What the player bought in the item mall before. */
public record RecentMallProductsShown(List<MallProduct> products) implements ViewEvent {}
