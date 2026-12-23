/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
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
package app.l2nx.highfive.entity.zone.type;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.config.FeatureConfig;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.Parting;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.Snapshot;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.enums.player.MountType;
import app.l2nx.highfive.entity.actor.enums.player.TeleportWhereType;
import app.l2nx.highfive.entity.actor.transform.Transform;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.CHSiegeManager;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.FortSiegeManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.FortSiege;
import app.l2nx.highfive.mechanics.siege.Siegable;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.siege.SiegeSides;
import lombok.extern.slf4j.Slf4j;

/**
 * A siege zone
 * @author durgus, Skache
 */
@Slf4j
@SingleWriter
public class SiegeZone extends ZoneType {
    private static final int DISMOUNT_DELAY = 5;

    private int siegeableId = -1;

    private Siegable siege;
    private boolean activeSiege;

    public SiegeZone(int id) {
        super(id);
    }

    @Override
    public void setParameter(String name, String value) {
        WorldPartition.assertOwner();
        if (name.equals("castleId")) {
            if (siegeableId != -1) {
                throw new IllegalArgumentException("Siege object already defined!");
            }

            siegeableId = Integer.parseInt(value);
        } else if (name.equals("fortId")) {
            if (siegeableId != -1) {
                throw new IllegalArgumentException("Siege object already defined!");
            }

            siegeableId = Integer.parseInt(value);
        } else if (name.equals("clanHallId")) {
            if (siegeableId != -1) {
                throw new IllegalArgumentException("Siege object already defined!");
            }

            siegeableId = Integer.parseInt(value);
            if (!CHSiegeManager.getInstance().getConquerableHalls().containsKey(siegeableId)) {
                log.warn("Siegable clan hall with id {} does not exist!", value);
            }
        } else {
            super.setParameter(name, value);
        }
    }

    @Override
    protected void onEnter(Creature creature) {
        if (!activeSiege) {
            return;
        }

        creature.setInsideZone(ZoneId.PVP, true);
        creature.setInsideZone(ZoneId.SIEGE, true);
        creature.setInsideZone(ZoneId.NO_SUMMON_FRIEND, true);

        if (!(creature instanceof Player player)) {
            return;
        }
        SiegeSides.entered(player, siegeableId);
        if (SiegeSides.takesPartHere(player)) {
            player.setInSiege(true);
            if (siege.giveFame() && (siege.getFameFrequency() > 0)) {
                player.startFameTask(siege.getFameFrequency() * 1000, siege.getFameAmount());
            }
        }

        creature.tell(MessageKey.YOU_HAVE_ENTERED_A_COMBAT_ZONE);

        if (FeatureConfig.ALLOW_MOUNTS_DURING_SIEGE) {
            return;
        }

        if (player.isGM()) {
            player.sendMessage("You have entered a siege zone. GM dismount restrictions are ignored.");
            return;
        }

        final Castle castle = CastleManager.getInstance().getCastleById(siegeableId);
        final boolean isCastleLord =
                (castle != null) && player.isClanLeader() && (player.getClanId() == castle.getOwnerId());
        if (player.getMountType() == MountType.WYVERN) {
            if (!isCastleLord) {
                player.tell(
                        MessageKey
                                .THIS_AREA_CANNOT_BE_ENTERED_WHILE_MOUNTED_ATOP_OF_A_WYVERN_YOU_WILL_BE_DISMOUNTED_FROM_YOUR_WYVERN_IF_YOU_DO_NOT_LEAVE);
                player.enteredNoLanding(DISMOUNT_DELAY);
            }
        } else if (player.isMounted() && (player.getMountType() != MountType.WYVERN)) {
            // The lord keeps a strider: summoning a wyvern requires being mounted on one first.
            final boolean isCastleLordOnStrider = (player.getMountType() == MountType.STRIDER) && isCastleLord;
            if (!isCastleLordOnStrider) {
                player.dismount();
            }
        }

        final Transform transform = player.getTransformation();
        if ((transform != null) && transform.isRiding()) {
            player.untransform();
        }
    }

