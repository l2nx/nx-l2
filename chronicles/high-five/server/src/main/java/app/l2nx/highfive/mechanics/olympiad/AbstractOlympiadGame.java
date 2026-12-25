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
import app.l2nx.highfive.autoshot.AutoShots;
import app.l2nx.highfive.clan.ClanSkillGrants;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.combat.PendingRevivals;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Postures;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.transform.Transformations;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyMessageType;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.zone.type.OlympiadStadiumZone;
import app.l2nx.highfive.item.ItemAmount;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.movement.Seats;
import app.l2nx.highfive.observer.Observers;
import app.l2nx.highfive.olympiad.OlympiadMatchFought;
import app.l2nx.highfive.olympiad.OlympiadMatchFought.OlympiadMatchFoughtBuilder;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.olympiad.view.OlympiadModeChanged;
import app.l2nx.highfive.olympiad.view.OlympiadModeChanged.Mode;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.pet.Agathions;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.skill.Charges;
import app.l2nx.highfive.skill.Cooldowns;
import app.l2nx.highfive.skill.Cubics;
import app.l2nx.highfive.skill.SkillList;
import app.l2nx.highfive.skill.Souls;
import app.l2nx.highfive.skill.view.CooldownsShown;
import java.util.List;
import java.util.stream.Stream;
import lombok.extern.slf4j.Slf4j;

/**
 * @author godson, GodKratos, Pere, DS
 */
@Slf4j
@SingleWriter
public abstract class AbstractOlympiadGame {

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

    /** @param change what the match has given or taken already */
    protected static OlympiadInfo resultOf(Participant participant, int damage, int change) {
        return OlympiadInfo.builder()
                .name(participant.getName())
                .clanName(participant.getClanName())
                .clanId(participant.getClanId())
                .classId(participant.getBaseClass())
                .damage(damage)
                .currentPoints(participant.getStats().getInt(POINTS))
                .diffPoints(change)
                .build();
    }

    /** For a match that was fought, whatever its end. */
    protected void tellScripts(boolean tie, int winside, List<Participant> one, List<Participant> two) {
        final List<Player> sideOne = inTheGame(one);
        final List<Player> sideTwo = inTheGame(two);
        final OlympiadMatchFoughtBuilder match = OlympiadMatchFought.builder().type(getType());
        if (tie) {
            match.winners(List.of())
                    .losers(List.of())
                    .tied(Stream.concat(sideOne.stream(), sideTwo.stream()).toList());
        } else {
            match.winners(winside == 2 ? sideOne : sideTwo)
                    .losers(winside == 1 ? sideTwo : sideOne)
                    .tied(List.of());
        }
        DomainEvents.publish(match.build());
    }

