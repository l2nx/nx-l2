/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.view;

import lombok.Builder;

/** The crests are {@code null} without one, the alliance without an alliance. */
@Builder(toBuilder = true)
public record ClanCrests(
        int clanId, Integer crestId, Integer largeCrestId, Integer allianceId, Integer allianceCrestId) {}
