/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash.model;

import lombok.Builder;

/**
 * What a character has in the bag to use up, and what came of it.
 *
 * @param weapons to crystallize
 * @param contents of the boxes
 */
@Builder(toBuilder = true)
public record HeldSupplies(long stones, long weapons, long crystals, long boxes, long contents, long potions) {}
