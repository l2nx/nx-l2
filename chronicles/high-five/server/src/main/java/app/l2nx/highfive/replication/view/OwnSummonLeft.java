/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/**
 * The window of a pet or a servitor closes.
 *
 * @param pet against a servitor
 */
public record OwnSummonLeft(int handle, boolean pet) implements ViewEvent {}
