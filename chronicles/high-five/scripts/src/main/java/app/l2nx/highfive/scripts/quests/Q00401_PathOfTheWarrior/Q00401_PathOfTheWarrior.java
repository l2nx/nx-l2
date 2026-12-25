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
package app.l2nx.highfive.scripts.quests.Q00401_PathOfTheWarrior;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.scripts.quests.LoneFight;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Path Of The Warrior (401)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00401_PathOfTheWarrior implements Script {
    // NPCs
    private static final int MASTER_AURON = 30010;
    private static final int TRADER_SIMPLON = 30253;

    // Items
    private static final int AURONS_LETTER = 1138;
    private static final int WARRIOR_GUILD_MARK = 1139;
    private static final int RUSTED_BRONZE_SWORD1 = 1140;
    private static final int RUSTED_BRONZE_SWORD2 = 1141;
    private static final int RUSTED_BRONZE_SWORD3 = 1142;
    private static final int SIMPLONS_LETTER = 1143;
    private static final int VENOMOUS_SPIDERS_LEG = 1144;

    // Reward
    private static final int MEDALLION_OF_WARRIOR = 1145;

    // Monsters
    private static final int TRACKER_SKELETON = 20035;
    private static final int VENOMOUS_SPIDERS = 20038;
    private static final int TRACKER_SKELETON_LIDER = 20042;
    private static final int ARACHNID_TRACKER = 20043;

    // Misc
    private static final int MIN_LEVEL = 18;
    private static final int SWORDS = 10;
    private static final int LEGS = 20;

    /** The page that leads to the test. */
    private static final String INVITATION = "30010-05.htm";

    // Steps
    private static final int MEET_SIMPLON = 1;
    private static final int COLLECT_THE_SWORDS = 2;
    private static final int RETURN_TO_SIMPLON = 3;
    private static final int SHOW_THE_SWORD = 4;
    private static final int HUNT_THE_SPIDERS = 5;
    private static final int RETURN_TO_AURON = 6;

    private final Quests quests;
    private final Items items;
    private final ScriptState<LoneFight> fights = ScriptState.of(LoneFight.class, LoneFight::new);

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 401)
                .items(
                        AURONS_LETTER,
                        WARRIOR_GUILD_MARK,
                        RUSTED_BRONZE_SWORD1,
                        RUSTED_BRONZE_SWORD2,
                        RUSTED_BRONZE_SWORD3,
                        SIMPLONS_LETTER,
                        VENOMOUS_SPIDERS_LEG);

        registerAuron(quest);
        registerSimplon(quest);
        quest.kill(TRACKER_SKELETON, TRACKER_SKELETON_LIDER)
                .atStep(COLLECT_THE_SWORDS, RETURN_TO_SIMPLON)
                .byKiller()
                .run(this::collectASword);

        on.npc(VENOMOUS_SPIDERS, ARACHNID_TRACKER).attack(this::strike);
        quest.kill(VENOMOUS_SPIDERS, ARACHNID_TRACKER)
                .atStep(HUNT_THE_SPIDERS, RETURN_TO_AURON)
                .byKiller()
                .run(this::collectALeg);
    }

    private void registerAuron(QuestRegistration quest) {
        quest.start(MASTER_AURON)
                .offer("30010-01.htm")
                .link("ACCEPT", this::answer)
                .requires(click -> INVITATION.equals(answer(click.player())), "30010-03.htm")
                .accept("30010-06.htm", click -> {
                    items.give(click.player(), AURONS_LETTER, 1);
                    click.open("30010-06.htm");
                });
        quest.talkAfterwards(MASTER_AURON, player -> items.has(player, MEDALLION_OF_WARRIOR))
                .open("30010-04.htm");
        quest.talk(MASTER_AURON).atStep(MEET_SIMPLON).open("30010-07.html");
        quest.giveAgain(items, MASTER_AURON, AURONS_LETTER, MEET_SIMPLON);
        quest.talk(MASTER_AURON).atStep(COLLECT_THE_SWORDS, RETURN_TO_SIMPLON).open("30010-08.html");
        quest.talk(MASTER_AURON).atStep(SHOW_THE_SWORD).run(talk -> {
            if (items.hasAll(talk.player(), SIMPLONS_LETTER, RUSTED_BRONZE_SWORD2)) {
                talk.open("30010-09.html");
            } else {
                talk.openNothingHere();
            }
        });
        quest.link(MASTER_AURON, "30010-10.html").atStep(SHOW_THE_SWORD).open();
        quest.link(MASTER_AURON, "30010-11.html").atStep(SHOW_THE_SWORD).run(this::blessTheSword);
        quest.talk(MASTER_AURON).atStep(HUNT_THE_SPIDERS, RETURN_TO_AURON).run(this::countTheLegs);
    }

    private void registerSimplon(QuestRegistration quest) {
        quest.talk(TRADER_SIMPLON).atStep(MEET_SIMPLON).run(talk -> {
            if (items.has(talk.player(), AURONS_LETTER)) {
                talk.open("30253-01.html");
            } else {
                talk.openNothingHere();
            }
        });
        quest.link(TRADER_SIMPLON, "30253-02.html").atStep(MEET_SIMPLON).run(this::handOverTheLetter);
        quest.talk(TRADER_SIMPLON).atStep(COLLECT_THE_SWORDS, RETURN_TO_SIMPLON).run(this::countTheSwords);
        quest.talk(TRADER_SIMPLON).atStep(SHOW_THE_SWORD).open("30253-06.html");
        quest.giveAgain(items, TRADER_SIMPLON, RUSTED_BRONZE_SWORD2, SHOW_THE_SWORD);
        quest.giveAgain(items, TRADER_SIMPLON, SIMPLONS_LETTER, SHOW_THE_SWORD);
    }

    private String answer(Player player) {
        if (player.getPlayerClass() == PlayerClass.WARRIOR) {
            return "30010-02a.htm";
        }
        if (player.getPlayerClass() != PlayerClass.FIGHTER) {
            return "30010-03.htm";
        }
        if (player.getLevel() < MIN_LEVEL) {
            return "30010-02.htm";
        }
        return items.has(player, MEDALLION_OF_WARRIOR) ? "30010-04.htm" : INVITATION;
    }

    private void handOverTheLetter(QuestClick click) {
        switch (items.exchange(click.player(), Items.item(AURONS_LETTER, 1), Items.item(WARRIOR_GUILD_MARK, 1))) {
            case DONE -> {
                click.progress().advanceTo(COLLECT_THE_SWORDS);
                click.open("30253-02.html");
            }
            case NOT_ENOUGH -> click.openNothingHere();
            case REFUSED -> {}
        }
    }

    private void collectASword(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), RUSTED_BRONZE_SWORD1, 1, SWORDS, 0.4)) {
            kill.progress().advanceQuietlyTo(RETURN_TO_SIMPLON);
        }
    }

    private void countTheSwords(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.has(player, RUSTED_BRONZE_SWORD1)) {
            talk.open("30253-03.html");
            return;
        }

        switch (items.exchange(
                player,
                List.of(Items.item(RUSTED_BRONZE_SWORD1, SWORDS)),
                List.of(Items.item(RUSTED_BRONZE_SWORD2, 1), Items.item(SIMPLONS_LETTER, 1)))) {
            case DONE -> {
                items.takeAll(player, WARRIOR_GUILD_MARK);
                talk.progress().advanceTo(SHOW_THE_SWORD);
                talk.open("30253-05.html");
            }
            case NOT_ENOUGH -> talk.open("30253-04.html");
            case REFUSED -> {}
        }
    }

    private void blessTheSword(QuestClick click) {
        switch (items.exchange(
                click.player(),
                List.of(Items.item(SIMPLONS_LETTER, 1), Items.item(RUSTED_BRONZE_SWORD2, 1)),
                List.of(Items.item(RUSTED_BRONZE_SWORD3, 1)))) {
            case DONE -> {
                click.progress().advanceTo(HUNT_THE_SPIDERS);
                click.open("30010-11.html");
            }
            case NOT_ENOUGH -> click.openNothingHere();
            case REFUSED -> {}
        }
    }

    private void strike(Attack hit) {
        if (quests.of(hit.player(), getClass()).isStarted()) {
            final Weapon weapon = hit.player().getActiveWeaponItem();
            fights.of(hit.npc()).strike(hit.player(), (weapon != null) && (weapon.getId() == RUSTED_BRONZE_SWORD3));
        }
    }

    private void collectALeg(QuestKill kill) {
        if (fights.of(kill.npc()).isWonBy(kill.player())
                && items.collect(kill.player(), kill.npc(), VENOMOUS_SPIDERS_LEG, 1, LEGS)) {
            kill.progress().advanceQuietlyTo(RETURN_TO_AURON);
        }
    }

    private void countTheLegs(QuestTalk talk) {
        final Player player = talk.player();
        if (items.count(player, VENOMOUS_SPIDERS_LEG) >= LEGS) {
            reward(talk);
            return;
        }

        // The spiders fall to this sword alone. No quest item in the data, so that giveAgain does not take it; nobody
        // can trade or sell it, though.
        if (!items.owns(player, RUSTED_BRONZE_SWORD3)) {
            items.give(player, RUSTED_BRONZE_SWORD3, 1);
        }
        talk.open("30010-12.html");
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        items.rewardAdena(player, 163_800);
        items.give(player, MEDALLION_OF_WARRIOR, 1);
        if (player.getLevel() >= 20) {
            quests.rewardExperience(player, 320_534, 21_012);
        } else if (player.getLevel() == 19) {
            quests.rewardExperience(player, 456_128, 27_710);
        } else {
            quests.rewardExperience(player, 160_267, 34_408);
        }
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("30010-13.html");
    }
}
