/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.entity.actor;

import app.l2nx.highfive.clan.ClanSkillGrants;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.rank.Ranks;
import app.l2nx.highfive.skill.SkillList;
import app.l2nx.highfive.skill.SkillSource;
import app.l2nx.highfive.skill.Skills;

/** Makes a noble or a hero of a player, with the skills of the rank, or takes both away. */
public final class RankChanges {
    private RankChanges() {}

    public static void setNoble(Player player, boolean noble) {
        if (noble) {
            Skills.grant(
                    player,
                    SkillSource.NOBLE,
                    SkillTreeData.getInstance().getNobleSkillTree().values());
        } else {
            Skills.revoke(player, SkillSource.NOBLE);
        }

        Ranks.keep(player, noble, Ranks.isHero(player));
        ClanSkillGrants.refresh(player);
        SkillList.showSoon(player);
    }

    public static void setHero(Player player, boolean hero) {
        if (hero
                && (PlayerClasses.of(player).getBase()
                        == PlayerClasses.of(player).getActive())) {
            Skills.grant(
                    player,
                    SkillSource.HERO,
                    SkillTreeData.getInstance().getHeroSkillTree().values());
        } else {
            Skills.revoke(player, SkillSource.HERO);
        }

        Ranks.keep(player, Ranks.isNoble(player), hero);
        ClanSkillGrants.refresh(player);
        SkillList.showSoon(player);
    }
}