    @Override
    protected void onExit(Creature creature) {
        // Not of who was sent out before the siege began and arrives in the town now.
        final boolean leavesASiege = activeSiege && creature.isInsideZone(ZoneId.SIEGE);
        creature.setInsideZone(ZoneId.PVP, false);
        creature.setInsideZone(ZoneId.SIEGE, false);
        creature.setInsideZone(ZoneId.NO_SUMMON_FRIEND, false);
        if (leavesASiege && (creature instanceof Player player)) {
            creature.tell(MessageKey.YOU_HAVE_LEFT_A_COMBAT_ZONE);
            if (player.getMountType() == MountType.WYVERN) {
                player.exitedNoLanding();
            }

            if (player.getPvpFlag() == 0) {
                player.startPvPFlag();
            }
        }

        if (!(creature instanceof Player player)) {
            return;
        }
        SiegeSides.left(player, siegeableId);
        player.stopFameTask();
        player.setInSiege(false);

        if (!(siege instanceof FortSiege) || (player.getInventory().getItemByItemId(9819) == null)) {
            return;
        }

        final Fort fort = FortManager.getInstance().getFortById(siegeableId);
        if (fort != null) {
            FortSiegeManager.getInstance().dropCombatFlag(player, fort.getResidenceId());
        } else {
            Items.charge(ItemProcessType.DESTROY, player, 9819, 1, null);
        }

        final Summon summon = player.getSummon();
        if (summon != null) {
            summon.abortAttack();
            summon.abortCast();
            summon.stopAllEffects();
            summon.unSummon(player);
        }
    }

    @Override
    public void onDieInside(Creature creature) {
        WorldPartition.assertOwner();
        if (!activeSiege || !(creature instanceof Player player) || (SiegeSides.of(player, siegeableId) == null)) {
            return;
        }

        int level = 1;
        final BuffInfo info = creature.getEffectList().getBuffInfoBySkillId(5660);
        if (info != null) {
            level = Math.min(level + info.getSkill().getLevel(), 5);
        }

        final Skill skill = SkillData.getInstance().getSkill(5660, level);
        if (skill != null) {
            skill.applyEffects(creature, creature);
        }
    }

    @Override
    public void onPlayerLogoutInside(Player player) {
        WorldPartition.assertOwner();
        if (player.getClanId() != siegeableId) {
            player.teleToLocation(TeleportWhereType.TOWN);
        }
    }

    /** After {@link #setActive}. The whole garrison of a castle may be inside. */
    public void updateZoneStatusForCharactersInside() {
        WorldPartition.assertOwner();
        final boolean active = activeSiege;
        // Entering may dismount or teleport, so the walk runs over a copy.
        try (Snapshot<Creature> inside = ScratchBuffers.empty()) {
            collectCharactersInside(inside);
            for (Creature creature : inside) {
                MassWork.run(Kind.CROWD, () -> {
                    // Who has left the zone meanwhile lost its state there, who has come back since has got it.
                    // The zone lets a teleported one go only when it arrives.
                    if (isCharacterInZone(creature)
                            && !creature.isTeleporting()
                            && active == activeSiege
                            && active != creature.isInsideZone(ZoneId.SIEGE)) {
                        updateStatus(creature);
                    }
                });
            }
        }
    }

    private void updateStatus(Creature creature) {
        if (activeSiege) {
            onEnter(creature);
            return;
        }
        creature.setInsideZone(ZoneId.PVP, false);
        creature.setInsideZone(ZoneId.SIEGE, false);
        creature.setInsideZone(ZoneId.NO_SUMMON_FRIEND, false);

        if (creature instanceof Player player) {
            SiegeSides.left(player, siegeableId);
            creature.tell(MessageKey.YOU_HAVE_LEFT_A_COMBAT_ZONE);
            player.stopFameTask();
            if (player.getMountType() == MountType.WYVERN) {
                player.exitedNoLanding();
            }
        }
    }

    public int getSiegeObjectId() {
        WorldPartition.assertOwner();
        return siegeableId;
    }

    public boolean isActive() {
        WorldPartition.assertOwner();
        return activeSiege;
    }

    public void setActive(boolean value) {
        WorldPartition.assertOwner();
        activeSiege = value;
    }

    public void setSiegeInstance(Siegable siege) {
        WorldPartition.assertOwner();
        this.siege = siege;
    }

    public void banishForeigners(int owningClanId) {
        WorldPartition.assertOwner();
        try (Snapshot<Player> players = ScratchBuffers.empty()) {
            collectPlayersInside(players);
            Parting.sendAway(
                    players,
                    player -> isCharacterInZone(player) && player.getClanId() != owningClanId,
                    player -> player.teleToLocation(TeleportWhereType.TOWN));
        }
    }
}
