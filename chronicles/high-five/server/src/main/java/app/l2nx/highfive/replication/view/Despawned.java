/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

public record Despawned(int handle) implements ViewEvent {}
