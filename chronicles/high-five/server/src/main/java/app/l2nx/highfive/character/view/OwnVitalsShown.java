/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.world.view.VitalsView;
import lombok.Builder;

/** HP, MP and CP of the player's own character, for that player alone: they change far more often than the rest. */
@Builder(toBuilder = true)
public record OwnVitalsShown(int handle, VitalsView vitals) implements ViewEvent {}
