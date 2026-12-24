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
package app.l2nx.highfive.scripts.quests.Q00234_FatesWhisper;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Fate's Whisper (234)
 * @author Zealar
 */
@RequiredArgsConstructor
public final class Q00234_FatesWhisper implements Script {
    // NPCs
    private static final int ZENKIN = 30178;
    private static final int CLIFF = 30182;
    private static final int MASTER_KASPAR = 30833;
    private static final int HEAD_BLACKSMITH_FERRIS = 30847;
    private static final int MAESTRO_LEORIN = 31002;
    private static final int COFFER_OF_THE_DEAD = 31027;
    private static final int CHEST_OF_KERNON = 31028;
    private static final int CHEST_OF_GOLKONDA = 31029;
    private static final int CHEST_OF_HALLATE = 31030;

    // Quest Items
    private static final int BLOODY_FABRIC = 14361;
    private static final int WHITE_FABRIC = 14362;
    private static final int STAR_OF_DESTINY = 5011;
    private static final int PIPETTE_KNIFE = 4665;
    private static final int REIRIAS_SOULORB = 4666;
    private static final int KERNONS_INFERNIUM_SCEPTER = 4667;
    private static final int GOLKONDAS_INFERNIUM_SCEPTER = 4668;
    private static final int HALLATES_INFERNIUM_SCEPTER = 4669;
    private static final int MAESTRO_REORINS_HAMMER = 4670;
    private static final int MAESTRO_REORINS_MOLD = 4671;
    private static final int INFERNIUM_VARNISH = 4672;
    private static final int RED_PIPETTE_KNIFE = 4673;

    // Other Items
    private static final int CRYSTAL_B = 1460;

    // Monsters
    private static final int PLATINUM_TRIBE_GRUNT = 20823;
    private static final int PLATINUM_TRIBE_ARCHER = 20826;
    private static final int PLATINUM_TRIBE_WARRIOR = 20827;
    private static final int PLATINUM_TRIBE_SHAMAN = 20828;
    private static final int PLATINUM_TRIBE_LORD = 20829;
    private static final int GUARDIAN_ANGEL = 20830;
    private static final int SEAL_ANGEL = 20831;
    private static final int SEAL_ANGEL_R = 20860;

    private static final int DOMB_DEATH_CABRIO = 25035;
    private static final int KERNON = 25054;
    private static final int GOLKONDA_LONGHORN = 25126;
    private static final int HALLATE_THE_DEATH_LORD = 25220;
    private static final int BAIUM = 29020;

