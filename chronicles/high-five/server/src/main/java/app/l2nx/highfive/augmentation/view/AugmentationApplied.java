/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.augmentation.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import lombok.Builder;

/** The answer to a client that wants to keep what it rolled: High Five has put it on the item already. */
@Builder(toBuilder = true)
public record AugmentationApplied(boolean applied, int itemHandle, int option1, int option2) implements ViewEvent {}
