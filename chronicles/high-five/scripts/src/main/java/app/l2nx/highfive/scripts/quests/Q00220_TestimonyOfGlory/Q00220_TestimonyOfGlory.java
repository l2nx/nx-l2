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
package app.l2nx.highfive.scripts.quests.Q00220_TestimonyOfGlory;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.data.enums.CategoryType;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.Radar;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.CalledNpc;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.quests.SecondClassDiamonds;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Testimony Of Glory (220)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00220_TestimonyOfGlory implements Script {
    // NPCs
    private static final int PREFECT_KASMAN = 30501;
    private static final int PREFECT_VOKIAN = 30514;
    private static final int SEER_MANAKIA = 30515;
    private static final int FLAME_LORD_KAKAI = 30565;
    private static final int SEER_TANAPI = 30571;
    private static final int BREKA_CHIEF_VOLTAR = 30615;
    private static final int ENKU_CHIEF_KEPRA = 30616;
    private static final int TUREK_CHIEF_BURAI = 30617;
    private static final int LEUNT_CHIEF_HARAK = 30618;
    private static final int VUKU_CHIEF_DRIKO = 30619;
    private static final int GANDI_CHIEF_CHIANTA = 30642;

    // Items
    private static final int VOKIANS_ORDER = 3204;
    private static final int MANASHEN_SHARD = 3205;
    private static final int TYRANT_TALON = 3206;
    private static final int GUARDIAN_BASILISK_FANG = 3207;
    private static final int VOKIANS_ORDER2 = 3208;
    private static final int NECKLACE_OF_AUTHORITY = 3209;
    private static final int CHIANTA_1ST_ORDER = 3210;
    private static final int SCEPTER_OF_BREKA = 3211;
    private static final int SCEPTER_OF_ENKU = 3212;
    private static final int SCEPTER_OF_VUKU = 3213;
    private static final int SCEPTER_OF_TUREK = 3214;
    private static final int SCEPTER_OF_TUNATH = 3215;
    private static final int CHIANTA_2ND_ORDER = 3216;
    private static final int CHIANTA_3RD_ORDER = 3217;
    private static final int TAMLIN_ORC_SKULL = 3218;
    private static final int TIMAK_ORC_HEAD = 3219;
    private static final int SCEPTER_BOX = 3220;
    private static final int PASHIKAS_HEAD = 3221;
    private static final int VULTUS_HEAD = 3222;
    private static final int GLOVE_OF_VOLTAR = 3223;
    private static final int ENKU_OVERLORD_HEAD = 3224;
    private static final int GLOVE_OF_KEPRA = 3225;
    private static final int MAKUM_BUGBEAR_HEAD = 3226;
    private static final int GLOVE_OF_BURAI = 3227;
    private static final int MANAKIA_1ST_LETTER = 3228;
    private static final int MANAKIA_2ND_LETTER = 3229;
    private static final int KASMANS_1ST_LETTER = 3230;
    private static final int KASMANS_2ND_LETTER = 3231;
    private static final int KASMANS_3RD_LETTER = 3232;
    private static final int DRIKOS_CONTRACT = 3233;
    private static final int STAKATO_DRONE_HUSK = 3234;
    private static final int TANAPIS_ORDER = 3235;
    private static final int SCEPTER_OF_TANTOS = 3236;
    private static final int RITUAL_BOX = 3237;

    // Reward
    private static final int MARK_OF_GLORY = 3203;
    private static final int DIMENSIONAL_DIAMOND = 7562;

    // Monster
    private static final int TYRANT = 20192;
    private static final int TYRANT_KINGPIN = 20193;
    private static final int MARSH_STAKATO_DRONE = 20234;
    private static final int GUARDIAN_BASILISK = 20550;
    private static final int MANASHEN_GARGOYLE = 20563;
    private static final int TIMAK_ORC = 20583;
    private static final int TIMAK_ORC_ARCHER = 20584;
    private static final int TIMAK_ORC_SOLDIER = 20585;
    private static final int TIMAK_ORC_WARRIOR = 20586;
    private static final int TIMAK_ORC_SHAMAN = 20587;
    private static final int TIMAK_ORC_OVERLORD = 20588;
    private static final int TAMLIN_ORC = 20601;
    private static final int TAMLIN_ORC_ARCHER = 20602;
    private static final int RAGNA_ORC_OVERLORD = 20778;
    private static final int RAGNA_ORC_SEER = 20779;

    // Quest Monster
    private static final int PASHIKA_SON_OF_VOLTAR = 27080;
    private static final int VULTUS_SON_OF_VOLTAR = 27081;
    private static final int ENKU_ORC_OVERLORD = 27082;
    private static final int MAKUM_BUGBEAR_THUG = 27083;
    private static final int REVENANT_OF_TANTOS_CHIEF = 27086;

    // Misc
    private static final int MIN_LEVEL = 37;
    private static final int PROOFS = 10;
    private static final int HEADS = 20;
    private static final int NOBODY = 0;
    private static final Duration STAY_OF_THE_CALLED = Duration.ofSeconds(200);

    private static final int TRIAL_OF_VOKIAN = 1;
    private static final int RETURN_TO_VOKIAN = 2;
    private static final int MEET_CHIANTA = 3;
    private static final int RECOVER_THE_SCEPTERS = 4;
    private static final int RETURN_TO_CHIANTA = 5;
    private static final int PUNISH_THE_BETRAYERS = 6;
    private static final int BRING_THE_HEADS = 7;
    private static final int MEET_TANAPI = 8;
    private static final int FIND_THE_SCEPTER_OF_TANTOS = 9;
    private static final int RETURN_TO_TANAPI = 10;
    private static final int MEET_KAKAI = 11;

    private static final Tribe BREKA = Tribe.builder()
            .envoy(SEER_MANAKIA)
            .question("30515-04.html")
            .errand("30515-03.html")
            .reminder("30515-04.html")
            .praise("30515-02.html")
            .chief(BREKA_CHIEF_VOLTAR)
            .place(new Location(80100, 119991, -2264))
            .letter(MANAKIA_1ST_LETTER)
            .pledge(GLOVE_OF_VOLTAR)
            .trophies(List.of(
                    Trophy.builder()
                            .item(PASHIKAS_HEAD)
                            .count(1)
                            .fighter(PASHIKA_SON_OF_VOLTAR)
                            .build(),
                    Trophy.builder()
                            .item(VULTUS_HEAD)
                            .count(1)
                            .fighter(VULTUS_SON_OF_VOLTAR)
                            .build()))
            .scepter(SCEPTER_OF_BREKA)
            .challenge("30615-04.html")
            .unbroken("30615-05.html")
            .defeated("30615-06.html")
            .settled("30615-07.html")
            .later("30615-08.html")
            .build();
    private static final Tribe ENKU = Tribe.builder()
            .envoy(SEER_MANAKIA)
            .question("30515-05.html")
            .errand("30515-06.html")
            .reminder("30515-07.html")
            .praise("30515-05.html")
            .chief(ENKU_CHIEF_KEPRA)
            .place(new Location(19815, 189703, -3032))
            .letter(MANAKIA_2ND_LETTER)
            .pledge(GLOVE_OF_KEPRA)
            .trophies(List.of(Trophy.builder()
                    .item(ENKU_OVERLORD_HEAD)
                    .count(4)
                    .fighter(ENKU_ORC_OVERLORD)
                    .build()))
            .scepter(SCEPTER_OF_ENKU)
            .challenge("30616-04.html")
            .unbroken("30616-05.html")
            .defeated("30616-06.html")
            .settled("30616-07.html")
            .later("30616-08.html")
            .build();
    private static final Tribe TUREK = Tribe.builder()
            .envoy(PREFECT_KASMAN)
            .question("30501-05.html")
            .errand("30501-06.html")
            .reminder("30501-07.html")
            .praise("30501-05.html")
            .chief(TUREK_CHIEF_BURAI)
            .place(new Location(-94294, 110818, -3563))
            .letter(KASMANS_2ND_LETTER)
            .pledge(GLOVE_OF_BURAI)
            .trophies(List.of(Trophy.builder()
                    .item(MAKUM_BUGBEAR_HEAD)
                    .count(2)
                    .fighter(MAKUM_BUGBEAR_THUG)
                    .build()))
            .scepter(SCEPTER_OF_TUREK)
            .challenge("30617-03.html")
            .unbroken("30617-04.html")
            .defeated("30617-05.html")
            .settled("30617-06.html")
            .later("30617-07.html")
            .build();
    private static final Tribe VUKU = Tribe.builder()
            .envoy(PREFECT_KASMAN)
            .question("30501-02.html")
            .errand("30501-03.html")
            .reminder("30501-04.html")
            .praise("30501-02.html")
            .chief(VUKU_CHIEF_DRIKO)
            .place(new Location(-2150, 124443, -3724))
            .letter(KASMANS_1ST_LETTER)
            .pledge(DRIKOS_CONTRACT)
            .trophies(List.of(Trophy.builder()
                    .item(STAKATO_DRONE_HUSK)
                    .count(30)
                    .fighter(NOBODY)
                    .build()))
            .scepter(SCEPTER_OF_VUKU)
            .challenge("30619-03.html")
            .unbroken("30619-04.html")
            .defeated("30619-05.html")
            .settled("30619-06.html")
            .later("30619-07.html")
            .build();
    /** They have waited for the messenger: the letter is enough, without a pledge or a fight. */
    private static final Tribe TUNATH = Tribe.builder()
            .envoy(PREFECT_KASMAN)
            .question("30501-08.html")
            .errand("30501-09.html")
            .reminder("30501-10.html")
            .praise("30501-08.html")
            .chief(LEUNT_CHIEF_HARAK)
            .place(new Location(-55217, 200628, -3724))
            .letter(KASMANS_3RD_LETTER)
            .trophies(List.of())
            .scepter(SCEPTER_OF_TUNATH)
            .challenge("30618-03.html")
            .settled("30618-04.html")
            .later("30618-05.html")
            .build();

    private static final List<Tribe> TRIBES = List.of(BREKA, ENKU, TUREK, VUKU, TUNATH);
    private static final int[] SCEPTERS =
            TRIBES.stream().mapToInt(Tribe::scepter).toArray();

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final NpcAi ai;
    private final Timers timers;
    private final Speech speech;

    /** Who has called a fighter or the revenant. */
    private final ScriptState<CalledNpc> calls = ScriptState.of(CalledNpc.class, CalledNpc::new);

    private final ScriptState<Fighters> fighters = ScriptState.of(Fighters.class, Fighters::new);
    private final ScriptState<Spoken> spoken = ScriptState.of(Spoken.class, Spoken::new);

    /**
     * An apostate tribe with its scepter.
     *
     * @param envoy who writes the letter to the chief
     * @param question the link at the envoy, the next three are their answers
     * @param pledge what shows that the chief has read the letter; 0 for the tribe that asks for nothing
     * @param challenge the link at the chief that hands the letter over, the others are the answers of the chief
     */
    @Builder(toBuilder = true)
    private record Tribe(
            int envoy,
            String question,
            String errand,
            String reminder,
            String praise,
            int chief,
            Location place,
            int letter,
            int pledge,
            List<Trophy> trophies,
            int scepter,
            String challenge,
            String unbroken,
            String defeated,
            String settled,
            String later) {}

    /** @param fighter whom the chief sends for each, {@code NOBODY} when the player hunts for it in the open */
    @Builder(toBuilder = true)
    private record Trophy(int item, int count, int fighter) {}

    /** Those a chief has sent. */
    private static final class Fighters {
        private final List<CalledNpc> sent = new ArrayList<>();
    }

    private static final class Spoken {
        private int lines;
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 220)
                .items(
                        VOKIANS_ORDER,
                        MANASHEN_SHARD,
                        TYRANT_TALON,
                        GUARDIAN_BASILISK_FANG,
                        VOKIANS_ORDER2,
                        NECKLACE_OF_AUTHORITY,
                        CHIANTA_1ST_ORDER,
                        SCEPTER_OF_BREKA,
                        SCEPTER_OF_ENKU,
                        SCEPTER_OF_VUKU,
                        SCEPTER_OF_TUREK,
                        SCEPTER_OF_TUNATH,
                        CHIANTA_2ND_ORDER,
                        CHIANTA_3RD_ORDER,
                        TAMLIN_ORC_SKULL,
                        TIMAK_ORC_HEAD,
                        SCEPTER_BOX,
                        PASHIKAS_HEAD,
                        VULTUS_HEAD,
                        GLOVE_OF_VOLTAR,
                        ENKU_OVERLORD_HEAD,
                        GLOVE_OF_KEPRA,
                        MAKUM_BUGBEAR_HEAD,
                        GLOVE_OF_BURAI,
                        MANAKIA_1ST_LETTER,
                        MANAKIA_2ND_LETTER,
                        KASMANS_1ST_LETTER,
                        KASMANS_2ND_LETTER,
                        KASMANS_3RD_LETTER,
                        DRIKOS_CONTRACT,
                        STAKATO_DRONE_HUSK,
                        TANAPIS_ORDER,
                        SCEPTER_OF_TANTOS,
                        RITUAL_BOX);

        registerVokian(quest);
        registerChianta(quest);
        registerTheEnvoys(quest);
        registerTheTribes(quest);
        registerTheBetrayers(quest);
        registerTantos(on, quest);
    }

    private void registerVokian(QuestRegistration quest) {
        quest.start(PREFECT_VOKIAN)
                .requires(player -> player.getRace() == Race.ORC, "30514-01.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30514-02.html")
                .requires(player -> player.isInCategory(CategoryType.ORC_2ND_GROUP), "30514-01a.html")
                .offer("30514-03.htm")
                .pages("30514-04.htm")
                .accept("ACCEPT", this::begin);
        quest.talk(PREFECT_VOKIAN).atStep(TRIAL_OF_VOKIAN, RETURN_TO_VOKIAN).run(this::showTheProofs);
        quest.link(PREFECT_VOKIAN, "30514-07.html")
                .atStep(TRIAL_OF_VOKIAN, RETURN_TO_VOKIAN)
                .open();
        quest.talk(PREFECT_VOKIAN).atStep(MEET_CHIANTA).open("30514-09.html");
        quest.giveAgain(items, PREFECT_VOKIAN, VOKIANS_ORDER2, MEET_CHIANTA);
        quest.talk(PREFECT_VOKIAN).atStep(MEET_TANAPI).open("30514-10.html");

        registerAProof(quest, MANASHEN_SHARD, MANASHEN_GARGOYLE);
        registerAProof(quest, TYRANT_TALON, TYRANT, TYRANT_KINGPIN);
        registerAProof(quest, GUARDIAN_BASILISK_FANG, GUARDIAN_BASILISK);
    }

    /** Trophies the player has destroyed can be hunted for again, so each hunt goes on until they are handed over. */
    private void registerAProof(QuestRegistration quest, int proof, int... prey) {
        quest.kill(prey).atStep(TRIAL_OF_VOKIAN, RETURN_TO_VOKIAN).byKiller().run(kill -> {
            if (items.collect(kill.player(), kill.npc(), proof, 1, PROOFS) && hasTheProofs(kill.player())) {
                kill.progress().advanceQuietlyTo(RETURN_TO_VOKIAN);
            }
        });
    }

    private void registerChianta(QuestRegistration quest) {
        quest.talk(GANDI_CHIEF_CHIANTA).atStep(MEET_CHIANTA).open("30642-01.html");
        quest.link(GANDI_CHIEF_CHIANTA, "30642-02.html").atStep(MEET_CHIANTA).open();
        quest.link(GANDI_CHIEF_CHIANTA, "30642-03.html").atStep(MEET_CHIANTA).run(this::setOutForTheScepters);
        quest.talk(GANDI_CHIEF_CHIANTA)
                .atStep(RECOVER_THE_SCEPTERS, RETURN_TO_CHIANTA)
                .run(talk -> talk.open(items.hasAll(talk.player(), SCEPTERS) ? "30642-05.html" : "30642-04.html"));
        quest.link(GANDI_CHIEF_CHIANTA, "30642-07.html")
                .atStep(RECOVER_THE_SCEPTERS, RETURN_TO_CHIANTA)
                .run(this::handOverTheScepters);
        quest.talk(GANDI_CHIEF_CHIANTA)
                .atStep(PUNISH_THE_BETRAYERS, BRING_THE_HEADS)
                .run(this::bringTheHeads);
        quest.talk(GANDI_CHIEF_CHIANTA).atStep(MEET_TANAPI).open("30642-12.html");
        quest.giveAgain(items, GANDI_CHIEF_CHIANTA, SCEPTER_BOX, MEET_TANAPI);
        quest.talk(GANDI_CHIEF_CHIANTA)
                .atStep(FIND_THE_SCEPTER_OF_TANTOS, RETURN_TO_TANAPI, MEET_KAKAI)
                .open("30642-13.html");
    }

    private void registerTheEnvoys(QuestRegistration quest) {
        quest.talk(PREFECT_KASMAN)
                .atStep(RECOVER_THE_SCEPTERS, RETURN_TO_CHIANTA)
                .open("30501-01.html");
        quest.talk(PREFECT_KASMAN)
                .atStep(PUNISH_THE_BETRAYERS, BRING_THE_HEADS, MEET_TANAPI)
                .open("30501-11.html");
        quest.talk(SEER_MANAKIA).atStep(RECOVER_THE_SCEPTERS, RETURN_TO_CHIANTA).open("30515-01.html");
        quest.talk(SEER_MANAKIA)
                .atStep(PUNISH_THE_BETRAYERS, BRING_THE_HEADS, MEET_TANAPI)
                .open("30515-08.html");
    }

    /** A scepter the player has destroyed can be won again until all are handed over. */
    private void registerTheTribes(QuestRegistration quest) {
        for (Tribe tribe : TRIBES) {
            quest.link(tribe.envoy(), tribe.question())
                    .atStep(RECOVER_THE_SCEPTERS, RETURN_TO_CHIANTA)
                    .run(click -> askAbout(click, tribe));
            quest.talk(tribe.chief())
                    .atStep(RECOVER_THE_SCEPTERS, RETURN_TO_CHIANTA)
                    .run(talk -> negotiate(talk, tribe));
            quest.link(tribe.chief(), tribe.challenge())
                    .atStep(RECOVER_THE_SCEPTERS, RETURN_TO_CHIANTA)
                    .run(click -> showTheLetter(click, tribe));
            quest.talk(tribe.chief())
                    .atStep(PUNISH_THE_BETRAYERS, BRING_THE_HEADS, MEET_TANAPI)
                    .open(tribe.later());
        }
        quest.link(BREKA_CHIEF_VOLTAR, "30615-03.html")
                .atStep(RECOVER_THE_SCEPTERS, RETURN_TO_CHIANTA)
                .open();
        quest.link(ENKU_CHIEF_KEPRA, "30616-03.html")
                .atStep(RECOVER_THE_SCEPTERS, RETURN_TO_CHIANTA)
                .open();
        quest.link(TUREK_CHIEF_BURAI, "30617-04.html")
                .atStep(RECOVER_THE_SCEPTERS, RETURN_TO_CHIANTA)
                .open();

        quest.kill(PASHIKA_SON_OF_VOLTAR)
                .atStep(RECOVER_THE_SCEPTERS, RETURN_TO_CHIANTA)
                .byEveryMember()
                .run(kill -> defeatASon(kill, PASHIKAS_HEAD));
        quest.kill(VULTUS_SON_OF_VOLTAR)
                .atStep(RECOVER_THE_SCEPTERS, RETURN_TO_CHIANTA)
                .byEveryMember()
                .run(kill -> defeatASon(kill, VULTUS_HEAD));
        quest.kill(ENKU_ORC_OVERLORD)
                .atStep(RECOVER_THE_SCEPTERS, RETURN_TO_CHIANTA)
                .byEveryMember()
                .run(kill -> defeatAGuard(kill, ENKU));
        quest.kill(MAKUM_BUGBEAR_THUG)
                .atStep(RECOVER_THE_SCEPTERS, RETURN_TO_CHIANTA)
                .byEveryMember()
                .run(kill -> defeatAGuard(kill, TUREK));
        quest.kill(MARSH_STAKATO_DRONE)
                .atStep(RECOVER_THE_SCEPTERS, RETURN_TO_CHIANTA)
                .byKiller()
                .run(this::collectAHusk);
    }

    private void registerTheBetrayers(QuestRegistration quest) {
        registerABetrayer(
                quest,
                TIMAK_ORC_HEAD,
                TIMAK_ORC,
                TIMAK_ORC_ARCHER,
                TIMAK_ORC_SOLDIER,
                TIMAK_ORC_WARRIOR,
                TIMAK_ORC_SHAMAN,
                TIMAK_ORC_OVERLORD);
        registerABetrayer(quest, TAMLIN_ORC_SKULL, TAMLIN_ORC, TAMLIN_ORC_ARCHER);
    }

    private void registerABetrayer(QuestRegistration quest, int head, int... prey) {
        quest.kill(prey)
                .atStep(PUNISH_THE_BETRAYERS, BRING_THE_HEADS)
                .byKiller()
                .run(kill -> {
                    if (items.collect(kill.player(), kill.npc(), head, 1, HEADS) && hasTheHeads(kill.player())) {
                        kill.progress().advanceQuietlyTo(BRING_THE_HEADS);
                    }
                });
    }

    private void registerTantos(ScriptRegistration on, QuestRegistration quest) {
        quest.talk(SEER_TANAPI).atStep(MEET_TANAPI).open("30571-01.html");
        quest.link(SEER_TANAPI, "30571-02.html").atStep(MEET_TANAPI).open();
        quest.link(SEER_TANAPI, "30571-03.html").atStep(MEET_TANAPI).run(this::promiseToFindTheScepter);
        quest.talk(SEER_TANAPI)
                .atStep(FIND_THE_SCEPTER_OF_TANTOS, RETURN_TO_TANAPI)
                .run(this::bringTheScepterOfTantos);
        quest.talk(SEER_TANAPI).atStep(MEET_KAKAI).open("30571-06.html");
        quest.giveAgain(items, SEER_TANAPI, RITUAL_BOX, MEET_KAKAI);

        quest.talk(FLAME_LORD_KAKAI)
                .atStep(MEET_TANAPI, FIND_THE_SCEPTER_OF_TANTOS, RETURN_TO_TANAPI)
                .open("30565-01.html");
        quest.talk(FLAME_LORD_KAKAI).atStep(MEET_KAKAI).run(this::reward);

        on.npc(RAGNA_ORC_OVERLORD, RAGNA_ORC_SEER).attack(this::suspectALackey);
        quest.kill(RAGNA_ORC_OVERLORD, RAGNA_ORC_SEER)
                .atStep(FIND_THE_SCEPTER_OF_TANTOS, RETURN_TO_TANAPI)
                .byKiller()
                .run(this::disturbTheCeremony);
        on.npc(REVENANT_OF_TANTOS_CHIEF).attack(this::lament);
        quest.kill(REVENANT_OF_TANTOS_CHIEF)
                .atStep(FIND_THE_SCEPTER_OF_TANTOS, RETURN_TO_TANAPI)
                .byEveryMember()
                .run(this::takeTheScepterOfTantos);
    }

    private void begin(QuestClick click) {
        final Player player = click.player();
        quests.playMilestone(player);
        items.give(player, VOKIANS_ORDER, 1);
        if (SecondClassDiamonds.areDueTo(player)) {
            items.give(player, DIMENSIONAL_DIAMOND, 109);
            SecondClassDiamonds.given(player);
            click.open("30514-05a.htm");
        } else {
            click.open("30514-05.htm");
        }
    }

    private void showTheProofs(QuestTalk talk) {
        final Player player = talk.player();
        if (!hasTheProofs(player)) {
            talk.open("30514-06.html");
            return;
        }

        items.takeAll(player, VOKIANS_ORDER, MANASHEN_SHARD, TYRANT_TALON, GUARDIAN_BASILISK_FANG);
        items.give(player, VOKIANS_ORDER2, 1);
        items.give(player, NECKLACE_OF_AUTHORITY, 1);
        talk.progress().advanceTo(MEET_CHIANTA);
        talk.open("30514-08.html");
    }

    private boolean hasTheProofs(Player player) {
        return (items.count(player, MANASHEN_SHARD) >= PROOFS)
                && (items.count(player, TYRANT_TALON) >= PROOFS)
                && (items.count(player, GUARDIAN_BASILISK_FANG) >= PROOFS);
    }

    private void setOutForTheScepters(QuestClick click) {
        if (!items.take(click.player(), VOKIANS_ORDER2, 1)) {
            click.openNothingHere();
            return;
        }

        items.give(click.player(), CHIANTA_1ST_ORDER, 1);
        click.progress().advanceTo(RECOVER_THE_SCEPTERS);
        click.open("30642-03.html");
    }

    /** Whatever the player has lost on the way, they get another letter and go to the chief once more. */
    private void askAbout(QuestClick click, Tribe tribe) {
        final Player player = click.player();
        if (items.has(player, tribe.scepter())) {
            click.open(tribe.praise());
            return;
        }

        final boolean underWay =
                items.has(player, tribe.letter()) || items.has(player, tribe.pledge()) || hasTheTrophies(player, tribe);
        if (!underWay) {
            items.give(player, tribe.letter(), 1);
        }
        final Location place = tribe.place();
        Radar.mark(player, place.getX(), place.getY(), place.getZ());
        click.open(underWay ? tribe.reminder() : tribe.errand());
    }

    private void negotiate(QuestTalk talk, Tribe tribe) {
        final Player player = talk.player();
        if (items.has(player, tribe.scepter())) {
            talk.open(tribe.settled());
        } else if (hasTheTrophies(player, tribe)) {
            tribe.trophies().forEach(trophy -> items.takeAll(player, trophy.item()));
            items.takeAll(player, tribe.pledge());
            winTheScepter(player, talk.progress(), tribe);
            talk.open(tribe.defeated());
        } else if (items.has(player, tribe.pledge())) {
            sendFighters(talk.npc(), player, tribe);
            talk.open(tribe.unbroken());
        } else if (items.has(player, tribe.letter())) {
            final Location place = tribe.place();
            Radar.unmark(player, place.getX(), place.getY(), place.getZ());
            talk.open(tribe.chief() + "-02.html");
        } else {
            talk.open(tribe.chief() + "-01.html");
        }
    }

    private void showTheLetter(QuestClick click, Tribe tribe) {
        final Player player = click.player();
        if (!items.take(player, tribe.letter(), 1)) {
            click.openNothingHere();
            return;
        }

        if (tribe.trophies().isEmpty()) {
            winTheScepter(player, click.progress(), tribe);
        } else {
            items.give(player, tribe.pledge(), 1);
            sendFighters(click.npc(), player, tribe);
        }
        click.open(tribe.challenge());
    }

    private void winTheScepter(Player player, QuestProgress progress, Tribe tribe) {
        items.give(player, tribe.scepter(), 1);
        if (items.hasAll(player, SCEPTERS)) {
            progress.advanceTo(RETURN_TO_CHIANTA);
        }
    }

    private boolean hasTheTrophies(Player player, Tribe tribe) {
        return !tribe.trophies().isEmpty()
                && tribe.trophies().stream().allMatch(trophy -> items.count(player, trophy.item()) >= trophy.count());
    }

    /** One for each head the player still needs, and no others while one of the last is there. */
    private void sendFighters(Npc chief, Player player, Tribe tribe) {
        final List<CalledNpc> sent = fighters.of(chief).sent;
        sent.removeIf(fighter -> !fighter.isThere());
        if (sent.stream().anyMatch(fighter -> fighter.isCalledBy(player))) {
            return;
        }

        for (Trophy trophy : tribe.trophies()) {
            final long missing = trophy.fighter() == NOBODY ? 0 : trophy.count() - items.count(player, trophy.item());
            for (int i = 0; i < missing; i++) {
                final Npc fighter = call(trophy.fighter(), chief, player);
                sent.add(calls.of(fighter));
                ai.attack(fighter, player);
            }
        }
    }

    private Npc call(int npcId, Npc beside, Player caller) {
        final Npc called = spawns.spawnNear(npcId, beside.getLocation());
        calls.of(called).set(called, caller);
        timers.with(called).after(STAY_OF_THE_CALLED, () -> {
            // The kill is told a while after the death.
            if (!called.isDead()) {
                spawns.despawn(called);
            }
        });
        return called;
    }

    private void defeatASon(QuestKill kill, int head) {
        final Player player = kill.player();
        if (!isAnswerToTheChallenge(kill, BREKA) || items.has(player, head)) {
            return;
        }

        items.give(player, head, 1);
        if (hasTheTrophies(player, BREKA)) {
            items.takeAll(player, BREKA.pledge());
            quests.playMilestone(player);
        } else {
            quests.playFound(player);
        }
    }

    private void defeatAGuard(QuestKill kill, Tribe tribe) {
        final Trophy head = tribe.trophies().getFirst();
        if (isAnswerToTheChallenge(kill, tribe)
                && items.collect(kill.player(), kill.npc(), head.item(), 1, head.count())) {
            items.takeAll(kill.player(), tribe.pledge());
        }
    }

    private boolean isAnswerToTheChallenge(QuestKill kill, Tribe tribe) {
        return calls.of(kill.npc()).isCalledBy(kill.player()) && items.has(kill.player(), tribe.pledge());
    }

    private void collectAHusk(QuestKill kill) {
        if (items.has(kill.player(), DRIKOS_CONTRACT)) {
            final Trophy husk = VUKU.trophies().getFirst();
            items.collect(kill.player(), kill.npc(), husk.item(), 1, husk.count());
        }
    }

    private void handOverTheScepters(QuestClick click) {
        final Player player = click.player();
        if (!items.take(
                player,
                Arrays.stream(SCEPTERS)
                        .mapToObj(scepter -> Items.item(scepter, 1))
                        .toList())) {
            click.openNothingHere();
            return;
        }

        items.takeAll(player, CHIANTA_1ST_ORDER);
        items.give(player, CHIANTA_3RD_ORDER, 1);
        click.progress().advanceTo(PUNISH_THE_BETRAYERS);
        click.open("30642-07.html");
    }

    private void bringTheHeads(QuestTalk talk) {
        final Player player = talk.player();
        if (!hasTheHeads(player)) {
            talk.open("30642-10.html");
            return;
        }

        items.takeAll(player, NECKLACE_OF_AUTHORITY, CHIANTA_3RD_ORDER, TAMLIN_ORC_SKULL, TIMAK_ORC_HEAD);
        items.give(player, SCEPTER_BOX, 1);
        talk.progress().advanceTo(MEET_TANAPI);
        talk.open("30642-11.html");
    }

    private boolean hasTheHeads(Player player) {
        return (items.count(player, TAMLIN_ORC_SKULL) >= HEADS) && (items.count(player, TIMAK_ORC_HEAD) >= HEADS);
    }

    private void promiseToFindTheScepter(QuestClick click) {
        if (!items.take(click.player(), SCEPTER_BOX, 1)) {
            click.openNothingHere();
            return;
        }

        items.give(click.player(), TANAPIS_ORDER, 1);
        click.progress().advanceTo(FIND_THE_SCEPTER_OF_TANTOS);
        click.open("30571-03.html");
    }

    private void suspectALackey(Attack hit) {
        final Spoken said = spoken.of(hit.npc());
        if ((said.lines == 0) && isWithoutTheScepterOfTantos(hit.player())) {
            said.lines = 1;
            speech.say(hit.npc(), NpcStringId.IS_IT_A_LACKEY_OF_KAKAI);
        }
    }

    private void disturbTheCeremony(QuestKill kill) {
        if (!items.has(kill.player(), SCEPTER_OF_TANTOS)) {
            call(REVENANT_OF_TANTOS_CHIEF, kill.npc(), kill.player());
            speech.say(kill.npc(), NpcStringId.TOO_LATE);
        }
    }

    private void lament(Attack hit) {
        final Npc revenant = hit.npc();
        final Spoken said = spoken.of(revenant);
        if (!isWithoutTheScepterOfTantos(hit.player())) {
            return;
        }

        if (said.lines == 0) {
            said.lines = 1;
            speech.say(revenant, NpcStringId.HOW_REGRETFUL_UNJUST_DISHONOR);
        } else if ((said.lines == 1) && (revenant.getCurrentHp() < (revenant.getMaxHp() / 3))) {
            said.lines = 2;
            speech.say(revenant, NpcStringId.INDIGNANT_AND_UNFAIR_DEATH);
        }
    }

    private boolean isWithoutTheScepterOfTantos(Player player) {
        return quests.of(player, getClass()).isStarted() && !items.has(player, SCEPTER_OF_TANTOS);
    }

    private void takeTheScepterOfTantos(QuestKill kill) {
        final Player player = kill.player();
        if (!calls.of(kill.npc()).isCalledBy(player) || items.has(player, SCEPTER_OF_TANTOS)) {
            return;
        }

        items.give(player, SCEPTER_OF_TANTOS, 1);
        speech.say(kill.npc(), NpcStringId.I_LL_GET_REVENGE_SOMEDAY);
        kill.progress().advanceTo(RETURN_TO_TANAPI);
    }

    private void bringTheScepterOfTantos(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.take(player, SCEPTER_OF_TANTOS, 1)) {
            talk.open("30571-04.html");
            return;
        }

        items.takeAll(player, TANAPIS_ORDER);
        items.give(player, RITUAL_BOX, 1);
        talk.progress().advanceTo(MEET_KAKAI);
        talk.open("30571-05.html");
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.has(player, RITUAL_BOX)) {
            talk.openNothingHere();
            return;
        }

        items.rewardAdena(player, 262_720);
        items.give(player, MARK_OF_GLORY, 1);
        quests.rewardExperience(player, 1_448_226, 96_648);
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("30565-02.html");
    }
}
