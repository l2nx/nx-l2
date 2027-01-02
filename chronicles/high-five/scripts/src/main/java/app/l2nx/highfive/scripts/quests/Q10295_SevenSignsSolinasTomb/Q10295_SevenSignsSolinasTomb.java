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
package app.l2nx.highfive.scripts.quests.Q10295_SevenSignsSolinasTomb;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q10294_SevenSignsToTheMonasteryOfSilence.Q10294_SevenSignsToTheMonasteryOfSilence;
import java.util.List;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Seven Signs, Solina's Tomb (10295)
 * @author Adry_85
 * @since 2.6.0.0
 */
@RequiredArgsConstructor
public final class Q10295_SevenSignsSolinasTomb implements Script {
    // NPCs
    private static final int ELCADIA = 32787;
    private static final int ERISS_EVIL_THOUGHTS = 32792;
    private static final int SOLINAS_EVIL_THOUGHTS = 32793;
    private static final int SOLINA = 32794;
    private static final int ERIS = 32795;
    private static final int ANAIS = 32796;
    private static final int JUDE_VAN_ETINA = 32797;
    private static final int DEVICE_TO_THE_CASKET_ROOM = 32837;
    private static final int DEVICE_TO_THE_RESTING_PLACE = 32842;
    private static final int TOMB_OF_THE_SAINTESS = 32843;
    private static final int DEVICE_TO_THE_OFFICE = 32844;

    // Misc
    private static final int MIN_LEVEL = 81;

    private static final int DEFEAT_THE_GUARDIANS = 1;
    private static final int LISTEN_TO_SOLINA = 2;
    private static final int RETURN_TO_ERIS = 3;

    /** 1 once the guardians of the seal are dead: only then the way to the casket room is open. */
    private static final QuestCounter SEAL_BROKEN = QuestCounter.named("sealBroken");
    /** 1 once the guardians of the tomb are dead as well. */
    private static final QuestCounter TOMB_OPENED = QuestCounter.named("tombOpened");
    /** 1 once Solina has begun her story. */
    private static final QuestCounter STORY_BEGUN = QuestCounter.named("storyBegun");

    private static final List<Relic> RELICS = List.of(
            // Scroll of Abstinence
            Relic.builder().item(17228).altar(32859).device(32838).build(),
            // Shield of Sacrifice
            Relic.builder().item(17229).altar(32860).device(32839).build(),
            // Sword of Holy Spirit
            Relic.builder().item(17230).altar(32858).device(32840).build(),
            // Staff of Blessing
            Relic.builder().item(17231).altar(32857).device(32841).build());

    private final Quests quests;
    private final Items items;

    /** Lies on an altar and belongs into a Powerful Device, which calls one of the guardians of the seal. */
    @Builder(toBuilder = true)
    private record Relic(int item, int altar, int device) {}

    /** For the script of the monastery, which counts the dead guardians and has no instance of this one. */
    public static void breakTheSeal(Quests quests, Player player) {
        final QuestProgress progress = progressOf(quests, player);
        if (isAtTheSeal(progress)) {
            progress.set(SEAL_BROKEN, 1);
        }
    }

    /** As {@link #breakTheSeal}, for the guardians of the tomb. */
    public static void openTheTomb(Quests quests, Player player) {
        final QuestProgress progress = progressOf(quests, player);
        if (isAtTheTomb(progress)) {
            progress.set(TOMB_OPENED, 1);
        }
    }

    public static boolean isAtTheSeal(Quests quests, Player player) {
        return isAtTheSeal(progressOf(quests, player));
    }

    private static QuestProgress progressOf(Quests quests, Player player) {
        return quests.of(player, Q10295_SevenSignsSolinasTomb.class);
    }

    private static boolean isAtTheSeal(QuestProgress progress) {
        return progress.isAtStep(DEFEAT_THE_GUARDIANS) && (progress.get(SEAL_BROKEN) == 0);
    }

    private static boolean isAtTheTomb(QuestProgress progress) {
        return progress.isAtStep(DEFEAT_THE_GUARDIANS)
                && (progress.get(SEAL_BROKEN) == 1)
                && (progress.get(TOMB_OPENED) == 0);
    }

