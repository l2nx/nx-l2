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
package app.l2nx.highfive.mechanics.olympiad;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.clan.ClanSkillGrants;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.OlympiadConfig;
import app.l2nx.highfive.config.custom.DualboxCheckConfig;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyMessageType;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.zone.type.OlympiadStadiumZone;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.AntiFeedManager;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExOlympiadMode;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.skill.Cooldowns;
import app.l2nx.highfive.skill.view.CooldownsShown;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * @author godson, GodKratos, Pere, DS
 */
@Slf4j
@SingleWriter
public abstract class AbstractOlympiadGame {

    private static final Logger OLYMPIAD_LOG = LoggerFactory.getLogger("olympiad");

    protected static final String POINTS = "olympiad_points";
    protected static final String COMP_DONE = "competitions_done";
    protected static final String COMP_WON = "competitions_won";
    protected static final String COMP_LOST = "competitions_lost";
    protected static final String COMP_DRAWN = "competitions_drawn";
    protected static final String COMP_DONE_WEEK = "competitions_done_week";
    protected static final String COMP_DONE_WEEK_CLASSED = "competitions_done_week_classed";
    protected static final String COMP_DONE_WEEK_NON_CLASSED = "competitions_done_week_non_classed";
    protected static final String COMP_DONE_WEEK_TEAM = "competitions_done_week_team";

    protected long startTime = 0;

    protected boolean aborted = false;

    protected final int stadiumId;

    protected AbstractOlympiadGame(int id) {
        stadiumId = id;
    }

    public int getStadiumId() {
        WorldPartition.assertOwner();
        return stadiumId;
    }

    protected boolean makeCompetitionStart() {
        startTime = ClockBridge.wallMillis();
        return !aborted;
    }

    protected void addPointsToParticipant(Participant par, int points) {
        par.updateStat(POINTS, points);
        final MessageShownBuilder sm =
                MessageShown.builder(MessageKey.C1_HAS_EARNED_S2_POINTS_IN_THE_GRAND_OLYMPIAD_GAMES);
        sm.text(par.getName());
        sm.number(points);
        tell(sm.build());
    }

    protected void removePointsFromParticipant(Participant par, int points) {
        par.updateStat(POINTS, -points);
        final MessageShownBuilder sm =
                MessageShown.builder(MessageKey.C1_HAS_LOST_S2_POINTS_IN_THE_GRAND_OLYMPIAD_GAMES);
        sm.text(par.getName());
        sm.number(points);
        tell(sm.build());
    }

    /**
     * Function return null if player passed all checks or SystemMessage with reason for broadcast to opponent(s).
     * @param player
     * @return
     */
    protected static MessageShown checkDefaulted(Player player) {
        if ((player == null) || !player.isOnline()) {
            return MessageShown.of(
                    MessageKey
                            .YOUR_OPPONENT_MADE_HASTE_WITH_THEIR_TAIL_BETWEEN_THEIR_LEGS_THE_MATCH_HAS_BEEN_CANCELLED);
        }

        if ((player.getClient() == null) || player.getClient().isDetached()) {
            return MessageShown.of(
                    MessageKey
                            .YOUR_OPPONENT_MADE_HASTE_WITH_THEIR_TAIL_BETWEEN_THEIR_LEGS_THE_MATCH_HAS_BEEN_CANCELLED);
        }

        // safety precautions
        if (player.inObserverMode() || player.isRegisteredOnEvent()) {
            return MessageShown.of(
                    MessageKey.YOUR_OPPONENT_DOES_NOT_MEET_THE_REQUIREMENTS_TO_DO_BATTLE_THE_MATCH_HAS_BEEN_CANCELLED);
        }

        MessageShownBuilder sm;
        if (player.isDead()) {
            sm = MessageShown.builder(MessageKey.C1_IS_CURRENTLY_DEAD_AND_CANNOT_PARTICIPATE_IN_THE_OLYMPIAD);
            sm.player(player.getAppearance().getVisibleName());
            player.tell(sm.build());
            return MessageShown.of(
                    MessageKey.YOUR_OPPONENT_DOES_NOT_MEET_THE_REQUIREMENTS_TO_DO_BATTLE_THE_MATCH_HAS_BEEN_CANCELLED);
        }

        if (player.isSubClassActive()) {
            sm = MessageShown.builder(
                    MessageKey
                            .C1_DOES_NOT_MEET_THE_PARTICIPATION_REQUIREMENTS_YOU_CANNOT_PARTICIPATE_IN_THE_OLYMPIAD_BECAUSE_YOU_HAVE_CHANGED_TO_YOUR_SUB_CLASS);
            sm.player(player.getAppearance().getVisibleName());
            player.tell(sm.build());
            return MessageShown.of(
                    MessageKey.YOUR_OPPONENT_DOES_NOT_MEET_THE_REQUIREMENTS_TO_DO_BATTLE_THE_MATCH_HAS_BEEN_CANCELLED);
        }

        if (player.isCursedWeaponEquipped()) {
            sm = MessageShown.builder(
                    MessageKey
                            .C1_DOES_NOT_MEET_THE_PARTICIPATION_REQUIREMENTS_THE_OWNER_OF_S2_CANNOT_PARTICIPATE_IN_THE_OLYMPIAD);
            sm.player(player.getAppearance().getVisibleName());
            sm.item(player.getCursedWeaponEquippedId());
            player.tell(sm.build());
            return MessageShown.of(
                    MessageKey.YOUR_OPPONENT_DOES_NOT_MEET_THE_REQUIREMENTS_TO_DO_BATTLE_THE_MATCH_HAS_BEEN_CANCELLED);
        }

        if (!player.isInventoryUnder90(true)) {
            sm = MessageShown.builder(
                    MessageKey
                            .C1_DOES_NOT_MEET_THE_PARTICIPATION_REQUIREMENTS_YOU_CANNOT_PARTICIPATE_IN_THE_OLYMPIAD_BECAUSE_YOUR_INVENTORY_SLOT_EXCEEDS_80);
            sm.player(player.getAppearance().getVisibleName());
            player.tell(sm.build());
            return MessageShown.of(
                    MessageKey.YOUR_OPPONENT_DOES_NOT_MEET_THE_REQUIREMENTS_TO_DO_BATTLE_THE_MATCH_HAS_BEEN_CANCELLED);
        }

        return null;
    }

