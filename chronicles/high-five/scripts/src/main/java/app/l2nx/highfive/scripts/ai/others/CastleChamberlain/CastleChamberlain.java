/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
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
package app.l2nx.highfive.scripts.ai.others.CastleChamberlain;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.TeleportType;
import app.l2nx.highfive.entity.actor.instance.Merchant;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.manor.CastleManorManager;
import app.l2nx.highfive.manor.view.CropPlanShown;
import app.l2nx.highfive.manor.view.CropProcurementShown;
import app.l2nx.highfive.manor.view.ManorBasicsShown;
import app.l2nx.highfive.manor.view.SeedPlanShown;
import app.l2nx.highfive.manor.view.SeedProductionShown;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Castle.CastleFunction;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.npcservice.NpcService;
import app.l2nx.highfive.npcservice.NpcServices;
import app.l2nx.highfive.residence.CastlePart;
import app.l2nx.highfive.residence.CastlePayments;
import app.l2nx.highfive.residence.RentTerms;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.ManorRequest;
import app.l2nx.highfive.script.NpcHooks;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.sevensigns.SevenSignsSettings;
import app.l2nx.highfive.shop.ShopTerms;
import app.l2nx.highfive.shop.Shops;
import app.l2nx.highfive.siege.CastlesAtWar;
import app.l2nx.highfive.siege.FortContracts;
import app.l2nx.highfive.siege.FortContracts.Answer;
import app.l2nx.highfive.territory.view.TerritoryWarShown;
import app.l2nx.highfive.util.FormatUtil;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.TeleportLists;
import java.time.Duration;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.ObjIntConsumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.ArrayUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;

