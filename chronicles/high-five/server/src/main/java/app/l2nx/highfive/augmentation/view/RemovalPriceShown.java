/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.augmentation.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import lombok.Builder;

/** The item to take the options off is in the window. */
@Builder(toBuilder = true)
public record RemovalPriceShown(int itemHandle, int itemTemplateId, int option1, int option2, int adena)
        implements ViewEvent {}