    // B-grade
    private static final int SWORD_OF_DAMASCUS = 79;
    private static final int SWORD_OF_DAMASCUS_FOCUS = 4717;
    private static final int SWORD_OF_DAMASCUS_CRT_DAMAGE = 4718;
    private static final int SWORD_OF_DAMASCUS_HASTE = 4719;
    private static final int HAZARD_BOW = 287;
    private static final int HAZARD_BOW_GUIDENCE = 4828;
    private static final int HAZARD_BOW_QUICKRECOVERY = 4829;
    private static final int HAZARD_BOW_CHEAPSHOT = 4830;
    private static final int LANCIA = 97;
    private static final int LANCIA_ANGER = 4858;
    private static final int LANCIA_CRT_STUN = 4859;
    private static final int LANCIA_LONGBLOW = 4860;
    private static final int ART_OF_BATTLE_AXE = 175;
    private static final int ART_OF_BATTLE_AXE_HEALTH = 4753;
    private static final int ART_OF_BATTLE_AXE_RSK_FOCUS = 4754;
    private static final int ART_OF_BATTLE_AXE_HASTE = 4755;
    private static final int STAFF_OF_EVIL_SPRIT = 210;
    private static final int STAFF_OF_EVIL_SPRIT_MAGICFOCUS = 4900;
    private static final int STAFF_OF_EVIL_SPRIT_MAGICBLESSTHEBODY = 4901;
    private static final int STAFF_OF_EVIL_SPRIT_MAGICPOISON = 4902;
    private static final int DEMONS_SWORD = 234;
    private static final int DEMONS_SWORD_CRT_BLEED = 4780;
    private static final int DEMONS_SWORD_CRT_POISON = 4781;
    private static final int DEMONS_SWORD_MIGHTMOTAL = 4782;
    private static final int BELLION_CESTUS = 268;
    private static final int BELLION_CESTUS_CRT_DRAIN = 4804;
    private static final int BELLION_CESTUS_CRT_POISON = 4805;
    private static final int BELLION_CESTUS_RSK_HASTE = 4806;
    private static final int DEADMANS_GLORY = 171;
    private static final int DEADMANS_GLORY_ANGER = 4750;
    private static final int DEADMANS_GLORY_HEALTH = 4751;
    private static final int DEADMANS_GLORY_HASTE = 4752;
    private static final int SAMURAI_LONGSWORD_SAMURAI_LONGSWORD = 2626;
    private static final int GUARDIANS_SWORD = 7883;
    private static final int GUARDIANS_SWORD_CRT_DRAIN = 8105;
    private static final int GUARDIANS_SWORD_HEALTH = 8106;
    private static final int GUARDIANS_SWORD_CRT_BLEED = 8107;
    private static final int TEARS_OF_WIZARD = 7889;
    private static final int TEARS_OF_WIZARD_ACUMEN = 8117;
    private static final int TEARS_OF_WIZARD_MAGICPOWER = 8118;
    private static final int TEARS_OF_WIZARD_UPDOWN = 8119;
    private static final int STAR_BUSTER = 7901;
    private static final int STAR_BUSTER_HEALTH = 8132;
    private static final int STAR_BUSTER_HASTE = 8133;
    private static final int STAR_BUSTER_RSK_FOCUS = 8134;
    private static final int BONE_OF_KAIM_VANUL = 7893;
    private static final int BONE_OF_KAIM_VANUL_MANAUP = 8144;
    private static final int BONE_OF_KAIM_VANUL_MAGICSILENCE = 8145;
    private static final int BONE_OF_KAIM_VANUL_UPDOWN = 8146;

    // A-grade
    private static final int TALLUM_BLADE = 80;
    private static final int CARNIUM_BOW = 288;
    private static final int HALBARD = 98;
    private static final int ELEMENTAL_SWORD = 150;
    private static final int DASPARIONS_STAFF = 212;
    private static final int BLOODY_ORCHID = 235;
    private static final int BLOOD_TORNADO = 269;
    private static final int METEOR_SHOWER = 2504;
    private static final int KSHANBERK_KSHANBERK = 5233;
    private static final int INFERNO_MASTER = 7884;
    private static final int EYE_OF_SOUL = 7894;
    private static final int HAMMER_OF_DESTROYER = 7899;

    // Misc
    private static final int MIN_LEVEL = 75;
    private static final int FABRICS = 30;
    private static final int CRYSTALS = 984;
    private static final int VICTORY = 3;
    private static final Duration STAY_OF_A_CHEST = Duration.ofMinutes(2);

    private static final int FREE_THE_SOUL = 1;
    private static final int BRING_THE_SCEPTERS = 2;
    private static final int BRING_THE_VARNISH = 3;
    private static final int BRING_THE_HAMMER = 4;
    private static final int ASK_ZENKIN_FOR_THE_MOLD = 5;
    private static final int MEET_KASPAR = 6;
    private static final int DRAW_THE_BLOOD_OF_BAIUM = 7;
    private static final int STAIN_THE_FABRIC = 8;
    private static final int RETURN_TO_KASPAR = 9;
    private static final int BRING_THE_MOLD = 10;
    private static final int BRING_THE_CRYSTALS = 11;
    private static final int BRING_THE_WEAPON = 12;

    /** The {@link MeltedWeapon#number()} the player has promised. */
    private static final QuestCounter PROMISED_WEAPON = QuestCounter.named("promisedWeapon");

