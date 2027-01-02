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
package app.l2nx.highfive.scripts.quests.Q00025_HidingBehindTheTruth;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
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
import app.l2nx.highfive.scripts.quests.Q00024_InhabitantsOfTheForestOfTheDead.Q00024_InhabitantsOfTheForestOfTheDead;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.Map;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Hiding Behind the Truth (25)
 * @author Joxit
 */
@RequiredArgsConstructor
public final class Q00025_HidingBehindTheTruth implements Script {
    // NPCs
    private static final int HIGH_PRIEST_AGRIPEL = 31348;
    private static final int PRIEST_BENEDICT = 31349;
    private static final int MYSTERIOUS_WIZARD = 31522;
    private static final int TOMBSTONE = 31531;
    private static final int MAID_OF_LIDIA = 31532;
    private static final int BROKEN_BOOKSHELF2 = 31533;
    private static final int BROKEN_BOOKSHELF3 = 31534;
    private static final int BROKEN_BOOKSHELF4 = 31535;
    private static final int COFFIN = 31536;

    // Mobs
    private static final int TRIOL_PAWN = 27218;

    // Items
    private static final int MAP_FOREST_OF_THE_DEAD = 7063;
    private static final int CONTRACT = 7066;
    private static final int LIDAS_DRESS = 7155;
    private static final int TOTEM_DOLL2 = 7156;
    private static final int GEMSTONE_KEY = 7157;
    private static final int TOTEM_DOLL3 = 7158;

    // Rewards
    private static final int NECKLACE_OF_BLESSING = 936;
    private static final int EARING_OF_BLESSING = 874;
    private static final int RING_OF_BLESSING = 905;

    // Misc
    private static final int MIN_LEVEL = 66;
    private static final double BEATEN = 0.3;
    private static final int PATIENCE_OF_THE_MAID = 4;
    private static final Location COFFIN_LOC = new Location(60104, -35820, -681);
    private static final Duration STAY_OF_THE_PAWN = Duration.ofMinutes(2);
    private static final Duration STAY_OF_THE_COFFIN = Duration.ofSeconds(20);
    private static final Duration STAY_OF_THE_EMPTY_COFFIN = Duration.ofSeconds(3);
    private static final String HORROR = "SkillSound5.horror_01";
    private static final String CRY_OF_THE_MAID = "ChrSound.FDElf_Cry";

    private static final int SHOW_THE_DOLL = 1;
    private static final int REPLACE_THE_DOLL = 2;
    private static final int RETURN_TO_BENEDICT = 3;
    private static final int MEET_AGRIPEL = 4;
    private static final int TAKE_THE_KEY_TO_THE_WIZARD = 5;
    private static final int FIND_THE_BOOKSHELF = 6;
    private static final int FIGHT_THE_PAWN = 7;
    private static final int SEARCH_THE_BOOKSHELF = 8;
    private static final int ASK_THE_MAID = 9;
    private static final int ASK_THE_MAID_AGAIN = 10;
    private static final int FIND_THE_DRESS = 11;
    private static final int OPEN_THE_COFFIN = 12;
    private static final int BRING_THE_DRESS = 13;
    private static final int WAIT_FOR_THE_MAID = 14;
    private static final int ASK_THE_WIZARD = 15;
    private static final int CONFRONT_AGRIPEL = 16;
    private static final int SAY_GOODBYE_TO_LIDIA = 17;
    private static final int MEET_HARDIN = 18;

