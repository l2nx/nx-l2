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
package app.l2nx.highfive.scripts.quests.Q00021_HiddenTruth;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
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
import app.l2nx.highfive.script.CalledNpc;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Sight;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.quests.Q00022_TragedyInVonHellmannForest.Q00022_TragedyInVonHellmannForest;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Hidden Truth (21)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00021_HiddenTruth implements Script {
    // NPCs
    private static final int INNOCENTIN = 31328;
    private static final int AGRIPEL = 31348;
    private static final int BENEDICT = 31349;
    private static final int DOMINIC = 31350;
    private static final int MYSTERIOUS_WIZARD = 31522;
    private static final int TOMBSTONE = 31523;
    private static final int GHOST_OF_VON_HELLMAN = 31524;
    private static final int GHOST_OF_VON_HELLMANS_PAGE = 31525;
    private static final int BROKEN_BOOKSHELF = 31526;

    // Location
    private static final Location GHOST_LOC = new Location(51432, -54570, -3136, 0);
    private static final Location PAGE_LOC = new Location(51446, -54514, -3136, 0);

    // Items
    private static final int CROSS_OF_EINHASAD = 7140;
    private static final int CROSS_OF_EINHASAD2 = 7141;

    // Misc
    private static final int MIN_LEVEL = 63;
    private static final String PAGE_ROUTE_NAME = "rune_ghost1b";
    private static final int MAX_PAGES = 5;
    private static final Duration STAY_OF_THE_GHOST = Duration.ofMinutes(5);

    private static final int WAKE_THE_GHOST = 1;
    private static final int HEAR_THE_GHOST = 2;
    private static final int FOLLOW_THE_PAGE = 3;
    private static final int READ_THE_BOOK = 4;
    private static final int TAKE_THE_CROSS = 5;
    private static final int SHOW_THE_CROSS = 6;
    private static final int RETURN_TO_INNOCENTIN = 7;

    private static final Map<Integer, QuestCounter> PRIESTS = Map.of(
            AGRIPEL, QuestCounter.named("AGRIPEL"),
            BENEDICT, QuestCounter.named("BENEDICT"),
            DOMINIC, QuestCounter.named("DOMINIC"));

    private final ScriptState<CalledNpc> ghosts = ScriptState.of(CalledNpc.class, CalledNpc::new);
    private final ScriptState<Pages> pages = ScriptState.of(Pages.class, Pages::new);
    private final ScriptState<Guide> guides = ScriptState.of(Guide.class, Guide::new);

    /** Those the ghost has sent out, by the player each of them leads. */
    private static final class Pages {
        private final Map<Integer, CalledNpc> sent = new HashMap<>();
    }

    private static final class Guide {
        private int playerId;
        private boolean arrived;
    }

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Movements movements;
    private final Speech speech;
    private final Timers timers;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 21).items(CROSS_OF_EINHASAD);

        quest.start(MYSTERIOUS_WIZARD)
                .offer("31522-01.htm")
                .pages("31522-01.htm", "31522-04.html")
                .requires(click -> click.player().getLevel() >= MIN_LEVEL, "31522-03.htm")
                .accept("31522-02.htm");
        quest.talk(MYSTERIOUS_WIZARD).atAnyStep().open("31522-05.html");

        quest.talk(TOMBSTONE).atAnyStep().open("31523-01.html");
        quest.link(TOMBSTONE, "31523-02.html").atAnyStep().open();
        quest.link(TOMBSTONE, "31523-03.html")
                .atStep(WAKE_THE_GHOST, HEAR_THE_GHOST, FOLLOW_THE_PAGE)
                .run(this::wakeTheGhost);

        quest.talk(GHOST_OF_VON_HELLMAN).atStep(HEAR_THE_GHOST).open("31524-01.html");
        quest.link(GHOST_OF_VON_HELLMAN, "31524-02.html", "31524-03.html", "31524-04.html", "31524-05.html")
                .atStep(HEAR_THE_GHOST)
                .open();
        quest.link(GHOST_OF_VON_HELLMAN, "31524-06.html").atStep(HEAR_THE_GHOST).run(this::askForAGuide);
        quest.talk(GHOST_OF_VON_HELLMAN).atStep(FOLLOW_THE_PAGE).run(this::askForAnotherGuide);
        quest.talk(GHOST_OF_VON_HELLMAN).atStep(READ_THE_BOOK).open("31524-07c.html");

        on.npc(GHOST_OF_VON_HELLMANS_PAGE).sees(this::frighten).routeFinished(this::arrive);
        quest.talk(GHOST_OF_VON_HELLMANS_PAGE).atStep(FOLLOW_THE_PAGE).run(this::talkToTheGuide);
        registerTheBookshelf(quest);

        PRIESTS.forEach((priest, met) -> {
            quest.talk(priest).atStep(SHOW_THE_CROSS).run(talk -> showTheCross(talk, priest, met));
            quest.talk(priest).atStep(RETURN_TO_INNOCENTIN).open(priest + "-03.html");
        });

        quest.talk(INNOCENTIN).atStep(RETURN_TO_INNOCENTIN).open("31328-01.html");
        quest.link(INNOCENTIN, "31328-02.html", "31328-03.html", "31328-04.html")
                .atStep(RETURN_TO_INNOCENTIN)
                .open();
        quest.link(INNOCENTIN, "31328-05.html").atStep(RETURN_TO_INNOCENTIN).run(this::reward);
        quest.talkAfterwards(INNOCENTIN).run(this::hintAtTheNextQuest);
    }

    private void registerTheBookshelf(QuestRegistration quest) {
        quest.talk(BROKEN_BOOKSHELF).atStep(FOLLOW_THE_PAGE).open("31526-01.html");
        quest.link(BROKEN_BOOKSHELF, "31526-01.html", "31526-02.html")
                .atStep(FOLLOW_THE_PAGE)
                .open();
        quest.link(BROKEN_BOOKSHELF, "31526-03.html").atStep(FOLLOW_THE_PAGE).run(click -> {
            click.player().tell(new SoundPlayed("ItemSound.item_drop_equip_armor_cloth"));
            click.open("31526-03.html");
        });
        quest.link(BROKEN_BOOKSHELF, "31526-04.html", "31526-05.html", "31526-06.html")
                .atStep(FOLLOW_THE_PAGE, READ_THE_BOOK, TAKE_THE_CROSS)
                .open();
        quest.link(BROKEN_BOOKSHELF, "31526-07.html")
                .atStep(FOLLOW_THE_PAGE, READ_THE_BOOK, TAKE_THE_CROSS)
                .run(click -> {
                    if (click.progress().isAtStep(FOLLOW_THE_PAGE)) {
                        click.progress().advanceQuietlyTo(READ_THE_BOOK);
                    }
                    click.open("31526-07.html");
                });
        quest.link(BROKEN_BOOKSHELF, "31526-08.html")
                .atStep(READ_THE_BOOK, TAKE_THE_CROSS)
                .run(click -> click.open(
                        ringTheChimes(click.player(), click.progress()) ? "31526-08.html" : "31526-09.html"));
        quest.talk(BROKEN_BOOKSHELF).atStep(READ_THE_BOOK).run(talk -> {
            ringTheChimes(talk.player(), talk.progress());
            talk.open("31526-10.html");
        });
        quest.talk(BROKEN_BOOKSHELF).atStep(TAKE_THE_CROSS).open("31526-11.html");
        quest.link(BROKEN_BOOKSHELF, "31526-12.html", "31526-13.html")
                .atStep(TAKE_THE_CROSS)
                .open();
        quest.link(BROKEN_BOOKSHELF, "31526-14.html").atStep(TAKE_THE_CROSS).run(click -> {
            items.give(click.player(), CROSS_OF_EINHASAD, 1);
            click.progress().advanceQuietlyTo(SHOW_THE_CROSS);
            click.open("31526-14.html");
        });
        quest.talk(BROKEN_BOOKSHELF).atStep(SHOW_THE_CROSS).open("31526-15.html");
    }

    private void wakeTheGhost(QuestClick click) {
        final CalledNpc called = ghosts.of(click.npc());
        click.player().tell(new SoundPlayed("SkillSound5.horror_02"));
        if (called.isThere()) {
            click.open("31523-04.html");
            return;
        }

        final Npc ghost = spawns.spawn(GHOST_OF_VON_HELLMAN, GHOST_LOC);
        called.set(ghost, click.player());
        timers.with(ghost).after(STAY_OF_THE_GHOST, () -> spawns.despawn(ghost));
        speech.say(ghost, NpcStringId.WHO_AWOKE_ME);
        if (click.progress().isAtStep(WAKE_THE_GHOST)) {
            click.progress().advanceQuietlyTo(HEAR_THE_GHOST);
        }
        click.open("31523-03.html");
    }

    private void askForAGuide(QuestClick click) {
        if (sendAGuide(click.npc(), click.player())) {
            click.progress().advanceQuietlyTo(FOLLOW_THE_PAGE);
            click.open("31524-06.html");
        } else {
            click.open("31524-06a.html");
        }
    }

    private void askForAnotherGuide(QuestTalk talk) {
        final CalledNpc page = pages.of(talk.npc()).sent.get(talk.player().getObjectId());
        if ((page != null) && page.isThere()) {
            talk.open("31524-07b.html");
        } else {
            talk.open(sendAGuide(talk.npc(), talk.player()) ? "31524-07.html" : "31524-07a.html");
        }
    }

    private boolean sendAGuide(Npc ghost, Player player) {
        final Map<Integer, CalledNpc> sent = pages.of(ghost).sent;
        sent.values().removeIf(page -> !page.isThere());
        if (sent.size() >= MAX_PAGES) {
            return false;
        }

        final Npc page = spawns.spawn(GHOST_OF_VON_HELLMANS_PAGE, PAGE_LOC);
        guides.of(page).playerId = player.getObjectId();
        final CalledNpc called = new CalledNpc();
        called.set(page, player);
        sent.put(player.getObjectId(), called);
        speech.say(page, NpcStringId.MY_MASTER_HAS_INSTRUCTED_ME_TO_BE_YOUR_GUIDE_S1, player.getName());
        movements.walkRoute(page, PAGE_ROUTE_NAME);
        return true;
    }

    private void frighten(Sight sight) {
        if (sight.seen() instanceof Player player) {
            player.tell(new SoundPlayed("SkillSound5.horror_01"));
        }
    }

    private void arrive(Npc page) {
        guides.of(page).arrived = true;
        timers.with(page).after(Duration.ofSeconds(15), () -> spawns.despawn(page));
    }

    private void talkToTheGuide(QuestTalk talk) {
        final Npc page = talk.npc();
        final Guide guide = guides.of(page);
        if (guide.playerId != talk.player().getObjectId()) {
            talk.openNothingHere();
        } else if (guide.arrived) {
            timers.with(page).after(Duration.ofSeconds(3), () -> spawns.despawn(page));
            talk.open("31525-02.html");
        } else {
            talk.open("31525-01.html");
        }
    }

    /** @return {@code false} when they have rung for the player already */
    private static boolean ringTheChimes(Player player, QuestProgress progress) {
        if (progress.isAtStep(TAKE_THE_CROSS)) {
            return false;
        }

        player.tell(new SoundPlayed("AmbSound.ed_chimes_05"));
        progress.advanceQuietlyTo(TAKE_THE_CROSS);
        return true;
    }

    private void showTheCross(QuestTalk talk, int priest, QuestCounter met) {
        talk.progress().set(met, 1);
        final int seenBy =
                PRIESTS.values().stream().mapToInt(talk.progress()::get).sum();
        if (seenBy == PRIESTS.size()) {
            talk.progress().advanceQuietlyTo(RETURN_TO_INNOCENTIN);
        }
        talk.open(priest + "-0" + seenBy + ".html");
    }

    private void reward(QuestClick click) {
        if (items.has(click.player(), CROSS_OF_EINHASAD)) {
            items.give(click.player(), CROSS_OF_EINHASAD2, 1);
            quests.rewardExperience(click.player(), 131228, 11978);
            click.progress().finish();
            click.open("31328-05.html");
        }
    }

    private void hintAtTheNextQuest(QuestTalk talk) {
        final QuestProgress next = quests.of(talk.player(), Q00022_TragedyInVonHellmannForest.class);
        if (next.isStarted() || next.isCompleted()) {
            talk.openNothingHere();
        } else {
            talk.open("31328-06.html");
        }
    }
}
