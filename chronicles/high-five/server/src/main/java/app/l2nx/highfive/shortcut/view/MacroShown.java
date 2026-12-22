/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shortcut.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.shortcut.Macro;
import lombok.Builder;

/**
 * One macro of the list, which the client gets again as a whole after each change.
 *
 * @param revision grows with each time the list is shown
 * @param count of all macros
 * @param macro {@code null} when there are none
 */
@Builder(toBuilder = true)
public record MacroShown(int revision, int count, Macro macro) implements ViewEvent {}
