/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.view;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.world.view.CombatStatsView;

public record CreatureCombatStats(Creature creature) implements CombatStatsView {
    @Override
    public int strength() {
        return creature.getSTR();
    }

    @Override
    public int dexterity() {
        return creature.getDEX();
    }

    @Override
    public int constitution() {
        return creature.getCON();
    }

    @Override
    public int intelligence() {
        return creature.getINT();
    }

    @Override
    public int wit() {
        return creature.getWIT();
    }

    @Override
    public int mentality() {
        return creature.getMEN();
    }

    @Override
    public double physicalAttack() {
        return creature.getPAtk(null);
    }

    @Override
    public double magicAttack() {
        return creature.getMAtk(null, null);
    }

    @Override
    public double physicalDefence() {
        return creature.getPDef(null);
    }

    @Override
    public double magicDefence() {
        return creature.getMDef(null, null);
    }

    @Override
    public int evasion() {
        return creature.getEvasionRate(null);
    }

    @Override
    public int accuracy() {
        return creature.getAccuracy();
    }

    @Override
    public int criticalRate() {
        return creature.getCriticalHit(null, null);
    }

    @Override
    public int magicCriticalRate() {
        return creature.getMCriticalHit(null, null);
    }

    @Override
    public Byte attackElement() {
        final byte element = creature.getAttackElement();
        return (element < 0) ? null : element;
    }

    @Override
    public int attackElementPower() {
        return creature.getAttackElementValue(creature.getAttackElement());
    }

    @Override
    public int elementDefence(byte element) {
        return creature.getDefenseElementValue(element);
    }
}
