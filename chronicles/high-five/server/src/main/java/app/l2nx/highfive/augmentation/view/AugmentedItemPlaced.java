/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.augmentation.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** The item to augment is in the window. */
public record AugmentedItemPlaced(int itemHandle, int itemTemplateId) implements ViewEvent {}
