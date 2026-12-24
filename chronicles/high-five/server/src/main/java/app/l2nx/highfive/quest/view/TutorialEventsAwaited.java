/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** @param events a mask: what the client reports when it notices it */
public record TutorialEventsAwaited(int events) implements ViewEvent {}
