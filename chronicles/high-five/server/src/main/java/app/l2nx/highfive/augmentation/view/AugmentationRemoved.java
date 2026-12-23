/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.augmentation.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

public record AugmentationRemoved(boolean succeeded) implements ViewEvent {}
