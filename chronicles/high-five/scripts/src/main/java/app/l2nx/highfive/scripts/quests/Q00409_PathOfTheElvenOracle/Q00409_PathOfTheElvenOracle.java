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
package app.l2nx.highfive.scripts.quests.Q00409_PathOfTheElvenOracle;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.Location;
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
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.spawn.Spawns;
import lombok.RequiredArgsConstructor;

/**
 * Path of the Elven Oracle (409)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00409_PathOfTheElvenOracle implements Script {
    // NPCs
    private static final int PRIEST_MANUEL = 30293;
    private static final int ALLANA = 30424;
    private static final int PERRIN = 30428;

    // Items
    private static final int CRYSTAL_MEDALLION = 1231;
    private static final int SWINDLERS_MONEY = 1232;
    private static final int ALLANA_OF_DAIRY = 1233;
    private static final int LIZARD_CAPTAIN_ORDER = 1234;
    private static final int HALF_OF_DAIRY = 1236;
    private static final int TAMIL_NECKLACE = 1275;

    // Reward
    private static final int LEAF_OF_ORACLE = 1235;

    // Misc
    private static final int MIN_LEVEL = 18;

    // Quest Monster
    private static final int LIZARDMAN_WARRIOR = 27032;
    private static final int LIZARDMAN_SCOUT = 27033;
    private static final int LIZARDMAN_SOLDIER = 27034;
    private static final int[] LIZARDMEN = {LIZARDMAN_WARRIOR, LIZARDMAN_SCOUT, LIZARDMAN_SOLDIER};
    private static final int TAMIL = 27035;

    private static final int MEET_ALLANA = 1;
    private static final int FIGHT_FOR_ALLANA = 2;
    private static final int SHOW_THE_ORDER = 3;
    private static final int MEET_PERRIN = 4;
    private static final int SHOW_THE_NECKLACE = 5;
    private static final int BRING_THE_MONEY = 6;
    private static final int RETURN_TO_MANUEL = 7;
    private static final int TRY_AGAIN = 8;
    private static final int RETURN = 9;

    /** The monsters came once; who did not get their item has to ask for them again. */
    private static final QuestCounter LIZARDMEN_CAME = QuestCounter.named("lizardmenCame");

    private static final QuestCounter TAMIL_CAME = QuestCounter.named("tamilCame");

    private final ScriptState<Fight> fights = ScriptState.of(Fight.class, Fight::new);

    /** Only who fights alone gets the item. */
    private static final class Fight {
        private int fighter;
        private boolean helped;
    }

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final NpcAi ai;
    private final Speech speech;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 409)
                .items(
                        CRYSTAL_MEDALLION,
                        SWINDLERS_MONEY,
                        ALLANA_OF_DAIRY,
                        LIZARD_CAPTAIN_ORDER,
                        HALF_OF_DAIRY,
                        TAMIL_NECKLACE);

        quest.start(PRIEST_MANUEL)
                .requires(player -> !items.has(player, LEAF_OF_ORACLE), "30293-04.htm")
                .offer("30293-01.htm")
                .requires(click -> click.player().getPlayerClass() != PlayerClass.ORACLE, "30293-02a.htm")
                .requires(click -> click.player().getPlayerClass() == PlayerClass.ELVEN_MAGE, "30293-02.htm")
                .requires(click -> click.player().getLevel() >= MIN_LEVEL, "30293-03.htm")
                .accept("ACCEPT", this::begin);
        quest.talk(PRIEST_MANUEL)
                .atStep(MEET_ALLANA, FIGHT_FOR_ALLANA, RETURN_TO_MANUEL, TRY_AGAIN)
                .run(this::encourage);
        quest.talk(PRIEST_MANUEL)
                .atStep(SHOW_THE_ORDER, MEET_PERRIN, SHOW_THE_NECKLACE, BRING_THE_MONEY)
                .open("30293-07.html");
        quest.talk(PRIEST_MANUEL).atStep(RETURN).run(this::reward);

        quest.talkAfterwards(PRIEST_MANUEL, player -> items.has(player, LEAF_OF_ORACLE))
                .open("30293-04.htm");

        quest.talk(ALLANA)
                .atStep(MEET_ALLANA, FIGHT_FOR_ALLANA, RETURN_TO_MANUEL, TRY_AGAIN)
                .run(this::askForHelp);
        quest.link(ALLANA, "30424-07.html", "30424-08.html", "30424-09.html")
                .atStep(FIGHT_FOR_ALLANA)
                .open();
        quest.link(ALLANA, "replay_1").atStep(FIGHT_FOR_ALLANA).run(this::callTheLizardmen);
        quest.talk(ALLANA).atStep(SHOW_THE_ORDER).run(this::handOverHalfOfTheDiary);
        quest.talk(ALLANA).atStep(MEET_PERRIN).run(this::sendToPerrin);
        quest.talk(ALLANA).atStep(SHOW_THE_NECKLACE).open("30424-03.html");
        quest.talk(ALLANA).atStep(BRING_THE_MONEY).run(this::handOverTheDiary);
        quest.talk(ALLANA).atStep(RETURN).open("30424-05.html");

        quest.talk(PERRIN)
                .atStep(MEET_PERRIN)
                .run(talk -> talk.open(talk.progress().get(TAMIL_CAME) > 0 ? "30428-06.html" : "30428-01.html"));
        quest.link(PERRIN, "30428-02.html", "30428-03.html").atStep(MEET_PERRIN).open();
        quest.link(PERRIN, "replay_2").atStep(MEET_PERRIN).run(this::callTamil);
        quest.talk(PERRIN).atStep(SHOW_THE_NECKLACE).run(this::payForTheNecklace);
        quest.talk(PERRIN).atStep(BRING_THE_MONEY).open("30428-05.html");

        on.npc(LIZARDMEN).attack(hit -> struck(hit, NpcStringId.THE_SACRED_FLAME_IS_OURS));
        on.npc(TAMIL).attack(hit -> struck(hit, NpcStringId.AS_YOU_WISH_MASTER));
        quest.kill(LIZARDMEN)
                .atStep(FIGHT_FOR_ALLANA, RETURN_TO_MANUEL, TRY_AGAIN)
                .byKiller()
                .run(this::giveTheOrder);
        quest.kill(TAMIL)
                .atStep(MEET_PERRIN)
                .byKiller()
                .run(kill -> giveToALoneFighter(kill, TAMIL_NECKLACE, SHOW_THE_NECKLACE));
    }

    private void begin(QuestClick click) {
        items.give(click.player(), CRYSTAL_MEDALLION, 1);
        click.open("30293-05.htm");
    }

    private void encourage(QuestTalk talk) {
        final QuestProgress progress = talk.progress();
        if (progress.get(LIZARDMEN_CAME) > 0) {
            progress.set(LIZARDMEN_CAME, 0);
            progress.advanceQuietlyTo(TRY_AGAIN);
            talk.open("30293-09.html");
        } else {
            talk.open("30293-06.html");
        }
    }

    private void askForHelp(QuestTalk talk) {
        if (talk.progress().get(LIZARDMEN_CAME) > 0) {
            if (!talk.progress().isAtStep(RETURN_TO_MANUEL)) {
                talk.progress().advanceTo(RETURN_TO_MANUEL);
            }
            talk.open("30424-05.html");
        } else {
            talk.progress().advanceTo(FIGHT_FOR_ALLANA);
            talk.open("30424-01.html");
        }
    }

    private void callTheLizardmen(QuestClick click) {
        if (click.progress().get(LIZARDMEN_CAME) == 0) {
            click.progress().set(LIZARDMEN_CAME, 1);
            final Location place = click.npc().getLocation();
            for (int lizardman : LIZARDMEN) {
                ai.attack(spawns.spawnNear(lizardman, place), click.player());
            }
        }
    }

    private void callTamil(QuestClick click) {
        if (click.progress().get(TAMIL_CAME) == 0) {
            click.progress().set(TAMIL_CAME, 1);
            ai.attack(spawns.summonNear(TAMIL, click.npc().getLocation()), click.player());
        }
    }

    private void struck(Attack hit, NpcStringId greeting) {
        if (!quests.of(hit.player(), getClass()).isStarted()) {
            return;
        }

        final Fight fight = fights.of(hit.npc());
        if (fight.fighter == 0) {
            fight.fighter = hit.player().getObjectId();
            speech.say(hit.npc(), greeting);
        } else if (fight.fighter != hit.player().getObjectId()) {
            fight.helped = true;
        }
    }

    private void giveTheOrder(QuestKill kill) {
        if (giveToALoneFighter(kill, LIZARD_CAPTAIN_ORDER, SHOW_THE_ORDER)
                && (kill.npc().getId() == LIZARDMAN_WARRIOR)) {
            speech.say(kill.npc(), NpcStringId.ARRGHH_WE_SHALL_NEVER_SURRENDER);
        }
    }

    private boolean giveToALoneFighter(QuestKill kill, int item, int nextStep) {
        final Fight fight = fights.of(kill.npc());
        if ((fight.fighter == 0) || fight.helped) {
            return false;
        }

        items.give(kill.player(), item, 1);
        kill.progress().advanceTo(nextStep);
        return true;
    }

    private void handOverHalfOfTheDiary(QuestTalk talk) {
        items.give(talk.player(), HALF_OF_DAIRY, 1);
        talk.progress().advanceTo(MEET_PERRIN);
        talk.open("30424-02.html");
    }

    private void sendToPerrin(QuestTalk talk) {
        if (talk.progress().get(TAMIL_CAME) > 0) {
            talk.progress().set(TAMIL_CAME, 0);
            quests.playMilestone(talk.player());
            talk.open("30424-06.html");
        } else {
            talk.open("30424-03.html");
        }
    }

    private void payForTheNecklace(QuestTalk talk) {
        if (items.exchange(talk.player(), Items.item(TAMIL_NECKLACE, 1), Items.item(SWINDLERS_MONEY, 1))
                .isDone()) {
            talk.progress().advanceTo(BRING_THE_MONEY);
            talk.open("30428-04.html");
        }
    }

    private void handOverTheDiary(QuestTalk talk) {
        if (items.exchange(talk.player(), Items.item(HALF_OF_DAIRY, 1), Items.item(ALLANA_OF_DAIRY, 1))
                .isDone()) {
            talk.progress().advanceTo(RETURN);
            talk.open("30424-04.html");
        }
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        items.rewardAdena(player, 163800);
        items.give(player, LEAF_OF_ORACLE, 1);
        if (player.getLevel() >= 20) {
            quests.rewardExperience(player, 320534, 20392);
        } else if (player.getLevel() == 19) {
            quests.rewardExperience(player, 456128, 27090);
        } else {
            quests.rewardExperience(player, 591724, 33788);
        }
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("30293-08.html");
    }
}
