/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.teleport.view;

import lombok.Builder;

/** @param tag the short label on the icon, {@code null} without one */
@Builder(toBuilder = true)
public record Bookmark(int id, int x, int y, int z, int icon, String tag, String name) {}
