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
package app.l2nx.highfive.scripts.ai.others.CastleCourtMagician;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.scripts.handlers.skill.effects.CallPc;
import app.l2nx.highfive.shop.Multisells;
import app.l2nx.highfive.shop.ShopTerms;
import app.l2nx.highfive.skill.SkillLearning;
import app.l2nx.highfive.skill.SkillTreeKind;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import java.util.List;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;

/**
 * The court magicians of the castles serve the clan that owns theirs: goods, talismans for epaulettes, squad skills and
 * the way through the Clan Gate to the leader.
 *
 * @author St3eT
 */
@RequiredArgsConstructor
public final class CastleCourtMagician implements Script {
    private static final int[] COURT_MAGICIANS = {
        35648, // Gludio
        35649, // Dion
        35650, // Giran
        35651, // Oren
        35652, // Aden
        35653, // Innadril
        35654, // Goddard
        35655, // Rune
        35656, // Schuttgart
    };

    private static final String WELCOME = "courtmagician.html";
    private static final String ONLY_FOR_THE_OWNERS = "courtmagician-01.html";
    private static final String ABOUT_TALISMANS = "courtmagician-03.html";

    private static final int CLAN_GATE = 3632;
    private static final SkillHolder DISPLAY_CLAN_GATE = new SkillHolder(5109, 1);

    private static final int KNIGHTS_EPAULETTE = 9912;
    private static final int PRICE_OF_A_TALISMAN = 10;

    private static final int PERCENT = 100;

    private static final List<TalismanGroup> RARE_TALISMANS = List.of(
            new TalismanGroup(
                    5,
                    List.of(
                            new Talisman(25, 9931), // Red Talisman of Meditation
                            new Talisman(50, 9932), // Blue Talisman - Divine Protection
                            new Talisman(75, 10416), // Blue Talisman - Explosion
                            new Talisman(99, 10417))), // Blue Talisman - Magic Explosion
            new TalismanGroup(
                    15,
                    List.of(
                            new Talisman(20, 9917), // Red Talisman of Minimum Clarity
                            new Talisman(40, 9918), // Red Talisman of Maximum Clarity
                            new Talisman(60, 9928), // Red Talisman of Mental Regeneration
                            new Talisman(80, 9929), // Blue Talisman of Protection
                            new Talisman(99, 9920))), // Blue Talisman of Invisibility
            new TalismanGroup(
                    30,
                    List.of(
                            new Talisman(12, 9916), // Blue Talisman of Defense
                            new Talisman(25, 9923), // Black Talisman - Escape
                            new Talisman(37, 9924), // Blue Talisman of Healing
                            new Talisman(50, 9925), // Red Talisman of Recovery
                            new Talisman(62, 9926), // Blue Talisman of Defense
                            new Talisman(75, 9927), // Blue Talisman of Magic Defense
                            new Talisman(87, 10518), // Red Talisman - Life Force
                            new Talisman(99, 10424)))); // Blue Talisman - Greater Healing

    private static final int[] COMMON_TALISMANS = {
        9914, // Blue Talisman of Power
        9915, // Blue Talisman of Wild Magic
        9920, // Blue Talisman of Invisibility
        9921, // Blue Talisman - Shield Protection
        9922, // Black Talisman - Mending
        9933, // Yellow Talisman of Power
        9934, // Yellow Talisman of Violent Haste
        9935, // Yellow Talisman of Arcane Defense
        9936, // Yellow Talisman of Arcane Power
        9937, // Yellow Talisman of Arcane Haste
        9938, // Yellow Talisman of Accuracy
        9939, // Yellow Talisman of Defense
        9940, // Yellow Talisman of Alacrity
        9941, // Yellow Talisman of Speed
        9942, // Yellow Talisman of Critical Reduction
        9943, // Yellow Talisman of Critical Damage
        9944, // Yellow Talisman of Critical Dodging
        9945, // Yellow Talisman of Evasion
        9946, // Yellow Talisman of Healing
        9947, // Yellow Talisman of CP Regeneration
        9948, // Yellow Talisman of Physical Regeneration
        9949, // Yellow Talisman of Mental Regeneration
        9950, // Grey Talisman of Weight Training
        9952, // Orange Talisman - Hot Springs CP Potion
        9953, // Orange Talisman - Elixir of Life
        9954, // Orange Talisman - Elixir of Mental Strength
        9955, // Black Talisman - Vocalization
        9956, // Black Talisman - Arcane Freedom
        9957, // Black Talisman - Physical Freedom
        9958, // Black Talisman - Rescue
        9959, // Black Talisman - Free Speech
        9960, // White Talisman of Bravery
        9961, // White Talisman of Motion
        9962, // White Talisman of Grounding
        9963, // White Talisman of Attention
        9964, // White Talisman of Bandages
        9965, // White Talisman of Protection
        10418, // White Talisman - Storm
        10420, // White Talisman - Water
        10519, // White Talisman - Earth
        10422, // White Talisman - Light
        10423, // Blue Talisman - Self-Destruction
        10419, // White Talisman - Darkness
    };

