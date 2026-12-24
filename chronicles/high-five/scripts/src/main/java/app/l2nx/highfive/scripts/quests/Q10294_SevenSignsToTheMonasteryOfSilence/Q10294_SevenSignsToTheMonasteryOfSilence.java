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
package app.l2nx.highfive.scripts.quests.Q10294_SevenSignsToTheMonasteryOfSilence;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.Movie;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.quests.Q10293_SevenSignsForbiddenBookOfTheElmoreAdenKingdom.Q10293_SevenSignsForbiddenBookOfTheElmoreAdenKingdom;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;

/**
 * Seven Signs, To the Monastery of Silence (10294)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q10294_SevenSignsToTheMonasteryOfSilence implements Script {
    // NPCs
    private static final int ELCADIA = 32784;
    private static final int ELCADIA_IN_THE_MONASTERY = 32787;
    private static final int ERISS_EVIL_THOUGHTS = 32792;
    private static final int SOLINAS_EVIL_THOUGHTS = 32793;
    private static final int JUDE_VAN_ETINA = 32797;
    private static final int RELIC_GUARDIAN = 32803;
    private static final int ODD_GLOBE = 32815;
    private static final int[] DESKS_WITH_OTHER_BOOKS = {
        32822, 32823, 32824, 32826, 32827, 32828, 32830, 32831, 32832, 32834, 32835, 32836
    };

    // The four rooms: each has a desk with the right book and a watcher who asks for it
    private static final int DESK_OF_THE_GUARDS = 32821;
    private static final int DESK_OF_THE_BLESSING = 32825;
    private static final int DESK_OF_JUDE = 32829;
    private static final int DESK_OF_SOLINA = 32833;
    private static final int WATCHER_1 = 32804;
    private static final int WATCHER_2 = 32805;
    private static final int WATCHER_3 = 32806;
    private static final int WATCHER_4 = 32807;

    // Monsters
    private static final int SOLINA_LAY_BROTHER = 22125;
    private static final int GUIDE_SOLINA = 27415;
    private static final int JUDE_EVIL_THOUGHTS = 32888;
    private static final List<Integer> GUARDS =
            List.of(JUDE_EVIL_THOUGHTS, GUIDE_SOLINA, SOLINA_LAY_BROTHER, SOLINA_LAY_BROTHER);
    private static final Location PLACE_OF_THE_GUARDS = new Location(88655, -250591, -8320, 144);
    private static final Duration ARRIVAL_OF_THE_GUARDS = Duration.ofSeconds(22);

    private static final Location PLACE_OF_JUDE = new Location(85783, -253471, -8320, 65);
    private static final Location PLACE_OF_SOLINA = new Location(85793, -247581, -8320, 0);

    // Skills
    private static final SkillHolder VAMPIRIC_RAGE = new SkillHolder(6727, 1);
    private static final SkillHolder RESIST_HOLY = new SkillHolder(6729, 1);
    private static final List<SkillHolder> BLESSINGS_FOR_A_MAGE = List.of(
            new SkillHolder(6714, 1), // Wind Walk of Elcadia
            new SkillHolder(6721, 1), // Empower of Elcadia
            new SkillHolder(6722, 1), // Acumen of Elcadia
            new SkillHolder(6717, 1)); // Berserker Spirit of Elcadia
    private static final List<SkillHolder> BLESSINGS_FOR_A_WARRIOR = List.of(
            new SkillHolder(6714, 1), // Wind Walk of Elcadia
            new SkillHolder(6715, 1), // Haste of Elcadia
            new SkillHolder(6716, 1), // Might of Elcadia
            new SkillHolder(6717, 1)); // Berserker Spirit of Elcadia

    // Misc
    private static final int MIN_LEVEL = 81;
    /** How a desk looks whose book has been read. */
    private static final int GLOWING = 1;

    private static final int MEET_ERIS = 1;
    private static final int FIND_THE_BOOKS = 2;
    private static final int RETURN_TO_ERIS = 3;

    /** One bit for each of the four right books. */
    private static final QuestCounter BOOKS_FOUND = QuestCounter.named("booksFound");

    private static final int ALL_BOOKS = 0b1111;

    private final Quests quests;
    private final Spawns spawns;
    private final Timers timers;
    private final Casting casting;
    private final Scenes scenes;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 10294);

        quest.start(ELCADIA)
                .requires(
                        player -> (player.getLevel() >= MIN_LEVEL)
                                && quests.of(player, Q10293_SevenSignsForbiddenBookOfTheElmoreAdenKingdom.class)
                                        .isCompleted(),
                        "32784-07.htm")
                .offer("32784-01.htm")
                .pages("32784-03.htm", "32784-04.htm")
                .accept("32784-05.html");
        quest.talk(ELCADIA).atStep(MEET_ERIS).open("32784-06.html");
        quest.talkAfterwards(ELCADIA).open("32784-02.html");

        // The globe begins nothing: it is the way into the monastery, for the later quests as well.
        quest.start(ODD_GLOBE).closed("32815-01.html");
        quest.talk(ODD_GLOBE).atAnyStep().open("32815-01.html");
        quest.talkAfterwards(ODD_GLOBE).open("32815-01.html");

        on.npc(ELCADIA_IN_THE_MONASTERY).firstTalk("32787.html").link("BUFF", this::bless);
        quest.talk(ELCADIA_IN_THE_MONASTERY).atStep(MEET_ERIS).open("32787-01.html");
        quest.talk(ELCADIA_IN_THE_MONASTERY).atStep(FIND_THE_BOOKS).open("32787-02.html");

        registerEris(quest);
        registerSearch(quest);
        registerRoom(quest, 1, DESK_OF_THE_GUARDS, WATCHER_1, this::callTheGuards);
        registerRoom(
                quest,
                2,
                DESK_OF_THE_BLESSING,
                WATCHER_2,
                click -> casting.cast(click.npc(), click.player(), VAMPIRIC_RAGE));
        registerRoom(quest, 3, DESK_OF_JUDE, WATCHER_3, click -> callABlessing(click, JUDE_VAN_ETINA, PLACE_OF_JUDE));
        registerRoom(
                quest,
                4,
                DESK_OF_SOLINA,
                WATCHER_4,
                click -> callABlessing(click, SOLINAS_EVIL_THOUGHTS, PLACE_OF_SOLINA));
    }

    private void registerEris(QuestRegistration quest) {
        quest.talk(ERISS_EVIL_THOUGHTS).atStep(MEET_ERIS).open("32792-01.html");
        quest.link(ERISS_EVIL_THOUGHTS, "32792-02.html").atStep(MEET_ERIS).open();
        quest.link(ERISS_EVIL_THOUGHTS, "32792-03.html").atStep(MEET_ERIS).run(click -> {
            click.progress().advanceTo(FIND_THE_BOOKS);
            click.open("32792-03.html");
        });
        quest.talk(ERISS_EVIL_THOUGHTS).atStep(FIND_THE_BOOKS).open("32792-04.html");
        quest.link(ERISS_EVIL_THOUGHTS, "32792-04.html", "32792-05.html", "32792-06.html")
                .atStep(FIND_THE_BOOKS)
                .open();
        quest.talk(ERISS_EVIL_THOUGHTS)
                .atStep(RETURN_TO_ERIS)
                .run(talk -> talk.open(isSubclassInPlay(talk.player()) ? "32792-09.html" : "32792-07.html"));
        quest.link(ERISS_EVIL_THOUGHTS, "32792-08.html").atStep(RETURN_TO_ERIS).run(this::reward);
    }

    private void registerSearch(QuestRegistration quest) {
        quest.talk(RELIC_GUARDIAN).atStep(FIND_THE_BOOKS).run(this::askForAllBooks);
        quest.link(RELIC_GUARDIAN, "32803-02.html", "32803-03.html")
                .atStep(FIND_THE_BOOKS)
                .open();
        quest.talk(RELIC_GUARDIAN).atStep(RETURN_TO_ERIS).open("32803-05.html");

        for (int desk : DESKS_WITH_OTHER_BOOKS) {
            quest.talk(desk).atStep(FIND_THE_BOOKS).open("32822-01.html");
            quest.link(desk, "32822-02.html").atStep(FIND_THE_BOOKS).open();
        }
        quest.talk(JUDE_VAN_ETINA).atStep(FIND_THE_BOOKS).open("32797-01.html");
        quest.talk(SOLINAS_EVIL_THOUGHTS).atStep(FIND_THE_BOOKS).open("32793-01.html");
    }

    /** @param found what else happens when the player finds the book */
    private void registerRoom(QuestRegistration quest, int number, int desk, int watcher, Consumer<QuestClick> found) {
        final int book = 1 << (number - 1);
        quest.talk(desk)
                .atStep(FIND_THE_BOOKS, RETURN_TO_ERIS)
                .run(talk -> talk.open(hasFound(talk.progress(), book) ? "32821-03.html" : desk + "-01.html"));
        quest.link(desk, "RIGHT_BOOK" + number).atStep(FIND_THE_BOOKS).run(click -> {
            if (!hasFound(click.progress(), book)) {
                findTheBook(click, book);
                found.accept(click);
            }
        });

        quest.talk(watcher).atStep(FIND_THE_BOOKS).open(watcher + "-01.html");
        quest.link(
                        watcher,
                        watcher + "-02.html",
                        watcher + "-04.html",
                        watcher + "-06.html",
                        watcher + "-07.html",
                        watcher + "-08.html",
                        watcher + "-09.html",
                        watcher + "-10.html")
                .atStep(FIND_THE_BOOKS)
                .open();
        quest.link(watcher, "DONE" + number)
                .atStep(FIND_THE_BOOKS)
                .run(click -> click.open(watcher + (hasFound(click.progress(), book) ? "-05.html" : "-03.html")));
    }

    private void findTheBook(QuestClick click, int book) {
        click.progress().set(BOOKS_FOUND, click.progress().get(BOOKS_FOUND) | book);
        scenes.changeLook(click.npc(), GLOWING);
        click.open("32821-02.html");
        if (hasFound(click.progress(), ALL_BOOKS)) {
            scenes.movie(click.player(), Movie.SSQ2_HOLY_BURIAL_GROUND_CLOSING);
        }
    }

    private static boolean hasFound(QuestProgress progress, int books) {
        return (progress.get(BOOKS_FOUND) & books) == books;
    }

    private void askForAllBooks(QuestTalk talk) {
        if (hasFound(talk.progress(), ALL_BOOKS)) {
            talk.progress().advanceTo(RETURN_TO_ERIS);
            talk.open("32803-04.html");
        } else {
            talk.open("32803-01.html");
        }
    }

    private void callTheGuards(QuestClick click) {
        final int monastery = click.npc().getInstanceId();
        timers.with(click.npc())
                .after(
                        ARRIVAL_OF_THE_GUARDS,
                        () -> GUARDS.forEach(guard -> spawns.spawn(guard, PLACE_OF_THE_GUARDS, monastery)));
    }

    /** Who comes stays until the monastery closes. */
    private void callABlessing(QuestClick click, int npcId, Location place) {
        final Npc caller = spawns.spawn(npcId, place, click.npc().getInstanceId());
        casting.cast(caller, click.player(), RESIST_HOLY);
    }

    /** For everybody she goes with, whatever quest leads them here. */
    private void bless(Click click) {
        final Player player = click.player();
        final List<SkillHolder> blessings = player.isMageClass() ? BLESSINGS_FOR_A_MAGE : BLESSINGS_FOR_A_WARRIOR;
        // One look for all four: as casts, the first would shut out the others.
        casting.show(click.npc(), player, blessings.getFirst().getSkillId());
        blessings.forEach(blessing -> casting.strikeEach(List.of(player), blessing));
    }

    private void reward(QuestClick click) {
        if (isSubclassInPlay(click.player())) {
            click.open("32792-09.html");
            return;
        }

        quests.rewardExperience(click.player(), 25_000_000, 2_500_000);
        click.progress().finish();
        click.open("32792-08.html");
    }

    private static boolean isSubclassInPlay(Player player) {
        return PlayerClasses.of(player).isSubclassInPlay();
    }
}
