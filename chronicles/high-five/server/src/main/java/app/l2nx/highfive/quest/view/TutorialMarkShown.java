/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** @param number what the client sends back when the player clicks the question mark */
public record TutorialMarkShown(int number) implements ViewEvent {}
