/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor;

/**
 * On which ship a player is, and where on its deck, from the middle of the ship. A field of the player and no slot: many
 * ask at every step and every look whether there is one.
 */
record Aboard(int vehicleHandle, int x, int y, int z) {}