    private static final QuestCounter DOLL_HANDED_OVER = QuestCounter.named("dollHandedOver");
    private static final QuestCounter GEM_BOX_FOUND = QuestCounter.named("gemBoxFound");
    private static final Map<Integer, Bookshelf> BOOKSHELVES = Map.of(
            BROKEN_BOOKSHELF2,
            new Bookshelf(QuestCounter.named("secondBookshelfSearched"), new Location(47142, -35941, -1623)),
            BROKEN_BOOKSHELF3,
            new Bookshelf(QuestCounter.named("thirdBookshelfSearched"), new Location(50055, -47020, -3396)),
            BROKEN_BOOKSHELF4,
            new Bookshelf(QuestCounter.named("fourthBookshelfSearched"), new Location(59712, -47568, -2720)));
    private static final QuestCounter CONTRACT_HANDED_OVER = QuestCounter.named("contractHandedOver");
    private static final QuestCounter TIMES_WAITED = QuestCounter.named("timesWaited");
    private static final QuestCounter TALK_WITH_THE_MAID = QuestCounter.named("talkWithTheMaid");
    private static final int READY_TO_TALK = 1;
    private static final int CONTRACT_EXPLAINED = 2;
    private static final QuestCounter WIZARD_CONFESSED = QuestCounter.named("wizardConfessed");
    private static final QuestCounter TALK_WITH_AGRIPEL = QuestCounter.named("talkWithAgripel");
    private static final int RELIC_SHOWN = 1;
    private static final int MASSACRE_ADMITTED = 2;

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final NpcAi ai;
    private final Speech speech;
    private final Timers timers;

    /** By the bookshelf. */
    private final ScriptState<CalledNpc> pawns = ScriptState.of(CalledNpc.class, CalledNpc::new);

    /** By the player who dug it out. */
    private final ScriptState<CalledNpc> coffins = ScriptState.of(CalledNpc.class, CalledNpc::new);

    private final ScriptState<Caller> callers = ScriptState.of(Caller.class, Caller::new);

    /** @param pawnPlace where the guard of the box appears */
    @Builder(toBuilder = true)
    private record Bookshelf(QuestCounter searched, Location pawnPlace) {}

    /** For whom an NPC of the quest came. */
    private static final class Caller {
        private int playerId;
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest =
                quests.define(on, 25).items(GEMSTONE_KEY, CONTRACT, TOTEM_DOLL3, TOTEM_DOLL2, LIDAS_DRESS);

        quest.start(PRIEST_BENEDICT)
                .requires(
                        player -> (player.getLevel() >= MIN_LEVEL)
                                && quests.of(player, Q00024_InhabitantsOfTheForestOfTheDead.class)
                                        .isCompleted(),
                        "31349-02.html")
                .offer("31349-01.htm")
                .accept("31349-03.html");
        registerTheDoll(quest);
        registerTheKey(quest);
        BOOKSHELVES.forEach((npcId, bookshelf) -> registerTheBookshelf(quest, npcId, bookshelf));
        on.npc(TRIOL_PAWN).attack(this::beatThePawn);
        registerTheContract(quest);
        registerTheDress(quest);
        registerTheMemories(quest);
        registerTheConfession(quest);
        registerTheConspiracy(quest);
        registerTheRewards(quest);
    }

    private void registerTheDoll(QuestRegistration quest) {
        quest.talk(PRIEST_BENEDICT)
                .atStep(SHOW_THE_DOLL, REPLACE_THE_DOLL, RETURN_TO_BENEDICT)
                .open("31349-03a.html");
        quest.link(PRIEST_BENEDICT, "31349-05.html")
                .atStep(SHOW_THE_DOLL, REPLACE_THE_DOLL, RETURN_TO_BENEDICT)
                .run(click -> {
                    if (items.has(click.player(), TOTEM_DOLL2)) {
                        click.open("31349-04.html");
                    } else {
                        click.progress().advanceTo(REPLACE_THE_DOLL);
                        click.open("31349-05.html");
                    }
                });
        quest.link(PRIEST_BENEDICT, "31349-06.html", "31349-07.html", "31349-08.html", "31349-09.html")
                .atStep(SHOW_THE_DOLL, REPLACE_THE_DOLL, RETURN_TO_BENEDICT)
                .open();
        quest.link(PRIEST_BENEDICT, "31349-10.html")
                .atStep(SHOW_THE_DOLL, REPLACE_THE_DOLL, RETURN_TO_BENEDICT)
                .run(click -> {
                    if (items.has(click.player(), TOTEM_DOLL2)) {
                        click.progress().advanceTo(MEET_AGRIPEL);
                        click.open("31349-10.html");
                    }
                });
        quest.talk(PRIEST_BENEDICT).atStep(MEET_AGRIPEL).open("31349-11.html");
        quest.talk(MYSTERIOUS_WIZARD)
                .atStep(SHOW_THE_DOLL, REPLACE_THE_DOLL, RETURN_TO_BENEDICT)
                .run(talk -> {
                    if (items.has(talk.player(), TOTEM_DOLL2)) {
                        talk.open("31522-02.html");
                    } else {
                        items.give(talk.player(), TOTEM_DOLL2, 1);
                        talk.progress().advanceTo(RETURN_TO_BENEDICT);
                        talk.open("31522-01.html");
                    }
                });
    }

