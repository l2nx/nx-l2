/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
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
package app.l2nx.highfive.scripts.handlers.chat.commands.voiced;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.couple.CoupleManager;
import app.l2nx.highfive.couple.Couples;
import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.friend.FriendLists;
import app.l2nx.highfive.handler.IVoicedCommandHandler;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mail.AdenaByMail;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.mechanics.skill.AbnormalVisualEffect;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.VisualEffects;
import app.l2nx.highfive.message.Gauge;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.GaugeShown;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.observer.Observers;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.question.Question;
import app.l2nx.highfive.question.Questions;
import app.l2nx.highfive.raidboss.GrandBossManager;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.sevensigns.SevenSignsDungeon;
import app.l2nx.highfive.siege.CombatFlags;
import app.l2nx.highfive.siege.SiegeManager;
import app.l2nx.highfive.skill.Casts;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import app.l2nx.highfive.util.PacketLimit;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;

/**
 * @author evill33t
 */
@Slf4j
public class Wedding implements IVoicedCommandHandler {
    private static final String[] commandList = {"divorce", "engage", "gotolove"};

    @Override
    public boolean onCommand(String command, Player activeChar, String params) {
        if (activeChar == null) {
            return false;
        }

        if (command.startsWith("engage")) {
            return engage(activeChar);
        } else if (command.startsWith("divorce")) {
            return divorce(activeChar);
        } else if (command.startsWith("gotolove")) {
            return goToLove(activeChar);
        }

        return false;
    }

    // One move: the share of adena the divorcing side pays commits with the partner who gets it.
    public boolean divorce(Player activeChar) {
        return WorldPartition.writeBehind().move(() -> breakUp(activeChar));
    }

    private boolean breakUp(Player activeChar) {
        if (!Couples.isInCouple(activeChar)) {
            return false;
        }

        final int partnerId = Couples.partnerOf(activeChar);
        final long coupleId = Couples.coupleOf(activeChar);
        long adenaAmount = 0;
        if (Couples.isMarried(activeChar)) {
            activeChar.tell(ScriptText.DIVORCED);
            adenaAmount =
                    (activeChar.getAdena() / 100) * GameSettings.COUPLE.get().divorcePercent();
            ItemTransfers.take(ItemProcessType.FEE, activeChar, Inventory.ADENA_ID, adenaAmount, null);
        } else {
            activeChar.tell(ScriptText.ENGAGEMENT_BROKEN);
        }

        final Player partner = World.getPlayer(partnerId);
        if (partner != null) {
            if (Couples.isMarried(partner)) {
                partner.tell(ScriptText.SPOUSE_DIVORCED_YOU);
            } else {
                partner.tell(ScriptText.FIANCE_BROKE_ENGAGEMENT);
            }
        }
        if ((partner != null) && partner.getInventory().hasRoomForAdena(adenaAmount)) {
            ItemTransfers.give(ItemProcessType.REFUND, partner, Inventory.ADENA_ID, adenaAmount, null);
        } else if (adenaAmount > 0) {
            AdenaByMail.sendOnceSaved(
                    activeChar.getCharacterId(),
                    partnerId,
                    adenaAmount,
                    "Divorce",
                    activeChar.getName() + " has divorced you. This is your share.");
        }

        CoupleManager.getInstance().deleteCouple(coupleId);
        return true;
    }

