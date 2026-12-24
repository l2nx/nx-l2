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
package app.l2nx.highfive.scripts.quests.Q00221_TestimonyOfProsperity;

import app.l2nx.highfive.data.enums.CategoryType;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.SecondClassDiamonds;
import java.util.Arrays;
import java.util.List;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Testimony Of Prosperity (221)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00221_TestimonyOfProsperity implements Script {
    // NPCs
    private static final int WAREHOUSE_KEEPER_WILFORD = 30005;
    private static final int WAREHOUSE_KEEPER_PARMAN = 30104;
    private static final int LILITH = 30368;
    private static final int GUARD_BRIGHT = 30466;
    private static final int TRADER_SHARI = 30517;
    private static final int TRADER_MION = 30519;
    private static final int IRON_GATES_LOCKIRIN = 30531;
    private static final int GOLDEN_WHEELS_SPIRON = 30532;
    private static final int SILVER_SCALES_BALANKI = 30533;
    private static final int BRONZE_KEYS_KEEF = 30534;
    private static final int GRAY_PILLAR_MEMBER_FILAUR = 30535;
    private static final int BLACK_ANVILS_ARIN = 30536;
    private static final int MARYSE_REDBONNET = 30553;
    private static final int MINER_BOLTER = 30554;
    private static final int CARRIER_TOROCCO = 30555;
    private static final int MASTER_TOMA = 30556;
    private static final int PIOTUR = 30597;
    private static final int EMILY = 30620;
    private static final int MAESTRO_NIKOLA = 30621;
    private static final int BOX_OF_TITAN = 30622;

    // Items
    private static final int ANIMAL_SKIN = 1867;
    private static final int RECIPE_TITAN_KEY = 3023;
    private static final int KEY_OF_TITAN = 3030;
    private static final int RING_OF_TESTIMONY_1ST = 3239;
    private static final int RING_OF_TESTIMONY_2ND = 3240;
    private static final int OLD_ACCOUNT_BOOK = 3241;
    private static final int BLESSED_SEED = 3242;
    private static final int EMILYS_RECIPE = 3243;
    private static final int LILITHS_ELVEN_WAFER = 3244;
    private static final int MAPHR_TABLET_FRAGMENT = 3245;
    private static final int COLLECTION_LICENSE = 3246;
    private static final int LOCKIRINS_1ST_NOTICE = 3247;
    private static final int LOCKIRINS_2ND_NOTICE = 3248;
    private static final int LOCKIRINS_3RD_NOTICE = 3249;
    private static final int LOCKIRINS_4TH_NOTICE = 3250;
    private static final int LOCKIRINS_5TH_NOTICE = 3251;
    private static final int CONTRIBUTION_OF_SHARI = 3252;
    private static final int CONTRIBUTION_OF_MION = 3253;
    private static final int CONTRIBUTION_OF_MARYSE = 3254;
    private static final int MARYSES_REQUEST = 3255;
    private static final int CONTRIBUTION_OF_TOMA = 3256;
    private static final int RECEIPT_OF_BOLTER = 3257;
    private static final int RECEIPT_OF_CONTRIBUTION_1ST = 3258;
    private static final int RECEIPT_OF_CONTRIBUTION_2ND = 3259;
    private static final int RECEIPT_OF_CONTRIBUTION_3RD = 3260;
    private static final int RECEIPT_OF_CONTRIBUTION_4TH = 3261;
    private static final int RECEIPT_OF_CONTRIBUTION_5TH = 3262;
    private static final int PROCURATION_OF_TOROCCO = 3263;
    private static final int BRIGHTS_LIST = 3264;
    private static final int MANDRAGORA_PETAL = 3265;
    private static final int CRIMSON_MOSS = 3266;
    private static final int MANDRAGORA_BOUGUET = 3267;
    private static final int PARMANS_INSTRUCTIONS = 3268;
    private static final int PARMANS_LETTER = 3269;
    private static final int CLAY_DOUGH = 3270;
    private static final int PATTERN_OF_KEYHOLE = 3271;
    private static final int NIKOLAS_LIST = 3272;
    private static final int STAKATO_SHELL = 3273;
    private static final int TOAD_LORD_SAC = 3274;
    private static final int MARSH_SPIDER_THORN = 3275;
    private static final int CRYSTAL_BROOCH = 3428;
    private static final int[] TOKENS = {OLD_ACCOUNT_BOOK, BLESSED_SEED, EMILYS_RECIPE, LILITHS_ELVEN_WAFER};
    private static final int[] NOTICES = {
        LOCKIRINS_1ST_NOTICE, LOCKIRINS_2ND_NOTICE, LOCKIRINS_3RD_NOTICE, LOCKIRINS_4TH_NOTICE, LOCKIRINS_5TH_NOTICE
    };
    private static final int[] RECEIPTS = {
        RECEIPT_OF_CONTRIBUTION_1ST,
        RECEIPT_OF_CONTRIBUTION_2ND,
        RECEIPT_OF_CONTRIBUTION_3RD,
        RECEIPT_OF_CONTRIBUTION_4TH,
        RECEIPT_OF_CONTRIBUTION_5TH
    };

    // Reward
    private static final int MARK_OF_PROSPERITY = 3238;
    private static final int DIMENSIONAL_DIAMOND = 7562;

    // Monster
    private static final int MANDRAGORA_SPROUT1 = 20154;
    private static final int MANDRAGORA_SAPLING = 20155;
    private static final int MANDRAGORA_BLOSSOM = 20156;
    private static final int MARSH_STAKATO = 20157;
    private static final int MANDRAGORA_SPROUT2 = 20223;
    private static final int GIANT_CRIMSON_ANT = 20228;
    private static final int MARSH_STAKATO_WORKER = 20230;
    private static final int TOAD_LORD = 20231;
    private static final int MARSH_STAKATO_SOLDIER = 20232;
    private static final int MARSH_SPIDER = 20233;
    private static final int MARSH_STAKATO_DRONE = 20234;

    // Misc
    private static final int MIN_LEVEL = 37;
    private static final int DUES_OF_TOROCCO = 5000;
    private static final int SKINS = 10;
    private static final int PETALS = 20;
    private static final int MOSSES = 10;
    private static final int SHELLS = 20;
    private static final int SACS = 10;
    private static final int THORNS = 10;

    /** The four tokens are found in any order; what the player holds tells how far each of them is. */
    private static final int FIND_THE_TOKENS = 1;

    private static final int BRING_THE_TOKENS = 2;
    // Nobody is set to 3.
    private static final int MEET_NIKOLA = 4;
    private static final int COPY_THE_KEYHOLE = 5;
    private static final int BRING_THE_PATTERN = 6;
    private static final int HUNT_FOR_THE_KEY = 7;
    private static final int MAKE_THE_KEY = 8;
    private static final int RETURN = 9;

    private static final Dues DUES_OF_MION = Dues.builder()
            .elder(SILVER_SCALES_BALANKI)
            .debtor(TRADER_MION)
            .notice(LOCKIRINS_2ND_NOTICE)
            .payment(CONTRIBUTION_OF_MION)
            .receipt(RECEIPT_OF_CONTRIBUTION_2ND)
            .build();
    /** Of the elders who wait for one debtor, who pays at once. */
    private static final List<Dues> PLAIN_DUES = List.of(
            Dues.builder()
                    .elder(GOLDEN_WHEELS_SPIRON)
                    .debtor(TRADER_SHARI)
                    .notice(LOCKIRINS_1ST_NOTICE)
                    .payment(CONTRIBUTION_OF_SHARI)
                    .receipt(RECEIPT_OF_CONTRIBUTION_1ST)
                    .build(),
            Dues.builder()
                    .elder(GRAY_PILLAR_MEMBER_FILAUR)
                    .debtor(MINER_BOLTER)
                    .notice(LOCKIRINS_4TH_NOTICE)
                    .payment(RECEIPT_OF_BOLTER)
                    .receipt(RECEIPT_OF_CONTRIBUTION_4TH)
                    .build(),
            Dues.builder()
                    .elder(BLACK_ANVILS_ARIN)
                    .debtor(MASTER_TOMA)
                    .notice(LOCKIRINS_5TH_NOTICE)
                    .payment(CONTRIBUTION_OF_TOMA)
                    .receipt(RECEIPT_OF_CONTRIBUTION_5TH)
                    .build());

    private final Quests quests;
    private final Items items;

    /** The elder takes the notice and names the debtor, and gives the receipt for the payment. */
    @Builder(toBuilder = true)
    private record Dues(int elder, int debtor, int notice, int payment, int receipt) {
        String pageOfElder(String ending) {
            return elder + ending;
        }

        String pageOfDebtor(String ending) {
            return debtor + ending;
        }
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 221)
                .items(
                        RECIPE_TITAN_KEY,
                        KEY_OF_TITAN,
                        RING_OF_TESTIMONY_1ST,
                        RING_OF_TESTIMONY_2ND,
                        OLD_ACCOUNT_BOOK,
                        BLESSED_SEED,
                        EMILYS_RECIPE,
                        LILITHS_ELVEN_WAFER,
                        MAPHR_TABLET_FRAGMENT,
                        COLLECTION_LICENSE,
                        LOCKIRINS_1ST_NOTICE,
                        LOCKIRINS_2ND_NOTICE,
                        LOCKIRINS_3RD_NOTICE,
                        LOCKIRINS_4TH_NOTICE,
                        LOCKIRINS_5TH_NOTICE,
                        CONTRIBUTION_OF_SHARI,
                        CONTRIBUTION_OF_MION,
                        CONTRIBUTION_OF_MARYSE,
                        MARYSES_REQUEST,
                        CONTRIBUTION_OF_TOMA,
                        RECEIPT_OF_BOLTER,
                        RECEIPT_OF_CONTRIBUTION_1ST,
                        RECEIPT_OF_CONTRIBUTION_2ND,
                        RECEIPT_OF_CONTRIBUTION_3RD,
                        RECEIPT_OF_CONTRIBUTION_4TH,
                        RECEIPT_OF_CONTRIBUTION_5TH,
                        PROCURATION_OF_TOROCCO,
                        BRIGHTS_LIST,
                        MANDRAGORA_PETAL,
                        CRIMSON_MOSS,
                        MANDRAGORA_BOUGUET,
                        PARMANS_INSTRUCTIONS,
                        PARMANS_LETTER,
                        CLAY_DOUGH,
                        PATTERN_OF_KEYHOLE,
                        NIKOLAS_LIST,
                        STAKATO_SHELL,
                        TOAD_LORD_SAC,
                        MARSH_SPIDER_THORN,
                        CRYSTAL_BROOCH);

        registerParman(quest);
        registerTheWafer(quest);
        registerTheSeed(quest);
        registerTheRecipe(quest);
        registerTheAccountBook(quest);
        registerNikola(quest);
        registerTheBox(quest);

        meetAfterTheTokens(quest, WAREHOUSE_KEEPER_WILFORD, "30005-07.html");
        meetAfterTheTokens(quest, LILITH, "30368-05.html");
        meetAfterTheTokens(quest, GUARD_BRIGHT, "30466-08.html");
        meetAfterTheTokens(quest, IRON_GATES_LOCKIRIN, "30531-07.html");
        meetAfterTheTokens(quest, PIOTUR, "30597-04.html");
        meetAfterTheTokens(quest, EMILY, "30620-05.html");
    }

    private void registerParman(QuestRegistration quest) {
        quest.start(WAREHOUSE_KEEPER_PARMAN)
                .requires(player -> player.getRace() == Race.DWARF, "30104-01.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30104-02.html")
                .requires(player -> player.isInCategory(CategoryType.DWARF_2ND_GROUP), "30104-01a.html")
                .offer("30104-03.htm")
                .accept("ACCEPT", this::begin);
        quest.talk(WAREHOUSE_KEEPER_PARMAN)
                .atStep(FIND_THE_TOKENS, BRING_THE_TOKENS)
                .run(talk -> talk.open(items.hasAll(talk.player(), TOKENS) ? "30104-06.html" : "30104-05.html"));
        quest.link(
                        WAREHOUSE_KEEPER_PARMAN,
                        "30104-04a.html",
                        "30104-04b.html",
                        "30104-04c.html",
                        "30104-04d.html",
                        "30104-05.html")
                .atStep(FIND_THE_TOKENS, BRING_THE_TOKENS)
                .open();
        quest.link(WAREHOUSE_KEEPER_PARMAN, "30104-08.html")
                .atStep(BRING_THE_TOKENS)
                .run(this::bringTheTokens);
        quest.talk(WAREHOUSE_KEEPER_PARMAN)
                .atStep(MEET_NIKOLA, COPY_THE_KEYHOLE, BRING_THE_PATTERN, HUNT_FOR_THE_KEY, MAKE_THE_KEY)
                .run(talk -> talk.open(items.has(talk.player(), PARMANS_LETTER) ? "30104-11.html" : "30104-12.html"));
        quest.link(WAREHOUSE_KEEPER_PARMAN, "30104-08a.html", "30104-08b.html", "30104-08c.html")
                .atStep(MEET_NIKOLA, COPY_THE_KEYHOLE, BRING_THE_PATTERN, HUNT_FOR_THE_KEY, MAKE_THE_KEY)
                .open();
        quest.talk(WAREHOUSE_KEEPER_PARMAN).atStep(RETURN).run(this::reward);
    }

    private void registerTheWafer(QuestRegistration quest) {
        quest.talk(WAREHOUSE_KEEPER_WILFORD)
                .atStep(FIND_THE_TOKENS, BRING_THE_TOKENS)
                .run(this::askWilfordForAnElf);
        quest.link(WAREHOUSE_KEEPER_WILFORD, "30005-02.html", "30005-03.html")
                .atStep(FIND_THE_TOKENS, BRING_THE_TOKENS)
                .open();
        quest.link(WAREHOUSE_KEEPER_WILFORD, "30005-04.html")
                .atStep(FIND_THE_TOKENS, BRING_THE_TOKENS)
                .run(this::receiveTheBrooch);

        quest.talk(LILITH)
                .atStep(FIND_THE_TOKENS, BRING_THE_TOKENS)
                .run(talk -> talk.open(items.has(talk.player(), CRYSTAL_BROOCH) ? "30368-01.html" : "30368-04.html"));
        quest.link(LILITH, "30368-02.html")
                .atStep(FIND_THE_TOKENS, BRING_THE_TOKENS)
                .open();
        quest.link(LILITH, "30368-03.html")
                .atStep(FIND_THE_TOKENS, BRING_THE_TOKENS)
                .run(this::showTheBrooch);
    }

    private void registerTheSeed(QuestRegistration quest) {
        quest.talk(PIOTUR)
                .atStep(FIND_THE_TOKENS, BRING_THE_TOKENS)
                .run(talk -> talk.open(items.has(talk.player(), BLESSED_SEED) ? "30597-03.html" : "30597-01.html"));
        quest.link(PIOTUR, "30597-02.html")
                .atStep(FIND_THE_TOKENS, BRING_THE_TOKENS)
                .run(this::receiveTheSeed);
    }

    private void registerTheRecipe(QuestRegistration quest) {
        quest.talk(GUARD_BRIGHT).atStep(FIND_THE_TOKENS, BRING_THE_TOKENS).run(this::talkAboutTheBouquet);
        quest.link(GUARD_BRIGHT, "30466-02.html")
                .atStep(FIND_THE_TOKENS, BRING_THE_TOKENS)
                .open();
        quest.link(GUARD_BRIGHT, "30466-03.html")
                .atStep(FIND_THE_TOKENS, BRING_THE_TOKENS)
                .run(this::promiseToFindFlowers);
        quest.kill(MANDRAGORA_SPROUT1, MANDRAGORA_SAPLING, MANDRAGORA_BLOSSOM, MANDRAGORA_SPROUT2)
                .atStep(FIND_THE_TOKENS, BRING_THE_TOKENS)
                .byKiller()
                .run(kill -> collectForTheBouquet(kill, MANDRAGORA_PETAL, PETALS));
        quest.kill(GIANT_CRIMSON_ANT)
                .atStep(FIND_THE_TOKENS, BRING_THE_TOKENS)
                .byKiller()
                .run(kill -> collectForTheBouquet(kill, CRIMSON_MOSS, MOSSES));

        quest.talk(EMILY).atStep(FIND_THE_TOKENS, BRING_THE_TOKENS).run(this::talkToEmily);
        quest.link(EMILY, "30620-02.html")
                .atStep(FIND_THE_TOKENS, BRING_THE_TOKENS)
                .open();
        quest.link(EMILY, "30620-03.html")
                .atStep(FIND_THE_TOKENS, BRING_THE_TOKENS)
                .run(this::giveTheBouquet);
    }

    private void registerTheAccountBook(QuestRegistration quest) {
        quest.talk(IRON_GATES_LOCKIRIN)
                .atStep(FIND_THE_TOKENS, BRING_THE_TOKENS)
                .run(this::talkToLockirin);
        quest.link(IRON_GATES_LOCKIRIN, "30531-02.html")
                .atStep(FIND_THE_TOKENS, BRING_THE_TOKENS)
                .open();
        quest.link(IRON_GATES_LOCKIRIN, "30531-03.html")
                .atStep(FIND_THE_TOKENS, BRING_THE_TOKENS)
                .run(this::promiseToCollectTheDues);

        for (Dues dues : PLAIN_DUES) {
            quest.talk(dues.elder()).atStep(FIND_THE_TOKENS, BRING_THE_TOKENS).run(talk -> talkToAnElder(talk, dues));
            registerDebtor(quest, dues);
        }

        quest.talk(SILVER_SCALES_BALANKI)
                .atStep(FIND_THE_TOKENS, BRING_THE_TOKENS)
                .run(this::talkToBalanki);
        registerDebtor(quest, DUES_OF_MION);
        quest.talk(MARYSE_REDBONNET).atStep(FIND_THE_TOKENS, BRING_THE_TOKENS).run(this::askMaryseToPay);

        quest.talk(BRONZE_KEYS_KEEF).atStep(FIND_THE_TOKENS, BRING_THE_TOKENS).run(this::talkToKeef);
        quest.link(BRONZE_KEYS_KEEF, "30534-03a.html")
                .atStep(FIND_THE_TOKENS, BRING_THE_TOKENS)
                .run(this::payForTorocco);
        quest.talk(CARRIER_TOROCCO).atStep(FIND_THE_TOKENS, BRING_THE_TOKENS).run(this::askToroccoToPay);
        quest.link(CARRIER_TOROCCO, "30555-02.html")
                .atStep(FIND_THE_TOKENS, BRING_THE_TOKENS)
                .run(this::receiveTheProcuration);
    }

    private void registerDebtor(QuestRegistration quest, Dues dues) {
        quest.talk(dues.debtor()).atStep(FIND_THE_TOKENS, BRING_THE_TOKENS).run(talk -> askADebtorToPay(talk, dues));
    }

    /** Who has lost what the key is made with, or the tablet fragment, begins again with the clay. */
    private void registerNikola(QuestRegistration quest) {
        quest.talk(MAESTRO_NIKOLA)
                .atStep(MEET_NIKOLA, COPY_THE_KEYHOLE, BRING_THE_PATTERN, HUNT_FOR_THE_KEY, MAKE_THE_KEY, RETURN)
                .run(this::talkToNikola);
        quest.link(MAESTRO_NIKOLA, "30621-02.html", "30621-03.html")
                .atStep(MEET_NIKOLA, COPY_THE_KEYHOLE, BRING_THE_PATTERN, HUNT_FOR_THE_KEY, MAKE_THE_KEY, RETURN)
                .open();
        quest.link(MAESTRO_NIKOLA, "30621-04.html")
                .atStep(MEET_NIKOLA, COPY_THE_KEYHOLE, BRING_THE_PATTERN, HUNT_FOR_THE_KEY, MAKE_THE_KEY, RETURN)
                .run(this::receiveTheClay);

        huntForTheKey(
                quest,
                STAKATO_SHELL,
                SHELLS,
                MARSH_STAKATO,
                MARSH_STAKATO_WORKER,
                MARSH_STAKATO_SOLDIER,
                MARSH_STAKATO_DRONE);
        huntForTheKey(quest, TOAD_LORD_SAC, SACS, TOAD_LORD);
        huntForTheKey(quest, MARSH_SPIDER_THORN, THORNS, MARSH_SPIDER);
    }

    private void huntForTheKey(QuestRegistration quest, int material, int limit, int... prey) {
        quest.kill(prey).atStep(HUNT_FOR_THE_KEY, MAKE_THE_KEY).byKiller().run(kill -> {
            if (items.collect(kill.player(), kill.npc(), material, 1, limit) && hasTheMaterials(kill.player())) {
                kill.progress().advanceQuietlyTo(MAKE_THE_KEY);
            }
        });
    }

    private void registerTheBox(QuestRegistration quest) {
        quest.talk(BOX_OF_TITAN).atStep(MEET_NIKOLA, BRING_THE_PATTERN, RETURN).open("30622-05.html");
        quest.talk(BOX_OF_TITAN)
                .atStep(COPY_THE_KEYHOLE)
                .run(talk -> talk.open(items.has(talk.player(), CLAY_DOUGH) ? "30622-01.html" : "30622-05.html"));
        quest.link(BOX_OF_TITAN, "30622-02.html").atStep(COPY_THE_KEYHOLE).run(this::copyTheKeyhole);
        quest.talk(BOX_OF_TITAN)
                .atStep(HUNT_FOR_THE_KEY, MAKE_THE_KEY)
                .run(talk -> talk.open(items.has(talk.player(), KEY_OF_TITAN) ? "30622-03.html" : "30622-05.html"));
        quest.link(BOX_OF_TITAN, "30622-04.html")
                .atStep(HUNT_FOR_THE_KEY, MAKE_THE_KEY)
                .run(this::openTheBox);
    }

    private void meetAfterTheTokens(QuestRegistration quest, int npc, String page) {
        quest.talk(npc)
                .atStep(MEET_NIKOLA, COPY_THE_KEYHOLE, BRING_THE_PATTERN, HUNT_FOR_THE_KEY, MAKE_THE_KEY, RETURN)
                .open(page);
    }

    private void begin(QuestClick click) {
        final Player player = click.player();
        items.give(player, RING_OF_TESTIMONY_1ST, 1);
        quests.playMilestone(player);
        if (SecondClassDiamonds.areDueTo(player)) {
            SecondClassDiamonds.given(player);
            items.give(player, DIMENSIONAL_DIAMOND, 50);
            click.open("30104-04e.htm");
        } else {
            click.open("30104-04.htm");
        }
    }

    private void bringTheTokens(QuestClick click) {
        final Player player = click.player();
        if (items.hasAll(player, TOKENS)) {
            items.takeAll(player, TOKENS);
            items.takeAll(player, RING_OF_TESTIMONY_1ST);
            items.give(player, RING_OF_TESTIMONY_2ND, 1);
            items.give(player, PARMANS_LETTER, 1);
            click.progress().advanceTo(MEET_NIKOLA);
            click.open("30104-08.html");
        }
    }

    private void askWilfordForAnElf(QuestTalk talk) {
        if (items.has(talk.player(), LILITHS_ELVEN_WAFER)) {
            talk.open("30005-06.html");
        } else if (items.has(talk.player(), CRYSTAL_BROOCH)) {
            talk.open("30005-05.html");
        } else {
            talk.open("30005-01.html");
        }
    }

    private void receiveTheBrooch(QuestClick click) {
        if (!hasAny(click.player(), LILITHS_ELVEN_WAFER, CRYSTAL_BROOCH)) {
            items.give(click.player(), CRYSTAL_BROOCH, 1);
            click.open("30005-04.html");
        }
    }

    private void showTheBrooch(QuestClick click) {
        if (items.take(click.player(), CRYSTAL_BROOCH, 1)) {
            items.give(click.player(), LILITHS_ELVEN_WAFER, 1);
            countTheTokens(click.player(), click.progress());
            click.open("30368-03.html");
        }
    }

    private void receiveTheSeed(QuestClick click) {
        if (!items.has(click.player(), BLESSED_SEED)) {
            items.give(click.player(), BLESSED_SEED, 1);
            countTheTokens(click.player(), click.progress());
            click.open("30597-02.html");
        }
    }

    private void talkAboutTheBouquet(QuestTalk talk) {
        final Player player = talk.player();
        if (items.has(player, EMILYS_RECIPE)) {
            talk.open("30466-07.html");
        } else if (items.has(player, BRIGHTS_LIST)) {
            bringTheFlowers(talk);
        } else if (items.has(player, MANDRAGORA_BOUGUET)) {
            talk.open("30466-06.html");
        } else {
            talk.open("30466-01.html");
        }
    }

    private void promiseToFindFlowers(QuestClick click) {
        if (!hasAny(click.player(), EMILYS_RECIPE, BRIGHTS_LIST, MANDRAGORA_BOUGUET)) {
            items.give(click.player(), BRIGHTS_LIST, 1);
            click.open("30466-03.html");
        }
    }

    private void collectForTheBouquet(QuestKill kill, int flower, int limit) {
        if (items.has(kill.player(), BRIGHTS_LIST)) {
            items.collect(kill.player(), kill.npc(), flower, 1, limit);
        }
    }

    private void bringTheFlowers(QuestTalk talk) {
        final Player player = talk.player();
        if ((items.count(player, MANDRAGORA_PETAL) < PETALS) || (items.count(player, CRIMSON_MOSS) < MOSSES)) {
            talk.open("30466-04.html");
            return;
        }

        items.takeAll(player, BRIGHTS_LIST, MANDRAGORA_PETAL, CRIMSON_MOSS);
        items.give(player, MANDRAGORA_BOUGUET, 1);
        talk.open("30466-05.html");
    }

    private void talkToEmily(QuestTalk talk) {
        if (items.has(talk.player(), EMILYS_RECIPE)) {
            talk.open("30620-04.html");
        } else if (items.has(talk.player(), MANDRAGORA_BOUGUET)) {
            talk.open("30620-01.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void giveTheBouquet(QuestClick click) {
        if (items.take(click.player(), MANDRAGORA_BOUGUET, 1)) {
            items.give(click.player(), EMILYS_RECIPE, 1);
            countTheTokens(click.player(), click.progress());
            click.open("30620-03.html");
        }
    }

    private void talkToLockirin(QuestTalk talk) {
        final Player player = talk.player();
        if (items.has(player, COLLECTION_LICENSE)) {
            bringTheReceipts(talk);
        } else {
            talk.open(items.has(player, OLD_ACCOUNT_BOOK) ? "30531-06.html" : "30531-01.html");
        }
    }

    private void promiseToCollectTheDues(QuestClick click) {
        final Player player = click.player();
        if (!hasAny(player, COLLECTION_LICENSE, OLD_ACCOUNT_BOOK)) {
            items.give(player, COLLECTION_LICENSE, 1);
            for (int notice : NOTICES) {
                items.give(player, notice, 1);
            }
            click.open("30531-03.html");
        }
    }

    private void bringTheReceipts(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.hasAll(player, RECEIPTS)) {
            talk.open("30531-04.html");
            return;
        }

        items.takeAll(player, COLLECTION_LICENSE);
        items.takeAll(player, RECEIPTS);
        items.give(player, OLD_ACCOUNT_BOOK, 1);
        quests.playMilestone(player);
        countTheTokens(player, talk.progress());
        talk.open("30531-05.html");
    }

    private void talkToAnElder(QuestTalk talk, Dues dues) {
        final Player player = talk.player();
        if (!items.has(player, COLLECTION_LICENSE)) {
            talk.openNothingHere();
        } else if (items.has(player, dues.receipt())) {
            talk.open(dues.pageOfElder("-04.html"));
        } else if (items.take(player, dues.notice(), 1)) {
            talk.open(dues.pageOfElder("-01.html"));
        } else if (items.take(player, dues.payment(), 1)) {
            items.give(player, dues.receipt(), 1);
            talk.open(dues.pageOfElder("-03.html"));
        } else {
            talk.open(dues.pageOfElder("-02.html"));
        }
    }

    private void askADebtorToPay(QuestTalk talk, Dues dues) {
        final Player player = talk.player();
        if (!isSentByTheElder(player, dues.notice(), dues.receipt())) {
            talk.openNothingHere();
        } else if (items.has(player, dues.payment())) {
            talk.open(dues.pageOfDebtor("-02.html"));
        } else {
            items.give(player, dues.payment(), 1);
            talk.open(dues.pageOfDebtor("-01.html"));
        }
    }

    private void talkToBalanki(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.has(player, COLLECTION_LICENSE)) {
            talk.openNothingHere();
        } else if (items.has(player, RECEIPT_OF_CONTRIBUTION_2ND)) {
            talk.open("30533-04.html");
        } else if (items.take(player, LOCKIRINS_2ND_NOTICE, 1)) {
            talk.open("30533-01.html");
        } else if (items.take(
                player, List.of(Items.item(CONTRIBUTION_OF_MION, 1), Items.item(CONTRIBUTION_OF_MARYSE, 1)))) {
            items.give(player, RECEIPT_OF_CONTRIBUTION_2ND, 1);
            talk.open("30533-03.html");
        } else {
            talk.open("30533-02.html");
        }
    }

    private void askMaryseToPay(QuestTalk talk) {
        final Player player = talk.player();
        if (!isSentByTheElder(player, LOCKIRINS_2ND_NOTICE, RECEIPT_OF_CONTRIBUTION_2ND)) {
            talk.openNothingHere();
        } else if (items.has(player, CONTRIBUTION_OF_MARYSE)) {
            talk.open("30553-04.html");
        } else if (!items.has(player, MARYSES_REQUEST)) {
            items.give(player, MARYSES_REQUEST, 1);
            talk.open("30553-01.html");
        } else if (items.take(player, ANIMAL_SKIN, SKINS)) {
            items.takeAll(player, MARYSES_REQUEST);
            items.give(player, CONTRIBUTION_OF_MARYSE, 1);
            talk.open("30553-03.html");
        } else {
            talk.open("30553-02.html");
        }
    }

    private void talkToKeef(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.has(player, COLLECTION_LICENSE)) {
            talk.openNothingHere();
        } else if (items.has(player, RECEIPT_OF_CONTRIBUTION_3RD)) {
            talk.open("30534-04.html");
        } else if (items.take(player, LOCKIRINS_3RD_NOTICE, 1)) {
            talk.open("30534-01.html");
        } else {
            talk.open(items.has(player, PROCURATION_OF_TOROCCO) ? "30534-03.html" : "30534-02.html");
        }
    }

    private void payForTorocco(QuestClick click) {
        final Player player = click.player();
        if (!items.has(player, PROCURATION_OF_TOROCCO)) {
            return;
        }
        if (!items.take(player, Inventory.ADENA_ID, DUES_OF_TOROCCO)) {
            click.open("30534-03a.html");
            return;
        }

        items.takeAll(player, PROCURATION_OF_TOROCCO);
        items.give(player, RECEIPT_OF_CONTRIBUTION_3RD, 1);
        click.open("30534-03b.html");
    }

    private void askToroccoToPay(QuestTalk talk) {
        final Player player = talk.player();
        if (isSentByTheElder(player, LOCKIRINS_3RD_NOTICE, RECEIPT_OF_CONTRIBUTION_3RD)) {
            talk.open(items.has(player, PROCURATION_OF_TOROCCO) ? "30555-03.html" : "30555-01.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void receiveTheProcuration(QuestClick click) {
        final Player player = click.player();
        if (isSentByTheElder(player, LOCKIRINS_3RD_NOTICE, RECEIPT_OF_CONTRIBUTION_3RD)
                && !items.has(player, PROCURATION_OF_TOROCCO)) {
            items.give(player, PROCURATION_OF_TOROCCO, 1);
            click.open("30555-02.html");
        }
    }

    private void talkToNikola(QuestTalk talk) {
        final Player player = talk.player();
        if (items.has(player, MAPHR_TABLET_FRAGMENT)) {
            talk.open("30621-09.html");
        } else if (items.has(player, NIKOLAS_LIST)) {
            talk.open(items.has(player, KEY_OF_TITAN) ? "30621-08.html" : "30621-07.html");
        } else if (items.take(player, PATTERN_OF_KEYHOLE, 1)) {
            items.give(player, RECIPE_TITAN_KEY, 1);
            items.give(player, NIKOLAS_LIST, 1);
            talk.progress().advanceTo(HUNT_FOR_THE_KEY);
            talk.open("30621-06.html");
        } else if (items.has(player, CLAY_DOUGH)) {
            talk.open("30621-05.html");
        } else {
            items.takeAll(player, PARMANS_LETTER);
            talk.open("30621-01.html");
        }
    }

    private void receiveTheClay(QuestClick click) {
        if (!hasAny(click.player(), CLAY_DOUGH, PATTERN_OF_KEYHOLE, NIKOLAS_LIST, MAPHR_TABLET_FRAGMENT)) {
            items.give(click.player(), CLAY_DOUGH, 1);
            click.progress().advanceTo(COPY_THE_KEYHOLE);
            click.open("30621-04.html");
        }
    }

    private void copyTheKeyhole(QuestClick click) {
        if (items.take(click.player(), CLAY_DOUGH, 1)) {
            items.give(click.player(), PATTERN_OF_KEYHOLE, 1);
            click.progress().advanceTo(BRING_THE_PATTERN);
            click.open("30622-02.html");
        }
    }

    private void openTheBox(QuestClick click) {
        final Player player = click.player();
        if (items.take(player, KEY_OF_TITAN, 1)) {
            items.takeAll(player, NIKOLAS_LIST, RECIPE_TITAN_KEY, STAKATO_SHELL, TOAD_LORD_SAC, MARSH_SPIDER_THORN);
            items.give(player, MAPHR_TABLET_FRAGMENT, 1);
            click.progress().advanceTo(RETURN);
            click.open("30622-04.html");
        }
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.has(player, MAPHR_TABLET_FRAGMENT)) {
            talk.openNothingHere();
            return;
        }

        items.rewardAdena(player, 217_682);
        items.give(player, MARK_OF_PROSPERITY, 1);
        quests.rewardExperience(player, 1_199_958, 80_080);
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("30104-13.html");
    }

    private void countTheTokens(Player player, QuestProgress progress) {
        if (items.hasAll(player, TOKENS)) {
            progress.advanceTo(BRING_THE_TOKENS);
        }
    }

    /** A debtor pays once the elder has read the notice, and until the elder has given the receipt. */
    private boolean isSentByTheElder(Player player, int notice, int receipt) {
        return items.has(player, COLLECTION_LICENSE) && !hasAny(player, notice, receipt);
    }

    private boolean hasTheMaterials(Player player) {
        return (items.count(player, STAKATO_SHELL) >= SHELLS)
                && (items.count(player, TOAD_LORD_SAC) >= SACS)
                && (items.count(player, MARSH_SPIDER_THORN) >= THORNS);
    }

    private boolean hasAny(Player player, int... itemIds) {
        return Arrays.stream(itemIds).anyMatch(itemId -> items.has(player, itemId));
    }
}
