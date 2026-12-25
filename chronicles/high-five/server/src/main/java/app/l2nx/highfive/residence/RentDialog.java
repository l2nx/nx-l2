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
package app.l2nx.highfive.residence;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.residences.function.AbstractResidenceFunction;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.partition.WorldPartition;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.StringTokenizer;
import java.util.stream.Collectors;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/** The pages on which the clan that holds a clan hall or a fortress rents what its residence can do. */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class RentDialog {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final String LEVEL = "#";
    private static final String BLUE_LEVEL = "<font color=\"00FFFF\">" + LEVEL + "%</font>";

    public static final RentDialog OF_A_CLAN_HALL = new RentDialog(
            ResidenceKind.CLAN_HALL,
            "data/html/clanHallManager/",
            ServerText.CLAN_HALL_WITHOUT_OWNER,
            List.of(
                    Line.builder()
                            .menu(Menu.RECOVERY)
                            .word("hp")
                            .mark("hp")
                            .rental(Rental.HP)
                            .name("Fireplace (HP Recovery Device)")
                            .use("Provides additional HP recovery for clan members in the clan hall." + BLUE_LEVEL)
                            .build(),
                    Line.builder()
                            .menu(Menu.RECOVERY)
                            .word("mp")
                            .mark("mp")
                            .rental(Rental.MP)
                            .name("Carpet (MP Recovery)")
                            .use("Provides additional MP recovery for clan members in the clan hall." + BLUE_LEVEL)
                            .build(),
                    Line.builder()
                            .menu(Menu.RECOVERY)
                            .word("exp")
                            .mark("exp")
                            .rental(Rental.EXP)
                            .name("Chandelier (EXP Recovery Device)")
                            .use("Restores the Exp of any clan member who is resurrected in the clan hall."
                                    + BLUE_LEVEL)
                            .build(),
                    Line.builder()
                            .menu(Menu.OTHER)
                            .word("item")
                            .mark("item")
                            .rental(Rental.ITEMS)
                            .name("Magic Equipment (Item Production Facilities)")
                            .use("Allow the purchase of special items at fixed intervals.")
                            .build(),
                    Line.builder()
                            .menu(Menu.OTHER)
                            .word("tele")
                            .mark("tele")
                            .rental(Rental.TELEPORT)
                            .name("Mirror (Teleportation Device)")
                            .use("Teleports clan members in a clan hall to the target <font color=\"00FFFF\">Stage "
                                    + LEVEL + "</font> staging area")
                            .build(),
                    Line.builder()
                            .menu(Menu.OTHER)
                            .word("support")
                            .mark("support")
                            .rental(Rental.SUPPORT)
                            .name("Insignia (Supplementary Magic)")
                            .use("Enables the use of supplementary magic.")
                            .build(),
                    Line.builder()
                            .menu(Menu.DECORATION)
                            .word("curtains")
                            .mark("curtain")
                            .rental(Rental.CURTAINS)
                            .name("Curtains (Decoration)")
                            .use("These curtains can be used to decorate the clan hall.")
                            .build(),
                    Line.builder()
                            .menu(Menu.DECORATION)
                            .word("fixtures")
                            .mark("fixture")
                            .rental(Rental.FRONT_PLATFORM)
                            .name("Front Platform (Decoration)")
                            .use("Used to decorate the clan hall.")
                            .build()));

    public static final RentDialog OF_A_FORTRESS = new RentDialog(
            ResidenceKind.FORTRESS,
            "data/html/fortress/",
            ServerText.FORTRESS_WITHOUT_OWNER,
            List.of(
                    Line.builder()
                            .menu(Menu.RECOVERY)
                            .word("hp")
                            .mark("hp")
                            .rental(Rental.HP)
                            .name("(HP Recovery Device)")
                            .use("Provides additional HP recovery for clan members in the fortress." + BLUE_LEVEL)
                            .build(),
                    Line.builder()
                            .menu(Menu.RECOVERY)
                            .word("mp")
                            .mark("mp")
                            .rental(Rental.MP)
                            .name("(MP Recovery)")
                            .use("Provides additional MP recovery for clan members in the fortress." + BLUE_LEVEL)
                            .build(),
                    Line.builder()
                            .menu(Menu.RECOVERY)
                            .word("exp")
                            .mark("exp")
                            .rental(Rental.EXP)
                            .name("(EXP Recovery Device)")
                            .use("Restores the Exp of any clan member who is resurrected in the fortress." + BLUE_LEVEL)
                            .build(),
                    Line.builder()
                            .menu(Menu.OTHER)
                            .word("tele")
                            .mark("tele")
                            .rental(Rental.TELEPORT)
                            .name("Mirror (Teleportation Device)")
                            .use("Teleports clan members in a fort to the target <font color=\"00FFFF\">Stage " + LEVEL
                                    + "</font> staging area")
                            .build(),
                    Line.builder()
                            .menu(Menu.OTHER)
                            .word("support")
                            .mark("support")
                            .rental(Rental.SUPPORT)
                            .name("Insignia (Supplementary Magic)")
                            .use("Enables the use of supplementary magic.")
                            .build()));

    private final ResidenceKind kind;
    private final String folder;
    private final ServerText withoutOwner;
    private final List<Line> lines;

    @RequiredArgsConstructor
    public enum Menu {
        RECOVERY("recovery", "edit_recovery.htm"),
        OTHER("other", "edit_other.htm"),
        DECORATION("deco", "deco.htm");

        private final String word;
        private final String page;

        /** @return {@code null} when the link names none */
        public static Menu of(String word) {
            for (Menu menu : values()) {
                if (menu.word.equalsIgnoreCase(word)) {
                    return menu;
                }
            }
            return null;
        }
    }

    /**
     * One function on the pages.
     *
     * @param word in the links
     * @param mark in the places of the menu page
     * @param use what it is good for, the level written as {@link #LEVEL}
     */
    @Builder(toBuilder = true)
    private record Line(Menu menu, String word, String mark, Rental rental, String name, String use) {
        private String link(String prefix, Object suffix) {
            return "bypass -h npc_%objectId%_manage " + menu.word + " " + prefix + word + suffix;
        }

        private String told(int level) {
            return menu == Menu.RECOVERY ? level + "%" : "Stage " + level;
        }

        private String offered(int level) {
            return menu == Menu.RECOVERY ? level + "%" : "Level " + level;
        }
    }

    /** The residence the pages are about. */
    public interface Residence {
        boolean hasOwner();

        /** 0 for one without grades. */
        int grade();

        /** @return {@code null} when it is not rented */
        AbstractResidenceFunction rented(Rental rental);

        /**
         * @param level 0 to rent it no longer
         * @param added whether nothing of the kind is rented yet
         * @return whether the player could pay
         */
        boolean rent(Player player, Rental rental, int level, int fee, long periodMillis, boolean added);
    }

    /** @param asked what the link says after the menu: nothing for the menu itself */
    public void open(Player player, Npc manager, Residence residence, Menu menu, StringTokenizer asked) {
        WorldPartition.assertOwner();
        final Page page = new Page(player, manager, residence);
        if (asked.hasMoreTokens()) {
            if (!residence.hasOwner()) {
                player.tell(withoutOwner);
                return;
            }

            final String word = asked.nextToken();
            for (Line line : lines) {
                if ((line.menu() == menu) && page.answer(line, word, asked)) {
                    return;
                }
            }
        }
        page.showMenu(menu);
    }

    @RequiredArgsConstructor
    private final class Page {
        private final Player player;
        private final Npc manager;
        private final Residence residence;

        /** @return whether the link was about this function */
        private boolean answer(Line line, String word, StringTokenizer asked) {
            if (word.equalsIgnoreCase(line.word() + "_cancel")) {
                final HtmlDialog html = page("functions-cancel.htm");
                html.replace("%apply%", line.menu().word + " " + line.word() + " 0");
                show(html);
            } else if (word.equalsIgnoreCase("edit_" + line.word())) {
                offer(line, Integer.parseInt(asked.nextToken()));
            } else if (word.equalsIgnoreCase(line.word())) {
                if (asked.hasMoreTokens()) {
                    rent(line, Integer.parseInt(asked.nextToken()));
                }
            } else {
                return false;
            }
            return true;
        }

        private void offer(Line line, int level) {
            final RentTerms terms = termsOf(line);
            final HtmlDialog html = page("functions-apply.htm");
            html.replace("%name%", line.name());
            html.replace("%cost%", terms.feeOf(level) + "</font>Adena /" + terms.days() + " Day</font>)");
            html.replace("%use%", line.use().replace(LEVEL, Integer.toString(level)));
            html.replace("%apply%", line.menu().word + " " + line.word() + " " + level);
            show(html);
        }

        private void rent(Line line, int level) {
            final AbstractResidenceFunction rented = residence.rented(line.rental());
            if ((rented != null) && (rented.getLevel() == level)) {
                final HtmlDialog html = page("functions-used.htm");
                html.replace("%val%", line.told(level));
                show(html);
                return;
            }

            final RentTerms terms = termsOf(line);
            final int fee = level == 0 ? 0 : terms.feeOf(level);
            if (!residence.rent(player, line.rental(), level, fee, terms.periodMillis(), rented == null)) {
                show(page("low_adena.htm"));
                return;
            }
            show(page(level == 0 ? "functions-cancel_confirmed.htm" : "functions-apply_confirmed.htm"));
        }

        private void showMenu(Menu menu) {
            final HtmlDialog html = page(menu.page);
            lines.stream().filter(line -> line.menu() == menu).forEach(line -> fill(html, line));
            show(html);
        }

        private void fill(HtmlDialog html, Line line) {
            final String levels = termsOf(line).levelsAt(residence.grade()).stream()
                    .map(level ->
                            "[<a action=\"" + line.link("edit_", " " + level) + "\">" + line.offered(level) + "</a>]")
                    .collect(Collectors.joining());
            final AbstractResidenceFunction rented = residence.rented(line.rental());
            final String state = line.menu() == Menu.RECOVERY ? line.mark() + "_recovery" : line.mark();
            if (rented == null) {
                html.replace("%" + state + "%", "none");
                html.replace("%" + line.mark() + "_period%", "none");
                html.replace("%change_" + line.mark() + "%", levels);
                return;
            }

            html.replace(
                    "%" + state + "%",
                    line.told(rented.getLevel()) + "</font> (<font color=\"FFAABB\">" + rented.getLease()
                            + "</font>Adena /" + termsOf(line).days() + " Day)");
            html.replace(
                    "%" + line.mark() + "_period%",
                    "Withdraw the fee for the next time at "
                            + Instant.ofEpochMilli(rented.getEndTime())
                                    .atZone(ClockBridge.wallClock().getZone())
                                    .format(DATE_FORMAT));
            html.replace(
                    "%change_" + line.mark() + "%",
                    "[<a action=\"" + line.link("", "_cancel") + "\">Deactivate</a>]" + levels);
        }

        private RentTerms termsOf(Line line) {
            return ResidencePrices.getInstance().of(kind, line.rental());
        }

        private HtmlDialog page(String name) {
            final HtmlDialog html = new HtmlDialog(manager.getObjectId());
            html.setFile(player, folder + name);
            return html;
        }

        private void show(HtmlDialog html) {
            html.replace("%objectId%", String.valueOf(manager.getObjectId()));
            html.replace("%npcId%", String.valueOf(manager.getId()));
            player.showHtml(html);
        }
    }
}
