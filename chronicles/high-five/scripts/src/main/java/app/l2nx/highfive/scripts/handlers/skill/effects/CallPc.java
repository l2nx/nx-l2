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
package app.l2nx.highfive.scripts.handlers.skill.effects;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.effects.AbstractEffect;
import app.l2nx.highfive.mechanics.olympiad.OlympiadManager;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.observer.Observers;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.question.Question;
import app.l2nx.highfive.question.Questions;
import app.l2nx.highfive.sevensigns.SevenSignsDungeon;
import app.l2nx.highfive.siege.CombatFlags;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.util.StatSet;
import java.time.Duration;
import java.util.List;

/**
 * Call Pc effect implementation.
 * @author Adry_85
 */
public class CallPc extends AbstractEffect {
    private static final Duration TIME_TO_ANSWER = Duration.ofSeconds(30);

    private final int itemId;
    private final int itemCount;

    public CallPc(StatSet set, StatSet params) {
        super(set, params);

        itemId = params.getInt("itemId", 0);
        itemCount = params.getInt("itemCount", 0);
    }

    @Override
    public boolean isInstant() {
        return true;
    }

    @Override
    public void onStart(Creature effector, Creature effected, Skill skill) {
        if (effected == effector) {
            return;
        }

        final Player target = effected.asPlayer();
        final Player player = effector.asPlayer();
        if (player != null) {
            if (checkSummonTargetStatus(target, player)) {
                if (target.getInventory().getInventoryItemCount(itemId, -1) < itemCount) {
                    tellWhatIsRequired(target);
                    return;
                }

                ask(target, player);
            }
        } else if (target != null) {
            final WorldObject previousTarget = target.getTarget();
            target.teleToLocation(effector);
            target.setTarget(previousTarget);
        }
    }

    private void ask(Player target, Player summoner) {
        final Location place = summoner.getLocation();
        Questions.ask(
                target,
                Question.builder()
                        .asker(CallPc.class)
                        .text(MessageKey.C1_WISHES_TO_SUMMON_YOU_FROM_S2_DO_YOU_ACCEPT)
                        .param(new MessageParam.Text(summoner.getName()))
                        .param(new MessageParam.Place(summoner.getX(), summoner.getY(), summoner.getZ()))
                        .time(TIME_TO_ANSWER)
                        .answered(yes -> {
                            if (yes && checkSummonTargetStatus(target, summoner) && pays(target, summoner)) {
                                target.teleToLocation(place, true);
                            }
                        })
                        .build());
    }

    private boolean pays(Player target, Player summoner) {
        final List<ItemHolder> price = List.of(new ItemHolder(itemId, itemCount));
        if (Items.chargeAll(ItemProcessType.FEE, target, price, summoner)) {
            return true;
        }

        tellWhatIsRequired(target);
        return false;
    }

    private void tellWhatIsRequired(Player target) {
        final MessageShownBuilder sm = MessageShown.builder(MessageKey.S1_IS_REQUIRED_FOR_SUMMONING);
        sm.item(itemId);
        target.tell(sm.build());
    }

    public static boolean checkSummonTargetStatus(Player target, Player activeChar) {
        if (target == activeChar) {
            return false;
        }

        if (target.isAlikeDead()) {
            final MessageShownBuilder sm =
                    MessageShown.builder(MessageKey.C1_IS_DEAD_AT_THE_MOMENT_AND_CANNOT_BE_SUMMONED);
            sm.player(target.getAppearance().getVisibleName());
            activeChar.tell(sm.build());
            return false;
        }

        if (PrivateStores.isOpen(target)) {
            final MessageShownBuilder sm = MessageShown.builder(
                    MessageKey.C1_IS_CURRENTLY_TRADING_OR_OPERATING_A_PRIVATE_STORE_AND_CANNOT_BE_SUMMONED);
            sm.player(target.getAppearance().getVisibleName());
            activeChar.tell(sm.build());
            return false;
        }

        if (target.isRooted() || target.isInCombat()) {
            final MessageShownBuilder sm =
                    MessageShown.builder(MessageKey.C1_IS_ENGAGED_IN_COMBAT_AND_CANNOT_BE_SUMMONED);
            sm.player(target.getAppearance().getVisibleName());
            activeChar.tell(sm.build());
            return false;
        }

        if (OlympiadMatches.isInArena(target) || OlympiadManager.getInstance().isRegisteredInComp(target)) {
            activeChar.tell(MessageKey.YOU_CANNOT_SUMMON_PLAYERS_WHO_ARE_CURRENTLY_PARTICIPATING_IN_THE_GRAND_OLYMPIAD);
            return false;
        }

        if (target.isFestivalParticipant()
                || target.isFlyingMounted()
                || CombatFlags.isHeldBy(target)
                || EventPlayers.isOn(target)) {
            activeChar.tell(MessageKey.YOUR_TARGET_IS_IN_AN_AREA_WHICH_BLOCKS_SUMMONING);
            return false;
        }

        if (Observers.isObserver(target)) {
            final MessageShownBuilder sm = MessageShown.builder(MessageKey.C1_IS_IN_A_STATE_WHICH_PREVENTS_SUMMONING);
            sm.text(target.getName());
            activeChar.tell(sm.build());
            return false;
        }

        if (target.isInsideZone(ZoneId.NO_SUMMON_FRIEND) || target.isInsideZone(ZoneId.JAIL)) {
            final MessageShownBuilder sm = MessageShown.builder(MessageKey.C1_IS_IN_AN_AREA_WHICH_BLOCKS_SUMMONING);
            sm.text(target.getName());
            activeChar.tell(sm.build());
            return false;
        }

        if (activeChar.isInInstance()) {
            final Instance summonerInstance = InstanceManager.getInstance().getInstance(activeChar.getInstanceId());
            if (!GameSettings.REFLECTION.get().summoningIn() || !summonerInstance.isSummonAllowed()) {
                activeChar.tell(MessageKey.YOU_MAY_NOT_SUMMON_FROM_YOUR_CURRENT_LOCATION);
                return false;
            }
        }

        // TODO: on retail character can enter 7s dungeon with summon friend, but should be teleported away by mobs,
        // because currently this is not working in L2J we do not allowing summoning.
        if (SevenSignsDungeon.holds(activeChar)) {
            final int targetCabal = SevenSigns.getInstance().getPlayerCabal(target.getObjectId());
            if (SevenSigns.getInstance().isSealValidationPeriod()) {
                if (targetCabal != SevenSigns.getInstance().getCabalHighestScore()) {
                    activeChar.tell(MessageKey.YOUR_TARGET_IS_IN_AN_AREA_WHICH_BLOCKS_SUMMONING);
                    return false;
                }
            } else if (targetCabal == SevenSigns.CABAL_NULL) {
                activeChar.tell(MessageKey.YOUR_TARGET_IS_IN_AN_AREA_WHICH_BLOCKS_SUMMONING);
                return false;
            }
        }

        return true;
    }
}
