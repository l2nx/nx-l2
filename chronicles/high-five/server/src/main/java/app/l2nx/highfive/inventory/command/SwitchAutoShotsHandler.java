/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.inventory.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.autoshot.AutoShots;
import app.l2nx.highfive.autoshot.view.AutoShotsSwitched;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.type.ActionType;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.trade.PrivateStores;
import org.springframework.stereotype.Component;

@Component
class SwitchAutoShotsHandler implements ContextCommandHandler<Player, SwitchAutoShots> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, SwitchAutoShots command) {
        if (PrivateStores.isOpen(player) || player.isDead()) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        final Item shots = player.getInventory().getItemByItemId(command.itemTemplateId());
        if (shots == null) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        final ActionType kind = shots.getTemplate().getDefaultAction();
        if (OlympiadMatches.isInArena(player)
                && GameSettings.OLYMPIAD.get().match().blessedSpiritshotsBarred()
                && (kind == ActionType.SPIRITSHOT)
                && shots.getEtcItem().isBlessed()) {
            player.tell(MessageKey.YOU_CANNOT_USE_THAT_ITEM_IN_A_GRAND_OLYMPIAD_MATCH);
            return;
        }
        if (!command.active()) {
            turnOff(player, shots);
            return;
        }
        if (!player.getInventory().canManipulateWithItemId(shots.getId())) {
            player.tell(ServerText.CANNOT_USE_ITEM);
            return;
        }
        switch (kind) {
            case SOULSHOT ->
                activate(
                        player,
                        shots,
                        MessageKey
                                .THE_SOULSHOT_YOU_ARE_ATTEMPTING_TO_USE_DOES_NOT_MATCH_THE_GRADE_OF_YOUR_EQUIPPED_WEAPON);
            case SPIRITSHOT -> activate(player, shots, MessageKey.YOUR_SPIRITSHOT_DOES_NOT_MATCH_THE_WEAPON_S_GRADE);
            case SUMMON_SOULSHOT, SUMMON_SPIRITSHOT -> activateForSummon(player, shots, kind);
            // A fishing shot is charged by hand; anything else is no shot.
            default -> player.tell(ActionCancelled.INSTANCE);
        }
    }

    /** Shots of another grade are turned on too: they start to work with a weapon of theirs. */
    private static void activate(Player player, Item shots, MessageKey otherGrade) {
        if ((player.getActiveWeaponItem() == player.getFistsWeaponItem())
                || (shots.getTemplate().getCrystalType()
                        != player.getActiveWeaponItem().getCrystalTypePlus())) {
            player.tell(otherGrade);
        }
        AutoShots.turnOn(player, shots.getId());
        tellActivated(player, shots);
        player.rechargeShots(true, true);
    }

    private static void activateForSummon(Player player, Item shots, ActionType kind) {
        if (!player.hasSummon()) {
            player.tell(
                    MessageKey.YOU_DO_NOT_HAVE_A_SERVITOR_OR_PET_AND_THEREFORE_CANNOT_USE_THE_AUTOMATIC_USE_FUNCTION);
            return;
        }
        final int perHit = (kind == ActionType.SUMMON_SOULSHOT)
                ? player.getSummon().getSoulShotsPerHit()
                : player.getSummon().getSpiritShotsPerHit();
        if (perHit > shots.getCount()) {
            player.tell(MessageKey.YOU_DON_T_HAVE_ENOUGH_SOULSHOTS_NEEDED_FOR_A_PET_SERVITOR);
            return;
        }
        AutoShots.turnOn(player, shots.getId());
        tellActivated(player, shots);
        player.rechargeShots(true, true);
        player.getSummon().rechargeShots(true, true);
    }

    private static void tellActivated(Player player, Item shots) {
        player.tell(new AutoShotsSwitched(shots.getId(), true));
        player.tell(about(MessageKey.THE_AUTOMATIC_USE_OF_S1_HAS_BEEN_ACTIVATED, shots));
    }

    private static void turnOff(Player player, Item shots) {
        // The client marks them as in use until it is told, even when they were not.
        if (!AutoShots.turnOff(player, shots.getId())) {
            player.tell(new AutoShotsSwitched(shots.getId(), false));
        }
        player.tell(about(MessageKey.THE_AUTOMATIC_USE_OF_S1_HAS_BEEN_DEACTIVATED, shots));
    }

    private static MessageShown about(MessageKey message, Item shots) {
        return MessageShown.builder(message).item(shots.getId()).build();
    }
}
