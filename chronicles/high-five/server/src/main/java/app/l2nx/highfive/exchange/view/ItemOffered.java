/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.exchange.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.item.view.ItemView;

/**
 * An item has been put into the viewer's half of the window.
 *
 * @param item its count is the offered amount
 * @param left how many of it the viewer keeps
 */
public record ItemOffered(ItemView item, long left) implements ViewEvent {}
