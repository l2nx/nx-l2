/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.recipe;

/** What a player crafts for customers, and the adena a customer pays for it. */
public record WorkshopOffer(int recipeId, long price) {}
