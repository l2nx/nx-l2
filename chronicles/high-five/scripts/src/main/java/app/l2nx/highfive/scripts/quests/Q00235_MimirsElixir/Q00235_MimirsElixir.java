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
package app.l2nx.highfive.scripts.quests.Q00235_MimirsElixir;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.world.casting.Casting;
import lombok.RequiredArgsConstructor;

/**
 * Mimir's Elixir (235)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00235_MimirsElixir implements Script {
    // NPCs
    private static final int JOAN = 30718;
    private static final int LADD = 30721;
    private static final int ALCHEMISTS_MIXING_URN = 31149;

    // Monsters
    private static final int CHIMERA_PIECE = 20965;
    private static final int BLOODY_GUARDIAN = 21090;

    // Items
    private static final int STAR_OF_DESTINY = 5011;
    private static final int MAGISTERS_MIXING_STONE = 5905;
    private static final int BLOOD_FIRE = 6318;
    private static final int MIMIRS_ELIXIR = 6319;
    private static final int PURE_SILVER = 6320;
    private static final int TRUE_GOLD = 6321;
    private static final int SAGES_STONE = 6322;

    // Reward
    private static final int ENCHANT_WEAPON_A = 729;

    // Skill
    private static final SkillHolder QUEST_MIMIRS_ELIXIR = new SkillHolder(4339, 1);

    // Misc
    private static final int MIN_LEVEL = 75;
    private static final double CHANCE = 0.2;

    private static final int BRING_PURE_SILVER = 1;
    private static final int ASK_JOAN_FOR_TRUE_GOLD = 2;
    private static final int FIND_THE_SAGES_STONE = 3;
    private static final int BRING_THE_SAGES_STONE = 4;
    private static final int RETURN_TO_LADD = 5;
    private static final int FIND_BLOOD_FIRE = 6;
    private static final int MIX_THE_ELIXIR = 7;
    private static final int DRINK_THE_ELIXIR = 8;

    private final Quests quests;
    private final Items items;
    private final Casting casting;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest =
                quests.define(on, 235).items(MAGISTERS_MIXING_STONE, BLOOD_FIRE, MIMIRS_ELIXIR, TRUE_GOLD, SAGES_STONE);

        registerLadd(quest);
        registerJoan(quest);
        registerTheUrn(quest);

        quest.kill(CHIMERA_PIECE)
                .atStep(FIND_THE_SAGES_STONE, BRING_THE_SAGES_STONE)
                .byRandomMember(player -> !items.has(player, SAGES_STONE))
                .run(kill -> collect(kill, SAGES_STONE, BRING_THE_SAGES_STONE));
        quest.kill(BLOODY_GUARDIAN)
                .atStep(FIND_BLOOD_FIRE, MIX_THE_ELIXIR)
                .byRandomMember(this::needsBloodFire)
                .run(kill -> collect(kill, BLOOD_FIRE, MIX_THE_ELIXIR));
    }

    private void registerLadd(QuestRegistration quest) {
        quest.start(LADD)
                .requires(player -> player.getRace() != Race.KAMAEL, "30721-09.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30721-08.html")
                .requires(player -> items.has(player, STAR_OF_DESTINY), "30721-07.html")
                .offer("30721-01.htm")
                .pages("30721-02.htm", "30721-03.htm", "30721-04.htm", "30721-05.htm")
                .accept("30721-06.htm");
        quest.talk(LADD)
                .atStep(BRING_PURE_SILVER)
                .run(talk -> talk.open(items.has(talk.player(), PURE_SILVER) ? "30721-11.html" : "30721-10.html"));
        quest.link(LADD, "30721-12.html").atStep(BRING_PURE_SILVER).run(click -> {
            click.progress().advanceQuietlyTo(ASK_JOAN_FOR_TRUE_GOLD);
            click.open("30721-12.html");
        });
        quest.talk(LADD)
                .atStep(ASK_JOAN_FOR_TRUE_GOLD, FIND_THE_SAGES_STONE, BRING_THE_SAGES_STONE)
                .open("30721-13.html");
        quest.talk(LADD).atStep(RETURN_TO_LADD).open("30721-14.html");
        quest.link(LADD, "30721-15.html").atStep(RETURN_TO_LADD).run(click -> {
            items.give(click.player(), MAGISTERS_MIXING_STONE, 1);
            click.progress().advanceQuietlyTo(FIND_BLOOD_FIRE);
            click.open("30721-15.html");
        });
        quest.talk(LADD).atStep(FIND_BLOOD_FIRE, MIX_THE_ELIXIR).open("30721-16.html");
        quest.giveAgain(items, LADD, MAGISTERS_MIXING_STONE, FIND_BLOOD_FIRE, MIX_THE_ELIXIR, DRINK_THE_ELIXIR);
        quest.talk(LADD)
                .atStep(DRINK_THE_ELIXIR)
                .run(talk -> talk.open(items.has(talk.player(), MIMIRS_ELIXIR) ? "30721-17.html" : "30721-16.html"));
        quest.link(LADD, "30721-18.html").atStep(DRINK_THE_ELIXIR).open();
        quest.link(LADD, "30721-19.html").atStep(DRINK_THE_ELIXIR).run(this::drinkTheElixir);
    }

    private void registerJoan(QuestRegistration quest) {
        quest.talk(JOAN).atStep(ASK_JOAN_FOR_TRUE_GOLD).open("30718-01.html");
        quest.link(JOAN, "30718-02.html").atStep(ASK_JOAN_FOR_TRUE_GOLD).open();
        quest.link(JOAN, "30718-03.html").atStep(ASK_JOAN_FOR_TRUE_GOLD).run(click -> {
            click.progress().advanceTo(FIND_THE_SAGES_STONE);
            click.open("30718-03.html");
        });
        quest.talk(JOAN).atStep(FIND_THE_SAGES_STONE).open("30718-04.html");
        quest.talk(JOAN)
                .atStep(BRING_THE_SAGES_STONE)
                .run(talk -> talk.open(items.has(talk.player(), SAGES_STONE) ? "30718-05.html" : "30718-04.html"));
        quest.link(JOAN, "30718-06.html").atStep(BRING_THE_SAGES_STONE).run(this::makeTrueGold);
        quest.giveAgain(items, JOAN, TRUE_GOLD, RETURN_TO_LADD, FIND_BLOOD_FIRE, MIX_THE_ELIXIR);
    }

    private void registerTheUrn(QuestRegistration quest) {
        quest.talk(ALCHEMISTS_MIXING_URN).atStep(MIX_THE_ELIXIR).run(talk -> {
            if (items.has(talk.player(), MAGISTERS_MIXING_STONE)) {
                talk.open("31149-01.html");
            } else {
                talk.openNothingHere();
            }
        });
        quest.link(
                        ALCHEMISTS_MIXING_URN,
                        "31149-02.html",
                        "31149-05.html",
                        "31149-07.html",
                        "31149-09.html",
                        "31149-10.html")
                .atStep(MIX_THE_ELIXIR)
                .open();
        registerIngredient(quest, "PURE_SILVER", PURE_SILVER, "31149-04.html");
        registerIngredient(quest, "TRUE_GOLD", TRUE_GOLD, "31149-06.html");
        registerIngredient(quest, "BLOOD_FIRE", BLOOD_FIRE, "31149-08.html");
        quest.link(ALCHEMISTS_MIXING_URN, "31149-11.html")
                .atStep(MIX_THE_ELIXIR)
                .run(this::mixTheElixir);
        quest.giveAgain(items, ALCHEMISTS_MIXING_URN, MIMIRS_ELIXIR, DRINK_THE_ELIXIR);
    }

    private void registerIngredient(QuestRegistration quest, String event, int ingredient, String page) {
        quest.link(ALCHEMISTS_MIXING_URN, event)
                .atStep(MIX_THE_ELIXIR)
                .run(click -> click.open(items.has(click.player(), ingredient) ? page : "31149-03.html"));
    }

    private boolean needsBloodFire(Player player) {
        // It can be bought from another player before the hunt: the kill then only moves the quest on.
        return !items.has(player, BLOOD_FIRE) || quests.of(player, getClass()).isAtStep(FIND_BLOOD_FIRE);
    }

    private void collect(QuestKill kill, int item, int nextStep) {
        if (items.collect(kill.player(), kill.npc(), item, 1, 1, CHANCE)) {
            kill.progress().advanceQuietlyTo(nextStep);
        }
    }

    private void makeTrueGold(QuestClick click) {
        if (!items.has(click.player(), SAGES_STONE)) {
            click.open("30718-04.html");
            return;
        }

        items.give(click.player(), TRUE_GOLD, 1);
        items.takeAll(click.player(), SAGES_STONE);
        click.progress().advanceTo(RETURN_TO_LADD);
        click.open("30718-06.html");
    }

    private void mixTheElixir(QuestClick click) {
        if (!items.hasAll(click.player(), BLOOD_FIRE, PURE_SILVER, TRUE_GOLD)) {
            click.open("31149-03.html");
            return;
        }

        items.give(click.player(), MIMIRS_ELIXIR, 1);
        items.takeAll(click.player(), BLOOD_FIRE, PURE_SILVER, TRUE_GOLD);
        click.progress().advanceTo(DRINK_THE_ELIXIR);
        click.open("31149-11.html");
    }

    private void drinkTheElixir(QuestClick click) {
        final Player player = click.player();
        if (!items.hasAll(player, MAGISTERS_MIXING_STONE, MIMIRS_ELIXIR)) {
            click.open("30721-16.html");
            return;
        }

        casting.cast(click.npc(), player, QUEST_MIMIRS_ELIXIR);
        items.takeAll(player, STAR_OF_DESTINY);
        items.give(player, ENCHANT_WEAPON_A, 1);
        click.progress().finish();
        quests.celebrate(player);
        click.open("30721-19.html");
    }
}
