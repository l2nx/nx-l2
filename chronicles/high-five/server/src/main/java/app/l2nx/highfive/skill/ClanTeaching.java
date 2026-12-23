/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.mechanics.skill.Skill;
import org.jspecify.annotations.Nullable;

/** What a clan learns from a trainer; the slice of clans keeps it. */
public interface ClanTeaching {
    /** @param subunit from the client, 0 for the main unit */
    boolean isNext(Clan clan, int subunit, Skill skill);

    /** @param subunit {@code null} for a skill of the whole clan */
    void teach(Clan clan, @Nullable Integer subunit, Skill skill);
}
