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
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.mechanics.olympiad.Hero;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.raidboss.RaidBossPointsManager;
import app.l2nx.highfive.rank.Ranks;

/** What a raid boss and a grand boss have in common. */
@SingleWriter
public abstract class Boss extends Monster {
    private boolean useRaidCurse = true;

    protected Boss(NpcTemplate template) {
        super(template);
        setIsRaid(true);
        setLethalable(false);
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
            rewardRaid(killer.controller());
        }
        return true;
    }

    private void rewardRaid(Player killer) {
        final MessageShown success = MessageShown.of(MessageKey.CONGRATULATIONS_YOUR_RAID_WAS_SUCCESSFUL);
        final Party party = killer.getParty();
        if (party == null) {
            killer.tell(success);
            recordKill(killer);
            return;
        }

        party.tell(success);
        try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
            party.collectMembers(members);
            for (Player member : members) {
                recordKill(member);
            }
        }
    }

    private void recordKill(Player player) {
        final int points = (int) getTemplate().getRaidPoints();
        // The first forms of Frintezza and Freya have none, and neither have the bosses of the altars.
        if (points > 0) {
            RaidBossPointsManager.getInstance().addPoints(player, getId(), points);
        }
        if (Ranks.isNoble(player)) {
            Hero.getInstance().setRBkilled(player.getObjectId(), getId());
        }
    }

    @Override
    public float getVitalityPoints(int level, long damage, int maxHp) {
        WorldPartition.assertOwner();
        return -super.getVitalityPoints(level, damage, maxHp) / 100;
    }

    @Override
    public boolean giveRaidCurse() {
        WorldPartition.assertOwner();
        return useRaidCurse;
    }
}
