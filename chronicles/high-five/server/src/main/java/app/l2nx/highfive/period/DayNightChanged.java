/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.period;

import app.l2nx.highfive.partition.WorldFact;

/** Told at each change; a server that starts by day tells nothing before the first night. */
public record DayNightChanged(boolean night) implements WorldFact {}
