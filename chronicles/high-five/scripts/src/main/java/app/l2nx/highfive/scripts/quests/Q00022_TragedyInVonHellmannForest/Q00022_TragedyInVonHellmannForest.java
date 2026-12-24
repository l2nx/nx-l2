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
package app.l2nx.highfive.scripts.quests.Q00022_TragedyInVonHellmannForest;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.script.QuestSound;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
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
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.quests.Q00021_HiddenTruth.Q00021_HiddenTruth;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * Tragedy in Von Hellmann Forest (22)
 * @author Joxit
 */
@RequiredArgsConstructor
public final class Q00022_TragedyInVonHellmannForest implements Script {
    // NPCs
    private static final int INNOCENTIN = 31328;
    private static final int TIFAREN = 31334;
    private static final int WELL = 31527;
    private static final int GHOST_OF_PRIEST = 31528;
    private static final int GHOST_OF_ADVENTURER = 31529;

    // Mobs
    private static final int[] MOBS = {
        21553, // Trampled Man
        21554, // Trampled Man
        21555, // Slaughter Executioner
        21556, // Slaughter Executioner
        21561, // Sacrificed Man
    };
    private static final int SOUL_OF_WELL = 27217;

    // Items
    private static final int CROSS_OF_EINHASAD = 7141;
    private static final int LOST_SKULL_OF_ELF = 7142;
    private static final int LETTER_OF_INNOCENTIN = 7143;
    private static final int JEWEL_OF_ADVENTURER_1 = 7144;
    private static final int JEWEL_OF_ADVENTURER_2 = 7145;
    private static final int SEALED_REPORT_BOX = 7146;
    private static final int REPORT_BOX = 7147;

    // Misc
    private static final int MIN_LEVEL = 63;
    private static final int MIN_LEVEL_OF_THE_NEXT_QUEST = 64;
    private static final double SKULL_CHANCE = 0.1;
    private static final Location PRIEST_LOC = new Location(38354, -49777, -1128);
    private static final Location SOUL_WELL_LOC = new Location(34706, -54590, -2054);
    private static final Duration STAY_OF_A_CALLED_NPC = Duration.ofMinutes(2);
    private static final Duration FAREWELL_OF_THE_PRIEST = Duration.ofSeconds(3);
    private static final Duration WORK_AT_THE_GATE = Duration.ofSeconds(90);

    private static final int PERSUADE_TIFAREN = 1;
    private static final int FIND_THE_CROSS = 2;
    private static final int SHOW_THE_CROSS = 3;
    private static final int FIND_A_SKULL = 4;
    private static final int BRING_THE_SKULL = 5;
    private static final int WAIT_FOR_TIFAREN = 6;
    private static final int HEAR_THE_PRIEST = 7;
    private static final int REPORT_TO_INNOCENTIN = 8;
    private static final int MEET_THE_ADVENTURER = 9;
    private static final int FIGHT_THE_SOUL = 10;
    private static final int TELL_THE_ADVENTURER = 11;
    private static final int SEARCH_THE_WELL = 12;
    private static final int SHOW_THE_REPORT = 13;
    private static final int BRING_THE_REPORT = 14;
    private static final int READ_THE_REPORT = 15;
    private static final int CONSULT_INNOCENTIN = 16;

    private static final QuestCounter HEARD_FROM_THE_ADVENTURER = QuestCounter.named("heardFromTheAdventurer");
    private static final int LETTER_SHOWN = 1;
    private static final int PLAN_EXPLAINED = 2;
    private static final QuestCounter SOUL_STRUCK = QuestCounter.named("soulStruck");

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final NpcAi ai;
    private final Speech speech;
    private final Timers timers;

    /** By the Tifaren who holds the seance. */
    private final ScriptState<CalledNpc> priests = ScriptState.of(CalledNpc.class, CalledNpc::new);

    /** By the well. */
    private final ScriptState<CalledNpc> souls = ScriptState.of(CalledNpc.class, CalledNpc::new);

    private final ScriptState<Seance> seances = ScriptState.of(Seance.class, Seance::new);
    private final ScriptState<Gate> gates = ScriptState.of(Gate.class, Gate::new);

    private static final class Seance {
        /** 0 once the priest has told this player everything. */
        private int callerId;
    }

