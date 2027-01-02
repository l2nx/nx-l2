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
package app.l2nx.highfive.scripts.ai.others.TerritoryManagers;

import static app.l2nx.highfive.item.Items.item;

import app.l2nx.highfive.character.Nobility;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.rank.Ranks;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.scripts.quests.Q00235_MimirsElixir.Q00235_MimirsElixir;
import app.l2nx.highfive.scripts.quests.Q00236_SeedsOfChaos.Q00236_SeedsOfChaos;
import app.l2nx.highfive.scripts.quests.Q00241_PossessorOfAPreciousSoul1.Q00241_PossessorOfAPreciousSoul1;
import app.l2nx.highfive.scripts.quests.Q00242_PossessorOfAPreciousSoul2.Q00242_PossessorOfAPreciousSoul2;
import app.l2nx.highfive.scripts.quests.Q00246_PossessorOfAPreciousSoul3.Q00246_PossessorOfAPreciousSoul3;
import app.l2nx.highfive.scripts.quests.Q00247_PossessorOfAPreciousSoul4.Q00247_PossessorOfAPreciousSoul4;
import app.l2nx.highfive.shop.Multisells;
import app.l2nx.highfive.territory.TerritoryWarSettings;
import app.l2nx.highfive.territory.TerritoryWars;
import app.l2nx.highfive.territory.WarPointsOfPlayers;
import app.l2nx.highfive.territory.WarReward;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;

/**
 * Nine managers, one for each territory, who reward what was done in its last war and make nobles.
 *
 * @author Zoey76
 * @version 1.1
 */
@RequiredArgsConstructor
public final class TerritoryManagers implements Script {
    /** From Gludio to Schuttgart, in the order of the castles; so are their badges and their goods. */
    private static final int[] MANAGERS = IntStream.rangeClosed(36490, 36498).toArray();

    private static final int FIRST_CASTLE = 1;
    private static final int FIRST_BADGE = 13757;
    private static final int FIRST_GOODS = 364900001;
    private static final int BETWEEN_GOODS = 10000;

    private static final int MIN_LEVEL = 40;
    private static final int MIN_CLASS_LEVEL = 2;
    private static final int MIN_LEVEL_OF_A_NOBLE = 75;

    private static final int ADENA_FOR_A_BADGE = 5000;

    private static final int NOBLESSE_TIARA = 7694;

    /** Caradine's two letters, Virgil's, Arkenia's, and the Star of Destiny. */
    private static final int[] LETTERS = {7678, 7679, 1239, 1246, 5011};

    private static final String NOT_YET = "36490-08.html";
    private static final String NOT_ENOUGH_BADGES = "36490-02.html";
    private static final String NO_REWARD = "reward-0a.html";

    private final TerritoryWarSettings settings;
    private final TerritoryWars wars;
    private final Items items;
    private final Multisells multisells;
    private final Quests quests;
    private final Nobility nobility;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(MANAGERS)
                .firstTalk(TerritoryManagers::greet)
                .pages("36490-03.html", "reward-3.html")
                .link("36490-04.html", this::tellThePriceOfANoble)
                .link("BuyProducts", this::openGoods)
                .link("MakeMeNoble", this::makeNoble)
                .link("CalcRewards", click -> answerAboutTheReward(click, TerritoryManagers::tellOfTheReward))
                .link("ReceiveRewards", click -> answerAboutTheReward(click, this::payTheReward));
    }

    private static void greet(Talk talk) {
        final Player player = talk.player();
        talk.open(
                (player.getLevel() < MIN_LEVEL) || (player.getPlayerClass().level() < MIN_CLASS_LEVEL)
                        ? NOT_YET
                        : talk.npc().getId() + ".html");
    }

    /** 0 for Gludio. */
    private static int numberOf(Click click) {
        return click.npc().getId() - MANAGERS[0];
    }

    private static int badgeOf(Click click) {
        return FIRST_BADGE + numberOf(click);
    }

    private void tellThePriceOfANoble(Click click) {
        click.open(
                "36490-04.html",
                Map.of("badge", String.valueOf(settings.badges().noblesse())));
    }

    private void openGoods(Click click) {
        if (items.has(click.player(), badgeOf(click))) {
            multisells.open(click.npc(), click.player(), FIRST_GOODS + numberOf(click) * BETWEEN_GOODS);
        } else {
            click.open(NOT_ENOUGH_BADGES);
        }
    }

    private void makeNoble(Click click) {
        final Player player = click.player();
        if (Ranks.isNoble(player)) {
            click.open("36490-05.html");
            return;
        }
        if (player.getLevel() < MIN_LEVEL_OF_A_NOBLE) {
            click.open("36490-06.html");
            return;
        }

        final int price = settings.badges().noblesse();
        final List<ItemHolder> cost = price == 0 ? List.of() : List.of(item(badgeOf(click), price));
        switch (items.exchange(player, cost, List.of(item(NOBLESSE_TIARA, 1)))) {
            case DONE -> {
                endTheWayOfANoble(player);
                click.open("36490-07.html");
            }
            case NOT_ENOUGH -> click.open(NOT_ENOUGH_BADGES);
            case REFUSED -> {
                // The player has read why.
            }
        }
    }

    /** The quests that lead there count as done. */
    private void endTheWayOfANoble(Player player) {
        endQuest(player, Q00241_PossessorOfAPreciousSoul1.class, 7587, 7588, 7589, 7597, 7598, 7599);
        endQuest(player, Q00242_PossessorOfAPreciousSoul2.class, 7595);
        endQuest(player, Q00246_PossessorOfAPreciousSoul3.class, 7678, 7591, 7592, 7593);
        endQuest(player, Q00247_PossessorOfAPreciousSoul4.class);
        quests.complete(
                player, player.getRace() == Race.KAMAEL ? Q00236_SeedsOfChaos.class : Q00235_MimirsElixir.class);
        nobility.grant(player);
        items.takeAll(player, LETTERS);
    }

    /** @param left what the quest may have left in the bag */
    private void endQuest(Player player, Class<? extends Script> quest, int... left) {
        if (!quests.of(player, quest).isCompleted()) {
            items.takeAll(player, left);
        }
        quests.complete(player, quest);
    }

    /** @param whenEarned gets the reward of who has earned one here */
    private void answerAboutTheReward(Click click, BiConsumer<Click, WarReward> whenEarned) {
        final WarReward reward = wars.isOn() ? null : wars.rewardOf(click.player());
        if (reward == null) {
            click.open(NO_REWARD);
        } else if (reward.castleId() != FIRST_CASTLE + numberOf(click)) {
            click.open("reward-0b.html", Map.of("castle", reward.castle()));
        } else if (reward.badges() == 0) {
            click.open(NO_REWARD);
        } else {
            whenEarned.accept(click, reward);
        }
    }

    private static void tellOfTheReward(Click click, WarReward reward) {
        click.open(
                "reward-1.html",
                Map.of(
                        "castle", reward.castle(),
                        "badge", String.valueOf(reward.badges()),
                        "adena", String.valueOf(reward.badges() * ADENA_FOR_A_BADGE)));
    }

    private void payTheReward(Click click, WarReward reward) {
        final Player player = click.player();
        items.give(player, badgeOf(click), reward.badges());
        items.give(player, Inventory.ADENA_ID, (long) reward.badges() * ADENA_FOR_A_BADGE);
        WarPointsOfPlayers.take(player);
        click.open("reward-2.html");
    }
}
