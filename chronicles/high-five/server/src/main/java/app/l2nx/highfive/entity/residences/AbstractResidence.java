/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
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
package app.l2nx.highfive.entity.residences;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.type.ResidenceZone;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.events.ListenersContainer;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.skill.SkillSource;
import app.l2nx.highfive.skill.Skills;
import java.util.List;

/**
 * @author xban1x
 */
@SingleWriter
public abstract class AbstractResidence extends ListenersContainer {
    private final int residenceId;

    private String name;

    private final List<SkillHolder> residentialSkills;

    public AbstractResidence(int residenceId) {
        this.residenceId = residenceId;
        residentialSkills = SkillTreeData.getInstance().getAvailableResidentialSkills(residenceId).stream()
                .map(skill -> new SkillHolder(skill.getSkillId(), skill.getSkillLevel()))
                .toList();
    }

    /** The exact class of this residence's zone, which the zone manager indexes by residence id. */
    protected abstract Class<? extends ResidenceZone> residenceZoneType();

    public int getResidenceId() {
        WorldPartition.assertOwner();
        return residenceId;
    }

    public String getName() {
        WorldPartition.assertOwner();
        return name;
    }

    public void setName(String name) {
        WorldPartition.assertOwner();
        this.name = name;
    }

    public ResidenceZone getResidenceZone() {
        WorldPartition.assertOwner();
        return ZoneManager.getInstance().getZoneByResidenceId(residenceId, residenceZoneType());
    }

    public void giveResidentialSkills(Player player) {
        WorldPartition.assertOwner();
        Skills.grant(player, SkillSource.RESIDENCE, residentialSkills());
    }

    public void removeResidentialSkills(Player player) {
        WorldPartition.assertOwner();
        Skills.revoke(player, SkillSource.RESIDENCE);
    }

    protected List<Skill> residentialSkills() {
        return residentialSkills.stream().map(SkillHolder::getSkill).toList();
    }

    @Override
    public boolean equals(Object obj) {
        return (obj instanceof AbstractResidence other) && (other.residenceId == residenceId);
    }

    @Override
    public int hashCode() {
        return Integer.hashCode(residenceId);
    }

    @Override
    public String toString() {
        return name + "(" + residenceId + ")";
    }
}
