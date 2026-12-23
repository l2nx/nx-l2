/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.scenario;

import lombok.Builder;

/**
 * How often a load bot of the battle does what, in slots of {@link BattleBehaviour#SLOT}. Assumed, not measured: a capture
 * of a real siege replaces them (spec 009 §5.1).
 *
 * @param retarget the next target although the last one lives
 * @param area whether every fifth offensive skill of the crowd hits an area
 */
@Builder(toBuilder = true)
record BattleRates(
        int walk, int retarget, int skill, boolean area, int selfBuff, int slow, int haste, int boots, int leave) {
    static final int NEVER = Integer.MAX_VALUE;

    static final BattleRates NORMAL = BattleRates.builder()
            .walk(8)
            .retarget(NEVER)
            .skill(8)
            .area(false)
            // War Cry is ready again after 45 s.
            .selfBuff(120)
            .slow(NEVER)
            .haste(120)
            .boots(120)
            .leave(NEVER)
            .build();

    static final BattleRates HEAVY = NORMAL.toBuilder()
            .walk(4)
            .retarget(10)
            .skill(4)
            .area(true)
            .slow(20)
            .leave(2_400)
            .build();

    /** The walks of {@link #NORMAL} and nothing else. */
    static final BattleRates WALKS_ONLY = NORMAL.toBuilder()
            .skill(NEVER)
            .selfBuff(NEVER)
            .haste(NEVER)
            .boots(NEVER)
            .build();

    /** Casts on itself again and again and does nothing else. */
    static final BattleRates BUFFS_ONLY =
            WALKS_ONLY.toBuilder().walk(NEVER).selfBuff(8).build();
}