    private static final List<Treasure> TREASURES = List.of(
            Treasure.builder()
                    .boss(DOMB_DEATH_CABRIO)
                    .chest(COFFER_OF_THE_DEAD)
                    .item(REIRIAS_SOULORB)
                    .step(FREE_THE_SOUL)
                    .build(),
            Treasure.builder()
                    .boss(KERNON)
                    .chest(CHEST_OF_KERNON)
                    .item(KERNONS_INFERNIUM_SCEPTER)
                    .step(BRING_THE_SCEPTERS)
                    .build(),
            Treasure.builder()
                    .boss(GOLKONDA_LONGHORN)
                    .chest(CHEST_OF_GOLKONDA)
                    .item(GOLKONDAS_INFERNIUM_SCEPTER)
                    .step(BRING_THE_SCEPTERS)
                    .build(),
            Treasure.builder()
                    .boss(HALLATE_THE_DEATH_LORD)
                    .chest(CHEST_OF_HALLATE)
                    .item(HALLATES_INFERNIUM_SCEPTER)
                    .step(BRING_THE_SCEPTERS)
                    .build());

    private static final List<MeltedWeapon> MELTED_WEAPONS = List.of(
            MeltedWeapon.builder()
                    .number(10)
                    .promisedPage("31002-26.html")
                    .broughtPage("31002-35.html")
                    .missingPage("31002-35a.html")
                    .kinds(List.of(
                            SWORD_OF_DAMASCUS,
                            SWORD_OF_DAMASCUS_FOCUS,
                            SWORD_OF_DAMASCUS_CRT_DAMAGE,
                            SWORD_OF_DAMASCUS_HASTE))
                    .build(),
            MeltedWeapon.builder()
                    .number(11)
                    .promisedPage("31002-26a.html")
                    .broughtPage("31002-43.html")
                    .missingPage("31002-43a.html")
                    .kinds(List.of(SAMURAI_LONGSWORD_SAMURAI_LONGSWORD))
                    .build(),
            MeltedWeapon.builder()
                    .number(12)
                    .promisedPage("31002-27.html")
                    .broughtPage("31002-36.html")
                    .missingPage("31002-36a.html")
                    .kinds(List.of(HAZARD_BOW, HAZARD_BOW_GUIDENCE, HAZARD_BOW_QUICKRECOVERY, HAZARD_BOW_CHEAPSHOT))
                    .build(),
            MeltedWeapon.builder()
                    .number(13)
                    .promisedPage("31002-28.html")
                    .broughtPage("31002-37.html")
                    .missingPage("31002-37a.html")
                    .kinds(List.of(LANCIA, LANCIA_ANGER, LANCIA_CRT_STUN, LANCIA_LONGBLOW))
                    .build(),
            MeltedWeapon.builder()
                    .number(14)
                    .promisedPage("31002-29.html")
                    .broughtPage("31002-38.html")
                    .missingPage("31002-38a.html")
                    .kinds(List.of(
                            ART_OF_BATTLE_AXE,
                            ART_OF_BATTLE_AXE_HEALTH,
                            ART_OF_BATTLE_AXE_RSK_FOCUS,
                            ART_OF_BATTLE_AXE_HASTE))
                    .build(),
            MeltedWeapon.builder()
                    .number(15)
                    .promisedPage("31002-30.html")
                    .broughtPage("31002-39.html")
                    .missingPage("31002-39a.html")
                    .kinds(List.of(
                            STAFF_OF_EVIL_SPRIT,
                            STAFF_OF_EVIL_SPRIT_MAGICFOCUS,
                            STAFF_OF_EVIL_SPRIT_MAGICBLESSTHEBODY,
                            STAFF_OF_EVIL_SPRIT_MAGICPOISON))
                    .build(),
            MeltedWeapon.builder()
                    .number(16)
                    .promisedPage("31002-31.html")
                    .broughtPage("31002-40.html")
                    .missingPage("31002-40a.html")
                    .kinds(List.of(
                            DEMONS_SWORD, DEMONS_SWORD_CRT_BLEED, DEMONS_SWORD_CRT_POISON, DEMONS_SWORD_MIGHTMOTAL))
                    .build(),
            MeltedWeapon.builder()
                    .number(17)
                    .promisedPage("31002-32.html")
                    .broughtPage("31002-41.html")
                    .missingPage("31002-41a.html")
                    .kinds(List.of(
                            BELLION_CESTUS,
                            BELLION_CESTUS_CRT_DRAIN,
                            BELLION_CESTUS_CRT_POISON,
                            BELLION_CESTUS_RSK_HASTE))
                    .build(),
            MeltedWeapon.builder()
                    .number(18)
                    .promisedPage("31002-33.html")
                    .broughtPage("31002-42.html")
                    .missingPage("31002-42a.html")
                    .kinds(List.of(DEADMANS_GLORY, DEADMANS_GLORY_ANGER, DEADMANS_GLORY_HEALTH, DEADMANS_GLORY_HASTE))
                    .build(),
            MeltedWeapon.builder()
                    .number(41)
                    .promisedPage("31002-33a.html")
                    .broughtPage("31002-43b.html")
                    .missingPage("31002-43c.html")
                    .kinds(List.of(
                            GUARDIANS_SWORD,
                            GUARDIANS_SWORD_CRT_DRAIN,
                            GUARDIANS_SWORD_HEALTH,
                            GUARDIANS_SWORD_CRT_BLEED))
                    .build(),
            MeltedWeapon.builder()
                    .number(42)
                    .promisedPage("31002-33b.html")
                    .broughtPage("31002-43d.html")
                    .missingPage("31002-43e.html")
                    .kinds(List.of(
                            TEARS_OF_WIZARD,
                            TEARS_OF_WIZARD_ACUMEN,
                            TEARS_OF_WIZARD_MAGICPOWER,
                            TEARS_OF_WIZARD_UPDOWN))
                    .build(),
            MeltedWeapon.builder()
                    .number(43)
                    .promisedPage("31002-33c.html")
                    .broughtPage("31002-43f.html")
                    .missingPage("31002-43g.html")
                    .kinds(List.of(STAR_BUSTER, STAR_BUSTER_HEALTH, STAR_BUSTER_HASTE, STAR_BUSTER_RSK_FOCUS))
                    .build(),
            MeltedWeapon.builder()
                    .number(44)
                    .promisedPage("31002-33d.html")
                    .broughtPage("31002-43h.html")
                    .missingPage("31002-43i.html")
                    .kinds(List.of(
                            BONE_OF_KAIM_VANUL,
                            BONE_OF_KAIM_VANUL_MANAUP,
                            BONE_OF_KAIM_VANUL_MAGICSILENCE,
                            BONE_OF_KAIM_VANUL_UPDOWN))
                    .build());

