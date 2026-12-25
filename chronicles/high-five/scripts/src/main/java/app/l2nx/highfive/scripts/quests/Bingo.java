/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.scripts.quests;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.ObjIntConsumer;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;

/**
 * The bingo of the warehouse keepers: the numbers 1 to 9 lie covered on a board of three rows, the player picks six of them, and the
 * lines they make count. The quest takes the stake before {@link #begin} and pays the prize. A game outlasts a closed window and a
 * restart of the server.
 */
@RequiredArgsConstructor
public final class Bingo {
    /** The numbers from the first cell to the last one, as the digits of one number; 0 while no game is open. */
    private static final QuestCounter BOARD = QuestCounter.named("bingoBoard");
    /** One bit for each number. */
    private static final QuestCounter PICKED = QuestCounter.named("bingoPicked");

    private static final int CELLS = 9;
    private static final int PICKS = 6;
    private static final int MOST_LINES = 3;

    /** One bit for each cell. */
    private static final int[] LINES = {
        0b000_000_111,
        0b000_111_000,
        0b111_000_000,
        0b001_001_001,
        0b010_010_010,
        0b100_100_100,
        0b100_010_001,
        0b001_010_100
    };

    // How the names of the pages end, after the number of the NPC. Both lists begin with the page of the second pick.
    private static final List<String> NEXT_PICK = List.of("-13.html", "-14.html", "-16.html", "-18.html", "-20.html");
    private static final List<String> PICKED_ALREADY =
            List.of("-15.html", "-17.html", "-19.html", "-21.html", "-25.html");
    private static final String THREE_LINES = "-22.html";
    private static final String TOO_FEW_LINES = "-23.html";
    private static final String NO_LINE = "-24.html";

    private static final String RED = "ff0000";
    private static final String WHITE = "ffffff";

    /** The links of the nine numbers on the pages of one pick, or of several. */
    @RequiredArgsConstructor
    private enum Keypad {
        FIRST_PICK(10, 0, 0),
        NEXT_PICKS(19, 1, PICKS - 2),
        LAST_PICK(55, PICKS - 1, PICKS - 1);

        /** That of the number 1. */
        private final int firstLink;

        private final int fewestPicked;
        private final int mostPicked;

        private boolean isShownAfter(int picks) {
            return (fewestPicked <= picks) && (picks <= mostPicked);
        }
    }

    private final int npcId;
    /** The page that asks for the first pick. */
    private final Function<QuestProgress, String> firstPage;
    /** Told the number of lines, only when it wins something: three or none. The game is over by then. */
    private final ObjIntConsumer<QuestClick> prize;

    /** The links of the numbers. */
    public void register(QuestRegistration quest, int step) {
        for (Keypad keypad : Keypad.values()) {
            for (int i = 1; i <= CELLS; i++) {
                final int number = i;
                quest.link(npcId, String.valueOf(keypad.firstLink + number - 1))
                        .atStep(step)
                        .run(click -> pick(number, keypad, click));
            }
        }
    }

    public boolean isOpen(QuestProgress progress) {
        return progress.get(BOARD) != 0;
    }

    public void begin(QuestClick click) {
        final List<Integer> numbers = IntStream.rangeClosed(1, CELLS).boxed().collect(Collectors.toList());
        Collections.shuffle(numbers, ClockBridge.random());
        click.progress().set(BOARD, numbers.stream().reduce(0, (board, number) -> (board * 10) + number));
        click.progress().set(PICKED, 0);
        show(click);
    }

    /** The page the open game waits at. */
    public void show(QuestTalk talk) {
        show(talk.progress(), talk::open);
    }

    /** The page the open game waits at. */
    public void show(QuestClick click) {
        show(click.progress(), click::open);
    }

    private void show(QuestProgress progress, BiConsumer<String, Map<String, String>> window) {
        final int picks = Integer.bitCount(progress.get(PICKED));
        if (picks == 0) {
            window.accept(firstPage.apply(progress), Map.of());
        } else {
            window.accept(npcId + NEXT_PICK.get(picks - 1), covered(progress));
        }
    }

    private void pick(int number, Keypad keypad, QuestClick click) {
        final QuestProgress progress = click.progress();
        final int picked = progress.get(PICKED);
        final int picks = Integer.bitCount(picked);
        if (!isOpen(progress)) {
            click.openNothingHere();
        } else if (!keypad.isShownAfter(picks)) {
            show(click);
        } else if (isPicked(number, picked)) {
            click.open(npcId + PICKED_ALREADY.get(picks - 1), covered(progress));
        } else {
            progress.set(PICKED, picked | (1 << number));
            if (picks + 1 < PICKS) {
                show(click);
            } else {
                end(click);
            }
        }
    }

    private void end(QuestClick click) {
        final QuestProgress progress = click.progress();
        final int lines = linesOf(progress);
        final Map<String, String> board = uncovered(progress);
        progress.set(BOARD, 0);
        progress.set(PICKED, 0);

        if ((lines == MOST_LINES) || (lines == 0)) {
            prize.accept(click, lines);
        }
        final String page = switch (lines) {
            case MOST_LINES -> THREE_LINES;
            case 0 -> NO_LINE;
            default -> TOO_FEW_LINES;
        };
        click.open(npcId + page, board);
    }

    private static int numberAt(int cell, QuestProgress progress) {
        return String.valueOf(progress.get(BOARD)).charAt(cell) - '0';
    }

    private static boolean isPicked(int number, int picked) {
        return (picked & (1 << number)) != 0;
    }

    private static int linesOf(QuestProgress progress) {
        final int picked = progress.get(PICKED);
        final int cells = IntStream.range(0, CELLS)
                .filter(cell -> isPicked(numberAt(cell, progress), picked))
                .map(cell -> 1 << cell)
                .sum();
        return (int) IntStream.of(LINES).filter(line -> (cells & line) == line).count();
    }

    private static Map<String, String> covered(QuestProgress progress) {
        final int picked = progress.get(PICKED);
        final Map<String, String> values = new HashMap<>();
        for (int cell = 0; cell < CELLS; cell++) {
            final int number = numberAt(cell, progress);
            values.put("Cell" + (cell + 1), isPicked(number, picked) ? String.valueOf(number) : "?");
        }
        return values;
    }

    private static Map<String, String> uncovered(QuestProgress progress) {
        final int picked = progress.get(PICKED);
        final Map<String, String> values = new HashMap<>();
        for (int cell = 0; cell < CELLS; cell++) {
            final int number = numberAt(cell, progress);
            values.put("Cell" + (cell + 1), String.valueOf(number));
            values.put("FontColor" + (cell + 1), isPicked(number, picked) ? RED : WHITE);
        }
        return values;
    }
}
