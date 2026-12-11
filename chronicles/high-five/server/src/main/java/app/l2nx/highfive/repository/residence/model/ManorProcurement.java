/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.residence.model;

public record ManorProcurement(int cropId, long amount, long startAmount, long price, int rewardType) {}
