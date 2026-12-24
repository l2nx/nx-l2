/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash.model;

import lombok.Builder;

/**
 * What a customer of the item mall has.
 *
 * @param points of the account
 * @param coins the item mall takes instead of points when the server says so
 * @param pieces of the product it buys
 * @param days of premium bought for the account
 */
@Builder(toBuilder = true)
public record HeldPurchases(long points, long coins, long adena, long pieces, long days) {}
