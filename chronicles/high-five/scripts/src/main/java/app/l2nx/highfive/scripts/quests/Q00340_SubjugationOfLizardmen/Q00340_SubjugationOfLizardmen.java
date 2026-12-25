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
package app.l2nx.highfive.scripts.quests.Q00340_SubjugationOfLizardmen;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Subjugation Of Lizardmen (340)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00340_SubjugationOfLizardmen implements Script {
    // NPCs
    private static final int HIGH_PRIESTESS_LEVIAN = 30037;
    private static final int PRIEST_ADONIUS = 30375;
    private static final int GUARD_WEISZ = 30385;
    private static final int CHEST_OF_BIFRONS = 30989;
    private static final Duration CHEST_STAYS = Duration.ofSeconds(30);

    // Items
    private static final int TRADE_CARGO = 4255;
    private static final int AGNESS_HOLY_SYMBOL = 4256;
    private static final int AGNESS_ROSARY = 4257;
    private static final int SINISTER_TOTEM = 4258;
    private static final int CARGO_NEEDED = 30;
    private static final int REWARD_FOR_THE_CARGO = 4_090;

    // Monsters
    /** The chance of a trade cargo. */
    private static final Map<Integer, Double> FELIM_LIZARDMEN = Map.of(
            20008, 0.63, // Felim Lizardman
            20010, 0.63, // Felim Lizardman Scout
            20014, 0.68); // Felim Lizardman Warrior

    /** The chance of the holy symbol. */
    private static final Map<Integer, Double> LANGK_LIZARDMEN = Map.of(
            20024, 0.20, // Langk Lizardman Warrior
            20027, 0.19, // Langk Lizardman Scout
            20030, 0.19); // Langk Lizardman

    private static final double CHANCE_OF_THE_ROSARY = 0.19;

    // Raid Boss
    private static final int SERPENT_DEMON_BIFRONS = 25146;

    // Misc
    private static final int MIN_LEVEL = 17;

    private static final int FELIM_LIZARDMEN_HUNT = 1;
    private static final int REMAINS_OF_THE_PILGRIMS = 2;
    private static final int RELICS_OF_AGNES = 3;
    private static final int PEACE_OF_GLUDIO = 4;
    private static final int SLAY_BIFRONS = 5;
    private static final int OMINOUS_TOTEM = 6;
    private static final int RETURN_TO_WEISZ = 7;

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Timers timers;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest =
                quests.define(on, 340).items(TRADE_CARGO, AGNESS_HOLY_SYMBOL, AGNESS_ROSARY, SINISTER_TOTEM);

        registerWeisz(quest);
        registerAdonius(quest);
        registerLevian(quest);
        registerTheChest(quest);

        FELIM_LIZARDMEN.forEach((lizardman, chance) -> quest.kill(lizardman)
                .atStep(FELIM_LIZARDMEN_HUNT)
                .byKiller()
                .run(kill -> items.collect(kill.player(), kill.npc(), TRADE_CARGO, 1, CARGO_NEEDED, chance)));
        LANGK_LIZARDMEN.forEach((lizardman, chance) ->
                quest.kill(lizardman).atStep(RELICS_OF_AGNES).byKiller().run(kill -> findARelic(kill, chance)));
    }

    private void registerWeisz(QuestRegistration quest) {
        quest.start(GUARD_WEISZ)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30385-01.htm")
                .offer("30385-02.htm")
                .accept("30385-03.htm");
        quest.link(GUARD_WEISZ, "30385-04.html", "30385-08.html")
                .atStep(FELIM_LIZARDMEN_HUNT)
                .open();
        quest.talk(GUARD_WEISZ)
                .atStep(FELIM_LIZARDMEN_HUNT)
                .run(talk -> talk.open(hasTheCargo(talk.player()) ? "30385-06.html" : "30385-05.html"));
        quest.link(GUARD_WEISZ, "30385-07.html").atStep(FELIM_LIZARDMEN_HUNT).run(this::joinTheMission);
        quest.link(GUARD_WEISZ, "30385-09.html").atStep(FELIM_LIZARDMEN_HUNT).run(this::huntAgain);
        quest.link(GUARD_WEISZ, "30385-10.html").atStep(FELIM_LIZARDMEN_HUNT).run(this::quit);
        quest.talk(GUARD_WEISZ).atStep(REMAINS_OF_THE_PILGRIMS).open("30385-11.html");
        quest.talk(GUARD_WEISZ)
                .atStep(RELICS_OF_AGNES, PEACE_OF_GLUDIO, SLAY_BIFRONS, OMINOUS_TOTEM)
                .open("30385-12.html");
        quest.talk(GUARD_WEISZ).atStep(RETURN_TO_WEISZ).run(talk -> {
            items.rewardAdena(talk.player(), 14_700);
            talk.progress().finish();
            talk.open("30385-13.html");
        });
    }

    private void registerAdonius(QuestRegistration quest) {
        quest.talk(PRIEST_ADONIUS).atStep(REMAINS_OF_THE_PILGRIMS).open("30375-01.html");
        quest.link(PRIEST_ADONIUS, "30375-02.html")
                .atStep(REMAINS_OF_THE_PILGRIMS)
                .run(click -> {
                    click.progress().advanceTo(RELICS_OF_AGNES);
                    click.open("30375-02.html");
                });
        quest.talk(PRIEST_ADONIUS).atStep(RELICS_OF_AGNES).run(this::bringTheRelics);
        quest.talk(PRIEST_ADONIUS).atStep(PEACE_OF_GLUDIO).open("30375-05.html");
        quest.talk(PRIEST_ADONIUS)
                .atStep(SLAY_BIFRONS, OMINOUS_TOTEM, RETURN_TO_WEISZ)
                .open("30375-06.html");
    }

    private void registerLevian(QuestRegistration quest) {
        quest.talk(HIGH_PRIESTESS_LEVIAN).atStep(PEACE_OF_GLUDIO).open("30037-01.html");
        quest.link(HIGH_PRIESTESS_LEVIAN, "30037-02.html")
                .atStep(PEACE_OF_GLUDIO)
                .run(click -> {
                    click.progress().advanceTo(SLAY_BIFRONS);
                    click.open("30037-02.html");
                });
        quest.talk(HIGH_PRIESTESS_LEVIAN).atStep(SLAY_BIFRONS).open("30037-03.html");
        quest.talk(HIGH_PRIESTESS_LEVIAN).atStep(OMINOUS_TOTEM).run(talk -> {
            // Who has lost the totem is let through: the chest is gone, and the raid boss is away for hours.
            items.takeAll(talk.player(), SINISTER_TOTEM);
            talk.progress().advanceTo(RETURN_TO_WEISZ);
            talk.open("30037-04.html");
        });
        quest.talk(HIGH_PRIESTESS_LEVIAN).atStep(RETURN_TO_WEISZ).open("30037-05.html");
    }

    private void registerTheChest(QuestRegistration quest) {
        // One chest for all: whoever of the raid is sent for the totem can open it.
        quest.kill(SERPENT_DEMON_BIFRONS)
                .atAnyStep()
                .byEveryRaidMember()
                .runTogether(kills -> leaveTheChest(kills.getFirst().npc()));
        quest.talk(CHEST_OF_BIFRONS).atStep(SLAY_BIFRONS).open("30989-01.html");
        quest.link(CHEST_OF_BIFRONS, "30989-02.html").atAnyStep().run(this::openTheChest);
    }

    private boolean hasTheCargo(Player player) {
        return items.count(player, TRADE_CARGO) >= CARGO_NEEDED;
    }

    private void joinTheMission(QuestClick click) {
        if (!hasTheCargo(click.player())) {
            click.openNothingHere();
            return;
        }

        items.takeAll(click.player(), TRADE_CARGO);
        click.progress().advanceTo(REMAINS_OF_THE_PILGRIMS);
        click.open("30385-07.html");
    }

    private void huntAgain(QuestClick click) {
        if (!hasTheCargo(click.player())) {
            click.openNothingHere();
            return;
        }

        items.takeAll(click.player(), TRADE_CARGO);
        items.rewardAdena(click.player(), REWARD_FOR_THE_CARGO);
        click.open("30385-09.html");
    }

    private void quit(QuestClick click) {
        if (!hasTheCargo(click.player())) {
            click.openNothingHere();
            return;
        }

        items.rewardAdena(click.player(), REWARD_FOR_THE_CARGO);
        click.progress().finish();
        click.open("30385-10.html");
    }

    /** The rosary is found only with the holy symbol in the bag. */
    private void findARelic(QuestKill kill, double chanceOfTheSymbol) {
        final Player player = kill.player();
        if (!items.has(player, AGNESS_HOLY_SYMBOL)) {
            collectARelic(kill, AGNESS_HOLY_SYMBOL, chanceOfTheSymbol);
        } else if (!items.has(player, AGNESS_ROSARY)) {
            collectARelic(kill, AGNESS_ROSARY, CHANCE_OF_THE_ROSARY);
        }
    }

    private void collectARelic(QuestKill kill, int relic, double chance) {
        items.collectUntil(
                kill.player(),
                kill.npc(),
                relic,
                1,
                1,
                chance,
                player -> items.hasAll(player, AGNESS_HOLY_SYMBOL, AGNESS_ROSARY));
    }

    private void bringTheRelics(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.hasAll(player, AGNESS_HOLY_SYMBOL, AGNESS_ROSARY)) {
            talk.open("30375-03.html");
            return;
        }

        items.takeAll(player, AGNESS_HOLY_SYMBOL, AGNESS_ROSARY);
        talk.progress().advanceTo(PEACE_OF_GLUDIO);
        talk.open("30375-04.html");
    }

    private void leaveTheChest(Npc bifrons) {
        final Npc chest = spawns.spawnNear(CHEST_OF_BIFRONS, bifrons.getLocation());
        timers.with(chest).after(CHEST_STAYS, () -> spawns.despawn(chest));
    }

    private void openTheChest(QuestClick click) {
        if (!click.progress().isAtStep(SLAY_BIFRONS)) {
            click.open("30989-03.html");
            return;
        }

        items.give(click.player(), SINISTER_TOTEM, 1);
        click.progress().advanceTo(OMINOUS_TOTEM);
        click.open("30989-02.html");
    }
}