    private void registerTheKey(QuestRegistration quest) {
        quest.talk(HIGH_PRIEST_AGRIPEL)
                .atStep(MEET_AGRIPEL)
                .run(talk -> talk.open(talk.progress().get(DOLL_HANDED_OVER) == 0 ? "31348-01.html" : "31348-03.html"));
        quest.link(HIGH_PRIEST_AGRIPEL, "31348-02.html").atStep(MEET_AGRIPEL).run(click -> {
            items.takeAll(click.player(), TOTEM_DOLL2);
            click.progress().set(DOLL_HANDED_OVER, 1);
            click.open("31348-02.html");
        });
        quest.link(HIGH_PRIEST_AGRIPEL, "31348-04.html", "31348-05.html", "31348-06.html", "31348-07.html")
                .atStep(MEET_AGRIPEL)
                .open();
        quest.link(HIGH_PRIEST_AGRIPEL, "31348-08.html").atStep(MEET_AGRIPEL).run(click -> {
            if (click.progress().get(DOLL_HANDED_OVER) != 0) {
                items.give(click.player(), GEMSTONE_KEY, 1);
                click.progress().advanceTo(TAKE_THE_KEY_TO_THE_WIZARD);
                click.open("31348-08.html");
            }
        });
        quest.talk(HIGH_PRIEST_AGRIPEL).atStep(TAKE_THE_KEY_TO_THE_WIZARD).open("31348-08a.html");
        quest.giveAgain(
                items,
                HIGH_PRIEST_AGRIPEL,
                GEMSTONE_KEY,
                TAKE_THE_KEY_TO_THE_WIZARD,
                FIND_THE_BOOKSHELF,
                FIGHT_THE_PAWN,
                SEARCH_THE_BOOKSHELF);

        quest.talk(MYSTERIOUS_WIZARD).atStep(TAKE_THE_KEY_TO_THE_WIZARD).open("31522-03.html");
        quest.link(MYSTERIOUS_WIZARD, "31522-04.html")
                .atStep(TAKE_THE_KEY_TO_THE_WIZARD)
                .run(click -> {
                    click.progress().advanceTo(FIND_THE_BOOKSHELF);
                    click.open("31522-04.html");
                });
        quest.talk(MYSTERIOUS_WIZARD).atStep(FIND_THE_BOOKSHELF).open("31522-05.html");
    }

    private void registerTheBookshelf(QuestRegistration quest, int npcId, Bookshelf bookshelf) {
        quest.talk(npcId)
                .atStep(FIND_THE_BOOKSHELF)
                .run(talk -> talk.open(hasFoundTheBox(talk.progress()) ? "31533-04.html" : "31533-01.html"));
        quest.link(npcId, "31533-04.html")
                .atStep(FIND_THE_BOOKSHELF)
                .run(click -> breakTheLock(click, bookshelf.searched()));
        quest.talk(npcId).atStep(FIGHT_THE_PAWN, SEARCH_THE_BOOKSHELF).open("31533-04.html");
        quest.link(npcId, "31533-05.html")
                .atStep(FIND_THE_BOOKSHELF, FIGHT_THE_PAWN, SEARCH_THE_BOOKSHELF)
                .run(click -> reachForTheBox(click, bookshelf.pawnPlace()));
        quest.link(npcId, "31533-09.html").atStep(SEARCH_THE_BOOKSHELF).run(this::openTheBox);
        quest.talk(npcId)
                .atStep(
                        ASK_THE_MAID,
                        ASK_THE_MAID_AGAIN,
                        FIND_THE_DRESS,
                        OPEN_THE_COFFIN,
                        BRING_THE_DRESS,
                        WAIT_FOR_THE_MAID,
                        ASK_THE_WIZARD,
                        CONFRONT_AGRIPEL,
                        SAY_GOODBYE_TO_LIDIA,
                        MEET_HARDIN)
                .open("31533-02.html");
    }