    public boolean engage(Player activeChar) {
        if (activeChar.getTarget() == null) {
            activeChar.tell(ScriptText.ENGAGE_NO_TARGET);
            return false;
        } else if (!activeChar.getTarget().isPlayer()) {
            activeChar.tell(ScriptText.ENGAGE_ONLY_PLAYERS);
            return false;
        } else if (Couples.isInCouple(activeChar)) {
            activeChar.tell(ScriptText.ALREADY_ENGAGED);
            if (GameSettings.COUPLE.get().punishesInfidelity()) {
                VisualEffects.start(activeChar, true, AbnormalVisualEffect.BIG_HEAD);

                int skillId;
                int skillLevel = 1;
                if (activeChar.getLevel() > 40) {
                    skillLevel = 2;
                }

                if (activeChar.isMageClass()) {
                    skillId = 4362;
                } else {
                    skillId = 4361;
                }

                final Skill skill = SkillData.getInstance().getSkill(skillId, skillLevel);
                if (!activeChar.isAffectedBySkill(skillId)) {
                    skill.applyEffects(activeChar, activeChar);
                }
            }

            return false;
        }

        final Player ptarget = activeChar.getTarget().asPlayer();

        if (ptarget.getObjectId() == activeChar.getObjectId()) {
            activeChar.tell(ScriptText.CANNOT_ENGAGE_YOURSELF);
            return false;
        }

        if (Couples.isMarried(ptarget)) {
            activeChar.tell(ScriptText.PARTNER_ALREADY_MARRIED);
            return false;
        }

        if (Couples.hasProposal(ptarget)) {
            activeChar.tell(ScriptText.PARTNER_ALREADY_ASKED);
            return false;
        }

        if (Couples.isInCouple(ptarget)) {
            activeChar.tell(ScriptText.PARTNER_ALREADY_ENGAGED);
            return false;
        }

        if ((ptarget.getAppearance().isFemale() == activeChar.getAppearance().isFemale())
                && !GameSettings.COUPLE.get().sameSex()) {
            activeChar.tell(ScriptText.SAME_SEX_MARRIAGE_NOT_ALLOWED);
            return false;
        }

        if (!FriendLists.isFriend(ptarget, activeChar.getObjectId())) {
            activeChar.tell(ScriptText.PARTNER_NOT_A_FRIEND);
            return false;
        }

        if (!activeChar.getClient().getFloodProtectors().admits(PacketLimit.QUESTION)) {
            activeChar.tell(ServerText.ASKING_TOO_FAST);
            return false;
        }

        Couples.propose(activeChar, ptarget);
        Questions.ask(
                ptarget,
                Question.inWords(activeChar.getName()
                                + " is asking to engage you. Do you want to start a new relationship?")
                        .asker(Wedding.class)
                        .time(Duration.ofMillis(Couples.PROPOSAL_MILLIS))
                        .answered(yes -> Couples.answerProposal(ptarget, yes))
                        .build());
        return true;
    }

