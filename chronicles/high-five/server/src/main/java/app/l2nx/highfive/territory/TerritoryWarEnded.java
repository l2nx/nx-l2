/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.territory;

import app.l2nx.highfive.partition.WorldFact;

/** Also of a war whose end the server missed, which then ends without having begun. */
public record TerritoryWarEnded() implements WorldFact {}