    private void registerTheContract(QuestRegistration quest) {
        quest.talk(MYSTERIOUS_WIZARD).atStep(ASK_THE_MAID, ASK_THE_MAID_AGAIN).run(talk -> {
            talk.progress().advanceTo(ASK_THE_MAID_AGAIN);
            talk.open("31522-06.html");
        });
        quest.talk(MAID_OF_LIDIA)
                .atStep(ASK_THE_MAID, ASK_THE_MAID_AGAIN)
                .run(talk ->
                        talk.open(talk.progress().get(CONTRACT_HANDED_OVER) == 0 ? "31532-01.html" : "31532-03.html"));
        quest.link(MAID_OF_LIDIA, "31532-02.html")
                .atStep(ASK_THE_MAID, ASK_THE_MAID_AGAIN)
                .run(click -> {
                    if (items.take(click.player(), CONTRACT, 1)) {
                        click.progress().set(CONTRACT_HANDED_OVER, 1);
                        click.open("31532-02.html");
                    }
                });
        quest.link(MAID_OF_LIDIA, "31532-04.html", "31532-05.html", "31532-06.html")
                .atStep(ASK_THE_MAID, ASK_THE_MAID_AGAIN)
                .open();
        quest.link(MAID_OF_LIDIA, "31532-07.html")
                .atStep(ASK_THE_MAID, ASK_THE_MAID_AGAIN)
                .run(click -> {
                    if (click.progress().get(CONTRACT_HANDED_OVER) != 0) {
                        click.player().tell(new SoundPlayed(HORROR));
                        click.progress().advanceQuietlyTo(FIND_THE_DRESS);
                        click.open("31532-07.html");
                    }
                });
    }

    private void registerTheDress(QuestRegistration quest) {
        quest.talk(MAID_OF_LIDIA).atStep(FIND_THE_DRESS, OPEN_THE_COFFIN).run(talk -> {
            talk.player().tell(new SoundPlayed(HORROR));
            talk.open("31532-08.html");
        });
        quest.talk(TOMBSTONE).atStep(FIND_THE_DRESS, OPEN_THE_COFFIN).open("31531-01.html");
        quest.link(TOMBSTONE, "31531-02.html")
                .atStep(FIND_THE_DRESS, OPEN_THE_COFFIN)
                .run(this::digOutTheCoffin);
        quest.talk(COFFIN).atStep(OPEN_THE_COFFIN).run(this::openTheCoffin);
        // The coffin is gone by then.
        quest.giveAgain(items, TOMBSTONE, LIDAS_DRESS, BRING_THE_DRESS);
        quest.talk(TOMBSTONE).atStep(BRING_THE_DRESS).open("31531-03.html");
        quest.talk(MAID_OF_LIDIA).atStep(BRING_THE_DRESS).run(talk -> {
            if (items.take(talk.player(), LIDAS_DRESS, 1)) {
                talk.progress().advanceTo(WAIT_FOR_THE_MAID);
                talk.open("31532-09.html");
            } else {
                talk.openNothingHere();
            }
        });
    }