    private static List<Player> inTheGame(List<Participant> side) {
        return side.stream()
                .map(Participant::getPlayer)
                .filter(player -> (player != null) && player.isOnline())
                .toList();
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
        if (Observers.isObserver(player) || EventPlayers.isRegistered(player)) {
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

        if (PlayerClasses.of(player).isSubclassInPlay()) {
            sm = MessageShown.builder(
                    MessageKey
                            .C1_DOES_NOT_MEET_THE_PARTICIPATION_REQUIREMENTS_YOU_CANNOT_PARTICIPATE_IN_THE_OLYMPIAD_BECAUSE_YOU_HAVE_CHANGED_TO_YOUR_SUB_CLASS);
            sm.player(player.getAppearance().getVisibleName());
            player.tell(sm.build());
            return MessageShown.of(
                    MessageKey.YOUR_OPPONENT_DOES_NOT_MEET_THE_REQUIREMENTS_TO_DO_BATTLE_THE_MATCH_HAS_BEEN_CANCELLED);
        }

        if (CursedHolders.isHolder(player)) {
            sm = MessageShown.builder(
                    MessageKey
                            .C1_DOES_NOT_MEET_THE_PARTICIPATION_REQUIREMENTS_THE_OWNER_OF_S2_CANNOT_PARTICIPATE_IN_THE_OLYMPIAD);
            sm.player(player.getAppearance().getVisibleName());
            sm.item(CursedHolders.weaponOf(player));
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
            OlympiadMatches.keepPlaceBefore(player);
            if (Seats.isSitting(player)) {
                Postures.standUp(player);
            }

            player.setTarget(null);

            OlympiadMatches.enterArena(
                    player,
                    id,
                    par.getSide(),
                    GameSettings.OLYMPIAD.get().match().buffs());
            loc.setInstanceId(OlympiadGameManager.getInstance()
                    .getOlympiadTask(id)
                    .getZone()
                    .getInstanceId());
            player.teleToLocation(loc, false);
            player.tell(new OlympiadModeChanged(Mode.FIGHTS));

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
                ClanSkillGrants.take(player);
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
            Health.fill(player);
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
            Cubics.dismissThoseOfOthers(player);

            // Remove player from his party.
            if (removeParty) {
                final Party party = player.getParty();
                if (party != null) {
                    party.removePartyMember(player, PartyMessageType.EXPELLED);
                }
            }

            // Remove Agathion
            if (Agathions.of(player) > 0) {
                Agathions.dismiss(player);
                player.broadcastUserInfo();
            }

            player.checkItemRestriction();

            // Remove shot automation
            AutoShots.giveUp(player, _ -> true);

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

            SkillList.showSoon(player);
            player.tell(CooldownsShown.of(player));
        } catch (Exception e) {
            log.warn(e.getMessage(), e);
        }
    }

    protected static void cleanEffects(Player player) {
        try {
            // prevent players kill each other
            OlympiadMatches.cease(player);
            player.setTarget(null);
            player.abortAttack();
            player.abortCast();
            player.getAI().setIntentionIdle();

            if (player.isDead()) {
                player.vitals().setDead(false);
                Postures.standUp(player);
            }

            player.stopAllEffectsExceptThoseThatLastThroughDeath();
            Souls.clear(player);
            Charges.clear(player);
            Agathions.dismiss(player);

            final Summon summon = player.getSummon();
            if ((summon != null) && !summon.isDead()) {
                summon.setTarget(null);
                summon.abortAttack();
                summon.abortCast();
                summon.getAI().setIntentionIdle();
                summon.stopAllEffectsExceptThoseThatLastThroughDeath();
            }

            Health.fill(player);
        } catch (Exception e) {
            log.warn(e.getMessage(), e);
        }
    }

    /** Frees the participant of this match, unless it has left the game or is in another match by now. */
    protected final void statusBack(Participant participant) {
        final Player player = participant.getPlayer();
        if ((player == null) || participant.isDisconnected() || (OlympiadMatches.idOf(player) != stadiumId)) {
            return;
        }
        if (participant.isDefaulted()) {
            // It has never been in the arena: nothing was taken from it, and it is not healed.
            OlympiadMatches.leave(player);
        } else {
            playerStatusBack(player);
        }
    }

    private void playerStatusBack(Player player) {
        try {
            if (Shapes.isTransformed(player)) {
                Transformations.end(player);
            }

            if (OlympiadMatches.isInArena(player)) {
                player.tell(new OlympiadModeChanged(Mode.OUTSIDE));
            }

            OlympiadMatches.leave(player);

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

                SkillList.showSoon(player);
            }

            // heal again after adding clan skills
            Health.fill(player);
        } catch (Exception e) {
            log.warn("portPlayersToArena()", e);
        }
    }

    protected void portPlayerBack(Player player) {
        if (player == null) {
            return;
        }

        final Location loc = OlympiadMatches.takePlaceBefore(player);
        if (loc == null) {
            return;
        }

        PendingRevivals.end(player);
        player.setInstanceId(0);
        player.teleToLocation(loc);
    }

    public static void rewardParticipant(Player player, List<ItemAmount> reward) {
        WorldPartition.assertOwner();
        if ((player == null) || !player.isOnline()) {
            return;
        }

        try {
            for (ItemAmount won : reward) {
                Items.grant(ItemProcessType.REWARD, player, won.itemId(), won.amount(), null);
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

    /** Their handles. */
    protected abstract List<Integer> participants();

    protected abstract void handleDisconnect(Player player);

    protected abstract void resetDamage();

    protected abstract void addDamage(Player player, int damage);

    protected abstract boolean checkBattleStatus();

    protected abstract boolean haveWinner();

    protected abstract void validateWinner(OlympiadStadiumZone stadium);

    protected abstract int getDivider();

    protected abstract List<ItemAmount> getReward();

    protected abstract String getWeeklyMatchType();

    protected abstract void makePlayersInvul();

    protected abstract void removePlayersInvul();
}
