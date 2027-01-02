/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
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
package app.l2nx.highfive.scripts.quests.Q00255_Tutorial;

import static java.util.Map.entry;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.html.DialogWindows;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.html.TutorialLinkFollowed;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.loot.ItemPickedUp;
import app.l2nx.highfive.mechanics.script.QuestSound;
import app.l2nx.highfive.message.Radar;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.message.view.VoicePlayed;
import app.l2nx.highfive.movement.PlayerSatDown;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.quest.TutorialEventReported;
import app.l2nx.highfive.quest.view.TutorialEventsAwaited;
import app.l2nx.highfive.quest.view.TutorialMarkShown;
import app.l2nx.highfive.script.CharacterValue;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.NpcHooks;
import app.l2nx.highfive.script.PlayerHooks;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.SwingWatch;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.quests.Q00255_Tutorial.LevelHint.Letter;
import app.l2nx.highfive.scripts.quests.Q00255_Tutorial.Village.Master;
import app.l2nx.highfive.territory.TerritoryWars;
import app.l2nx.highfive.world.movement.Movements;
import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;

/**
 * Leads a new character from the first page to the Newbie Guide of its village, and tells it at some levels what it can do now. No quest of the log:
 * nobody takes it and nobody gives it up.
 *
 * @author Zealar, Mobius
 */
@RequiredArgsConstructor
public final class Q00255_Tutorial implements Script {
    private static final String FOLDER = "data/scripts/quests/Q00255_Tutorial/";

    private static final int TUTORIAL_GREMLIN = 18342;

    private static final int SOULSHOT_FOR_BEGINNERS = 5789;
    private static final int SPIRITSHOT_FOR_BEGINNERS = 5790;
    private static final int BLUE_GEMSTONE = 6353;
    private static final int TUTORIAL_GUIDE = 5588;
    private static final int ADENA = 57;

    private static final int SOULSHOTS = 200;
    private static final int SPIRITSHOTS_OF_THE_HELPER = 100;
    /** With more of them in the bag a master who pays by the bag gives nothing. */
    private static final int MOST_SOULSHOTS = 200;

    private static final int MOST_SPIRITSHOTS = 100;
    private static final int SP_OF_THE_MASTER = 50;

    /** From this level on a character is no newcomer any more. */
    private static final int GROWN_UP = 6;

    private static final double LOW_HP = 0.3;

    private static final Location KAMAEL_VILLAGE = new Location(-120050, 44500, 360);
    private static final Location GUIDE_OF_KAMAEL_VILLAGE = new Location(-119692, 44504, 380);

    /** How far the newcomer is: one of the steps. */
    private static final CharacterValue STEP = CharacterValue.named("Tutorial", "step");

    private static final int LESSONS_TAKEN = -5;
    private static final int LESSONS_LEFT = -4;
    private static final int FIRST_PAGE_SHOWN = -3;
    private static final int FIRST_PAGE_WAITS = -2;
    /** Also of who never had a first page. */
    private static final int SENT_TO_THE_GREMLINS = 0;

    private static final int SENT_AGAIN = 1;
    private static final int GREMLIN_SLAIN = 2;
    private static final int RECOMMENDED = 3;
    private static final int WELCOMED = 4;
    private static final int WITH_THE_GUIDE = 5;

    /** What the next entry of a newcomer brings. */
    private static final CharacterValue REMINDER = CharacterValue.named("Tutorial", "reminder");

    private static final int THE_FIRST_PAGE = 0;
    private static final int THE_HELPER = 1;
    private static final int THE_MASTERS = 2;
    private static final int THE_MAP = 4;
    private static final int NOTHING = 5;

    /** What the player was not told yet: one bit for each event, as the client knows them. */
    private static final CharacterValue WAITS_FOR = CharacterValue.named("Tutorial", "waitsFor");

    private static final int MOVED = 1;
    private static final int VIEW_TURNED = 2;
    private static final int VIEW_SET_BACK = 8;
    private static final int WOUNDED = 256;
    private static final int DIED = 512;
    private static final int GEMSTONE_PICKED_UP = 1_048_576;
    private static final int ADENA_PICKED_UP = 2_097_152;
    private static final int RESTED = 8_388_608;
    /** But for the gemstone, which waits for a click at its mark, and the rest, which waits for a wound. */
    private static final int ALL_FROM_THE_BEGINNING = (Integer.MAX_VALUE - 255) & ~(GEMSTONE_PICKED_UP | RESTED);