    private void registerTheMemories(QuestRegistration quest) {
        quest.talk(MAID_OF_LIDIA).atStep(WAIT_FOR_THE_MAID).run(this::disturbTheMaid);
        quest.link(MAID_OF_LIDIA, "31532-11.html").atStep(WAIT_FOR_THE_MAID).run(this::waitForTheMaid);
        quest.link(MAID_OF_LIDIA, "31532-14.html", "31532-15.html", "31532-16.html", "31532-19.html", "31532-20.html")
                .atStep(WAIT_FOR_THE_MAID)
                .open();
        quest.link(MAID_OF_LIDIA, "31532-17.html").atStep(WAIT_FOR_THE_MAID).run(click -> {
            if (click.progress().get(TALK_WITH_THE_MAID) == READY_TO_TALK) {
                click.progress().set(TALK_WITH_THE_MAID, CONTRACT_EXPLAINED);
                click.open("31532-17.html");
            }
        });
        quest.link(MAID_OF_LIDIA, "31532-21.html").atStep(WAIT_FOR_THE_MAID).run(click -> {
            if (click.progress().get(TALK_WITH_THE_MAID) == CONTRACT_EXPLAINED) {
                click.progress().advanceQuietlyTo(ASK_THE_WIZARD);
                click.open("31532-21.html");
            }
        });
        quest.talk(MAID_OF_LIDIA).atStep(ASK_THE_WIZARD).open("31532-22.html");
    }

    private void registerTheConfession(QuestRegistration quest) {
        quest.talk(MYSTERIOUS_WIZARD)
                .atStep(ASK_THE_WIZARD)
                .run(talk ->
                        talk.open(talk.progress().get(WIZARD_CONFESSED) == 0 ? "31522-06a.html" : "31522-12.html"));
        quest.link(MYSTERIOUS_WIZARD, "31522-07.html", "31522-08.html", "31522-09.html", "31522-11.html")
                .atStep(ASK_THE_WIZARD)
                .open();
        quest.link(MYSTERIOUS_WIZARD, "31522-10.html").atStep(ASK_THE_WIZARD).run(click -> {
            click.progress().set(WIZARD_CONFESSED, 1);
            click.open("31522-10.html");
        });
        quest.link(MYSTERIOUS_WIZARD, "31522-13.html").atStep(ASK_THE_WIZARD).run(click -> {
            if (click.progress().get(WIZARD_CONFESSED) != 0) {
                click.progress().advanceTo(CONFRONT_AGRIPEL);
                click.open("31522-13.html");
            }
        });
        quest.talk(MYSTERIOUS_WIZARD).atStep(CONFRONT_AGRIPEL).open("31522-14.html");
    }

    private void registerTheConspiracy(QuestRegistration quest) {
        quest.talk(HIGH_PRIEST_AGRIPEL)
                .atStep(CONFRONT_AGRIPEL)
                .run(talk -> talk.open(
                        switch (talk.progress().get(TALK_WITH_AGRIPEL)) {
                            case RELIC_SHOWN -> "31348-10a.html";
                            case MASSACRE_ADMITTED -> "31348-15.html";
                            default -> "31348-09.html";
                        }));
        quest.link(HIGH_PRIEST_AGRIPEL, "31348-10.html")
                .atStep(CONFRONT_AGRIPEL)
                .run(click -> {
                    if (click.progress().get(TALK_WITH_AGRIPEL) < RELIC_SHOWN) {
                        // Not asked for: the pawn who had it is beaten and comes for nobody again.
                        items.takeAll(click.player(), TOTEM_DOLL3);
                        click.progress().set(TALK_WITH_AGRIPEL, RELIC_SHOWN);
                        click.open("31348-10.html");
                    }
                });
        quest.link(HIGH_PRIEST_AGRIPEL, "31348-11.html", "31348-12.html", "31348-14.html")
                .atStep(CONFRONT_AGRIPEL)
                .open();
        quest.link(HIGH_PRIEST_AGRIPEL, "31348-13.html")
                .atStep(CONFRONT_AGRIPEL)
                .run(click -> {
                    if (click.progress().get(TALK_WITH_AGRIPEL) == RELIC_SHOWN) {
                        click.progress().set(TALK_WITH_AGRIPEL, MASSACRE_ADMITTED);
                        click.open("31348-13.html");
                    }
                });
        quest.link(HIGH_PRIEST_AGRIPEL, "31348-16.html")
                .atStep(CONFRONT_AGRIPEL)
                .run(click -> choose(click, SAY_GOODBYE_TO_LIDIA, "31348-16.html"));
        quest.link(HIGH_PRIEST_AGRIPEL, "31348-17.html")
                .atStep(CONFRONT_AGRIPEL)
                .run(click -> choose(click, MEET_HARDIN, "31348-17.html"));
    }

