/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.geo;

import lombok.Builder;

/** A point of the world, in world coordinates. */
@Builder(toBuilder = true)
public record GeoPoint(int x, int y, int z) {}