/**
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class CastleChamberlain implements Script {
    private static final String MAIN = "chamberlain-01.html";
    private static final String NOT_NOW = "chamberlain-08.html";
    private static final String NOT_ENOUGH_ADENA = "chamberlain-09.html";
    private static final String NOT_FOR_YOU = "chamberlain-21.html";
    private static final String NOT_RENTED = "castlefuncdisabled.html";
    private static final String NOT_FOR_DAWN_NOW = "ssq_notdawnorevent.html";
    private static final String CERTIFICATES_SOLD_OUT = "ssq_notenoughticket.html";

    private static final int CROWN = 6841;

    private static final int CASTLE_NAMES = 1_001_000;

    /** As the links number them, from 1 on. */
    private static final List<CastlePart> PARTS =
            List.of(CastlePart.OUTER_DOOR, CastlePart.INNER_DOOR, CastlePart.WALL);

    private static final int[] DOOR_LEVELS = {2, 3, 5};
    private static final int TOWERS = 2;
    private static final int HIGHEST_TRAP = 4;

    private static final int TELEPORT_LEVELS = 2;
    private static final int PLACES_OF_A_LEVEL = 10;

    /** By their number in the links: those of both levels, then those of the lower one, then those of the higher one. */
    private static final List<SkillHolder> BUFFS = List.of(
            new SkillHolder(4342, 2), // Wind Walk Lv.2
            new SkillHolder(4343, 3), // Decrease Weight Lv.3
            new SkillHolder(4344, 3), // Shield Lv.3
            new SkillHolder(4346, 4), // Mental Shield Lv.4
            new SkillHolder(4345, 3), // Might Lv.3
            new SkillHolder(4347, 2), // Bless the Body Lv.2
            new SkillHolder(4349, 1), // Magic Barrier Lv.1
            new SkillHolder(4350, 1), // Resist Shock Lv.1
            new SkillHolder(4348, 2), // Bless the Soul Lv.2
            new SkillHolder(4351, 2), // Concentration Lv.2
            new SkillHolder(4352, 1), // Berserker Spirit Lv.1
            new SkillHolder(4353, 2), // Bless Shield Lv.2
            new SkillHolder(4358, 1), // Guidance Lv.1
            new SkillHolder(4354, 1), // Vampiric Rage Lv.1
            new SkillHolder(4347, 6), // Bless the Body Lv.6
            new SkillHolder(4349, 2), // Magic Barrier Lv.2
            new SkillHolder(4350, 4), // Resist Shock Lv.4
            new SkillHolder(4348, 6), // Bless the Soul Lv.6
            new SkillHolder(4351, 6), // Concentration Lv.6
            new SkillHolder(4352, 2), // Berserker Spirit Lv.2
            new SkillHolder(4353, 6), // Bless Shield Lv.6
            new SkillHolder(4358, 3), // Guidance Lv.3
            new SkillHolder(4354, 4), // Vampiric Rage Lv.4
            new SkillHolder(4355, 1), // Acumen Lv.1
            new SkillHolder(4356, 1), // Empower Lv.1
            new SkillHolder(4357, 1), // Haste Lv.1
            new SkillHolder(4359, 1), // Focus Lv.1
            new SkillHolder(4360, 1)); // Death Whisper Lv.1

    private static final int BUFFS_OF_BOTH_LEVELS = 5;
    private static final int FIRST_BUFF_OF_THE_HIGHER_LEVEL = 14;
    private static final int LOWER_SUPPORT = 5;

    private static final int OWN_CASTLE = -1;

    private enum Function {
        TP(Castle.FUNC_TELEPORT, 9, 1, 2),
        HP(Castle.FUNC_RESTORE_HP, 10, 300, 400),
        MP(Castle.FUNC_RESTORE_MP, 10, 40, 50),
        XP(Castle.FUNC_RESTORE_EXP, 10, 45, 50),
        BF(Castle.FUNC_SUPPORT, 9, 5, 8);

        private final int number;
        private final int effect;

        private final int[] levels;

        Function(int number, int effect, int... levels) {
            this.number = number;
            this.effect = effect;
            this.levels = levels;
        }

        private String effectOf(int level) {
            return line(effect, level);
        }
    }

    private final CastlePayments payments;
    private final CastlesAtWar war;
    private final FortContracts contracts;
    private final SevenSigns sevenSigns;
    private final CastleManorManager manor;
    private final Shops shops;
    private final TeleportLists teleports;
    private final Casting casting;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        for (CastleGrounds grounds : CastleGrounds.values()) {
            final NpcHooks chamberlain = on.npc(grounds.getChamberlain());
            chamberlain
                    .firstTalk(CastleChamberlain::welcome)
                    .pages(
                            MAIN,
                            "manor-help-01.html",
                            "manor-help-02.html",
                            "manor-help-03.html",
                            "manor-help-04.html");
            registerReport(chamberlain, grounds);
            registerSiegeFunctions(chamberlain, grounds);
            registerGates(chamberlain, grounds);
            registerMoney(chamberlain);
            registerRent(chamberlain);
            registerRentedFunctions(chamberlain);
            registerGoods(chamberlain, grounds.getChamberlain());
            chamberlain.link("manor", this::openManor).manorMenu(this::answerManorMenu);
        }
    }

    private static void welcome(Talk talk) {
        talk.open(isLord(talk.player(), talk.npc()) ? MAIN : "chamberlain-04.html");
    }

    private static boolean isLord(Player player, Npc npc) {
        return player.isGM()
                || ((player.getClan() != null)
                        && (player.getClanId() == npc.getCastle().getOwnerId()));
    }

    private static Consumer<Click> forLords(Consumer<Click> handler) {
        return click -> {
            if (isLord(click.player(), click.npc())) {
                handler.accept(click);
            } else {
                click.open(NOT_FOR_YOU);
            }
        };
    }

    private static Consumer<Click> forLords(ClanAccess right, Consumer<Click> handler) {
        return forLords(click -> {
            if (click.player().hasAccess(right)) {
                handler.accept(click);
            } else {
                click.open(NOT_FOR_YOU);
            }
        });
    }

    private static Consumer<Click> forTheLordInPerson(Consumer<Click> handler) {
        return click -> {
            if (click.npc().isMyLord(click.player())) {
                handler.accept(click);
            } else {
                click.open(NOT_FOR_YOU);
            }
        };
    }

    private static Consumer<Click> outsideOfASiege(String pageInASiege, Consumer<Click> handler) {
        return click -> {
            if (castleOf(click).getSiege().isInProgress()) {
                click.open(pageInASiege);
            } else {
                handler.accept(click);
            }
        };
    }

    /** In a war of the territories the lord decides as little about gates, traps and who is inside as in a siege. */
    private Consumer<Click> inPeace(Consumer<Click> handler) {
        return click -> {
            if (war.isFoughtOver(castleOf(click))) {
                click.open(NOT_NOW);
            } else {
                handler.accept(click);
            }
        };
    }

    private static Consumer<Click> page(String name) {
        return click -> click.open(name);
    }

    private static Castle castleOf(Click click) {
        return click.npc().getCastle();
    }

    private static String line(int number, Object... values) {
        final StringBuilder line = new StringBuilder("<fstring");
        for (int i = 0; i < values.length; i++) {
            line.append(" p").append(i + 1).append("=\"").append(values[i]).append('"');
        }
        return line.append('>').append(number).append("</fstring>").toString();
    }

    private void registerReport(NpcHooks chamberlain, CastleGrounds grounds) {
        chamberlain
                .link("receive_report", forTheLordInPerson(outsideOfASiege("chamberlain-07.html", this::report)))
                .link("fort_status", forTheLordInPerson(click -> tellOfTheFortresses(click, grounds)))
                .link("list_siege_clans", forLords(ClanAccess.CASTLE_SIEGE, CastleChamberlain::listSiegeClans))
                .link("list_territory_clans", forLords(ClanAccess.CASTLE_SIEGE, CastleChamberlain::listTerritoryClans));
    }

    private void report(Click click) {
        final Castle castle = castleOf(click);
        final Clan clan = castle.getOwner();
        click.open(
                "chamberlain-02.html",
                Map.of(
                        "clanleadername",
                        clan.getLeaderName(),
                        "clanname",
                        clan.getName(),
                        "castlename",
                        nameOf(castle),
                        "ss_event",
                        switch (sevenSigns.getCurrentPeriod()) {
                            case SevenSigns.PERIOD_COMP_RECRUITING -> "1000509";
                            case SevenSigns.PERIOD_COMPETITION -> "1000507";
                            default -> "1000508";
                        },
                        "ss_avarice",
                        holderOf(SevenSigns.SEAL_AVARICE),
                        "ss_gnosis",
                        holderOf(SevenSigns.SEAL_GNOSIS),
                        "ss_strife",
                        holderOf(SevenSigns.SEAL_STRIFE)));
    }

    private static String nameOf(Castle castle) {
        return String.valueOf(CASTLE_NAMES + castle.getResidenceId());
    }

    private String holderOf(int seal) {
        return switch (sevenSigns.getSealOwner(seal)) {
            case SevenSigns.CABAL_DAWN -> "1000511";
            case SevenSigns.CABAL_DUSK -> "1000510";
            default -> "1000512";
        };
    }

    private void tellOfTheFortresses(Click click, CastleGrounds grounds) {
        final String fortresses = Stream.concat(
                        grounds.getOwnFortresses().stream().map(fortress -> stateOf(fortress, 1300133)),
                        grounds.getBorderFortresses().stream().map(fortress -> stateOf(fortress, 1300134)))
                .collect(Collectors.joining());
        click.open("chamberlain-28.html", Map.of(), Map.of("list", fortresses));
    }

    private String stateOf(int fortress, int kind) {
        final int answer = switch (contracts.answerOf(fortress)) {
            case SIGNED -> 1300124;
            case REFUSED -> 1300122;
            case NONE -> 1300123;
        };
        return line(1_300_000 + fortress) + " (" + line(kind) + ") : <font color=\"00FFFF\">" + line(answer)
                + "</font><br>";
    }

    private static void listSiegeClans(Click click) {
        NpcServices.open(click.player(), NpcService.SIEGE_REGISTRATION, click.npc());
        castleOf(click).getSiege().listRegisterClan(click.player());
    }

    private static void listTerritoryClans(Click click) {
        final Player player = click.player();
        NpcServices.open(player, NpcService.TERRITORY_WAR_REGISTRATION, click.npc());
        player.tell(TerritoryWarShown.of(castleOf(click).getResidenceId(), player));
    }

    private void registerSiegeFunctions(NpcHooks chamberlain, CastleGrounds grounds) {
        final int npcId = grounds.getChamberlain();
        chamberlain
                .link("manage_functions", forLords(outsideOfASiege(NOT_NOW, page("chamberlain-23.html"))))
                .link("siege_functions", forManagers(inPeace(click -> openSiegeFunctions(click, grounds))))
                .link("manage_doors", forManagers(page(npcId + "-du.html")))
                .link("manage_trap", forManagers(page(npcId + "-tu.html")));
        for (int number = 1; number <= PARTS.size(); number++) {
            for (List<Integer> doors : grounds.doorsOf(PARTS.get(number - 1))) {
                registerUpgradesOfDoors(chamberlain, number, doors);
            }
        }
        for (int tower = 0; tower < TOWERS; tower++) {
            registerUpgradesOfTheTrap(chamberlain, tower, grounds);
        }
    }

    private static Consumer<Click> forManagers(Consumer<Click> handler) {
        return forLords(ClanAccess.CASTLE_MANAGE_FUNCTIONS, handler);
    }

    private void openSiegeFunctions(Click click, CastleGrounds grounds) {
        if (grounds.getOwnFortresses().stream().noneMatch(fortress -> contracts.answerOf(fortress) == Answer.SIGNED)) {
            click.open("chamberlain-27.html");
        } else {
            click.open(sevenSigns.isCompResultsPeriod() ? "chamberlain-12.html" : "chamberlain-26.html");
        }
    }

    private void registerUpgradesOfDoors(NpcHooks chamberlain, int number, List<Integer> doors) {
        final CastlePart part = PARTS.get(number - 1);
        final String group = " " + StringUtils.join(doors, ' ');
        chamberlain.link(
                "manage_doors " + number + group,
                forManagers(click ->
                        click.open("chamberlain-13.html", Map.of("type", String.valueOf(number), "doors", group))));
        for (int level : DOOR_LEVELS) {
            final String upgrade = number + " " + level + group;
            chamberlain
                    .link(
                            "upgrade_doors " + upgrade,
                            forManagers(click -> click.open(
                                    "chamberlain-14.html",
                                    Map.of("gate_price", priceOf(part, level), "event", upgrade))))
                    .link(
                            "upgrade_doors_confirm " + upgrade,
                            forManagers(inPeace(click -> reinforce(click, part, level, doors))));
        }
    }

    private String priceOf(CastlePart part, int level) {
        return String.valueOf(payments.priceOf(part, level));
    }

    private void reinforce(Click click, CastlePart part, int level, List<Integer> doors) {
        final Castle castle = castleOf(click);
        final Door first = castle.getDoor(doors.getFirst());
        if (first == null) {
            return;
        }
        if (first.getHpRatio() >= level) {
            click.open("chamberlain-15.html", Map.of("doorlevel", String.valueOf(first.getHpRatio())));
        } else {
            click.open(
                    payments.reinforce(click.player(), castle, part, level, doors)
                            ? "chamberlain-16.html"
                            : NOT_ENOUGH_ADENA);
        }
    }

    private void registerUpgradesOfTheTrap(NpcHooks chamberlain, int tower, CastleGrounds grounds) {
        final String index = String.valueOf(tower);
        final String offer = grounds == CastleGrounds.ADEN ? "chamberlain-17a.html" : "chamberlain-17.html";
        chamberlain.link("manage_trap " + index, forManagers(click -> click.open(offer, Map.of("trapIndex", index))));
        for (int level = 1; level <= HIGHEST_TRAP; level++) {
            final int wanted = level;
            chamberlain
                    .link(
                            "upgrade_trap " + index + " " + level,
                            forManagers(click -> click.open(
                                    "chamberlain-18.html",
                                    Map.of(
                                            "trapIndex",
                                            index,
                                            "level",
                                            String.valueOf(wanted),
                                            "dmgzone_price",
                                            priceOf(CastlePart.TRAP, wanted)))))
                    .link(
                            "upgrade_trap_confirm " + index + " " + level,
                            forManagers(inPeace(click -> layTrap(click, tower, wanted))));
        }
    }

    private void layTrap(Click click, int tower, int level) {
        final Castle castle = castleOf(click);
        final int present = castle.getTrapUpgradeLevel(tower);
        if (present >= level) {
            click.open("chamberlain-19.html", Map.of("dmglevel", String.valueOf(present)));
        } else {
            click.open(
                    payments.layTrap(click.player(), castle, tower, level) ? "chamberlain-20.html" : NOT_ENOUGH_ADENA);
        }
    }

    private void registerGates(NpcHooks chamberlain, CastleGrounds grounds) {
        chamberlain
                .link("doors", forGatekeepers(page(grounds.getChamberlain() + "-d.html")))
                .link("banish_foreigner_show", forLords(ClanAccess.CASTLE_BANISH, inPeace(page("chamberlain-10.html"))))
                .link(
                        "banish_foreigner",
                        forLords(ClanAccess.CASTLE_BANISH, inPeace(CastleChamberlain::banishForeigners)));
        final List<List<Integer>> gates = grounds.gates();
        final List<Integer> all = gates.stream().flatMap(List::stream).toList();
        Stream.concat(gates.stream(), Stream.of(all)).forEach(doors -> {
            final String group = StringUtils.join(doors, ' ');
            chamberlain
                    .link("operate_door 1 " + group, forGatekeepers(click -> operate(click, doors, true)))
                    .link("operate_door 0 " + group, forGatekeepers(click -> operate(click, doors, false)));
        });
    }

    private Consumer<Click> forGatekeepers(Consumer<Click> handler) {
        return forLords(ClanAccess.CASTLE_OPEN_DOOR, inPeace(handler));
    }

    private static void operate(Click click, List<Integer> doors, boolean open) {
        doors.forEach(door -> castleOf(click).openCloseDoor(click.player(), door, open));
        click.open(open ? "chamberlain-05.html" : "chamberlain-06.html");
    }

    private static void banishForeigners(Click click) {
        castleOf(click).banishForeigners();
        click.open("chamberlain-11.html");
    }

    private void registerMoney(NpcHooks chamberlain) {
        chamberlain
                .link("manage_tax", forLords(this::manageTax))
                .link("set_tax", forLords(ClanAccess.CASTLE_VAULT, outsideOfASiege(NOT_NOW, this::setTax)))
                .link("manage_vault", forLords(ClanAccess.CASTLE_VAULT, this::openVault))
                .link("deposit", forLords(ClanAccess.CASTLE_VAULT, this::deposit))
                .link("withdraw", forLords(ClanAccess.CASTLE_VAULT, this::withdraw));
    }

    private void manageTax(Click click) {
        final Castle castle = castleOf(click);
        final String rate = String.valueOf(castle.getTaxPercent());
        // TODO: the rate of tomorrow is always told as 0.
        final String nextRate = "0";
        if (!click.player().hasAccess(ClanAccess.CASTLE_VAULT)) {
            click.open("chamberlain-03.html", Map.of("tax_rate", rate, "next_tax_rate", nextRate));
        } else if (castle.getSiege().isInProgress()) {
            click.open(NOT_NOW);
        } else {
            click.open(
                    "castlesettaxrate.html",
                    Map.of("tax_rate", rate, "next_tax_rate", nextRate, "tax_limit", String.valueOf(highestTax())));
        }
    }

    private int highestTax() {
        return switch (sevenSigns.getSealOwner(SevenSigns.SEAL_STRIFE)) {
            case SevenSigns.CABAL_DAWN -> 25;
            case SevenSigns.CABAL_DUSK -> 5;
            default -> 15;
        };
    }

    private void setTax(Click click) {
        final int rate = NumberUtils.toInt(typedIn(click), -1);
        final int highest = highestTax();
        if ((rate < 0) || (rate > highest)) {
            click.open("castletoohightaxrate.html", Map.of("tax_limit", String.valueOf(highest)));
        } else {
            castleOf(click).setTaxPercent(rate);
            click.open("castleaftersettaxrate.html", Map.of("next_tax_rate", String.valueOf(rate)));
        }
    }

    private static String typedIn(Click click) {
        return ArrayUtils.get(StringUtils.split(click.input()), 0, "0");
    }

    private void openVault(Click click) {
        final Castle castle = castleOf(click);
        click.open(
                "castlemanagevault.html",
                Map.of(
                        "tax_income",
                        FormatUtil.formatAdena(castle.getTreasury()),
                        // TODO: the reserved income is always told as 0.
                        "tax_income_reserved",
                        "0",
                        "seed_income",
                        FormatUtil.formatAdena(incomeOfTheSeeds(castle))));
    }

    private long incomeOfTheSeeds(Castle castle) {
        return GameSettings.MANOR.get().enabled()
                ? manor.getSeedProduction(castle.getResidenceId(), false).stream()
                        .mapToLong(seed -> (seed.getStartAmount() - seed.getAmount()) * seed.getPrice())
                        .sum()
                : 0;
    }

    private void deposit(Click click) {
        payments.deposit(click.player(), castleOf(click), NumberUtils.toLong(typedIn(click)));
        click.open(MAIN);
    }

    private void withdraw(Click click) {
        final Castle castle = castleOf(click);
        final long amount = NumberUtils.toLong(typedIn(click));
        if (payments.withdraw(click.player(), castle, amount)) {
            click.open(MAIN);
        } else {
            click.open(
                    "castlenotenoughbalance.html",
                    Map.of(
                            "tax_income",
                            FormatUtil.formatAdena(castle.getTreasury()),
                            "withdraw_amount",
                            FormatUtil.formatAdena(amount)));
        }
    }

    private void registerRent(NpcHooks chamberlain) {
        chamberlain
                .link("additional_functions", forManagers(page("castletdecomanage.html")))
                .link(
                        "recovery",
                        forManagers(click ->
                                showRent(click, "castledeco-AR01.html", Function.HP, Function.MP, Function.XP)))
                .link("other", forManagers(click -> showRent(click, "castledeco-AE01.html", Function.TP, Function.BF)));
        for (Function function : Function.values()) {
            chamberlain
                    .link(
                            function + " 0",
                            forManagers(click -> click.open(
                                    "castleresetdeco.html", Map.of("AgitDecoSubmit", String.valueOf(function.number)))))
                    .link(rentLink(function, 0), forManagers(click -> rent(click, function, 0)));
            for (int level : function.levels) {
                chamberlain
                        .link(function + " " + level, forManagers(click -> offer(click, function, level)))
                        .link(rentLink(function, level), forManagers(click -> rent(click, function, level)));
            }
        }
    }

    private static String rentLink(Function function, int level) {
        return "set_func " + function.number + " " + level;
    }

    private static void showRent(Click click, String page, Function... functions) {
        final Map<String, String> markup = new HashMap<>();
        for (Function function : functions) {
            final CastleFunction rented = castleOf(click).getFunction(function.number);
            if (rented == null) {
                final String none = line(4);
                markup.put(function + "Depth", none);
                markup.put(function + "Expire", none);
                markup.put(function + "Cost", "");
                markup.put(function + "Reset", "");
            } else {
                markup.put(function + "Depth", function.effectOf(rented.getLevel()));
                markup.put(function + "Expire", dateOfTheNextFee(rented));
                markup.put(
                        function + "Cost",
                        fee(
                                rented.getLease(),
                                Duration.ofMillis(rented.getRate()).toDays()));
                markup.put(
                        function + "Reset",
                        "[<a action=\"bypass -h Script CastleChamberlain " + function + " 0\">Deactivate</a>]");
            }
        }
        click.open(page, Map.of(), markup);
    }

    private static String fee(int adena, long days) {
        return line(6, adena, days);
    }

    private static String dateOfTheNextFee(CastleFunction rented) {
        final ZonedDateTime date = Instant.ofEpochMilli(rented.getEndTime())
                .atZone(ClockBridge.wallClock().getZone());
        return line(5, date.getDayOfMonth(), date.getMonthValue(), date.getYear());
    }

    private void offer(Click click, Function function, int level) {
        final CastleFunction rented = castleOf(click).getFunction(function.number);
        if ((rented != null) && (rented.getLevel() == level)) {
            click.open("castledecoalreadyset.html", Map.of(), Map.of("AgitDecoEffect", function.effectOf(level)));
            return;
        }
        final RentTerms terms = payments.termsOf(function.number);
        click.open(
                "castledeco-0" + function.number + ".html",
                Map.of("AgitDecoSubmit", function.number + " " + level),
                Map.of(
                        "AgitDecoCost",
                        fee(terms.feeOf(level), terms.days()),
                        "AgitDecoEffect",
                        function.effectOf(level)));
    }

    private void rent(Click click, Function function, int level) {
        if (!payments.rent(click.player(), castleOf(click), function.number, level)) {
            click.open(NOT_ENOUGH_ADENA);
        }
    }

    private void registerRentedFunctions(NpcHooks chamberlain) {
        chamberlain
                .link("functions", forLords(ClanAccess.CASTLE_FUNCTIONS, CastleChamberlain::showFunctions))
                .link(
                        "teleport",
                        whenRented(
                                Function.TP,
                                (click, level) -> click.open(click.npc().getId() + "-t" + level + ".html")))
                .link(
                        "buffer",
                        whenRented(Function.BF, (click, level) -> openWithMp(click, "castlebuff-0" + level + ".html")));
        for (int level = 1; level <= TELEPORT_LEVELS; level++) {
            for (int place = 0; place < PLACES_OF_A_LEVEL; place++) {
                chamberlain.link("goto " + level + place, sendTo(level, place));
            }
        }
        for (int number = 0; number < BUFFS.size(); number++) {
            chamberlain.link("cast_buff " + number, castBuff(number));
        }
    }

    private static Consumer<Click> whenRented(Function function, ObjIntConsumer<Click> handler) {
        return forLords(ClanAccess.CASTLE_FUNCTIONS, click -> {
            final CastleFunction rented = castleOf(click).getFunction(function.number);
            if (rented == null) {
                click.open(NOT_RENTED);
            } else {
                handler.accept(click, rented.getLevel());
            }
        });
    }

    private static void showFunctions(Click click) {
        click.open(
                "castledecofunction.html",
                Stream.of(Function.HP, Function.MP, Function.XP)
                        .collect(Collectors.toMap(
                                function -> function + "Depth",
                                function -> String.valueOf(rentedLevel(castleOf(click), function)))));
    }

    private static int rentedLevel(Castle castle, Function function) {
        final CastleFunction rented = castle.getFunction(function.number);
        return rented == null ? 0 : rented.getLevel();
    }

    private static void openWithMp(Click click, String page) {
        click.open(page, Map.of("MPLeft", String.valueOf((int) click.npc().getCurrentMp())));
    }

    private Consumer<Click> sendTo(int level, int place) {
        return whenRented(Function.TP, (click, rented) -> {
            if (rented == level) {
                teleports.send(click.npc(), click.player(), TeleportType.OTHER.name(), place);
            }
        });
    }

    private Consumer<Click> castBuff(int number) {
        final SkillHolder buff = BUFFS.get(number);
        return whenRented(Function.BF, (click, level) -> {
            if (!isOffered(number, level)) {
                return;
            }
            final boolean hasMp = buff.getSkill().getMpConsume() < click.npc().getCurrentMp();
            if (hasMp) {
                casting.cast(click.npc(), click.player(), buff);
            }
            openWithMp(click, hasMp ? "castleafterbuff.html" : "castlenotenoughmp.html");
        });
    }

    private static boolean isOffered(int buff, int level) {
        return (buff < BUFFS_OF_BOTH_LEVELS) || ((buff >= FIRST_BUFF_OF_THE_HIGHER_LEVEL) == (level > LOWER_SUPPORT));
    }

    private void registerGoods(NpcHooks chamberlain, int npcId) {
        final int goods = npcId * 10 + 1;
        chamberlain
                .link("products", CastleChamberlain::showProducts)
                .link("buy " + goods, click -> openShop(click, goods))
                .link("give_crown", outsideOfASiege(NOT_NOW, forTheLordInPerson(this::giveCrown)))
                .link("manors_cert", whileCertificatesAreSold(CastleChamberlain::offerCertificates))
                .link("manors_cert_confirm", whileCertificatesAreSold(this::sellCertificates));
    }

    private static void showProducts(Click click) {
        if (ShopTerms.CASTLE.admit(click.player(), click.npc())) {
            click.open(
                    "chamberlain-22.html",
                    Map.of("npcId", String.valueOf(click.npc().getId())));
        } else {
            click.open(NOT_FOR_YOU);
        }
    }

    private void openShop(Click click, int list) {
        if (!shops.open((Merchant) click.npc(), click.player(), list, ShopTerms.CASTLE)) {
            click.open(NOT_FOR_YOU);
        }
    }

    private void giveCrown(Click click) {
        final Player player = click.player();
        if (items.has(player, CROWN)) {
            click.open("chamberlain-24.html");
        } else {
            click.open(
                    "chamberlain-25.html",
                    Map.of("owner_name", player.getName(), "feud_name", nameOf(castleOf(click))));
            items.give(player, CROWN, 1);
        }
    }

    private Consumer<Click> whileCertificatesAreSold(Consumer<Click> handler) {
        return forTheLordInPerson(outsideOfASiege(NOT_NOW, click -> {
            final SevenSignsSettings.Certificate certificate = certificate();
            if ((sevenSigns.getPlayerCabal(click.player().getObjectId()) != SevenSigns.CABAL_DAWN)
                    || !sevenSigns.isCompetitionPeriod()) {
                click.open(NOT_FOR_DAWN_NOW);
            } else if (castleOf(click).getTicketBuyCount() >= (certificate.perCastle() / certificate.bundle())) {
                click.open(CERTIFICATES_SOLD_OUT);
            } else {
                handler.accept(click);
            }
        }));
    }

    private static SevenSignsSettings.Certificate certificate() {
        return GameSettings.SEVEN_SIGNS.get().certificate();
    }

    private static void offerCertificates(Click click) {
        final SevenSignsSettings.Certificate certificate = certificate();
        final int sold = castleOf(click).getTicketBuyCount() * certificate.bundle();
        click.open(
                "ssq_selldawnticket.html",
                Map.of(
                        "DawnTicketLeft",
                        String.valueOf(certificate.perCastle() - sold),
                        "DawnTicketBundle",
                        String.valueOf(certificate.bundle()),
                        "DawnTicketPrice",
                        String.valueOf(certificate.bundlePrice())));
    }

    private void sellCertificates(Click click) {
        if (!payments.buyCertificates(click.player(), castleOf(click))) {
            click.open(NOT_ENOUGH_ADENA);
        }
    }

    private void openManor(Click click) {
        if (GameSettings.MANOR.get().enabled()) {
            forLords(ClanAccess.CASTLE_MANOR, page("manor.html")).accept(click);
        } else {
            click.player().tell(ScriptText.MANOR_DISABLED);
        }
    }

    private void answerManorMenu(ManorRequest request) {
        final Player player = request.player();
        if (!isLord(player, request.npc()) || !player.hasAccess(ClanAccess.CASTLE_MANOR)) {
            return;
        }
        if (manor.isUnderMaintenance()) {
            player.tell(MessageKey.THE_MANOR_SYSTEM_IS_CURRENTLY_UNDER_MAINTENANCE);
            return;
        }

        final int ownCastle = request.npc().getCastle().getResidenceId();
        final int castle = request.target() == OWN_CASTLE ? ownCastle : request.target();
        switch (request.number()) {
            case 3 -> player.tell(SeedProductionShown.of(castle, request.nextPeriod(), true));
            case 4 -> player.tell(CropProcurementShown.of(castle, request.nextPeriod(), true));
            case 5 -> player.tell(ManorBasicsShown.of(true));
            case 7, 8 -> planManor(player, ownCastle, request.number() == 7);
            default -> {
                // Only a changed client sends another number.
            }
        }
    }

    private void planManor(Player player, int castle, boolean seeds) {
        if (manor.isManorApproved()) {
            player.tell(MessageKey.A_MANOR_CANNOT_BE_SET_UP_BETWEEN_4_30_AM_AND_8_PM);
        } else {
            player.tell(seeds ? SeedPlanShown.of(castle) : CropPlanShown.of(castle));
        }
    }
}
