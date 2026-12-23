/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.enchant.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** @param itemHandle 0 when the scroll is not for the item, and the window closes */
public record EnchantItemPlaced(int itemHandle) implements ViewEvent {}
