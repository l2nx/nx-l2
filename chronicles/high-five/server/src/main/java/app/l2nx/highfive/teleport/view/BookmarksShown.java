/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.teleport.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;
import lombok.Builder;

@Builder(toBuilder = true)
public record BookmarksShown(int slots, List<Bookmark> bookmarks) implements ViewEvent {}
