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
package app.l2nx.highfive.scripts.quests.Q00337_AudienceWithTheLandDragon;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.Arrays;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;

/**
 * Audience With The Land Dragon (337)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00337_AudienceWithTheLandDragon implements Script {
    // NPCs
    private static final int WAREHOUSE_CHIEF_MOKE = 30498;
    private static final int BLACKSMITH_HELTON = 30678;
    private static final int PREFECT_CHAKIRIS = 30705;
    private static final int MAGISTER_KAIENA = 30720;
    private static final int GABRIELLE = 30753;
    private static final int ANTHARAS_WATCHMAN_GILMORE = 30754;
    private static final int ANTHARAS_WATCHMAN_THEODRIC = 30755;
    private static final int MASTER_KENDRA = 30851;
    private static final int HIGH_PRIEST_ORVEN = 30857;

    // Items
    private static final int FEATHER_OF_GABRIELLE = 3852;
    private static final int MARSH_STALKER_HORN = 3853;
    private static final int MARSH_DRAKE_TALONS = 3854;
    private static final int KRANROT_SKIN = 3855;
    private static final int HAMRUT_LEG = 3856;
    private static final int REMAINS_OF_SACRIFICE = 3857;
    private static final int TOTEM_OF_LAND_DRAGON = 3858;
    private static final int FRAGMENT_OF_ABYSS_JEWEL_1ST = 3859;
    private static final int FRAGMENT_OF_ABYSS_JEWEL_2ND = 3860;
    private static final int FRAGMENT_OF_ABYSS_JEWEL_3RD = 3861;
    private static final int MARA_FANG = 3862;
    private static final int MUSFEL_FANG = 3863;
    private static final int MARK_OF_WATCHMAN = 3864;
    private static final int HERALD_OF_SLAYER = 3890;

    // Reward
    private static final int PORTAL_STONE = 3865;

    // Monsters
    private static final int BLOOD_QUEEN = 18001;
    private static final int CAVE_MAIDEN = 20134;
    private static final int CAVE_KEEPER = 20246;
    private static final int CAVE_KEEPER_HOLD = 20277;
    private static final int CAVE_MAIDEN_HOLD = 20287;
    private static final int HARIT_LIZARDMAN_SHAMAN = 20644;
    private static final int HARIT_LIZARDMAN_MATRIARCH = 20645;
    private static final int HAMRUT = 20649;
    private static final int KRANROT = 20650;
    private static final int MARSH_STALKER = 20679;
    private static final int MARSH_DRAKE = 20680;

    // Quest Monsters
    private static final int ABYSSAL_JEWEL_1 = 27165;
    private static final int ABYSSAL_JEWEL_2 = 27166;
    private static final int ABYSSAL_JEWEL_3 = 27167;
    private static final int JEWEL_GUARDIAN_MARA = 27168;
    private static final int JEWEL_GUARDIAN_MUSFEL = 27169;
    private static final int JEWEL_GUARDIAN_PYTON = 27170;
    private static final int GHOST_OF_OFFERING = 27171;
    private static final int HARIT_LIZARDMAN_ZEALOT = 27172;

    private static final int GHOSTS_OF_A_QUEEN = 8;
    private static final int ZEALOTS_AT_ONCE = 3;
    private static final int PERCENT_OF_MATRIARCHS_WITH_ZEALOTS = 20;
    private static final int PERCENT_OF_CAVE_MONSTERS_WITH_THE_JEWEL = 20;
    private static final Duration CALLED_ONE_STAYS = Duration.ofMinutes(3);

    // Abyssal Jewels, by the part of the health that is left
    private static final double CALLS_ITS_GUARDIANS = 0.8;
    private static final double LOSES_A_FRAGMENT = 0.4;
    private static final double FALLS_TO_PIECES = 0.1;
    private static final Duration JEWEL_STAYS_WITH_ITS_GUARDIANS = Duration.ofMinutes(15);
    private static final Duration JEWEL_STAYS_WITHOUT_A_FRAGMENT = Duration.ofMinutes(4);

    // Misc
    private static final int MIN_LEVEL = 50;

    private static final int GUARDIANS_OF_THE_SEAL = 1;
    private static final int ABYSS_JEWEL = 2;
    private static final int WATCHMAN_OF_THE_LAND_DRAGON = 3;
    private static final int EARN_THE_PORTAL_STONE = 4;

    /** Who gives a Mark of Watchman for trophies: four at the first step, two at the second, each time in any order. */
    private enum Guardian {
        KENDRA(
                MASTER_KENDRA,
                GUARDIANS_OF_THE_SEAL,
                "hasMarkOfKendra",
                "30851-01.html",
                "30851-02.html",
                "30851-03.html",
                "30851-04.html",
                TOTEM_OF_LAND_DRAGON),
        CHAKIRIS(
                PREFECT_CHAKIRIS,
                GUARDIANS_OF_THE_SEAL,
                "hasMarkOfChakiris",
                "30705-01.html",
                "30705-02.html",
                "30705-03.html",
                "30705-04.html",
                KRANROT_SKIN,
                HAMRUT_LEG),
        ORVEN(
                HIGH_PRIEST_ORVEN,
                GUARDIANS_OF_THE_SEAL,
                "hasMarkOfOrven",
                "30857-01.html",
                "30857-02.html",
                "30857-03.html",
                "30857-04.html",
                REMAINS_OF_SACRIFICE),
        KAIENA(
                MAGISTER_KAIENA,
                GUARDIANS_OF_THE_SEAL,
                "hasMarkOfKaiena",
                "30720-01.html",
                "30720-02.html",
                "30720-03.html",
                "30720-04.html",
                MARSH_STALKER_HORN,
                MARSH_DRAKE_TALONS),
        MOKE(
                WAREHOUSE_CHIEF_MOKE,
                ABYSS_JEWEL,
                "hasMarkOfMoke",
                "30498-01.html",
                "30498-03.html",
                "30498-04.html",
                "30498-05.html",
                FRAGMENT_OF_ABYSS_JEWEL_1ST,
                MARA_FANG),
        HELTON(
                BLACKSMITH_HELTON,
                ABYSS_JEWEL,
                "hasMarkOfHelton",
                "30678-01.html",
                "30678-02.html",
                "30678-03.html",
                "30678-04.html",
                FRAGMENT_OF_ABYSS_JEWEL_2ND,
                MUSFEL_FANG);

        private final int npcId;
        private final int step;
        private final QuestCounter hasGivenMark;
        private final String task;
        private final String thanks;
        /** While another guardian of the step has not given a mark. */
        private final String othersWait;
        /** When all have. */
        private final String afterwards;

        private final int[] trophies;

        Guardian(
                int npcId,
                int step,
                String counter,
                String task,
                String thanks,
                String othersWait,
                String afterwards,
                int... trophies) {
            this.npcId = npcId;
            this.step = step;
            hasGivenMark = QuestCounter.named(counter);
            this.task = task;
            this.thanks = thanks;
            this.othersWait = othersWait;
            this.afterwards = afterwards;
            this.trophies = trophies;
        }

        private boolean isWaiting(QuestProgress progress) {
            return progress.isAtStep(step) && (progress.get(hasGivenMark) == 0);
        }

        private static boolean haveAllGivenMarks(QuestProgress progress, int step) {
            return Arrays.stream(values())
                    .filter(guardian -> guardian.step == step)
                    .allMatch(guardian -> progress.get(guardian.hasGivenMark) == 1);
        }
    }

    @RequiredArgsConstructor
    private enum Jewel {
        FIRST(ABYSSAL_JEWEL_1, FRAGMENT_OF_ABYSS_JEWEL_1ST, JEWEL_GUARDIAN_MARA, 20, Guardian.MOKE::isWaiting),
        SECOND(ABYSSAL_JEWEL_2, FRAGMENT_OF_ABYSS_JEWEL_2ND, JEWEL_GUARDIAN_MUSFEL, 20, Guardian.HELTON::isWaiting),
        THIRD(
                ABYSSAL_JEWEL_3,
                FRAGMENT_OF_ABYSS_JEWEL_3RD,
                JEWEL_GUARDIAN_PYTON,
                4,
                progress -> progress.isAtStep(EARN_THE_PORTAL_STONE));

        private final int npcId;
        private final int fragment;
        private final int guardian;
        private final int guardians;
        private final Predicate<QuestProgress> isSought;
    }

    /** Of one life of a jewel. */
    private static final class Alarm {
        private boolean isRaised;
    }

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Timers timers;
    private final NpcAi ai;
    private final ScriptState<Alarm> alarms = ScriptState.of(Alarm.class, Alarm::new);

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 337)
                .items(
                        FEATHER_OF_GABRIELLE,
                        MARSH_STALKER_HORN,
                        MARSH_DRAKE_TALONS,
                        KRANROT_SKIN,
                        HAMRUT_LEG,
                        REMAINS_OF_SACRIFICE,
                        TOTEM_OF_LAND_DRAGON,
                        FRAGMENT_OF_ABYSS_JEWEL_1ST,
                        FRAGMENT_OF_ABYSS_JEWEL_2ND,
                        FRAGMENT_OF_ABYSS_JEWEL_3RD,
                        MARA_FANG,
                        MUSFEL_FANG,
                        MARK_OF_WATCHMAN,
                        HERALD_OF_SLAYER);

        registerGabrielle(on, quest);
        registerTheGuardians(quest);
        registerTheWatchmen(quest);
        registerTheHunts(quest);
        for (Jewel jewel : Jewel.values()) {
            on.npc(jewel.npcId).attack(attack -> strike(attack, jewel));
        }
    }

    private void registerGabrielle(ScriptRegistration on, QuestRegistration quest) {
        quest.start(GABRIELLE)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30753-01.htm")
                .offer("30753-02.htm")
                .pages("30753-03.htm", "30753-04.htm")
                .accept("30753-05.htm", click -> {
                    items.give(click.player(), FEATHER_OF_GABRIELLE, 1);
                    click.open("30753-05.htm");
                });
        // The refusal leads to it.
        on.npc(GABRIELLE).pages("30753-01a.html");

        quest.giveAgain(
                items,
                GABRIELLE,
                FEATHER_OF_GABRIELLE,
                progress -> !Guardian.haveAllGivenMarks(progress, ABYSS_JEWEL),
                GUARDIANS_OF_THE_SEAL,
                ABYSS_JEWEL);
        quest.talk(GABRIELLE)
                .atStep(GUARDIANS_OF_THE_SEAL)
                .run(talk -> talk.open(
                        Guardian.haveAllGivenMarks(talk.progress(), GUARDIANS_OF_THE_SEAL)
                                ? "30753-08.html"
                                : "30753-06.html"));
        quest.link(GABRIELLE, "30753-06a.html").atStep(GUARDIANS_OF_THE_SEAL).open();
        quest.link(GABRIELLE, "30753-09.html").atStep(GUARDIANS_OF_THE_SEAL).run(this::showTheFourMarks);
        quest.talk(GABRIELLE).atStep(ABYSS_JEWEL).run(this::reportTheJewels);
        quest.giveAgain(items, GABRIELLE, HERALD_OF_SLAYER, WATCHMAN_OF_THE_LAND_DRAGON);
        quest.talk(GABRIELLE).atStep(WATCHMAN_OF_THE_LAND_DRAGON).open("30753-12.html");
        quest.talk(GABRIELLE).atStep(EARN_THE_PORTAL_STONE).open("30753-13.html");
    }

    private void registerTheGuardians(QuestRegistration quest) {
        for (Guardian guardian : Guardian.values()) {
            quest.talk(guardian.npcId).atStep(guardian.step).run(talk -> visit(talk, guardian));
            quest.talk(guardian.npcId)
                    .atStep(
                            guardian.step + 1,
                            IntStream.rangeClosed(guardian.step + 2, EARN_THE_PORTAL_STONE)
                                    .toArray())
                    .open(guardian.afterwards);
        }
        quest.link(WAREHOUSE_CHIEF_MOKE, "30498-02.html").atStep(ABYSS_JEWEL).open();
        quest.link(BLACKSMITH_HELTON, "30678-01a.html").atStep(ABYSS_JEWEL).open();
    }

    private void registerTheWatchmen(QuestRegistration quest) {
        quest.talk(ANTHARAS_WATCHMAN_GILMORE)
                .atStep(GUARDIANS_OF_THE_SEAL, ABYSS_JEWEL)
                .open("30754-01.html");
        quest.talk(ANTHARAS_WATCHMAN_GILMORE)
                .atStep(WATCHMAN_OF_THE_LAND_DRAGON)
                .open("30754-02.html");
        quest.link(ANTHARAS_WATCHMAN_GILMORE, "30754-03.html")
                .atStep(WATCHMAN_OF_THE_LAND_DRAGON)
                .run(click -> {
                    click.progress().advanceTo(EARN_THE_PORTAL_STONE);
                    click.open("30754-03.html");
                });
        quest.talk(ANTHARAS_WATCHMAN_GILMORE)
                .atStep(EARN_THE_PORTAL_STONE)
                .run(talk -> talk.open(
                        items.has(talk.player(), FRAGMENT_OF_ABYSS_JEWEL_3RD) ? "30754-05.html" : "30754-04.html"));

        quest.talk(ANTHARAS_WATCHMAN_THEODRIC)
                .atStep(GUARDIANS_OF_THE_SEAL, ABYSS_JEWEL)
                .open("30755-01.html");
        quest.talk(ANTHARAS_WATCHMAN_THEODRIC)
                .atStep(WATCHMAN_OF_THE_LAND_DRAGON)
                .open("30755-02.html");
        quest.talk(ANTHARAS_WATCHMAN_THEODRIC)
                .atStep(EARN_THE_PORTAL_STONE)
                .run(talk -> talk.open(
                        items.has(talk.player(), FRAGMENT_OF_ABYSS_JEWEL_3RD) ? "30755-04.html" : "30755-03.html"));
        quest.link(ANTHARAS_WATCHMAN_THEODRIC, "30755-05.html")
                .atStep(EARN_THE_PORTAL_STONE)
                .run(this::takeThePortalStone);
    }

    private void registerTheHunts(QuestRegistration quest) {
        registerATrophy(quest, HARIT_LIZARDMAN_ZEALOT, Guardian.KENDRA, TOTEM_OF_LAND_DRAGON);
        registerATrophy(quest, KRANROT, Guardian.CHAKIRIS, KRANROT_SKIN);
        registerATrophy(quest, HAMRUT, Guardian.CHAKIRIS, HAMRUT_LEG);
        registerATrophy(quest, GHOST_OF_OFFERING, Guardian.ORVEN, REMAINS_OF_SACRIFICE);
        registerATrophy(quest, MARSH_STALKER, Guardian.KAIENA, MARSH_STALKER_HORN);
        registerATrophy(quest, MARSH_DRAKE, Guardian.KAIENA, MARSH_DRAKE_TALONS);
        registerATrophy(quest, JEWEL_GUARDIAN_MARA, Guardian.MOKE, MARA_FANG);
        registerATrophy(quest, JEWEL_GUARDIAN_MUSFEL, Guardian.HELTON, MUSFEL_FANG);

        quest.kill(BLOOD_QUEEN).atStep(GUARDIANS_OF_THE_SEAL).byKiller().run(this::callTheGhosts);
        quest.kill(HARIT_LIZARDMAN_SHAMAN)
                .atStep(GUARDIANS_OF_THE_SEAL)
                .byKiller()
                .run(this::callTheZealots);
        quest.kill(HARIT_LIZARDMAN_MATRIARCH)
                .atStep(GUARDIANS_OF_THE_SEAL)
                .byKiller()
                .run(kill -> {
                    if (ClockBridge.random().nextInt(100) < PERCENT_OF_MATRIARCHS_WITH_ZEALOTS) {
                        callTheZealots(kill);
                    }
                });
        quest.kill(CAVE_MAIDEN, CAVE_KEEPER, CAVE_KEEPER_HOLD, CAVE_MAIDEN_HOLD)
                .atStep(EARN_THE_PORTAL_STONE)
                .byKiller()
                .run(this::uncoverTheJewel);
    }

    private void registerATrophy(QuestRegistration quest, int monster, Guardian guardian, int trophy) {
        quest.kill(monster).atStep(guardian.step).byKiller().run(kill -> {
            if (isStillNeeded(trophy, guardian, kill)) {
                items.giveQuestItem(kill.player(), trophy, 1);
            }
        });
    }

    private boolean isStillNeeded(int trophy, Guardian guardian, QuestKill kill) {
        return guardian.isWaiting(kill.progress()) && !items.has(kill.player(), trophy);
    }

    private void visit(QuestTalk talk, Guardian guardian) {
        final Player player = talk.player();
        if (!guardian.isWaiting(talk.progress())) {
            talk.open(
                    Guardian.haveAllGivenMarks(talk.progress(), guardian.step)
                            ? guardian.afterwards
                            : guardian.othersWait);
        } else if (!items.hasAll(player, guardian.trophies)) {
            talk.open(guardian.task);
        } else {
            items.takeAll(player, guardian.trophies);
            items.give(player, MARK_OF_WATCHMAN, 1);
            talk.progress().set(guardian.hasGivenMark, 1);
            talk.open(guardian.thanks);
        }
    }

    private void showTheFourMarks(QuestClick click) {
        if (!Guardian.haveAllGivenMarks(click.progress(), GUARDIANS_OF_THE_SEAL)) {
            click.openNothingHere();
            return;
        }

        items.takeAll(click.player(), MARK_OF_WATCHMAN);
        click.progress().advanceTo(ABYSS_JEWEL);
        click.open("30753-09.html");
    }

    private void reportTheJewels(QuestTalk talk) {
        final Player player = talk.player();
        if (!Guardian.haveAllGivenMarks(talk.progress(), ABYSS_JEWEL)) {
            talk.open("30753-10.html");
            return;
        }

        items.takeAll(player, FEATHER_OF_GABRIELLE, MARK_OF_WATCHMAN);
        items.give(player, HERALD_OF_SLAYER, 1);
        talk.progress().advanceTo(WATCHMAN_OF_THE_LAND_DRAGON);
        talk.open("30753-11.html");
    }

    private void takeThePortalStone(QuestClick click) {
        if (!items.has(click.player(), FRAGMENT_OF_ABYSS_JEWEL_3RD)) {
            click.openNothingHere();
            return;
        }

        items.give(click.player(), PORTAL_STONE, 1);
        click.progress().finishRepeatable();
        click.open("30755-05.html");
    }

    /** They belong to nobody: each of a party may lay one of them to rest. */
    private void callTheGhosts(QuestKill kill) {
        if (isStillNeeded(REMAINS_OF_SACRIFICE, Guardian.ORVEN, kill)) {
            for (int i = 0; i < GHOSTS_OF_A_QUEEN; i++) {
                bring(GHOST_OF_OFFERING, kill.npc());
            }
        }
    }

    private void callTheZealots(QuestKill kill) {
        if (isStillNeeded(TOTEM_OF_LAND_DRAGON, Guardian.KENDRA, kill)) {
            for (int i = 0; i < ZEALOTS_AT_ONCE; i++) {
                ai.attack(bring(HARIT_LIZARDMAN_ZEALOT, kill.npc()), kill.player());
            }
        }
    }

    private void uncoverTheJewel(QuestKill kill) {
        if (!items.has(kill.player(), FRAGMENT_OF_ABYSS_JEWEL_3RD)
                && (ClockBridge.random().nextInt(100) < PERCENT_OF_CAVE_MONSTERS_WITH_THE_JEWEL)) {
            bring(ABYSSAL_JEWEL_3, kill.npc());
        }
    }

    private Npc bring(int npcId, Npc beside) {
        final Npc npc = spawns.spawnNear(npcId, beside.getLocation());
        letLeaveAfter(CALLED_ONE_STAYS, npc);
        return npc;
    }

    private void letLeaveAfter(Duration stay, Npc npc) {
        timers.with(npc).after(stay, () -> leave(npc));
    }

    /** The kill of a dead one is told a while after the death. */
    private void leave(Npc npc) {
        if (!npc.isDead()) {
            spawns.despawn(npc);
        }
    }

    /** Everybody who strikes a jewel at that time gets a fragment of it; its guardians come once. */
    private void strike(Attack attack, Jewel jewel) {
        final Player player = attack.player();
        final Npc npc = attack.npc();
        final QuestProgress progress = quests.of(player, getClass());
        if (!progress.isStarted()) {
            return;
        }

        if (jewel.isSought.test(progress)) {
            if (hasLessThan(CALLS_ITS_GUARDIANS, npc) && !alarms.of(npc).isRaised) {
                alarms.of(npc).isRaised = true;
                for (int i = 0; i < jewel.guardians; i++) {
                    ai.attack(bring(jewel.guardian, npc), player);
                }
                letLeaveAfter(JEWEL_STAYS_WITH_ITS_GUARDIANS, npc);
            }
            if (hasLessThan(LOSES_A_FRAGMENT, npc) && !items.has(player, jewel.fragment)) {
                items.giveQuestItem(player, jewel.fragment, 1);
                letLeaveAfter(JEWEL_STAYS_WITHOUT_A_FRAGMENT, npc);
            }
        }
        if (hasLessThan(FALLS_TO_PIECES, npc)) {
            leave(npc);
        }
    }

    private static boolean hasLessThan(double partOfItsHealth, Npc npc) {
        return npc.getCurrentHp() < (npc.getMaxHp() * partOfItsHealth);
    }
}
