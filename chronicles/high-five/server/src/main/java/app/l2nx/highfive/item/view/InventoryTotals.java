/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item.view;

import lombok.Builder;

/**
 * What the items of an inventory add up to.
 *
 * @param load the weight of everything in it
 * @param maxLoad what the player can carry
 * @param usedSlots without quest items, which have slots of their own
 */
@Builder(toBuilder = true)
public record InventoryTotals(int load, int maxLoad, int usedSlots, long adena) {}
