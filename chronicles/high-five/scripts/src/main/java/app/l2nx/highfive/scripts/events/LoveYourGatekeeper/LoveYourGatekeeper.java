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

import static app.l2nx.highfive.item.Items.adena;
import static app.l2nx.highfive.item.Items.item;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.event.Events;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.MessageParam.ItemTemplate;
import app.l2nx.highfive.script.AccountValues;
import app.l2nx.highfive.script.CharacterValue;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Messages;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.world.casting.Casting;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * Love Your Gatekeeper: a stick that turns a player into a gatekeeper.
 *
 * @author Gladicek
 */
@RequiredArgsConstructor
public final class LoveYourGatekeeper implements Script {
    private static final int VOLUNTEER = 32477;

    private static final int STICK = 12814;
    private static final int PRICE = 10000;
    private static final Duration UNTIL_THE_NEXT_STICK = Duration.ofHours(24);
    private static final CharacterValue AGAIN_AT = CharacterValue.named("LoveYourGatekeeper", "againAt");

    private static final SkillHolder GATEKEEPER_SHAPE = new SkillHolder(5655, 1);

    private final Events events;
    private final Items items;
    private final Messages messages;
    private final Casting casting;
    private final AccountValues accountValues;

    @Override
    public void register(ScriptRegistration on) {
        events.define(on)
                .npc(VOLUNTEER)
                .firstTalk("32477.htm")
                .pages("32477.htm", "32477-1.htm", "32477-2.htm", "32477-4.htm", "32477-5.htm")
                .link("transform_stick", this::askForTheLastStick)
                .link("transform", this::transform);
    }

    private void askForTheLastStick(Click click) {
        final Player player = click.player();
        if (items.count(player, Inventory.ADENA_ID) < PRICE) {
            click.open("32477-3.htm");
            return;
        }
        accountValues.findStored(
                player, AGAIN_AT, stored -> sellStick(player, accountValues.latest(player, AGAIN_AT, stored)));
    }

    /** @param againAt the latest of the account: one stick a day, whichever of its characters asks, and however often */
    private void sellStick(Player player, long againAt) {
        final long now = ClockBridge.wallMillis();
        if (againAt > now) {
            messages.showPause(player, new ItemTemplate(STICK), Duration.ofMillis(againAt - now));
        } else if (items.exchange(player, adena(PRICE), item(STICK, 1)).isDone()) {
            AGAIN_AT.set(player, now + UNTIL_THE_NEXT_STICK.toMillis());
        }
    }

    private void transform(Click click) {
        if (!Shapes.isTransformed(click.player())) {
            casting.castThemselves(click.player(), GATEKEEPER_SHAPE);
        }
    }
}