    protected static boolean portPlayerToArena(Participant par, Location loc, int id) {
        final Player player = par.getPlayer();
        if ((player == null) || !player.isOnline()) {
            return false;
        }

        try {
            player.setLastLocation();
            if (player.isSitting()) {
                player.standUp();
            }

            player.setTarget(null);

            player.setOlympiadGameId(id);
            player.setInOlympiadMode(true);
            player.setOlympiadStart(false);
            player.setOlympiadSide(par.getSide());
            player.setOlympiadBuffCount(OlympiadConfig.OLYMPIAD_MAX_BUFFS);
            loc.setInstanceId(OlympiadGameManager.getInstance()
                    .getOlympiadTask(id)
                    .getZone()
                    .getInstanceId());
            player.teleToLocation(loc, false);
            player.sendPacket(new ExOlympiadMode(2));

            // FIXME: Make sure player has no buffs.
            cleanEffects(player);
        } catch (Exception e) {
            log.warn(e.getMessage(), e);
            return false;
        }

        return true;
    }

    protected void removals(Player player, boolean removeParty) {
        try {
            if (player == null) {
                return;
            }

            // Remove Buffs
            player.stopAllEffectsExceptThoseThatLastThroughDeath();

            // Remove Clan Skills
            final Clan clan = player.getClan();
            if (clan != null) {
                ClanSkillGrants.take(player, clan);
                if (clan.getCastleId() > 0) {
                    final Castle castle = CastleManager.getInstance().getCastleByOwner(clan);
                    if (castle != null) {
                        castle.removeResidentialSkills(player);
                    }
                }

                if (clan.getFortId() > 0) {
                    final Fort fort = FortManager.getInstance().getFortByOwner(clan);
                    if (fort != null) {
                        fort.removeResidentialSkills(player);
                    }
                }
            }

            // Abort casting if player casting.
            player.abortAttack();
            player.abortCast();

            // Force the character to be visible.
            player.setInvisible(false);

            // Heal Player fully
            player.setCurrentCp(player.getMaxCp());
            player.setCurrentHp(player.getMaxHp());
            player.setCurrentMp(player.getMaxMp());

            // Remove Summon's Buffs
            if (player.hasSummon()) {
                final Summon summon = player.getSummon();
                summon.stopAllEffectsExceptThoseThatLastThroughDeath();
                summon.abortAttack();
                summon.abortCast();

                if (summon.isPet()) {
                    summon.unSummon(player);
                }
            }

            // stop any cubic that has been given by other player.
            player.stopCubicsByOthers();

            // Remove player from his party.
            if (removeParty) {
                final Party party = player.getParty();
                if (party != null) {
                    party.removePartyMember(player, PartyMessageType.EXPELLED);
                }
            }

            // Remove Agathion
            if (player.getAgathionId() > 0) {
                player.setAgathionId(0);
                player.broadcastUserInfo();
            }

            player.checkItemRestriction();

            // Remove shot automation
            player.disableAutoShotsAll();

            // Discharge any active shots
            final Item item = player.getActiveWeaponInstance();
            if (item != null) {
                item.unChargeAllShots();
            }

            // enable skills with cool time <= 15 minutes
            for (Skill skill : player.getAllSkills()) {
                if (skill.getReuseDelay() <= 900000) {
                    Cooldowns.end(player, skill);
                }
            }

            player.sendSkillList();
            player.tell(CooldownsShown.of(player));
        } catch (Exception e) {
            log.warn(e.getMessage(), e);
        }
    }

