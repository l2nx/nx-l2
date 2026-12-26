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
package app.l2nx.highfive.scripts.quests.Q00024_InhabitantsOfTheForestOfTheDead;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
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
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Sight;
import app.l2nx.highfive.scripts.quests.Q00023_LidiasHeart.Q00023_LidiasHeart;
import app.l2nx.highfive.scripts.quests.Q00025_HidingBehindTheTruth.Q00025_HidingBehindTheTruth;
import lombok.RequiredArgsConstructor;

/**
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00024_InhabitantsOfTheForestOfTheDead implements Script {
    private static final int DORIAN = 31389;
    private static final int VAMPIRE_DORIAN = 25332;
    private static final int MYSTERIOUS_WIZARD = 31522;
    private static final int TOMBSTONE = 31531;
    private static final int LIDIA_MAID = 31532;

    private static final int LIDIA_LETTER = 7065;
    private static final int LIDIA_HAIRPIN = 7148;
    private static final int SUSPICIOUS_TOTEM_DOLL = 7151;
    private static final int FLOWER_BOUQUET = 7152;
    private static final int SILVER_CROSS_OF_EINHASAD = 7153;
    private static final int BROKEN_SILVER_CROSS_OF_EINHASAD = 7154;
    private static final int TOTEM = 7156;

    // @formatter:off
    private static final int[] MOBS = {21557, 21558, 21560, 21563, 21564, 21565, 21566, 21567};
    // @formatter:on

    private static final int MIN_LEVEL = 65;
    private static final double DOLL_CHANCE = 0.1;

    private static final int LAY_THE_FLOWERS = 1;
    private static final int RETURN_TO_DORIAN = 2;
    private static final int WATCH_THE_NIGHT = 3;
    private static final int TELL_DORIAN = 4;
    private static final int MEET_THE_MAID = 5;
    private static final int READ_THE_LETTER = 6;
    private static final int ASK_FOR_THE_HAIRPIN = 7;
    private static final int RETURN_THE_HAIRPIN = 8;
    private static final int HUNT_FOR_A_DOLL = 9;
    private static final int SHOW_THE_DOLL = 10;
    private static final int CONFRONT_THE_WIZARD = 11;

    private static final QuestCounter ROSE_NAMED = QuestCounter.named("roseNamed");
    private static final QuestCounter TALK_WITH_THE_MAID = QuestCounter.named("talkWithTheMaid");
    private static final int HAIRPIN_RETURNED = 1;
    private static final int ASKED_ABOUT_THE_NAME = 2;
    private static final int MYSTIC_NAMED = 3;
    private static final QuestCounter DOLL_SHOWN = QuestCounter.named("dollShown");
    private static final QuestCounter WIZARD_ACCUSED = QuestCounter.named("wizardAccused");

    private final Quests quests;
    private final Items items;
    private final Speech speech;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 24)
                .items(
                        LIDIA_LETTER,
                        LIDIA_HAIRPIN,
                        SUSPICIOUS_TOTEM_DOLL,
                        FLOWER_BOUQUET,
                        SILVER_CROSS_OF_EINHASAD,
                        BROKEN_SILVER_CROSS_OF_EINHASAD);

        quest.start(DORIAN)
                .offer("31389-01.htm")
                .requires(click -> mayBegin(click.player()), "31389-02.htm")
                .accept("31389-02.htm", click -> {
                    items.give(click.player(), FLOWER_BOUQUET, 1);
                    click.open("31389-03.htm");
                });
        registerTheFlowers(quest);
        registerTheVampires(on, quest);
        registerTheMaid(quest);
        registerTheWizard(quest);
    }

    private void registerTheFlowers(QuestRegistration quest) {
        quest.giveAgain(items, DORIAN, FLOWER_BOUQUET, LAY_THE_FLOWERS);
        quest.talk(DORIAN).atStep(LAY_THE_FLOWERS).open("31389-04.html");
        quest.talk(TOMBSTONE).atStep(LAY_THE_FLOWERS).run(talk -> {
            talk.player().tell(QuestSound.AMDSOUND_WIND_LOOT.getEvent());
            talk.open("31531-01.html");
        });
        quest.link(TOMBSTONE, "31531-02.html").atStep(LAY_THE_FLOWERS).run(click -> {
            if (!items.has(click.player(), FLOWER_BOUQUET)) {
                click.openNothingHere();
                return;
            }
            items.takeAll(click.player(), FLOWER_BOUQUET);
            click.progress().advanceTo(RETURN_TO_DORIAN);
            click.open("31531-02.html");
        });
        quest.talk(TOMBSTONE).atStep(RETURN_TO_DORIAN).open("31531-03.html");

        quest.talk(DORIAN)
                .atStep(RETURN_TO_DORIAN)
                .run(talk -> talk.open(talk.progress().get(ROSE_NAMED) == 0 ? "31389-05.html" : "31389-09.html"));
        quest.link(DORIAN, "31389-08.html").atStep(RETURN_TO_DORIAN).run(click -> {
            click.progress().set(ROSE_NAMED, 1);
            click.open("31389-08.html");
        });
        quest.link(DORIAN, "31389-06.html", "31389-07.html", "31389-10.html", "31389-11.html", "31389-12.html")
                .atStep(RETURN_TO_DORIAN)
                .open();
        quest.link(DORIAN, "31389-13.html").atStep(RETURN_TO_DORIAN).run(click -> {
            items.give(click.player(), SILVER_CROSS_OF_EINHASAD, 1);
            click.progress().advanceTo(WATCH_THE_NIGHT);
            click.open("31389-13.html");
        });
    }

    private void registerTheVampires(ScriptRegistration on, QuestRegistration quest) {
        quest.talk(DORIAN).atStep(WATCH_THE_NIGHT).open("31389-14.html");
        on.npc(VAMPIRE_DORIAN).sees(this::breakTheCross);
        quest.talk(DORIAN).atStep(TELL_DORIAN).open("31389-15.html");
        quest.link(DORIAN, "31389-16.html", "31389-17.html").atStep(TELL_DORIAN).open();
        quest.link(DORIAN, "31389-18.html").atStep(TELL_DORIAN).run(click -> {
            click.player().tell(QuestSound.INTERFACESOUND_CHARSTAT_OPEN.getEvent());
            click.open("31389-18.html");
        });
        quest.link(DORIAN, "31389-19.html").atStep(TELL_DORIAN).run(click -> {
            // Not required: a player who has lost the broken cross cannot get another one.
            items.takeAll(click.player(), BROKEN_SILVER_CROSS_OF_EINHASAD);
            click.progress().advanceTo(MEET_THE_MAID);
            click.open("31389-19.html");
        });
        quest.talk(DORIAN).atStep(MEET_THE_MAID).open("31389-20.html");
        quest.talk(DORIAN).atStep(READ_THE_LETTER, RETURN_THE_HAIRPIN).open("31389-22.html");
        quest.talk(DORIAN).atStep(ASK_FOR_THE_HAIRPIN).run(talk -> {
            items.give(talk.player(), LIDIA_HAIRPIN, 1);
            talk.progress().advanceTo(RETURN_THE_HAIRPIN);
            talk.open("31389-21.html");
        });
        quest.giveAgain(
                items,
                DORIAN,
                LIDIA_HAIRPIN,
                progress -> progress.get(TALK_WITH_THE_MAID) < HAIRPIN_RETURNED,
                RETURN_THE_HAIRPIN);
    }

    private void registerTheMaid(QuestRegistration quest) {
        quest.talk(LIDIA_MAID).atStep(MEET_THE_MAID).open("31532-01.html");
        quest.link(LIDIA_MAID, "31532-02.html", "31532-03.html")
                .atStep(MEET_THE_MAID)
                .open();
        quest.link(LIDIA_MAID, "31532-04.html").atStep(MEET_THE_MAID).run(click -> {
            items.give(click.player(), LIDIA_LETTER, 1);
            click.progress().advanceTo(READ_THE_LETTER);
            click.open("31532-04.html");
        });
        quest.talk(LIDIA_MAID).atStep(READ_THE_LETTER).open("31532-05.html");
        quest.talk(LIDIA_MAID).atStep(ASK_FOR_THE_HAIRPIN).open("31532-07a.html");
        quest.link(LIDIA_MAID, "31532-07.html")
                .atStep(READ_THE_LETTER, ASK_FOR_THE_HAIRPIN, RETURN_THE_HAIRPIN)
                .run(this::showTheHairpin);

        quest.talk(LIDIA_MAID).atStep(RETURN_THE_HAIRPIN).run(this::goOnWithTheMaid);
        quest.link(
                        LIDIA_MAID,
                        "31532-09.html",
                        "31532-12.html",
                        "31532-13.html",
                        "31532-15.html",
                        "31532-16.html",
                        "31532-17.html",
                        "31532-18.html")
                .atStep(RETURN_THE_HAIRPIN)
                .open();
        quest.link(LIDIA_MAID, "31532-10.html")
                .atStep(RETURN_THE_HAIRPIN)
                .run(click -> goOnWithTheMaid(click, ASKED_ABOUT_THE_NAME, "31532-10.html"));
        quest.link(LIDIA_MAID, "31532-14.html")
                .atStep(RETURN_THE_HAIRPIN)
                .run(click -> goOnWithTheMaid(click, MYSTIC_NAMED, "31532-14.html"));
        quest.link(LIDIA_MAID, "31532-19.html").atStep(RETURN_THE_HAIRPIN).run(click -> {
            if (click.progress().get(TALK_WITH_THE_MAID) == MYSTIC_NAMED) {
                click.progress().advanceTo(HUNT_FOR_A_DOLL);
                click.open("31532-19.html");
            }
        });
        quest.talk(LIDIA_MAID).atStep(HUNT_FOR_A_DOLL, SHOW_THE_DOLL).open("31532-20.html");
    }

    private void registerTheWizard(QuestRegistration quest) {
        // SHOW_THE_DOLL too: a doll lost before the wizard saw it is hunted again.
        quest.kill(MOBS).atStep(HUNT_FOR_A_DOLL, SHOW_THE_DOLL).byKiller().run(this::findADoll);

        quest.talk(MYSTERIOUS_WIZARD)
                .atStep(SHOW_THE_DOLL)
                .run(talk -> talk.open(talk.progress().get(DOLL_SHOWN) == 0 ? "31522-01.html" : "31522-04.html"));
        quest.link(MYSTERIOUS_WIZARD, "31522-02.html", "31522-05.html", "31522-06.html", "31522-07.html")
                .atStep(SHOW_THE_DOLL)
                .open();
        quest.link(MYSTERIOUS_WIZARD, "31522-03.html").atStep(SHOW_THE_DOLL).run(click -> {
            if (items.take(click.player(), SUSPICIOUS_TOTEM_DOLL, 1)) {
                click.progress().set(DOLL_SHOWN, 1);
                click.open("31522-03.html");
            } else {
                click.openNothingHere();
            }
        });
        quest.link(MYSTERIOUS_WIZARD, "31522-08.html").atStep(SHOW_THE_DOLL).run(click -> {
            if (click.progress().get(DOLL_SHOWN) != 0) {
                click.progress().advanceTo(CONFRONT_THE_WIZARD);
                click.open("31522-08.html");
            }
        });

        quest.talk(MYSTERIOUS_WIZARD)
                .atStep(CONFRONT_THE_WIZARD)
                .run(talk -> talk.open(talk.progress().get(WIZARD_ACCUSED) == 0 ? "31522-09.html" : "31522-18.html"));
        quest.link(
                        MYSTERIOUS_WIZARD,
                        "31522-10.html",
                        "31522-11.html",
                        "31522-12.html",
                        "31522-13.html",
                        "31522-14.html",
                        "31522-15.html",
                        "31522-16.html",
                        "31522-19.html",
                        "31522-20.html")
                .atStep(CONFRONT_THE_WIZARD)
                .open();
        quest.link(MYSTERIOUS_WIZARD, "31522-17.html")
                .atStep(CONFRONT_THE_WIZARD)
                .run(click -> {
                    click.progress().set(WIZARD_ACCUSED, 1);
                    click.open("31522-17.html");
                });
        quest.link(MYSTERIOUS_WIZARD, "31522-21.html")
                .atStep(CONFRONT_THE_WIZARD)
                .run(this::reward);
        quest.talkAfterwards(MYSTERIOUS_WIZARD).run(this::hintAtTheNextQuest);
    }

    private boolean mayBegin(Player player) {
        return (player.getLevel() >= MIN_LEVEL)
                && quests.of(player, Q00023_LidiasHeart.class).isCompleted();
    }

    private void breakTheCross(Sight sight) {
        // Not sight.player(), which names the owner of a summon too.
        if (!(sight.seen() instanceof Player player)) {
            return;
        }

        final QuestProgress progress = quests.of(player, getClass());
        if (progress.isAtStep(WATCH_THE_NIGHT)) {
            items.takeAll(player, SILVER_CROSS_OF_EINHASAD);
            items.give(player, BROKEN_SILVER_CROSS_OF_EINHASAD, 1);
            progress.advanceTo(TELL_DORIAN);
            speech.say(sight.npc(), NpcStringId.THAT_SIGN);
        }
    }

    private void showTheHairpin(QuestClick click) {
        final Player player = click.player();
        if (!click.progress().isAtStep(RETURN_THE_HAIRPIN)) {
            if (click.progress().isAtStep(READ_THE_LETTER)) {
                click.progress().advanceTo(ASK_FOR_THE_HAIRPIN);
            }
            click.open("31532-07.html");
        } else if (items.has(player, LIDIA_HAIRPIN)) {
            items.takeAll(player, LIDIA_HAIRPIN, LIDIA_LETTER);
            click.progress().set(TALK_WITH_THE_MAID, HAIRPIN_RETURNED);
            click.open("31532-06.html");
        } else {
            click.openNothingHere();
        }
    }

    private void goOnWithTheMaid(QuestTalk talk) {
        talk.open(
                switch (talk.progress().get(TALK_WITH_THE_MAID)) {
                    case HAIRPIN_RETURNED -> "31532-08.html";
                    case ASKED_ABOUT_THE_NAME -> "31532-11.html";
                    case MYSTIC_NAMED -> "31532-15.html";
                    default -> "31532-07a.html";
                });
    }

    private static void goOnWithTheMaid(QuestClick click, int reached, String page) {
        if (click.progress().get(TALK_WITH_THE_MAID) >= HAIRPIN_RETURNED) {
            click.progress().set(TALK_WITH_THE_MAID, reached);
            click.open(page);
        }
    }

    private void findADoll(QuestKill kill) {
        if ((kill.progress().get(DOLL_SHOWN) == 0)
                && items.collect(kill.player(), kill.npc(), SUSPICIOUS_TOTEM_DOLL, 1, 1, DOLL_CHANCE)
                && kill.progress().isAtStep(HUNT_FOR_A_DOLL)) {
            kill.progress().advanceQuietlyTo(SHOW_THE_DOLL);
        }
    }

    private void reward(QuestClick click) {
        final Player player = click.player();
        items.give(player, TOTEM, 1);
        quests.rewardExperience(player, 242_105, 22_529);
        click.progress().finish();
        click.open("31522-21.html");
    }

    private void hintAtTheNextQuest(QuestTalk talk) {
        if (quests.of(talk.player(), Q00025_HidingBehindTheTruth.class).isStarted()) {
            talk.openNothingHere();
        } else {
            talk.open("31522-22.html");
        }
    }
}
