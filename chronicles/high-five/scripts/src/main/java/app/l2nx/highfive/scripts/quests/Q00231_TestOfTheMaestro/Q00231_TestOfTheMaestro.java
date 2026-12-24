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
package app.l2nx.highfive.scripts.quests.Q00231_TestOfTheMaestro;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.quests.SecondClassDiamonds;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * Test Of The Maestro (231)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00231_TestOfTheMaestro implements Script {
    // NPCs
    private static final int IRON_GATES_LOCKIRIN = 30531;
    private static final int GOLDEN_WHEELS_SPIRON = 30532;
    private static final int SILVER_SCALES_BALANKI = 30533;
    private static final int BRONZE_KEYS_KEEF = 30534;
    private static final int GRAY_PILLAR_MEMBER_FILAUR = 30535;
    private static final int BLACK_ANVILS_ARIN = 30536;
    private static final int MASTER_TOMA = 30556;
    private static final int CHIEF_CROTO = 30671;
    private static final int JAILER_DUBABAH = 30672;
    private static final int RESEARCHER_LORAIN = 30673;

    // Items
    private static final int RECOMMENDATION_OF_BALANKI = 2864;
    private static final int RECOMMENDATION_OF_FILAUR = 2865;
    private static final int RECOMMENDATION_OF_ARIN = 2866;
    private static final int LETTER_OF_SOLDER_DERACHMENT = 2868;
    private static final int PAINT_OF_KAMURU = 2869;
    private static final int NECKLACE_OF_KAMUTU = 2870;
    private static final int PAINT_OF_TELEPORT_DEVICE = 2871;
    private static final int TELEPORT_DEVICE = 2872;
    private static final int ARCHITECTURE_OF_CRUMA = 2873;
    private static final int REPORT_OF_CRUMA = 2874;
    private static final int INGREDIENTS_OF_ANTIDOTE = 2875;
    private static final int STINGER_WASP_NEEDLE = 2876;
    private static final int MARSH_SPIDERS_WEB = 2877;
    private static final int BLOOD_OF_LEECH = 2878;
    private static final int BROKEN_TELEPORT_DEVICE = 2916;

    // Reward
    private static final int MARK_OF_MAESTRO = 2867;
    private static final int DIMENSIONAL_DIAMOND = 7562;

    // Monster
    private static final int KING_BUGBEAR = 20150;
    private static final int GIANT_MIST_LEECH = 20225;
    private static final int STINGER_WASP = 20229;
    private static final int MARSH_SPIDER = 20233;

    // Quest Monster
    private static final int EVIL_EYE_LORD = 27133;

    // Misc
    private static final int MIN_LEVEL = 39;

    private static final int GET_THE_RECOMMENDATIONS = 1;
    private static final int RETURN = 2;

    /** The errand for one of the elders: only one at a time, 0 between them. */
    private static final QuestCounter ERRAND = QuestCounter.named("errand");

    private static final int NO_ERRAND = 0;
    // For Balanki
    private static final int PERSUADE_CROTO = 1;
    private static final int FIND_KAMURU = 2;
    private static final int BRING_THE_PROMISE = 3;
    // For Arin
    private static final int MEET_TOMA = 4;
    private static final int RETURN_TO_TOMA = 5;
    private static final int BRING_THE_DEVICES = 6;
    // For Filaur
    private static final int MEET_LORAIN = 7;
    private static final int GATHER_FOR_THE_ANTIDOTE = 8;
    private static final int BRING_THE_REPORT = 9;

    /** 1 once the elder has written the recommendation. */
    private static final QuestCounter BALANKI_RECOMMENDS = QuestCounter.named("balankiRecommends");

    private static final QuestCounter ARIN_RECOMMENDS = QuestCounter.named("arinRecommends");
    private static final QuestCounter FILAUR_RECOMMENDS = QuestCounter.named("filaurRecommends");

    private static final int DEVICES = 5;
    private static final int INGREDIENTS = 10;

    private static final Location LANDING_PLACE = new Location(140352, -194133, -3146);
    private static final Location AMBUSH = new Location(140395, -194147, -3146);
    private static final int KING_BUGBEARS = 3;
    private static final Duration UNTIL_THE_AMBUSH = Duration.ofSeconds(5);
    private static final Duration STAY_OF_THE_BUGBEARS = Duration.ofSeconds(200);

    private final Quests quests;
    private final Items items;
    private final Timers timers;
    private final Spawns spawns;
    private final NpcAi ai;
    private final Movements movements;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 231)
                .items(
                        RECOMMENDATION_OF_BALANKI,
                        RECOMMENDATION_OF_FILAUR,
                        RECOMMENDATION_OF_ARIN,
                        LETTER_OF_SOLDER_DERACHMENT,
                        PAINT_OF_KAMURU,
                        NECKLACE_OF_KAMUTU,
                        PAINT_OF_TELEPORT_DEVICE,
                        TELEPORT_DEVICE,
                        ARCHITECTURE_OF_CRUMA,
                        REPORT_OF_CRUMA,
                        INGREDIENTS_OF_ANTIDOTE,
                        STINGER_WASP_NEEDLE,
                        MARSH_SPIDERS_WEB,
                        BLOOD_OF_LEECH,
                        BROKEN_TELEPORT_DEVICE);

        quest.start(IRON_GATES_LOCKIRIN)
                .requires(player -> player.getPlayerClass() == PlayerClass.ARTISAN, "30531-02.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30531-01.html")
                .offer("30531-03.htm")
                .accept("ACCEPT", this::begin);
        quest.talk(IRON_GATES_LOCKIRIN).atAnyStep().run(this::judge);
        quest.talk(GOLDEN_WHEELS_SPIRON).atAnyStep().open("30532-01.html");
        quest.talk(BRONZE_KEYS_KEEF).atAnyStep().open("30534-01.html");

        registerTheErrandForBalanki(quest);
        registerTheErrandForArin(quest);
        registerTheErrandForFilaur(quest);
    }

    private void registerTheErrandForBalanki(QuestRegistration quest) {
        quest.talk(SILVER_SCALES_BALANKI).atAnyStep().run(this::talkToBalanki);
        quest.link(SILVER_SCALES_BALANKI, "30533-02.html").atAnyStep().run(this::promiseToHireTheOrcs);
        quest.talk(CHIEF_CROTO).atAnyStep().run(this::talkToCroto);
        quest.link(CHIEF_CROTO, "30671-02.html").atAnyStep().run(this::promiseToFindKamuru);
        quest.talk(JAILER_DUBABAH).atAnyStep().run(talk -> openDuring(FIND_KAMURU, talk, "30672-01.html"));
        quest.kill(EVIL_EYE_LORD).atAnyStep().byKiller().run(this::findTheNecklace);
        giveAgainDuring(quest, BRING_THE_PROMISE, CHIEF_CROTO, LETTER_OF_SOLDER_DERACHMENT);
        giveAgainOnce(quest, BALANKI_RECOMMENDS, SILVER_SCALES_BALANKI, RECOMMENDATION_OF_BALANKI);
    }

    private void registerTheErrandForArin(QuestRegistration quest) {
        quest.talk(BLACK_ANVILS_ARIN).atAnyStep().run(this::talkToArin);
        quest.talk(MASTER_TOMA).atAnyStep().run(this::talkToToma);
        quest.link(MASTER_TOMA, "30556-02.html", "30556-03.html", "30556-04.html")
                .atAnyStep()
                .open();
        quest.link(MASTER_TOMA, "TELEPORT").atAnyStep().run(this::pressTheButton);
        giveAgainDuring(quest, MEET_TOMA, BLACK_ANVILS_ARIN, PAINT_OF_TELEPORT_DEVICE);
        giveAgainOnce(quest, ARIN_RECOMMENDS, BLACK_ANVILS_ARIN, RECOMMENDATION_OF_ARIN);
    }

    private void registerTheErrandForFilaur(QuestRegistration quest) {
        quest.talk(GRAY_PILLAR_MEMBER_FILAUR).atAnyStep().run(this::talkToFilaur);
        quest.talk(RESEARCHER_LORAIN).atAnyStep().run(this::talkToLorain);
        quest.link(RESEARCHER_LORAIN, "30673-04.html").atAnyStep().run(this::askForTheReport);
        quest.kill(GIANT_MIST_LEECH).atAnyStep().byKiller().run(kill -> gather(kill, BLOOD_OF_LEECH));
        quest.kill(STINGER_WASP).atAnyStep().byKiller().run(kill -> gather(kill, STINGER_WASP_NEEDLE));
        quest.kill(MARSH_SPIDER).atAnyStep().byKiller().run(kill -> gather(kill, MARSH_SPIDERS_WEB));
        giveAgainDuring(quest, MEET_LORAIN, GRAY_PILLAR_MEMBER_FILAUR, ARCHITECTURE_OF_CRUMA);
        giveAgainDuring(quest, BRING_THE_REPORT, RESEARCHER_LORAIN, REPORT_OF_CRUMA);
        giveAgainOnce(quest, FILAUR_RECOMMENDS, GRAY_PILLAR_MEMBER_FILAUR, RECOMMENDATION_OF_FILAUR);
    }

    private void giveAgainDuring(QuestRegistration quest, int errand, int npcId, int itemId) {
        quest.giveAgain(items, npcId, itemId, progress -> isDoing(progress, errand), GET_THE_RECOMMENDATIONS);
    }

    private void giveAgainOnce(QuestRegistration quest, QuestCounter recommended, int npcId, int itemId) {
        quest.giveAgain(
                items, npcId, itemId, progress -> progress.get(recommended) > 0, GET_THE_RECOMMENDATIONS, RETURN);
    }

    private void begin(QuestClick click) {
        final Player player = click.player();
        quests.playMilestone(player);
        if (SecondClassDiamonds.areDueTo(player)) {
            items.give(player, DIMENSIONAL_DIAMOND, 23);
            SecondClassDiamonds.given(player);
            click.open("30531-04a.htm");
        } else {
            click.open("30531-04.htm");
        }
    }

    private void judge(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.hasAll(player, RECOMMENDATION_OF_BALANKI, RECOMMENDATION_OF_FILAUR, RECOMMENDATION_OF_ARIN)) {
            talk.open("30531-05.html");
            return;
        }

        items.rewardAdena(player, 372_154);
        items.give(player, MARK_OF_MAESTRO, 1);
        quests.rewardExperience(player, 2_085_244, 141_240);
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("30531-06.html");
    }

    private void talkToBalanki(QuestTalk talk) {
        final QuestProgress progress = talk.progress();
        if (progress.get(BALANKI_RECOMMENDS) > 0) {
            talk.open("30533-05.html");
            return;
        }

        switch (progress.get(ERRAND)) {
            case NO_ERRAND -> talk.open("30533-01.html");
            case PERSUADE_CROTO, FIND_KAMURU -> talk.open("30533-03.html");
            case BRING_THE_PROMISE -> {
                if (items.take(talk.player(), LETTER_OF_SOLDER_DERACHMENT, 1)) {
                    recommend(talk, RECOMMENDATION_OF_BALANKI, BALANKI_RECOMMENDS);
                    talk.open("30533-04.html");
                } else {
                    talk.open("30533-03.html");
                }
            }
            default -> talk.openNothingHere();
        }
    }

    private void promiseToHireTheOrcs(QuestClick click) {
        final QuestProgress progress = click.progress();
        if (isDoing(progress, NO_ERRAND) && (progress.get(BALANKI_RECOMMENDS) == 0)) {
            progress.set(ERRAND, PERSUADE_CROTO);
            click.open("30533-02.html");
        } else {
            click.openNothingHere();
        }
    }

    private void talkToCroto(QuestTalk talk) {
        switch (talk.progress().get(ERRAND)) {
            case PERSUADE_CROTO -> talk.open("30671-01.html");
            case FIND_KAMURU -> bringTheNecklace(talk);
            case BRING_THE_PROMISE -> talk.open("30671-05.html");
            default -> talk.openNothingHere();
        }
    }

    private void promiseToFindKamuru(QuestClick click) {
        if (!isDoing(click.progress(), PERSUADE_CROTO)) {
            click.openNothingHere();
            return;
        }

        items.give(click.player(), PAINT_OF_KAMURU, 1);
        click.progress().set(ERRAND, FIND_KAMURU);
        click.open("30671-02.html");
    }

    private void findTheNecklace(QuestKill kill) {
        final Player player = kill.player();
        if (isDoing(kill.progress(), FIND_KAMURU) && !items.has(player, NECKLACE_OF_KAMUTU)) {
            items.give(player, NECKLACE_OF_KAMUTU, 1);
            quests.playMilestone(player);
        }
    }

    private void bringTheNecklace(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.take(player, NECKLACE_OF_KAMUTU, 1)) {
            talk.open("30671-03.html");
            return;
        }

        items.takeAll(player, PAINT_OF_KAMURU);
        items.give(player, LETTER_OF_SOLDER_DERACHMENT, 1);
        talk.progress().set(ERRAND, BRING_THE_PROMISE);
        talk.open("30671-04.html");
    }

    private void talkToArin(QuestTalk talk) {
        final Player player = talk.player();
        final QuestProgress progress = talk.progress();
        if (progress.get(ARIN_RECOMMENDS) > 0) {
            talk.open("30536-04.html");
            return;
        }

        switch (progress.get(ERRAND)) {
            case NO_ERRAND -> {
                items.give(player, PAINT_OF_TELEPORT_DEVICE, 1);
                progress.set(ERRAND, MEET_TOMA);
                talk.open("30536-01.html");
            }
            case MEET_TOMA, RETURN_TO_TOMA -> talk.open("30536-02.html");
            case BRING_THE_DEVICES -> {
                items.takeAll(player, TELEPORT_DEVICE);
                recommend(talk, RECOMMENDATION_OF_ARIN, ARIN_RECOMMENDS);
                talk.open("30536-03.html");
            }
            default -> talk.openNothingHere();
        }
    }

    private void talkToToma(QuestTalk talk) {
        switch (talk.progress().get(ERRAND)) {
            case MEET_TOMA -> talk.open("30556-01.html");
            case RETURN_TO_TOMA -> {
                items.takeAll(talk.player(), BROKEN_TELEPORT_DEVICE);
                items.give(talk.player(), TELEPORT_DEVICE, DEVICES);
                talk.progress().set(ERRAND, BRING_THE_DEVICES);
                talk.open("30556-06.html");
            }
            case BRING_THE_DEVICES -> talk.open("30556-07.html");
            default -> talk.openNothingHere();
        }
    }

    private void pressTheButton(QuestClick click) {
        final Player player = click.player();
        if (!isDoing(click.progress(), MEET_TOMA) || !items.take(player, PAINT_OF_TELEPORT_DEVICE, 1)) {
            click.openNothingHere();
            return;
        }

        items.give(player, BROKEN_TELEPORT_DEVICE, 1);
        click.progress().set(ERRAND, RETURN_TO_TOMA);
        movements.teleport(player, LANDING_PLACE);
        timers.with(player).after(UNTIL_THE_AMBUSH, () -> ambush(player));
        click.open("30556-05.html");
    }

    private void ambush(Player player) {
        for (int i = 0; i < KING_BUGBEARS; i++) {
            final Npc bugbear = spawns.spawn(KING_BUGBEAR, AMBUSH);
            ai.attack(bugbear, player);
            timers.with(bugbear).after(STAY_OF_THE_BUGBEARS, () -> {
                if (!bugbear.isDead()) {
                    spawns.despawn(bugbear);
                }
            });
        }
    }

    private void talkToFilaur(QuestTalk talk) {
        final Player player = talk.player();
        final QuestProgress progress = talk.progress();
        if (progress.get(FILAUR_RECOMMENDS) > 0) {
            talk.open("30535-04.html");
            return;
        }

        switch (progress.get(ERRAND)) {
            case NO_ERRAND -> {
                items.give(player, ARCHITECTURE_OF_CRUMA, 1);
                progress.set(ERRAND, MEET_LORAIN);
                talk.open("30535-01.html");
            }
            case MEET_LORAIN, GATHER_FOR_THE_ANTIDOTE -> talk.open("30535-02.html");
            case BRING_THE_REPORT -> {
                if (items.take(player, REPORT_OF_CRUMA, 1)) {
                    recommend(talk, RECOMMENDATION_OF_FILAUR, FILAUR_RECOMMENDS);
                    talk.open("30535-03.html");
                } else {
                    talk.open("30535-02.html");
                }
            }
            default -> talk.openNothingHere();
        }
    }

    private void talkToLorain(QuestTalk talk) {
        final Player player = talk.player();
        switch (talk.progress().get(ERRAND)) {
            case MEET_LORAIN -> {
                if (items.take(player, ARCHITECTURE_OF_CRUMA, 1)) {
                    items.give(player, INGREDIENTS_OF_ANTIDOTE, 1);
                    talk.progress().set(ERRAND, GATHER_FOR_THE_ANTIDOTE);
                    talk.open("30673-01.html");
                } else {
                    talk.openNothingHere();
                }
            }
            case GATHER_FOR_THE_ANTIDOTE -> talk.open(hasTheIngredients(player) ? "30673-03.html" : "30673-02.html");
            case BRING_THE_REPORT -> talk.open("30673-05.html");
            default -> talk.openNothingHere();
        }
    }

    private void gather(QuestKill kill, int ingredient) {
        if (isDoing(kill.progress(), GATHER_FOR_THE_ANTIDOTE)) {
            items.collect(kill.player(), kill.npc(), ingredient, 1, INGREDIENTS);
        }
    }

    private void askForTheReport(QuestClick click) {
        final Player player = click.player();
        if (!isDoing(click.progress(), GATHER_FOR_THE_ANTIDOTE) || !hasTheIngredients(player)) {
            click.openNothingHere();
            return;
        }

        items.takeAll(player, STINGER_WASP_NEEDLE, MARSH_SPIDERS_WEB, BLOOD_OF_LEECH, INGREDIENTS_OF_ANTIDOTE);
        items.give(player, REPORT_OF_CRUMA, 1);
        click.progress().set(ERRAND, BRING_THE_REPORT);
        click.open("30673-04.html");
    }

    private void recommend(QuestTalk talk, int recommendation, QuestCounter recommended) {
        final QuestProgress progress = talk.progress();
        items.give(talk.player(), recommendation, 1);
        progress.set(recommended, 1);
        progress.set(ERRAND, NO_ERRAND);
        if ((progress.get(BALANKI_RECOMMENDS) > 0)
                && (progress.get(ARIN_RECOMMENDS) > 0)
                && (progress.get(FILAUR_RECOMMENDS) > 0)) {
            progress.advanceTo(RETURN);
        }
    }

    private boolean hasTheIngredients(Player player) {
        return (items.count(player, STINGER_WASP_NEEDLE) >= INGREDIENTS)
                && (items.count(player, MARSH_SPIDERS_WEB) >= INGREDIENTS)
                && (items.count(player, BLOOD_OF_LEECH) >= INGREDIENTS);
    }

    private static void openDuring(int errand, QuestTalk talk, String page) {
        if (isDoing(talk.progress(), errand)) {
            talk.open(page);
        } else {
            talk.openNothingHere();
        }
    }

    private static boolean isDoing(QuestProgress progress, int errand) {
        return progress.get(ERRAND) == errand;
    }
}
