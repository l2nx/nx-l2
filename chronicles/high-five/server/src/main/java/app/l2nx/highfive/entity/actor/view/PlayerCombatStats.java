/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.view;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.world.view.CombatStatsView;

public record PlayerCombatStats(Player player) implements CombatStatsView {
    @Override
    public int strength() {
        return player.getSTR();
    }

    @Override
    public int dexterity() {
        return player.getDEX();
    }

    @Override
    public int constitution() {
        return player.getCON();
    }

    @Override
    public int intelligence() {
        return player.getINT();
    }

    @Override
    public int wit() {
        return player.getWIT();
    }

    @Override
    public int mentality() {
        return player.getMEN();
    }

    @Override
    public double physicalAttack() {
        return player.getPAtk(null);
    }

    @Override
    public double magicAttack() {
        return player.getMAtk(null, null);
    }

    @Override
    public double physicalDefence() {
        return player.getPDef(null);
    }

    @Override
    public double magicDefence() {
        return player.getMDef(null, null);
    }

    @Override
    public int evasion() {
        return player.getEvasionRate(null);
    }

    @Override
    public int accuracy() {
        return player.getAccuracy();
    }

    @Override
    public int criticalRate() {
        return player.getCriticalHit(null, null);
    }

    @Override
    public int magicCriticalRate() {
        return player.getMCriticalHit(null, null);
    }

    @Override
    public Byte attackElement() {
        final byte element = player.getAttackElement();
        return (element < 0) ? null : element;
    }

    @Override
    public int attackElementPower() {
        return player.getAttackElementValue(player.getAttackElement());
    }

    @Override
    public int elementDefence(byte element) {
        return player.getDefenseElementValue(element);
    }
}