    /** The draws beyond the common talismans give a White Talisman - Fire. */
    private static final int DRAWS_OF_THE_COMMON = 46;

    private static final int WHITE_FIRE = 10421;

    private final Items items;
    private final Multisells multisells;
    private final SkillLearning learning;
    private final Casting casting;
    private final Movements movements;

    /** @param last the highest number out of a hundred that gives one of the group */
    private record TalismanGroup(int last, List<Talisman> talismans) {}

    /** @param last the highest number out of a hundred that gives it */
    private record Talisman(int last, int itemId) {}

    @Override
    public void register(ScriptRegistration on) {
        on.npc(COURT_MAGICIANS)
                .firstTalk(this::welcome)
                .link(WELCOME, forTheOwners(click -> click.open(WELCOME)))
                .link(ABOUT_TALISMANS, forTheOwners(click -> click.open(ABOUT_TALISMANS)))
                .link("multisell 90002001", forTheOwners(click -> openList(click, 90002001, false)))
                .link("multisell 90002002", forTheOwners(click -> openList(click, 90002002, false)))
                .link("multisell 90002003", forTheOwners(click -> openList(click, 90002003, false)))
                .link("exc_multisell 90002004", forTheOwners(click -> openList(click, 90002004, true)))
                .link("giveTalisman", forTheOwners(this::giveTalisman))
                .link("squadSkill", forTheOwners(this::teachSquads))
                .link("clanTeleport", forTheOwners(this::sendToTheLeader));
    }

    private void welcome(Talk talk) {
        talk.open(ShopTerms.COURT_MAGICIAN.admit(talk.player(), talk.npc()) ? WELCOME : ONLY_FOR_THE_OWNERS);
    }

    /** The castle or the clan may be lost while the page is open. */
    private static Consumer<Click> forTheOwners(Consumer<Click> handler) {
        return click -> {
            if (ShopTerms.COURT_MAGICIAN.admit(click.player(), click.npc())) {
                handler.accept(click);
            } else {
                click.open(ONLY_FOR_THE_OWNERS);
            }
        };
    }

    private void openList(Click click, int list, boolean onlyOwnItems) {
        multisells.open(click.npc(), click.player(), list, onlyOwnItems, ShopTerms.COURT_MAGICIAN);
    }

    private void giveTalisman(Click click) {
        final Player player = click.player();
        if (items.count(player, KNIGHTS_EPAULETTE) < PRICE_OF_A_TALISMAN) {
            click.open("courtmagician-06.html");
        } else if (items.isBagFull(player)) {
            player.tell(MessageKey.YOUR_INVENTORY_IS_FULL);
        } else {
            final int talisman = drawTalisman();
            items.take(player, KNIGHTS_EPAULETTE, PRICE_OF_A_TALISMAN);
            items.give(player, talisman, 1);
            click.open("courtmagician-04.html");
        }
    }

    private static int drawTalisman() {
        final int group = ClockBridge.random().nextInt(PERCENT);
        for (TalismanGroup rare : RARE_TALISMANS) {
            if (group <= rare.last()) {
                return drawFrom(rare);
            }
        }
        final int common = ClockBridge.random().nextInt(DRAWS_OF_THE_COMMON);
        return common < COMMON_TALISMANS.length ? COMMON_TALISMANS[common] : WHITE_FIRE;
    }

    private static int drawFrom(TalismanGroup group) {
        final int drawn = ClockBridge.random().nextInt(PERCENT);
        return group.talismans().stream()
                .filter(talisman -> drawn < talisman.last())
                .findFirst()
                .orElse(group.talismans().getLast())
                .itemId();
    }

    private void teachSquads(Click click) {
        if (click.player().hasAccess(ClanAccess.MEMBER_FAME)) {
            learning.open(click.player(), SkillTreeKind.SUBPLEDGE, click.npc());
        } else {
            click.open("courtmagician-05.html");
        }
    }

    private void sendToTheLeader(Click click) {
        final Player player = click.player();
        final Player leader = player.getClan().getLeaderPlayer();
        if ((leader == null) || !leader.isAffectedBySkill(CLAN_GATE)) {
            click.open("courtmagician-02.html");
            return;
        }

        // TODO: Custom one, retail does not check it but for sure lets check same conditions like when summon player by
        // skill.
        if (CallPc.checkSummonTargetStatus(player, leader)) {
            casting.cast(click.npc(), player, DISPLAY_CLAN_GATE);
            movements.teleportNear(player, leader.getLocation());
        }
    }
}
