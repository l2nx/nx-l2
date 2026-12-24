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
package app.l2nx.highfive.scripts.quests.Q00196_SevenSignsSealOfTheEmperor;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.CalledNpc;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.quests.Q00195_SevenSignsSecretRitualOfThePriests.Q00195_SevenSignsSecretRitualOfThePriests;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * Seven Signs, Seal of the Emperor (196)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00196_SevenSignsSealOfTheEmperor implements Script {
    // NPCs
    private static final int IASON_HEINE = 30969;
    private static final int MERCHANT_OF_MAMMON = 32584;
    private static final int SHUNAIMAN = 32586;
    private static final int WOOD = 32593;
    private static final int COURT_MAGICIAN = 32598;

    // Items
    private static final int ELMOREDEN_HOLY_WATER = 13808;
    private static final int COURT_MAGICIANS_MAGIC_STAFF = 13809;
    private static final int SEAL_OF_BINDING = 13846;
    private static final int SACRED_SWORD_OF_EINHASAD = 15310;

    // Misc
    private static final int MIN_LEVEL = 79;
    private static final int SEALS = 4;
    private static final Location BESIDE_HEINE = new Location(109743, 219975, -3512);
    private static final Duration STAY_OF_THE_MERCHANT = Duration.ofMinutes(2);

    private static final int CALL_THE_MERCHANT = 1;
    private static final int RETURN_TO_HEINE = 2;
    private static final int FIND_THE_PROMISE = 3;
    private static final int ACTIVATE_THE_DEVICES = 4;
    private static final int REPORT_THE_CLUES = 5;
    private static final int MEET_WOOD = 6;

    private final CalledNpc merchant = new CalledNpc();

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Speech speech;
    private final Timers timers;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 196)
                .items(ELMOREDEN_HOLY_WATER, COURT_MAGICIANS_MAGIC_STAFF, SEAL_OF_BINDING, SACRED_SWORD_OF_EINHASAD);

        registerHeine(quest);

        on.npc(MERCHANT_OF_MAMMON).firstTalk("32584.htm");
        quest.talk(MERCHANT_OF_MAMMON)
                .atStep(CALL_THE_MERCHANT)
                .run(talk -> talk.open(merchant.isCalledBy(talk.player()) ? "32584-01.html" : "32584-06.html"));
        for (String page : new String[] {"32584-02.html", "32584-03.html", "32584-04.html"}) {
            quest.link(MERCHANT_OF_MAMMON, page)
                    .atStep(CALL_THE_MERCHANT)
                    .run(click -> click.open(merchant.isCalledBy(click.player()) ? page : "32584-06.html"));
        }
        quest.link(MERCHANT_OF_MAMMON, "32584-05.html")
                .atStep(CALL_THE_MERCHANT)
                .run(this::hearTheMerchantOut);

        registerShunaiman(quest);

        quest.talk(COURT_MAGICIAN)
                .atStep(FIND_THE_PROMISE, ACTIVATE_THE_DEVICES)
                .run(this::lookAtTheMagician);
        quest.link(COURT_MAGICIAN, "32598-02.html")
                .atStep(FIND_THE_PROMISE, ACTIVATE_THE_DEVICES)
                .run(this::takeTheStaff);

        quest.talk(WOOD).atStep(MEET_WOOD).open("32593-01.html");
        quest.link(WOOD, "finish").atStep(MEET_WOOD).run(this::reward);
    }

    private void registerHeine(QuestRegistration quest) {
        quest.start(IASON_HEINE)
                .requires(
                        player -> (player.getLevel() >= MIN_LEVEL)
                                && quests.of(player, Q00195_SevenSignsSecretRitualOfThePriests.class)
                                        .isCompleted(),
                        "30969-08.html")
                .offer("30969-01.htm")
                .pages("30969-02.htm", "30969-03.htm", "30969-04.htm")
                .accept("30969-05.html");
        quest.talk(IASON_HEINE).atStep(CALL_THE_MERCHANT).open("30969-09.html");
        quest.link(IASON_HEINE, "ssq_mammon").atStep(CALL_THE_MERCHANT).run(this::callTheMerchant);
        quest.talk(IASON_HEINE).atStep(RETURN_TO_HEINE).run(talk -> {
            talk.progress().advanceTo(FIND_THE_PROMISE);
            talk.open("30969-10.html");
        });
        quest.talk(IASON_HEINE).atStep(FIND_THE_PROMISE, ACTIVATE_THE_DEVICES).open("30969-11.html");
        quest.talk(IASON_HEINE).atStep(REPORT_THE_CLUES).open("30969-12.html");
        quest.link(IASON_HEINE, "30969-13.html").atStep(REPORT_THE_CLUES).open();
        quest.link(IASON_HEINE, "30969-14.html").atStep(REPORT_THE_CLUES).run(click -> {
            click.progress().advanceTo(MEET_WOOD);
            click.open("30969-14.html");
        });
        quest.talk(IASON_HEINE).atStep(MEET_WOOD).open("30969-15.html");
    }

    private void registerShunaiman(QuestRegistration quest) {
        quest.talk(SHUNAIMAN).atStep(FIND_THE_PROMISE).open("32586-01.html");
        quest.link(SHUNAIMAN, "32586-02.html", "32586-03.html", "32586-04.html", "32586-05.html", "32586-06.html")
                .atStep(FIND_THE_PROMISE)
                .open();
        quest.link(SHUNAIMAN, "32586-07.html").atStep(FIND_THE_PROMISE).run(click -> {
            items.give(click.player(), ELMOREDEN_HOLY_WATER, 1);
            items.give(click.player(), SACRED_SWORD_OF_EINHASAD, 1);
            click.progress().advanceTo(ACTIVATE_THE_DEVICES);
            tellHowToUseTheGifts(click.player());
            click.open("32586-07.html");
        });
        quest.talk(SHUNAIMAN).atStep(ACTIVATE_THE_DEVICES).run(this::askForTheSeals);
        for (String page : new String[] {"32586-11.html", "32586-12.html", "32586-13.html"}) {
            quest.link(SHUNAIMAN, page).atStep(ACTIVATE_THE_DEVICES).run(click -> {
                if (hasTheSeals(click.player())) {
                    click.open(page);
                }
            });
        }
        quest.link(SHUNAIMAN, "32586-14.html").atStep(ACTIVATE_THE_DEVICES).run(this::handOverTheSeals);
        quest.talk(SHUNAIMAN).atStep(REPORT_THE_CLUES).open("32586-15.html");
    }

    private void callTheMerchant(QuestClick click) {
        if (merchant.isThere()) {
            click.open("30969-07.html");
            return;
        }

        final Player player = click.player();
        final int playerId = player.getObjectId();
        final Npc npc = spawns.spawn(MERCHANT_OF_MAMMON, BESIDE_HEINE);
        merchant.set(npc, player);
        speech.say(npc, NpcStringId.WHO_DARES_SUMMON_THE_MERCHANT_OF_MAMMON);

        final TimerScope untilHeLeaves = timers.with(npc);
        untilHeLeaves.after(STAY_OF_THE_MERCHANT, () -> {
            speech.say(npc, NpcStringId.THE_ANCIENT_PROMISE_TO_THE_EMPEROR_HAS_BEEN_FULFILLED);
            spawns.despawn(npc);
        });
        untilHeLeaves.every(Duration.ofSeconds(1), () -> {
            // Who has come back is another object.
            if (World.getPlayer(playerId) != player) {
                spawns.despawn(npc);
            }
        });
        click.open("30969-06.html");
    }

    private void hearTheMerchantOut(QuestClick click) {
        if (!merchant.isCalledBy(click.player())) {
            click.open("32584-06.html");
            return;
        }

        click.progress().advanceTo(RETURN_TO_HEINE);
        click.open("32584-05.html");
        spawns.despawn(click.npc());
    }

    private void askForTheSeals(QuestTalk talk) {
        final Player player = talk.player();
        if (hasTheSeals(player)) {
            talk.open("32586-10.html");
            return;
        }

        final boolean lostTheWater = giveIfMissing(player, ELMOREDEN_HOLY_WATER);
        final boolean lostTheSword = giveIfMissing(player, SACRED_SWORD_OF_EINHASAD);
        tellHowToUseTheGifts(player);
        talk.open(lostTheWater || lostTheSword ? "32586-09.html" : "32586-08.html");
    }

    /** @return whether the player had none */
    private boolean giveIfMissing(Player player, int item) {
        if (items.has(player, item)) {
            return false;
        }

        items.give(player, item, 1);
        return true;
    }

    private static void tellHowToUseTheGifts(Player player) {
        player.tell(MessageKey.BY_USING_THE_SKILL_OF_EINHASAD_S_HOLY_SWORD_DEFEAT_THE_EVIL_LILIMS);
        player.tell(MessageKey.BY_USING_THE_HOLY_WATER_OF_EINHASAD_OPEN_THE_DOOR_POSSESSED_BY_THE_CURSE_OF_FLAMES);
    }

    private boolean hasTheSeals(Player player) {
        return items.count(player, SEAL_OF_BINDING) >= SEALS;
    }

    private void handOverTheSeals(QuestClick click) {
        if (hasTheSeals(click.player())) {
            items.takeAll(
                    click.player(),
                    ELMOREDEN_HOLY_WATER,
                    COURT_MAGICIANS_MAGIC_STAFF,
                    SEAL_OF_BINDING,
                    SACRED_SWORD_OF_EINHASAD);
            click.progress().advanceTo(REPORT_THE_CLUES);
            click.open("32586-14.html");
        }
    }

    private void lookAtTheMagician(QuestTalk talk) {
        talk.player()
                .tell(
                        MessageKey
                                .BY_USING_THE_COURT_MAGICIAN_S_MAGIC_STAFF_OPEN_THE_DOOR_ON_WHICH_THE_MAGICIAN_S_BARRIER_IS_PLACED);
        talk.open(items.has(talk.player(), COURT_MAGICIANS_MAGIC_STAFF) ? "32598-03.html" : "32598-01.html");
    }

    private void takeTheStaff(QuestClick click) {
        click.open(giveIfMissing(click.player(), COURT_MAGICIANS_MAGIC_STAFF) ? "32598-02.html" : "32598-03.html");
    }

    private void reward(QuestClick click) {
        if (click.player().getLevel() < MIN_LEVEL) {
            click.open("level_check.html");
            return;
        }

        quests.rewardExperience(click.player(), 52_518_015, 5_817_677);
        click.progress().finish();
        click.open("32593-02.html");
    }
}