    private static final class Gate {
        private boolean open;
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 22)
                .items(
                        LOST_SKULL_OF_ELF,
                        CROSS_OF_EINHASAD,
                        LETTER_OF_INNOCENTIN,
                        REPORT_BOX,
                        JEWEL_OF_ADVENTURER_1,
                        JEWEL_OF_ADVENTURER_2,
                        SEALED_REPORT_BOX);

        quest.start(TIFAREN)
                .offer("31334-01.htm")
                .requires(click -> mayBegin(click.player()), "31334-03.html")
                .link("31334-02.htm", player -> mayBegin(player) ? "31334-02.htm" : "31334-03.html")
                .accept("31334-04.html");
        registerTheSeance(quest);
        registerInnocentin(quest);
        registerTheAdventurer(quest);

        quest.talk(WELL).atStep(FIGHT_THE_SOUL).run(talk -> {
            talk.player().tell(QuestSound.AMBSOUND_HORROR_01.getEvent());
            talk.open("31527-01.html");
        });
        quest.link(WELL, "31527-02.html").atStep(FIGHT_THE_SOUL).run(this::disturbTheWell);
        on.npc(SOUL_OF_WELL).attack(this::fightTheSoul);
        quest.talk(WELL).atStep(SEARCH_THE_WELL).run(talk -> {
            items.give(talk.player(), SEALED_REPORT_BOX, 1);
            talk.progress().advanceTo(SHOW_THE_REPORT);
            talk.open("31527-04.html");
        });
        quest.giveAgain(items, WELL, SEALED_REPORT_BOX, SHOW_THE_REPORT);
        quest.talk(WELL)
                .atStep(SHOW_THE_REPORT, BRING_THE_REPORT, READ_THE_REPORT, CONSULT_INNOCENTIN)
                .open("31527-05.html");
    }

    private void registerTheSeance(QuestRegistration quest) {
        quest.talk(TIFAREN).atStep(PERSUADE_TIFAREN, SHOW_THE_CROSS).open("31334-05.html");
        quest.link(TIFAREN, "31334-06.html")
                .atStep(PERSUADE_TIFAREN, SHOW_THE_CROSS)
                .run(this::showTheCross);
        quest.link(TIFAREN, "31334-08.html").atStep(SHOW_THE_CROSS).run(click -> {
            click.progress().advanceTo(FIND_A_SKULL);
            click.open("31334-08.html");
        });
        quest.talk(TIFAREN).atStep(FIND_A_SKULL).open("31334-09.html");
        // Also at the next step: who has lost the skull goes back to the hunt.
        quest.kill(MOBS).atStep(FIND_A_SKULL, BRING_THE_SKULL).byKiller().run(this::findASkull);
        quest.talk(TIFAREN).atStep(BRING_THE_SKULL).run(this::bringTheSkull);
        quest.link(TIFAREN, "31334-12.html")
                .atStep(BRING_THE_SKULL, WAIT_FOR_TIFAREN, HEAR_THE_PRIEST)
                .open();
        quest.link(TIFAREN, "31334-13.html")
                .atStep(BRING_THE_SKULL, WAIT_FOR_TIFAREN, HEAR_THE_PRIEST)
                .run(this::callThePriest);
        quest.talk(TIFAREN).atStep(WAIT_FOR_TIFAREN, HEAR_THE_PRIEST).run(this::askForAnotherSeance);
        quest.talk(TIFAREN).atStep(REPORT_TO_INNOCENTIN).open("31334-18.html");

        quest.talk(GHOST_OF_PRIEST).atAnyStep().run(talk -> {
            talk.player().tell(QuestSound.AMBSOUND_HORROR_15.getEvent());
            talk.open(hasCalled(talk.player(), talk.npc()) ? "31528-01.html" : "31528-03.html");
        });
        quest.link(GHOST_OF_PRIEST, "31528-02.html", "31528-05.html", "31528-06.html", "31528-07.html")
                .atStep(HEAR_THE_PRIEST)
                .open();
        quest.link(GHOST_OF_PRIEST, "31528-04.html").atStep(HEAR_THE_PRIEST).run(click -> {
            if (hasCalled(click.player(), click.npc())) {
                click.player().tell(QuestSound.AMBSOUND_HORROR_03.getEvent());
                click.open("31528-04.html");
            }
        });
        quest.link(GHOST_OF_PRIEST, "31528-08.html").atStep(HEAR_THE_PRIEST).run(this::hearTheEnd);
    }

    private void registerInnocentin(QuestRegistration quest) {
        quest.talk(INNOCENTIN).atStep(FIND_THE_CROSS).run(talk -> {
            items.give(talk.player(), CROSS_OF_EINHASAD, 1);
            talk.progress().advanceTo(SHOW_THE_CROSS);
            talk.open("31328-01.html");
        });
        quest.giveAgain(items, INNOCENTIN, CROSS_OF_EINHASAD, SHOW_THE_CROSS);
        quest.talk(INNOCENTIN).atStep(SHOW_THE_CROSS).open("31328-01b.html");

        quest.talk(INNOCENTIN)
                .atStep(REPORT_TO_INNOCENTIN)
                .run(talk ->
                        talk.open(items.has(talk.player(), CROSS_OF_EINHASAD) ? "31328-02.html" : "31328-04.html"));
        quest.link(INNOCENTIN, "31328-03.html").atStep(REPORT_TO_INNOCENTIN).run(click -> {
            items.takeAll(click.player(), CROSS_OF_EINHASAD);
            click.open("31328-03.html");
        });
        quest.link(INNOCENTIN, "31328-05.html", "31328-06.html", "31328-07.html", "31328-08.html")
                .atStep(REPORT_TO_INNOCENTIN)
                .open();
        quest.link(INNOCENTIN, "31328-09.html").atStep(REPORT_TO_INNOCENTIN).run(click -> {
            items.give(click.player(), LETTER_OF_INNOCENTIN, 1);
            click.progress().advanceTo(MEET_THE_ADVENTURER);
            click.open("31328-09.html");
        });
        quest.giveAgain(items, INNOCENTIN, LETTER_OF_INNOCENTIN, MEET_THE_ADVENTURER);
        quest.talk(INNOCENTIN).atStep(MEET_THE_ADVENTURER).open("31328-09a.html");

        quest.talk(INNOCENTIN).atStep(BRING_THE_REPORT).run(talk -> {
            if (items.has(talk.player(), REPORT_BOX)) {
                talk.open("31328-10.html");
            } else {
                talk.openNothingHere();
            }
        });
        quest.link(INNOCENTIN, "31328-11.html").atStep(BRING_THE_REPORT).run(click -> {
            if (items.has(click.player(), REPORT_BOX)) {
                items.takeAll(click.player(), REPORT_BOX);
                click.progress().advanceTo(READ_THE_REPORT);
                click.open("31328-11.html");
            }
        });
        quest.talk(INNOCENTIN).atStep(READ_THE_REPORT).open("31328-12.html");
        quest.link(
                        INNOCENTIN,
                        "31328-13.html",
                        "31328-14.html",
                        "31328-15.html",
                        "31328-16.html",
                        "31328-17.html",
                        "31328-18.html")
                .atStep(READ_THE_REPORT)
                .open();
        quest.link(INNOCENTIN, "31328-19.html").atStep(READ_THE_REPORT).run(click -> {
            click.progress().advanceTo(CONSULT_INNOCENTIN);
            click.open("31328-19.html");
        });
        quest.talk(INNOCENTIN).atStep(CONSULT_INNOCENTIN).run(this::reward);
    }

    private void registerTheAdventurer(QuestRegistration quest) {
        quest.talk(GHOST_OF_ADVENTURER).atStep(MEET_THE_ADVENTURER).run(this::meetTheAdventurer);
        quest.link(
                        GHOST_OF_ADVENTURER,
                        "31529-02.html",
                        "31529-04.html",
                        "31529-05.html",
                        "31529-06.html",
                        "31529-07.html",
                        "31529-09.html")
                .atStep(MEET_THE_ADVENTURER)
                .open();
        quest.link(GHOST_OF_ADVENTURER, "31529-03.html")
                .atStep(MEET_THE_ADVENTURER)
                .run(click -> {
                    if (items.has(click.player(), LETTER_OF_INNOCENTIN)) {
                        click.progress().set(HEARD_FROM_THE_ADVENTURER, LETTER_SHOWN);
                        click.open("31529-03.html");
                    }
                });
        quest.link(GHOST_OF_ADVENTURER, "31529-08.html")
                .atStep(MEET_THE_ADVENTURER)
                .run(click -> {
                    if (click.progress().get(HEARD_FROM_THE_ADVENTURER) == LETTER_SHOWN) {
                        click.progress().set(HEARD_FROM_THE_ADVENTURER, PLAN_EXPLAINED);
                        click.open("31529-08.html");
                    }
                });
        quest.link(GHOST_OF_ADVENTURER, "31529-11.html")
                .atStep(MEET_THE_ADVENTURER)
                .run(click -> {
                    if (click.progress().get(HEARD_FROM_THE_ADVENTURER) == PLAN_EXPLAINED) {
                        items.give(click.player(), JEWEL_OF_ADVENTURER_1, 1);
                        click.progress().advanceTo(FIGHT_THE_SOUL);
                        click.open("31529-11.html");
                    }
                });
        quest.talk(GHOST_OF_ADVENTURER)
                .atStep(FIGHT_THE_SOUL)
                .run(talk -> talk.open(talk.progress().get(SOUL_STRUCK) == 0 ? "31529-12.html" : "31529-14.html"));
        quest.link(GHOST_OF_ADVENTURER, "31529-13.html", "31529-13a.html")
                .atStep(FIGHT_THE_SOUL)
                .open();
        quest.talk(GHOST_OF_ADVENTURER).atStep(TELL_THE_ADVENTURER).run(talk -> {
            talk.progress().advanceTo(SEARCH_THE_WELL);
            talk.open("31529-15.html");
        });
        quest.talk(GHOST_OF_ADVENTURER).atStep(SHOW_THE_REPORT).run(this::breakTheFirstSeal);
        quest.giveAgain(items, GHOST_OF_ADVENTURER, REPORT_BOX, BRING_THE_REPORT);
        quest.talk(GHOST_OF_ADVENTURER).atStep(BRING_THE_REPORT).open("31529-17.html");
    }

    private boolean mayBegin(Player player) {
        return (player.getLevel() >= MIN_LEVEL)
                && quests.of(player, Q00021_HiddenTruth.class).isCompleted();
    }

    private void showTheCross(QuestClick click) {
        if (click.progress().isAtStep(SHOW_THE_CROSS) && items.has(click.player(), CROSS_OF_EINHASAD)) {
            click.open("31334-06.html");
            return;
        }

        // The one of the quest before is lost by the story as well: Innocentin has it.
        items.takeAll(click.player(), CROSS_OF_EINHASAD);
        click.progress().advanceTo(FIND_THE_CROSS);
        click.open("31334-07.html");
    }

    private void findASkull(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), LOST_SKULL_OF_ELF, 1, 1, SKULL_CHANCE)
                && kill.progress().isAtStep(FIND_A_SKULL)) {
            kill.progress().advanceQuietlyTo(BRING_THE_SKULL);
        }
    }

    private void bringTheSkull(QuestTalk talk) {
        if (!items.has(talk.player(), LOST_SKULL_OF_ELF)) {
            talk.open("31334-09.html");
        } else {
            talk.open(priests.of(talk.npc()).isThere() ? "31334-11.html" : "31334-10.html");
        }
    }

    private void askForAnotherSeance(QuestTalk talk) {
        final CalledNpc called = priests.of(talk.npc());
        if (!called.isThere()) {
            talk.open("31334-17.html");
        } else if (called.isCalledBy(talk.player())) {
            talk.open("31334-15.html");
        } else {
            talk.progress().advanceTo(WAIT_FOR_TIFAREN);
            talk.open("31334-16.html");
        }
    }

    private void callThePriest(QuestClick click) {
        final Player player = click.player();
        final QuestProgress progress = click.progress();
        if (progress.isAtStep(BRING_THE_SKULL) && !items.has(player, LOST_SKULL_OF_ELF)) {
            return;
        }

        final CalledNpc called = priests.of(click.npc());
        if (called.isThere()) {
            if (called.isCalledBy(player)) {
                click.open("31334-15.html");
            } else {
                progress.advanceTo(WAIT_FOR_TIFAREN);
                click.open("31334-14.html");
            }
            return;
        }

        final Npc priest = spawns.spawnNear(GHOST_OF_PRIEST, PRIEST_LOC);
        called.set(priest, player);
        final Seance seance = seances.of(priest);
        seance.callerId = player.getObjectId();
        timers.with(priest).after(STAY_OF_A_CALLED_NPC, () -> {
            if (seance.callerId != 0) {
                speech.say(priest, NpcStringId.I_M_CONFUSED_MAYBE_IT_S_TIME_TO_GO_BACK);
            }
            spawns.despawn(priest);
        });
        speech.say(priest, NpcStringId.DID_YOU_CALL_ME_S1, player.getName());

        // The skull buys the seance; to repeat it costs nothing.
        items.takeAll(player, LOST_SKULL_OF_ELF);
        if (!progress.isAtStep(HEAR_THE_PRIEST)) {
            progress.advanceTo(HEAR_THE_PRIEST);
        }
        click.open("31334-13.html");
    }

    private boolean hasCalled(Player player, Npc priest) {
        return seances.of(priest).callerId == player.getObjectId();
    }

    private void hearTheEnd(QuestClick click) {
        final Npc priest = click.npc();
        if (hasCalled(click.player(), priest)) {
            seances.of(priest).callerId = 0;
            timers.with(priest).after(FAREWELL_OF_THE_PRIEST, () -> spawns.despawn(priest));
            click.progress().advanceQuietlyTo(REPORT_TO_INNOCENTIN);
            click.open("31528-08.html");
        }
    }

    private void meetTheAdventurer(QuestTalk talk) {
        if (!items.has(talk.player(), LETTER_OF_INNOCENTIN)) {
            talk.openNothingHere();
            return;
        }

        talk.open(
                switch (talk.progress().get(HEARD_FROM_THE_ADVENTURER)) {
                    case PLAN_EXPLAINED -> "31529-10.html";
                    case LETTER_SHOWN -> "31529-03a.html";
                    default -> "31529-01.html";
                });
    }

    private void disturbTheWell(QuestClick click) {
        final CalledNpc called = souls.of(click.npc());
        if (called.isThere()) {
            click.open("31527-03.html");
            return;
        }

        final Npc soul = spawns.spawnNear(SOUL_OF_WELL, SOUL_WELL_LOC);
        called.set(soul, click.player());
        final TimerScope stay = timers.with(soul);
        stay.after(WORK_AT_THE_GATE, () -> gates.of(soul).open = true);
        stay.after(STAY_OF_A_CALLED_NPC, () -> spawns.despawn(soul));
        ai.attack(soul, click.player());
        click.player().tell(QuestSound.SKILLSOUND_ANTARAS_FEAR.getEvent());
        click.open("31527-02.html");
    }

    /** Everybody at the step who fights, not only who has called the soul: the well sends the others to the same one. */
    private void fightTheSoul(Attack hit) {
        final Player player = hit.player();
        final QuestProgress progress = quests.of(player, getClass());
        if (!progress.isAtStep(FIGHT_THE_SOUL)) {
            return;
        }

        if (progress.get(SOUL_STRUCK) == 0) {
            progress.set(SOUL_STRUCK, 1);
        } else if (gates.of(hit.npc()).open) {
            items.takeAll(player, JEWEL_OF_ADVENTURER_1);
            items.give(player, JEWEL_OF_ADVENTURER_2, 1);
            progress.advanceTo(TELL_THE_ADVENTURER);
        }
    }

    private void breakTheFirstSeal(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.has(player, SEALED_REPORT_BOX)) {
            talk.openNothingHere();
            return;
        }

        items.give(player, REPORT_BOX, 1);
        items.takeAll(player, SEALED_REPORT_BOX, JEWEL_OF_ADVENTURER_2);
        talk.progress().advanceTo(BRING_THE_REPORT);
        talk.open("31529-16.html");
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        quests.rewardExperience(player, 345_966, 31_578);
        talk.progress().finish();
        talk.open(player.getLevel() >= MIN_LEVEL_OF_THE_NEXT_QUEST ? "31328-20.html" : "31328-21.html");
    }
}
