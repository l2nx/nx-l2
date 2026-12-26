/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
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
package app.l2nx.highfive.scripts.quests.Q00227_TestOfTheReformer;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.CalledNpc;
import app.l2nx.highfive.script.CalledNpcs;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.quests.SecondClassDiamonds;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Test Of The Reformer (227)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00227_TestOfTheReformer implements Script {
    // NPCs
    private static final int PRIESTESS_PUPINA = 30118;
    private static final int PREACHER_SLA = 30666;
    private static final int RAMUS = 30667;
    private static final int KATARI = 30668;
    private static final int KAKAN = 30669;
    private static final int NYAKURI = 30670;
    private static final int OL_MAHUM_PILGRIM = 30732;

    // Items
    private static final int BOOK_OF_REFORM = 2822;
    private static final int LETTER_OF_INTRODUCTION = 2823;
    private static final int SLAS_LETTER = 2824;
    private static final int GREETINGS = 2825;
    private static final int OL_MAHUM_MONEY = 2826;
    private static final int KATARIS_LETTER = 2827;
    private static final int NYAKURIS_LETTER = 2828;
    private static final int UNDEAD_LIST = 2829;
    private static final int RAMUSS_LETTER = 2830;
    private static final int RIPPED_DIARY = 2831;
    private static final int HUGE_NAIL = 2832;
    private static final int LETTER_OF_BETRAYER = 2833;
    private static final int BONE_FRAGMENT4 = 2834;
    private static final int BONE_FRAGMENT5 = 2835;
    private static final int BONE_FRAGMENT6 = 2836;
    private static final int BONE_FRAGMENT7 = 2837;
    private static final int BONE_FRAGMENT8 = 2838;
    private static final int KAKANS_LETTER = 3037;
    private static final int LETTER_GREETINGS1 = 5567;
    private static final int LETTER_GREETINGS2 = 5568;
    private static final int[] BONE_FRAGMENTS = {
        BONE_FRAGMENT4, BONE_FRAGMENT5, BONE_FRAGMENT6, BONE_FRAGMENT7, BONE_FRAGMENT8
    };

    // Rewards
    private static final int MARK_OF_REFORMER = 2821;
    private static final int DIMENSIONAL_DIAMOND = 7562;

    // Monsters
    private static final int MISERY_SKELETON = 20022;
    private static final int SKELETON_ARCHER = 20100;
    private static final int SKELETON_MARKSMAN = 20102;
    private static final int SKELETON_LORD = 20104;
    private static final int SILENT_HORROR = 20404;

    // Quest Monsters
    private static final int NAMELESS_REVENANT = 27099;
    private static final int ARURAUNE = 27128;
    private static final int OL_MAHUM_INSPECTOR = 27129;
    private static final int OL_MAHUM_BETRAYER = 27130;
    private static final int CRIMSON_WEREWOLF = 27131;
    private static final int KRUDEL_LIZARDMAN = 27132;

    // Skills
    private static final int DISRUPT_UNDEAD = 1031;
    private static final int SLEEP = 1069;
    private static final int VAMPIRIC_TOUCH = 1147;
    private static final int CURSE_WEAKNESS = 1164;
    private static final int CURSE_POISON = 1168;
    private static final int WIND_STRIKE = 1177;
    private static final int ICE_BOLD = 1184;
    private static final int DRYAD_ROOT = 1201;
    private static final int WIND_SHACKLE = 1206;
    /** The magic a werewolf does not notice. */
    private static final Set<Integer> SKILLS = Set.of(
            DISRUPT_UNDEAD,
            SLEEP,
            VAMPIRIC_TOUCH,
            CURSE_WEAKNESS,
            CURSE_POISON,
            WIND_STRIKE,
            ICE_BOLD,
            DRYAD_ROOT,
            WIND_SHACKLE);

    // Misc
    private static final int MIN_LEVEL = 39;
    private static final int DIARIES = 6;
    private static final int DETERMINED = 99_999;
    private static final Duration STAY = Duration.ofSeconds(305);
    private static final Duration STAY_OF_ARURAUNE = Duration.ofMinutes(10);

    private static final Raid RAID_OF_THE_INSPECTOR = Raid.builder()
            .enemy(OL_MAHUM_INSPECTOR)
            .placeOfTheEnemy(new Location(-4034, 40201, -3665))
            .placeOfThePilgrim(new Location(-4015, 40141, -3664))
            .build();
    private static final Raid RAID_OF_THE_WEREWOLF = Raid.builder()
            .enemy(CRIMSON_WEREWOLF)
            .placeOfTheEnemy(new Location(-9382, -89852, -2333))
            .placeOfThePilgrim(new Location(-9282, -89975, -2331))
            .build();
    private static final Raid RAID_OF_THE_LIZARDMAN = Raid.builder()
            .enemy(KRUDEL_LIZARDMAN)
            .placeOfTheEnemy(new Location(126019, -179983, -1781))
            .placeOfThePilgrim(new Location(125947, -180049, -1778))
            .build();
    private static final Location START_OF_THE_BETRAYER = new Location(-4106, 40174, -3660);
    private static final Location MOVE_TO = new Location(36787, -3709, 10000);

    private static final int LAY_THE_DEAD_TO_REST = 1;
    private static final int KILL_ARURAUNE = 2;
    private static final int BRING_THE_NAIL = 3;
    private static final int MEET_SLA = 4;
    private static final int MEET_KATARI = 5;
    private static final int PROTECT_THE_PILGRIM = 6;
    private static final int RETURN_TO_KATARI = 7;
    private static final int KILL_THE_BETRAYER = 8;
    private static final int BRING_THE_LETTER = 9;
    private static final int WARN_SLA = 10;
    private static final int MEET_KAKAN = 11;
    private static final int KILL_THE_WEREWOLF = 12;
    private static final int RETURN_TO_KAKAN = 13;
    private static final int MEET_NYAKURI = 14;
    private static final int KILL_THE_LIZARDMAN = 15;
    private static final int RETURN_TO_NYAKURI = 16;
    private static final int MEET_RAMUS = 17;
    private static final int GATHER_THE_BONES = 18;
    private static final int BRING_THE_BONES = 19;
    private static final int RETURN_TO_SLA = 20;

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Timers timers;
    private final NpcAi ai;
    private final Movements movements;
    private final Speech speech;
    private final Parties parties;

    private final ScriptState<Undead> undead = ScriptState.of(Undead.class, Undead::new);

    /** Who has called an NPC. */
    private final ScriptState<CalledNpc> calls = ScriptState.of(CalledNpc.class, CalledNpc::new);

    /** Those who have come to a disciple of Sla. */
    private final ScriptState<CalledNpcs> enemies = ScriptState.of(CalledNpcs.class, CalledNpcs::new);

    /** An enemy that attacks a pilgrim before the eyes of the player. */
    @Builder(toBuilder = true)
    private record Raid(int enemy, Location placeOfTheEnemy, Location placeOfThePilgrim) {}

    /** Only what was last struck with the right magic finds its rest. */
    private static final class Undead {
        private boolean blessed;
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 227)
                .items(
                        BOOK_OF_REFORM,
                        LETTER_OF_INTRODUCTION,
                        SLAS_LETTER,
                        GREETINGS,
                        OL_MAHUM_MONEY,
                        KATARIS_LETTER,
                        NYAKURIS_LETTER,
                        UNDEAD_LIST,
                        RAMUSS_LETTER,
                        RIPPED_DIARY,
                        HUGE_NAIL,
                        LETTER_OF_BETRAYER,
                        BONE_FRAGMENT4,
                        BONE_FRAGMENT5,
                        BONE_FRAGMENT6,
                        BONE_FRAGMENT7,
                        BONE_FRAGMENT8,
                        KAKANS_LETTER,
                        LETTER_GREETINGS1,
                        LETTER_GREETINGS2);

        registerPupina(on, quest);
        registerSla(quest);
        registerKatari(quest);
        registerKakan(on, quest);
        registerNyakuri(quest);
        registerRamus(quest);
    }

    private void registerPupina(ScriptRegistration on, QuestRegistration quest) {
        quest.start(PRIESTESS_PUPINA)
                .requires(
                        player -> (player.getPlayerClass() == PlayerClass.CLERIC)
                                || (player.getPlayerClass() == PlayerClass.SHILLIEN_ORACLE),
                        "30118-02.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30118-01.html")
                .offer("30118-03.htm")
                .accept("ACCEPT", this::begin);
        quest.talk(PRIESTESS_PUPINA).atStep(LAY_THE_DEAD_TO_REST, KILL_ARURAUNE).open("30118-04a.html");
        quest.talk(PRIESTESS_PUPINA)
                .atStep(BRING_THE_NAIL)
                .run(talk -> talk.open(items.has(talk.player(), HUGE_NAIL) ? "30118-05.html" : "30118-04a.html"));
        quest.link(PRIESTESS_PUPINA, "30118-06.html").atStep(BRING_THE_NAIL).run(this::bringTheNail);
        quest.giveAgain(items, PRIESTESS_PUPINA, BOOK_OF_REFORM, LAY_THE_DEAD_TO_REST, KILL_ARURAUNE, BRING_THE_NAIL);
        quest.giveAgain(items, PRIESTESS_PUPINA, LETTER_OF_INTRODUCTION, MEET_SLA);
        quest.talk(PRIESTESS_PUPINA)
                .atStep(
                        MEET_SLA,
                        MEET_KATARI,
                        PROTECT_THE_PILGRIM,
                        RETURN_TO_KATARI,
                        KILL_THE_BETRAYER,
                        BRING_THE_LETTER,
                        WARN_SLA,
                        MEET_KAKAN,
                        KILL_THE_WEREWOLF,
                        RETURN_TO_KAKAN,
                        MEET_NYAKURI,
                        KILL_THE_LIZARDMAN,
                        RETURN_TO_NYAKURI,
                        MEET_RAMUS,
                        GATHER_THE_BONES,
                        BRING_THE_BONES,
                        RETURN_TO_SLA)
                .open("30118-07.html");

        on.npc(NAMELESS_REVENANT).attack(this::strikeARevenant);
        quest.kill(NAMELESS_REVENANT)
                .atStep(LAY_THE_DEAD_TO_REST, KILL_ARURAUNE, BRING_THE_NAIL)
                .byKiller()
                .run(this::layToRest);
        quest.kill(ARURAUNE)
                .atStep(LAY_THE_DEAD_TO_REST, KILL_ARURAUNE, BRING_THE_NAIL)
                .byEveryMember()
                .run(this::pullTheNail);
    }

    private void registerSla(QuestRegistration quest) {
        quest.talk(PREACHER_SLA).atStep(MEET_SLA).open("30666-01.html");
        quest.link(PREACHER_SLA, "30666-02.html", "30666-03.html")
                .atStep(MEET_SLA)
                .open();
        quest.link(PREACHER_SLA, "30666-04.html").atStep(MEET_SLA).run(this::promiseToHelpTheDisciples);
        quest.talk(PREACHER_SLA).atStep(MEET_KATARI).open("30666-05.html");
        quest.giveAgain(items, PREACHER_SLA, SLAS_LETTER, MEET_KATARI);
        quest.talk(PREACHER_SLA).atStep(WARN_SLA).run(this::warnOfTheBetrayers);
        quest.talk(PREACHER_SLA)
                .atStep(
                        MEET_KAKAN,
                        KILL_THE_WEREWOLF,
                        RETURN_TO_KAKAN,
                        MEET_NYAKURI,
                        KILL_THE_LIZARDMAN,
                        RETURN_TO_NYAKURI,
                        MEET_RAMUS,
                        GATHER_THE_BONES,
                        BRING_THE_BONES)
                .open("30666-06b.html");
        quest.giveAgain(items, PREACHER_SLA, GREETINGS, MEET_KAKAN, KILL_THE_WEREWOLF, RETURN_TO_KAKAN);
        quest.giveAgain(
                items,
                PREACHER_SLA,
                LETTER_GREETINGS1,
                MEET_KAKAN,
                KILL_THE_WEREWOLF,
                RETURN_TO_KAKAN,
                MEET_NYAKURI,
                KILL_THE_LIZARDMAN,
                RETURN_TO_NYAKURI);
        quest.giveAgain(
                items,
                PREACHER_SLA,
                LETTER_GREETINGS2,
                MEET_KAKAN,
                KILL_THE_WEREWOLF,
                RETURN_TO_KAKAN,
                MEET_NYAKURI,
                KILL_THE_LIZARDMAN,
                RETURN_TO_NYAKURI,
                MEET_RAMUS);
        quest.talk(PREACHER_SLA).atStep(RETURN_TO_SLA).run(this::reward);
    }

    private void registerKatari(QuestRegistration quest) {
        quest.talk(KATARI).atStep(MEET_KATARI).run(this::meetKatari);
        quest.talk(KATARI).atStep(PROTECT_THE_PILGRIM).run(talk -> {
            bringTheEnemy(RAID_OF_THE_INSPECTOR, talk.npc(), talk.player());
            talk.open("30668-01.html");
        });
        quest.kill(OL_MAHUM_INSPECTOR)
                .atStep(PROTECT_THE_PILGRIM)
                .byEveryMember()
                .run(kill -> defeat(kill, RETURN_TO_KATARI));
        quest.talk(OL_MAHUM_PILGRIM).atStep(RETURN_TO_KATARI).run(this::acceptTheMoney);
        quest.talk(KATARI).atStep(RETURN_TO_KATARI, KILL_THE_BETRAYER).run(this::askForTheBetrayer);
        quest.kill(OL_MAHUM_BETRAYER).atStep(KILL_THE_BETRAYER).byEveryMember().run(this::searchTheBetrayer);
        quest.talk(KATARI).atStep(BRING_THE_LETTER).run(this::bringTheLetter);
        quest.talk(KATARI)
                .atStep(
                        WARN_SLA,
                        MEET_KAKAN,
                        KILL_THE_WEREWOLF,
                        RETURN_TO_KAKAN,
                        MEET_NYAKURI,
                        KILL_THE_LIZARDMAN,
                        RETURN_TO_NYAKURI,
                        MEET_RAMUS,
                        GATHER_THE_BONES,
                        BRING_THE_BONES,
                        RETURN_TO_SLA)
                .open("30668-04.html");
        quest.giveAgain(
                items,
                KATARI,
                KATARIS_LETTER,
                WARN_SLA,
                MEET_KAKAN,
                KILL_THE_WEREWOLF,
                RETURN_TO_KAKAN,
                MEET_NYAKURI,
                KILL_THE_LIZARDMAN,
                RETURN_TO_NYAKURI,
                MEET_RAMUS,
                GATHER_THE_BONES,
                BRING_THE_BONES,
                RETURN_TO_SLA);
    }

    private void registerKakan(ScriptRegistration on, QuestRegistration quest) {
        quest.talk(KAKAN).atStep(MEET_KAKAN, KILL_THE_WEREWOLF).open("30669-01.html");
        quest.link(KAKAN, "30669-02.html", "30669-05.html")
                .atStep(MEET_KAKAN, KILL_THE_WEREWOLF)
                .open();
        quest.link(KAKAN, "30669-03.html").atStep(MEET_KAKAN, KILL_THE_WEREWOLF).run(click -> {
            click.progress().advanceTo(KILL_THE_WEREWOLF);
            bringTheEnemy(RAID_OF_THE_WEREWOLF, click.npc(), click.player());
            click.open("30669-03.html");
        });
        on.npc(CRIMSON_WEREWOLF).attack(this::strikeTheWerewolf);
        quest.kill(CRIMSON_WEREWOLF)
                .atStep(KILL_THE_WEREWOLF)
                .byEveryMember()
                .run(kill -> defeat(kill, RETURN_TO_KAKAN));
        quest.talk(KAKAN).atStep(RETURN_TO_KAKAN).run(this::takeTheLetterOfKakan);
        quest.giveAgain(
                items,
                KAKAN,
                KAKANS_LETTER,
                MEET_NYAKURI,
                KILL_THE_LIZARDMAN,
                RETURN_TO_NYAKURI,
                MEET_RAMUS,
                GATHER_THE_BONES,
                BRING_THE_BONES,
                RETURN_TO_SLA);
    }

    private void registerNyakuri(QuestRegistration quest) {
        quest.talk(NYAKURI).atStep(MEET_NYAKURI, KILL_THE_LIZARDMAN).open("30670-01.html");
        quest.link(NYAKURI, "30670-02.html")
                .atStep(MEET_NYAKURI, KILL_THE_LIZARDMAN)
                .open();
        quest.link(NYAKURI, "30670-03.html")
                .atStep(MEET_NYAKURI, KILL_THE_LIZARDMAN)
                .run(click -> {
                    click.progress().advanceTo(KILL_THE_LIZARDMAN);
                    bringTheEnemy(RAID_OF_THE_LIZARDMAN, click.npc(), click.player());
                    click.open("30670-03.html");
                });
        quest.kill(KRUDEL_LIZARDMAN)
                .atStep(KILL_THE_LIZARDMAN)
                .byEveryMember()
                .run(kill -> defeat(kill, RETURN_TO_NYAKURI));
        quest.talk(NYAKURI).atStep(RETURN_TO_NYAKURI).run(this::takeTheLetterOfNyakuri);
        quest.giveAgain(items, NYAKURI, NYAKURIS_LETTER, MEET_RAMUS, GATHER_THE_BONES, BRING_THE_BONES, RETURN_TO_SLA);
    }

    private void registerRamus(QuestRegistration quest) {
        quest.talk(RAMUS).atStep(MEET_RAMUS).run(this::hearOfTheMemorialService);
        quest.talk(RAMUS).atStep(GATHER_THE_BONES, BRING_THE_BONES).run(this::bringTheBones);
        quest.giveAgain(items, RAMUS, UNDEAD_LIST, GATHER_THE_BONES, BRING_THE_BONES);
        quest.giveAgain(items, RAMUS, RAMUSS_LETTER, RETURN_TO_SLA);
        gather(quest, BONE_FRAGMENT4, SILENT_HORROR);
        gather(quest, BONE_FRAGMENT5, SKELETON_LORD);
        gather(quest, BONE_FRAGMENT6, SKELETON_MARKSMAN);
        gather(quest, BONE_FRAGMENT7, MISERY_SKELETON);
        gather(quest, BONE_FRAGMENT8, SKELETON_ARCHER);
    }

    private void gather(QuestRegistration quest, int fragment, int skeleton) {
        quest.kill(skeleton)
                .atStep(GATHER_THE_BONES, BRING_THE_BONES)
                .byKiller()
                .run(kill -> takeAFragment(kill, fragment));
    }

    private void begin(QuestClick click) {
        final Player player = click.player();
        quests.playMilestone(player);
        items.give(player, BOOK_OF_REFORM, 1);
        if (SecondClassDiamonds.areDueTo(player)) {
            items.give(player, DIMENSIONAL_DIAMOND, 60);
            SecondClassDiamonds.given(player);
            click.open("30118-04b.htm");
        } else {
            click.open("30118-04.htm");
        }
    }

    private void strikeARevenant(Attack hit) {
        if ((hit.skill() != null) && quests.of(hit.player(), getClass()).isStarted()) {
            undead.of(hit.npc()).blessed = hit.skill().getId() == DISRUPT_UNDEAD;
        }
    }

    private void layToRest(QuestKill kill) {
        final Player player = kill.player();
        if (!undead.of(kill.npc()).blessed || items.has(player, HUGE_NAIL)) {
            return;
        }
        if (!items.take(player, RIPPED_DIARY, DIARIES)) {
            items.collect(player, kill.npc(), RIPPED_DIARY, 1, DIARIES);
            return;
        }

        final Npc aruraune = spawns.spawnNear(ARURAUNE, kill.npc().getLocation());
        calls.of(aruraune).set(aruraune, player);
        leaveAfter(STAY_OF_ARURAUNE, aruraune);
        if (kill.progress().isAtStep(LAY_THE_DEAD_TO_REST)) {
            kill.progress().advanceQuietlyTo(KILL_ARURAUNE);
        }
    }

    private void pullTheNail(QuestKill kill) {
        final Player player = kill.player();
        if (!calls.of(kill.npc()).isCalledBy(player) || items.has(player, HUGE_NAIL)) {
            return;
        }

        speech.say(kill.npc(), NpcStringId.THE_CONCEALED_TRUTH_WILL_ALWAYS_BE_REVEALED);
        items.give(player, HUGE_NAIL, 1);
        quests.playFound(player);
        kill.progress().advanceQuietlyTo(BRING_THE_NAIL);
    }

    private void bringTheNail(QuestClick click) {
        final Player player = click.player();
        if (!takeOneOfEach(player, BOOK_OF_REFORM, HUGE_NAIL)) {
            click.openNothingHere();
            return;
        }

        items.give(player, LETTER_OF_INTRODUCTION, 1);
        click.progress().advanceTo(MEET_SLA);
        click.open("30118-06.html");
    }

    private void promiseToHelpTheDisciples(QuestClick click) {
        if (!items.take(click.player(), LETTER_OF_INTRODUCTION, 1)) {
            click.openNothingHere();
            return;
        }

        items.give(click.player(), SLAS_LETTER, 1);
        click.progress().advanceTo(MEET_KATARI);
        click.open("30666-04.html");
    }

    private void meetKatari(QuestTalk talk) {
        if (!items.take(talk.player(), SLAS_LETTER, 1)) {
            talk.openNothingHere();
            return;
        }

        talk.progress().advanceTo(PROTECT_THE_PILGRIM);
        bringTheEnemy(RAID_OF_THE_INSPECTOR, talk.npc(), talk.player());
        talk.open("30668-01.html");
    }

    private void acceptTheMoney(QuestTalk talk) {
        final Player player = talk.player();
        if (!calls.of(talk.npc()).isCalledBy(player) || items.has(player, OL_MAHUM_MONEY)) {
            talk.openNothingHere();
            return;
        }

        items.give(player, OL_MAHUM_MONEY, 1);
        talk.open("30732-01.html");
    }

    /** The betrayer runs for his life: who has lost sight of him asks once more. */
    private void askForTheBetrayer(QuestTalk talk) {
        final Player player = talk.player();
        final List<Npc> sentOut = enemies.of(talk.npc()).thereFor(player);
        if (sentOut.stream().noneMatch(Npc::isDead)) {
            sentOut.forEach(spawns::despawn);
            sendOutTheBetrayer(talk.npc(), player);
        }
        talk.progress().advanceTo(KILL_THE_BETRAYER);
        talk.open("30668-02.html");
    }

    private void sendOutTheBetrayer(Npc katari, Player player) {
        final Npc betrayer = spawns.spawn(OL_MAHUM_BETRAYER, START_OF_THE_BETRAYER);
        enemies.of(katari).add(betrayer, player);
        calls.of(betrayer).set(betrayer, player);
        leaveAfter(STAY, betrayer);
        movements.run(betrayer);
        movements.moveTo(betrayer, MOVE_TO);
    }

    private void searchTheBetrayer(QuestKill kill) {
        final Player player = kill.player();
        if (!calls.of(kill.npc()).isCalledBy(player)) {
            return;
        }

        items.give(player, LETTER_OF_BETRAYER, 1);
        quests.playFound(player);
        kill.progress().advanceQuietlyTo(BRING_THE_LETTER);
    }

    private void bringTheLetter(QuestTalk talk) {
        if (!items.take(talk.player(), LETTER_OF_BETRAYER, 1)) {
            // Lost: only another betrayer has one.
            askForTheBetrayer(talk);
            return;
        }

        items.give(talk.player(), KATARIS_LETTER, 1);
        talk.progress().advanceTo(WARN_SLA);
        talk.open("30668-03.html");
    }

    private void warnOfTheBetrayers(QuestTalk talk) {
        final Player player = talk.player();
        final boolean wasPaid = items.take(player, OL_MAHUM_MONEY, 1);
        items.give(player, GREETINGS, 1);
        items.give(player, LETTER_GREETINGS1, 1);
        items.give(player, LETTER_GREETINGS2, 1);
        talk.progress().advanceTo(MEET_KAKAN);
        talk.open(wasPaid ? "30666-06.html" : "30666-06a.html");
    }

    private void bringTheEnemy(Raid raid, Npc disciple, Player player) {
        if (enemies.of(disciple).isAnyThereFor(player)) {
            return;
        }

        final Npc pilgrim = spawns.spawn(OL_MAHUM_PILGRIM, raid.placeOfThePilgrim());
        calls.of(pilgrim).set(pilgrim, player);
        leaveAfter(STAY, pilgrim);
        final Npc enemy = spawns.spawn(raid.enemy(), raid.placeOfTheEnemy());
        calls.of(enemy).set(enemy, player);
        enemies.of(disciple).add(enemy, player);
        leaveAfter(STAY, enemy);
        ai.attack(enemy, pilgrim, DETERMINED);
    }

    private void leaveAfter(Duration stay, Npc npc) {
        timers.with(npc).after(stay, () -> {
            // The kill is told a while after the death.
            if (!npc.isDead()) {
                spawns.despawn(npc);
            }
        });
    }

    private void defeat(QuestKill kill, int next) {
        if (calls.of(kill.npc()).isCalledBy(kill.player())) {
            kill.progress().advanceTo(next);
        }
    }

    private void strikeTheWerewolf(Attack hit) {
        final Npc werewolf = hit.npc();
        final boolean unnoticed =
                (hit.skill() != null) && SKILLS.contains(hit.skill().getId());
        if (!unnoticed
                && !werewolf.isDead()
                && quests.of(hit.player(), getClass()).isStarted()
                && isCalledByThePartyOf(hit.player(), werewolf)) {
            speech.say(werewolf, NpcStringId.COWARDLY_GUY);
            spawns.despawn(werewolf);
        }
    }

    private boolean isCalledByThePartyOf(Player player, Npc npc) {
        return parties.partyOf(player).stream().anyMatch(calls.of(npc)::isCalledBy);
    }

    private void takeTheLetterOfKakan(QuestTalk talk) {
        if (!items.take(talk.player(), GREETINGS, 1)) {
            talk.openNothingHere();
            return;
        }

        items.give(talk.player(), KAKANS_LETTER, 1);
        talk.progress().advanceTo(MEET_NYAKURI);
        talk.open("30669-04.html");
    }

    private void takeTheLetterOfNyakuri(QuestTalk talk) {
        if (!items.take(talk.player(), LETTER_GREETINGS1, 1)) {
            talk.openNothingHere();
            return;
        }

        items.give(talk.player(), NYAKURIS_LETTER, 1);
        talk.progress().advanceTo(MEET_RAMUS);
        talk.open("30670-04.html");
    }

    private void hearOfTheMemorialService(QuestTalk talk) {
        if (!items.take(talk.player(), LETTER_GREETINGS2, 1)) {
            talk.openNothingHere();
            return;
        }

        items.give(talk.player(), UNDEAD_LIST, 1);
        talk.progress().advanceTo(GATHER_THE_BONES);
        talk.open("30667-01.html");
    }

    private void takeAFragment(QuestKill kill, int fragment) {
        final Player player = kill.player();
        if (items.has(player, fragment)) {
            return;
        }

        items.give(player, fragment, 1);
        if (items.hasAll(player, BONE_FRAGMENTS)) {
            kill.progress().advanceTo(BRING_THE_BONES);
        } else {
            quests.playFound(player);
        }
    }

    private void bringTheBones(QuestTalk talk) {
        final Player player = talk.player();
        if (!takeOneOfEach(player, BONE_FRAGMENTS)) {
            talk.open("30667-02.html");
            return;
        }

        items.takeAll(player, UNDEAD_LIST);
        items.give(player, RAMUSS_LETTER, 1);
        talk.progress().advanceTo(RETURN_TO_SLA);
        talk.open("30667-03.html");
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.hasAll(player, KATARIS_LETTER, KAKANS_LETTER, NYAKURIS_LETTER, RAMUSS_LETTER)) {
            talk.openNothingHere();
            return;
        }

        items.rewardAdena(player, 226_528);
        items.give(player, MARK_OF_REFORMER, 1);
        quests.rewardExperience(player, 1_252_844, 85_972);
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("30666-07.html");
    }

    /** @return {@code false} when one is missing; nothing is taken then */
    private boolean takeOneOfEach(Player player, int... itemIds) {
        final List<ItemHolder> price =
                Arrays.stream(itemIds).mapToObj(itemId -> Items.item(itemId, 1)).toList();
        return items.take(player, price);
    }
}
