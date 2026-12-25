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
package app.l2nx.highfive.scripts.quests.Q00415_PathOfTheOrcMonk;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.type.WeaponType;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.scripts.quests.LoneFight;
import java.util.List;
import java.util.Map;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Path Of The Orc Monk (415)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00415_PathOfTheOrcMonk implements Script {
    // NPCs
    private static final int PREFECT_KASMAN = 30501;
    private static final int GANTAKI_ZU_URUTU = 30587;
    private static final int KHAVATARI_ROSHEEK = 30590;
    private static final int KHAVATARI_TORUKU = 30591;
    private static final int SEER_MOIRA = 31979;
    private static final int KHAVATARI_AREN = 32056;

    // Items
    private static final int POMEGRANATE = 1593;
    private static final int LEATHER_POUCH_1ST = 1594;
    private static final int LEATHER_POUCH_2ND = 1595;
    private static final int LEATHER_POUCH_3RD = 1596;
    private static final int LEATHER_POUCH_1ST_FULL = 1597;
    private static final int LEATHER_POUCH_2ND_FULL = 1598;
    private static final int LEATHER_POUCH_3RD_FULL = 1599;
    private static final int KASHA_BEAR_CLAW = 1600;
    private static final int KASHA_BLADE_SPIDER_TALON = 1601;
    private static final int SCARLET_SALAMANDER_SCALE = 1602;
    private static final int FIERY_SPIRIT_SCROLL = 1603;
    private static final int ROSHEEKS_LETTER = 1604;
    private static final int GANTAKIS_LETTRT_OF_RECOMMENDATION = 1605;
    private static final int FIG = 1606;
    private static final int LEATHER_POUCH_4TF = 1607;
    private static final int LEATHER_POUCH_4TF_FULL = 1608;
    private static final int VUKU_ORK_TUSK = 1609;
    private static final int RATMAN_FANG = 1610;
    private static final int LANGK_LIZARDMAN_TOOTH = 1611;
    private static final int FELIM_LIZARDMAN_TOOTH = 1612;
    private static final int IRON_WILL_SCROLL = 1613;
    private static final int TORUKUS_LETTER = 1614;
    private static final int KASHA_SPIDERS_TOOTH = 8545;
    private static final int HORN_OF_BAAR_DRE_VANUL = 8546;

    // Reward
    private static final int KHAVATARI_TOTEM = 1615;

    // Monsters
    private static final int FELIM_LIZARDMAN_WARRIOR = 20014;
    private static final int VUKU_ORC_FIGHTER = 20017;
    private static final int LANGK_LIZZARDMAN_WARRIOR = 20024;
    private static final int RATMAN_WARRIOR = 20359;
    private static final int SCARLET_SALAMANDER = 20415;
    private static final int KASHA_FANG_SPIDER = 20476;
    private static final int KASHA_BLADE_SPIDER = 20478;
    private static final int KASHA_BEAR = 20479;
    private static final int BAAR_DRE_VANUL = 21118;

    // Misc
    private static final int MIN_LEVEL = 18;
    private static final int TEETH = 6;

    /** The page that leads to the errand. */
    private static final String INVITATION = "30587-05.htm";

    // Steps
    private static final int MEET_ROSHEEK = 1;
    private static final int HUNT_THE_BEARS = 2;
    private static final int BRING_THE_CLAWS = 3;
    private static final int HUNT_THE_BLADE_SPIDERS = 4;
    private static final int BRING_THE_TALONS = 5;
    private static final int HUNT_THE_SALAMANDERS = 6;
    private static final int BRING_THE_SCALES = 7;
    private static final int RETURN_TO_GANTAKI = 8;
    private static final int MEET_KASMAN = 9;
    private static final int MEET_TORUKU = 10;
    private static final int PASS_THE_TRIAL_OF_IRON = 11;
    private static final int RETURN_TO_TORUKU = 12;
    private static final int RETURN_TO_KASMAN = 13;
    private static final int MEET_AREN = 14;
    private static final int HUNT_THE_SPIDERS = 15;
    private static final int BRING_THE_TEETH = 16;
    private static final int HUNT_BAAR_DRE_VANUL = 17;
    private static final int BRING_THE_HORN = 18;
    private static final int MEET_MOIRA = 19;
    private static final int THINK_OF_THE_ZENITH = 20;

    private static final List<Errand> ERRANDS = List.of(
            Errand.builder()
                    .master(KHAVATARI_ROSHEEK)
                    .hunt(HUNT_THE_BEARS)
                    .wayBack(BRING_THE_CLAWS)
                    .next(HUNT_THE_BLADE_SPIDERS)
                    .trophies(Map.of(KASHA_BEAR, KASHA_BEAR_CLAW))
                    .ofEach(5)
                    .pouch(LEATHER_POUCH_1ST)
                    .fullPouch(LEATHER_POUCH_1ST_FULL)
                    .goods(List.of(LEATHER_POUCH_2ND))
                    .unfinishedPage("30590-02.html")
                    .finishedPage("30590-03.html")
                    .build(),
            Errand.builder()
                    .master(KHAVATARI_ROSHEEK)
                    .hunt(HUNT_THE_BLADE_SPIDERS)
                    .wayBack(BRING_THE_TALONS)
                    .next(HUNT_THE_SALAMANDERS)
                    .trophies(Map.of(KASHA_BLADE_SPIDER, KASHA_BLADE_SPIDER_TALON))
                    .ofEach(5)
                    .pouch(LEATHER_POUCH_2ND)
                    .fullPouch(LEATHER_POUCH_2ND_FULL)
                    .goods(List.of(LEATHER_POUCH_3RD))
                    .unfinishedPage("30590-04.html")
                    .finishedPage("30590-05.html")
                    .build(),
            Errand.builder()
                    .master(KHAVATARI_ROSHEEK)
                    .hunt(HUNT_THE_SALAMANDERS)
                    .wayBack(BRING_THE_SCALES)
                    .next(RETURN_TO_GANTAKI)
                    .trophies(Map.of(SCARLET_SALAMANDER, SCARLET_SALAMANDER_SCALE))
                    .ofEach(5)
                    .pouch(LEATHER_POUCH_3RD)
                    .fullPouch(LEATHER_POUCH_3RD_FULL)
                    .goods(List.of(FIERY_SPIRIT_SCROLL, ROSHEEKS_LETTER))
                    .unfinishedPage("30590-06.html")
                    .finishedPage("30590-07.html")
                    .build(),
            Errand.builder()
                    .master(KHAVATARI_TORUKU)
                    .hunt(PASS_THE_TRIAL_OF_IRON)
                    .wayBack(RETURN_TO_TORUKU)
                    .next(RETURN_TO_KASMAN)
                    .trophies(Map.of(
                            FELIM_LIZARDMAN_WARRIOR, FELIM_LIZARDMAN_TOOTH,
                            VUKU_ORC_FIGHTER, VUKU_ORK_TUSK,
                            LANGK_LIZZARDMAN_WARRIOR, LANGK_LIZARDMAN_TOOTH,
                            RATMAN_WARRIOR, RATMAN_FANG))
                    .ofEach(3)
                    .pouch(LEATHER_POUCH_4TF)
                    .fullPouch(LEATHER_POUCH_4TF_FULL)
                    .goods(List.of(IRON_WILL_SCROLL, TORUKUS_LETTER))
                    .unfinishedPage("30591-02.html")
                    .finishedPage("30591-03.html")
                    .build());

    private final Quests quests;
    private final Items items;
    private final ScriptState<LoneFight> fights = ScriptState.of(LoneFight.class, LoneFight::new);

    /**
     * A master wants a pouch full of trophies.
     *
     * @param trophies by the monster that has them
     * @param goods for the full pouch
     */
    @Builder(toBuilder = true)
    private record Errand(
            int master,
            int hunt,
            int wayBack,
            int next,
            Map<Integer, Integer> trophies,
            int ofEach,
            int pouch,
            int fullPouch,
            List<Integer> goods,
            String unfinishedPage,
            String finishedPage) {}

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 415)
                .items(
                        POMEGRANATE,
                        LEATHER_POUCH_1ST,
                        LEATHER_POUCH_2ND,
                        LEATHER_POUCH_3RD,
                        LEATHER_POUCH_1ST_FULL,
                        LEATHER_POUCH_2ND_FULL,
                        LEATHER_POUCH_3RD_FULL,
                        KASHA_BEAR_CLAW,
                        KASHA_BLADE_SPIDER_TALON,
                        SCARLET_SALAMANDER_SCALE,
                        FIERY_SPIRIT_SCROLL,
                        ROSHEEKS_LETTER,
                        GANTAKIS_LETTRT_OF_RECOMMENDATION,
                        FIG,
                        LEATHER_POUCH_4TF,
                        LEATHER_POUCH_4TF_FULL,
                        VUKU_ORK_TUSK,
                        RATMAN_FANG,
                        LANGK_LIZARDMAN_TOOTH,
                        FELIM_LIZARDMAN_TOOTH,
                        IRON_WILL_SCROLL,
                        TORUKUS_LETTER,
                        KASHA_SPIDERS_TOOTH,
                        HORN_OF_BAAR_DRE_VANUL);

        registerGantaki(quest);
        registerRosheek(quest);
        registerKasman(quest);
        registerToruku(quest);
        registerAren(quest);
        registerMoira(quest);

        on.npc(
                        FELIM_LIZARDMAN_WARRIOR,
                        VUKU_ORC_FIGHTER,
                        LANGK_LIZZARDMAN_WARRIOR,
                        RATMAN_WARRIOR,
                        SCARLET_SALAMANDER,
                        KASHA_FANG_SPIDER,
                        KASHA_BLADE_SPIDER,
                        KASHA_BEAR,
                        BAAR_DRE_VANUL)
                .attack(this::strike);
        for (Errand errand : ERRANDS) {
            quest.talk(errand.master())
                    .atStep(errand.hunt(), errand.wayBack())
                    .run(talk -> handOverThePouch(talk, errand));
            errand.trophies()
                    .forEach((monster, trophy) -> quest.kill(monster)
                            .atStep(errand.hunt(), errand.wayBack())
                            .byKiller()
                            .run(kill -> fillThePouch(kill, errand, trophy)));
        }
    }

    private void registerGantaki(QuestRegistration quest) {
        quest.start(GANTAKI_ZU_URUTU)
                .offer("30587-01.htm")
                .link("ACCEPT", this::answer)
                .requires(click -> INVITATION.equals(answer(click.player())), "30587-02.htm")
                .accept("30587-06.htm", click -> {
                    items.give(click.player(), POMEGRANATE, 1);
                    click.open("30587-06.htm");
                });
        quest.talkAfterwards(GANTAKI_ZU_URUTU, player -> items.has(player, KHAVATARI_TOTEM))
                .open("30587-04.htm");
        quest.talk(GANTAKI_ZU_URUTU).atStep(MEET_ROSHEEK).open("30587-07.html");
        quest.giveAgain(items, GANTAKI_ZU_URUTU, POMEGRANATE, MEET_ROSHEEK);
        quest.talk(GANTAKI_ZU_URUTU)
                .atStep(
                        HUNT_THE_BEARS,
                        BRING_THE_CLAWS,
                        HUNT_THE_BLADE_SPIDERS,
                        BRING_THE_TALONS,
                        HUNT_THE_SALAMANDERS,
                        BRING_THE_SCALES)
                .open("30587-08.html");
        quest.talk(GANTAKI_ZU_URUTU)
                .atStep(RETURN_TO_GANTAKI)
                .run(talk -> talk.open(hasTheFirstScroll(talk.player()) ? "30587-09a.html" : "30587-08.html"));
        quest.link(GANTAKI_ZU_URUTU, "30587-09b.html").atStep(RETURN_TO_GANTAKI).run(this::chooseKasman);
        quest.link(GANTAKI_ZU_URUTU, "30587-09c.html").atStep(RETURN_TO_GANTAKI).run(this::chooseAren);
        quest.talk(GANTAKI_ZU_URUTU).atStep(MEET_KASMAN).open("30587-10.html");
        quest.giveAgain(items, GANTAKI_ZU_URUTU, GANTAKIS_LETTRT_OF_RECOMMENDATION, MEET_KASMAN);
        quest.talk(GANTAKI_ZU_URUTU)
                .atStep(MEET_TORUKU, PASS_THE_TRIAL_OF_IRON, RETURN_TO_TORUKU, RETURN_TO_KASMAN)
                .open("30587-11.html");
        quest.talk(GANTAKI_ZU_URUTU).atStep(MEET_AREN).open("30587-09c.html");
    }

    private void registerRosheek(QuestRegistration quest) {
        quest.talk(KHAVATARI_ROSHEEK).atStep(MEET_ROSHEEK).run(talk -> {
            if (items.take(talk.player(), POMEGRANATE, 1)) {
                items.give(talk.player(), LEATHER_POUCH_1ST, 1);
                talk.progress().advanceQuietlyTo(HUNT_THE_BEARS);
                talk.open("30590-01.html");
            } else {
                talk.openNothingHere();
            }
        });
        quest.talk(KHAVATARI_ROSHEEK).atStep(RETURN_TO_GANTAKI).open("30590-08.html");
        quest.giveAgain(items, KHAVATARI_ROSHEEK, FIERY_SPIRIT_SCROLL, RETURN_TO_GANTAKI);
        quest.giveAgain(items, KHAVATARI_ROSHEEK, ROSHEEKS_LETTER, RETURN_TO_GANTAKI);
        quest.talk(KHAVATARI_ROSHEEK)
                .atStep(
                        MEET_KASMAN,
                        MEET_TORUKU,
                        PASS_THE_TRIAL_OF_IRON,
                        RETURN_TO_TORUKU,
                        RETURN_TO_KASMAN,
                        MEET_AREN,
                        HUNT_THE_SPIDERS,
                        BRING_THE_TEETH,
                        HUNT_BAAR_DRE_VANUL,
                        BRING_THE_HORN,
                        MEET_MOIRA,
                        THINK_OF_THE_ZENITH)
                .open("30590-09.html");
    }

    private void registerKasman(QuestRegistration quest) {
        quest.talk(PREFECT_KASMAN).atStep(MEET_KASMAN).run(talk -> {
            if (items.take(talk.player(), GANTAKIS_LETTRT_OF_RECOMMENDATION, 1)) {
                items.give(talk.player(), FIG, 1);
                talk.progress().advanceQuietlyTo(MEET_TORUKU);
                talk.open("30501-01.html");
            } else {
                talk.openNothingHere();
            }
        });
        quest.talk(PREFECT_KASMAN).atStep(MEET_TORUKU).open("30501-02.html");
        quest.giveAgain(items, PREFECT_KASMAN, FIG, MEET_TORUKU);
        quest.talk(PREFECT_KASMAN)
                .atStep(PASS_THE_TRIAL_OF_IRON, RETURN_TO_TORUKU)
                .open("30501-03.html");
        quest.talk(PREFECT_KASMAN).atStep(RETURN_TO_KASMAN).run(talk -> {
            if (items.has(talk.player(), IRON_WILL_SCROLL)) {
                rewardInFull(talk.player(), talk.progress());
                talk.open("30501-04.html");
            } else {
                talk.openNothingHere();
            }
        });
    }

    private void registerToruku(QuestRegistration quest) {
        quest.talk(KHAVATARI_TORUKU).atStep(MEET_TORUKU).run(talk -> {
            if (items.take(talk.player(), FIG, 1)) {
                items.give(talk.player(), LEATHER_POUCH_4TF, 1);
                talk.progress().advanceQuietlyTo(PASS_THE_TRIAL_OF_IRON);
                talk.open("30591-01.html");
            } else {
                talk.openNothingHere();
            }
        });
        quest.talk(KHAVATARI_TORUKU).atStep(RETURN_TO_KASMAN).open("30591-04.html");
        quest.giveAgain(items, KHAVATARI_TORUKU, IRON_WILL_SCROLL, RETURN_TO_KASMAN);
    }

    private void registerAren(QuestRegistration quest) {
        quest.talk(KHAVATARI_AREN).atStep(MEET_AREN).open("32056-01.html");
        quest.link(KHAVATARI_AREN, "32056-02.html").atStep(MEET_AREN).open();
        quest.link(KHAVATARI_AREN, "32056-03.html").atStep(MEET_AREN).run(click -> {
            click.progress().advanceQuietlyTo(HUNT_THE_SPIDERS);
            click.open("32056-03.html");
        });
        quest.kill(KASHA_FANG_SPIDER, KASHA_BLADE_SPIDER)
                .atStep(HUNT_THE_SPIDERS, BRING_THE_TEETH)
                .byKiller()
                .run(this::pullATooth);
        quest.talk(KHAVATARI_AREN).atStep(HUNT_THE_SPIDERS, BRING_THE_TEETH).run(talk -> {
            if (items.take(talk.player(), KASHA_SPIDERS_TOOTH, TEETH)) {
                talk.progress().advanceQuietlyTo(HUNT_BAAR_DRE_VANUL);
                talk.open("32056-05.html");
            } else {
                talk.open("32056-04.html");
            }
        });
        quest.kill(BAAR_DRE_VANUL)
                .atStep(HUNT_BAAR_DRE_VANUL, BRING_THE_HORN)
                .byKiller()
                .run(this::winTheHorn);
        quest.talk(KHAVATARI_AREN)
                .atStep(HUNT_BAAR_DRE_VANUL, BRING_THE_HORN)
                .run(talk -> talk.open(
                        items.has(talk.player(), HORN_OF_BAAR_DRE_VANUL) ? "32056-07.html" : "32056-06.html"));
        quest.link(KHAVATARI_AREN, "32056-08.html")
                .atStep(HUNT_BAAR_DRE_VANUL, BRING_THE_HORN)
                .run(this::handOverTheHorn);
        quest.talk(KHAVATARI_AREN).atStep(MEET_MOIRA, THINK_OF_THE_ZENITH).open("32056-09.html");
    }

    private void registerMoira(QuestRegistration quest) {
        quest.talk(SEER_MOIRA).atStep(MEET_MOIRA, THINK_OF_THE_ZENITH).open("31979-01.html");
        quest.link(SEER_MOIRA, "31979-02.html")
                .atStep(MEET_MOIRA, THINK_OF_THE_ZENITH)
                .open();
        quest.link(SEER_MOIRA, "31979-03.html")
                .atStep(MEET_MOIRA, THINK_OF_THE_ZENITH)
                .run(click -> {
                    rewardByHalf(click.player(), click.progress());
                    click.open("31979-03.html");
                });
        quest.link(SEER_MOIRA, "31979-04.html")
                .atStep(MEET_MOIRA, THINK_OF_THE_ZENITH)
                .run(click -> {
                    click.progress().advanceQuietlyTo(THINK_OF_THE_ZENITH);
                    click.open("31979-04.html");
                });
    }

    private String answer(Player player) {
        if (player.getPlayerClass() == PlayerClass.ORC_MONK) {
            return "30587-02a.htm";
        }
        if (player.getPlayerClass() != PlayerClass.ORC_FIGHTER) {
            return "30587-02.htm";
        }
        if (player.getLevel() < MIN_LEVEL) {
            return "30587-03.htm";
        }
        return items.has(player, KHAVATARI_TOTEM) ? "30587-04.htm" : INVITATION;
    }

    private void strike(Attack hit) {
        if (quests.of(hit.player(), getClass()).isStarted()) {
            fights.of(hit.npc()).strike(hit.player(), isWithoutAWeapon(hit.player()));
        }
    }

    /** Weapons for the fists are allowed. */
    private static boolean isWithoutAWeapon(Player player) {
        final Item weapon = player.getActiveWeaponInstance();
        return (weapon == null)
                || (weapon.getItemType() == WeaponType.FIST)
                || (weapon.getItemType() == WeaponType.DUALFIST);
    }

    private void fillThePouch(QuestKill kill, Errand errand, int trophy) {
        final Player player = kill.player();
        if (!fights.of(kill.npc()).isWonBy(player) || items.has(player, errand.fullPouch())) {
            return;
        }

        final boolean complete = items.collectUntil(
                player, kill.npc(), trophy, 1, errand.ofEach(), 1, owner -> hasTheTrophies(owner, errand));
        if (complete) {
            errand.trophies().values().forEach(each -> items.takeAll(player, each));
            items.takeAll(player, errand.pouch());
            items.give(player, errand.fullPouch(), 1);
            kill.progress().advanceQuietlyTo(errand.wayBack());
        }
    }

    private boolean hasTheTrophies(Player player, Errand errand) {
        return errand.trophies().values().stream().allMatch(trophy -> items.count(player, trophy) >= errand.ofEach());
    }

    private void handOverThePouch(QuestTalk talk, Errand errand) {
        if (!items.take(talk.player(), errand.fullPouch(), 1)) {
            talk.open(errand.unfinishedPage());
            return;
        }

        errand.goods().forEach(each -> items.give(talk.player(), each, 1));
        talk.progress().advanceQuietlyTo(errand.next());
        talk.open(errand.finishedPage());
    }

    private boolean hasTheFirstScroll(Player player) {
        return items.hasAll(player, FIERY_SPIRIT_SCROLL, ROSHEEKS_LETTER);
    }

    private void chooseKasman(QuestClick click) {
        if (!hasTheFirstScroll(click.player())) {
            click.openNothingHere();
            return;
        }

        items.takeAll(click.player(), ROSHEEKS_LETTER);
        items.give(click.player(), GANTAKIS_LETTRT_OF_RECOMMENDATION, 1);
        click.progress().advanceQuietlyTo(MEET_KASMAN);
        click.open("30587-09b.html");
    }

    private void chooseAren(QuestClick click) {
        if (!hasTheFirstScroll(click.player())) {
            click.openNothingHere();
            return;
        }

        items.takeAll(click.player(), ROSHEEKS_LETTER);
        click.progress().advanceQuietlyTo(MEET_AREN);
        click.open("30587-09c.html");
    }

    private void pullATooth(QuestKill kill) {
        if (fights.of(kill.npc()).isWonBy(kill.player())
                && items.collect(kill.player(), kill.npc(), KASHA_SPIDERS_TOOTH, 1, TEETH, 0.7)) {
            kill.progress().advanceQuietlyTo(BRING_THE_TEETH);
        }
    }

    private void winTheHorn(QuestKill kill) {
        if (fights.of(kill.npc()).isWonBy(kill.player())
                && items.collect(kill.player(), kill.npc(), HORN_OF_BAAR_DRE_VANUL, 1, 1, 0.9)) {
            kill.progress().advanceQuietlyTo(BRING_THE_HORN);
        }
    }

    private void handOverTheHorn(QuestClick click) {
        if (!items.take(click.player(), HORN_OF_BAAR_DRE_VANUL, 1)) {
            click.openNothingHere();
            return;
        }

        click.progress().advanceQuietlyTo(MEET_MOIRA);
        click.open("32056-08.html");
    }

    /** For who has both scrolls. */
    private void rewardInFull(Player player, QuestProgress progress) {
        items.rewardAdena(player, 163_800);
        if (player.getLevel() >= 20) {
            quests.rewardExperience(player, 320_534, 25_292);
        } else if (player.getLevel() == 19) {
            quests.rewardExperience(player, 456_128, 31_990);
        } else {
            quests.rewardExperience(player, 591_724, 38_688);
        }
        pass(player, progress);
    }

    private void rewardByHalf(Player player, QuestProgress progress) {
        items.rewardAdena(player, 81_900);
        if (player.getLevel() >= 20) {
            quests.rewardExperience(player, 160_267, 12_646);
        } else if (player.getLevel() == 19) {
            quests.rewardExperience(player, 228_064, 15_995);
        } else {
            quests.rewardExperience(player, 295_862, 19_344);
        }
        pass(player, progress);
    }

    private void pass(Player player, QuestProgress progress) {
        items.give(player, KHAVATARI_TOTEM, 1);
        progress.finish();
        quests.celebrate(player);
    }
}
