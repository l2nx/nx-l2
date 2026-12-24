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
package app.l2nx.highfive.scripts.quests.Q00034_InSearchOfCloth;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * In Search of Cloth (34)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00034_InSearchOfCloth implements Script {
    // NPCs
    private static final int RADIA = 30088;
    private static final int RALFORD = 30165;
    private static final int VARAN = 30294;

    // Monsters
    private static final int[] MOBS = {
        20560, // Trisalim Spider
        20561, // Trisalim Tarantula
    };

    // Items
    private static final int SUEDE = 1866;
    private static final int THREAD = 1868;
    private static final int MYSTERIOUS_CLOTH = 7076;
    private static final int SKEIN_OF_YARN = 7161;
    private static final int SPINNERET = 7528;

    // Misc
    private static final int MIN_LEVEL = 60;
    private static final int SPINNERET_COUNT = 10;
    private static final double SPINNERET_CHANCE = 0.5;
    private static final int SUEDE_COUNT = 3000;
    private static final int THREAD_COUNT = 5000;

    private static final int GO_TO_VARAN = 1;
    private static final int RETURN_TO_RADIA_FROM_VARAN = 2;
    private static final int GO_TO_RALFORD = 3;
    private static final int SQUASH_THE_SPIDERS = 4;
    private static final int RETURN_TO_RALFORD = 5;
    private static final int RETURN_TO_RADIA = 6;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 34).items(SKEIN_OF_YARN, SPINNERET);

        quest.start(RADIA)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30088-02.html")
                .offer("30088-01.htm")
                .accept("30088-03.htm");

        quest.talk(RADIA).atStep(GO_TO_VARAN).open("30088-04.html");
        quest.talk(RADIA).atStep(RETURN_TO_RADIA_FROM_VARAN).open("30088-05.html");
        quest.talk(RADIA).atStep(GO_TO_RALFORD).open("30088-07.html");
        quest.talk(RADIA)
                .atStep(RETURN_TO_RADIA)
                .run(talk -> talk.open(hasMaterials(talk.player()) ? "30088-08.html" : "30088-09.html"));
        quest.talk(VARAN).atStep(GO_TO_VARAN).open("30294-01.html");
        quest.talk(VARAN).atStep(RETURN_TO_RADIA_FROM_VARAN).open("30294-03.html");
        quest.talk(RALFORD).atStep(GO_TO_RALFORD).open("30165-01.html");
        quest.talk(RALFORD).atStep(SQUASH_THE_SPIDERS).open("30165-03.html");
        quest.talk(RALFORD)
                .atStep(RETURN_TO_RALFORD)
                .run(talk -> talk.open(hasSpinnerets(talk.player()) ? "30165-04.html" : "30165-03.html"));
        quest.talk(RALFORD).atStep(RETURN_TO_RADIA).open("30165-06.html");
        quest.giveAgain(items, RALFORD, SKEIN_OF_YARN, RETURN_TO_RADIA);

        quest.link(VARAN, "30294-02.html").atStep(GO_TO_VARAN).run(click -> {
            click.progress().advanceTo(RETURN_TO_RADIA_FROM_VARAN);
            click.open("30294-02.html");
        });
        quest.link(RADIA, "30088-06.html").atStep(RETURN_TO_RADIA_FROM_VARAN).run(click -> {
            click.progress().advanceTo(GO_TO_RALFORD);
            click.open("30088-06.html");
        });
        quest.link(RALFORD, "30165-02.html").atStep(GO_TO_RALFORD).run(click -> {
            click.progress().advanceTo(SQUASH_THE_SPIDERS);
            click.open("30165-02.html");
        });
        quest.link(RALFORD, "30165-05.html").atStep(RETURN_TO_RALFORD).run(this::spin);
        quest.link(RADIA, "30088-10.html").atStep(RETURN_TO_RADIA).run(this::weave);

        quest.kill(MOBS)
                .atStep(SQUASH_THE_SPIDERS, RETURN_TO_RALFORD)
                .byRandomMember(player -> !hasSpinnerets(player))
                .run(this::collect);
    }

    private boolean hasSpinnerets(Player player) {
        return items.count(player, SPINNERET) >= SPINNERET_COUNT;
    }

    private void collect(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), SPINNERET, 1, SPINNERET_COUNT, SPINNERET_CHANCE)) {
            kill.progress().advanceQuietlyTo(RETURN_TO_RALFORD);
        }
    }

    private void spin(QuestClick click) {
        if (!items.take(click.player(), SPINNERET, SPINNERET_COUNT)) {
            click.openNothingHere();
            return;
        }

        items.give(click.player(), SKEIN_OF_YARN, 1);
        click.progress().advanceTo(RETURN_TO_RADIA);
        click.open("30165-05.html");
    }

    private boolean hasMaterials(Player player) {
        return (items.count(player, SUEDE) >= SUEDE_COUNT) && (items.count(player, THREAD) >= THREAD_COUNT);
    }

    private void weave(QuestClick click) {
        final Player player = click.player();
        if (!hasMaterials(player) || !items.has(player, SKEIN_OF_YARN)) {
            click.open("30088-11.html");
            return;
        }

        items.give(player, MYSTERIOUS_CLOTH, 1);
        items.take(player, SKEIN_OF_YARN, 1);
        items.take(player, SUEDE, SUEDE_COUNT);
        items.take(player, THREAD, THREAD_COUNT);
        click.progress().finish();
        click.open("30088-10.html");
    }
}
