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
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.combat.DamageRule;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.managers.CHSiegeManager;
import app.l2nx.highfive.managers.FortSiegeManager;
import app.l2nx.highfive.managers.SiegeManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.siege.Siegable;
import app.l2nx.highfive.mechanics.siege.SiegeClan;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.siege.model.CastleSiegeHeadquarters;
import app.l2nx.highfive.repository.territory.model.TerritoryWarHeadquarters;
import app.l2nx.highfive.world.combat.Disposition;
import app.l2nx.highfive.world.combat.Hostility;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@SingleWriter
public class SiegeFlag extends Npc implements DamageRule {
    public static final int HEADQUARTERS = 35_062;
    public static final int OUTPOST = 36_590;

    private Clan clan;
    private Siegable siege;

    private final boolean advancedHeadquarter;

    private boolean canTalk;

    public SiegeFlag(Player player, NpcTemplate template, boolean advanced, boolean outPost) {
        super(template);
        setInstanceType(InstanceType.SiegeFlag);
        setDisposition(Disposition.FEATURE);

        if (TerritoryWarManager.getInstance().isTWInProgress()) {
            clan = player.getClan();
            canTalk = false;
            if (clan == null) {
                deleteMe();
            }

            if (outPost) {
                advancedHeadquarter = false;
                setInvul(true);
            } else {
                advancedHeadquarter = advanced;
                setInvul(false);
            }

            getStatus();
            return;
        }

        clan = player.getClan();
        canTalk = true;
        siege = SiegeManager.getInstance().getSiege(player.getX(), player.getY(), player.getZ());
        if (siege == null) {
            siege = FortSiegeManager.getInstance().getSiege(player.getX(), player.getY(), player.getZ());
        }

        if (siege == null) {
            siege = CHSiegeManager.getInstance().getSiege(player);
        }

        if ((clan == null) || (siege == null)) {
            throw new NullPointerException(getClass().getSimpleName() + ": Initialization failed.");
        }

        final SiegeClan sc = siege.getAttackerClan(clan);
        if (sc == null) {
            throw new NullPointerException(getClass().getSimpleName() + ": Cannot find siege clan.");
        }

        sc.addFlag(this);
        advancedHeadquarter = advanced;
        getStatus();
        setInvul(false);
    }

    public static SiegeFlag standInWar(Clan clan, boolean outpost, TerritoryWarHeadquarters headquarters) {
        WorldPartition.assertOwner();
        final SiegeFlag flag = new SiegeFlag(null, clan, outpost ? OUTPOST : HEADQUARTERS, false);
        flag.setInvul(outpost);
        flag.put(headquarters.x(), headquarters.y(), headquarters.z(), headquarters.heading());
        return flag;
    }

    /**
     * One that stood before the restart.
     *
     * @param siege {@code null} in a territory war
     */
    private SiegeFlag(Siegable siege, Clan clan, int npcId, boolean advanced) {
        super(NpcData.getInstance().getTemplate(npcId));
        setInstanceType(InstanceType.SiegeFlag);
        setDisposition(Disposition.FEATURE);
        this.clan = clan;
        this.siege = siege;
        advancedHeadquarter = advanced;
        canTalk = siege != null;
        if (siege != null) {
            siege.getAttackerClan(clan).addFlag(this);
        }
        getStatus();
        setInvul(false);
    }

    public static void stand(Siegable siege, Clan clan, CastleSiegeHeadquarters headquarters) {
        WorldPartition.assertOwner();
        final SiegeFlag flag = new SiegeFlag(siege, clan, HEADQUARTERS, headquarters.advanced());
        flag.put(headquarters.id().x(), headquarters.id().y(), headquarters.id().z(), headquarters.heading());
    }

    private void put(int x, int y, int z, int heading) {
        setTitle(clan.getName());
        Health.fillHpMp(this);
        setHeading(heading);
        spawnMe(x, y, z);
    }

    public CastleSiegeHeadquarters row(int castleId, UUID clanId) {
        WorldPartition.assertOwner();
        return CastleSiegeHeadquarters.builder()
                .id(CastleSiegeHeadquarters.Key.builder()
                        .castleId(castleId)
                        .clanId(clanId)
                        .x(getX())
                        .y(getY())
                        .z(getZ())
                        .build())
                .heading(getHeading())
                .advanced(advancedHeadquarter)
                .build();
    }

    void setCanTalk(boolean canTalk) {
        WorldPartition.assertOwner();
        this.canTalk = canTalk;
    }

    @Override
    protected boolean die(Creature killer) {
        WorldPartition.assertOwner();
        if (!super.die(killer)) {
            return false;
        }

        if ((siege != null) && (clan != null)) {
            final SiegeClan sc = siege.getAttackerClan(clan);
            if (sc != null) {
                sc.removeFlag(this);
            }
        } else if (clan != null) {
            TerritoryWarManager.getInstance().removeClanFlag(clan);
        }

        return true;
    }

    @Override
    public void onForcedAttack(Player player) {
        WorldPartition.assertOwner();
        onAction(player);
    }

    @Override
    public void onAction(Player player, boolean interact) {
        WorldPartition.assertOwner();
        if ((player == null) || !canTarget(player)) {
            return;
        }

        if (this != player.getTarget()) {
            player.setTarget(this);
        } else if (interact) {
            if (Hostility.attacksOnClick(player, this) && (Math.abs(player.getZ() - getZ()) < 100)) {
                player.getAI().setIntentionAttack(this);
            } else {
                player.getPort().emit(ActionCancelled.INSTANCE);
            }
        }
    }

    @Override
    public boolean canBeHurtBy(Creature attacker, boolean overTime, Skill skill) {
        WorldPartition.assertOwner();
        return true;
    }

    @Override
    public double takenOf(double damage) {
        WorldPartition.assertOwner();
        return advancedHeadquarter ? damage / 2 : damage;
    }

    /** The clan is called to help, once in a while. */
    @Override
    public void struck() {
        WorldPartition.assertOwner();
        if (canTalk()
                && (((getCastle() != null) && getCastle().getSiege().isInProgress())
                        || ((getFort() != null) && getFort().getSiege().isInProgress())
                        || ((getConquerableHall() != null)
                                && getConquerableHall().isInSiege()))
                && (clan != null)) {
            clan.broadcastToOnlineMembers(MessageShown.of(MessageKey.YOUR_BASE_IS_BEING_ATTACKED));
            setCanTalk(false);
            WorldPartition.loop().schedule(new ScheduleTalkTask(), 20000, TimeUnit.MILLISECONDS);
        }
    }

    private class ScheduleTalkTask implements Runnable {
        public ScheduleTalkTask() {}

        @Override
        public void run() {
            setCanTalk(true);
        }
    }

    private boolean canTalk() {
        return canTalk;
    }
}
