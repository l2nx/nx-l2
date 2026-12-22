/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.message.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.message.Surroundings;

/** On the compass. */
public record SurroundingsShown(Surroundings surroundings) implements ViewEvent {}
