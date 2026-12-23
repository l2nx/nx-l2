/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.augmentation.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import lombok.Builder;

/** The life stone is in the window; it says which gemstones the roll takes, and how many. */
@Builder(toBuilder = true)
public record LifeStonePlaced(int stoneHandle, int stoneTemplateId, int gemstoneTemplateId, int gemstones)
        implements ViewEvent {}
