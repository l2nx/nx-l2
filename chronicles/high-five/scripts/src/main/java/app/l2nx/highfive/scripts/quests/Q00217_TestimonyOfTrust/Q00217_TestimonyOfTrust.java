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
package app.l2nx.highfive.scripts.quests.Q00217_TestimonyOfTrust;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.data.enums.CategoryType;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.CalledNpc;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.quests.SecondClassDiamonds;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * Testimony Of Trust (217)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00217_TestimonyOfTrust implements Script {
    // NPCs
    private static final int HIGH_PRIEST_BIOTIN = 30031;
    private static final int HIERARCH_ASTERIOS = 30154;
    private static final int HIGH_PRIEST_HOLLINT = 30191;
    private static final int TETRARCH_THIFIELL = 30358;
    private static final int MAGISTER_CLAYTON = 30464;
    private static final int SEER_MANAKIA = 30515;
    private static final int IRON_GATES_LOCKIRIN = 30531;
    private static final int FLAME_LORD_KAKAI = 30565;
    private static final int MAESTRO_NIKOLA = 30621;
    private static final int CARDINAL_SERESIN = 30657;

    // Items
    private static final int LETTER_TO_ELF = 2735;
    private static final int LETTER_TO_DARKELF = 2736;
    private static final int LETTER_TO_DWARF = 2737;
    private static final int LETTER_TO_ORC = 2738;
    private static final int LETTER_TO_SERESIN = 2739;
    private static final int SCROLL_OF_DARKELF_TRUST = 2740;
    private static final int SCROLL_OF_ELF_TRUST = 2741;
    private static final int SCROLL_OF_DWARF_TRUST = 2742;
    private static final int SCROLL_OF_ORC_TRUST = 2743;
    private static final int RECOMMENDATION_OF_HOLLIN = 2744;
    private static final int ORDER_OF_ASTERIOS = 2745;
    private static final int BREATH_OF_WINDS = 2746;
    private static final int SEED_OF_VERDURE = 2747;
    private static final int LETTER_OF_THIFIELL = 2748;
    private static final int BLOOD_OF_GUARDIAN_BASILISK = 2749;
    private static final int GIANT_APHID = 2750;
    private static final int STAKATOS_FLUIDS = 2751;
    private static final int BASILISK_PLASMA = 2752;
    private static final int HONEY_DEW = 2753;
    private static final int STAKATO_ICHOR = 2754;
    private static final int ORDER_OF_CLAYTON = 2755;
    private static final int PARASITE_OF_LOTA = 2756;
    private static final int LETTER_TO_MANAKIA = 2757;
    private static final int LETTER_OF_MANAKIA = 2758;
    private static final int LETTER_TO_NICHOLA = 2759;
    private static final int ORDER_OF_NICHOLA = 2760;
    private static final int HEART_OF_PORTA = 2761;
    private static final int[] INGREDIENTS = {STAKATO_ICHOR, HONEY_DEW, BASILISK_PLASMA};

    // Reward
    private static final int MARK_OF_TRUST = 2734;
    private static final int DIMENSIONAL_DIAMOND = 7562;

    // Monster
    private static final int DRYAD = 20013;
    private static final int DRYAD_ELDER = 20019;
    private static final int LIREIN = 20036;
    private static final int LIREIN_ELDER = 20044;
    private static final int ANT_RECRUIT = 20082;
    private static final int ANT_PATROL = 20084;
    private static final int ANT_GUARD = 20086;
    private static final int ANT_SOLDIER = 20087;
    private static final int ANT_WARRIOR_CAPTAIN = 20088;
    private static final int MARSH_STAKATO = 20157;
    private static final int PORTA = 20213;
    private static final int MARSH_STAKATO_WORKER = 20230;
    private static final int MARSH_STAKATO_SOLDIER = 20232;
    private static final int MARSH_STAKATO_DRONE = 20234;
    private static final int GUARDIAN_BASILISK = 20550;
    private static final int WINDSUS = 20553;

    // Quest Monster
    private static final int LUELL_OF_ZEPHYR_WINDS = 27120;
    private static final int ACTEA_OF_VERDANT_WILDS = 27121;

    // Misc
    private static final int MIN_LEVEL = 37;
    private static final int LEVEL_FOR_THE_NORTH = 38;
    private static final int CHANCE_OF_A_LEADER = 33;
    private static final Duration STAY_OF_A_LEADER = Duration.ofSeconds(200);
    private static final int PARTS_OF_AN_INGREDIENT = 5;
    private static final int PARASITES = 10;

    private static final int MEET_ASTERIOS = 1;
    private static final int KILL_THE_LEADERS = 2;
    private static final int RETURN_TO_ASTERIOS = 3;
    private static final int MEET_THIFIELL = 4;
    private static final int MEET_CLAYTON = 5;
    private static final int HUNT_FOR_THE_INGREDIENTS = 6;
    private static final int RETURN_TO_CLAYTON = 7;
    private static final int BRING_THE_INGREDIENTS = 8;
    private static final int RETURN_TO_HOLLINT = 9;
    private static final int MEET_SERESIN = 10;
    private static final int GAIN_EXPERIENCE = 11;
    private static final int MEET_KAKAI = 12;
    private static final int MEET_MANAKIA = 13;
    private static final int HUNT_FOR_THE_PARASITES = 14;
    private static final int BRING_THE_PARASITES = 15;
    private static final int RETURN_TO_KAKAI = 16;
    private static final int MEET_LOCKIRIN = 17;
    private static final int MEET_NIKOLA = 18;
    private static final int HUNT_FOR_THE_HEART = 19;
    private static final int BRING_THE_HEART = 20;
    private static final int RETURN_TO_LOCKIRIN = 21;
    private static final int BRING_THE_LAST_SCROLLS = 22;
    private static final int MEET_BIOTIN = 23;

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Timers timers;

    /** Who has called a leader of the spirits. */
    private final ScriptState<CalledNpc> calls = ScriptState.of(CalledNpc.class, CalledNpc::new);

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 217)
                .items(
                        LETTER_TO_ELF,
                        LETTER_TO_DARKELF,
                        LETTER_TO_DWARF,
                        LETTER_TO_ORC,
                        LETTER_TO_SERESIN,
                        SCROLL_OF_DARKELF_TRUST,
                        SCROLL_OF_ELF_TRUST,
                        SCROLL_OF_DWARF_TRUST,
                        SCROLL_OF_ORC_TRUST,
                        RECOMMENDATION_OF_HOLLIN,
                        ORDER_OF_ASTERIOS,
                        BREATH_OF_WINDS,
                        SEED_OF_VERDURE,
                        LETTER_OF_THIFIELL,
                        BLOOD_OF_GUARDIAN_BASILISK,
                        GIANT_APHID,
                        STAKATOS_FLUIDS,
                        BASILISK_PLASMA,
                        HONEY_DEW,
                        STAKATO_ICHOR,
                        ORDER_OF_CLAYTON,
                        PARASITE_OF_LOTA,
                        LETTER_TO_MANAKIA,
                        LETTER_OF_MANAKIA,
                        LETTER_TO_NICHOLA,
                        ORDER_OF_NICHOLA,
                        HEART_OF_PORTA);

        registerHollint(quest);
        registerTheElves(quest);
        registerTheDarkElves(quest);
        registerSeresin(quest);
        registerTheOrcs(quest);
        registerTheDwarves(quest);
        quest.talk(HIGH_PRIEST_BIOTIN).atStep(MEET_BIOTIN).run(this::reward);
    }

    private void registerHollint(QuestRegistration quest) {
        quest.start(HIGH_PRIEST_HOLLINT)
                .requires(player -> player.getRace() == Race.HUMAN, "30191-02.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30191-01.html")
                .requires(player -> !player.isInCategory(CategoryType.FIRST_CLASS_GROUP), "30191-01a.html")
                .requires(player -> player.isInCategory(CategoryType.HUMAN_2ND_GROUP), "30191-01b.html")
                .offer("30191-03.htm")
                .accept("ACCEPT", this::begin);
        quest.talk(HIGH_PRIEST_HOLLINT).atStep(MEET_ASTERIOS).open("30191-08.html");
        quest.giveAgain(items, HIGH_PRIEST_HOLLINT, LETTER_TO_ELF, MEET_ASTERIOS);
        quest.giveAgain(
                items,
                HIGH_PRIEST_HOLLINT,
                LETTER_TO_DARKELF,
                MEET_ASTERIOS,
                KILL_THE_LEADERS,
                RETURN_TO_ASTERIOS,
                MEET_THIFIELL);
        quest.talk(HIGH_PRIEST_HOLLINT).atStep(RETURN_TO_HOLLINT).run(this::bringTheFirstScrolls);
        quest.talk(HIGH_PRIEST_HOLLINT).atStep(MEET_SERESIN, GAIN_EXPERIENCE).open("30191-09.html");
        quest.giveAgain(items, HIGH_PRIEST_HOLLINT, LETTER_TO_SERESIN, MEET_SERESIN, GAIN_EXPERIENCE);
        quest.talk(HIGH_PRIEST_HOLLINT).atStep(BRING_THE_LAST_SCROLLS).run(this::bringTheLastScrolls);
        quest.talk(HIGH_PRIEST_HOLLINT).atStep(MEET_BIOTIN).open("30191-07.html");
        quest.giveAgain(items, HIGH_PRIEST_HOLLINT, RECOMMENDATION_OF_HOLLIN, MEET_BIOTIN);
    }

    private void registerTheElves(QuestRegistration quest) {
        quest.talk(HIERARCH_ASTERIOS).atStep(MEET_ASTERIOS).open("30154-01.html");
        quest.link(HIERARCH_ASTERIOS, "30154-02.html").atStep(MEET_ASTERIOS).open();
        quest.link(HIERARCH_ASTERIOS, "30154-03.html").atStep(MEET_ASTERIOS).run(this::promiseToHelpTheForest);
        quest.talk(HIERARCH_ASTERIOS).atStep(KILL_THE_LEADERS).open("30154-04.html");
        quest.talk(HIERARCH_ASTERIOS).atStep(RETURN_TO_ASTERIOS).run(this::saveTheForest);
        quest.talk(HIERARCH_ASTERIOS).atStep(MEET_THIFIELL).open("30154-06.html");
        quest.giveAgain(
                items,
                HIERARCH_ASTERIOS,
                SCROLL_OF_ELF_TRUST,
                MEET_THIFIELL,
                MEET_CLAYTON,
                HUNT_FOR_THE_INGREDIENTS,
                RETURN_TO_CLAYTON,
                BRING_THE_INGREDIENTS,
                RETURN_TO_HOLLINT);

        quest.kill(DRYAD, DRYAD_ELDER)
                .atStep(KILL_THE_LEADERS, RETURN_TO_ASTERIOS)
                .byKiller()
                .run(kill -> lureOut(kill, ACTEA_OF_VERDANT_WILDS, SEED_OF_VERDURE));
        quest.kill(LIREIN, LIREIN_ELDER)
                .atStep(KILL_THE_LEADERS, RETURN_TO_ASTERIOS)
                .byKiller()
                .run(kill -> lureOut(kill, LUELL_OF_ZEPHYR_WINDS, BREATH_OF_WINDS));
        quest.kill(ACTEA_OF_VERDANT_WILDS)
                .atStep(KILL_THE_LEADERS, RETURN_TO_ASTERIOS)
                .byEveryMember()
                .run(kill -> defeatALeader(kill, SEED_OF_VERDURE));
        quest.kill(LUELL_OF_ZEPHYR_WINDS)
                .atStep(KILL_THE_LEADERS, RETURN_TO_ASTERIOS)
                .byEveryMember()
                .run(kill -> defeatALeader(kill, BREATH_OF_WINDS));
    }

    private void registerTheDarkElves(QuestRegistration quest) {
        quest.talk(TETRARCH_THIFIELL).atStep(MEET_THIFIELL).open("30358-01.html");
        quest.link(TETRARCH_THIFIELL, "30358-02.html").atStep(MEET_THIFIELL).run(this::promiseToFreeTheHierarch);
        quest.talk(TETRARCH_THIFIELL).atStep(MEET_CLAYTON).open("30358-05.html");
        quest.giveAgain(items, TETRARCH_THIFIELL, LETTER_OF_THIFIELL, MEET_CLAYTON);
        quest.talk(TETRARCH_THIFIELL)
                .atStep(HUNT_FOR_THE_INGREDIENTS, RETURN_TO_CLAYTON, BRING_THE_INGREDIENTS)
                .run(this::bringTheIngredients);
        quest.talk(TETRARCH_THIFIELL).atStep(RETURN_TO_HOLLINT).open("30358-04.html");
        quest.giveAgain(items, TETRARCH_THIFIELL, SCROLL_OF_DARKELF_TRUST, RETURN_TO_HOLLINT);

        quest.talk(MAGISTER_CLAYTON).atStep(MEET_CLAYTON).run(this::askForTheIngredients);
        quest.talk(MAGISTER_CLAYTON)
                .atStep(HUNT_FOR_THE_INGREDIENTS, RETURN_TO_CLAYTON, BRING_THE_INGREDIENTS)
                .run(this::showTheIngredients);

        registerAnIngredient(
                quest, GIANT_APHID, HONEY_DEW, ANT_RECRUIT, ANT_PATROL, ANT_GUARD, ANT_SOLDIER, ANT_WARRIOR_CAPTAIN);
        registerAnIngredient(
                quest,
                STAKATOS_FLUIDS,
                STAKATO_ICHOR,
                MARSH_STAKATO,
                MARSH_STAKATO_WORKER,
                MARSH_STAKATO_SOLDIER,
                MARSH_STAKATO_DRONE);
        registerAnIngredient(quest, BLOOD_OF_GUARDIAN_BASILISK, BASILISK_PLASMA, GUARDIAN_BASILISK);
    }

    private void registerAnIngredient(QuestRegistration quest, int part, int ingredient, int... prey) {
        quest.kill(prey)
                .atStep(HUNT_FOR_THE_INGREDIENTS, RETURN_TO_CLAYTON, BRING_THE_INGREDIENTS)
                .byKiller()
                .run(kill -> collectAPart(kill, part, ingredient));
    }

    private void registerSeresin(QuestRegistration quest) {
        quest.talk(CARDINAL_SERESIN).atStep(MEET_SERESIN, GAIN_EXPERIENCE).run(this::askForExperience);
        quest.link(CARDINAL_SERESIN, "30657-03.html")
                .atStep(MEET_SERESIN, GAIN_EXPERIENCE)
                .run(this::setOutForTheNorth);
        quest.talk(CARDINAL_SERESIN).atStep(MEET_KAKAI).open("30657-04.html");
        quest.giveAgain(items, CARDINAL_SERESIN, LETTER_TO_ORC, MEET_KAKAI);
        quest.giveAgain(
                items,
                CARDINAL_SERESIN,
                LETTER_TO_DWARF,
                MEET_KAKAI,
                MEET_MANAKIA,
                HUNT_FOR_THE_PARASITES,
                BRING_THE_PARASITES,
                RETURN_TO_KAKAI,
                MEET_LOCKIRIN);
        quest.talk(CARDINAL_SERESIN).atStep(BRING_THE_LAST_SCROLLS).open("30657-05.html");
    }

    private void registerTheOrcs(QuestRegistration quest) {
        quest.talk(FLAME_LORD_KAKAI).atStep(MEET_KAKAI).open("30565-01.html");
        quest.link(FLAME_LORD_KAKAI, "30565-02.html").atStep(MEET_KAKAI).run(this::showTheLetterToTheOrcs);
        quest.talk(FLAME_LORD_KAKAI).atStep(MEET_MANAKIA).open("30565-03.html");
        quest.giveAgain(items, FLAME_LORD_KAKAI, LETTER_TO_MANAKIA, MEET_MANAKIA);
        quest.talk(FLAME_LORD_KAKAI).atStep(RETURN_TO_KAKAI).run(this::earnTheTrustOfTheOrcs);
        quest.talk(FLAME_LORD_KAKAI).atStep(MEET_LOCKIRIN).open("30565-05.html");
        quest.giveAgain(
                items,
                FLAME_LORD_KAKAI,
                SCROLL_OF_ORC_TRUST,
                MEET_LOCKIRIN,
                MEET_NIKOLA,
                HUNT_FOR_THE_HEART,
                BRING_THE_HEART,
                RETURN_TO_LOCKIRIN,
                BRING_THE_LAST_SCROLLS);

        quest.talk(SEER_MANAKIA).atStep(MEET_MANAKIA).open("30515-01.html");
        quest.link(SEER_MANAKIA, "30515-02.html").atStep(MEET_MANAKIA).run(this::promiseToHelpManakia);
        quest.talk(SEER_MANAKIA)
                .atStep(HUNT_FOR_THE_PARASITES, BRING_THE_PARASITES)
                .run(this::bringTheParasites);
        quest.talk(SEER_MANAKIA).atStep(RETURN_TO_KAKAI).open("30515-05.html");

        quest.kill(WINDSUS)
                .atStep(HUNT_FOR_THE_PARASITES, BRING_THE_PARASITES)
                .byKiller()
                .run(this::collectParasites);
    }

    private void registerTheDwarves(QuestRegistration quest) {
        quest.talk(IRON_GATES_LOCKIRIN).atStep(MEET_LOCKIRIN).open("30531-01.html");
        quest.link(IRON_GATES_LOCKIRIN, "30531-02.html").atStep(MEET_LOCKIRIN).run(this::showTheLetterToTheDwarves);
        quest.talk(IRON_GATES_LOCKIRIN).atStep(MEET_NIKOLA).open("30531-03.html");
        quest.giveAgain(items, IRON_GATES_LOCKIRIN, LETTER_TO_NICHOLA, MEET_NIKOLA);
        quest.talk(IRON_GATES_LOCKIRIN).atStep(RETURN_TO_LOCKIRIN).run(this::earnTheTrustOfTheDwarves);
        quest.talk(IRON_GATES_LOCKIRIN).atStep(BRING_THE_LAST_SCROLLS).open("30531-05.html");
        quest.giveAgain(items, IRON_GATES_LOCKIRIN, SCROLL_OF_DWARF_TRUST, BRING_THE_LAST_SCROLLS);

        quest.talk(MAESTRO_NIKOLA).atStep(MEET_NIKOLA).open("30621-01.html");
        quest.link(MAESTRO_NIKOLA, "30621-02.html").atStep(MEET_NIKOLA).run(this::promiseToHelpNikola);
        quest.talk(MAESTRO_NIKOLA).atStep(HUNT_FOR_THE_HEART, BRING_THE_HEART).run(this::bringTheHeart);
        quest.talk(MAESTRO_NIKOLA).atStep(RETURN_TO_LOCKIRIN).open("30621-05.html");

        quest.kill(PORTA).atStep(HUNT_FOR_THE_HEART, BRING_THE_HEART).byKiller().run(this::takeTheHeart);
    }

    private void begin(QuestClick click) {
        final Player player = click.player();
        items.give(player, LETTER_TO_ELF, 1);
        items.give(player, LETTER_TO_DARKELF, 1);
        quests.playMilestone(player);
        if (SecondClassDiamonds.areDueTo(player)) {
            SecondClassDiamonds.given(player);
            items.give(player, DIMENSIONAL_DIAMOND, 96);
            click.open("30191-04a.htm");
        } else {
            click.open("30191-04.htm");
        }
    }

    private void promiseToHelpTheForest(QuestClick click) {
        if (!items.take(click.player(), LETTER_TO_ELF, 1)) {
            click.openNothingHere();
            return;
        }

        items.give(click.player(), ORDER_OF_ASTERIOS, 1);
        click.progress().advanceTo(KILL_THE_LEADERS);
        click.open("30154-03.html");
    }

    private void lureOut(QuestKill kill, int leaderId, int trophy) {
        final Player player = kill.player();
        if (items.has(player, trophy) || (ClockBridge.random().nextInt(100) >= CHANCE_OF_A_LEADER)) {
            return;
        }

        final Npc leader = spawns.spawnNear(leaderId, kill.npc().getLocation());
        calls.of(leader).set(leader, player);
        timers.with(leader).after(STAY_OF_A_LEADER, () -> {
            // The kill is told a while after the death.
            if (!leader.isDead()) {
                spawns.despawn(leader);
            }
        });
        player.tell(new SoundPlayed("ItemSound.quest_before_battle"));
    }

    private void defeatALeader(QuestKill kill, int trophy) {
        final Player player = kill.player();
        if (!calls.of(kill.npc()).isCalledBy(player) || items.has(player, trophy)) {
            return;
        }

        items.give(player, trophy, 1);
        if (items.hasAll(player, BREATH_OF_WINDS, SEED_OF_VERDURE)) {
            kill.progress().advanceTo(RETURN_TO_ASTERIOS);
        } else {
            quests.playFound(player);
        }
    }

    private void saveTheForest(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.hasAll(player, BREATH_OF_WINDS, SEED_OF_VERDURE)) {
            talk.openNothingHere();
            return;
        }

        items.takeAll(player, ORDER_OF_ASTERIOS, BREATH_OF_WINDS, SEED_OF_VERDURE);
        items.give(player, SCROLL_OF_ELF_TRUST, 1);
        talk.progress().advanceTo(MEET_THIFIELL);
        talk.open("30154-05.html");
    }

    private void promiseToFreeTheHierarch(QuestClick click) {
        if (!items.take(click.player(), LETTER_TO_DARKELF, 1)) {
            click.openNothingHere();
            return;
        }

        items.give(click.player(), LETTER_OF_THIFIELL, 1);
        click.progress().advanceTo(MEET_CLAYTON);
        click.open("30358-02.html");
    }

    private void askForTheIngredients(QuestTalk talk) {
        if (!items.take(talk.player(), LETTER_OF_THIFIELL, 1)) {
            talk.openNothingHere();
            return;
        }

        items.give(talk.player(), ORDER_OF_CLAYTON, 1);
        talk.progress().advanceTo(HUNT_FOR_THE_INGREDIENTS);
        talk.open("30464-01.html");
    }

    private void collectAPart(QuestKill kill, int part, int ingredient) {
        final Player player = kill.player();
        if (items.has(player, ingredient) || !items.collect(player, kill.npc(), part, 1, PARTS_OF_AN_INGREDIENT)) {
            return;
        }

        items.takeAll(player, part);
        items.give(player, ingredient, 1);
        // One that was lost later is only replaced.
        if (kill.progress().isAtStep(HUNT_FOR_THE_INGREDIENTS) && items.hasAll(player, INGREDIENTS)) {
            kill.progress().advanceQuietlyTo(RETURN_TO_CLAYTON);
        }
    }

    private void showTheIngredients(QuestTalk talk) {
        if (!items.hasAll(talk.player(), INGREDIENTS)) {
            talk.open("30464-02.html");
            return;
        }

        if (!talk.progress().isAtStep(BRING_THE_INGREDIENTS)) {
            talk.progress().advanceTo(BRING_THE_INGREDIENTS);
        }
        talk.open("30464-03.html");
    }

    private void bringTheIngredients(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.hasAll(player, INGREDIENTS)) {
            talk.openNothingHere();
            return;
        }

        items.takeAll(player, INGREDIENTS);
        items.takeAll(player, ORDER_OF_CLAYTON);
        items.give(player, SCROLL_OF_DARKELF_TRUST, 1);
        talk.progress().advanceTo(RETURN_TO_HOLLINT);
        talk.open("30358-03.html");
    }

    private void bringTheFirstScrolls(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.hasAll(player, SCROLL_OF_ELF_TRUST, SCROLL_OF_DARKELF_TRUST)) {
            talk.openNothingHere();
            return;
        }

        items.takeAll(player, SCROLL_OF_ELF_TRUST, SCROLL_OF_DARKELF_TRUST);
        items.give(player, LETTER_TO_SERESIN, 1);
        talk.progress().advanceTo(MEET_SERESIN);
        talk.open("30191-05.html");
    }

    private void askForExperience(QuestTalk talk) {
        if (talk.player().getLevel() >= LEVEL_FOR_THE_NORTH) {
            talk.open("30657-01.html");
            return;
        }

        if (talk.progress().isAtStep(MEET_SERESIN)) {
            talk.progress().advanceTo(GAIN_EXPERIENCE);
        }
        talk.open("30657-02.html");
    }

    private void setOutForTheNorth(QuestClick click) {
        final Player player = click.player();
        if ((player.getLevel() < LEVEL_FOR_THE_NORTH) || !items.take(player, LETTER_TO_SERESIN, 1)) {
            click.openNothingHere();
            return;
        }

        items.give(player, LETTER_TO_DWARF, 1);
        items.give(player, LETTER_TO_ORC, 1);
        click.progress().advanceTo(MEET_KAKAI);
        click.open("30657-03.html");
    }

    private void showTheLetterToTheOrcs(QuestClick click) {
        if (!items.take(click.player(), LETTER_TO_ORC, 1)) {
            click.openNothingHere();
            return;
        }

        items.give(click.player(), LETTER_TO_MANAKIA, 1);
        click.progress().advanceTo(MEET_MANAKIA);
        click.open("30565-02.html");
    }

    private void promiseToHelpManakia(QuestClick click) {
        if (!items.take(click.player(), LETTER_TO_MANAKIA, 1)) {
            click.openNothingHere();
            return;
        }

        click.progress().advanceTo(HUNT_FOR_THE_PARASITES);
        click.open("30515-02.html");
    }

    private void collectParasites(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), PARASITE_OF_LOTA, 2, PARASITES)) {
            kill.progress().advanceQuietlyTo(BRING_THE_PARASITES);
        }
    }

    private void bringTheParasites(QuestTalk talk) {
        if (!items.take(talk.player(), PARASITE_OF_LOTA, PARASITES)) {
            talk.open("30515-03.html");
            return;
        }

        items.give(talk.player(), LETTER_OF_MANAKIA, 1);
        talk.progress().advanceTo(RETURN_TO_KAKAI);
        talk.open("30515-04.html");
    }

    private void earnTheTrustOfTheOrcs(QuestTalk talk) {
        items.takeAll(talk.player(), LETTER_OF_MANAKIA);
        items.give(talk.player(), SCROLL_OF_ORC_TRUST, 1);
        talk.progress().advanceTo(MEET_LOCKIRIN);
        talk.open("30565-04.html");
    }

    private void showTheLetterToTheDwarves(QuestClick click) {
        if (!items.take(click.player(), LETTER_TO_DWARF, 1)) {
            click.openNothingHere();
            return;
        }

        items.give(click.player(), LETTER_TO_NICHOLA, 1);
        click.progress().advanceTo(MEET_NIKOLA);
        click.open("30531-02.html");
    }

    private void promiseToHelpNikola(QuestClick click) {
        if (!items.take(click.player(), LETTER_TO_NICHOLA, 1)) {
            click.openNothingHere();
            return;
        }

        items.give(click.player(), ORDER_OF_NICHOLA, 1);
        click.progress().advanceTo(HUNT_FOR_THE_HEART);
        click.open("30621-02.html");
    }

    private void takeTheHeart(QuestKill kill) {
        if (!items.has(kill.player(), HEART_OF_PORTA)) {
            items.give(kill.player(), HEART_OF_PORTA, 1);
            kill.progress().advanceTo(BRING_THE_HEART);
        }
    }

    private void bringTheHeart(QuestTalk talk) {
        if (!items.take(talk.player(), HEART_OF_PORTA, 1)) {
            talk.open("30621-03.html");
            return;
        }

        items.takeAll(talk.player(), ORDER_OF_NICHOLA);
        talk.progress().advanceTo(RETURN_TO_LOCKIRIN);
        talk.open("30621-04.html");
    }

    private void earnTheTrustOfTheDwarves(QuestTalk talk) {
        items.give(talk.player(), SCROLL_OF_DWARF_TRUST, 1);
        talk.progress().advanceTo(BRING_THE_LAST_SCROLLS);
        talk.open("30531-04.html");
    }

    private void bringTheLastScrolls(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.hasAll(player, SCROLL_OF_DWARF_TRUST, SCROLL_OF_ORC_TRUST)) {
            talk.openNothingHere();
            return;
        }

        items.takeAll(player, SCROLL_OF_DWARF_TRUST, SCROLL_OF_ORC_TRUST);
        items.give(player, RECOMMENDATION_OF_HOLLIN, 1);
        talk.progress().advanceTo(MEET_BIOTIN);
        talk.open("30191-06.html");
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.has(player, RECOMMENDATION_OF_HOLLIN)) {
            talk.openNothingHere();
            return;
        }

        items.rewardAdena(player, 252_212);
        items.give(player, MARK_OF_TRUST, 1);
        quests.rewardExperience(player, 1_390_298, 92_782);
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("30031-01.html");
    }
}