    public boolean goToLove(Player activeChar) {
        final int teleportTimer =
                Math.toIntExact(GameSettings.COUPLE.get().teleport().castTime().toMillis());

        if (!GameSettings.COUPLE.get().teleport().enabled()) {
            activeChar.tell(ScriptText.GO_TO_LOVE_DISABLED);
            return false;
        }

        if (!Couples.isMarried(activeChar)) {
            activeChar.tell(ScriptText.NOT_MARRIED);
            return false;
        }

        if (GrandBossManager.getInstance().getZone(activeChar) != null) {
            activeChar.tell(ScriptText.LOVE_IN_BOSS_ZONE);
            return false;
        }

        if (CombatFlags.isHeldBy(activeChar)) {
            activeChar.tell(ScriptText.LOVE_WITH_COMBAT_FLAG);
            return false;
        }

        if (CursedHolders.isHolder(activeChar)) {
            activeChar.tell(ScriptText.LOVE_WITH_CURSED_WEAPON);
            return false;
        }

        if (GrandBossManager.getInstance().getZone(activeChar) != null) {
            activeChar.tell(ScriptText.LOVE_IN_BOSS_ZONE);
            return false;
        }

        if (activeChar.isJailed()) {
            activeChar.tell(ScriptText.LOVE_IN_JAIL);
            return false;
        }

        if (OlympiadMatches.isInArena(activeChar)) {
            activeChar.tell(ScriptText.LOVE_IN_OLYMPIAD);
            return false;
        }

        if (EventPlayers.isRegistered(activeChar)) {
            activeChar.tell(ScriptText.LOVE_IN_EVENT);
            return false;
        }

        if (Duels.isInDuel(activeChar)) {
            activeChar.tell(ScriptText.LOVE_IN_DUEL);
            return false;
        }

        if (Observers.isObserver(activeChar)) {
            activeChar.tell(ScriptText.LOVE_OBSERVING);
            return false;
        }

        if ((SiegeManager.getInstance().getSiege(activeChar) != null)
                && SiegeManager.getInstance().getSiege(activeChar).isInProgress()) {
            activeChar.tell(ScriptText.LOVE_IN_SIEGE);
            return false;
        }

        if (activeChar.isFestivalParticipant()) {
            activeChar.tell(ScriptText.LOVE_IN_FESTIVAL);
            return false;
        }

        if (activeChar.isInParty() && activeChar.getParty().isInDimensionalRift()) {
            activeChar.tell(ScriptText.LOVE_IN_RIFT);
            return false;
        }

        if (activeChar.isInsideZone(ZoneId.NO_SUMMON_FRIEND)) {
            activeChar.tell(ScriptText.LOVE_IN_NO_SUMMON_ZONE);
            return false;
        }

        final Player partner = World.getPlayer(Couples.partnerOf(activeChar));

        if ((partner == null) || !partner.isOnline()) {
            activeChar.tell(ScriptText.PARTNER_OFFLINE);
            return false;
        }

        if (activeChar.getInstanceId() != partner.getInstanceId()) {
            activeChar.tell(ScriptText.PARTNER_IN_OTHER_WORLD);
            return false;
        }

        if (partner.isJailed()) {
            activeChar.tell(ScriptText.PARTNER_IN_JAIL);
            return false;
        }

        if (CursedHolders.isHolder(partner)) {
            activeChar.tell(ScriptText.PARTNER_WITH_CURSED_WEAPON);
            return false;
        }

        if (GrandBossManager.getInstance().getZone(partner) != null) {
            activeChar.tell(ScriptText.PARTNER_IN_BOSS_ZONE);
            return false;
        }

        if (OlympiadMatches.isInArena(partner)) {
            activeChar.tell(ScriptText.PARTNER_IN_OLYMPIAD);
            return false;
        }

        if (EventPlayers.isRegistered(partner)) {
            activeChar.tell(ScriptText.PARTNER_IN_EVENT);
            return false;
        }

        if (Duels.isInDuel(partner)) {
            activeChar.tell(ScriptText.PARTNER_IN_DUEL);
            return false;
        }

        if (partner.isFestivalParticipant()) {
            activeChar.tell(ScriptText.PARTNER_IN_FESTIVAL);
            return false;
        }

        if (partner.isInParty() && partner.getParty().isInDimensionalRift()) {
            activeChar.tell(ScriptText.PARTNER_IN_RIFT);
            return false;
        }

        if (Observers.isObserver(partner)) {
            activeChar.tell(ScriptText.PARTNER_OBSERVING);
            return false;
        }

        if ((SiegeManager.getInstance().getSiege(partner) != null)
                && SiegeManager.getInstance().getSiege(partner).isInProgress()) {
            activeChar.tell(ScriptText.PARTNER_IN_SIEGE);
            return false;
        }

        if (SevenSignsDungeon.holds(partner) && !SevenSignsDungeon.holds(activeChar)) {
            final int playerCabal = SevenSigns.getInstance().getPlayerCabal(activeChar.getObjectId());
            final boolean isSealValidationPeriod = SevenSigns.getInstance().isSealValidationPeriod();
            final int compWinner = SevenSigns.getInstance().getCabalHighestScore();

            if (isSealValidationPeriod) {
                if (playerCabal != compWinner) {
                    activeChar.tell(ScriptText.PARTNER_IN_OTHER_CABAL_DUNGEON);
                    return false;
                }
            } else {
                if (playerCabal == SevenSigns.CABAL_NULL) {
                    activeChar.tell(ScriptText.PARTNER_IN_DUNGEON_UNREGISTERED);
                    return false;
                }
            }
        }

        if (partner.isInsideZone(ZoneId.NO_SUMMON_FRIEND)) {
            activeChar.tell(ScriptText.PARTNER_IN_NO_SUMMON_ZONE);
            return false;
        }

        if (!Items.charge(
                ItemProcessType.FEE,
                activeChar,
                Inventory.ADENA_ID,
                GameSettings.COUPLE.get().teleport().price(),
                null)) {
            return false;
        }

        activeChar.tell(ServerTextShown.builder(ScriptText.LOVE_TELEPORT_IN)
                .number(TimeUnit.MILLISECONDS.toSeconds(teleportTimer))
                .build());

        activeChar.getAI().setIntentionIdle();

        activeChar.setTarget(activeChar);

        Replication.emit(activeChar, SkillAnimationPlayed.of(activeChar, 1050, 1, teleportTimer));
        activeChar.tell(GaugeShown.full(activeChar, Gauge.CAST, teleportTimer));

        final EscapeFinalizer ef =
                new EscapeFinalizer(activeChar, partner.getLocation(), SevenSignsDungeon.holds(partner));

        Casts.hold(activeChar, teleportTimer, ef);

        return true;
    }

    @Slf4j
    private static class EscapeFinalizer implements Runnable {
        private final Player player;
        private final Location partnerLoc;
        private final boolean to7sDungeon;

        EscapeFinalizer(Player activeChar, Location loc, boolean to7sDungeon) {
            player = activeChar;
            partnerLoc = loc;
            this.to7sDungeon = to7sDungeon;
        }

        @Override
        public void run() {
            if (player.isDead()) {
                return;
            }

            if ((SiegeManager.getInstance().getSiege(partnerLoc) != null)
                    && SiegeManager.getInstance().getSiege(partnerLoc).isInProgress()) {
                player.tell(ScriptText.PARTNER_IN_SIEGE);
                return;
            }

            SevenSignsDungeon.setInside(player, to7sDungeon);

            try {
                player.teleToLocation(partnerLoc);
            } catch (Exception e) {
                log.error("", e);
            }
        }
    }

    @Override
    public String[] getCommandList() {
        return commandList;
    }
}
