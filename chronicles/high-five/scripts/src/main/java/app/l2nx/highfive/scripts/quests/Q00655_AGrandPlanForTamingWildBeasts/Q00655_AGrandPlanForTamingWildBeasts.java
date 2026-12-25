/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.scripts.quests.Q00655_AGrandPlanForTamingWildBeasts;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.CHSiegeManager;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.util.LocationUtil;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * @author LordWinter
 */
@RequiredArgsConstructor
public final class Q00655_AGrandPlanForTamingWildBeasts implements Script {
    private static final int MESSENGER = 35627;

    private static final int CRYSTAL_OF_PURITY = 8084;
    private static final int TRAINER_LICENSE = 8293;

    // Steps
    private static final int RAISE_BEASTS = 1;
    private static final int SHOW_THE_CRYSTALS = 2;

    // Misc
    private static final int BEAST_STRONGHOLD = 63;
    private static final int MOST_CLANS = 5;
    private static final int CRYSTALS = 10;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 655);

        quest.start(MESSENGER)
                .requires(_ -> hasRoomForAnotherClan(), "35627-00.htm")
                .startAtOnce("35627-01.htm");
        quest.talk(MESSENGER).atStep(RAISE_BEASTS, SHOW_THE_CRYSTALS).run(this::talk);
    }

    private static boolean hasRoomForAnotherClan() {
        return CHSiegeManager.getInstance()
                        .getSiegableHall(BEAST_STRONGHOLD)
                        .getSiege()
                        .getAttackerCount()
                < MOST_CLANS;
    }

    private void talk(QuestTalk talk) {
        switch (items.exchange(
                talk.player(), Items.item(CRYSTAL_OF_PURITY, CRYSTALS), Items.item(TRAINER_LICENSE, 1))) {
            case DONE -> {
                talk.progress().finishRepeatable();
                talk.open("35627-03.htm");
            }
            case NOT_ENOUGH -> talk.open("35627-02.htm");
            case REFUSED -> {}
        }
    }

    /** For the scripts of the Beast Farm, which call it when a beast is tamed and have no instance of this one. */
    public static void checkCrystalofPurity(Player player) {
        giveCrystals(player, new Quests(), new Items());
    }

    /** Whoever of the clan tames the beast, those on the quest who stand near have proved themselves. */
    static void giveCrystals(Player tamer, Quests quests, Items items) {
        final List<Player> clan =
                tamer.getClan() == null ? List.of(tamer) : tamer.getClan().getOnlineMembers(0);
        for (Player member : clan) {
            final QuestProgress progress = quests.of(member, Q00655_AGrandPlanForTamingWildBeasts.class);
            if (!progress.isAtStep(RAISE_BEASTS, SHOW_THE_CRYSTALS)
                    || (items.count(member, CRYSTAL_OF_PURITY) >= CRYSTALS)
                    || !LocationUtil.checkIfInRange(GameSettings.PARTY.get().range(), tamer, member, true)) {
                continue;
            }

            items.collect(member, CRYSTAL_OF_PURITY, 1);
            if (progress.isAtStep(RAISE_BEASTS) && (items.count(member, CRYSTAL_OF_PURITY) >= CRYSTALS)) {
                progress.advanceTo(SHOW_THE_CRYSTALS);
            }
        }
    }
}
