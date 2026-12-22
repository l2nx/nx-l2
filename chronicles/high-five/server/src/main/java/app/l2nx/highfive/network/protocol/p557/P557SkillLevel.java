/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557;

import app.l2nx.highfive.data.xml.SkillData;
import lombok.Builder;

/**
 * High Five counts an enchanted skill on from its level, 100 a route; this client keeps the last level of the skill and
 * the enchant beside it, 1,000 a route.
 */
@Builder(toBuilder = true)
public record P557SkillLevel(int level, int subLevel) {
    private static final int ROUTE = 100;
    private static final int CLIENT_ROUTE = 1_000;

    public static P557SkillLevel of(int skillId, int level, SkillData skills) {
        if (level <= ROUTE) {
            return new P557SkillLevel(level, 0);
        }
        return new P557SkillLevel(skills.getMaxLevel(skillId), ((level / ROUTE) * CLIENT_ROUTE) + (level % ROUTE));
    }

    /** Both in one number, where the client reads one. */
    public int packed() {
        return level | (subLevel << 16);
    }

    /** As High Five counts it. */
    public static int read(int level, int subLevel) {
        return (subLevel == 0) ? level : ((subLevel / CLIENT_ROUTE) * ROUTE) + (subLevel % CLIENT_ROUTE);
    }
}
