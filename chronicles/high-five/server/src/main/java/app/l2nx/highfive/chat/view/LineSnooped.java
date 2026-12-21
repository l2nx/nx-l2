/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.chat.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import lombok.Builder;

/** A line the snooped player heard, for the window a GM follows that player in. */
@Builder(toBuilder = true)
public record LineSnooped(int snoopedHandle, String snoopedName, ChatMessage line) implements ViewEvent {}