    private static boolean hasPassedTheTomb(QuestProgress progress) {
        return !isAtTheSeal(progress) && !isAtTheTomb(progress);
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 10295)
                .items(RELICS.stream().mapToInt(Relic::item).toArray());

        registerEris(quest);
        RELICS.forEach(relic -> registerRelic(quest, relic));
        registerWays(quest);
        registerSolina(quest);

        registerPhantom(quest, ERIS, "32795-01.html", "32795-02.html");
        registerPhantom(quest, ANAIS, "32796-01.html", "32796-02.html");
        registerPhantom(quest, JUDE_VAN_ETINA, "32797-01.html", "32797-02.html");
        registerPhantom(quest, SOLINA, "32794-01.html", "32794-03.html");
        quest.link(SOLINA, "32794-02.html").atStep(LISTEN_TO_SOLINA).run(click -> {
            if (click.progress().get(STORY_BEGUN) == 0) {
                click.progress().set(STORY_BEGUN, 1);
                click.open("32794-02.html");
            }
        });

        quest.talk(ELCADIA)
                .atStep(DEFEAT_THE_GUARDIANS)
                .run(talk -> talk.open(pageOnTheWay(talk, "32787-02.html", "32787-03.html", "32787-04.html")));
        registerPhantom(quest, ELCADIA, "32787-05.html", "32787-06.html");
    }

    private void registerEris(QuestRegistration quest) {
        quest.start(ERISS_EVIL_THOUGHTS)
                .onlyFor(player -> (player.getLevel() >= MIN_LEVEL)
                        && quests.of(player, Q10294_SevenSignsToTheMonasteryOfSilence.class)
                                .isCompleted())
                .offer("32792-01.htm")
                .pages("32792-02.htm", "32792-04.htm", "32792-05.htm", "32792-06.htm")
                .accept("32792-03.htm");
        quest.talkAfterwards(ERISS_EVIL_THOUGHTS).open("32792-07.html");

        quest.talk(ERISS_EVIL_THOUGHTS)
                .atStep(DEFEAT_THE_GUARDIANS)
                .run(talk -> talk.open(pageOnTheWay(talk, "32792-12.html", "32792-08.html", "32792-09.html")));
        quest.talk(ERISS_EVIL_THOUGHTS).atStep(LISTEN_TO_SOLINA).open("32792-09.html");
        quest.talk(ERISS_EVIL_THOUGHTS).atStep(RETURN_TO_ERIS).run(this::reward);
    }

    private static String pageOnTheWay(QuestTalk talk, String atTheSeal, String atTheTomb, String past) {
        if (isAtTheSeal(talk.progress())) {
            return atTheSeal;
        }
        return isAtTheTomb(talk.progress()) ? atTheTomb : past;
    }

    private void registerRelic(QuestRegistration quest, Relic relic) {
        final int altar = relic.altar();
        openAtTheSeal(quest, altar, altar + "-01.html");
        quest.link(altar, altar + "-02.html").atStep(DEFEAT_THE_GUARDIANS).run(click -> {
            if (!isAtTheSeal(click.progress())) {
                return;
            }
            if (items.has(click.player(), relic.item())) {
                click.open(altar + "-02.html");
            } else {
                items.give(click.player(), relic.item(), 1);
                click.open(altar + "-03.html");
            }
        });

        final int device = relic.device();
        openAtTheSeal(quest, device, device + "-01.html");
        quest.link(device, device + "-02.html").atStep(DEFEAT_THE_GUARDIANS).run(click -> {
            if (isAtTheSeal(click.progress())) {
                click.open(device + (items.has(click.player(), relic.item()) ? "-02.html" : "-03.html"));
            }
        });
    }

    private static void openAtTheSeal(QuestRegistration quest, int npcId, String page) {
        quest.talk(npcId).atStep(DEFEAT_THE_GUARDIANS).run(talk -> openIf(isAtTheSeal(talk.progress()), talk, page));
    }

    private void registerWays(QuestRegistration quest) {
        quest.talk(DEVICE_TO_THE_CASKET_ROOM).atAnyStep().run(talk -> {
            if (isAtTheSeal(talk.progress())) {
                talk.open("32837-03.html");
            } else {
                takeTheRelics(talk.player());
                talk.open("32837-01.html");
            }
        });
        quest.link(DEVICE_TO_THE_CASKET_ROOM, "32837-02.html").atAnyStep().run(click -> {
            if (!isAtTheSeal(click.progress())) {
                takeTheRelics(click.player());
                click.open("32837-02.html");
            }
        });

        quest.talk(TOMB_OF_THE_SAINTESS).atAnyStep().run(talk -> {
            final boolean closed = isAtTheTomb(talk.progress());
            openIf(!isAtTheSeal(talk.progress()), talk, closed ? "32843-01.html" : "32843-02.html");
        });
        quest.talk(DEVICE_TO_THE_RESTING_PLACE)
                .atAnyStep()
                .run(talk -> openIf(hasPassedTheTomb(talk.progress()), talk, "32842-01.html"));
        quest.talk(DEVICE_TO_THE_OFFICE)
                .atAnyStep()
                .run(talk -> openIf(hasPassedTheTomb(talk.progress()), talk, "32844-01.html"));
    }

    private void registerSolina(QuestRegistration quest) {
        quest.talk(SOLINAS_EVIL_THOUGHTS)
                .atStep(DEFEAT_THE_GUARDIANS)
                .run(talk -> openIf(hasPassedTheTomb(talk.progress()), talk, "32793-01.html"));
        for (String page : List.of("32793-02.html", "32793-03.html")) {
            quest.link(SOLINAS_EVIL_THOUGHTS, page).atStep(DEFEAT_THE_GUARDIANS).run(click -> {
                if (hasPassedTheTomb(click.progress())) {
                    click.open(page);
                }
            });
        }
        quest.link(SOLINAS_EVIL_THOUGHTS, "32793-04.html")
                .atStep(DEFEAT_THE_GUARDIANS)
                .run(click -> {
                    if (hasPassedTheTomb(click.progress())) {
                        click.progress().advanceTo(LISTEN_TO_SOLINA);
                        click.open("32793-04.html");
                    }
                });

        registerPhantom(quest, SOLINAS_EVIL_THOUGHTS, "32793-09.html", "32793-10.html");
        quest.link(SOLINAS_EVIL_THOUGHTS, "32793-05.html")
                .atStep(LISTEN_TO_SOLINA)
                .run(click -> {
                    if (click.progress().get(STORY_BEGUN) == 0) {
                        click.progress().set(STORY_BEGUN, 1);
                        click.open("32793-05.html");
                    }
                });
        for (String page : List.of("32793-06.html", "32793-07.html")) {
            quest.link(SOLINAS_EVIL_THOUGHTS, page).atStep(LISTEN_TO_SOLINA).run(click -> {
                if (click.progress().get(STORY_BEGUN) == 1) {
                    click.open(page);
                }
            });
        }
        quest.link(SOLINAS_EVIL_THOUGHTS, "32793-08.html")
                .atStep(LISTEN_TO_SOLINA)
                .run(click -> {
                    if (click.progress().get(STORY_BEGUN) == 1) {
                        click.progress().advanceTo(RETURN_TO_ERIS);
                        click.open("32793-08.html");
                    }
                });
        quest.talk(SOLINAS_EVIL_THOUGHTS).atStep(RETURN_TO_ERIS).open("32793-11.html");
    }

    /** While Solina tells her story each of them has one page before she begins and one after it. */
    private static void registerPhantom(QuestRegistration quest, int npcId, String before, String after) {
        quest.talk(npcId)
                .atStep(LISTEN_TO_SOLINA)
                .run(talk -> talk.open(talk.progress().get(STORY_BEGUN) == 0 ? before : after));
    }

    private static void openIf(boolean condition, QuestTalk talk, String page) {
        if (condition) {
            talk.open(page);
        } else {
            talk.openNothingHere();
        }
    }

    private void takeTheRelics(Player player) {
        RELICS.forEach(relic -> items.takeAll(player, relic.item()));
    }

    private void reward(QuestTalk talk) {
        if (PlayerClasses.of(talk.player()).isSubclassInPlay()) {
            talk.open("32792-10.html");
            return;
        }

        quests.rewardExperience(talk.player(), 125_000_000, 12_500_000);
        talk.progress().finish();
        talk.open("32792-11.html");
    }
}
