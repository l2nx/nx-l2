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
package app.l2nx.highfive.scripts.quests.Q00065_CertifiedSoulBreaker;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.data.enums.CategoryType;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Items;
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
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.quests.SecondClassDiamonds;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00065_CertifiedSoulBreaker implements Script {
    private static final int CAPTAIN_LUCAS = 30071;
    private static final int JACOB = 30073;
    private static final int GUARD_HARLAN = 30074;
    private static final int GUARD_XABER = 30075;
    private static final int GUARD_LIAM = 30076;
    private static final int GUARD_VESA = 30123;
    private static final int GUARD_ZEROME = 30124;
    private static final int WHARF_MANAGER_FELTON = 30879;
    private static final int KEKROPUS = 32138;
    private static final int VICE_HIERARCH_CASCA = 32139;
    private static final int GRAND_MASTER_HOLST = 32199;
    private static final int GRAND_MASTER_VITUS = 32213;
    private static final int GRAND_MASTER_MELDINA = 32214;
    private static final int KATENAR = 32242;
    private static final int CARGO_BOX = 32243;
    private static final int SUSPICIOUS_MAN = 32244;

    private static final int SEALED_DOCUMENT = 9803;
    private static final int WYRM_HEART = 9804;
    private static final int KEKROPUS_RECOMMENDATION = 9805;

    private static final int DIMENSIONAL_DIAMOND = 7562;
    private static final int SOUL_BREAKER_CERTIFICATE = 9806;

    private static final int WYRM = 20176;

    private static final int GUARDIAN_ANGEL = 27332;

    private static final int MIN_LEVEL = 39;
    private static final int HEARTS_NEEDED = 10;
    private static final double HEART_CHANCE = 0.2;
    private static final Duration STAY_OF_THE_ANGEL = Duration.ofSeconds(70);
    private static final Duration STAY_OF_KATENAR = Duration.ofSeconds(50);
    private static final Duration FLIGHT_OF_THE_SUSPICIOUS_MAN = Duration.ofSeconds(5);

    private static final Location SUSPICIOUS_SPAWN = new Location(16489, 146249, -3112);
    private static final Location MOVE_TO = new Location(16490, 145839, -3080);
    private static final Location BESIDE_THE_BOX = new Location(36110, 191921, -3712);

    private static final int VISIT_KEKROPUS = 1;
    private static final int VISIT_CASCA = 2;
    private static final int RETURN_TO_CASCA = 3;
    private static final int VISIT_HOLST = 4;
    private static final int WATCH_THE_SUSPICIOUS_MAN = 5;
    private static final int ASK_THE_GUARDS_OF_THE_WEST = 6;
    private static final int MEET_THE_CAPTAIN = 7;
    private static final int ASK_THE_GUARDS_OF_THE_NORTH = 8;
    private static final int ASK_THE_GUARDS_OF_GIRAN = 9;
    private static final int VISIT_MELDINA = 10;
    private static final int VISIT_FELTON = 11;
    private static final int SEARCH_FOR_THE_FREIGHT = 12;
    private static final int BRING_THE_DOCUMENT = 13;
    private static final int GO_TO_KEKROPUS = 14;
    private static final int HUNT_THE_WYRMS = 15;
    private static final int BRING_THE_HEARTS = 16;
    private static final int GO_TO_VITUS = 17;

    private static final QuestCounter GUARD_ASKED = QuestCounter.named("guardAsked");

    private static final QuestCounter ANGEL_DEFEATED = QuestCounter.named("angelDefeated");

    private static final ScriptState<CalledNpc> CALLS_OF_KATENAR = ScriptState.of(CalledNpc.class, CalledNpc::new);

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Timers timers;
    private final NpcAi ai;
    private final Movements movements;
    private final Speech speech;

    private final CalledNpc visitor = new CalledNpc();

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest =
                quests.define(on, 65).items(SEALED_DOCUMENT, WYRM_HEART, KEKROPUS_RECOMMENDATION);

        registerVitus(quest);
        registerTheMissionOfCasca(quest);
        registerTheChase(quest);
        registerTheBox(quest);
        on.npc(KATENAR).firstTalk(this::greet);
        quest.link(KATENAR, "GOOD_LUCK").atStep(BRING_THE_DOCUMENT).run(this::wishGoodLuck);
        registerTheTestOfKekropus(quest);
    }

    private void registerVitus(QuestRegistration quest) {
        quest.start(GRAND_MASTER_VITUS)
                .requires(player -> player.getRace() == Race.KAMAEL, "32213-02.html")
                .requires(
                        player -> (player.getLevel() >= MIN_LEVEL)
                                && player.isInCategory(CategoryType.KAMAEL_SECOND_CLASS_GROUP),
                        "32213-03.html")
                .offer("32213-01.htm")
                .pages("32213-04.htm")
                .accept("ACCEPT", this::begin);
        quest.talk(GRAND_MASTER_VITUS).atStep(VISIT_KEKROPUS).open("32213-07.html");
        quest.talk(GRAND_MASTER_VITUS)
                .atStep(
                        VISIT_CASCA,
                        RETURN_TO_CASCA,
                        VISIT_HOLST,
                        WATCH_THE_SUSPICIOUS_MAN,
                        ASK_THE_GUARDS_OF_THE_WEST,
                        MEET_THE_CAPTAIN,
                        ASK_THE_GUARDS_OF_THE_NORTH,
                        ASK_THE_GUARDS_OF_GIRAN,
                        VISIT_MELDINA,
                        VISIT_FELTON,
                        SEARCH_FOR_THE_FREIGHT,
                        BRING_THE_DOCUMENT,
                        GO_TO_KEKROPUS,
                        HUNT_THE_WYRMS,
                        BRING_THE_HEARTS)
                .open("32213-08.html");
        quest.talk(GRAND_MASTER_VITUS).atStep(GO_TO_VITUS).run(this::reward);
    }

    private void registerTheMissionOfCasca(QuestRegistration quest) {
        quest.talk(KEKROPUS)
                .atStep(VISIT_KEKROPUS)
                .run(talk ->
                        talk.open("32138-01.html", Map.of("name1", talk.player().getName())));
        quest.link(KEKROPUS, "32138-02.html", "32138-03.html")
                .atStep(VISIT_KEKROPUS)
                .open();
        quest.link(KEKROPUS, "32138-04.html")
                .atStep(VISIT_KEKROPUS)
                .run(click -> advanceAndOpen(click, VISIT_CASCA, "32138-04.html"));
        quest.talk(KEKROPUS).atStep(VISIT_CASCA).open("32138-05.html");

        quest.talk(VICE_HIERARCH_CASCA).atStep(VISIT_CASCA).open("32139-01.html");
        quest.link(VICE_HIERARCH_CASCA, "32139-02.html")
                .atStep(VISIT_CASCA)
                .run(click -> advanceAndOpen(click, RETURN_TO_CASCA, "32139-02.html"));
        quest.talk(VICE_HIERARCH_CASCA).atStep(RETURN_TO_CASCA).open("32139-03.html");
        quest.link(VICE_HIERARCH_CASCA, "32139-04.html")
                .atStep(RETURN_TO_CASCA)
                .run(click -> advanceAndOpen(click, VISIT_HOLST, "32139-04.html"));
        quest.talk(VICE_HIERARCH_CASCA).atStep(VISIT_HOLST).open("32139-05.html");

        quest.talk(VICE_HIERARCH_CASCA).atStep(BRING_THE_DOCUMENT).open("32139-06.html");
        quest.link(VICE_HIERARCH_CASCA, "32139-07.html")
                .atStep(BRING_THE_DOCUMENT)
                .open();
        quest.link(VICE_HIERARCH_CASCA, "32139-08.html")
                .atStep(BRING_THE_DOCUMENT)
                .run(click -> {
                    items.takeAll(click.player(), SEALED_DOCUMENT);
                    advanceAndOpen(click, GO_TO_KEKROPUS, "32139-08.html");
                });
        quest.talk(VICE_HIERARCH_CASCA).atStep(GO_TO_KEKROPUS).open("32139-09.html");
    }

    private void registerTheChase(QuestRegistration quest) {
        quest.talk(GRAND_MASTER_HOLST).atStep(VISIT_HOLST).open("32199-01.html");
        quest.link(GRAND_MASTER_HOLST, "32199-02.html").atStep(VISIT_HOLST).run(click -> {
            letTheSuspiciousManFlee();
            advanceAndOpen(click, WATCH_THE_SUSPICIOUS_MAN, "32199-02.html");
        });
        quest.talk(GRAND_MASTER_HOLST).atStep(WATCH_THE_SUSPICIOUS_MAN).run(talk -> {
            talk.progress().advanceTo(ASK_THE_GUARDS_OF_THE_WEST);
            talk.open("32199-03.html");
        });
        quest.talk(GRAND_MASTER_HOLST).atStep(ASK_THE_GUARDS_OF_THE_WEST).open("32199-04.html");

        registerAGuard(quest, JACOB, ASK_THE_GUARDS_OF_THE_WEST, "30073-01a.html");
        registerAGuard(quest, GUARD_HARLAN, ASK_THE_GUARDS_OF_THE_WEST, "30074-01a.html");
        quest.talk(CAPTAIN_LUCAS).atStep(MEET_THE_CAPTAIN).open("30071-01.html");
        quest.link(CAPTAIN_LUCAS, "30071-02.html")
                .atStep(MEET_THE_CAPTAIN)
                .run(click -> advanceAndOpen(click, ASK_THE_GUARDS_OF_THE_NORTH, "30071-02.html"));
        quest.talk(CAPTAIN_LUCAS).atStep(ASK_THE_GUARDS_OF_THE_NORTH).open("30071-03.html");
        registerAGuard(quest, GUARD_XABER, ASK_THE_GUARDS_OF_THE_NORTH, "30075-01a.html");
        registerAGuard(quest, GUARD_LIAM, ASK_THE_GUARDS_OF_THE_NORTH, "30076-01a.html");
        registerAGuard(quest, GUARD_VESA, ASK_THE_GUARDS_OF_GIRAN, "30123-01.html");
        registerAGuard(quest, GUARD_ZEROME, ASK_THE_GUARDS_OF_GIRAN, "30124-01.html");

        quest.talk(GRAND_MASTER_MELDINA).atStep(VISIT_MELDINA).open("32214-01.html");
        quest.link(GRAND_MASTER_MELDINA, "32214-02.html")
                .atStep(VISIT_MELDINA)
                .run(click -> advanceAndOpen(click, VISIT_FELTON, "32214-02.html"));
        quest.talk(GRAND_MASTER_MELDINA).atStep(VISIT_FELTON).open("32214-03.html");
        quest.talk(WHARF_MANAGER_FELTON).atStep(VISIT_FELTON).open("30879-01.html");
        quest.link(WHARF_MANAGER_FELTON, "30879-02.html").atStep(VISIT_FELTON).open();
        quest.link(WHARF_MANAGER_FELTON, "30879-03.html")
                .atStep(VISIT_FELTON)
                .run(click -> advanceAndOpen(click, SEARCH_FOR_THE_FREIGHT, "30879-03.html"));
        quest.talk(WHARF_MANAGER_FELTON).atStep(SEARCH_FOR_THE_FREIGHT).open("30879-04.html");
    }

    private void registerAGuard(QuestRegistration quest, int guard, int step, String again) {
        final int next = step + 1;
        quest.talk(guard).atStep(step).run(talk -> {
            final QuestProgress progress = talk.progress();
            final int asked = progress.get(GUARD_ASKED);
            if (asked == 0) {
                progress.set(GUARD_ASKED, guard);
                talk.open(guard + "-01.html");
            } else if (asked == guard) {
                talk.open(again);
            } else {
                progress.set(GUARD_ASKED, 0);
                progress.advanceTo(next);
                talk.open(guard + "-02.html");
            }
        });
        quest.talk(guard).atStep(next).open(guard + "-03.html");
    }

    private void registerTheBox(QuestRegistration quest) {
        quest.talk(CARGO_BOX).atStep(SEARCH_FOR_THE_FREIGHT).run(this::searchTheBox);
        quest.talk(CARGO_BOX).atStep(BRING_THE_DOCUMENT).open("32243-07.html");
        quest.kill(GUARDIAN_ANGEL).atAnyStep().byEveryMember().runTogether(this::endTheFight);
    }

    private void registerTheTestOfKekropus(QuestRegistration quest) {
        quest.talk(KEKROPUS).atStep(GO_TO_KEKROPUS).open("32138-06.html");
        quest.link(KEKROPUS, "32138-07.html")
                .atStep(GO_TO_KEKROPUS)
                .run(click -> advanceAndOpen(click, HUNT_THE_WYRMS, "32138-07.html"));
        quest.kill(WYRM).atStep(HUNT_THE_WYRMS).byKiller().run(kill -> {
            if (items.collect(kill.player(), kill.npc(), WYRM_HEART, 1, HEARTS_NEEDED, HEART_CHANCE)) {
                kill.progress().advanceQuietlyTo(BRING_THE_HEARTS);
            }
        });
        quest.talk(KEKROPUS).atStep(HUNT_THE_WYRMS).open("32138-08.html");
        quest.talk(KEKROPUS).atStep(BRING_THE_HEARTS).open("32138-09.html");
        quest.link(KEKROPUS, "32138-10.html", "32138-11.html")
                .atStep(BRING_THE_HEARTS)
                .open();
        quest.link(KEKROPUS, "32138-12.html").atStep(BRING_THE_HEARTS).run(click -> {
            items.takeAll(click.player(), WYRM_HEART);
            items.give(click.player(), KEKROPUS_RECOMMENDATION, 1);
            advanceAndOpen(click, GO_TO_VITUS, "32138-12.html");
        });
        quest.talk(KEKROPUS).atStep(GO_TO_VITUS).open("32138-13.html");
        quest.giveAgain(items, KEKROPUS, KEKROPUS_RECOMMENDATION, GO_TO_VITUS);
    }

    private static void advanceAndOpen(QuestClick click, int step, String page) {
        click.progress().advanceTo(step);
        click.open(page);
    }

    private void begin(QuestClick click) {
        final Player player = click.player();
        if (SecondClassDiamonds.areDueTo(player)) {
            items.give(player, DIMENSIONAL_DIAMOND, 47);
            SecondClassDiamonds.given(player);
            click.open("32213-05.htm");
        } else {
            click.open("32213-06.htm");
        }
    }

    private void letTheSuspiciousManFlee() {
        final Npc man = spawns.spawn(SUSPICIOUS_MAN, SUSPICIOUS_SPAWN);
        speech.say(man, NpcStringId.DRATS_HOW_COULD_I_BE_SO_WRONG);
        movements.runTo(man, MOVE_TO);
        timers.with(man).after(FLIGHT_OF_THE_SUSPICIOUS_MAN, () -> spawns.despawn(man));
    }

    private void searchTheBox(QuestTalk talk) {
        final Player player = talk.player();
        final boolean defeated = talk.progress().get(ANGEL_DEFEATED) != 0;
        if (visitor.isThere()) {
            if (visitor.isCalledBy(player)) {
                talk.open(defeated ? "32243-04.html" : "32243-03.html");
            } else {
                talk.open(defeated ? "32243-05.html" : "32243-02.html");
            }
        } else if (defeated) {
            callKatenar(player, BESIDE_THE_BOX);
            talk.open("32243-06.html");
        } else {
            callTheAngel(player);
            talk.open("32243-01.html");
        }
    }

    private void callTheAngel(Player player) {
        final String name = player.getAppearance().getVisibleName();
        final Npc angel = spawns.spawnNear(GUARDIAN_ANGEL, BESIDE_THE_BOX);
        visitor.set(angel, player);
        speech.say(angel, NpcStringId.S1_STEP_BACK_FROM_THE_CONFOUNDED_BOX_I_WILL_TAKE_IT_MYSELF, name);
        ai.attack(angel, player);
        // It goes whether or not the player who called it is still in the world.
        timers.with(angel).after(STAY_OF_THE_ANGEL, () -> withdraw(angel, name));
    }

    private void withdraw(Npc angel, String name) {
        // The kill is told a while after the death.
        if (!angel.isDead()) {
            speech.say(angel, NpcStringId.S1_I_WILL_BE_BACK_SOON_STAY_THERE_AND_DON_T_YOU_DARE_WANDER_OFF, name);
            spawns.despawn(angel);
        }
    }

    /** Only who has called the angel can win, whoever of the party kills it. */
    private void endTheFight(List<QuestKill> kills) {
        kills.stream()
                .filter(kill -> kill.progress().isAtStep(SEARCH_FOR_THE_FREIGHT) && visitor.isCalledBy(kill.player()))
                .findFirst()
                .ifPresentOrElse(
                        this::winTheFight,
                        () -> speech.say(
                                kills.getFirst().npc(), NpcStringId.GRR_WHO_ARE_YOU_AND_WHY_HAVE_YOU_STOPPED_ME));
    }

    private void winTheFight(QuestKill kill) {
        final Player player = kill.player();
        speech.say(kill.npc(), NpcStringId.GRR_I_VE_BEEN_HIT);
        kill.progress().set(ANGEL_DEFEATED, 1);
        callKatenar(player, new Location(player.getX() + 20, player.getY() + 20, player.getZ()));
    }

    private void callKatenar(Player player, Location place) {
        final Npc katenar = spawns.spawn(KATENAR, place);
        visitor.set(katenar, player);
        CALLS_OF_KATENAR.of(katenar).set(katenar, player);
        speech.say(katenar, NpcStringId.I_AM_LATE);
        timers.with(katenar).after(STAY_OF_KATENAR, () -> spawns.despawn(katenar));
    }

    private void greet(Talk talk) {
        final Player player = talk.player();
        final QuestProgress progress = quests.of(player, getClass());
        if (progress.isAtStep(BRING_THE_DOCUMENT)) {
            talk.open("32242-04.html");
        } else if (!progress.isAtStep(SEARCH_FOR_THE_FREIGHT)) {
            talk.openNothingHere();
        } else if (progress.get(ANGEL_DEFEATED) == 0) {
            talk.open("32242-01.html");
        } else {
            items.give(player, SEALED_DOCUMENT, 1);
            progress.advanceTo(BRING_THE_DOCUMENT);
            talk.open(CALLS_OF_KATENAR.of(talk.npc()).isCalledBy(player) ? "32242-02.html" : "32242-03.html");
        }
    }

    private void wishGoodLuck(QuestClick click) {
        speech.say(click.npc(), NpcStringId.GOOD_LUCK);
        spawns.despawn(click.npc());
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        items.rewardAdena(player, 71_194);
        items.give(player, SOUL_BREAKER_CERTIFICATE, 1);
        quests.rewardExperience(player, 393_750, 27_020);
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("32213-10.html");
    }
}
