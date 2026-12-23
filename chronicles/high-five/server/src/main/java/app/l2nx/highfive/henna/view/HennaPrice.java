/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.henna.view;

import lombok.Builder;

/**
 * A henna with what it takes to draw it, or with what the player gets and pays when it is erased.
 *
 * @param dyesHeld how many of the dye the player has
 * @param allowed whether the class of the player may wear it
 */
@Builder(toBuilder = true)
public record HennaPrice(int hennaId, int dyeTemplateId, long dyes, long dyesHeld, long fee, boolean allowed) {}