    private static final String PAGE_OF_THE_HELPER = "tutorial-human-fighter-007.html";

    /** The mark of a fighter of the territory war is the number of the quest of its territory. */
    private static final int MARK_OF_THE_WAR = 636;

    private static final Map<Integer, String> PAGES_OF_MARKS = Map.ofEntries(
            entry(8, "tutorial-18.html"),
            entry(10, "tutorial-19.html"),
            entry(12, "tutorial-15.html"),
            entry(16, "tutorial-30.html"),
            entry(17, "tutorial-27.html"),
            entry(23, "tutorial-24.html"),
            entry(29, "tutorial-32.html"),
            entry(30, "tutorial-33.html"),
            entry(31, "tutorial-34.html"),
            entry(32, "tutorial-35.html"));

    private static final Map<Race, String> FIRST_SKILLS = Map.of(
            Race.HUMAN, "tutorial-fighter-017.html",
            Race.ELF, "tutorial-fighter-017.html",
            Race.DARK_ELF, "tutorial-fighter-017.html",
            Race.DWARF, "tutorial-fighter-dwarf-017.html",
            Race.ORC, "tutorial-fighter-orc-017.html",
            Race.KAMAEL, "tutorial-kamael-017.html");

    private static final Map<Race, String> FIRST_SPELLS = Map.of(
            Race.HUMAN, "tutorial-mage-020.html",
            Race.ELF, "tutorial-mage-elf-020.html",
            Race.DARK_ELF, "tutorial-mage-elf-020.html",
            Race.ORC, "tutorial-mage-orc-020.html");

    private static final Map<Race, String> BENEFITS_OF_A_BEGINNER = Map.of(
            Race.HUMAN, "tutorial-newbie-003a.html",
            Race.ELF, "tutorial-newbie-003b.html",
            Race.DARK_ELF, "tutorial-newbie-003c.html",
            Race.ORC, "tutorial-newbie-003d.html",
            Race.DWARF, "tutorial-newbie-003e.html",
            Race.KAMAEL, "tutorial-newbie-003f.html");

    private static final Map<PlayerClass, String> PENALTY_OF_DEATH = Map.of(
            PlayerClass.FIGHTER, "tutorial-newbie-002h.html",
            PlayerClass.ORC_FIGHTER, "tutorial-newbie-002h.html",
            PlayerClass.ORC_MAGE, "tutorial-newbie-002h.html");

    private static final String SECOND_TRANSFER = "tutorial-28.html";

    private static final Map<PlayerClass, String> SECOND_TRANSFER_OF_A_KAMAEL = Map.of(
            PlayerClass.TROOPER, "tutorial-28a.html",
            PlayerClass.WARDER, "tutorial-28b.html");

    private static final Map<PlayerClass, String> CHOICES_OF_A_KAMAEL = Map.of(
            PlayerClass.TROOPER, "tutorial-22qb.html",
            PlayerClass.WARDER, "tutorial-22qc.html");

    private static final String NO_CHOICE = "tutorial-22qe.html";

    private static final Map<PlayerClass, String> CHOICES = Map.ofEntries(
            entry(PlayerClass.WARRIOR, "tutorial-22a.html"),
            entry(PlayerClass.KNIGHT, "tutorial-22.html"),
            entry(PlayerClass.ROGUE, "tutorial-22b.html"),
            entry(PlayerClass.WIZARD, "tutorial-22c.html"),
            entry(PlayerClass.CLERIC, "tutorial-22d.html"),
            entry(PlayerClass.ELVEN_KNIGHT, "tutorial-22e.html"),
            entry(PlayerClass.ELVEN_SCOUT, "tutorial-22f.html"),
            entry(PlayerClass.ELVEN_WIZARD, "tutorial-22g.html"),
            entry(PlayerClass.ORACLE, "tutorial-22h.html"),
            entry(PlayerClass.ORC_RAIDER, "tutorial-22i.html"),
            entry(PlayerClass.ORC_MONK, "tutorial-22j.html"),
            entry(PlayerClass.ORC_SHAMAN, "tutorial-22k.html"),
            entry(PlayerClass.SCAVENGER, "tutorial-22l.html"),
            entry(PlayerClass.ARTISAN, "tutorial-22m.html"),
            entry(PlayerClass.PALUS_KNIGHT, "tutorial-22n.html"),
            entry(PlayerClass.ASSASSIN, "tutorial-22o.html"),
            entry(PlayerClass.DARK_WIZARD, "tutorial-22p.html"),
            entry(PlayerClass.SHILLIEN_ORACLE, "tutorial-22q.html"));

