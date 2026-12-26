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
package app.l2nx.highfive.item;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.BodyPart;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.managers.TransmogManager;
import app.l2nx.highfive.managers.Transmogs;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CollectedLooks implements PlayerLifecycle {
    private final TransmogManager accountLooks;

    @Builder(toBuilder = true)
    public record Look(int id, String name, @Nullable String icon) {}

    public enum Result {
        GIVEN,
        REMOVED,
        NOTHING_WORN,
        /** The player has read why. */
        NOT_PAID,
        UNCHANGED
    }

    public record Outcome(Result result, @Nullable Look look) {
        private static Outcome of(Result result) {
            return new Outcome(result, null);
        }
    }

    public boolean collect(Player player, Item item) {
        final ItemTemplate template = item.getTemplate();
        if (!hasLook(template) || Transmogs.of(player).contains(template.getDisplayId())) {
            return false;
        }
        Transmogs.unlock(player, template.getDisplayId());
        return true;
    }

    private static boolean hasLook(ItemTemplate template) {
        final int part = template.getBodyPart().getMask();
        return !(template instanceof EtcItem)
                && !template.isForNpc()
                && (part >= BodyPart.R_HAND.getMask())
                && (part <= BodyPart.HAIRALL.getMask())
                && !GameSettings.TRANSMOG.get().neverItems().contains(template.getId());
    }

    public List<Look> of(Player player, BodyPart part) {
        if (!GameSettings.TRANSMOG.get().enabled()) {
            return List.of();
        }
        return Transmogs.of(player)
                .intStream()
                .mapToObj(ItemData.getInstance()::getTemplate)
                .filter(Objects::nonNull)
                .filter(template -> template.getBodyPart() == part)
                .map(CollectedLooks::lookOf)
                .toList();
    }

    private static Look lookOf(ItemTemplate template) {
        return Look.builder()
                .id(template.getId())
                .name(template.getName())
                .icon(template.getIcon())
                .build();
    }

    public Outcome give(Player player, BodyPart part, int lookId) {
        final Item item = player.getInventory().getPaperdollItemByBodyPart(part);
        // Several parts share a slot, as one hand and two hands. Arrows, bolts and lures are worn where a shield is.
        if ((item == null) || item.isEtcItem() || (item.getTemplate().getBodyPart() != part)) {
            return Outcome.of(Result.NOTHING_WORN);
        }
        player.getInventory().unEquipItemInBodySlot(part);
        return putOn(player, item, give(player, item, part, lookId));
    }

    private Outcome give(Player player, Item item, BodyPart part, int lookId) {
        final Look look = of(player, part).stream()
                .filter(collected -> collected.id() == lookId)
                .findFirst()
                .orElse(null);
        if (look == null) {
            return Outcome.of(Result.UNCHANGED);
        }
        if (!pays(player, GameSettings.TRANSMOG.get().givePrice())) {
            return Outcome.of(Result.NOT_PAID);
        }
        item.setTransmogId(lookId);
        return new Outcome(Result.GIVEN, look);
    }

    /** Any item in the slot, unlike give: a stored one may wear a look that give would refuse it now. */
    public Outcome remove(Player player, BodyPart part) {
        final Item item = player.getInventory().unEquipItemInBodySlot(part);
        if (item == null) {
            return Outcome.of(Result.NOTHING_WORN);
        }
        return putOn(player, item, remove(player, item));
    }

    private static Outcome remove(Player player, Item item) {
        final int lookId = item.getTransmogId();
        if (lookId == 0) {
            return Outcome.of(Result.UNCHANGED);
        }
        if (!pays(player, GameSettings.TRANSMOG.get().removePrice())) {
            return Outcome.of(Result.NOT_PAID);
        }
        item.removeTransmog();
        return new Outcome(Result.REMOVED, wornLookOf(lookId));
    }

    /** An item may wear a look the datapack no longer has. */
    private static Look wornLookOf(int lookId) {
        final ItemTemplate template = ItemData.getInstance().getTemplate(lookId);
        return template == null
                ? Look.builder().id(lookId).name(String.valueOf(lookId)).build()
                : lookOf(template);
    }

    private static boolean pays(Player player, int price) {
        return Items.charge(ItemProcessType.FEE, player, Inventory.ADENA_ID, price, player);
    }

    private static Outcome putOn(Player player, Item item, Outcome outcome) {
        player.getInventory().equipItem(item);
        if (outcome.result() != Result.NOT_PAID) {
            player.broadcastInfo();
        }
        return outcome;
    }

    @Override
    public void leaving(Player player) {
        final TransmogSettings settings = GameSettings.TRANSMOG.get();
        if (settings.enabled() && settings.sharedInAccount()) {
            final UUID accountId = player.getAccountId();
            // On the next pass: the look of an item received in this one is collected only then.
            WorldPartition.loop().execute(() -> accountLooks.addForAccount(accountId, Transmogs.of(player)));
        }
    }
}
