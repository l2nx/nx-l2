/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import lombok.Builder;

/** The HP of a creature, for those who have it as their target. */
@Builder(toBuilder = true)
public record HealthShown(int handle, int hp, int maxHp) implements ViewEvent {}
