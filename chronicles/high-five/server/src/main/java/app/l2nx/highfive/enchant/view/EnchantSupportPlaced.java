/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.enchant.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** @param itemHandle 0 when the support item does not go with the scroll and the item */
public record EnchantSupportPlaced(int itemHandle) implements ViewEvent {}
