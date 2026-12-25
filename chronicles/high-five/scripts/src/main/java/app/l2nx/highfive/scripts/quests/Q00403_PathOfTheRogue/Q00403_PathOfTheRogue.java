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
package app.l2nx.highfive.scripts.quests.Q00403_PathOfTheRogue;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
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
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Path Of The Rogue (403)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00403_PathOfTheRogue implements Script {
    // NPCs
    private static final int CAPTAIN_BEZIQUE = 30379;
    private static final int NETI = 30425;

    // Items
    private static final int BEZIQUES_LETTER = 1180;
    private static final int NETIS_BOW = 1181;
    private static final int NETIS_DAGGER = 1182;
    private static final int SPARTOIS_BONES = 1183;
    private static final int HORSESHOE_OF_LIGHT = 1184;
    private static final int MOST_WANTED_LIST = 1185;
    private static final int STOLEN_JEWELRY = 1186;
    private static final int STOLEN_TOMES = 1187;
    private static final int STOLEN_RING = 1188;
    private static final int STOLEN_NECKLACE = 1189;
    private static final int[] STOLEN_ITEMS = {STOLEN_JEWELRY, STOLEN_TOMES, STOLEN_RING, STOLEN_NECKLACE};

    // Reward
    private static final int BEZIQUES_RECOMMENDATION = 1190;

    // Monsters
    private static final int CATS_EYE_BANDIT = 27038;
    private static final Map<Integer, Double> CHANCES_OF_BONES = Map.of(
            20035, 0.2, // Tracker Skeleton
            20042, 0.3, // Tracker Skeleton Leader
            20045, 0.2, // Skeleton Scout
            20051, 0.2, // Skeleton Bowman
            20054, 0.8, // Ruin Spartoi
            20060, 0.8); // Raging Spartoi

    // Misc
    private static final int MIN_LEVEL = 18;
    private static final int BONES = 10;

    /** The page that leads to the errand. */
    private static final String INVITATION = "30379-05.htm";

    // Steps
    private static final int MEET_NETI = 1;
    private static final int COLLECT_BONES = 2;
    private static final int RETURN_TO_NETI = 3;
    private static final int SHOW_THE_HORSESHOE = 4;
    private static final int CATCH_THE_BANDITS = 5;
    private static final int RETURN_TO_BEZIQUE = 6;

    private final Quests quests;
    private final Items items;
    private final Speech speech;
    private final ScriptState<LoneFight> fights = ScriptState.of(LoneFight.class, LoneFight::new);

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 403)
                .items(
                        BEZIQUES_LETTER,
                        NETIS_BOW,
                        NETIS_DAGGER,
                        SPARTOIS_BONES,
                        HORSESHOE_OF_LIGHT,
                        MOST_WANTED_LIST,
                        STOLEN_JEWELRY,
                        STOLEN_TOMES,
                        STOLEN_RING,
                        STOLEN_NECKLACE);

        registerBezique(quest);
        registerNeti(quest);

        CHANCES_OF_BONES.forEach((skeleton, chance) -> {
            on.npc(skeleton).attack(this::strike);
            quest.kill(skeleton)
                    .atStep(COLLECT_BONES, RETURN_TO_NETI)
                    .byKiller()
                    .run(kill -> collectBones(kill, chance));
        });
        on.npc(CATS_EYE_BANDIT).attack(hit -> {
            if (strike(hit)) {
                speech.say(hit.npc(), NpcStringId.YOU_CHILDISH_FOOL_DO_YOU_THINK_YOU_CAN_CATCH_ME);
            }
        });
        quest.kill(CATS_EYE_BANDIT)
                .atStep(CATCH_THE_BANDITS, RETURN_TO_BEZIQUE)
                .byKiller()
                .run(this::recoverAStolenThing);
    }

    private void registerBezique(QuestRegistration quest) {
        quest.start(CAPTAIN_BEZIQUE)
                .offer("30379-01.htm")
                .link("ACCEPT", this::answer)
                .requires(click -> INVITATION.equals(answer(click.player())), "30379-02.htm")
                .accept("30379-06.htm", click -> {
                    items.give(click.player(), BEZIQUES_LETTER, 1);
                    click.open("30379-06.htm");
                });
        quest.talkAfterwards(CAPTAIN_BEZIQUE, player -> items.has(player, BEZIQUES_RECOMMENDATION))
                .open("30379-04.htm");
        quest.talk(CAPTAIN_BEZIQUE).atStep(MEET_NETI).open("30379-07.html");
        quest.giveAgain(items, CAPTAIN_BEZIQUE, BEZIQUES_LETTER, MEET_NETI);
        quest.talk(CAPTAIN_BEZIQUE).atStep(COLLECT_BONES, RETURN_TO_NETI).open("30379-10.html");
        quest.talk(CAPTAIN_BEZIQUE).atStep(SHOW_THE_HORSESHOE).run(this::lookAtTheHorseshoe);
        quest.talk(CAPTAIN_BEZIQUE).atStep(CATCH_THE_BANDITS, RETURN_TO_BEZIQUE).run(talk -> {
            if (items.hasAll(talk.player(), STOLEN_ITEMS)) {
                reward(talk);
            } else {
                talk.open("30379-11.html");
            }
        });
    }

    private void registerNeti(QuestRegistration quest) {
        quest.talk(NETI).atStep(MEET_NETI).run(talk -> {
            if (items.has(talk.player(), BEZIQUES_LETTER)) {
                talk.open("30425-01.html");
            } else {
                talk.openNothingHere();
            }
        });
        quest.link(NETI, "30425-02.html", "30425-03.html", "30425-04.html")
                .atStep(MEET_NETI)
                .open();
        quest.link(NETI, "30425-05.html").atStep(MEET_NETI).run(this::receiveTheWeapons);
        quest.talk(NETI).atStep(COLLECT_BONES, RETURN_TO_NETI).run(this::countTheBones);
        quest.talk(NETI)
                .atStep(SHOW_THE_HORSESHOE, CATCH_THE_BANDITS, RETURN_TO_BEZIQUE)
                .run(talk -> {
                    giveMissingWeapons(talk.player());
                    talk.open("30425-08.html");
                });
        quest.giveAgain(items, NETI, HORSESHOE_OF_LIGHT, SHOW_THE_HORSESHOE);
    }

    private String answer(Player player) {
        if (player.getPlayerClass() == PlayerClass.ROGUE) {
            return "30379-02a.htm";
        }
        if (player.getPlayerClass() != PlayerClass.FIGHTER) {
            return "30379-02.htm";
        }
        if (player.getLevel() < MIN_LEVEL) {
            return "30379-03.htm";
        }
        return items.has(player, BEZIQUES_RECOMMENDATION) ? "30379-04.htm" : INVITATION;
    }

    private void receiveTheWeapons(QuestClick click) {
        if (!items.take(click.player(), BEZIQUES_LETTER, 1)) {
            click.openNothingHere();
            return;
        }

        giveMissingWeapons(click.player());
        click.progress().advanceTo(COLLECT_BONES);
        click.open("30425-05.html");
    }

    /**
     * Without them nothing more is to be won. No quest items in the data, so that giveAgain does not take them; nobody can trade or sell
     * them, though.
     */
    private void giveMissingWeapons(Player player) {
        for (int weapon : new int[] {NETIS_BOW, NETIS_DAGGER}) {
            if (!items.owns(player, weapon)) {
                items.give(player, weapon, 1);
            }
        }
    }

    private void countTheBones(QuestTalk talk) {
        giveMissingWeapons(talk.player());
        switch (items.exchange(talk.player(), Items.item(SPARTOIS_BONES, BONES), Items.item(HORSESHOE_OF_LIGHT, 1))) {
            case DONE -> {
                talk.progress().advanceTo(SHOW_THE_HORSESHOE);
                talk.open("30425-07.html");
            }
            case NOT_ENOUGH -> talk.open("30425-06.html");
            case REFUSED -> {}
        }
    }

    private void lookAtTheHorseshoe(QuestTalk talk) {
        switch (items.exchange(talk.player(), Items.item(HORSESHOE_OF_LIGHT, 1), Items.item(MOST_WANTED_LIST, 1))) {
            case DONE -> {
                talk.progress().advanceTo(CATCH_THE_BANDITS);
                talk.open("30379-08.html");
            }
            case NOT_ENOUGH -> talk.openNothingHere();
            case REFUSED -> {}
        }
    }

    /** @return whether a fight has begun as Neti wants it */
    private boolean strike(Attack hit) {
        if (!quests.of(hit.player(), getClass()).isStarted()) {
            return false;
        }

        final Weapon weapon = hit.player().getActiveWeaponItem();
        final boolean fair = (weapon != null) && ((weapon.getId() == NETIS_BOW) || (weapon.getId() == NETIS_DAGGER));
        return fights.of(hit.npc()).strike(hit.player(), fair) && fair;
    }

    private void collectBones(QuestKill kill, double chance) {
        if (fights.of(kill.npc()).isWonBy(kill.player())
                && items.collect(kill.player(), kill.npc(), SPARTOIS_BONES, 1, BONES, chance)) {
            kill.progress().advanceQuietlyTo(RETURN_TO_NETI);
        }
    }

    private void recoverAStolenThing(QuestKill kill) {
        final Player player = kill.player();
        if (!fights.of(kill.npc()).isWonBy(player)) {
            return;
        }

        speech.say(kill.npc(), NpcStringId.I_MUST_DO_SOMETHING_ABOUT_THIS_SHAMEFUL_INCIDENT);
        final int stolen = STOLEN_ITEMS[ClockBridge.random().nextInt(STOLEN_ITEMS.length)];
        if (items.has(player, stolen)) {
            return;
        }

        items.give(player, stolen, 1);
        if (items.hasAll(player, STOLEN_ITEMS)) {
            kill.progress().advanceTo(RETURN_TO_BEZIQUE);
        } else {
            quests.playFound(player);
        }
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        items.rewardAdena(player, 163_800);
        items.give(player, BEZIQUES_RECOMMENDATION, 1);
        if (player.getLevel() >= 20) {
            quests.rewardExperience(player, 320_534, 20_232);
        } else if (player.getLevel() == 19) {
            quests.rewardExperience(player, 456_128, 26_930);
        } else {
            quests.rewardExperience(player, 591_724, 33_628);
        }
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("30379-09.html");
    }
}
