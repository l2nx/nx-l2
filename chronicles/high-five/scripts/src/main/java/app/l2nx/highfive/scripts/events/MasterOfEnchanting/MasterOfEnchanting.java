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
package app.l2nx.highfive.scripts.events.MasterOfEnchanting;

import static app.l2nx.highfive.item.Items.adena;
import static app.l2nx.highfive.item.Items.item;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.event.EventRegistration;
import app.l2nx.highfive.event.Events;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.Items.Exchanged;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam.Numeric;
import app.l2nx.highfive.script.CharacterValue;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Messages;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * @author Gnacik
 */
@RequiredArgsConstructor
public final class MasterOfEnchanting implements Script {
    private static final int MASTER_YOGI = 32599;

    private static final int STAFF = 13539;
    private static final int SCROLL = 13540;

    private static final int STAFF_PRICE = 1_000_000;
    private static final int SCROLL_PRICE = 500_000;
    private static final int SCROLL_24_PRICE = 5_000_000;
    private static final Duration SCROLL_24_PAUSE = Duration.ofHours(6);
    private static final CharacterValue SCROLL_24_AGAIN_AT =
            CharacterValue.named("MasterOfEnchanting", "scroll24AgainAt");

    private static final int FIREWORK = 6406;
    private static final int LARGE_FIREWORK = 6407;
    private static final int[] SHADOW_HATS = {13074, 13075, 13076};
    private static final int[] EVENT_HATS = {13518, 13519, 13522};
    private static final int[] SOUL_CRYSTALS_14 = {9570, 9571, 9572};
    private static final int ENCHANT_WEAPON_D = 955;
    private static final int ENCHANT_ARMOR_D = 956;
    private static final int ENCHANT_WEAPON_C = 951;
    private static final int ENCHANT_ARMOR_C = 952;
    private static final int ENCHANT_ARMOR_B = 948;
    private static final int ENCHANT_WEAPON_A = 729;
    private static final int ENCHANT_WEAPON_S = 959;
    private static final int S_ACCESSORY_CHEST = 13992;
    private static final int S_ARMOR_CHEST = 13991;
    private static final int S_WEAPON_CHEST = 13990;
    private static final int S80_ARMOR_CHEST = 13989;
    private static final int S80_WEAPON_CHEST = 13988;
    private static final int TOP_LIFE_STONE_76 = 8762;
    private static final int HIGH_LIFE_STONE_76 = 8752;

    private static final int LOWEST_REWARDED = 4;
    private static final int HIGHEST_REWARDED = 23;
    /** By the enchantment of the staff. */
    private static final Map<Integer, Reward> REWARDS = Map.ofEntries(
            Map.entry(4, Reward.of(item(FIREWORK, 1))),
            Map.entry(5, Reward.of(item(FIREWORK, 2), item(LARGE_FIREWORK, 1))),
            Map.entry(6, Reward.of(item(FIREWORK, 3), item(LARGE_FIREWORK, 2))),
            Map.entry(7, Reward.oneOf(SHADOW_HATS)),
            Map.entry(8, Reward.of(item(ENCHANT_WEAPON_D, 1))),
            Map.entry(9, Reward.of(item(ENCHANT_WEAPON_D, 1), item(ENCHANT_ARMOR_D, 1))),
            Map.entry(10, Reward.of(item(ENCHANT_WEAPON_C, 1))),
            Map.entry(11, Reward.of(item(ENCHANT_WEAPON_C, 1), item(ENCHANT_ARMOR_C, 1))),
            Map.entry(12, Reward.of(item(ENCHANT_ARMOR_B, 1))),
            Map.entry(13, Reward.of(item(ENCHANT_WEAPON_A, 1))),
            Map.entry(14, Reward.oneOf(EVENT_HATS)),
            Map.entry(15, Reward.of(item(S_ACCESSORY_CHEST, 1))),
            Map.entry(16, Reward.of(item(TOP_LIFE_STONE_76, 1))),
            Map.entry(17, Reward.of(item(ENCHANT_WEAPON_S, 1))),
            Map.entry(18, Reward.of(item(S_ARMOR_CHEST, 1))),
            Map.entry(19, Reward.of(item(S_WEAPON_CHEST, 1))),
            Map.entry(20, Reward.oneOf(SOUL_CRYSTALS_14)),
            Map.entry(21, Reward.oneOf(SOUL_CRYSTALS_14, item(TOP_LIFE_STONE_76, 1), item(HIGH_LIFE_STONE_76, 1))),
            Map.entry(22, Reward.of(item(S80_ARMOR_CHEST, 1))),
            Map.entry(HIGHEST_REWARDED, Reward.of(item(S80_WEAPON_CHEST, 1))));

