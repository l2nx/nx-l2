/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Summon;
import lombok.Builder;

/** @param killer {@code null} when nobody killed it */
@Builder(toBuilder = true)
public record SummonDeath(Summon summon, Creature killer) {}