    private void registerTheRewards(QuestRegistration quest) {
        quest.talk(HIGH_PRIEST_AGRIPEL).atStep(SAY_GOODBYE_TO_LIDIA).open("31348-18.html");
        quest.talk(MYSTERIOUS_WIZARD).atStep(SAY_GOODBYE_TO_LIDIA).open("31522-15a.html");
        quest.talk(MAID_OF_LIDIA).atStep(SAY_GOODBYE_TO_LIDIA).open("31532-23.html");
        quest.link(MAID_OF_LIDIA, "31532-25.html").atStep(SAY_GOODBYE_TO_LIDIA).run(click -> {
            items.reward(click.player(), EARING_OF_BLESSING, 1);
            items.reward(click.player(), RING_OF_BLESSING, 2);
            finish(click, "31532-25.html");
        });

        quest.talk(HIGH_PRIEST_AGRIPEL).atStep(MEET_HARDIN).open("31348-19.html");
        quest.talk(MAID_OF_LIDIA).atStep(MEET_HARDIN).open("31532-24.html");
        quest.talk(MYSTERIOUS_WIZARD).atStep(MEET_HARDIN).open("31522-15.html");
        quest.link(MYSTERIOUS_WIZARD, "31522-16.html").atStep(MEET_HARDIN).run(click -> {
            items.reward(click.player(), EARING_OF_BLESSING, 1);
            items.reward(click.player(), NECKLACE_OF_BLESSING, 1);
            finish(click, "31522-16.html");
        });
    }

    private static boolean hasFoundTheBox(QuestProgress progress) {
        return progress.get(GEM_BOX_FOUND) != 0;
    }

    /** One of the three bookshelves holds the box: a third is likely at the first, and what is left is certain at the last. */
    private static void breakTheLock(QuestClick click, QuestCounter searched) {
        final QuestProgress progress = click.progress();
        if (!hasFoundTheBox(progress)) {
            final long searchedBefore = BOOKSHELVES.values().stream()
                    .filter(bookshelf -> progress.get(bookshelf.searched()) != 0)
                    .count();
            if ((progress.get(searched) != 0) || (ClockBridge.random().nextInt(60) >= (20 * (searchedBefore + 1)))) {
                progress.set(searched, 1);
                click.open("31533-03.html");
                return;
            }
            progress.set(GEM_BOX_FOUND, 1);
        }
        click.player().tell(new SoundPlayed("AmdSound.dd_horror_02"));
        click.open("31533-04.html");
    }

    private void reachForTheBox(QuestClick click, Location pawnPlace) {
        final Player player = click.player();
        final CalledNpc called = pawns.of(click.npc());
        if (click.progress().isAtStep(FIND_THE_BOOKSHELF) && !hasFoundTheBox(click.progress())) {
            return;
        }
        if (items.has(player, TOTEM_DOLL3)) {
            click.open("31533-08.html");
        } else if (called.isThere()) {
            click.open(called.isCalledBy(player) ? "31533-06.html" : "31533-07.html");
        } else {
            called.set(sendThePawn(player, pawnPlace), player);
            click.progress().advanceQuietlyTo(FIGHT_THE_PAWN);
            click.open("31533-05.html");
        }
    }

    private Npc sendThePawn(Player player, Location place) {
        final Npc pawn = spawns.spawnNear(TRIOL_PAWN, place);
        callers.of(pawn).playerId = player.getObjectId();
        final String name = player.getName();
        timers.with(pawn)
                .after(
                        Duration.ofMillis(500),
                        () -> speech.say(pawn, NpcStringId.THAT_BOX_WAS_SEALED_BY_MY_MASTER_S1_DON_T_TOUCH_IT, name));
        timers.with(pawn).after(STAY_OF_THE_PAWN, () -> spawns.despawn(pawn));
        ai.attack(pawn, player);
        return pawn;
    }