    /** About the second class transfer and the pets; the links 26, 31 and 33 depend on the class. */
    private static final Map<String, String> PAGES_OF_LINKS = Map.ofEntries(
            entry("1", "tutorial-22wg.html"),
            entry("2", "tutorial-22w.html"),
            entry("3", "tutorial-22ap.html"),
            entry("4", "tutorial-22ad.html"),
            entry("5", "tutorial-22bt.html"),
            entry("6", "tutorial-22bh.html"),
            entry("7", "tutorial-22cs.html"),
            entry("8", "tutorial-22cn.html"),
            entry("9", "tutorial-22cw.html"),
            entry("10", "tutorial-22db.html"),
            entry("11", "tutorial-22dp.html"),
            entry("12", "tutorial-22et.html"),
            entry("13", "tutorial-22es.html"),
            entry("14", "tutorial-22fp.html"),
            entry("15", "tutorial-22fs.html"),
            entry("16", "tutorial-22gs.html"),
            entry("17", "tutorial-22ge.html"),
            entry("18", "tutorial-22ko.html"),
            entry("19", "tutorial-22kw.html"),
            entry("20", "tutorial-22ns.html"),
            entry("21", "tutorial-22nb.html"),
            entry("22", "tutorial-22oa.html"),
            entry("23", "tutorial-22op.html"),
            entry("24", "tutorial-22ps.html"),
            entry("25", "tutorial-22pp.html"),
            entry("27", "tutorial-29.html"),
            entry("28", SECOND_TRANSFER),
            entry("32", "tutorial-22qa.html"),
            entry("34", "tutorial-22qd.html"));

    private final Items items;
    private final Quests quests;
    private final Movements movements;
    private final Drops drops;
    private final Timers timers;
    private final SwingWatch swings;
    private final TerritoryWars wars;

    private final ScriptState<Stay> stays = ScriptState.of(Stay.class, Stay::new);

    /** One stay of a player in the game. The timers are {@code null} until the first of them begins. */
    private static final class Stay {
        private TimerScope lessons;
        private TimerScope helper;
        private boolean advisedToRest;
    }

    /** The Newbie Guide has welcomed the player: nobody sends them to the Gremlins any more. */
    public static void leaveToTheGuide(Player player) {
        STEP.set(player, WITH_THE_GUIDE);
    }

    @Override
    public void register(ScriptRegistration on) {
        if (GameSettings.TUTORIAL.get().skipped()) {
            return;
        }

        on.players().entered(this::enter).levelChanged(this::tellOfTheLevel);
        registerMarks(on.players());
        on.happened(TutorialLinkFollowed.class, this::follow);
        on.happened(TutorialEventReported.class, report -> hear(report.player(), report.event()));
        on.happened(ItemPickedUp.class, this::seeWhatIsPickedUp);
        on.happened(PlayerSatDown.class, rest -> seeTheRest(rest.player()));
        on.npc(TUTORIAL_GREMLIN).kill(this::dropTheGemstone);
        Village.ALL.forEach(village -> registerVillage(on, village));

        Stream.of(
                        Beginner.pages(),
                        Village.ALL.stream().flatMap(Village::pages),
                        Letter.ALL.stream().map(Letter::page),
                        Stream.of(
                                        PAGES_OF_MARKS.values(),
                                        FIRST_SKILLS.values(),
                                        FIRST_SPELLS.values(),
                                        BENEFITS_OF_A_BEGINNER.values(),
                                        PENALTY_OF_DEATH.values(),
                                        SECOND_TRANSFER_OF_A_KAMAEL.values(),
                                        CHOICES_OF_A_KAMAEL.values(),
                                        CHOICES.values(),
                                        PAGES_OF_LINKS.values())
                                .flatMap(Collection::stream))
                .flatMap(pages -> pages)
                .distinct()
                .forEach(on::requirePage);
    }

