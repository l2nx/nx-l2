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
package app.l2nx.highfive.scripts.quests.Q00638_SeekersOfTheHolyGrail;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Seekers Of The Holy Grail (638)
 * @author netvirus
 */
@RequiredArgsConstructor
public final class Q00638_SeekersOfTheHolyGrail implements Script {
    // NPC
    private static final int INNOCENTIN = 31328;

    // Items
    private static final int TOTEM = 8068;
    private static final int ANTEROOM_KEY = 8273;
    private static final int CHAPEL_KEY = 8274;
    private static final int KEY_OF_DARKNESS = 8275;

    // Rewards
    private static final int SCROLL_ENCHANT_W_S = 959;
    private static final int SCROLL_ENCHANT_A_S = 960;
    private static final int ADENA = 3576000;

    // Misc
    private static final int MIN_LEVEL = 73;
    private static final int REQUIRED_TOTEM_COUNT = 2000;
    private static final int PERCENT_OF_A_SCROLL = 80;
    private static final int NO_LIMIT = 0;

    @Builder(toBuilder = true)
    private record Key(int itemId, int count, int percent) {}

    // Keys, which fall together with a totem.
    private static final Map<Integer, Key> KEYS = Map.of(
            22143, Key.builder().itemId(CHAPEL_KEY).count(1).percent(100).build(), // Triol's Believer
            22146, Key.builder().itemId(KEY_OF_DARKNESS).count(1).percent(10).build(), // Triol's Priest
            22149, Key.builder().itemId(ANTEROOM_KEY).count(6).percent(100).build(), // Ritual Offering
            22151, Key.builder().itemId(KEY_OF_DARKNESS).count(1).percent(10).build()); // Triol's Priest

    // Monsters
    private static final Map<Integer, Double> CHANCES_OF_A_TOTEM = Map.ofEntries(
            Map.entry(22136, 0.55), // Gatekeeper Zombie
            Map.entry(22137, 0.06), // Penance Guard
            Map.entry(22138, 0.06), // Chapel Guard
            Map.entry(22139, 0.54), // Old Aristocrat's Soldier
            Map.entry(22140, 0.54), // Zombie Worker
            Map.entry(22141, 0.55), // Forgotten Victim
            Map.entry(22142, 0.54), // Triol's Layperson
            Map.entry(22143, 0.62), // Triol's Believer
            Map.entry(22144, 0.54), // Resurrected Temple Knight
            Map.entry(22145, 0.53), // Ritual Sacrifice
            Map.entry(22146, 0.54), // Triol's Priest
            Map.entry(22147, 0.55), // Ritual Offering
            Map.entry(22148, 0.45), // Triol's Believer
            Map.entry(22149, 0.54), // Ritual Offering
            Map.entry(22150, 0.46), // Triol's Believer
            Map.entry(22151, 0.62), // Triol's Priest
            Map.entry(22152, 0.55), // Temple Guard
            Map.entry(22153, 0.54), // Temple Guard Captain
            Map.entry(22154, 0.53), // Ritual Sacrifice
            Map.entry(22155, 0.75), // Triol's High Priest
            Map.entry(22156, 0.67), // Triol's Priest
            Map.entry(22157, 0.66), // Triol's Priest
            Map.entry(22158, 0.67), // Triol's Believer
            Map.entry(22159, 0.75), // Triol's High Priest
            Map.entry(22160, 0.67), // Triol's Priest
            Map.entry(22161, 0.78), // Ritual Sacrifice
            Map.entry(22162, 0.67), // Triol's Believer
            Map.entry(22163, 0.87), // Triol's High Priest
            Map.entry(22164, 0.67), // Triol's Believer
            Map.entry(22165, 0.66), // Triol's Priest
            Map.entry(22166, 0.66), // Triol's Believer
            Map.entry(22167, 0.75), // Triol's High Priest
            Map.entry(22168, 0.66), // Triol's Priest
            Map.entry(22169, 0.78), // Ritual Sacrifice
            Map.entry(22170, 0.67), // Triol's Believer
            Map.entry(22171, 0.87), // Triol's High Priest
            Map.entry(22172, 0.78), // Ritual Sacrifice
            Map.entry(22173, 0.66), // Triol's Priest
            Map.entry(22174, 0.67), // Triol's Priest
            Map.entry(22175, 0.03), // Andreas' Captain of the Royal Guard
            Map.entry(22176, 0.03), // Andreas' Royal Guards
            Map.entry(22188, 0.03), // Andreas' Captain of the Royal Guard
            Map.entry(22189, 0.03), // Andreas' Royal Guards
            Map.entry(22190, 0.03), // Ritual Sacrifice
            Map.entry(22191, 0.03), // Andreas' Captain of the Royal Guard
            Map.entry(22192, 0.03), // Andreas' Royal Guards
            Map.entry(22193, 0.03), // Andreas' Royal Guards
            Map.entry(22194, 0.03), // Penance Guard
            Map.entry(22195, 0.03)); // Ritual Sacrifice

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 638).items(TOTEM);

        quest.start(INNOCENTIN)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31328-02.htm")
                .offer("31328-01.htm")
                .accept("31328-03.htm");
        quest.talk(INNOCENTIN).atAnyStep().run(this::report);
        quest.link(INNOCENTIN, "31328-06.html").atAnyStep().open();
        quest.link(INNOCENTIN, "reward").atAnyStep().run(this::reward);
        quest.link(INNOCENTIN, "31328-09.html").atAnyStep().run(this::quit);

        CHANCES_OF_A_TOTEM.forEach((monster, chance) ->
                quest.kill(monster).atAnyStep().byRandomMember().run(kill -> collect(kill, chance)));
    }

    private void collect(QuestKill kill, double chance) {
        if (!items.collect(kill.player(), kill.npc(), TOTEM, 1, NO_LIMIT, chance)) {
            return;
        }

        final Key key = KEYS.get(kill.npc().getId());
        if ((key != null) && (ClockBridge.random().nextInt(100) < key.percent())) {
            items.give(kill.player(), key.itemId(), key.count());
        }
    }

    private void report(QuestTalk talk) {
        talk.open(items.count(talk.player(), TOTEM) >= REQUIRED_TOTEM_COUNT ? "31328-04.html" : "31328-05.html");
    }

    private void reward(QuestClick click) {
        if (items.count(click.player(), TOTEM) < REQUIRED_TOTEM_COUNT) {
            return;
        }

        if (ClockBridge.random().nextInt(100) < PERCENT_OF_A_SCROLL) {
            final int scroll = ClockBridge.random().nextBoolean() ? SCROLL_ENCHANT_A_S : SCROLL_ENCHANT_W_S;
            items.give(click.player(), scroll, 1);
            click.open("31328-07.html");
        } else {
            items.rewardAdena(click.player(), ADENA);
            click.open("31328-08.html");
        }
        items.take(click.player(), TOTEM, REQUIRED_TOTEM_COUNT);
    }

    private void quit(QuestClick click) {
        click.progress().finishRepeatable();
        click.open("31328-09.html");
    }
}
