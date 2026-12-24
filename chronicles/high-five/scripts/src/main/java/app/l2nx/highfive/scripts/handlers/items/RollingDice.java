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
package app.l2nx.highfive.scripts.handlers.items;

import app.l2nx.highfive.character.view.DiceRolled;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.handler.IItemHandler;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.util.LocationUtil;
import app.l2nx.highfive.util.PacketLimit;

public class RollingDice implements IItemHandler {
    @Override
    public boolean onItemUse(Playable playable, Item item, boolean forceUse) {
        if (!playable.isPlayer()) {
            playable.tell(MessageKey.YOUR_PET_CANNOT_CARRY_THIS_ITEM);
            return false;
        }

        final Player player = playable.asPlayer();
        final int itemId = item.getId();
        if (OlympiadMatches.isInArena(player)) {
            player.tell(MessageKey.YOU_CANNOT_USE_THAT_ITEM_IN_A_GRAND_OLYMPIAD_MATCH);
            return false;
        }

        final int number = rollDice(player);
        if (number == 0) {
            player.tell(MessageKey.YOU_MAY_NOT_THROW_THE_DICE_AT_THIS_TIME_TRY_AGAIN_LATER);
            return false;
        }

        // Mobius: Retail dice position land calculation.
        final double angle = LocationUtil.convertHeadingToDegree(player.getHeading());
        final double radian = Math.toRadians(angle);
        final double course = Math.toRadians(180);
        final int x1 = (int) (Math.cos(Math.PI + radian + course) * 40);
        final int y1 = (int) (Math.sin(Math.PI + radian + course) * 40);
        final int x = player.getX() + x1;
        final int y = player.getY() + y1;
        final int z = player.getZ();
        final Location destination = Geo.reachable(player, x, y, z);
        final DiceRolled dice = DiceRolled.builder()
                .handle(player.getObjectId())
                .itemTemplateId(itemId)
                .number(number)
                .x(destination.getX())
                .y(destination.getY())
                .z(destination.getZ())
                .build();
        player.tell(dice);
        // Everybody around, also when the player is hidden from them.
        Replication.tell(World.getVisibleObjects(player, Player.class), dice);

        final MessageShownBuilder sm = MessageShown.builder(MessageKey.C1_HAS_ROLLED_A_S2);
        sm.text(player.getName());
        sm.number(number);

        player.tell(sm.build());
        if (player.isInsideZone(ZoneId.PEACE)) {
            Replication.tell(World.getVisibleObjects(player, Player.class), sm.build());
        } else if (player.isInParty()) // TODO: Verify this!
        {
            player.getParty().broadcastToPartyMembers(player, sm.build());
        }

        return true;
    }

    private int rollDice(Player player) {
        // Check if the dice is ready.
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.ROLL_DICE)) {
            return 0;
        }

        return ClockBridge.random().nextInt(1, 7);
    }
}
