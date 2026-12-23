/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.enchant.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** @param scrollHandle 0 when the scroll may not be used, and the window closes */
public record EnchantScrollPlaced(int scrollHandle) implements ViewEvent {}
