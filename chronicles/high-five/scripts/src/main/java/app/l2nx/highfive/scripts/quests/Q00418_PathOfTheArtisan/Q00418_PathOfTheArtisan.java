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
package app.l2nx.highfive.scripts.quests.Q00418_PathOfTheArtisan;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Path Of The Artisan (418)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00418_PathOfTheArtisan implements Script {
    // NPCs
    private static final int BLACKSMITH_SILVERA = 30527;
    private static final int BLACKSMITH_PINTER = 30298;
    private static final int BLACKSMITH_KLUTO = 30317;
    private static final int IRON_GATES_LOCKIRIN = 30531;
    private static final int WAREHOUSE_KEEPER_RYDEL = 31956;
    private static final int MINERAL_TRADER_HITCHI = 31963;
    private static final int RAILROAD_WORKER_OBI = 32052;

    // Items
    private static final int SILVERYS_RING = 1632;
    private static final int PASS_1ST_CERTIFICATE = 1633;
    private static final int PASS_2ND_CERTIFICATE = 1634;
    private static final int BOOGLE_RATMAN_TOOTH = 1636;
    private static final int BOOGLE_RATMAN_LEADERS_TOOTH = 1637;
    private static final int KLUTOS_LETTER = 1638;
    private static final int FOOTPRINT_OF_THIEF = 1639;
    private static final int STOLEN_SECRET_BOX = 1640;
    private static final int SECRET_BOX = 1641;

    // Reward
    private static final int FINAL_PASS_CERTIFICATE = 1635;

    // Monster
    private static final int VUKU_ORC_FIGHTER = 20017;
    private static final int BOOGLE_RATMAN = 20389;
    private static final int BOOGLE_RATMAN_LEADER = 20390;

    // Misc
    private static final int MIN_LEVEL = 18;
    private static final int TEETH = 10;
    private static final int TEETH_OF_THE_LEADERS = 2;
    private static final String INVITATION = "30527-05.htm";

    private static final int HUNT_THE_RATMEN = 1;
    private static final int RETURN_TO_SILVERA = 2;
    private static final int MEET_KLUTO = 3;
    private static final int BRING_THE_LETTER = 4;
    private static final int FIND_THE_BOX = 5;
    private static final int RETURN_TO_PINTER = 6;
    private static final int BRING_THE_BOX = 7;
    private static final int MEET_OBI = 8;
    private static final int TELL_HITCHI = 9;
    private static final int MEET_LOCKIRIN = 10;
    private static final int RETURN_TO_OBI = 11;
    private static final int MEET_RYDEL = 12;

    /** 1 once the player has told Hitchi that they want no part in it; the journal has no step for that. */
    private static final QuestCounter REFUSED = QuestCounter.named("refused");

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 418)
                .items(
                        SILVERYS_RING,
                        PASS_1ST_CERTIFICATE,
                        PASS_2ND_CERTIFICATE,
                        BOOGLE_RATMAN_TOOTH,
                        BOOGLE_RATMAN_LEADERS_TOOTH,
                        KLUTOS_LETTER,
                        FOOTPRINT_OF_THIEF,
                        STOLEN_SECRET_BOX,
                        SECRET_BOX);

        registerSilvera(quest);
        registerTheTestOfKluto(quest);
        registerTheTestOfObi(quest);
    }

    private void registerSilvera(QuestRegistration quest) {
        quest.start(BLACKSMITH_SILVERA)
                .offer("30527-01.htm")
                .link("ACCEPT", this::answer)
                .requires(click -> INVITATION.equals(answer(click.player())), "30527-02.htm")
                .accept("30527-06.htm", click -> {
                    items.give(click.player(), SILVERYS_RING, 1);
                    click.open("30527-06.htm");
                });
        quest.talkAfterwards(BLACKSMITH_SILVERA, player -> items.has(player, FINAL_PASS_CERTIFICATE))
                .open("30527-04.htm");
        quest.talk(BLACKSMITH_SILVERA)
                .atStep(HUNT_THE_RATMEN, RETURN_TO_SILVERA)
                .run(talk -> talk.open(hasTheTeeth(talk.player()) ? "30527-08a.html" : "30527-07.html"));
        quest.link(BLACKSMITH_SILVERA, "30527-08b.html")
                .atStep(HUNT_THE_RATMEN, RETURN_TO_SILVERA)
                .run(this::chooseGludio);
        quest.link(BLACKSMITH_SILVERA, "30527-08c.html")
                .atStep(HUNT_THE_RATMEN, RETURN_TO_SILVERA)
                .run(this::chooseSchuttgart);
        quest.talk(BLACKSMITH_SILVERA)
                .atStep(MEET_KLUTO, BRING_THE_LETTER, FIND_THE_BOX, RETURN_TO_PINTER, BRING_THE_BOX)
                .open("30527-09.html");
        quest.talk(BLACKSMITH_SILVERA).atStep(MEET_OBI).open("30527-09a.html");

        // Also at the next step: who has lost teeth collects them again.
        quest.kill(BOOGLE_RATMAN)
                .atStep(HUNT_THE_RATMEN, RETURN_TO_SILVERA)
                .byKiller()
                .run(kill -> collectTeeth(kill, BOOGLE_RATMAN_TOOTH, TEETH, 0.7));
        // The second one comes with every kill.
        quest.kill(BOOGLE_RATMAN_LEADER)
                .atStep(HUNT_THE_RATMEN, RETURN_TO_SILVERA)
                .byKiller()
                .run(kill -> collectTeeth(
                        kill,
                        BOOGLE_RATMAN_LEADERS_TOOTH,
                        TEETH_OF_THE_LEADERS,
                        items.has(kill.player(), BOOGLE_RATMAN_LEADERS_TOOTH) ? 1 : 0.5));
    }

    private void registerTheTestOfKluto(QuestRegistration quest) {
        quest.talk(BLACKSMITH_KLUTO).atStep(MEET_KLUTO).open("30317-01.html");
        quest.link(BLACKSMITH_KLUTO, "30317-02.html", "30317-03.html", "30317-05.html", "30317-06.html")
                .atStep(MEET_KLUTO)
                .open();
        quest.link(BLACKSMITH_KLUTO, "30317-04.html")
                .atStep(MEET_KLUTO)
                .run(click -> takeTheLetter(click, "30317-04.html"));
        quest.link(BLACKSMITH_KLUTO, "30317-07.html")
                .atStep(MEET_KLUTO)
                .run(click -> takeTheLetter(click, "30317-07.html"));
        quest.talk(BLACKSMITH_KLUTO)
                .atStep(BRING_THE_LETTER, FIND_THE_BOX, RETURN_TO_PINTER)
                .open("30317-08.html");
        quest.talk(BLACKSMITH_KLUTO)
                .atStep(BRING_THE_BOX)
                .run(talk -> talk.open(hasTheBox(talk.player()) ? "30317-09.html" : "30317-08.html"));
        quest.link(BLACKSMITH_KLUTO, "30317-11.html").atStep(BRING_THE_BOX).open();
        quest.link(BLACKSMITH_KLUTO, "30317-10.html").atStep(BRING_THE_BOX).run(click -> {
            if (hasTheBox(click.player())) {
                rewardInFull(click, "30317-10.html");
            }
        });
        quest.link(BLACKSMITH_KLUTO, "30317-12.html").atStep(BRING_THE_BOX).run(click -> {
            if (hasTheBox(click.player())) {
                rewardByHalf(click, "30317-12.html");
            }
        });
        quest.giveAgain(items, BLACKSMITH_KLUTO, KLUTOS_LETTER, BRING_THE_LETTER);

        quest.talk(BLACKSMITH_PINTER).atStep(BRING_THE_LETTER).run(talk -> {
            if (items.has(talk.player(), KLUTOS_LETTER)) {
                talk.open("30298-01.html");
            } else {
                talk.openNothingHere();
            }
        });
        quest.link(BLACKSMITH_PINTER, "30298-02.html").atStep(BRING_THE_LETTER).open();
        quest.link(BLACKSMITH_PINTER, "30298-03.html").atStep(BRING_THE_LETTER).run(this::promiseToFindTheBox);
        quest.talk(BLACKSMITH_PINTER)
                .atStep(FIND_THE_BOX, RETURN_TO_PINTER)
                .run(talk ->
                        talk.open(items.has(talk.player(), STOLEN_SECRET_BOX) ? "30298-05.html" : "30298-04.html"));
        quest.link(BLACKSMITH_PINTER, "30298-06.html").atStep(RETURN_TO_PINTER).run(this::askForACompensation);
        quest.talk(BLACKSMITH_PINTER).atStep(BRING_THE_BOX).open("30298-07.html");
        quest.giveAgain(items, BLACKSMITH_PINTER, PASS_2ND_CERTIFICATE, BRING_THE_BOX);
        quest.giveAgain(items, BLACKSMITH_PINTER, SECRET_BOX, BRING_THE_BOX);

        quest.kill(VUKU_ORC_FIGHTER)
                .atStep(FIND_THE_BOX, RETURN_TO_PINTER)
                .byKiller()
                .run(this::findTheBox);
    }

    private void registerTheTestOfObi(QuestRegistration quest) {
        quest.talk(RAILROAD_WORKER_OBI).atStep(MEET_OBI).open("32052-01.html");
        quest.link(
                        RAILROAD_WORKER_OBI,
                        "32052-02.html",
                        "32052-03.html",
                        "32052-04.html",
                        "32052-05.html",
                        "32052-06.html")
                .atStep(MEET_OBI)
                .open();
        quest.link(RAILROAD_WORKER_OBI, "32052-07.html")
                .atStep(MEET_OBI)
                .run(click -> goOn(click, TELL_HITCHI, "32052-07.html"));
        quest.talk(RAILROAD_WORKER_OBI).atStep(TELL_HITCHI).open("32052-08.html");
        quest.talk(RAILROAD_WORKER_OBI).atStep(RETURN_TO_OBI).open("32052-09.html");
        quest.link(RAILROAD_WORKER_OBI, "32052-10.html", "32052-11.html", "32052-12.html")
                .atStep(RETURN_TO_OBI)
                .open();
        quest.link(RAILROAD_WORKER_OBI, "32052-13.html")
                .atStep(RETURN_TO_OBI)
                .run(click -> rewardByHalf(click, "32052-13.html"));

        registerHitchi(quest);

        quest.talk(IRON_GATES_LOCKIRIN).atStep(MEET_LOCKIRIN).open("30531-01.html");
        quest.link(IRON_GATES_LOCKIRIN, "30531-02.html", "30531-03.html", "30531-04.html")
                .atStep(MEET_LOCKIRIN)
                .open();
        quest.link(IRON_GATES_LOCKIRIN, "30531-05.html")
                .atStep(MEET_LOCKIRIN)
                .run(click -> rewardByHalf(click, "30531-05.html"));

        quest.talk(WAREHOUSE_KEEPER_RYDEL).atStep(MEET_RYDEL).open("31956-01.html");
        quest.link(WAREHOUSE_KEEPER_RYDEL, "31956-02.html", "31956-03.html")
                .atStep(MEET_RYDEL)
                .open();
        quest.link(WAREHOUSE_KEEPER_RYDEL, "31956-04.html")
                .atStep(MEET_RYDEL)
                .run(click -> rewardByHalf(click, "31956-04.html"));
    }

    private void registerHitchi(QuestRegistration quest) {
        quest.talk(MINERAL_TRADER_HITCHI)
                .atStep(TELL_HITCHI)
                .run(talk -> talk.open(hasRefused(talk.progress()) ? "31963-11.html" : "31963-01.html"));
        for (String page : new String[] {"31963-02.html", "31963-06.html"}) {
            quest.link(MINERAL_TRADER_HITCHI, page).atStep(TELL_HITCHI).run(click -> {
                if (!hasRefused(click.progress())) {
                    click.open(page);
                }
            });
        }
        quest.link(MINERAL_TRADER_HITCHI, "31963-03.html")
                .atStep(TELL_HITCHI)
                .run(click -> answerHitchi(click, MEET_LOCKIRIN, "31963-03.html"));
        quest.link(MINERAL_TRADER_HITCHI, "31963-05.html")
                .atStep(TELL_HITCHI)
                .run(click -> answerHitchi(click, RETURN_TO_OBI, "31963-05.html"));
        quest.link(MINERAL_TRADER_HITCHI, "31963-07.html")
                .atStep(TELL_HITCHI)
                .run(click -> answerHitchi(click, MEET_RYDEL, "31963-07.html"));
        quest.link(MINERAL_TRADER_HITCHI, "31963-09.html").atStep(TELL_HITCHI).run(click -> {
            click.progress().set(REFUSED, 1);
            click.open("31963-09.html");
        });
        quest.link(MINERAL_TRADER_HITCHI, "31963-10.html").atStep(TELL_HITCHI).run(click -> {
            if (hasRefused(click.progress())) {
                rewardByHalf(click, "31963-10.html");
            }
        });
        quest.talk(MINERAL_TRADER_HITCHI).atStep(MEET_LOCKIRIN).open("31963-04.html");
        quest.talk(MINERAL_TRADER_HITCHI).atStep(RETURN_TO_OBI).open("31963-06a.html");
        quest.talk(MINERAL_TRADER_HITCHI).atStep(MEET_RYDEL).open("31963-08.html");
    }

    private String answer(Player player) {
        if (player.getPlayerClass() == PlayerClass.ARTISAN) {
            return "30527-02a.htm";
        }
        if (player.getPlayerClass() != PlayerClass.DWARVEN_FIGHTER) {
            return "30527-02.htm";
        }
        if (player.getLevel() < MIN_LEVEL) {
            return "30527-03.htm";
        }
        return items.has(player, FINAL_PASS_CERTIFICATE) ? "30527-04.htm" : INVITATION;
    }

    private void collectTeeth(QuestKill kill, int tooth, int needed, double chance) {
        final Player player = kill.player();
        if ((items.count(player, tooth) < needed)
                && items.collect(player, kill.npc(), tooth, 1, needed, chance)
                && hasTheTeeth(player)) {
            kill.progress().advanceQuietlyTo(RETURN_TO_SILVERA);
        }
    }

    private void chooseGludio(QuestClick click) {
        if (handInTheTeeth(click.player())) {
            items.give(click.player(), PASS_1ST_CERTIFICATE, 1);
            goOn(click, MEET_KLUTO, "30527-08b.html");
        }
    }

    private void chooseSchuttgart(QuestClick click) {
        if (handInTheTeeth(click.player())) {
            goOn(click, MEET_OBI, "30527-08c.html");
        }
    }

    private boolean handInTheTeeth(Player player) {
        final boolean complete = hasTheTeeth(player);
        if (complete) {
            items.takeAll(player, SILVERYS_RING, BOOGLE_RATMAN_TOOTH, BOOGLE_RATMAN_LEADERS_TOOTH);
        }
        return complete;
    }

    private void takeTheLetter(QuestClick click, String page) {
        items.give(click.player(), KLUTOS_LETTER, 1);
        goOn(click, BRING_THE_LETTER, page);
    }

    private void promiseToFindTheBox(QuestClick click) {
        if (items.take(click.player(), KLUTOS_LETTER, 1)) {
            items.give(click.player(), FOOTPRINT_OF_THIEF, 1);
            goOn(click, FIND_THE_BOX, "30298-03.html");
        }
    }

    private void findTheBox(QuestKill kill) {
        if (!items.has(kill.player(), STOLEN_SECRET_BOX)
                && items.collect(kill.player(), kill.npc(), STOLEN_SECRET_BOX, 1, 1, 0.2)) {
            kill.progress().advanceQuietlyTo(RETURN_TO_PINTER);
        }
    }

    private void askForACompensation(QuestClick click) {
        final Player player = click.player();
        if (items.take(player, STOLEN_SECRET_BOX, 1)) {
            items.takeAll(player, FOOTPRINT_OF_THIEF);
            items.give(player, PASS_2ND_CERTIFICATE, 1);
            items.give(player, SECRET_BOX, 1);
            goOn(click, BRING_THE_BOX, "30298-06.html");
        }
    }

    /** Only the first answer counts. */
    private static void answerHitchi(QuestClick click, int nextStep, String page) {
        if (!hasRefused(click.progress())) {
            goOn(click, nextStep, page);
        }
    }

    private static void goOn(QuestClick click, int nextStep, String page) {
        click.progress().advanceTo(nextStep);
        click.open(page);
    }

    /** For who keeps the secret of Pinter. */
    private void rewardInFull(QuestClick click, String page) {
        final Player player = click.player();
        items.rewardAdena(player, 163800);
        if (player.getLevel() >= 20) {
            quests.rewardExperience(player, 320534, 23452);
        } else if (player.getLevel() == 19) {
            quests.rewardExperience(player, 456128, 30150);
        } else {
            quests.rewardExperience(player, 591724, 36848);
        }
        pass(click, page);
    }

    private void rewardByHalf(QuestClick click, String page) {
        final Player player = click.player();
        items.rewardAdena(player, 81900);
        if (player.getLevel() >= 20) {
            quests.rewardExperience(player, 160267, 11726);
        } else if (player.getLevel() == 19) {
            quests.rewardExperience(player, 228064, 15075);
        } else {
            quests.rewardExperience(player, 295862, 18424);
        }
        pass(click, page);
    }

    private void pass(QuestClick click, String page) {
        items.give(click.player(), FINAL_PASS_CERTIFICATE, 1);
        click.progress().finish();
        quests.celebrate(click.player());
        click.open(page);
    }

    private boolean hasTheTeeth(Player player) {
        return (items.count(player, BOOGLE_RATMAN_TOOTH) >= TEETH)
                && (items.count(player, BOOGLE_RATMAN_LEADERS_TOOTH) >= TEETH_OF_THE_LEADERS);
    }

    private boolean hasTheBox(Player player) {
        return items.hasAll(player, PASS_2ND_CERTIFICATE, SECRET_BOX);
    }

    private static boolean hasRefused(QuestProgress progress) {
        return progress.get(REFUSED) > 0;
    }
}
