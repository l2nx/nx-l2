/*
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
package app.l2nx.highfive.entity.actor.stat;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.config.FeatureConfig;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.instance.Door;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldPartition;

@SingleWriter
public class DoorStat extends CreatureStat {
    private int upgradeHpRatio = 1;

    public DoorStat(Door activeChar) {
        super(activeChar);
    }

    public int getUpgradeHpRatio() {
        WorldPartition.assertOwner();
        return upgradeHpRatio;
    }

    public void setUpgradeHpRatio(int value) {
        WorldPartition.assertOwner();
        upgradeHpRatio = value;
    }

    @Override
    public Door getActiveChar() {
        WorldPartition.assertOwner();
        return (Door) super.getActiveChar();
    }

    @Override
    public int getMaxHp() {
        WorldPartition.assertOwner();
        return super.getMaxHp() * upgradeHpRatio;
    }

    @Override
    public double getPDef(Creature target) {
        WorldPartition.assertOwner();
        return super.getPDef(target)
                * sealOfStrife(
                        FeatureConfig.ALT_SIEGE_DAWN_GATES_PDEF_MULT, FeatureConfig.ALT_SIEGE_DUSK_GATES_PDEF_MULT);
    }

    @Override
    public double getMDef(Creature target, Skill skill) {
        WorldPartition.assertOwner();
        return super.getMDef(target, skill)
                * sealOfStrife(
                        FeatureConfig.ALT_SIEGE_DAWN_GATES_MDEF_MULT, FeatureConfig.ALT_SIEGE_DUSK_GATES_MDEF_MULT);
    }

    /** The gates depend on who holds the Seal of Strife. */
    private static double sealOfStrife(double dawn, double dusk) {
        return switch (SevenSigns.getInstance().getSealOwner(SevenSigns.SEAL_STRIFE)) {
            case SevenSigns.CABAL_DAWN -> dawn;
            case SevenSigns.CABAL_DUSK -> dusk;
            default -> 1;
        };
    }
}
