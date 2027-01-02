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
package app.l2nx.highfive.scripts.custom.Transmog;

import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.view.ServerLineShown;
import app.l2nx.highfive.communityboard.view.BoardClosed;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.BodyPart;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.CollectedLooks;
import app.l2nx.highfive.item.CollectedLooks.Look;
import app.l2nx.highfive.item.CollectedLooks.Outcome;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.NpcHooks;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.scripts.ScriptText;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import lombok.RequiredArgsConstructor;

/**
 * @author Mobius
 */
@RequiredArgsConstructor
public final class Transmog implements Script {
    private static final int ZUMZI = 900009;
    private static final int PLACES = 16;
    private static final List<BodyPart> PARTS = List.of(
            BodyPart.R_HAND,
            BodyPart.L_HAND,
            BodyPart.LR_HAND,
            BodyPart.FULL_ARMOR,
            BodyPart.CHEST,
            BodyPart.LEGS,
            BodyPart.GLOVES,
            BodyPart.FEET,
            BodyPart.BACK,
            BodyPart.HAIR,
            BodyPart.HAIR2,
            BodyPart.HAIRALL,
            BodyPart.ALLDRESS);

    private final CollectedLooks looks;

    private final ScriptState<Board> boards = ScriptState.of(Board.class, Board::new);

    private static final class Board {
        private BodyPart part;
        private int page;
        private List<Look> looks;
    }

    @Override
    public void register(ScriptRegistration on) {
        // Zumzi is one of the custom NPCs.
        if (!GameSettings.DATAPACK.get().custom().npcs()) {
            return;
        }

        final NpcHooks zumzi = on.npc(ZUMZI)
                .firstTalk("900009.html")
                .link("menu", click -> click.open("900009-01.html"))
                .link("previous", click -> turn(click, -1))
                .link("next", click -> turn(click, 1))
                .link("remove", click -> change(click, (player, board) -> looks.remove(player, board.part)));
        PARTS.forEach(part -> zumzi.link(part.name(), click -> open(click, part, 1)));
        for (int place = 0; place < PLACES; place++) {
            final int index = place;
            zumzi.link(
                    "look " + (place + 1),
                    click -> change(
                            click,
                            (player, board) -> looks.give(
                                    player, board.part, board.looks.get(index).id())));
        }

        if (GameSettings.TRANSMOG.get().enabled()) {
            on.players().itemReceived(this::received);
        }
    }

    private void received(Player player, Item item) {
        if (looks.collect(player, item)) {
            player.tell(ServerLineShown.saying(ChatType.WHISPER, "[Transmog]", ScriptText.TRANSMOG_COLLECTED)
                    .item(item.getTemplate().getId())
                    .build());
        }
    }

    private void turn(Click click, int pages) {
        final Board board = boards.of(click.player());
        open(click, board.part, board.page + pages);
    }

    private void change(Click click, BiFunction<Player, Board, Outcome> change) {
        final Player player = click.player();
        final Board board = boards.of(player);
        final Outcome outcome = change.apply(player, board);
        switch (outcome.result()) {
            case GIVEN -> tellOf(player, ScriptText.TRANSMOG_SET, outcome.look());
            case REMOVED -> tellOf(player, ScriptText.TRANSMOG_REMOVED, outcome.look());
            case NOTHING_WORN -> player.tell(ScriptText.TRANSMOG_SLOT_EMPTY);
            case NOT_PAID, UNCHANGED -> {}
        }
        open(click, board.part, board.page);
    }

    private static void tellOf(Player player, ScriptText text, Look look) {
        player.tell(ServerTextShown.builder(text).text(look.name()).build());
    }

    private void open(Click click, BodyPart part, int page) {
        final Board board = boards.of(click.player());
        board.part = part;
        final List<Look> collected = looks.of(click.player(), part);
        if (collected.isEmpty()) {
            // The board may still show another part, and its links would act on this one.
            click.player().tell(BoardClosed.INSTANCE);
            click.open("900009-02.html");
            return;
        }

        final int pages = Math.ceilDiv(collected.size(), PLACES);
        board.page = Math.clamp(page, 1, pages);
        board.looks = collected.stream()
                .skip((board.page - 1L) * PLACES)
                .limit(PLACES)
                .toList();
        click.openOnBoard(
                "900009-03.html",
                Map.of("title", "Transmog (" + board.page + " of " + pages + ")"),
                placesOf(board.looks));
    }

    private static Map<String, String> placesOf(List<Look> looks) {
        final Map<String, String> places = new HashMap<>();
        for (int place = 1; place <= PLACES; place++) {
            places.put(String.valueOf(place), place <= looks.size() ? show(looks.get(place - 1), place) : "");
        }
        return places;
    }

    private static String show(Look look, int place) {
        return "<center><img src=\"" + look.icon()
                + "\" width=32 height=32><br><a action=\"bypass Script Transmog look " + place + "\">" + look.name()
                + "</a></center>";
    }
}
