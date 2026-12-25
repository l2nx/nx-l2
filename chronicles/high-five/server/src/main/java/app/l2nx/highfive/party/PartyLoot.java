/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.party;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.util.LocationUtil;
import java.util.ArrayList;
import java.util.List;

/** Who of a party gets what one of them found, and how much of it. It changes no bag. */
public final class PartyLoot {
    public record Share(Player player, long count) {}

    private PartyLoot() {}

    /**
     * To be asked once for an item: a party that takes turns goes on to the next member. A member whose purse cannot hold
     * its share of adena is told so, and the others share it.
     *
     * @return empty when it is adena and nobody near can hold it
     */
    public static List<Share> shares(
            Party party, Player finder, int itemTemplateId, long count, boolean spoil, WorldObject at) {
        if (itemTemplateId == Inventory.ADENA_ID) {
            return sharesOfAdena(party, finder, count, at);
        }
        final Player chosen = chosen(party, itemTemplateId, spoil, at);
        return List.of(new Share(chosen == null ? finder : chosen, count));
    }

    /** Of adena every member hears of its own share. */
    public static void tellTheOthers(Party party, Share share, int itemTemplateId, boolean spoil) {
        if (itemTemplateId == Inventory.ADENA_ID) {
            return;
        }
        final MessageShownBuilder message;
        if (share.count() > 1) {
            message = MessageShown.builder(
                            spoil
                                    ? MessageKey.C1_HAS_OBTAINED_S3_S2_BY_USING_SWEEPER
                                    : MessageKey.C1_HAS_OBTAINED_S3_S2)
                    .text(share.player().getName())
                    .item(itemTemplateId)
                    .number(share.count());
        } else {
            message = MessageShown.builder(
                            spoil ? MessageKey.C1_HAS_OBTAINED_S2_BY_USING_SWEEPER : MessageKey.C1_HAS_OBTAINED_S2)
                    .text(share.player().getName())
                    .item(itemTemplateId);
        }
        party.broadcastToPartyMembers(share.player(), message.build());
    }

    private static List<Share> sharesOfAdena(Party party, Player finder, long count, WorldObject at) {
        final List<Player> taking = new ArrayList<>(party.getMemberCount());
        party.collectMembers(taking);
        taking.removeIf(member -> !isNear(member, at));
        if (taking.isEmpty()) {
            return List.of(new Share(finder, count));
        }

        while (!taking.isEmpty()) {
            final List<Share> shares = split(count, taking);
            final List<Player> full = shares.stream()
                    .filter(share -> !share.player().getInventory().hasRoomForAdena(share.count()))
                    .map(Share::player)
                    .toList();
            if (full.isEmpty()) {
                return shares;
            }
            full.forEach(member -> member.tell(MessageKey.YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT));
            taking.removeAll(full);
        }
        return List.of();
    }

    private static List<Share> split(long count, List<Player> near) {
        final long base = count / near.size();
        final long remainder = count % near.size();
        // The remainder goes one adena each to the members from a random one on, wrapping around the list.
        final int first = remainder > 0 ? ClockBridge.random().nextInt(near.size()) : 0;
        final List<Share> shares = new ArrayList<>(near.size());
        for (int i = 0; i < near.size(); i++) {
            final long part = base + (Math.floorMod(i - first, near.size()) < remainder ? 1 : 0);
            if (part > 0) {
                shares.add(new Share(near.get(i), part));
            }
        }
        return shares;
    }

    /** @return {@code null} when it stays with who found it */
    private static Player chosen(Party party, int itemTemplateId, boolean spoil, WorldObject at) {
        return switch (party.getDistributionType()) {
            case FINDERS_KEEPERS -> null;
            case RANDOM -> spoil ? null : random(party, itemTemplateId, at);
            case RANDOM_INCLUDING_SPOIL -> random(party, itemTemplateId, at);
            case BY_TURN -> spoil ? null : next(party, itemTemplateId, at);
            case BY_TURN_INCLUDING_SPOIL -> next(party, itemTemplateId, at);
        };
    }

    private static Player random(Party party, int itemTemplateId, WorldObject at) {
        final List<Player> able = new ArrayList<>(party.getMemberCount());
        party.collectMembers(able);
        able.removeIf(member -> !mayTake(member, itemTemplateId, at));
        return able.isEmpty() ? null : able.get(ClockBridge.random().nextInt(able.size()));
    }

    private static Player next(Party party, int itemTemplateId, WorldObject at) {
        for (int i = 0; i < party.getMemberCount(); i++) {
            final Player member = party.passLootTurn();
            if (mayTake(member, itemTemplateId, at)) {
                return member;
            }
        }
        return null;
    }

    private static boolean mayTake(Player member, int itemTemplateId, WorldObject at) {
        return member.getInventory().validateCapacityByItemId(itemTemplateId) && isNear(member, at);
    }

    private static boolean isNear(Player member, WorldObject at) {
        return LocationUtil.checkIfInRange(GameSettings.PARTY.get().range(), at, member, true);
    }
}
