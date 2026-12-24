/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.report.model;

/** Why a run is invalid; an invalid run is neither a pass nor a fail, so only the generator's own faults belong here. */
public enum InvalidReason {
    GENERATOR_LAG,
    /** The server let none of the load bots do something the scenario consists of. */
    INTENT_NEVER_ACKNOWLEDGED,
    /** The server let fewer walks begin than {@link app.l2nx.load.scenario.LoadScenario#minWalkShare} asks for. */
    WALKS_REFUSED,
    /** A load bot carries so much that the server slows it down. */
    OVERWEIGHT,
    /** The measured window waited in vain for {@link app.l2nx.load.scenario.LoadScenario#opensWindow}. */
    WINDOW_EVENT_NEVER_CAME
}