    private void registerMarks(PlayerHooks players) {
        PAGES_OF_MARKS.forEach((mark, page) -> players.markPressed(mark, click -> show(click.player(), page)));
        players.markPressed(1, click -> leadToTheHelper(click.player()))
                .markPressed(2, click -> leadToTheMasters(click.player()))
                .markPressed(3, click -> tellOfPickingUp(click.player()))
                .markPressed(5, click -> leadBackToTheHelper(click.player()))
                .markPressed(7, click -> tellOfTheMap(click.player()))
                .markPressed(9, click -> tellOfTheFirstSkills(click.player()))
                .markPressed(
                        11,
                        click -> showIfAny(
                                click.player(), FIRST_SPELLS.get(click.player().getRace())))
                .markPressed(
                        13,
                        click -> Beginner.of(click.player())
                                .ifPresent(beginner -> show(click.player(), beginner.transfer())))
                .markPressed(15, click -> tellOfTheSecondTransfer(click.player()))
                .markPressed(
                        24,
                        click -> showIfAny(
                                click.player(),
                                BENEFITS_OF_A_BEGINNER.get(click.player().getRace())))
                .markPressed(
                        25,
                        click -> Beginner.of(click.player())
                                .ifPresent(beginner -> show(click.player(), beginner.weapon())))
                .markPressed(
                        27,
                        click -> showIfAny(
                                click.player(),
                                PENALTY_OF_DEATH.get(click.player().getPlayerClass())));
        for (int mark : List.of(Letter.MARK_OF_A_MUTATION, Letter.MARK_OF_THE_SEVEN_SIGNS)) {
            players.markPressed(mark, click -> openTheLetter(click.player(), mark));
        }
    }

    private void registerVillage(ScriptRegistration on, Village village) {
        on.npc(village.helper()).firstTalk(talk -> talkToTheHelper(talk, village));
        final Master master = village.master();
        final NpcHooks hooks = on.npc(master.npcId())
                .firstTalk(talk -> talkToTheMaster(talk, village))
                .link("31", click -> handOver(click, village));
        if (!master.isInKamaelVillage()) {
            hooks.link("41", click -> goToKamaelVillage(click, master)).link("42", click -> {
                showTheWay(click.player(), master.guide());
                click.open(master.toTheVillage());
            });
        }
    }

    private void enter(Player player) {
        if (isNewcomer(player)) {
            goOn(player);
        } else {
            remindOfTheLetter(player);
            remindOfTheWar(player);
        }
    }

    private void goOn(Player player) {
        switch ((int) REMINDER.of(player)) {
            case THE_FIRST_PAGE -> {
                WAITS_FOR.set(player, ALL_FROM_THE_BEGINNING);
                REMINDER.set(player, THE_HELPER);
                // Nobody has sent them yet: a character begins with this step.
                if (stepOf(player) == SENT_TO_THE_GREMLINS) {
                    STEP.set(player, FIRST_PAGE_WAITS);
                }
                teachIn(player, Duration.ofSeconds(5));
            }
            case THE_HELPER -> {
                speak(player, "tutorial_voice_006");
                mark(player, 1);
            }
            case THE_MASTERS -> mark(player, 2);
            case THE_MAP -> mark(player, 12);
            default -> {
                // Nothing is left to remind of.
            }
        }
        await(player, 0);
    }

    private void remindOfTheLetter(Player player) {
        Letter.ALL.stream()
                .filter(letter -> (letter.level() == player.getLevel())
                        && (letter.mark() != 0)
                        && quests.of(player, letter.quest()).isStarted())
                .forEach(letter -> mark(player, letter.mark()));
    }

    private void remindOfTheWar(Player player) {
        final int territory = wars.isOn() ? wars.territoryOf(player) : 0;
        if (territory > 0) {
            player.tell(new TutorialMarkShown(MARK_OF_THE_WAR + territory));
            quests.playMilestone(player);
        }
    }

    /** One timer at a time: a lesson left early is followed by what the first one has begun. */
    private void teachIn(Player player, Duration delay) {
        final Stay stay = stays.of(player);
        if (stay.lessons == null) {
            stay.lessons = timers.with(player);
        }
        if (!stay.lessons.isRunning()) {
            stay.lessons.after(delay, () -> teach(player));
        }
    }

    private void teach(Player player) {
        if (player.isDead()) {
            return;
        }

        switch (stepOf(player)) {
            case FIRST_PAGE_WAITS -> showTheFirstPage(player);
            case FIRST_PAGE_SHOWN -> speak(player, "tutorial_voice_002");
            case LESSONS_LEFT -> {
                speak(player, "tutorial_voice_008");
                STEP.set(player, LESSONS_TAKEN);
            }
            default -> {
                // The newcomer has gone on by themselves.
            }
        }
    }

