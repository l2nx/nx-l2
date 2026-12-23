/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.augmentation.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** @param removal whether options are to be taken off, not put on */
public record AugmentationWindowShown(boolean removal) implements ViewEvent {}
