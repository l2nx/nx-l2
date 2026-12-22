/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.movement;

import app.l2nx.engine.core.event.DomainEvent;
import app.l2nx.highfive.entity.actor.Creature;

/** Published while the creature is still at the place it leaves, so those who see it there can be told. */
public record TeleportStarted(Creature creature) implements DomainEvent {}
