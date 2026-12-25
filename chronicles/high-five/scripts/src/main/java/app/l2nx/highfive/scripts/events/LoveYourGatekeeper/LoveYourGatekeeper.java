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
package app.l2nx.highfive.scripts.events.LoveYourGatekeeper;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.mechanics.script.LongTimeEvent;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.script.AccountValues;
import app.l2nx.highfive.script.CharacterValue;
import app.l2nx.highfive.shape.Shapes;

/**
 * Love Your Gatekeeper event.
 * @author Gladicek
 */
public class LoveYourGatekeeper extends LongTimeEvent {
    // NPC
    private static final int GATEKEEPER = 32477;

    // Item
    private static final int GATEKEEPER_TRANSFORMATION_STICK = 12814;

    // Skills
    private static final SkillHolder TELEPORTER_TRANSFORM = new SkillHolder(5655, 1);

    // Misc
    private static final int HOURS = 24;
    private static final int PRICE = 10000;
    private static final CharacterValue AGAIN_AT = CharacterValue.named("LoveYourGatekeeper", "againAt");

    private LoveYourGatekeeper() {
        addStartNpc(GATEKEEPER);
        addFirstTalkId(GATEKEEPER);
        addTalkId(GATEKEEPER);
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        switch (event) {
            case "transform_stick": {
                if (player.getAdena() >= PRICE) {
                    final AccountValues values = AccountValues.current();
                    values.findStored(
                            player, AGAIN_AT, stored -> sellStick(player, values.latest(player, AGAIN_AT, stored)));
                } else {
                    return "32477-3.htm";
                }

                return null;
            }
            case "transform": {
                if (!Shapes.isTransformed(player)) {
                    player.doCast(TELEPORTER_TRANSFORM.getSkill());
                }

                return null;
            }
        }

        return event;
    }

    /** @param againAt the latest of the account: one stick a day, whichever of its characters asks, and however often */
    void sellStick(Player player, long againAt) {
        final long now = ClockBridge.wallMillis();
        if (againAt > now) {
            final long remainingTime = (againAt - now) / 1000;
            final int hours = (int) (remainingTime / 3600);
            final int minutes = (int) ((remainingTime % 3600) / 60);
            final MessageShownBuilder sm =
                    MessageShown.builder(MessageKey.S1_WILL_BE_AVAILABLE_FOR_RE_USE_AFTER_S2_HOUR_S_S3_MINUTE_S);
            sm.item(GATEKEEPER_TRANSFORMATION_STICK);
            sm.number(hours);
            sm.number(minutes);
            player.tell(sm.build());
        } else if (player.getAdena() >= PRICE) {
            AGAIN_AT.set(player, now + (HOURS * 3600000));
            takeItems(player, Inventory.ADENA_ID, PRICE);
            giveItems(player, GATEKEEPER_TRANSFORMATION_STICK, 1);
        }
    }

    @Override
    public String onFirstTalk(Npc npc, Player player) {
        return "32477.htm";
    }

    public static void main(String[] args) {
        new LoveYourGatekeeper();
    }
}
