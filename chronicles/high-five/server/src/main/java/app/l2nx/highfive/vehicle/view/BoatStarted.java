/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle.view;

import app.l2nx.highfive.movement.view.MovementEvent;

/** A boat that lay still is about to sail. */
public record BoatStarted(int handle) implements MovementEvent {}
