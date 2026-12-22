/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vitality.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** The vitality points of the player. */
public record VitalityShown(int points) implements ViewEvent {}
