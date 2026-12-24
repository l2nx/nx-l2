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
package app.l2nx.highfive.scripts.quests.Q00364_JovialAccordion;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.stream.IntStream;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Jovial Accordion (364)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00364_JovialAccordion implements Script {
    // NPCs
    private static final int SABRIN = 30060;
    private static final int XABER = 30075;
    private static final int SWAN = 30957;
    private static final int BARBADO = 30959;
    private static final int BEER_CHEST = 30960;
    private static final int CLOTH_CHEST = 30961;

    // Items
    private static final int STOLEN_BLACK_BEER = 4321;
    private static final int STOLEN_EVENT_CLOTHES = 4322;
    private static final int CLOTHES_CHEST_KEY = 4323;
    private static final int BEER_CHEST_KEY = 4324;
    private static final int THEME_OF_THE_FEAST = 4421;

    // Misc
    private static final int MIN_LEVEL = 15;

    private static final int PERSUADE_SWAN = 1;
    private static final int RUN_SWANS_ERRAND = 2;
    private static final int TELL_THE_CONSENT = 3;

    private static final QuestCounter DELIVERED = QuestCounter.named("delivered");

    private static final Chest BEER = Chest.builder()
            .npc(BEER_CHEST)
            .link("OPEN_CHEST")
            .key(BEER_CHEST_KEY)
            .content(STOLEN_BLACK_BEER)
            .build();
    private static final Chest CLOTHES = Chest.builder()
            .npc(CLOTH_CHEST)
            .link("OPEN_CLOTH_CHEST")
            .key(CLOTHES_CHEST_KEY)
            .content(STOLEN_EVENT_CLOTHES)
            .build();

    @Builder(toBuilder = true)
    private record Chest(int npc, String link, int key, int content) {
        String page(String ending) {
            return npc + ending;
        }
    }

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 364)
                .items(STOLEN_BLACK_BEER, STOLEN_EVENT_CLOTHES, CLOTHES_CHEST_KEY, BEER_CHEST_KEY);

        quest.start(BARBADO)
                .offer("30959-01.htm")
                .requires(click -> click.player().getLevel() >= MIN_LEVEL, "30959-03.htm")
                .accept("START", click -> click.open("30959-02.htm"));
        quest.talk(BARBADO).atStep(PERSUADE_SWAN, RUN_SWANS_ERRAND).open("30959-04.html");
        quest.talk(BARBADO).atStep(TELL_THE_CONSENT).run(talk -> {
            items.reward(talk.player(), THEME_OF_THE_FEAST, 1);
            talk.progress().finishRepeatable();
            talk.open("30959-05.html");
        });

        quest.talk(SWAN).atStep(PERSUADE_SWAN).open("30957-01.html");
        quest.link(SWAN, "30957-02.html").atStep(PERSUADE_SWAN).run(click -> {
            items.give(click.player(), CLOTHES_CHEST_KEY, 1);
            items.give(click.player(), BEER_CHEST_KEY, 1);
            click.progress().advanceTo(RUN_SWANS_ERRAND);
            click.open("30957-02.html");
        });
        quest.talk(SWAN).atStep(RUN_SWANS_ERRAND).run(this::reportToSwan);
        quest.talk(SWAN).atStep(TELL_THE_CONSENT).open("30957-07.html");

        chest(quest, BEER);
        chest(quest, CLOTHES);
        quest.talk(SABRIN)
                .atAnyStep()
                .run(talk -> talk.open(deliver(talk, STOLEN_BLACK_BEER) ? "30060-01.html" : "30060-02.html"));
        quest.talk(XABER)
                .atAnyStep()
                .run(talk -> talk.open(deliver(talk, STOLEN_EVENT_CLOTHES) ? "30075-01.html" : "30075-02.html"));
    }

    private void chest(QuestRegistration quest, Chest chest) {
        quest.talk(chest.npc()).atAnyStep().open(chest.page("-01.html"));
        quest.link(chest.npc(), chest.link()).atAnyStep().run(click -> open(click, chest));
    }

    private void open(QuestClick click, Chest chest) {
        final Player player = click.player();
        if (!items.has(player, chest.key())) {
            click.open(chest.page("-04.html"));
            return;
        }

        final boolean opened = ClockBridge.random().nextBoolean();
        if (opened) {
            items.give(player, chest.content(), 1);
        }
        items.takeAll(player, chest.key());
        click.open(chest.page(opened ? "-02.html" : "-03.html"));
    }

    /** @return whether the goods changed hands now */
    private boolean deliver(QuestTalk talk, int goods) {
        if (!items.has(talk.player(), goods)) {
            return false;
        }

        items.takeAll(talk.player(), goods);
        talk.progress().set(DELIVERED, talk.progress().get(DELIVERED) + 1);
        return true;
    }

    private void reportToSwan(QuestTalk talk) {
        final Player player = talk.player();
        final QuestProgress progress = talk.progress();
        if (IntStream.of(BEER_CHEST_KEY, CLOTHES_CHEST_KEY, STOLEN_BLACK_BEER, STOLEN_EVENT_CLOTHES)
                .anyMatch(item -> items.has(player, item))) {
            talk.open("30957-03.html");
            return;
        }

        switch (progress.get(DELIVERED)) {
            case 0 -> {
                player.tell(new SoundPlayed("ItemSound.quest_giveup"));
                progress.finishRepeatable();
                talk.open("30957-06.html");
            }
            case 1 -> {
                progress.advanceTo(TELL_THE_CONSENT);
                talk.open("30957-04.html");
            }
            default -> {
                progress.advanceTo(TELL_THE_CONSENT);
                items.rewardAdena(player, 100);
                talk.open("30957-05.html");
            }
        }
    }
}
