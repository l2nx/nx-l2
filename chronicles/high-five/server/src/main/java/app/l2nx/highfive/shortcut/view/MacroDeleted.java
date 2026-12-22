/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shortcut.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** Comes before the list without it: not every client drops a macro that is only missing there. */
public record MacroDeleted(int macroId) implements ViewEvent {}
