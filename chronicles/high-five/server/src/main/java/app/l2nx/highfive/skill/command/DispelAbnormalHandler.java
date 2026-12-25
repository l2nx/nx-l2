/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.skill.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.AbnormalType;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.enums.SkillFinishType;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.replication.StateChange;
import app.l2nx.highfive.session.GameContexts;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
class DispelAbnormalHandler implements ContextCommandHandler<Player, DispelAbnormal> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.CHARACTER;
    }

    @Override
    public void handle(Player player, DispelAbnormal command) {
        final Playable owner = ownerOf(player, command.handle());
        if (owner == null) {
            return;
        }
        final List<BuffInfo> shown = owner.getEffectList().shownAs(command.skillId());
        if (shown.isEmpty()) {
            // The client draws one that is gone.
            Replication.markChanged(owner, StateChange.EFFECTS);
            return;
        }
        // Two skills may have the same icon.
        shown.stream()
                .filter(info -> mayDispel(info.getSkill()))
                .findFirst()
                .ifPresent(info -> owner.getEffectList().remove(SkillFinishType.REMOVED, info));
    }

    private static Playable ownerOf(Player player, int handle) {
        if (player.getObjectId() == handle) {
            return player;
        }
        return player.hasSummon() && (player.getSummon().getObjectId() == handle) ? player.getSummon() : null;
    }

    // Asked of the effect that is there: a client may name any level of a skill.
    private static boolean mayDispel(Skill skill) {
        return skill.canBeDispeled()
                && !skill.isStayAfterDeath()
                && !skill.isDebuff()
                && (skill.getAbnormalType() != AbnormalType.TRANSFORM)
                && (!skill.isDance() || GameSettings.EFFECTS.get().dancesCancellable());
    }
}