    private void beatThePawn(Attack hit) {
        final Npc pawn = hit.npc();
        final Player player = hit.player();
        final QuestProgress progress = quests.of(player, getClass());
        if ((pawn.getCurrentHp() <= (BEATEN * pawn.getMaxHp()))
                && progress.isAtStep(FIGHT_THE_PAWN)
                && (callers.of(pawn).playerId == player.getObjectId())) {
            items.give(player, TOTEM_DOLL3, 1);
            progress.advanceTo(SEARCH_THE_BOOKSHELF);
            speech.say(pawn, NpcStringId.YOU_VE_ENDED_MY_IMMORTAL_LIFE_YOU_RE_PROTECTED_BY_THE_FEUDAL_LORD_AREN_T_YOU);
            spawns.despawn(pawn);
        }
    }

    private void openTheBox(QuestClick click) {
        final Player player = click.player();
        if (items.hasAll(player, TOTEM_DOLL3, GEMSTONE_KEY)) {
            items.give(player, CONTRACT, 1);
            items.takeAll(player, GEMSTONE_KEY);
            click.progress().advanceQuietlyTo(ASK_THE_MAID);
            click.open("31533-09.html");
        } else {
            click.openNothingHere();
        }
    }

    private void digOutTheCoffin(QuestClick click) {
        final Player player = click.player();
        final CalledNpc dugOut = coffins.of(player);
        if (!dugOut.isThere()) {
            final Npc coffin = spawns.spawnNear(COFFIN, COFFIN_LOC);
            dugOut.set(coffin, player);
            callers.of(coffin).playerId = player.getObjectId();
            timers.with(coffin).after(STAY_OF_THE_COFFIN, () -> spawns.despawn(coffin));
        }
        click.progress().advanceTo(OPEN_THE_COFFIN);
        click.open("31531-02.html");
    }

    private void openTheCoffin(QuestTalk talk) {
        final Npc coffin = talk.npc();
        if (callers.of(coffin).playerId != talk.player().getObjectId()) {
            talk.openNothingHere();
            return;
        }

        items.give(talk.player(), LIDAS_DRESS, 1);
        timers.with(coffin).after(STAY_OF_THE_EMPTY_COFFIN, () -> spawns.despawn(coffin));
        talk.progress().advanceTo(BRING_THE_DRESS);
        talk.open("31536-01.html");
    }

    private void disturbTheMaid(QuestTalk talk) {
        switch (talk.progress().get(TALK_WITH_THE_MAID)) {
            case READY_TO_TALK -> talk.open("31532-13.html");
            case CONTRACT_EXPLAINED -> talk.open("31532-18.html");
            default -> {
                // She wants to be left alone: who comes back waits from the beginning.
                talk.progress().set(TIMES_WAITED, 0);
                talk.player().tell(new SoundPlayed(CRY_OF_THE_MAID));
                talk.open("31532-10.html");
            }
        }
    }

    private void waitForTheMaid(QuestClick click) {
        final QuestProgress progress = click.progress();
        if (progress.get(TALK_WITH_THE_MAID) >= READY_TO_TALK) {
            return;
        }

        final int waited = progress.get(TIMES_WAITED);
        if (waited < PATIENCE_OF_THE_MAID) {
            progress.set(TIMES_WAITED, waited + 1);
            click.player().tell(new SoundPlayed(CRY_OF_THE_MAID));
            click.open("31532-11.html");
        } else {
            progress.set(TALK_WITH_THE_MAID, READY_TO_TALK);
            click.open("31532-12.html");
        }
    }

    private static void choose(QuestClick click, int next, String page) {
        if (click.progress().get(TALK_WITH_AGRIPEL) == MASSACRE_ADMITTED) {
            click.progress().advanceTo(next);
            click.open(page);
        }
    }

    private void finish(QuestClick click, String page) {
        items.takeAll(click.player(), MAP_FOREST_OF_THE_DEAD);
        quests.rewardExperience(click.player(), 572_277, 53_750);
        click.progress().finish();
        click.open(page);
    }
}
