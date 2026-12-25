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
package app.l2nx.highfive.scripts.quests.Q00416_PathOfTheOrcShaman;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.CalledNpc;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * Path of the Orc Shaman (416)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00416_PathOfTheOrcShaman implements Script {
    // NPCs
    private static final int UMOS = 30502;
    private static final int TATARU_ZU_HESTUI = 30585;
    private static final int HESTUI_TOTEM_SPIRIT = 30592;
    private static final int DUDA_MARA_TOTEM_SPIRIT = 30593;
    private static final int MOIRA = 31979;
    private static final int TOTEM_SPIRIT_OF_GANDI = 32057;
    private static final int DEAD_LEOPARDS_CARCASS = 32090;

    // Items
    private static final int FIRE_CHARM = 1616;
    private static final int KASHA_BEAR_PELT = 1617;
    private static final int KASHA_BLADE_SPIDER_HUSK = 1618;
    private static final int FIRST_FIERY_EGG = 1619;
    private static final int[] OFFERING = {KASHA_BEAR_PELT, KASHA_BLADE_SPIDER_HUSK, FIRST_FIERY_EGG};
    private static final int HESTUI_MASK = 1620;
    private static final int SECOND_FIERY_EGG = 1621;
    private static final int TOTEM_SPIRIT_CLAW = 1622;
    private static final int TATARUS_LETTER = 1623;
    private static final int FLAME_CHARM = 1624;
    private static final int GRIZZLY_BLOOD = 1625;
    private static final int BLOOD_CAULDRON = 1626;
    private static final int SPIRIT_NET = 1627;
    private static final int BOUND_DURKA_SPIRIT = 1628;
    private static final int DURKA_PARASITE = 1629;
    private static final int TOTEM_SPIRIT_BLOOD = 1630;

    // Reward
    private static final int MASK_OF_MEDIUM = 1631;

    // Monsters
    private static final int POISON_SPIDER = 20038;
    private static final int BIND_POISON_SPIDER = 20043;
    private static final int GRIZZLY_BEAR = 20335;
    private static final int SCARLET_SALAMANDER = 20415;
    private static final int KASHA_BLADE_SPIDER = 20478;
    private static final int KASHA_BEAR = 20479;

    // Quest Monsters
    private static final int DURKA_SPIRIT = 27056;
    private static final int BLACK_LEOPARD = 27319;

    // Misc
    private static final int MIN_LEVEL = 18;
    private static final int BLOOD_NEEDED = 3;
    private static final int NO_LIMIT = 0;
    private static final int LEOPARDS_NEEDED = 2;
    private static final int PERCENT_OF_A_WHISPER = 66;
    private static final Duration STAY_OF_DURKA = Duration.ofMinutes(10);
    private static final String BATTLE_AHEAD = "ItemSound.quest_before_battle";

    private static final int PREPARE_THE_OFFERING = 1;
    private static final int BRING_THE_OFFERING = 2;
    private static final int MEET_HESTUI = 3;
    private static final int PERFORM_THE_RITUAL = 4;

    // The names of the spirits
    private static final int MEET_UMOS = 5;
    private static final int HUNT_GRIZZLIES = 6;
    private static final int BRING_THE_BLOOD = 7;
    private static final int MEET_DUDA_MARA = 8;
    private static final int CAPTURE_DURKA = 9;
    private static final int BRING_DURKA = 10;
    private static final int RETURN_TO_UMOS = 11;

    // The wisdom of the spirits
    private static final int MEET_MOIRA = 12;
    private static final int MEET_GANDI = 13;
    private static final int HUNT_LEOPARDS = 14;
    private static final int STUDY_THE_CARCASS = 15;
    private static final int HUNT_ONE_MORE_LEOPARD = 16;
    private static final int LISTEN_TO_THE_CARCASS = 17;
    private static final int HUNT_THE_LAST_LEOPARD = 18;
    private static final int RETURN_TO_THE_CARCASS = 19;
    private static final int RETURN_TO_GANDI = 20;
    private static final int RETURN_TO_MOIRA = 21;

    private static final QuestCounter LEOPARDS_KILLED = QuestCounter.named("leopardsKilled");

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Timers timers;
    private final Speech speech;

    /** Who has found a Durka spirit. */
    private final ScriptState<CalledNpc> calls = ScriptState.of(CalledNpc.class, CalledNpc::new);

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 416)
                .items(
                        FIRE_CHARM,
                        KASHA_BEAR_PELT,
                        KASHA_BLADE_SPIDER_HUSK,
                        FIRST_FIERY_EGG,
                        HESTUI_MASK,
                        SECOND_FIERY_EGG,
                        TOTEM_SPIRIT_CLAW,
                        TATARUS_LETTER,
                        FLAME_CHARM,
                        GRIZZLY_BLOOD,
                        BLOOD_CAULDRON,
                        SPIRIT_NET,
                        BOUND_DURKA_SPIRIT,
                        DURKA_PARASITE,
                        TOTEM_SPIRIT_BLOOD);

        registerTheStart(quest);
        registerTheLanguageOfFlame(quest);
        registerTheErrandsOfUmos(quest);
        registerTheHuntForDurka(quest);
        registerTheWisdomOfGandi(quest);
        registerTheLeopards(quest);
    }

    private void registerTheStart(QuestRegistration quest) {
        quest.start(TATARU_ZU_HESTUI)
                .offer("30585-01.htm")
                .link("START", this::answerToTheWish)
                .requires(click -> click.player().getPlayerClass() != PlayerClass.ORC_SHAMAN, "30585-02.htm")
                .requires(click -> click.player().getPlayerClass() == PlayerClass.ORC_MAGE, "30585-03.htm")
                .requires(click -> click.player().getLevel() >= MIN_LEVEL, "30585-04.htm")
                .requires(click -> !items.has(click.player(), MASK_OF_MEDIUM), "30585-05.htm")
                .accept("30585-07.htm", click -> {
                    items.give(click.player(), FIRE_CHARM, 1);
                    click.open("30585-07.htm");
                });
        quest.talkAfterwards(TATARU_ZU_HESTUI, player -> items.has(player, MASK_OF_MEDIUM))
                .open("30585-05.htm");
    }

    private void registerTheLanguageOfFlame(QuestRegistration quest) {
        gatherTheOffering(quest, SCARLET_SALAMANDER, FIRST_FIERY_EGG);
        gatherTheOffering(quest, KASHA_BLADE_SPIDER, KASHA_BLADE_SPIDER_HUSK);
        gatherTheOffering(quest, KASHA_BEAR, KASHA_BEAR_PELT);
        quest.talk(TATARU_ZU_HESTUI)
                .atStep(PREPARE_THE_OFFERING, BRING_THE_OFFERING)
                .run(this::bringTheOffering);
        quest.talk(TATARU_ZU_HESTUI).atStep(MEET_HESTUI).open("30585-10.html");
        quest.giveAgain(items, TATARU_ZU_HESTUI, HESTUI_MASK, MEET_HESTUI);
        quest.giveAgain(items, TATARU_ZU_HESTUI, SECOND_FIERY_EGG, MEET_HESTUI);

        quest.talk(HESTUI_TOTEM_SPIRIT)
                .atStep(MEET_HESTUI)
                .run(talk -> openFor(talk, "30592-01.html", HESTUI_MASK, SECOND_FIERY_EGG));
        quest.link(HESTUI_TOTEM_SPIRIT, "30592-02.html")
                .atStep(MEET_HESTUI)
                .run(click -> openFor(click, "30592-02.html", HESTUI_MASK, SECOND_FIERY_EGG));
        quest.link(HESTUI_TOTEM_SPIRIT, "30592-03.html").atStep(MEET_HESTUI).run(this::giveTheEgg);
        quest.talk(HESTUI_TOTEM_SPIRIT).atStep(PERFORM_THE_RITUAL).open("30592-04.html");
        quest.giveAgain(items, HESTUI_TOTEM_SPIRIT, TOTEM_SPIRIT_CLAW, PERFORM_THE_RITUAL);
        quest.talk(HESTUI_TOTEM_SPIRIT)
                .atStep(
                        MEET_UMOS,
                        HUNT_GRIZZLIES,
                        BRING_THE_BLOOD,
                        MEET_DUDA_MARA,
                        CAPTURE_DURKA,
                        BRING_DURKA,
                        RETURN_TO_UMOS)
                .open("30592-05.html");

        quest.talk(TATARU_ZU_HESTUI)
                .atStep(PERFORM_THE_RITUAL)
                .run(talk -> openFor(talk, "30585-11.html", TOTEM_SPIRIT_CLAW));
        quest.link(TATARU_ZU_HESTUI, "30585-12.html")
                .atStep(PERFORM_THE_RITUAL)
                .run(click -> openFor(click, "30585-12.html", TOTEM_SPIRIT_CLAW));
        quest.link(TATARU_ZU_HESTUI, "30585-13.html").atStep(PERFORM_THE_RITUAL).run(this::chooseTheNames);
        quest.link(TATARU_ZU_HESTUI, "30585-14.html").atStep(PERFORM_THE_RITUAL).run(this::chooseTheWisdom);
        quest.talk(TATARU_ZU_HESTUI).atStep(MEET_MOIRA).open("30585-14.html");
    }

    private void registerTheErrandsOfUmos(QuestRegistration quest) {
        quest.talk(TATARU_ZU_HESTUI).atStep(MEET_UMOS).open("30585-15.html");
        quest.giveAgain(items, TATARU_ZU_HESTUI, TATARUS_LETTER, MEET_UMOS);
        quest.talk(TATARU_ZU_HESTUI)
                .atStep(HUNT_GRIZZLIES, BRING_THE_BLOOD, MEET_DUDA_MARA, CAPTURE_DURKA, BRING_DURKA, RETURN_TO_UMOS)
                .open("30585-16.html");

        quest.talk(UMOS).atStep(MEET_UMOS).run(this::showTheLetter);
        quest.kill(GRIZZLY_BEAR)
                .atStep(HUNT_GRIZZLIES, BRING_THE_BLOOD)
                .byRandomMember(player -> items.count(player, GRIZZLY_BLOOD) < BLOOD_NEEDED)
                .run(kill -> {
                    if (items.collect(kill.player(), kill.npc(), GRIZZLY_BLOOD, 1, BLOOD_NEEDED)) {
                        kill.progress().advanceQuietlyTo(BRING_THE_BLOOD);
                    }
                });
        quest.talk(UMOS).atStep(HUNT_GRIZZLIES, BRING_THE_BLOOD).run(this::bringTheBlood);
        quest.talk(UMOS).atStep(MEET_DUDA_MARA).open("30502-04.html");
        quest.giveAgain(items, UMOS, BLOOD_CAULDRON, MEET_DUDA_MARA);
        quest.talk(UMOS).atStep(CAPTURE_DURKA, BRING_DURKA).open("30502-05.html");
        quest.talk(UMOS).atStep(RETURN_TO_UMOS).run(talk -> openFor(talk, "30502-06.html", TOTEM_SPIRIT_BLOOD));
        quest.link(UMOS, "30502-07.html").atStep(RETURN_TO_UMOS).run(this::rewardForTheNames);
    }

    private void registerTheHuntForDurka(QuestRegistration quest) {
        quest.talk(DUDA_MARA_TOTEM_SPIRIT)
                .atStep(MEET_DUDA_MARA)
                .run(talk -> openFor(talk, "30593-01.html", BLOOD_CAULDRON));
        quest.link(DUDA_MARA_TOTEM_SPIRIT, "30593-02.html")
                .atStep(MEET_DUDA_MARA)
                .run(click -> openFor(click, "30593-02.html", BLOOD_CAULDRON));
        quest.link(DUDA_MARA_TOTEM_SPIRIT, "30593-03.html")
                .atStep(MEET_DUDA_MARA)
                .run(this::takeTheNet);
        quest.kill(POISON_SPIDER, BIND_POISON_SPIDER)
                .atStep(CAPTURE_DURKA, BRING_DURKA)
                .byRandomMember(player -> !items.has(player, BOUND_DURKA_SPIRIT))
                .run(this::searchTheSpider);
        quest.kill(DURKA_SPIRIT)
                .atStep(CAPTURE_DURKA, BRING_DURKA)
                .byEveryMember()
                .run(this::captureDurka);
        quest.giveAgain(items, DUDA_MARA_TOTEM_SPIRIT, SPIRIT_NET, CAPTURE_DURKA);
        // The old quest left who had caught the spirit at the step of the hunt.
        quest.talk(DUDA_MARA_TOTEM_SPIRIT).atStep(CAPTURE_DURKA, BRING_DURKA).run(this::bringDurka);
        quest.talk(DUDA_MARA_TOTEM_SPIRIT).atStep(RETURN_TO_UMOS).open("30593-06.html");
        quest.giveAgain(items, DUDA_MARA_TOTEM_SPIRIT, TOTEM_SPIRIT_BLOOD, RETURN_TO_UMOS);
    }

    private void registerTheWisdomOfGandi(QuestRegistration quest) {
        quest.talk(MOIRA).atStep(MEET_MOIRA).run(talk -> {
            talk.progress().advanceTo(MEET_GANDI);
            talk.open("31979-01.html");
        });
        quest.talk(MOIRA)
                .atStep(
                        MEET_GANDI,
                        HUNT_LEOPARDS,
                        STUDY_THE_CARCASS,
                        HUNT_ONE_MORE_LEOPARD,
                        LISTEN_TO_THE_CARCASS,
                        HUNT_THE_LAST_LEOPARD)
                .open("31979-02.html");
        quest.talk(TOTEM_SPIRIT_OF_GANDI).atStep(MEET_GANDI).open("32057-01.html");
        quest.link(TOTEM_SPIRIT_OF_GANDI, "32057-02.html")
                .atStep(MEET_GANDI)
                .run(click -> advanceAndOpen(click, HUNT_LEOPARDS, "32057-02.html"));
        quest.talk(TOTEM_SPIRIT_OF_GANDI).atStep(HUNT_LEOPARDS).open("32057-03.html");
        quest.talk(TOTEM_SPIRIT_OF_GANDI).atStep(RETURN_TO_GANDI).open("32057-04.html");
        quest.link(TOTEM_SPIRIT_OF_GANDI, "32057-05.html")
                .atStep(RETURN_TO_GANDI)
                .run(click -> advanceAndOpen(click, RETURN_TO_MOIRA, "32057-05.html"));
        quest.talk(MOIRA).atStep(RETURN_TO_MOIRA).run(this::rewardForTheWisdom);
    }

    private void registerTheLeopards(QuestRegistration quest) {
        quest.kill(BLACK_LEOPARD)
                .atStep(HUNT_LEOPARDS, HUNT_ONE_MORE_LEOPARD, HUNT_THE_LAST_LEOPARD)
                .byRandomMember()
                .run(this::shedTheBlood);
        quest.talk(DEAD_LEOPARDS_CARCASS).atStep(HUNT_LEOPARDS).open("32090-01.html");
        quest.talk(DEAD_LEOPARDS_CARCASS).atStep(STUDY_THE_CARCASS).run(talk -> {
            talk.progress().advanceTo(HUNT_ONE_MORE_LEOPARD);
            talk.open("32090-03.html");
        });
        quest.talk(DEAD_LEOPARDS_CARCASS).atStep(HUNT_ONE_MORE_LEOPARD).open("32090-02.html");
        quest.talk(DEAD_LEOPARDS_CARCASS).atStep(LISTEN_TO_THE_CARCASS).open("32090-04.html");
        quest.link(DEAD_LEOPARDS_CARCASS, "32090-05.html")
                .atStep(LISTEN_TO_THE_CARCASS)
                .open();
        quest.link(DEAD_LEOPARDS_CARCASS, "32090-06.html")
                .atStep(LISTEN_TO_THE_CARCASS)
                .run(click -> advanceAndOpen(click, HUNT_THE_LAST_LEOPARD, "32090-06.html"));
        quest.talk(DEAD_LEOPARDS_CARCASS).atStep(HUNT_THE_LAST_LEOPARD).open("32090-07.html");
        quest.talk(DEAD_LEOPARDS_CARCASS).atStep(RETURN_TO_THE_CARCASS).run(talk -> {
            talk.progress().advanceTo(RETURN_TO_GANDI);
            talk.open("32090-08.html");
        });
    }

    private static void advanceAndOpen(QuestClick click, int step, String page) {
        click.progress().advanceTo(step);
        click.open(page);
    }

    /** @param needed all of them; without one of them the NPC has nothing to say */
    private void openFor(QuestTalk talk, String page, int... needed) {
        if (items.hasAll(talk.player(), needed)) {
            talk.open(page);
        } else {
            talk.openNothingHere();
        }
    }

    private void openFor(QuestClick click, String page, int... needed) {
        if (items.hasAll(click.player(), needed)) {
            click.open(page);
        } else {
            click.openNothingHere();
        }
    }

    private String answerToTheWish(Player player) {
        if (player.getPlayerClass() == PlayerClass.ORC_SHAMAN) {
            return "30585-02.htm";
        }
        if (player.getPlayerClass() != PlayerClass.ORC_MAGE) {
            return "30585-03.htm";
        }
        if (player.getLevel() < MIN_LEVEL) {
            return "30585-04.htm";
        }
        return items.has(player, MASK_OF_MEDIUM) ? "30585-05.htm" : "30585-06.htm";
    }

    private void gatherTheOffering(QuestRegistration quest, int monster, int gift) {
        quest.kill(monster)
                .atStep(PREPARE_THE_OFFERING, BRING_THE_OFFERING)
                .byRandomMember(player -> !items.has(player, gift))
                .run(kill -> {
                    items.collect(kill.player(), kill.npc(), gift, 1, 1);
                    if (items.hasAll(kill.player(), OFFERING)) {
                        kill.progress().advanceQuietlyTo(BRING_THE_OFFERING);
                    }
                });
    }

    private void bringTheOffering(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.hasAll(player, OFFERING)) {
            talk.open("30585-08.html");
            return;
        }

        items.takeAll(player, OFFERING);
        items.takeAll(player, FIRE_CHARM);
        items.give(player, HESTUI_MASK, 1);
        items.give(player, SECOND_FIERY_EGG, 1);
        talk.progress().advanceTo(MEET_HESTUI);
        talk.open("30585-09.html");
    }

    private void giveTheEgg(QuestClick click) {
        final Player player = click.player();
        if (!items.hasAll(player, HESTUI_MASK, SECOND_FIERY_EGG)) {
            click.openNothingHere();
            return;
        }

        items.takeAll(player, HESTUI_MASK, SECOND_FIERY_EGG);
        items.give(player, TOTEM_SPIRIT_CLAW, 1);
        advanceAndOpen(click, PERFORM_THE_RITUAL, "30592-03.html");
    }

    private void chooseTheNames(QuestClick click) {
        if (!items.take(click.player(), TOTEM_SPIRIT_CLAW, 1)) {
            click.openNothingHere();
            return;
        }

        items.give(click.player(), TATARUS_LETTER, 1);
        advanceAndOpen(click, MEET_UMOS, "30585-13.html");
    }

    private void chooseTheWisdom(QuestClick click) {
        if (items.take(click.player(), TOTEM_SPIRIT_CLAW, 1)) {
            advanceAndOpen(click, MEET_MOIRA, "30585-14.html");
        } else {
            click.openNothingHere();
        }
    }

    private void showTheLetter(QuestTalk talk) {
        if (!items.take(talk.player(), TATARUS_LETTER, 1)) {
            talk.openNothingHere();
            return;
        }

        items.give(talk.player(), FLAME_CHARM, 1);
        talk.progress().advanceTo(HUNT_GRIZZLIES);
        talk.open("30502-01.html");
    }

    private void bringTheBlood(QuestTalk talk) {
        final Player player = talk.player();
        if (items.count(player, GRIZZLY_BLOOD) < BLOOD_NEEDED) {
            talk.open("30502-02.html");
            return;
        }

        items.takeAll(player, FLAME_CHARM, GRIZZLY_BLOOD);
        items.give(player, BLOOD_CAULDRON, 1);
        talk.progress().advanceTo(MEET_DUDA_MARA);
        talk.open("30502-03.html");
    }

    private void takeTheNet(QuestClick click) {
        if (!items.take(click.player(), BLOOD_CAULDRON, 1)) {
            click.openNothingHere();
            return;
        }

        items.give(click.player(), SPIRIT_NET, 1);
        advanceAndOpen(click, CAPTURE_DURKA, "30593-03.html");
    }

    private void searchTheSpider(QuestKill kill) {
        final Player player = kill.player();
        if (!isDurkaInside(items.count(player, DURKA_PARASITE))) {
            items.collect(player, kill.npc(), DURKA_PARASITE, 1, NO_LIMIT);
            return;
        }

        items.takeAll(player, DURKA_PARASITE);
        final Npc durka = spawns.spawnNear(DURKA_SPIRIT, kill.npc().getLocation());
        calls.of(durka).set(durka, player);
        timers.with(durka).after(STAY_OF_DURKA, () -> {
            // The kill is told a while after the death.
            if (!durka.isDead()) {
                spawns.despawn(durka);
            }
        });
        player.tell(new SoundPlayed(BATTLE_AHEAD));
    }

    /** The more parasites the player has found, the sooner the spirit shows itself: with eight for certain. */
    private static boolean isDurkaInside(long parasites) {
        if (parasites >= 8) {
            return true;
        }
        if (parasites < 5) {
            return false;
        }
        return ClockBridge.random().nextInt(10) < (parasites == 5 ? 1 : 2);
    }

    private void captureDurka(QuestKill kill) {
        final Player player = kill.player();
        if (!calls.of(kill.npc()).isCalledBy(player) || items.has(player, BOUND_DURKA_SPIRIT)) {
            return;
        }

        items.takeAll(player, DURKA_PARASITE, SPIRIT_NET);
        items.give(player, BOUND_DURKA_SPIRIT, 1);
        kill.progress().advanceTo(BRING_DURKA);
    }

    private void bringDurka(QuestTalk talk) {
        if (!items.take(talk.player(), BOUND_DURKA_SPIRIT, 1)) {
            talk.open("30593-04.html");
            return;
        }

        items.give(talk.player(), TOTEM_SPIRIT_BLOOD, 1);
        talk.progress().advanceTo(RETURN_TO_UMOS);
        talk.open("30593-05.html");
    }

    private void shedTheBlood(QuestKill kill) {
        final QuestProgress progress = kill.progress();
        if (progress.isAtStep(HUNT_LEOPARDS)) {
            final int killed = progress.get(LEOPARDS_KILLED) + 1;
            progress.set(LEOPARDS_KILLED, killed);
            if (killed >= LEOPARDS_NEEDED) {
                progress.advanceTo(STUDY_THE_CARCASS);
                whisper(kill, NpcStringId.MY_DEAR_FRIEND_OF_S1_WHO_HAS_GONE_ON_AHEAD_OF_ME);
            }
        } else if (progress.isAtStep(HUNT_ONE_MORE_LEOPARD)) {
            progress.advanceTo(LISTEN_TO_THE_CARCASS);
            whisper(
                    kill,
                    NpcStringId.LISTEN_TO_TEJAKAR_GANDI_YOUNG_OROKA_THE_SPIRIT_OF_THE_SLAIN_LEOPARD_IS_CALLING_YOU_S1);
        } else {
            progress.advanceTo(RETURN_TO_THE_CARCASS);
        }
    }

    private void whisper(QuestKill kill, NpcStringId line) {
        if (ClockBridge.random().nextInt(100) < PERCENT_OF_A_WHISPER) {
            speech.say(kill.npc(), line, kill.player().getName());
        }
    }

    private void rewardForTheNames(QuestClick click) {
        final Player player = click.player();
        if (!items.has(player, TOTEM_SPIRIT_BLOOD)) {
            click.openNothingHere();
            return;
        }

        items.give(player, MASK_OF_MEDIUM, 1);
        if (player.getLevel() >= 20) {
            quests.rewardExperience(player, 320_534, 22_992);
        } else if (player.getLevel() == 19) {
            quests.rewardExperience(player, 456_128, 29_690);
        } else {
            quests.rewardExperience(player, 591_724, 36_388);
        }
        items.rewardAdena(player, 163_800);
        click.progress().finish();
        quests.celebrate(player);
        click.open("30502-07.html");
    }

    private void rewardForTheWisdom(QuestTalk talk) {
        final Player player = talk.player();
        items.give(player, MASK_OF_MEDIUM, 1);
        if (player.getLevel() >= 20) {
            quests.rewardExperience(player, 160_267, 11_496);
        } else if (player.getLevel() == 19) {
            quests.rewardExperience(player, 228_064, 14_845);
        } else {
            quests.rewardExperience(player, 295_862, 18_194);
        }
        items.rewardAdena(player, 81_900);
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("31979-03.html");
    }
}
