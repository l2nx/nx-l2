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
package app.l2nx.highfive.scripts.quests.mucrokian;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The hunt and the trade; the start and the talks are each quest's own. */
@Component
@RequiredArgsConstructor
public class MucrokianCourse {
    private static final int HUNT = 1;
    private static final int NO_LIMIT = 0;

    // Rewards
    private static final int REC_DYNASTY_EARRINGS_70 = 9985;
    private static final int REC_DYNASTY_NECKLACE_70 = 9986;
    private static final int REC_DYNASTY_RING_70 = 9987;
    private static final int REC_DYNASTY_SIGIL_60 = 10115;

    private static final int[] MOIRAI_RECIPES = {15777, 15780, 15783, 15786, 15789, 15790, 15814, 15813, 15812};
    private static final int[] MOIRAI_PIECES = {15647, 15650, 15653, 15656, 15659, 15692, 15772, 15773, 15774};
    private static final int MOST_PIECES = 4;

    private final Quests quests;
    private final Items items;

    public void register(QuestRegistration quest, MucrokianHunt hunt) {
        quest.link(hunt.npc(), "claimreward").atAnyStep().run(click -> showRewards(click, hunt));
        offer(quest, hunt, MucrokianCourse::moiraiPieces, "100", "120");
        offer(quest, hunt, () -> Items.item(REC_DYNASTY_RING_70, 1), "128", "154");
        offer(quest, hunt, MucrokianCourse::moiraiRecipe, "180", "216");
        offer(quest, hunt, () -> Items.item(REC_DYNASTY_EARRINGS_70, 1), "192", "230");
        offer(quest, hunt, () -> Items.item(REC_DYNASTY_SIGIL_60, 1), "206", "246");
        offer(quest, hunt, () -> Items.item(REC_DYNASTY_NECKLACE_70, 1), "256", "308");

        hunt.monsters()
                .forEach((monster, chance) -> quest.kill(monster)
                        .atStep(HUNT)
                        .byRandomMember()
                        .run(kill -> collect(kill, hunt, chance / 1000.0)));
    }

    public boolean hasHides(Player player, MucrokianHunt hunt) {
        return items.has(player, hunt.hide()) || items.has(player, hunt.doubleHide());
    }

    /** @param prices the links, each named after the hides it asks for */
    private void offer(QuestRegistration quest, MucrokianHunt hunt, Supplier<ItemHolder> reward, String... prices) {
        for (String price : prices) {
            quest.link(hunt.npc(), price).atAnyStep().run(click -> trade(click, hunt, Integer.parseInt(price), reward));
        }
    }

    private void showRewards(QuestClick click, MucrokianHunt hunt) {
        click.open(
                quests.of(click.player(), hunt.prerequisite()).isCompleted() ? hunt.cheapPage() : hunt.fullPricePage());
    }

    private void collect(QuestKill kill, MucrokianHunt hunt, double chance) {
        if (kill.npc().getId() != hunt.doubleHideMonster()) {
            items.collect(kill.player(), kill.npc(), hunt.hide(), 1, NO_LIMIT, chance);
        } else if (hunt.doubleHidesOfAKill() == 1) {
            items.collect(kill.player(), kill.npc(), hunt.doubleHide(), 1, NO_LIMIT, chance);
        } else if (items.collect(kill.player(), kill.npc(), hunt.doubleHide(), 1, 1, NO_LIMIT, chance, false)) {
            items.collect(kill.player(), kill.npc(), hunt.doubleHide(), 1, NO_LIMIT);
        }
    }

    private void trade(QuestClick click, MucrokianHunt hunt, int price, Supplier<ItemHolder> reward) {
        if (!takeHides(click.player(), hunt, price)) {
            click.open(hunt.shortPage());
            return;
        }

        final ItemHolder goods = reward.get();
        items.give(click.player(), goods.getId(), goods.getCount());
        click.player().tell(new SoundPlayed("ItemSound.quest_finish"));
        click.open(hunt.paidPage());
    }

    // The hides that count twice go first.
    private boolean takeHides(Player player, MucrokianHunt hunt, int price) {
        final long doubles = Math.min(items.count(player, hunt.doubleHide()), price / 2);
        final long singles = price - (doubles * 2);
        final List<ItemHolder> cost = new ArrayList<>();
        if (doubles > 0) {
            cost.add(Items.item(hunt.doubleHide(), doubles));
        }
        if (singles > 0) {
            cost.add(Items.item(hunt.hide(), singles));
        }
        return items.take(player, cost);
    }

    private static ItemHolder moiraiPieces() {
        final int piece = MOIRAI_PIECES[ClockBridge.random().nextInt(MOIRAI_PIECES.length)];
        return Items.item(piece, ClockBridge.random().nextInt(MOST_PIECES) + 1);
    }

    private static ItemHolder moiraiRecipe() {
        return Items.item(MOIRAI_RECIPES[ClockBridge.random().nextInt(MOIRAI_RECIPES.length)], 1);
    }
}
