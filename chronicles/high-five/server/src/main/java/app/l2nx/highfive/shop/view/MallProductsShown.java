/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;

/** @param adena of the player */
public record MallProductsShown(long adena, List<MallProduct> products) implements ViewEvent {}
