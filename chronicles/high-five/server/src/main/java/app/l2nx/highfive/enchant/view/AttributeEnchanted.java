/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.enchant.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import lombok.Builder;

/**
 * The stones are used up.
 *
 * @param attribute of the item: an armor has the one opposite to the stone
 * @param step the power the last stone was for, whether it gave it or not
 */
@Builder(toBuilder = true)
public record AttributeEnchanted(
        boolean weapon, byte attribute, int powerBefore, int power, int step, int succeeded, int failed)
        implements ViewEvent {}
