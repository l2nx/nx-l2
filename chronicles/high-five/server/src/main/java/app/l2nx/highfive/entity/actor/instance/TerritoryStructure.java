/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.instance;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.combat.DamageRule;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldPartition;

/** What the territories protect in a war and can lose: a catapult, a Supplies Safe. Only who fights for another territory can hurt it. */
@SingleWriter
public class TerritoryStructure extends Monster implements DamageRule {
    public TerritoryStructure(NpcTemplate template) {
        super(template);
    }

    @Override
    public boolean canBeHurtBy(Creature attacker, boolean overTime, Skill skill) {
        WorldPartition.assertOwner();
        return (attacker != null) && isFoughtOverBy(attacker);
    }

    public boolean isFoughtOverBy(Creature attacker) {
        WorldPartition.assertOwner();
        return TerritoryWarManager.getInstance().isEnemyField(attacker.controller(), residenceId());
    }

    private int residenceId() {
        final Castle castle = CastleManager.getInstance().getCastle(this);
        return castle != null ? castle.getResidenceId() : getFort().getResidenceId();
    }
}
