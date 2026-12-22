/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import lombok.Builder;

/** @param npcId with the million the client adds to the templates of NPCs */
@Builder(toBuilder = true)
public record PartySummon(
        int objectId,
        int npcId,
        int summonType,
        int ownerId,
        String name,
        int hp,
        int maxHp,
        int mp,
        int maxMp,
        int level) {}
