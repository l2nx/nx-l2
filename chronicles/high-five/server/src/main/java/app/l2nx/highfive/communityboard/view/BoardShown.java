/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.communityboard.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import lombok.Builder;

/** @param text what stands in the field of the page already, {@code null} for a page without one */
public record BoardShown(String html, EditedText text) implements ViewEvent {
    /** @param handle of the writer, as {@code writer} and {@code account} */
    @Builder(toBuilder = true)
    public record EditedText(int handle, String writer, String account, String text) {}
}
