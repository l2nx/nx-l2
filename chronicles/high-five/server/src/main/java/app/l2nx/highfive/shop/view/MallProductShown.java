/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/**
 * @param adena of the player
 * @param points of the player
 */
public record MallProductShown(MallProduct product, long adena, long points) implements ViewEvent {}
