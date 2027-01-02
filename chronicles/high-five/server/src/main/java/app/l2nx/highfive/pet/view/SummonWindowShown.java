/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.pet.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** The owner clicked at its servitor or pet: the client opens the window of it. */
public record SummonWindowShown(int handle, boolean pet) implements ViewEvent {}
