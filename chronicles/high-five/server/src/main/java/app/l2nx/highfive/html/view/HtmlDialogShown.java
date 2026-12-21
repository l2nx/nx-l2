/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.html.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.html.HtmlActionScope;
import lombok.Builder;

@Builder(toBuilder = true)
public record HtmlDialogShown(HtmlActionScope scope, int npcHandle, int itemId, int questId, String html)
        implements ViewEvent {}
