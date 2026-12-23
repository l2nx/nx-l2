/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication;

import app.l2nx.highfive.replication.view.CrowdViewEvent;

/**
 * The last movement of a player that its viewers have not got yet.
 *
 * @param way a start or a stop, {@code null} for none
 * @param place where the player was put after it, {@code null} for nowhere else
 */
record WaitingMovement(CrowdViewEvent way, CrowdViewEvent place) {}
