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
package app.l2nx.highfive.scripts.quests.Q00402_PathOfTheHumanKnight;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Path Of The Human Knight (402)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00402_PathOfTheHumanKnight implements Script {
    // NPCs
    private static final int HIGH_PRIEST_BIOTIN = 30031;
    private static final int LEVIAN = 30037;
    private static final int CAPTAIN_GILBERT = 30039;
    private static final int HIGH_PRIEST_RAYMOND = 30289;
    private static final int CAPTAIN_BATHIS = 30332;
    private static final int CAPTAIN_BEZIQUE = 30379;
    private static final int SIR_KLAUS_VASPER = 30417;
    private static final int SIR_ARON_TANFORD = 30653;

    // Items
    private static final int SQUIRES_MARK = 1271;
    private static final int COIN_OF_LORDS1 = 1162;
    private static final int COIN_OF_LORDS2 = 1163;
    private static final int COIN_OF_LORDS3 = 1164;
    private static final int COIN_OF_LORDS4 = 1165;
    private static final int COIN_OF_LORDS5 = 1166;
    private static final int COIN_OF_LORDS6 = 1167;
    private static final int GLUDIO_GUARDS_1ST_BADGE = 1168;
    private static final int BUGBEAR_NECKLACE = 1169;
    private static final int EINHASADS_1ST_TEMPLE_BADGE = 1170;
    private static final int EINHASAD_CRUCIFIX = 1171;
    private static final int GLUDIO_GUARDS_2ND_BADGE = 1172;
    private static final int VENOMOUS_SPIDERS_LEG = 1173;
    private static final int EINHASADS_2ND_TEMPLE_BADGE = 1174;
    private static final int LIZARDMANS_TOTEM = 1175;
    private static final int GLUDIO_GUARDS_3RD_BADGE = 1176;
    private static final int GIANT_SPIDERS_HUSK = 1177;
    private static final int EINHASADS_3RD_TEMPLE_BADGE = 1178;
    private static final int SKULL_OF_SILENT_HORROR = 1179;

    // Reward
    private static final int SWORD_OF_RITUAL = 1161;

    // Monster
    private static final int LANGK_LIZARDMAN_WARRIOR = 20024;
    private static final int LANGK_LIZARDMAN_SCOUT = 20027;
    private static final int LANGK_LIZARDMAN = 20030;
    private static final int VENOMOUS_SPIDER = 20038;
    private static final int ARACHNID_TRACKER = 20043;
    private static final int ARACHNID_PREDATOR = 20050;
    private static final int GIANT_SPIDER = 20103;
    private static final int TALON_SPIDER = 20106;
    private static final int BLADE_SPIDER = 20108;
    private static final int SILENT_HORROR = 20404;
    private static final int BUGBEAR_RAIDER = 20775;

    // Quest Monster
    private static final int UNDEAD_PRIEST = 27024;

    // Misc
    private static final int MIN_LEVEL = 18;
    private static final int COINS_TO_PASS = 3;
    private static final int ALL_COINS = 6;
    private static final String INVITATION = "30417-05.htm";

    private static final int EARN_THE_COINS = 1;

    private static final List<Errand> ERRANDS = List.of(
            Errand.builder()
                    .npc(CAPTAIN_BATHIS)
                    .badge(GLUDIO_GUARDS_1ST_BADGE)
                    .monsters(List.of(BUGBEAR_RAIDER))
                    .trophy(BUGBEAR_NECKLACE)
                    .needed(10)
                    .chance(1)
                    .coin(COIN_OF_LORDS1)
                    .acceptedPage(2)
                    .build(),
            Errand.builder()
                    .npc(HIGH_PRIEST_RAYMOND)
                    .badge(EINHASADS_1ST_TEMPLE_BADGE)
                    .monsters(List.of(UNDEAD_PRIEST))
                    .trophy(EINHASAD_CRUCIFIX)
                    .needed(12)
                    .chance(0.5)
                    .coin(COIN_OF_LORDS2)
                    .acceptedPage(3)
                    .build(),
            Errand.builder()
                    .npc(CAPTAIN_BEZIQUE)
                    .badge(GLUDIO_GUARDS_2ND_BADGE)
                    .monsters(List.of(VENOMOUS_SPIDER, ARACHNID_TRACKER, ARACHNID_PREDATOR))
                    .trophy(VENOMOUS_SPIDERS_LEG)
                    .needed(20)
                    .chance(1)
                    .coin(COIN_OF_LORDS3)
                    .acceptedPage(2)
                    .build(),
            Errand.builder()
                    .npc(LEVIAN)
                    .badge(EINHASADS_2ND_TEMPLE_BADGE)
                    .monsters(List.of(LANGK_LIZARDMAN_WARRIOR, LANGK_LIZARDMAN_SCOUT, LANGK_LIZARDMAN))
                    .trophy(LIZARDMANS_TOTEM)
                    .needed(20)
                    .chance(0.5)
                    .coin(COIN_OF_LORDS4)
                    .acceptedPage(2)
                    .build(),
            Errand.builder()
                    .npc(CAPTAIN_GILBERT)
                    .badge(GLUDIO_GUARDS_3RD_BADGE)
                    .monsters(List.of(GIANT_SPIDER, TALON_SPIDER, BLADE_SPIDER))
                    .trophy(GIANT_SPIDERS_HUSK)
                    .needed(20)
                    .chance(0.4)
                    .coin(COIN_OF_LORDS5)
                    .acceptedPage(2)
                    .build(),
            Errand.builder()
                    .npc(HIGH_PRIEST_BIOTIN)
                    .badge(EINHASADS_3RD_TEMPLE_BADGE)
                    .monsters(List.of(SILENT_HORROR))
                    .trophy(SKULL_OF_SILENT_HORROR)
                    .needed(10)
                    .chance(0.4)
                    .coin(COIN_OF_LORDS6)
                    .acceptedPage(2)
                    .build());

    /**
     * What a lord or a priest asks for their coin.
     *
     * @param badge the player carries it during the errand
     * @param chance of a trophy, as a part of 1
     * @param acceptedPage the number of the page that gives the badge; the pages of the errand follow it
     */
    @Builder(toBuilder = true)
    private record Errand(
            int npc,
            int badge,
            List<Integer> monsters,
            int trophy,
            int needed,
            double chance,
            int coin,
            int acceptedPage) {
        String page(int number) {
            return String.format("%d-%02d.html", npc, number);
        }
    }

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 402)
                .items(
                        SQUIRES_MARK,
                        COIN_OF_LORDS1,
                        COIN_OF_LORDS2,
                        COIN_OF_LORDS3,
                        COIN_OF_LORDS4,
                        COIN_OF_LORDS5,
                        COIN_OF_LORDS6,
                        GLUDIO_GUARDS_1ST_BADGE,
                        BUGBEAR_NECKLACE,
                        EINHASADS_1ST_TEMPLE_BADGE,
                        EINHASAD_CRUCIFIX,
                        GLUDIO_GUARDS_2ND_BADGE,
                        VENOMOUS_SPIDERS_LEG,
                        EINHASADS_2ND_TEMPLE_BADGE,
                        LIZARDMANS_TOTEM,
                        GLUDIO_GUARDS_3RD_BADGE,
                        GIANT_SPIDERS_HUSK,
                        EINHASADS_3RD_TEMPLE_BADGE,
                        SKULL_OF_SILENT_HORROR);

        quest.start(SIR_KLAUS_VASPER)
                .offer("30417-01.htm")
                .link("ACCEPT", this::answer)
                .pages("30417-06.html", "30417-07.htm")
                .requires(click -> INVITATION.equals(answer(click.player())), "30417-03.htm")
                .accept("30417-08.htm", this::begin);
        quest.talkAfterwards(SIR_KLAUS_VASPER, player -> items.has(player, SWORD_OF_RITUAL))
                .open("30417-04.htm");
        quest.talk(SIR_KLAUS_VASPER).atStep(EARN_THE_COINS).run(this::countTheCoins);
        quest.link(SIR_KLAUS_VASPER, "30417-15.html").atStep(EARN_THE_COINS).open();
        quest.link(SIR_KLAUS_VASPER, "30417-13.html")
                .atStep(EARN_THE_COINS)
                .run(click -> finishEarly(click, "30417-13.html", coins(click.player()) == COINS_TO_PASS));
        quest.link(SIR_KLAUS_VASPER, "30417-14.html")
                .atStep(EARN_THE_COINS)
                .run(click -> finishEarly(click, "30417-14.html", hasMoreThanEnough(click.player())));

        ERRANDS.forEach(errand -> register(quest, errand));
        quest.link(HIGH_PRIEST_RAYMOND, "30289-02.html").atStep(EARN_THE_COINS).open();

        quest.talk(SIR_ARON_TANFORD).atStep(EARN_THE_COINS).run(talk -> {
            if (items.has(talk.player(), SQUIRES_MARK)) {
                talk.open("30653-01.html");
            } else {
                talk.openNothingHere();
            }
        });
    }

    private void register(QuestRegistration quest, Errand errand) {
        quest.talk(errand.npc()).atStep(EARN_THE_COINS).run(talk -> showProgress(talk, errand));
        quest.link(errand.npc(), errand.page(errand.acceptedPage()))
                .atStep(EARN_THE_COINS)
                .run(click -> accept(click, errand));
        errand.monsters()
                .forEach(monster ->
                        quest.kill(monster).atStep(EARN_THE_COINS).byKiller().run(kill -> collect(kill, errand)));
    }

    private String answer(Player player) {
        if (player.getPlayerClass() == PlayerClass.KNIGHT) {
            return "30417-02a.htm";
        }
        if (player.getPlayerClass() != PlayerClass.FIGHTER) {
            return "30417-03.htm";
        }
        if (player.getLevel() < MIN_LEVEL) {
            return "30417-02.htm";
        }
        return items.has(player, SWORD_OF_RITUAL) ? "30417-04.htm" : INVITATION;
    }

    private void begin(QuestClick click) {
        items.give(click.player(), SQUIRES_MARK, 1);
        click.open("30417-08.htm");
    }

    private void accept(QuestClick click, Errand errand) {
        if (mayAccept(click.player(), errand)) {
            items.give(click.player(), errand.badge(), 1);
            click.open(errand.page(errand.acceptedPage()));
        }
    }

    private boolean mayAccept(Player player, Errand errand) {
        return items.has(player, SQUIRES_MARK)
                && !items.has(player, errand.badge())
                && !items.has(player, errand.coin());
    }

    private void collect(QuestKill kill, Errand errand) {
        if (items.has(kill.player(), errand.badge())) {
            items.collect(kill.player(), kill.npc(), errand.trophy(), 1, errand.needed(), errand.chance());
        }
    }

    private void showProgress(QuestTalk talk, Errand errand) {
        final Player player = talk.player();
        if (mayAccept(player, errand)) {
            talk.open(errand.page(1));
        } else if (items.has(player, errand.badge())) {
            if (items.count(player, errand.trophy()) < errand.needed()) {
                talk.open(errand.page(errand.acceptedPage() + 1));
                return;
            }

            items.give(player, errand.coin(), 1);
            items.take(player, errand.badge(), 1);
            items.takeAll(player, errand.trophy());
            talk.open(errand.page(errand.acceptedPage() + 2));
        } else if (items.has(player, errand.coin())) {
            talk.open(errand.page(errand.acceptedPage() + 3));
        } else {
            talk.openNothingHere();
        }
    }

    private long coins(Player player) {
        return ERRANDS.stream()
                .mapToLong(errand -> items.count(player, errand.coin()))
                .sum();
    }

    private boolean hasMoreThanEnough(Player player) {
        final long coins = coins(player);
        return (coins > COINS_TO_PASS) && (coins < ALL_COINS);
    }

    private void countTheCoins(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.has(player, SQUIRES_MARK)) {
            talk.openNothingHere();
            return;
        }

        final long coins = coins(player);
        if (coins < COINS_TO_PASS) {
            talk.open("30417-09.html");
        } else if (coins == COINS_TO_PASS) {
            talk.open("30417-10.html");
        } else if (coins < ALL_COINS) {
            talk.open("30417-11.html");
        } else {
            items.rewardAdena(player, 163800);
            items.give(player, SWORD_OF_RITUAL, 1);
            if (player.getLevel() >= 20) {
                quests.rewardExperience(player, 320534, 23152);
            } else if (player.getLevel() == 19) {
                quests.rewardExperience(player, 456128, 29850);
            } else {
                quests.rewardExperience(player, 591724, 36542);
            }
            finish(player, talk.progress());
            talk.open("30417-12.html");
        }
    }

    private void finishEarly(QuestClick click, String page, boolean hasTheCoins) {
        final Player player = click.player();
        if (!hasTheCoins || !items.has(player, SQUIRES_MARK)) {
            return;
        }

        items.rewardAdena(player, 81900);
        items.give(player, SWORD_OF_RITUAL, 1);
        if (player.getLevel() >= 20) {
            quests.rewardExperience(player, 160267, 11576);
        } else if (player.getLevel() == 19) {
            quests.rewardExperience(player, 228064, 14925);
        } else {
            quests.rewardExperience(player, 295862, 18274);
        }
        finish(player, click.progress());
        click.open(page);
    }

    private void finish(Player player, QuestProgress progress) {
        progress.finish();
        quests.celebrate(player);
    }
}
