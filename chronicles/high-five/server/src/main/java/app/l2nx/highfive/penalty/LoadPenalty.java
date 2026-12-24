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
package app.l2nx.highfive.penalty;

import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.GameMasterStates;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.skill.SkillSource;
import app.l2nx.highfive.skill.Skills;
import java.util.List;

/** The heavier a player is laden, the slower they go and the worse they recover, in four steps. */
public final class LoadPenalty {
    private static final ComponentKey<Step> STEP = ComponentKey.of(Step.class);

    private LoadPenalty() {}

    private record Step(int level) {}

    /** @return 0 for none, 4 at most */
    public static int of(Player player) {
        final Step step = STEP.get(player);
        return (step == null) || GameMasterStates.isOnDiet(player) ? 0 : step.level();
    }

    /** What is carried, or the most that can be, has changed. */
    public static void refresh(Player player) {
        final int most = player.getMaxLoad();
        if (most <= 0) {
            return;
        }

        final int level = GameMasterStates.isOnDiet(player)
                ? 0
                : stepAt(((player.getCurrentLoad() - player.getBonusWeightPenalty()) * 1_000L) / most);
        // Asked whatever the step was: within the last one the load goes past the most, and back.
        player.setOverloaded((level > 0) && (player.getCurrentLoad() > most));

        final Step before = STEP.get(player);
        if (level == (before == null ? 0 : before.level())) {
            return;
        }

        if (level > 0) {
            STEP.attach(player, new Step(level));
            Skills.grant(
                    player,
                    SkillSource.WEIGHT,
                    List.of(SkillData.getInstance().getSkill(CommonSkill.WEIGHT_PENALTY.getId(), level)));
        } else {
            STEP.detach(player);
            Skills.revoke(player, SkillSource.WEIGHT);
        }
        player.broadcastUserInfo();
        player.showStatusIcons();
    }

    /** @param permille of the most that can be carried */
    private static int stepAt(long permille) {
        if (permille < 500) {
            return 0;
        }
        if (permille < 666) {
            return 1;
        }
        if (permille < 800) {
            return 2;
        }
        return permille < 1_000 ? 3 : 4;
    }
}
