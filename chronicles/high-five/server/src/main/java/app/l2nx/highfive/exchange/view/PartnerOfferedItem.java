/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.exchange.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.item.view.ItemView;

/** @param item its count is the offered amount */
public record PartnerOfferedItem(ItemView item) implements ViewEvent {}