    private final Events events;
    private final Items items;
    private final WorldMail mail;
    private final Messages messages;

    private EventRegistration event;

    /** @param drawn one of these comes on top; empty when there is no choice */
    private record Reward(List<ItemHolder> sure, int[] drawn) {
        static Reward of(ItemHolder... sure) {
            return new Reward(List.of(sure), new int[0]);
        }

        static Reward oneOf(int[] drawn, ItemHolder... sure) {
            return new Reward(List.of(sure), drawn);
        }
    }

    @Override
    public void register(ScriptRegistration on) {
        event = events.define(on);
        event.npc(MASTER_YOGI)
                .firstTalk("32599.htm")
                .pages("32599.htm", "32599-1.htm", "32599-2.htm", "32599-participate.htm")
                .link("buy_staff", this::sellStaff)
                .link("buy_scroll_1", click -> sellScrolls(click, 1, "32599-s1-no.htm"))
                .link("buy_scroll_10", click -> sellScrolls(click, 10, "32599-s10-no.htm"))
                .link("buy_scroll_24", this::sellTheDailyScrolls)
                .link("receive_reward", this::reward);
    }

    private void sellStaff(Click click) {
        final Player player = click.player();
        if (items.owns(player, STAFF)) {
            click.open("32599-staffcant.htm");
            return;
        }

        // The mailboxes answer on a later pass; a second click may have bought the staff meanwhile.
        mail.hasAttached(player, new int[] {STAFF}, inMail -> {
            if (inMail || items.owns(player, STAFF)) {
                click.open("32599-staffcant.htm");
                return;
            }
            openAfter(
                    items.exchange(player, adena(STAFF_PRICE), item(STAFF, 1)),
                    click,
                    "32599-staffbuyed.htm",
                    "32599-staffcant.htm");
        });
    }

    private void sellScrolls(Click click, int count, String tooPoor) {
        openAfter(
                items.exchange(click.player(), adena((long) count * SCROLL_PRICE), item(SCROLL, count)),
                click,
                "32599-scroll-ok.htm",
                tooPoor);
    }

    private static void openAfter(Exchanged outcome, Click click, String sold, String tooPoor) {
        if (outcome != Exchanged.REFUSED) {
            click.open(outcome.isDone() ? sold : tooPoor);
        }
    }

    /** 24 scrolls for the price of ten, once in six hours. */
    private void sellTheDailyScrolls(Click click) {
        final Player player = click.player();
        if (player.getCreateDate().toInstant().isAfter(event.begin())) {
            click.open("32599-birth.htm");
            return;
        }

        final long now = ClockBridge.wallMillis();
        final Duration pause = Duration.ofMillis(SCROLL_24_AGAIN_AT.of(player) - now);
        // The client has no message for seconds, so the last minute is given.
        if (pause.toMinutes() > 0) {
            tellThePause(player, pause);
            click.open("32599-scroll24.htm");
        } else {
            final Exchanged outcome = items.exchange(player, adena(SCROLL_24_PRICE), item(SCROLL, 24));
            if (outcome.isDone()) {
                SCROLL_24_AGAIN_AT.set(player, now + SCROLL_24_PAUSE.toMillis());
            }
            openAfter(outcome, click, "32599-scroll24.htm", "32599-s24-no.htm");
        }
    }

    private void tellThePause(Player player, Duration pause) {
        final Numeric minutes = new Numeric(pause.toMinutesPart());
        if (pause.toHours() > 0) {
            messages.show(
                    player, MessageKey.PURCHASE_AGAIN_IN_HOURS_AND_MINUTES, new Numeric(pause.toHours()), minutes);
        } else {
            messages.show(player, MessageKey.PURCHASE_AGAIN_IN_MINUTES, minutes);
        }
    }

    private void reward(Click click) {
        final Player player = click.player();
        final Item staff = player.getActiveWeaponInstance();
        if ((staff == null) || (staff.getId() != STAFF) || (staff.getEnchantLevel() < LOWEST_REWARDED)) {
            click.open("32599-rewardnostaff.htm");
            return;
        }

        final Reward reward = REWARDS.get(Math.min(staff.getEnchantLevel(), HIGHEST_REWARDED));
        items.take(player, staff);
        reward.sure().forEach(given -> items.give(player, given.getId(), given.getCount()));
        if (reward.drawn().length > 0) {
            items.give(player, reward.drawn()[ClockBridge.random().nextInt(reward.drawn().length)], 1);
        }
        click.open("32599-rewardok.htm");
    }
}