    private void showTheFirstPage(Player player) {
        Beginner.of(player).ifPresent(beginner -> {
            speak(player, beginner.firstVoice());
            show(player, beginner.firstPage());
        });
        if (!items.has(player, TUTORIAL_GUIDE)) {
            items.give(player, TUTORIAL_GUIDE, 1);
        }
        STEP.set(player, FIRST_PAGE_SHOWN);
        teachIn(player, Duration.ofSeconds(30));
    }

    private void follow(TutorialLinkFollowed click) {
        final Player player = click.player();
        final PlayerClass playerClass = player.getPlayerClass();
        switch (click.link()) {
            case "link tutorial_close_0", "link tutorial_close_12" -> DialogWindows.closeTutorial(player);
            case "link tutorial_close_1" -> leaveTheLessons(player);
            case "link tutorial_close_2" -> {
                speak(player, "tutorial_voice_003");
                show(player, "tutorial-02.html");
                await(player, MOVED);
                moveBeforeTheHelper(player, LESSONS_TAKEN);
            }
            case "link tutorial_close_3" -> showAndAwait(player, "tutorial-03.html", VIEW_TURNED);
            case "link tutorial_close_5" -> showAndAwait(player, "tutorial-05.html", VIEW_SET_BACK);
            case "link tutorial_close_7" -> showAndAwait(player, "tutorial-100.html", 0);
            case "link tutorial_close_8" -> showAndAwait(player, "tutorial-101.html", 0);
            case "link tutorial_close_10" -> showAndAwait(player, "tutorial-103.html", 0);
            case "26" -> show(player, CHOICES.getOrDefault(playerClass, NO_CHOICE));
            case "31" -> showIfAny(player, SECOND_TRANSFER_OF_A_KAMAEL.get(playerClass));
            case "33" -> showIfAny(player, CHOICES_OF_A_KAMAEL.get(playerClass));
            default -> showIfAny(player, PAGES_OF_LINKS.get(click.link()));
        }
    }

    private void leaveTheLessons(Player player) {
        DialogWindows.closeTutorial(player);
        speak(player, "tutorial_voice_006");
        mark(player, 1);
        teachIn(player, Duration.ofSeconds(30));
        moveBeforeTheHelper(player, LESSONS_LEFT);
    }

    private void leadToTheHelper(Player player) {
        speak(player, "tutorial_voice_007");
        knowsTheWayToTheHelper(player);
        Beginner.of(player).ifPresent(beginner -> {
            show(player, PAGE_OF_THE_HELPER);
            // Here both classes of Elves are led to the helper of the Human mages; every other time to their own.
            final Village village = beginner.village() == Village.ELVES ? Village.HUMAN_MAGES : beginner.village();
            showTheWay(player, village.place());
        });
    }

    private static void leadToTheMasters(Player player) {
        Beginner.of(player).ifPresent(beginner -> show(player, beginner.masters()));
        REMINDER.set(player, THE_MASTERS);
    }

    private void tellOfPickingUp(Player player) {
        show(player, "tutorial-09.html");
        WAITS_FOR.set(player, WAITS_FOR.of(player) | GEMSTONE_PICKED_UP);
        await(player, 0);
    }

    private static void leadBackToTheHelper(Player player) {
        show(player, "tutorial-11.html");
        showTheWayToTheHelper(player);
    }

    private static void tellOfTheMap(Player player) {
        show(player, "tutorial-15.html");
        REMINDER.set(player, NOTHING);
    }

    private static void tellOfTheFirstSkills(Player player) {
        if (!player.isMageClass()) {
            showIfAny(player, FIRST_SKILLS.get(player.getRace()));
        }
    }

    private static void tellOfTheSecondTransfer(Player player) {
        showIfAny(
                player,
                player.getRace() == Race.KAMAEL
                        ? SECOND_TRANSFER_OF_A_KAMAEL.get(player.getPlayerClass())
                        : SECOND_TRANSFER);
    }

    private static void openTheLetter(Player player, int mark) {
        Letter.ALL.stream()
                .filter(letter -> (letter.mark() == mark) && (letter.level() == player.getLevel()))
                .forEach(letter -> show(player, letter.page()));
    }

