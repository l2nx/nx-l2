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
package app.l2nx.highfive.scripts.quests.Q00224_TestOfSagittarius;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.quests.SecondClassDiamonds;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.Set;
import lombok.RequiredArgsConstructor;

/**
 * Test Of Sagittarius (224)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00224_TestOfSagittarius implements Script {
    // NPCs
    private static final int PREFECT_VOKIAN = 30514;
    private static final int SAGITTARIUS_HAMIL = 30626;
    private static final int SIR_ARON_TANFORD = 30653;
    private static final int GUILD_PRESIDENT_BERNARD = 30702;
    private static final int MAGISTER_GAUEN = 30717;

    // Items
    private static final int WOODEN_ARROW = 17;
    private static final int CRESCENT_MOON_BOW = 3028;
    private static final int BERNARDS_INTRODUCTION = 3294;
    private static final int HAMILS_1ST_LETTER = 3295;
    private static final int HAMILS_2ND_LETTER = 3296;
    private static final int HAMILS_3RD_LETTER = 3297;
    private static final int HUNTERS_1ST_RUNE = 3298;
    private static final int HUNTERS_2ND_RUNE = 3299;
    private static final int TALISMAN_OF_KADESH = 3300;
    private static final int TALISMAN_OF_SNAKE = 3301;
    private static final int MITHRIL_CLIP = 3302;
    private static final int STAKATO_CHITIN = 3303;
    private static final int REINFORCED_BOWSTRING = 3304;
    private static final int MANASHENS_HORN = 3305;
    private static final int BLOOD_OF_LIZARDMAN = 3306;

    // Reward
    private static final int MARK_OF_SAGITTARIUS = 3293;
    private static final int DIMENSIONAL_DIAMOND = 7562;

    // Monster
    private static final int ANT = 20079;
    private static final int ANT_CAPTAIN = 20080;
    private static final int ANT_OVERSEER = 20081;
    private static final int ANT_RECRUIT = 20082;
    private static final int ANT_PATROL = 20084;
    private static final int ANT_GUARD = 20086;
    private static final int NOBLE_ANT = 20089;
    private static final int NOBLE_ANT_LEADER = 20090;
    private static final int MARSH_STAKATO_WORKER = 20230;
    private static final int MARSH_STAKATO_SOLDIER = 20232;
    private static final int MARSH_SPIDER = 20233;
    private static final int MARSH_STAKATO_DRONE = 20234;
    private static final int BREKA_ORC_SHAMAN = 20269;
    private static final int BREKA_ORC_OVERLORD = 20270;
    private static final int ROAD_SCAVENGER = 20551;
    private static final int MANASHEN_GARGOYLE = 20563;
    private static final int LETO_LIZARDMAN = 20577;
    private static final int LETO_LIZARDMAN_ARCHER = 20578;
    private static final int LETO_LIZARDMAN_SOLDIER = 20579;
    private static final int LETO_LIZARDMAN_WARRIOR = 20580;
    private static final int LETO_LIZARDMAN_SHAMAN = 20581;
    private static final int LETO_LIZARDMAN_OVERLORD = 20582;

    // Quest Monster
    private static final int SERPENT_DEMON_KADESH = 27090;

    // Misc
    private static final int MIN_LEVEL = 39;
    private static final Set<PlayerClass> CLASSES =
            Set.of(PlayerClass.ROGUE, PlayerClass.ELVEN_SCOUT, PlayerClass.ASSASSIN);

    private static final int MEET_HAMIL = 1;
    private static final int MEET_ARON = 2;
    private static final int SEARCH_THE_ANT_NEST = 3;
    private static final int BRING_THE_RUNES = 4;
    private static final int MEET_VOKIAN = 5;
    private static final int SEARCH_THE_BREKA_ORCS = 6;
    private static final int BRING_THE_TALISMAN = 7;
    private static final int REPORT_TO_HAMIL = 8;
    private static final int MEET_GAUEN = 9;
    private static final int GATHER_THE_MATERIALS = 10;
    private static final int BRING_THE_MATERIALS = 11;
    private static final int SHOW_THE_BOW = 12;
    private static final int HUNT_FOR_KADESH = 13;
    private static final int RETURN = 14;

    private static final int RUNES = 10;
    private static final int[] MATERIALS = {MITHRIL_CLIP, STAKATO_CHITIN, REINFORCED_BOWSTRING, MANASHENS_HORN};
    private static final int ARROWS = 10;
    /** So much blood of the lizardmen lures nobody yet. */
    private static final int HARMLESS_BLOOD = 10;

    private static final int NO_LIMIT = 0;
    private static final Duration STAY_OF_KADESH = Duration.ofMinutes(5);
    private static final String BATTLE_AHEAD = "ItemSound.quest_before_battle";

    private final Quests quests;
    private final Items items;
    private final Timers timers;
    private final Spawns spawns;

    private final ScriptState<Caller> callers = ScriptState.of(Caller.class, Caller::new);

    private static final class Caller {
        private int playerId;
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 224)
                .items(
                        CRESCENT_MOON_BOW,
                        BERNARDS_INTRODUCTION,
                        HAMILS_1ST_LETTER,
                        HAMILS_2ND_LETTER,
                        HAMILS_3RD_LETTER,
                        HUNTERS_1ST_RUNE,
                        HUNTERS_2ND_RUNE,
                        TALISMAN_OF_KADESH,
                        TALISMAN_OF_SNAKE,
                        MITHRIL_CLIP,
                        STAKATO_CHITIN,
                        REINFORCED_BOWSTRING,
                        MANASHENS_HORN,
                        BLOOD_OF_LIZARDMAN);

        quest.start(GUILD_PRESIDENT_BERNARD)
                .requires(player -> CLASSES.contains(player.getPlayerClass()), "30702-02.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30702-01.html")
                .offer("30702-03.htm")
                .accept("ACCEPT", this::begin);
        quest.talk(GUILD_PRESIDENT_BERNARD).atStep(MEET_HAMIL).open("30702-05.html");
        quest.giveAgain(items, GUILD_PRESIDENT_BERNARD, BERNARDS_INTRODUCTION, MEET_HAMIL);

        registerHamil(quest);
        registerAron(quest);
        registerVokian(quest);
        registerGauen(quest);
        registerTheHunt(quest);
    }

    private void registerHamil(QuestRegistration quest) {
        quest.talk(SAGITTARIUS_HAMIL).atStep(MEET_HAMIL).open("30626-01.html");
        quest.link(SAGITTARIUS_HAMIL, "30626-02.html").atStep(MEET_HAMIL).open();
        quest.link(SAGITTARIUS_HAMIL, "30626-03.html").atStep(MEET_HAMIL).run(this::handOverTheIntroduction);
        quest.talk(SAGITTARIUS_HAMIL).atStep(MEET_ARON).open("30626-04.html");
        quest.giveAgain(items, SAGITTARIUS_HAMIL, HAMILS_1ST_LETTER, MEET_ARON);
        quest.talk(SAGITTARIUS_HAMIL).atStep(BRING_THE_RUNES).run(this::showTheRunes);
        quest.link(SAGITTARIUS_HAMIL, "30626-06.html").atStep(BRING_THE_RUNES).open();
        quest.link(SAGITTARIUS_HAMIL, "30626-07.html").atStep(BRING_THE_RUNES).run(this::handOverTheRunes);
        quest.talk(SAGITTARIUS_HAMIL).atStep(MEET_VOKIAN).open("30626-08.html");
        quest.giveAgain(items, SAGITTARIUS_HAMIL, HAMILS_2ND_LETTER, MEET_VOKIAN);
        quest.talk(SAGITTARIUS_HAMIL).atStep(REPORT_TO_HAMIL).run(this::report);
        quest.talk(SAGITTARIUS_HAMIL).atStep(MEET_GAUEN).open("30626-10.html");
        quest.giveAgain(items, SAGITTARIUS_HAMIL, HAMILS_3RD_LETTER, MEET_GAUEN);
        quest.talk(SAGITTARIUS_HAMIL).atStep(SHOW_THE_BOW).run(this::showTheBow);
        quest.talk(SAGITTARIUS_HAMIL).atStep(HUNT_FOR_KADESH).open("30626-12.html");
        quest.talk(SAGITTARIUS_HAMIL).atStep(RETURN).run(this::reward);
    }

    private void registerAron(QuestRegistration quest) {
        quest.talk(SIR_ARON_TANFORD).atStep(MEET_ARON).open("30653-01.html");
        quest.link(SIR_ARON_TANFORD, "30653-02.html")
                .atStep(MEET_ARON)
                .run(click -> showALetter(click, HAMILS_1ST_LETTER, SEARCH_THE_ANT_NEST, "30653-02.html"));
        quest.talk(SIR_ARON_TANFORD).atStep(SEARCH_THE_ANT_NEST).open("30653-03.html");
    }

    private void registerVokian(QuestRegistration quest) {
        quest.talk(PREFECT_VOKIAN).atStep(MEET_VOKIAN).open("30514-01.html");
        quest.link(PREFECT_VOKIAN, "30514-02.html")
                .atStep(MEET_VOKIAN)
                .run(click -> showALetter(click, HAMILS_2ND_LETTER, SEARCH_THE_BREKA_ORCS, "30514-02.html"));
        quest.talk(PREFECT_VOKIAN).atStep(SEARCH_THE_BREKA_ORCS).open("30514-03.html");
        quest.talk(PREFECT_VOKIAN).atStep(BRING_THE_TALISMAN).run(this::bringTheTalisman);
        quest.talk(PREFECT_VOKIAN).atStep(REPORT_TO_HAMIL).open("30514-05.html");
    }

    private void registerGauen(QuestRegistration quest) {
        quest.talk(MAGISTER_GAUEN).atStep(MEET_GAUEN).run(this::askForTheBow);
        quest.talk(MAGISTER_GAUEN)
                .atStep(GATHER_THE_MATERIALS, BRING_THE_MATERIALS)
                .run(this::bringTheMaterials);
        quest.talk(MAGISTER_GAUEN).atStep(SHOW_THE_BOW, HUNT_FOR_KADESH, RETURN).run(this::talkAboutTheBow);
    }

    /** What the player has destroyed can be hunted for again, so each hunt goes on until it is handed over. */
    private void registerTheHunt(QuestRegistration quest) {
        quest.kill(ANT, ANT_CAPTAIN, ANT_OVERSEER, ANT_RECRUIT, ANT_PATROL, ANT_GUARD, NOBLE_ANT, NOBLE_ANT_LEADER)
                .atStep(SEARCH_THE_ANT_NEST, BRING_THE_RUNES)
                .byKiller()
                .run(kill -> {
                    if (items.collect(kill.player(), kill.npc(), HUNTERS_1ST_RUNE, 1, RUNES)) {
                        kill.progress().advanceQuietlyTo(BRING_THE_RUNES);
                    }
                });
        quest.kill(BREKA_ORC_SHAMAN, BREKA_ORC_OVERLORD)
                .atStep(SEARCH_THE_BREKA_ORCS, BRING_THE_TALISMAN)
                .byKiller()
                .run(this::searchABrekaOrc);

        findAMaterial(quest, MITHRIL_CLIP, ROAD_SCAVENGER);
        findAMaterial(quest, STAKATO_CHITIN, MARSH_STAKATO_WORKER, MARSH_STAKATO_SOLDIER, MARSH_STAKATO_DRONE);
        findAMaterial(quest, REINFORCED_BOWSTRING, MARSH_SPIDER);
        findAMaterial(quest, MANASHENS_HORN, MANASHEN_GARGOYLE);

        quest.kill(
                        LETO_LIZARDMAN,
                        LETO_LIZARDMAN_ARCHER,
                        LETO_LIZARDMAN_SOLDIER,
                        LETO_LIZARDMAN_WARRIOR,
                        LETO_LIZARDMAN_SHAMAN,
                        LETO_LIZARDMAN_OVERLORD)
                .atStep(HUNT_FOR_KADESH, RETURN)
                .byKiller()
                .run(this::spillBlood);
        quest.kill(SERPENT_DEMON_KADESH)
                .atStep(HUNT_FOR_KADESH, RETURN)
                .byEveryMember()
                .run(this::kadeshDied);
    }

    private void findAMaterial(QuestRegistration quest, int material, int... prey) {
        quest.kill(prey)
                .atStep(GATHER_THE_MATERIALS, BRING_THE_MATERIALS)
                .byKiller()
                .run(kill -> {
                    final Player player = kill.player();
                    if (items.has(player, material)) {
                        return;
                    }

                    items.give(player, material, 1);
                    if (items.hasAll(player, MATERIALS)) {
                        kill.progress().advanceTo(BRING_THE_MATERIALS);
                    } else {
                        quests.playFound(player);
                    }
                });
    }

    private void begin(QuestClick click) {
        final Player player = click.player();
        quests.playMilestone(player);
        items.give(player, BERNARDS_INTRODUCTION, 1);
        if (SecondClassDiamonds.areDueTo(player)) {
            items.give(player, DIMENSIONAL_DIAMOND, 96);
            SecondClassDiamonds.given(player);
            click.open("30702-04a.htm");
        } else {
            click.open("30702-04.htm");
        }
    }

    private void handOverTheIntroduction(QuestClick click) {
        if (!items.take(click.player(), BERNARDS_INTRODUCTION, 1)) {
            click.openNothingHere();
            return;
        }

        items.give(click.player(), HAMILS_1ST_LETTER, 1);
        click.progress().advanceTo(MEET_ARON);
        click.open("30626-03.html");
    }

    private void showALetter(QuestClick click, int letter, int nextStep, String page) {
        if (!items.take(click.player(), letter, 1)) {
            click.openNothingHere();
            return;
        }

        click.progress().advanceTo(nextStep);
        click.open(page);
    }

    private void showTheRunes(QuestTalk talk) {
        if (items.count(talk.player(), HUNTERS_1ST_RUNE) >= RUNES) {
            talk.open("30626-05.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void handOverTheRunes(QuestClick click) {
        final Player player = click.player();
        if (items.count(player, HUNTERS_1ST_RUNE) < RUNES) {
            click.openNothingHere();
            return;
        }

        items.takeAll(player, HUNTERS_1ST_RUNE);
        items.give(player, HAMILS_2ND_LETTER, 1);
        click.progress().advanceTo(MEET_VOKIAN);
        click.open("30626-07.html");
    }

    /** The talisman comes with the last rune, and once more with the next orc when the player has lost it. */
    private void searchABrekaOrc(QuestKill kill) {
        final Player player = kill.player();
        if (!items.has(player, TALISMAN_OF_SNAKE) && items.collect(player, kill.npc(), HUNTERS_2ND_RUNE, 1, RUNES)) {
            items.give(player, TALISMAN_OF_SNAKE, 1);
            kill.progress().advanceQuietlyTo(BRING_THE_TALISMAN);
        }
    }

    private void bringTheTalisman(QuestTalk talk) {
        if (!items.take(talk.player(), TALISMAN_OF_SNAKE, 1)) {
            talk.open("30514-03.html");
            return;
        }

        talk.progress().advanceTo(REPORT_TO_HAMIL);
        talk.open("30514-04.html");
    }

    private void report(QuestTalk talk) {
        items.takeAll(talk.player(), HUNTERS_2ND_RUNE);
        items.give(talk.player(), HAMILS_3RD_LETTER, 1);
        talk.progress().advanceTo(MEET_GAUEN);
        talk.open("30626-09.html");
    }

    private void askForTheBow(QuestTalk talk) {
        if (!items.take(talk.player(), HAMILS_3RD_LETTER, 1)) {
            talk.openNothingHere();
            return;
        }

        talk.progress().advanceTo(GATHER_THE_MATERIALS);
        talk.open("30717-01.html");
    }

    private void bringTheMaterials(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.hasAll(player, MATERIALS)) {
            talk.open("30717-03.html");
            return;
        }

        items.takeAll(player, MATERIALS);
        items.give(player, WOODEN_ARROW, ARROWS);
        items.give(player, CRESCENT_MOON_BOW, 1);
        talk.progress().advanceTo(SHOW_THE_BOW);
        talk.open("30717-02.html");
    }

    /** The bow can go to another character of the player, so it is not given again but restored anew. */
    private void talkAboutTheBow(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.owns(player, CRESCENT_MOON_BOW) && !items.has(player, TALISMAN_OF_KADESH)) {
            talk.progress().advanceTo(GATHER_THE_MATERIALS);
            talk.open("30717-03.html");
        } else if (talk.progress().isAtStep(SHOW_THE_BOW)) {
            talk.open("30717-04.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void showTheBow(QuestTalk talk) {
        if (!items.has(talk.player(), CRESCENT_MOON_BOW)) {
            talk.openNothingHere();
            return;
        }

        talk.progress().advanceTo(HUNT_FOR_KADESH);
        talk.open("30626-11.html");
    }

    /** The more blood, the likelier Kadesh comes for it. */
    private void spillBlood(QuestKill kill) {
        final Player player = kill.player();
        if (items.has(player, TALISMAN_OF_KADESH)) {
            return;
        }

        final long scent = (items.count(player, BLOOD_OF_LIZARDMAN) - HARMLESS_BLOOD) * 5;
        if (scent > ClockBridge.random().nextInt(100)) {
            items.takeAll(player, BLOOD_OF_LIZARDMAN);
            callKadesh(kill.npc().getLocation(), player);
            player.tell(new SoundPlayed(BATTLE_AHEAD));
        } else {
            items.collect(player, kill.npc(), BLOOD_OF_LIZARDMAN, 1, NO_LIMIT);
        }
    }

    private void callKadesh(Location place, Player caller) {
        final Npc kadesh = spawns.spawnNear(SERPENT_DEMON_KADESH, place);
        callers.of(kadesh).playerId = caller.getObjectId();
        timers.with(kadesh).after(STAY_OF_KADESH, () -> {
            // The kill is told a while after the death.
            if (!kadesh.isDead()) {
                spawns.despawn(kadesh);
            }
        });
    }

    /** Only the bow ends him, any other weapon brings him back. */
    private void kadeshDied(QuestKill kill) {
        final Player player = kill.player();
        if ((callers.of(kill.npc()).playerId != player.getObjectId()) || items.has(player, TALISMAN_OF_KADESH)) {
            return;
        }

        if (kill.npc().getKillingBlowWeapon() == CRESCENT_MOON_BOW) {
            items.give(player, TALISMAN_OF_KADESH, 1);
            kill.progress().advanceTo(RETURN);
        } else {
            callKadesh(kill.npc().getLocation(), player);
        }
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.has(player, TALISMAN_OF_KADESH)) {
            talk.open("30626-12.html");
            return;
        }

        items.rewardAdena(player, 161_806);
        items.give(player, MARK_OF_SAGITTARIUS, 1);
        quests.rewardExperience(player, 894_888, 61_408);
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("30626-13.html");
    }
}
