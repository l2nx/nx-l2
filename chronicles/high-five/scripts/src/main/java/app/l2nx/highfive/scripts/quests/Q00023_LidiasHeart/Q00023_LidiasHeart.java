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
package app.l2nx.highfive.scripts.quests.Q00023_LidiasHeart;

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
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.quests.Q00022_TragedyInVonHellmannForest.Q00022_TragedyInVonHellmannForest;
import app.l2nx.highfive.scripts.quests.Q00024_InhabitantsOfTheForestOfTheDead.Q00024_InhabitantsOfTheForestOfTheDead;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * Lidia's Heart (23)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00023_LidiasHeart implements Script {
    // NPCs
    private static final int HIGH_PRIEST_INNOCENTIN = 31328;
    private static final int TRADER_VIOLET = 31386;
    private static final int TOMBSTONE = 31523;
    private static final int GHOST_OF_VON_HELLMANN = 31524;
    private static final int BROKEN_BOOKSHELF = 31526;
    private static final int BOX = 31530;

    // Items
    private static final int LIDIAS_DIARY = 7064;
    private static final int SILVER_KEY = 7149;
    private static final int SILVER_SPEAR = 7150;

    // Reward
    private static final int MAP_FOREST_OF_THE_DEAD = 7063;
    private static final int LIDIAS_HAIRPIN = 7148;

    // Misc
    private static final int MIN_LEVEL = 64;
    private static final Duration STAY_OF_THE_GHOST = Duration.ofMinutes(5);

    // Locations
    private static final Location GHOST_SPAWN = new Location(51432, -54570, -3136);

    private static final int ASK_ABOUT_THE_KEY = 1;
    private static final int FIND_THE_LOCK = 2;
    private static final int EMPTY_THE_CHEST = 3;
    private static final int RETURN_TO_INNOCENTIN = 4;
    private static final int READ_THE_DIARY = 5;
    private static final int GIVE_THE_DIARY_TO_THE_GHOST = 6;
    private static final int DIG_AT_THE_TOMBSTONE = 7;
    private static final int TAKE_THE_KEY_TO_VIOLET = 8;
    private static final int OPEN_THE_BOX = 9;
    private static final int TAKE_THE_SPEAR_TO_VIOLET = 10;

    private static final QuestCounter CHEST_OPENED = QuestCounter.named("chestOpened");
    private static final QuestCounter SAID_TO_HAVE_READ = QuestCounter.named("saidToHaveRead");

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Speech speech;
    private final Timers timers;

    private final ScriptState<CalledNpc> ghosts = ScriptState.of(CalledNpc.class, CalledNpc::new);

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 23).items(LIDIAS_DIARY, SILVER_KEY, SILVER_SPEAR);

        quest.start(HIGH_PRIEST_INNOCENTIN)
                .requires(
                        player -> quests.of(player, Q00022_TragedyInVonHellmannForest.class)
                                .isCompleted(),
                        "31328-01a.html")
                .offer("31328-01.htm")
                .requires(click -> click.player().getLevel() >= MIN_LEVEL, "31328-02.htm")
                .accept("ACCEPT", this::begin);
        quest.giveAgain(
                items,
                HIGH_PRIEST_INNOCENTIN,
                SILVER_KEY,
                progress -> !isChestOpen(progress),
                ASK_ABOUT_THE_KEY,
                FIND_THE_LOCK,
                EMPTY_THE_CHEST);
        quest.talk(HIGH_PRIEST_INNOCENTIN).atStep(ASK_ABOUT_THE_KEY).open("31328-04.html");
        quest.link(HIGH_PRIEST_INNOCENTIN, "31328-05.html", "31328-06.html")
                .atStep(ASK_ABOUT_THE_KEY)
                .open();
        quest.link(HIGH_PRIEST_INNOCENTIN, "31328-07.html")
                .atStep(ASK_ABOUT_THE_KEY)
                .run(click -> {
                    click.progress().advanceTo(FIND_THE_LOCK);
                    click.open("31328-07.html");
                });
        quest.talk(HIGH_PRIEST_INNOCENTIN).atStep(FIND_THE_LOCK).open("31328-08.html");
        quest.talk(HIGH_PRIEST_INNOCENTIN).atStep(EMPTY_THE_CHEST).run(talk -> {
            if (isChestOpen(talk.progress())) {
                talk.openNothingHere();
            } else {
                talk.open("31328-08.html");
            }
        });
        registerTheChest(quest);
        registerTheExamination(quest);
        registerTheGhost(quest);

        quest.giveAgain(items, TOMBSTONE, SILVER_KEY, TAKE_THE_KEY_TO_VIOLET, OPEN_THE_BOX);
        quest.talk(TRADER_VIOLET).atStep(TAKE_THE_KEY_TO_VIOLET).run(talk -> {
            talk.progress().advanceTo(OPEN_THE_BOX);
            talk.open("31386-01.html");
        });
        quest.talk(BOX).atStep(OPEN_THE_BOX).run(talk -> {
            if (items.has(talk.player(), SILVER_KEY)) {
                talk.open("31530-01.html");
            } else {
                talk.openNothingHere();
            }
        });
        quest.link(BOX, "31530-02.html").atStep(OPEN_THE_BOX).run(this::openTheBox);
        quest.giveAgain(items, BOX, SILVER_SPEAR, TAKE_THE_SPEAR_TO_VIOLET);
        quest.talk(BOX).atStep(TAKE_THE_SPEAR_TO_VIOLET).open("31530-03.html");
        quest.talk(TRADER_VIOLET).atStep(OPEN_THE_BOX).open("31386-02.html");
        quest.talk(TRADER_VIOLET).atStep(TAKE_THE_SPEAR_TO_VIOLET).run(this::reward);
        quest.talkAfterwards(TRADER_VIOLET).run(this::hintAtTheNextQuest);
    }

    private void registerTheChest(QuestRegistration quest) {
        quest.talk(BROKEN_BOOKSHELF).atStep(FIND_THE_LOCK, EMPTY_THE_CHEST).run(this::lookAtTheChest);
        quest.link(BROKEN_BOOKSHELF, "31526-02.html").atStep(EMPTY_THE_CHEST).run(click -> {
            if (!isChestOpen(click.progress()) && items.has(click.player(), SILVER_KEY)) {
                items.takeAll(click.player(), SILVER_KEY);
                click.progress().set(CHEST_OPENED, 1);
                click.open("31526-02.html");
            }
        });
        quest.link(BROKEN_BOOKSHELF, "31526-04.html", "31526-05.html", "31526-07a.html", "31526-09.html")
                .atStep(EMPTY_THE_CHEST)
                .open();
        quest.link(BROKEN_BOOKSHELF, "31526-06.html")
                .atStep(EMPTY_THE_CHEST)
                .run(click -> takeFromTheChest(click, LIDIAS_HAIRPIN, "31526-06.html"));
        quest.link(BROKEN_BOOKSHELF, "31526-08.html").atStep(EMPTY_THE_CHEST).run(click -> {
            click.player().tell(new SoundPlayed("ItemSound.itemdrop_armor_leather"));
            click.open("31526-08.html");
        });
        quest.link(BROKEN_BOOKSHELF, "31526-10.html").atStep(EMPTY_THE_CHEST).run(click -> {
            click.player().tell(new SoundPlayed("AmbSound.eg_drone_02"));
            click.open("31526-10.html");
        });
        quest.link(BROKEN_BOOKSHELF, "31526-11.html")
                .atStep(EMPTY_THE_CHEST)
                .run(click -> takeFromTheChest(click, LIDIAS_DIARY, "31526-11.html"));
        quest.talk(BROKEN_BOOKSHELF).atStep(RETURN_TO_INNOCENTIN).open("31526-13.html");
    }

    private void registerTheExamination(QuestRegistration quest) {
        quest.talk(HIGH_PRIEST_INNOCENTIN)
                .atStep(RETURN_TO_INNOCENTIN)
                .run(talk -> talk.open(hasRead(talk.progress()) ? "31328-15.html" : "31328-09.html"));
        quest.talk(HIGH_PRIEST_INNOCENTIN)
                .atStep(READ_THE_DIARY)
                .run(talk -> talk.open(hasRead(talk.progress()) ? "31328-15.html" : "31328-14.html"));
        quest.link(
                        HIGH_PRIEST_INNOCENTIN,
                        "31328-10.html",
                        "31328-11.html",
                        "31328-16.html",
                        "31328-17.html",
                        "31328-18.html")
                .atStep(RETURN_TO_INNOCENTIN, READ_THE_DIARY)
                .open();
        quest.link(HIGH_PRIEST_INNOCENTIN, "31328-12.html")
                .atStep(RETURN_TO_INNOCENTIN, READ_THE_DIARY)
                .run(click -> {
                    if (!hasRead(click.progress())) {
                        click.progress().advanceQuietlyTo(READ_THE_DIARY);
                        click.open("31328-12.html");
                    }
                });
        quest.link(HIGH_PRIEST_INNOCENTIN, "31328-13.html")
                .atStep(RETURN_TO_INNOCENTIN, READ_THE_DIARY)
                .run(click -> {
                    click.progress().set(SAID_TO_HAVE_READ, 1);
                    click.open("31328-13.html");
                });
        quest.link(HIGH_PRIEST_INNOCENTIN, "31328-19.html")
                .atStep(RETURN_TO_INNOCENTIN, READ_THE_DIARY)
                .run(click -> {
                    click.player().tell(new SoundPlayed("AmbSound.mt_creak_01"));
                    click.open("31328-19.html");
                });
        quest.link(HIGH_PRIEST_INNOCENTIN, "31328-20.html")
                .atStep(RETURN_TO_INNOCENTIN, READ_THE_DIARY)
                .run(click -> {
                    if (hasRead(click.progress())) {
                        click.progress().advanceQuietlyTo(GIVE_THE_DIARY_TO_THE_GHOST);
                        click.open("31328-20.html");
                    }
                });
        quest.link(HIGH_PRIEST_INNOCENTIN, "31328-21.html")
                .atStep(RETURN_TO_INNOCENTIN, READ_THE_DIARY)
                .run(click -> {
                    click.progress().advanceQuietlyTo(READ_THE_DIARY);
                    click.open("31328-21.html");
                });
        quest.talk(HIGH_PRIEST_INNOCENTIN).atStep(GIVE_THE_DIARY_TO_THE_GHOST).run(talk -> {
            quests.playMilestone(talk.player());
            talk.open("31328-22.html");
        });
    }

    private void registerTheGhost(QuestRegistration quest) {
        quest.talk(TOMBSTONE).atStep(GIVE_THE_DIARY_TO_THE_GHOST).open("31523-01.html");
        quest.link(TOMBSTONE, "31523-02.html")
                .atStep(GIVE_THE_DIARY_TO_THE_GHOST, DIG_AT_THE_TOMBSTONE)
                .run(this::callTheGhost);
        quest.talk(GHOST_OF_VON_HELLMANN).atStep(GIVE_THE_DIARY_TO_THE_GHOST).open("31524-01.html");
        quest.link(GHOST_OF_VON_HELLMANN, "31524-02.html")
                .atStep(GIVE_THE_DIARY_TO_THE_GHOST)
                .run(click -> {
                    click.player().tell(new SoundPlayed("ChrSound.MHFighter_cry"));
                    click.open("31524-02.html");
                });
        quest.link(GHOST_OF_VON_HELLMANN, "31524-03.html")
                .atStep(GIVE_THE_DIARY_TO_THE_GHOST)
                .open();
        quest.link(GHOST_OF_VON_HELLMANN, "31524-04.html")
                .atStep(GIVE_THE_DIARY_TO_THE_GHOST)
                .run(click -> {
                    items.takeAll(click.player(), LIDIAS_DIARY);
                    click.progress().advanceQuietlyTo(DIG_AT_THE_TOMBSTONE);
                    click.open("31524-04.html");
                });
        quest.talk(GHOST_OF_VON_HELLMANN).atStep(DIG_AT_THE_TOMBSTONE).open("31524-05.html");
        quest.talk(TOMBSTONE).atStep(DIG_AT_THE_TOMBSTONE).open("31523-04.html");
        quest.link(TOMBSTONE, "31523-06.html").atStep(DIG_AT_THE_TOMBSTONE).run(click -> {
            items.give(click.player(), SILVER_KEY, 1);
            click.progress().advanceQuietlyTo(TAKE_THE_KEY_TO_VIOLET);
            click.open("31523-06.html");
        });
        quest.talk(GHOST_OF_VON_HELLMANN).atStep(TAKE_THE_KEY_TO_VIOLET).open("31524-06.html");
        quest.talk(TOMBSTONE).atStep(TAKE_THE_KEY_TO_VIOLET).open("31523-05.html");
    }

    private static boolean isChestOpen(QuestProgress progress) {
        return progress.get(CHEST_OPENED) != 0;
    }

    private static boolean hasRead(QuestProgress progress) {
        return progress.get(SAID_TO_HAVE_READ) != 0;
    }

    private void begin(QuestClick click) {
        final Player player = click.player();
        if (!items.has(player, MAP_FOREST_OF_THE_DEAD)) {
            items.give(player, MAP_FOREST_OF_THE_DEAD, 1);
        }
        items.give(player, SILVER_KEY, 1);
        click.open("31328-03.htm");
    }

    private void lookAtTheChest(QuestTalk talk) {
        final Player player = talk.player();
        if (isChestOpen(talk.progress())) {
            if (items.has(player, LIDIAS_HAIRPIN)) {
                talk.open("31526-07.html");
            } else {
                talk.open(items.has(player, LIDIAS_DIARY) ? "31526-12.html" : "31526-03.html");
            }
        } else if (items.has(player, SILVER_KEY)) {
            talk.progress().advanceTo(EMPTY_THE_CHEST);
            talk.open("31526-01.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void takeFromTheChest(QuestClick click, int item, String page) {
        final Player player = click.player();
        if (!isChestOpen(click.progress())) {
            return;
        }

        if (!items.has(player, item)) {
            items.give(player, item, 1);
        }
        if (items.hasAll(player, LIDIAS_HAIRPIN, LIDIAS_DIARY)) {
            click.progress().advanceQuietlyTo(RETURN_TO_INNOCENTIN);
        }
        click.open(page);
    }

    private void callTheGhost(QuestClick click) {
        click.player().tell(new SoundPlayed("SkillSound5.horror_02"));
        final CalledNpc called = ghosts.of(click.npc());
        if (called.isThere()) {
            click.open("31523-03.html");
            return;
        }

        final Npc ghost = spawns.spawn(GHOST_OF_VON_HELLMANN, GHOST_SPAWN);
        called.set(ghost, click.player());
        timers.with(ghost).after(STAY_OF_THE_GHOST, () -> spawns.despawn(ghost));
        speech.say(ghost, NpcStringId.WHO_AWOKE_ME);
        click.open("31523-02.html");
    }

    private void openTheBox(QuestClick click) {
        final Player player = click.player();
        if (items.has(player, SILVER_KEY)) {
            items.give(player, SILVER_SPEAR, 1);
            items.takeAll(player, SILVER_KEY);
            player.tell(new SoundPlayed("ItemSound.itemdrop_weapon_spear"));
            click.progress().advanceQuietlyTo(TAKE_THE_SPEAR_TO_VIOLET);
            click.open("31530-02.html");
        }
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.has(player, SILVER_SPEAR)) {
            talk.open("31386-02.html");
            return;
        }

        items.rewardAdena(player, 350_000);
        quests.rewardExperience(player, 456_893, 42_112);
        talk.progress().finish();
        talk.open("31386-03.html");
    }

    private void hintAtTheNextQuest(QuestTalk talk) {
        final QuestProgress next = quests.of(talk.player(), Q00024_InhabitantsOfTheForestOfTheDead.class);
        if (next.isStarted() || next.isCompleted()) {
            talk.openNothingHere();
        } else {
            talk.open("31386-04.html");
        }
    }
}
