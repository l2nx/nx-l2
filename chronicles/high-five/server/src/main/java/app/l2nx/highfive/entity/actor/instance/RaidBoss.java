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
package app.l2nx.highfive.entity.actor.instance;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.entity.actor.enums.npc.RaidBossStatus;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.managers.RaidBossPointsManager;
import app.l2nx.highfive.managers.RaidBossSpawnManager;
import app.l2nx.highfive.mechanics.olympiad.Hero;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.partition.WorldPartition;

@SingleWriter
public class RaidBoss extends Monster {
    private RaidBossStatus raidStatus;

    private boolean useRaidCurse = true;

    public RaidBoss(NpcTemplate template) {
        super(template);
        setInstanceType(InstanceType.RaidBoss);
        setIsRaid(true);
        setLethalable(false);
    }

    public RaidBossStatus getRaidStatus() {
        WorldPartition.assertOwner();
        return raidStatus;
    }

    public void setRaidStatus(RaidBossStatus raidStatus) {
        WorldPartition.assertOwner();
        this.raidStatus = raidStatus;
    }

    public void setUseRaidCurse(boolean useRaidCurse) {
        WorldPartition.assertOwner();
        this.useRaidCurse = useRaidCurse;
    }

    @Override
    public void onSpawn() {
        WorldPartition.assertOwner();
        setRandomWalking(false);
        super.onSpawn();
    }

    @Override
    protected boolean die(Creature killer) {
        WorldPartition.assertOwner();
        if (!super.die(killer)) {
            return false;
        }

        if ((killer != null) && killer.isPlayable()) {
            final MessageShownBuilder msg = MessageShown.builder(MessageKey.CONGRATULATIONS_YOUR_RAID_WAS_SUCCESSFUL);
            final Player player = killer.controller();
            final Party party = player.getParty();
            if (party != null) {
                party.tell(msg.build());
                try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                    party.collectMembers(members);
                    for (Player member : members) {
                        RaidBossPointsManager.getInstance()
                                .addPoints(
                                        member,
                                        getId(),
                                        (getLevel() / 2) + ClockBridge.random().nextInt(-5, 6));
                        if (member.isNoble()) {
                            Hero.getInstance().setRBkilled(member.getObjectId(), getId());
                        }
                    }
                }
            } else {
                player.tell(msg.build());
                RaidBossPointsManager.getInstance()
                        .addPoints(
                                player,
                                getId(),
                                (getLevel() / 2) + ClockBridge.random().nextInt(-5, 6));
                if (player.isNoble()) {
                    Hero.getInstance().setRBkilled(player.getObjectId(), getId());
                }
            }
        }

        RaidBossSpawnManager.getInstance().updateStatus(this, true);
        return true;
    }

    @Override
    public float getVitalityPoints(int level, long damage, int maxHp) {
        WorldPartition.assertOwner();
        return -super.getVitalityPoints(level, damage, maxHp) / 100;
    }

    @Override
    public boolean useVitalityRate() {
        WorldPartition.assertOwner();
        return PlayerConfig.RAIDBOSS_USE_VITALITY;
    }

    @Override
    public boolean giveRaidCurse() {
        WorldPartition.assertOwner();
        return useRaidCurse;
    }
}