    /** In the order of their links and of the pages that hand them over. */
    private static final List<Integer> MASTERPIECES = List.of(
            TALLUM_BLADE,
            CARNIUM_BOW,
            HALBARD,
            ELEMENTAL_SWORD,
            DASPARIONS_STAFF,
            BLOODY_ORCHID,
            BLOOD_TORNADO,
            METEOR_SHOWER,
            KSHANBERK_KSHANBERK,
            INFERNO_MASTER,
            EYE_OF_SOUL,
            HAMMER_OF_DESTROYER);

    private static final int LINK_OF_THE_FIRST_MASTERPIECE = 21;
    private static final int PAGE_OF_THE_FIRST_MASTERPIECE = 44;

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Timers timers;
    private final Speech speech;

    /** What a raid boss leaves in a chest for those at the step. */
    @Builder(toBuilder = true)
    private record Treasure(int boss, int chest, int item, int step) {}

    /**
     * What the maestro melts down for the new weapon.
     *
     * @param number of the link that promises it
     * @param kinds the plain one, which goes first, and those with a special ability
     */
    @Builder(toBuilder = true)
    private record MeltedWeapon(
            int number, String promisedPage, String broughtPage, String missingPage, List<Integer> kinds) {}

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 234)
                .items(
                        BLOODY_FABRIC,
                        WHITE_FABRIC,
                        PIPETTE_KNIFE,
                        REIRIAS_SOULORB,
                        KERNONS_INFERNIUM_SCEPTER,
                        GOLKONDAS_INFERNIUM_SCEPTER,
                        HALLATES_INFERNIUM_SCEPTER,
                        MAESTRO_REORINS_HAMMER,
                        MAESTRO_REORINS_MOLD,
                        INFERNIUM_VARNISH,
                        RED_PIPETTE_KNIFE);

        registerTheOffer(quest);
        registerTheErrandsOfLeorin(quest);
        registerTheNewWeapon(quest);
        registerCliff(quest);
        registerFerris(quest);
        registerZenkin(quest);
        registerKaspar(quest);

        for (Treasure treasure : TREASURES) {
            on.npc(treasure.boss()).kill(kill -> leaveAChest(kill.npc(), treasure.chest()));
            quest.talk(treasure.chest()).atAnyStep().run(talk -> openTheChest(talk, treasure));
        }
        on.npc(BAIUM).attack(this::drawTheBlood);
        quest.kill(
                        PLATINUM_TRIBE_GRUNT,
                        PLATINUM_TRIBE_ARCHER,
                        PLATINUM_TRIBE_WARRIOR,
                        PLATINUM_TRIBE_SHAMAN,
                        PLATINUM_TRIBE_LORD,
                        GUARDIAN_ANGEL,
                        SEAL_ANGEL,
                        SEAL_ANGEL_R)
                .atStep(STAIN_THE_FABRIC, RETURN_TO_KASPAR)
                .byRandomMember(this::hasFabricToStain)
                .run(this::stainAFabric);
    }

    private void registerTheOffer(QuestRegistration quest) {
        quest.start(MAESTRO_LEORIN)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31002-01a.htm")
                .offer("31002-01.htm")
                .pages(
                        "31002-001.html",
                        "31002-002.html",
                        "31002-003.html",
                        "31002-004.html",
                        "31002-005.html",
                        "31002-006.html")
                .link("1", _ -> "31002-02.htm")
                .link("2", _ -> "31002-03.html")
                .link("3", _ -> "31002-04.html")
                .link("4", _ -> "31002-05.html")
                .accept("QUEST_ACCEPTED", click -> click.open("31002-06.html"));
    }

    private void registerTheErrandsOfLeorin(QuestRegistration quest) {
        quest.link(MAESTRO_LEORIN, "31002-07.html", "31002-08.html", "31002-09a.html")
                .atStep(FREE_THE_SOUL)
                .open();
        quest.talk(MAESTRO_LEORIN)
                .atStep(FREE_THE_SOUL)
                .run(talk -> talk.open(items.has(talk.player(), REIRIAS_SOULORB) ? "31002-10.html" : "31002-09.html"));
        quest.link(MAESTRO_LEORIN, "5")
                .atStep(FREE_THE_SOUL)
                .run(click -> handOver(click, "31002-11.html", BRING_THE_SCEPTERS, REIRIAS_SOULORB));

        quest.link(MAESTRO_LEORIN, "31002-11a.html").atStep(BRING_THE_SCEPTERS).open();
        quest.talk(MAESTRO_LEORIN)
                .atStep(BRING_THE_SCEPTERS)
                .run(talk -> talk.open(hasAllScepters(talk.player()) ? "31002-13.html" : "31002-12.html"));
        quest.link(MAESTRO_LEORIN, "6")
                .atStep(BRING_THE_SCEPTERS)
                .run(click -> handOver(
                        click,
                        "31002-14.html",
                        BRING_THE_VARNISH,
                        KERNONS_INFERNIUM_SCEPTER,
                        GOLKONDAS_INFERNIUM_SCEPTER,
                        HALLATES_INFERNIUM_SCEPTER));

        quest.talk(MAESTRO_LEORIN)
                .atStep(BRING_THE_VARNISH)
                .run(talk ->
                        talk.open(items.has(talk.player(), INFERNIUM_VARNISH) ? "31002-16.html" : "31002-15.html"));
        quest.link(MAESTRO_LEORIN, "7")
                .atStep(BRING_THE_VARNISH)
                .run(click -> handOver(click, "31002-17.html", BRING_THE_HAMMER, INFERNIUM_VARNISH));

        quest.talk(MAESTRO_LEORIN)
                .atStep(BRING_THE_HAMMER)
                .run(talk -> talk.open(
                        items.has(talk.player(), MAESTRO_REORINS_HAMMER) ? "31002-19.html" : "31002-18.html"));
        quest.link(MAESTRO_LEORIN, "8")
                .atStep(BRING_THE_HAMMER)
                .run(click -> handOver(click, "31002-20.html", ASK_ZENKIN_FOR_THE_MOLD, MAESTRO_REORINS_HAMMER));

        quest.talk(MAESTRO_LEORIN)
                .atStep(
                        ASK_ZENKIN_FOR_THE_MOLD,
                        MEET_KASPAR,
                        DRAW_THE_BLOOD_OF_BAIUM,
                        STAIN_THE_FABRIC,
                        RETURN_TO_KASPAR)
                .open("31002-21.html");
        quest.talk(MAESTRO_LEORIN).atStep(BRING_THE_MOLD).run(talk -> {
            if (items.has(talk.player(), MAESTRO_REORINS_MOLD)) {
                talk.open("31002-22.html");
            } else {
                talk.openNothingHere();
            }
        });
        quest.link(MAESTRO_LEORIN, "9")
                .atStep(BRING_THE_MOLD)
                .run(click -> handOver(click, "31002-23.html", BRING_THE_CRYSTALS, MAESTRO_REORINS_MOLD));
    }

    private void registerTheNewWeapon(QuestRegistration quest) {
        quest.talk(MAESTRO_LEORIN)
                .atStep(BRING_THE_CRYSTALS)
                .run(talk -> talk.open(
                        items.count(talk.player(), CRYSTAL_B) >= CRYSTALS ? "31002-25.html" : "31002-24.html"));
        quest.link(
                        MAESTRO_LEORIN,
                        "31002-25a.html",
                        "31002-25b.html",
                        "31002-25c.html",
                        "31002-25d.html",
                        "31002-25e.html",
                        "31002-25f.html",
                        "31002-25g.html",
                        "31002-25h.html",
                        "31002-25i.html",
                        "31002-25j.html",
                        "31002-25k.html",
                        "31002-25l.html",
                        "31002-25m.html",
                        "31002-25n.html")
                .atStep(BRING_THE_CRYSTALS)
                .open();
        for (MeltedWeapon weapon : MELTED_WEAPONS) {
            quest.link(MAESTRO_LEORIN, String.valueOf(weapon.number()))
                    .atStep(BRING_THE_CRYSTALS)
                    .run(click -> promise(click, weapon));
        }

        quest.talk(MAESTRO_LEORIN)
                .atStep(BRING_THE_WEAPON)
                .run(talk -> promisedWeapon(talk.progress())
                        .ifPresentOrElse(weapon -> askForTheWeapon(talk, weapon), talk::openNothingHere));
        for (int i = 0; i < MASTERPIECES.size(); i++) {
            final int masterpiece = MASTERPIECES.get(i);
            final String page = "31002-" + (PAGE_OF_THE_FIRST_MASTERPIECE + i) + ".html";
            quest.link(MAESTRO_LEORIN, String.valueOf(LINK_OF_THE_FIRST_MASTERPIECE + i))
                    .atStep(BRING_THE_WEAPON)
                    .run(click -> forge(click, masterpiece, page));
        }
    }

    private void registerCliff(QuestRegistration quest) {
        quest.talk(CLIFF)
                .atStep(BRING_THE_VARNISH)
                .run(talk ->
                        talk.open(items.has(talk.player(), INFERNIUM_VARNISH) ? "30182-05.html" : "30182-01.html"));
        quest.link(CLIFF, "1").atStep(BRING_THE_VARNISH).run(click -> click.open("30182-02.html"));
        quest.link(CLIFF, "2").atStep(BRING_THE_VARNISH).run(click -> click.open("30182-03.html"));
        quest.link(CLIFF, "3").atStep(BRING_THE_VARNISH).run(click -> {
            if (!items.has(click.player(), INFERNIUM_VARNISH)) {
                items.give(click.player(), INFERNIUM_VARNISH, 1);
                click.open("30182-04.html");
            }
        });
        quest.talk(CLIFF)
                .atStep(
                        BRING_THE_HAMMER,
                        ASK_ZENKIN_FOR_THE_MOLD,
                        MEET_KASPAR,
                        DRAW_THE_BLOOD_OF_BAIUM,
                        STAIN_THE_FABRIC,
                        RETURN_TO_KASPAR,
                        BRING_THE_MOLD,
                        BRING_THE_CRYSTALS,
                        BRING_THE_WEAPON)
                .open("30182-06.html");
    }

    private void registerFerris(QuestRegistration quest) {
        quest.talk(HEAD_BLACKSMITH_FERRIS).atStep(BRING_THE_HAMMER).run(talk -> {
            if (items.has(talk.player(), MAESTRO_REORINS_HAMMER)) {
                talk.open("30847-02.html");
            } else {
                items.give(talk.player(), MAESTRO_REORINS_HAMMER, 1);
                talk.open("30847-01.html");
            }
        });
        quest.talk(HEAD_BLACKSMITH_FERRIS)
                .atStep(
                        ASK_ZENKIN_FOR_THE_MOLD,
                        MEET_KASPAR,
                        DRAW_THE_BLOOD_OF_BAIUM,
                        STAIN_THE_FABRIC,
                        RETURN_TO_KASPAR,
                        BRING_THE_MOLD,
                        BRING_THE_CRYSTALS,
                        BRING_THE_WEAPON)
                .open("30847-03.html");
    }

    private void registerZenkin(QuestRegistration quest) {
        quest.talk(ZENKIN).atStep(ASK_ZENKIN_FOR_THE_MOLD).open("30178-01.html");
        quest.link(ZENKIN, "1").atStep(ASK_ZENKIN_FOR_THE_MOLD).run(click -> {
            click.progress().advanceTo(MEET_KASPAR);
            click.open("30178-02.html");
        });
        quest.talk(ZENKIN).atStep(MEET_KASPAR).open("30178-03.html");
        quest.talk(ZENKIN)
                .atStep(DRAW_THE_BLOOD_OF_BAIUM, STAIN_THE_FABRIC, RETURN_TO_KASPAR)
                .open("30178-04.html");
    }

    private void registerKaspar(QuestRegistration quest) {
        quest.talk(MASTER_KASPAR).atStep(MEET_KASPAR).open("30833-01.html");
        quest.link(MASTER_KASPAR, "1").atStep(MEET_KASPAR).run(click -> click.open("30833-02.html"));
        quest.link(MASTER_KASPAR, "2").atStep(MEET_KASPAR).run(click -> {
            items.give(click.player(), PIPETTE_KNIFE, 1);
            click.progress().advanceTo(DRAW_THE_BLOOD_OF_BAIUM);
            click.open("30833-03a.html");
        });
        quest.link(MASTER_KASPAR, "3").atStep(MEET_KASPAR).run(click -> {
            items.give(click.player(), WHITE_FABRIC, FABRICS);
            click.progress().advanceTo(STAIN_THE_FABRIC);
            click.open("30833-03b.html");
        });
        quest.talk(MASTER_KASPAR).atStep(DRAW_THE_BLOOD_OF_BAIUM).run(this::lookAtTheKnife);
        quest.talk(MASTER_KASPAR).atStep(STAIN_THE_FABRIC, RETURN_TO_KASPAR).run(this::lookAtTheFabric);
        quest.giveAgain(items, MASTER_KASPAR, MAESTRO_REORINS_MOLD, BRING_THE_MOLD);
        quest.talk(MASTER_KASPAR)
                .atStep(BRING_THE_MOLD, BRING_THE_CRYSTALS, BRING_THE_WEAPON)
                .open("30833-05.html");
    }

    private void leaveAChest(Npc boss, int chestId) {
        final Npc chest = spawns.spawn(chestId, boss.getLocation());
        timers.with(chest).after(STAY_OF_A_CHEST, () -> spawns.despawn(chest));
    }

    private void openTheChest(QuestTalk talk, Treasure treasure) {
        if (talk.progress().isAtStep(treasure.step()) && !items.has(talk.player(), treasure.item())) {
            items.giveQuestItem(talk.player(), treasure.item(), 1);
            talk.open(treasure.chest() + "-01.html");
        } else {
            talk.open(treasure.chest() + "-02.html");
        }
    }

    private boolean hasAllScepters(Player player) {
        return items.hasAll(player, KERNONS_INFERNIUM_SCEPTER, GOLKONDAS_INFERNIUM_SCEPTER, HALLATES_INFERNIUM_SCEPTER);
    }

    private void handOver(QuestClick click, String page, int nextStep, int... things) {
        if (items.hasAll(click.player(), things)) {
            items.takeAll(click.player(), things);
            click.progress().advanceTo(nextStep);
            click.open(page);
        }
    }

    private void drawTheBlood(Attack hit) {
        final Player player = hit.player();
        final Weapon weapon = player.getActiveWeaponItem();
        if ((weapon != null)
                && (weapon.getId() == PIPETTE_KNIFE)
                && quests.of(player, getClass()).isAtStep(DRAW_THE_BLOOD_OF_BAIUM)
                && items.take(player, PIPETTE_KNIFE, 1)) {
            items.giveQuestItem(player, RED_PIPETTE_KNIFE, 1);
            speech.say(hit.npc(), NpcStringId.WHO_DARES_TO_TRY_AND_STEAL_MY_NOBLE_BLOOD);
        }
    }

    private void lookAtTheKnife(QuestTalk talk) {
        final Player player = talk.player();
        if (items.take(player, RED_PIPETTE_KNIFE, 1)) {
            giveTheMold(talk, "30833-04.html");
        } else if (items.owns(player, PIPETTE_KNIFE) || items.owns(player, RED_PIPETTE_KNIFE)) {
            talk.open("30833-03.html");
        } else {
            // The red one can be destroyed, and the clean one is gone by then.
            items.give(player, PIPETTE_KNIFE, 1);
            talk.open("30833-03a.html");
        }
    }

    private boolean hasFabricToStain(Player player) {
        return items.has(player, WHITE_FABRIC) && (items.count(player, BLOODY_FABRIC) < FABRICS);
    }

    private void stainAFabric(QuestKill kill) {
        final Player player = kill.player();
        final long stained = items.count(player, BLOODY_FABRIC);
        final boolean all = items.collect(player, kill.npc(), BLOODY_FABRIC, 1, FABRICS);
        // By a rate below 1 some kills stain none.
        if (items.count(player, BLOODY_FABRIC) > stained) {
            items.take(player, WHITE_FABRIC, 1);
        }
        if (all) {
            kill.progress().advanceQuietlyTo(RETURN_TO_KASPAR);
        }
    }

    private void lookAtTheFabric(QuestTalk talk) {
        final Player player = talk.player();
        final long stained = items.count(player, BLOODY_FABRIC);
        final long white = items.count(player, WHITE_FABRIC);
        if (stained >= FABRICS) {
            items.takeAll(player, BLOODY_FABRIC);
            giveTheMold(talk, "30833-03d.html");
        } else if ((stained + white) >= FABRICS) {
            talk.open("30833-03c.html");
        } else {
            items.give(player, WHITE_FABRIC, FABRICS - white);
            items.takeAll(player, BLOODY_FABRIC);
            talk.open("30833-03e.html");
        }
    }

    private void giveTheMold(QuestTalk talk, String page) {
        items.give(talk.player(), MAESTRO_REORINS_MOLD, 1);
        talk.progress().advanceTo(BRING_THE_MOLD);
        talk.open(page);
    }

    private void promise(QuestClick click, MeltedWeapon weapon) {
        if (!items.take(click.player(), CRYSTAL_B, CRYSTALS)) {
            click.open("31002-34.html");
            return;
        }

        click.progress().set(PROMISED_WEAPON, weapon.number());
        click.progress().advanceTo(BRING_THE_WEAPON);
        click.open(weapon.promisedPage());
    }

    private static Optional<MeltedWeapon> promisedWeapon(QuestProgress progress) {
        return MELTED_WEAPONS.stream()
                .filter(weapon -> weapon.number() == progress.get(PROMISED_WEAPON))
                .findFirst();
    }

    private void askForTheWeapon(QuestTalk talk, MeltedWeapon weapon) {
        final boolean isBrought = weapon.kinds().stream().anyMatch(kind -> items.has(talk.player(), kind));
        talk.open(isBrought ? weapon.broughtPage() : weapon.missingPage());
    }

    private void forge(QuestClick click, int masterpiece, String page) {
        final Player player = click.player();
        // The first of the kinds the player has is taken, the others stay.
        final boolean isMelted = promisedWeapon(click.progress())
                .filter(weapon -> weapon.kinds().stream().anyMatch(kind -> items.take(player, kind, 1)))
                .isPresent();
        if (!isMelted) {
            return;
        }

        items.give(player, masterpiece, 1);
        items.give(player, STAR_OF_DESTINY, 1);
        click.progress().finish();
        Replication.emit(player, GestureShown.of(player, VICTORY));
        click.open(page);
    }
}
