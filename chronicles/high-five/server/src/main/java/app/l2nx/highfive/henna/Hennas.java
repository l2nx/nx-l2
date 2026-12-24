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
package app.l2nx.highfive.henna;

import app.l2nx.highfive.data.xml.HennaData;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.stat.StatChanges;
import app.l2nx.highfive.entity.item.Henna;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.henna.model.DrawnHennas;
import app.l2nx.highfive.henna.repository.HennaTable;
import app.l2nx.highfive.henna.view.HennasShown;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.stats.Modifier;
import app.l2nx.highfive.mechanics.stats.Modifier.Op;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.playerclass.PlayerClasses;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.ToIntFunction;
import java.util.stream.IntStream;
import org.springframework.stereotype.Component;

/** The hennas of the active class: three slots, each a change of base stats. */
@Component
public class Hennas implements PlayerLifecycle {
    private static final int MAX_BONUS = 5;
    private static final Map<Stat, ToIntFunction<Henna>> BONUSES = Map.of(
            Stat.STAT_STR, Henna::getStatSTR,
            Stat.STAT_CON, Henna::getStatCON,
            Stat.STAT_DEX, Henna::getStatDEX,
            Stat.STAT_INT, Henna::getStatINT,
            Stat.STAT_WIT, Henna::getStatWIT,
            Stat.STAT_MEN, Henna::getStatMEN);

    // Not volatile: the bean exists before the world loop starts, and the loop's inbox hand-off publishes it.
    private static Hennas instance;

    private final HennaTable table;

    Hennas(HennaTable table) {
        this.table = table;
        instance = this;
    }

    /** For callers that are no beans. */
    public static Hennas getInstance() {
        return instance;
    }

    /** The hennas of the active class in the order of their slots. */
    public List<Henna> drawnOn(Player player) {
        return IntStream.of(slotsOf(player))
                .mapToObj(HennaData.getInstance()::getHenna)
                .filter(Objects::nonNull)
                .toList();
    }

    int freeSlots(Player player) {
        final int level = player.getPlayerClass().level();
        final int slots = level > 1 ? DrawnHennas.SLOTS : level == 1 ? 2 : 0;
        final long taken = IntStream.of(slotsOf(player)).filter(dye -> dye != 0).count();
        return (int) Math.max(0, slots - taken);
    }

    /** What the hennas of the active class add to a base stat. */
    private int bonus(Player player, ToIntFunction<Henna> bonusOf) {
        int sum = 0;
        for (Henna henna : drawnOn(player)) {
            sum = Math.min(MAX_BONUS, sum + bonusOf.applyAsInt(henna));
        }
        return sum;
    }

    public HennasShown shown(Player player) {
        return HennasShown.builder()
                .str(bonus(player, Henna::getStatSTR))
                .con(bonus(player, Henna::getStatCON))
                .dex(bonus(player, Henna::getStatDEX))
                .intel(bonus(player, Henna::getStatINT))
                .wit(bonus(player, Henna::getStatWIT))
                .men(bonus(player, Henna::getStatMEN))
                .dyes(drawnOn(player).stream().map(Henna::getDyeId).toList())
                .build();
    }

    /** The class has a free slot. */
    public void draw(Player player, Henna henna) {
        final int[] slots = slotsOf(player);
        int free = 0;
        while (slots[free] != 0) {
            free++;
        }
        slots[free] = henna.getDyeId();
        changed(player);
    }

    /** Gives a part of the dye back; the fee is paid and the active class has this henna. */
    void erase(Player player, Henna henna) {
        free(player, henna);
        changed(player);
        giveBack(player, henna);
    }

    private static void free(Player player, Henna henna) {
        final int[] slots = slotsOf(player);
        int slot = 0;
        while (slots[slot] != henna.getDyeId()) {
            slot++;
        }
        slots[slot] = 0;
    }

    private static void giveBack(Player player, Henna henna) {
        Items.grant(ItemProcessType.RESTORE, player, henna.getDyeItemId(), henna.getCancelCount(), null);
        player.getPort().emit(MessageShown.of(MessageKey.HENNA_ERASED));
    }

    @Override
    public void loaded(Player player, SavedRows saved) {
        final DrawnHennas drawn = new DrawnHennas();
        saved.of(table).forEach(row -> drawn.of(row.id().classIndex())[row.id().slot() - 1] = row.hennaId());
        DrawnHennas.KEY.attach(player, drawn);
        renewBonuses(player);
    }

    @Override
    public void entered(Player player) {
        show(player);
    }

    @Override
    public void classChanged(Player player) {
        renewBonuses(player);
        final List<Henna> forbidden = drawnOn(player).stream()
                .filter(henna -> !henna.isAllowedClass(player.getPlayerClass()))
                .toList();
        forbidden.forEach(henna -> free(player, henna));
        changed(player);
        // Nobody asked for it, so it goes on without the adena too.
        forbidden.forEach(henna -> {
            ItemTransfers.take(ItemProcessType.FEE, player, Inventory.ADENA_ID, henna.getCancelFee(), player);
            giveBack(player, henna);
        });
    }

    @Override
    public void classRemoved(Player player, int classIndex) {
        DrawnHennas.KEY.require(player).getByClass().remove(classIndex);
    }

    private void show(Player player) {
        player.getPort().emit(shown(player));
    }

    private static int[] slotsOf(Player player) {
        return DrawnHennas.KEY.require(player).of(PlayerClasses.of(player).getIndex());
    }

    private void changed(Player player) {
        renewBonuses(player);
        show(player);
        player.updateUserInfo();
    }

    // On a failure the player is left without a bonus, not with that of another class.
    private void renewBonuses(Player player) {
        List<Modifier> bonuses = List.of();
        try {
            bonuses = bonusesOf(player);
        } finally {
            StatChanges.put(player, this, bonuses);
        }
    }

    private List<Modifier> bonusesOf(Player player) {
        final List<Modifier> bonuses = new ArrayList<>();
        BONUSES.forEach((stat, bonusOf) -> {
            final int bonus = bonus(player, bonusOf);
            if (bonus != 0) {
                bonuses.add(Modifier.always(stat, Op.BASE, bonus));
            }
        });
        return bonuses;
    }
}