    /** What the client has noticed, or the server before it. */
    private void hear(Player player, int event) {
        switch (event) {
            case MOVED, VIEW_TURNED, VIEW_SET_BACK, WOUNDED, GEMSTONE_PICKED_UP, ADENA_PICKED_UP, RESTED -> {
                if (isNewcomer(player)) {
                    teachAbout(player, event);
                }
            }
            case DIED -> {
                speak(player, "tutorial_voice_016");
                mark(player, 8);
                waitNoMoreFor(player, DIED);
            }
            default -> giveTheHint(player, event);
        }
    }

    private void teachAbout(Player player, int event) {
        switch (event) {
            case MOVED -> {
                speak(player, "tutorial_voice_004");
                playTheSoundOfAMark(player);
                showAndAwait(player, "tutorial-03.html", VIEW_TURNED);
            }
            case VIEW_TURNED -> {
                speak(player, "tutorial_voice_005");
                playTheSoundOfAMark(player);
                showAndAwait(player, "tutorial-05.html", VIEW_SET_BACK);
            }
            case VIEW_SET_BACK -> {
                show(player, PAGE_OF_THE_HELPER);
                playTheSoundOfAMark(player);
                showTheWayToTheHelper(player);
                speak(player, "tutorial_voice_007");
                knowsTheWayToTheHelper(player);
            }
            case WOUNDED -> {
                speak(player, "tutorial_voice_017");
                mark(player, 10);
                waitNoMoreFor(player, WOUNDED);
                await(player, RESTED);
                stays.of(player).advisedToRest = true;
            }
            case GEMSTONE_PICKED_UP -> {
                speak(player, "tutorial_voice_013");
                mark(player, 5);
                waitNoMoreFor(player, GEMSTONE_PICKED_UP);
            }
            case ADENA_PICKED_UP -> {
                speak(player, "tutorial_voice_012");
                mark(player, 23);
                waitNoMoreFor(player, ADENA_PICKED_UP);
            }
            default -> {
                speak(player, "tutorial_voice_018");
                showAndAwait(player, "tutorial-21z.html", 0);
            }
        }
    }

    private void seeWhatIsPickedUp(ItemPickedUp pickup) {
        final int event = switch (pickup.itemId()) {
            case BLUE_GEMSTONE -> GEMSTONE_PICKED_UP;
            case ADENA -> ADENA_PICKED_UP;
            default -> 0;
        };
        if ((event != 0) && isWaitingFor(pickup.player(), event)) {
            hear(pickup.player(), event);
        }
    }

    private void seeTheRest(Player player) {
        if (isNewcomer(player) && stays.of(player).advisedToRest) {
            hear(player, RESTED);
        }
    }

    private void seeTheSwing(Player player) {
        if (player.getCurrentHp() <= (player.getMaxHp() * LOW_HP)) {
            hear(player, WOUNDED);
        }
    }

    private void tellOfTheLevel(Player player, int level) {
        giveTheHint(player, LevelHint.numberFor(player, level));
        Letter.ALL.stream()
                .filter(letter -> (letter.level() == level)
                        && !quests.of(player, letter.quest()).isCompleted())
                .forEach(letter -> {
                    show(player, letter.page());
                    playTheSoundOfAMark(player);
                    showTheWay(player, letter.place());
                });
    }

    /** @param number of no hint: nothing happens */
    private void giveTheHint(Player player, int number) {
        final List<LevelHint> hints =
                LevelHint.ALL.stream().filter(hint -> hint.number() == number).toList();
        for (LevelHint hint : hints) {
            if (hint.audience().includes(player, quests)) {
                give(player, hint);
            }
        }
        hints.stream()
                .mapToInt(LevelHint::next)
                .filter(next -> next != 0)
                .findFirst()
                .ifPresent(next -> await(player, next));
    }

    private static void give(Player player, LevelHint hint) {
        if (hint.toTheTeacher()) {
            Beginner.of(player).ifPresent(beginner -> showTheWay(player, beginner.teacher()));
        }
        if (hint.voice() != null) {
            speak(player, hint.voice());
        }
        mark(player, hint.mark());
        waitNoMoreFor(player, hint.number());
    }

