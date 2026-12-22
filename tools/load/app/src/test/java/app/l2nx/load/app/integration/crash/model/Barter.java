/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash.model;

import java.util.Set;
import lombok.Builder;

/**
 * Pieces for one of several items, by chance which: {@code pieces} of them and what was got for the others are always worth
 * the same.
 *
 * @param templateId of the pieces, which nobody else uses up
 * @param pieces for one item
 * @param products of which nobody else gets one
 */
@Builder(toBuilder = true)
public record Barter(int templateId, long pieces, Set<Integer> products) {}
