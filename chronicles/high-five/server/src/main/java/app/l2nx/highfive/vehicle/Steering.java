/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle;

/** What the captain of an airship can tell it. */
public sealed interface Steering {
    /** Keeps its height. */
    record Course(int x, int y) implements Steering {}

    record Stop() implements Steering {}

    record Rise() implements Steering {}

    record Sink() implements Steering {}

    /** @param number of the destination in the list of the dock, -1 for the first */
    record Teleport(int number) implements Steering {}
}