    private void talkToTheHelper(Talk talk, Village village) {
        final Player player = talk.player();
        final int step = stepOf(player);
        if (step <= SENT_TO_THE_GREMLINS) {
            if (village.helps().include(player)) {
                sendToTheGremlins(talk, village);
            } else {
                talk.open(Village.NONE_OF_OURS);
            }
        } else if (step <= GREMLIN_SLAIN) {
            if (items.has(player, BLUE_GEMSTONE)) {
                recommend(talk, village);
            } else {
                talk.open(village.sentAgain().of(player));
            }
        } else {
            talk.open(step == RECOMMENDED ? village.notHandedOver() : village.afterwards());
        }
    }

    private void sendToTheGremlins(Talk talk, Village village) {
        final Player player = talk.player();
        final Location place = village.place();
        Radar.unmark(player, place.getX(), place.getY(), place.getZ());
        STEP.set(player, SENT_TO_THE_GREMLINS);
        await(player, GEMSTONE_PICKED_UP);
        letTheHelperSpeak(player, village);
        talk.open(village.sent().of(player));
    }

    private void recommend(Talk talk, Village village) {
        final Player player = talk.player();
        items.takeAll(player, BLUE_GEMSTONE);
        items.give(player, village.recommendation(), 1);
        STEP.set(player, RECOMMENDED);
        REMINDER.set(player, THE_MAP);
        letTheHelperSpeak(player, village);
        giveTheFirstShots(player, village);
        talk.open(village.recommended().of(player));
    }

    private void giveTheFirstShots(Player player, Village village) {
        if (items.has(player, SOULSHOT_FOR_BEGINNERS)) {
            return;
        }
        if (!village.givesSpiritshotsTo(player)) {
            giveSoulshots(player);
        } else if (!items.has(player, SPIRITSHOT_FOR_BEGINNERS)) {
            giveSpiritshots(player, SPIRITSHOTS_OF_THE_HELPER);
        }
    }

    private void giveSoulshots(Player player) {
        items.give(player, SOULSHOT_FOR_BEGINNERS, SOULSHOTS);
        speak(player, "tutorial_voice_026");
    }

    private void giveSpiritshots(Player player, int count) {
        items.give(player, SPIRITSHOT_FOR_BEGINNERS, count);
        speak(player, "tutorial_voice_027");
    }

    private void letTheHelperSpeak(Player player, Village village) {
        final Stay stay = stays.of(player);
        if (stay.helper == null) {
            stay.helper = timers.with(player);
        }
        if (!stay.helper.isRunning()) {
            stay.helper.after(Duration.ofSeconds(30), () -> speakForTheHelper(player, village));
        }
    }

    private static void speakForTheHelper(Player player, Village village) {
        if (player.isDead()) {
            return;
        }

        final int step = stepOf(player);
        if (step == SENT_TO_THE_GREMLINS) {
            speak(player, voiceOfTheHelper(player));
            STEP.set(player, SENT_AGAIN);
        } else if (step == RECOMMENDED) {
            speak(player, village.voiceOfTheMaster());
        }
    }

    private static String voiceOfTheHelper(Player player) {
        if (!player.isMageClass()) {
            return "tutorial_voice_009a";
        }
        return player.getRace() == Race.ORC ? "tutorial_voice_009c" : "tutorial_voice_009b";
    }

    private void dropTheGemstone(Kill kill) {
        final Player player = kill.player();
        final int step = stepOf(player);
        if ((step == SENT_TO_THE_GREMLINS) || (step == SENT_AGAIN)) {
            player.tell(new SoundPlayed("tutorial_voice_011"));
            player.tell(new TutorialMarkShown(3));
            STEP.set(player, GREMLIN_SLAIN);
        }
        if ((step >= SENT_TO_THE_GREMLINS) && (step <= GREMLIN_SLAIN) && !items.has(player, BLUE_GEMSTONE)) {
            drops.drop(kill.npc(), player, BLUE_GEMSTONE, 1);
            playTheSoundOfAMark(player);
        }
    }

    private void talkToTheMaster(Talk talk, Village village) {
        final Player player = talk.player();
        final Master master = village.master();
        if (items.has(player, village.recommendation())) {
            talk.open(master.asked());
        } else {
            talk.open(stepOf(player) >= WELCOMED ? master.afterwards() : master.tooEarly());
        }
    }

    private void handOver(Click click, Village village) {
        final Player player = click.player();
        if (!items.has(player, village.recommendation())) {
            return;
        }

        final Master master = village.master();
        if (isPaid(player, village)) {
            pay(player, village);
        }
        if (master.isInKamaelVillage()) {
            items.takeAll(player, village.recommendation());
            showTheWay(player, GUIDE_OF_KAMAEL_VILLAGE);
        } else {
            items.take(player, village.recommendation(), 1);
        }
        if (stepOf(player) < WELCOMED) {
            STEP.set(player, WELCOMED);
        }
        if (master.remindsOfTheMap()) {
            remindOfTheMapLater(click.npc(), player);
        }
        click.open(master.paid());
    }