    protected static void cleanEffects(Player player) {
        try {
            // prevent players kill each other
            player.setOlympiadStart(false);
            player.setTarget(null);
            player.abortAttack();
            player.abortCast();
            player.getAI().setIntentionIdle();

            if (player.isDead()) {
                player.setDead(false);
                player.standUp();
            }

            player.stopAllEffectsExceptThoseThatLastThroughDeath();
            player.clearSouls();
            player.clearCharges();
            if (player.getAgathionId() > 0) {
                player.setAgathionId(0);
            }

            final Summon summon = player.getSummon();
            if ((summon != null) && !summon.isDead()) {
                summon.setTarget(null);
                summon.abortAttack();
                summon.abortCast();
                summon.getAI().setIntentionIdle();
                summon.stopAllEffectsExceptThoseThatLastThroughDeath();
            }

            player.setCurrentCp(player.getMaxCp());
            player.setCurrentHp(player.getMaxHp());
            player.setCurrentMp(player.getMaxMp());
            player.getStatus().startHpMpRegeneration();
        } catch (Exception e) {
            log.warn(e.getMessage(), e);
        }
    }

    /** Frees the participant of this match, unless it has left the game or is in another match by now. */
    protected final void statusBack(Participant participant) {
        final Player player = participant.getPlayer();
        if ((player == null) || participant.isDisconnected() || (player.getOlympiadGameId() != stadiumId)) {
            return;
        }
        if (participant.isDefaulted()) {
            // It has never been in the arena: nothing was taken from it, and it is not healed.
            player.setOlympiadGameId(-1);
            // A store left open has given it back when its owner logged out.
            if (!player.isInOfflineMode()) {
                giveBackTheAddress(player);
            }
        } else {
            playerStatusBack(player);
        }
    }

    private static void giveBackTheAddress(Player player) {
        if (DualboxCheckConfig.DUALBOX_CHECK_MAX_OLYMPIAD_PARTICIPANTS_PER_IP > 0) {
            AntiFeedManager.getInstance().removePlayer(AntiFeedManager.OLYMPIAD_ID, player);
        }
    }

    private void playerStatusBack(Player player) {
        try {
            if (player.isTransformed()) {
                player.untransform();
            }

            if (player.isInOlympiadMode()) {
                player.sendPacket(new ExOlympiadMode(0));
            }

            player.setInOlympiadMode(false);
            player.setOlympiadStart(false);
            player.setOlympiadSide(-1);
            player.setOlympiadGameId(-1);

            // Add Clan Skills
            final Clan clan = player.getClan();
            if (clan != null) {
                ClanSkillGrants.give(player);
                if (clan.getCastleId() > 0) {
                    final Castle castle = CastleManager.getInstance().getCastleByOwner(clan);
                    if (castle != null) {
                        castle.giveResidentialSkills(player);
                    }
                }

                if (clan.getFortId() > 0) {
                    final Fort fort = FortManager.getInstance().getFortByOwner(clan);
                    if (fort != null) {
                        fort.giveResidentialSkills(player);
                    }
                }

                player.sendSkillList();
            }

            // heal again after adding clan skills
            player.setCurrentCp(player.getMaxCp());
            player.setCurrentHp(player.getMaxHp());
            player.setCurrentMp(player.getMaxMp());
            player.getStatus().startHpMpRegeneration();

            giveBackTheAddress(player);
        } catch (Exception e) {
            log.warn("portPlayersToArena()", e);
        }
    }

    protected void portPlayerBack(Player player) {
        if (player == null) {
            return;
        }

        final Location loc = player.getLastLocation();
        if ((loc.getX() == 0) && (loc.getY() == 0)) {
            return;
        }

        player.setIsPendingRevive(false);
        player.setInstanceId(0);
        player.teleToLocation(loc);
        player.unsetLastLocation();
    }

    public static void rewardParticipant(Player player, int[][] reward) {
        WorldPartition.assertOwner();
        if ((player == null) || !player.isOnline() || (reward == null)) {
            return;
        }

        try {
            for (int[] it : reward) {
                if ((it == null) || (it.length != 2)) {
                    continue;
                }

                Items.grant(ItemProcessType.REWARD, player, it[0], it[1], null);
            }
        } catch (Exception e) {
            log.warn(e.getMessage(), e);
        }
    }

    public abstract CompetitionType getType();

    public abstract String[] getPlayerNames();

    public abstract boolean containsParticipant(int playerId);

    public abstract void sendOlympiadInfo(Creature creature);

    public abstract void broadcastOlympiadInfo(OlympiadStadiumZone stadium);

    protected abstract void tell(ViewEvent event);

    protected abstract boolean needBuffers();

    protected abstract boolean checkDefaulted();

    protected abstract void removals();

    protected abstract boolean portPlayersToArena(List<Location> spawns);

    protected abstract void cleanEffects();

    protected abstract void portPlayersBack();

    protected abstract void playersStatusBack();

    protected abstract void clearPlayers();

    protected abstract void handleDisconnect(Player player);

    protected abstract void resetDamage();

    protected abstract void addDamage(Player player, int damage);

    protected abstract boolean checkBattleStatus();

    protected abstract boolean haveWinner();

    protected abstract void validateWinner(OlympiadStadiumZone stadium);

    protected abstract int getDivider();

    protected abstract int[][] getReward();

    protected abstract String getWeeklyMatchType();

    protected abstract void makePlayersInvul();

    protected abstract void removePlayersInvul();
}
