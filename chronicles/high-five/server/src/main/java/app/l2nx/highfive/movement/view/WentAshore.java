/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement.view;

/** A passenger, or a player its client takes for one, is on foot again beside the vehicle. */
public record WentAshore(int handle, int vehicleHandle, int x, int y, int z) implements MovementEvent {}