    private boolean isPaid(Player player, Village village) {
        if (village.master().paysByTheStep()) {
            return stepOf(player) < WELCOMED;
        }
        return (items.count(player, SOULSHOT_FOR_BEGINNERS) <= MOST_SOULSHOTS)
                && (!village.givesSpiritshotsTo(player)
                        || (items.count(player, SPIRITSHOT_FOR_BEGINNERS) <= MOST_SPIRITSHOTS));
    }

    private void pay(Player player, Village village) {
        if (village.givesSpiritshotsTo(player)) {
            giveSpiritshots(player, village.spiritshots());
        } else {
            giveSoulshots(player);
        }
        quests.rewardExperience(player, 0, SP_OF_THE_MASTER);
    }

    private void remindOfTheMapLater(Npc master, Player player) {
        timers.with(master, player).after(Duration.ofMinutes(1), () -> {
            if (!player.isDead() && (stepOf(player) >= WELCOMED)) {
                speak(player, "tutorial_voice_025");
                mark(player, 7);
            }
        });
    }

    private void goToKamaelVillage(Click click, Master master) {
        final Player player = click.player();
        movements.teleportNear(player, KAMAEL_VILLAGE);
        if (master.showsTheGuideOfKamaelVillage()) {
            showTheWay(player, GUIDE_OF_KAMAEL_VILLAGE);
        }
        click.open(master.toKamaelVillage());
    }

    private static boolean isNewcomer(Player player) {
        return player.getLevel() < GROWN_UP;
    }

    private static int stepOf(Player player) {
        return (int) STEP.of(player);
    }

    /** Who has been to the helper already stays where they are. */
    private static void moveBeforeTheHelper(Player player, int step) {
        if (stepOf(player) < SENT_TO_THE_GREMLINS) {
            STEP.set(player, step);
        }
    }

    private static void knowsTheWayToTheHelper(Player player) {
        moveBeforeTheHelper(player, LESSONS_TAKEN);
        REMINDER.set(player, THE_MASTERS);
    }

    /**
     * Asks the client to report what the player was not told yet. The advice to rest is for the first rest after a wound, so it ends with this.
     *
     * @param more asked for only until the next time
     */
    private void await(Player player, int more) {
        player.tell(new TutorialEventsAwaited((int) WAITS_FOR.of(player) | more));
        stays.of(player).advisedToRest = false;
        if (isNewcomer(player) && isWaitingFor(player, WOUNDED)) {
            swings.begin(this, player, () -> seeTheSwing(player));
        } else {
            swings.end(this, player);
        }
    }

    private static boolean isWaitingFor(Player player, int event) {
        return (WAITS_FOR.of(player) & event) != 0;
    }

    private static void waitNoMoreFor(Player player, int event) {
        WAITS_FOR.set(player, WAITS_FOR.of(player) & ~event);
    }

    private void showAndAwait(Player player, String page, int event) {
        show(player, page);
        await(player, event);
    }

    /** @param page {@code null} for none */
    private static void showIfAny(Player player, String page) {
        if (page != null) {
            show(player, page);
        }
    }

    private static void show(Player player, String page) {
        final HtmlDialog dialog = HtmlDialog.tutorial("");
        dialog.setFile(player, FOLDER + page);
        DialogWindows.show(player, dialog);
    }

    private static void mark(Player player, int number) {
        player.tell(new TutorialMarkShown(number));
        playTheSoundOfAMark(player);
    }

    private static void playTheSoundOfAMark(Player player) {
        player.tell(QuestSound.ITEMSOUND_QUEST_TUTORIAL.getEvent());
    }

    private static void speak(Player player, String voice) {
        player.tell(new VoicePlayed(voice, player.getX(), player.getY(), player.getZ()));
    }

    private static void showTheWayToTheHelper(Player player) {
        Beginner.of(player)
                .ifPresent(beginner -> showTheWay(player, beginner.village().place()));
    }

    private static void showTheWay(Player player, Location place) {
        Radar.mark(player, place.getX(), place.getY(), place.getZ());
    }
}
