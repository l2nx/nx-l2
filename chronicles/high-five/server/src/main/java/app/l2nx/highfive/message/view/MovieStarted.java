/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.message.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** @param movie a number of the client, which says when it is over */
public record MovieStarted(int movie) implements ViewEvent {}
