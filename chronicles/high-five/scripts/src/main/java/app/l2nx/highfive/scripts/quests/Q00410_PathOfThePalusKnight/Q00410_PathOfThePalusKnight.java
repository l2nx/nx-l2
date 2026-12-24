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
package app.l2nx.highfive.scripts.quests.Q00410_PathOfThePalusKnight;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Path Of The Palus Knight (410)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00410_PathOfThePalusKnight implements Script {
    // NPCs
    private static final int MASTER_VIRGIL = 30329;
    private static final int KALINTA = 30422;

    // Items
    private static final int PALLUS_TALISMAN = 1237;
    private static final int LYCANTHROPE_SKULL = 1238;
    private static final int VIRGILS_LETTER = 1239;
    private static final int MORTE_TALISMAN = 1240;
    private static final int VENOMOUS_SPIDERS_CARAPACE = 1241;
    private static final int ARACHNID_TRACKER_SILK = 1242;
    private static final int COFFIN_OF_ETERNAL_REST = 1243;

    // Reward
    private static final int GAZE_OF_ABYSS = 1244;

    // Monster
    private static final int VENOMOUS_SPIDER = 20038;
    private static final int ARACHNID_TRACKER = 20043;
    private static final int LYCANTHROPE = 20049;

    // Misc
    private static final int MIN_LEVEL = 18;
    private static final int SKULLS = 13;
    private static final int CARAPACES = 1;
    private static final int SILKS = 5;
    private static final String INVITATION = "30329-05.htm";

    private static final int HUNT_LYCANTHROPES = 1;
    private static final int BRING_THE_SKULLS = 2;
    private static final int MEET_KALINTA = 3;
    private static final int COLLECT_MATERIALS = 4;
    private static final int BRING_THE_MATERIALS = 5;
    private static final int RETURN = 6;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 410)
                .items(
                        PALLUS_TALISMAN,
                        LYCANTHROPE_SKULL,
                        VIRGILS_LETTER,
                        MORTE_TALISMAN,
                        VENOMOUS_SPIDERS_CARAPACE,
                        ARACHNID_TRACKER_SILK,
                        COFFIN_OF_ETERNAL_REST);

        quest.start(MASTER_VIRGIL)
                .offer("30329-01.htm")
                .link("ACCEPT", this::answer)
                .requires(click -> INVITATION.equals(answer(click.player())), "30329-03.htm")
                .accept("30329-06.htm", this::begin);
        quest.talkAfterwards(MASTER_VIRGIL, player -> items.has(player, GAZE_OF_ABYSS))
                .open("30329-04.htm");
        quest.talk(MASTER_VIRGIL).atStep(HUNT_LYCANTHROPES, BRING_THE_SKULLS).run(this::countTheSkulls);
        quest.link(MASTER_VIRGIL, "30329-10.html")
                .atStep(HUNT_LYCANTHROPES, BRING_THE_SKULLS)
                .run(this::handOverTheSkulls);
        quest.talk(MASTER_VIRGIL)
                .atStep(MEET_KALINTA, COLLECT_MATERIALS, BRING_THE_MATERIALS)
                .open("30329-12.html");
        quest.talk(MASTER_VIRGIL).atStep(RETURN).run(this::reward);

        quest.talk(KALINTA).atStep(MEET_KALINTA).open("30422-01.html");
        quest.link(KALINTA, "30422-02.html").atStep(MEET_KALINTA).run(this::handOverTheLetter);
        quest.talk(KALINTA).atStep(COLLECT_MATERIALS, BRING_THE_MATERIALS).run(this::showMaterials);
        quest.link(KALINTA, "30422-06.html")
                .atStep(COLLECT_MATERIALS, BRING_THE_MATERIALS)
                .run(this::handOverTheMaterials);
        quest.talk(KALINTA).atStep(RETURN).open("30422-06.html");

        quest.kill(LYCANTHROPE)
                .atStep(HUNT_LYCANTHROPES, BRING_THE_SKULLS)
                .byKiller()
                .run(this::collectASkull);
        quest.kill(VENOMOUS_SPIDER)
                .atStep(COLLECT_MATERIALS, BRING_THE_MATERIALS)
                .byKiller()
                .run(kill -> collectMaterial(kill, VENOMOUS_SPIDERS_CARAPACE, CARAPACES));
        quest.kill(ARACHNID_TRACKER)
                .atStep(COLLECT_MATERIALS, BRING_THE_MATERIALS)
                .byKiller()
                .run(kill -> collectMaterial(kill, ARACHNID_TRACKER_SILK, SILKS));
    }

    private String answer(Player player) {
        if (player.getPlayerClass() == PlayerClass.PALUS_KNIGHT) {
            return "30329-02a.htm";
        }
        if (player.getPlayerClass() != PlayerClass.DARK_FIGHTER) {
            return "30329-03.htm";
        }
        if (player.getLevel() < MIN_LEVEL) {
            return "30329-02.htm";
        }
        return items.has(player, GAZE_OF_ABYSS) ? "30329-04.htm" : INVITATION;
    }

    private void begin(QuestClick click) {
        items.give(click.player(), PALLUS_TALISMAN, 1);
        click.open("30329-06.htm");
    }

    private void collectASkull(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), LYCANTHROPE_SKULL, 1, SKULLS)) {
            kill.progress().advanceQuietlyTo(BRING_THE_SKULLS);
        }
    }

    private void countTheSkulls(QuestTalk talk) {
        final long skulls = items.count(talk.player(), LYCANTHROPE_SKULL);
        if (skulls >= SKULLS) {
            talk.open("30329-09.html");
        } else {
            talk.open(skulls > 0 ? "30329-08.html" : "30329-07.html");
        }
    }

    private void handOverTheSkulls(QuestClick click) {
        if (items.count(click.player(), LYCANTHROPE_SKULL) >= SKULLS) {
            items.takeAll(click.player(), PALLUS_TALISMAN, LYCANTHROPE_SKULL);
            items.give(click.player(), VIRGILS_LETTER, 1);
            click.progress().advanceTo(MEET_KALINTA);
            click.open("30329-10.html");
        }
    }

    private void handOverTheLetter(QuestClick click) {
        items.takeAll(click.player(), VIRGILS_LETTER);
        items.give(click.player(), MORTE_TALISMAN, 1);
        click.progress().advanceTo(COLLECT_MATERIALS);
        click.open("30422-02.html");
    }

    private void collectMaterial(QuestKill kill, int material, int limit) {
        if (items.collectUntil(kill.player(), kill.npc(), material, 1, limit, 1, this::hasMaterials)) {
            kill.progress().advanceQuietlyTo(BRING_THE_MATERIALS);
        }
    }

    private boolean hasMaterials(Player player) {
        return (items.count(player, VENOMOUS_SPIDERS_CARAPACE) >= CARAPACES)
                && (items.count(player, ARACHNID_TRACKER_SILK) >= SILKS);
    }

    private void showMaterials(QuestTalk talk) {
        if (hasMaterials(talk.player())) {
            talk.open("30422-05.html");
        } else {
            final boolean hasBoth = items.hasAll(talk.player(), ARACHNID_TRACKER_SILK, VENOMOUS_SPIDERS_CARAPACE);
            talk.open(hasBoth ? "30422-04.html" : "30422-03.html");
        }
    }

    private void handOverTheMaterials(QuestClick click) {
        if (hasMaterials(click.player())) {
            items.takeAll(click.player(), MORTE_TALISMAN, VENOMOUS_SPIDERS_CARAPACE, ARACHNID_TRACKER_SILK);
            items.give(click.player(), COFFIN_OF_ETERNAL_REST, 1);
            click.progress().advanceTo(RETURN);
            click.open("30422-06.html");
        }
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.has(player, COFFIN_OF_ETERNAL_REST)) {
            talk.openNothingHere();
            return;
        }

        items.rewardAdena(player, 163800);
        items.give(player, GAZE_OF_ABYSS, 1);
        if (player.getLevel() >= 20) {
            quests.rewardExperience(player, 320534, 26212);
        } else if (player.getLevel() == 19) {
            quests.rewardExperience(player, 456128, 32910);
        } else {
            quests.rewardExperience(player, 591724, 39608);
        }
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("30329-11.html");
    }
}
