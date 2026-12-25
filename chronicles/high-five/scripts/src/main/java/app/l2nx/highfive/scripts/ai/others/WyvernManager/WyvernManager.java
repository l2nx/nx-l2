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
package app.l2nx.highfive.scripts.ai.others.WyvernManager;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.MountType;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.mount.Mounts;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.siege.SiegeSides;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import lombok.RequiredArgsConstructor;

/**
 * The wyvern managers of the castles, the fortresses and two clan halls turn the strider of the lord into a wyvern for
 * crystals.
 *
 * @author xban1x
 */
@RequiredArgsConstructor
public final class WyvernManager implements Script {
    private static final int[] MANAGERS_OF_CASTLES = {
        35101, // Gludio
        35143, // Dion
        35185, // Giran
        35227, // Oren
        35275, // Aden
        35317, // Innadril
        35364, // Goddard
        35510, // Rune
        35536, // a guard of Schuttgart
        35556, // Schuttgart
    };
    private static final int[] MANAGERS_OF_CLAN_HALLS = {
        35419, // Devastated Castle
        35638, // Fortress of the Dead
    };
    private static final int[] MANAGERS_OF_FORTRESSES = {
        36457, // Shanty Fortress
        36458, // Southern Fortress
        36459, // Hive Fortress
        36460, // Valley Fortress
        36461, // Ivory Fortress
        36462, // Narsell Fortress
        36463, // Bayou Fortress
        36464, // White Sands Fortress
        36465, // Borderland Fortress
        36466, // Swamp Fortress
        36467, // Archaic Fortress
        36468, // Floran Fortress
        36469, // Cloud Mountain
        36470, // Tanor Fortress
        36471, // Dragonspine Fortress
        36472, // Antharas's Fortress
        36473, // Western Fortress
        36474, // Hunter's Fortress
        36475, // Aaru Fortress
        36476, // Demon Fortress
        36477, // Monastic Fortress
    };

    private static final String DUSK_HOLDS_THE_SEAL = "wyvernmanager-dusk.html";

    private static final int WYVERN = 12621;
    private static final Set<Integer> STRIDERS = Set.of(12526, 12527, 12528, 16038, 16039, 16040, 16068, 13197);
    private static final int STRIDER_LEVEL = 55;
    private static final int CRYSTAL_B_GRADE = 1460;
    private static final int WYVERN_FEE = 25;

    private static final Map<String, String> TERMS =
            Map.of("wyvern_fee", String.valueOf(WYVERN_FEE), "strider_level", String.valueOf(STRIDER_LEVEL));

    private final Items items;
    private final SevenSigns sevenSigns;

    private enum Residence {
        CASTLE {
            @Override
            int ownerOf(Npc manager) {
                return manager.getCastle().getOwnerId();
            }

            @Override
            boolean isUnderSiege(Npc manager) {
                return manager.getCastle().getZone().isActive();
            }

            @Override
            String nameOf(Npc manager) {
                return manager.getCastle().getName();
            }
        },
        CLAN_HALL {
            @Override
            int ownerOf(Npc manager) {
                final SiegableHall hall = manager.getConquerableHall();
                return hall == null ? NOBODY : hall.getOwnerId();
            }

            @Override
            boolean isUnderSiege(Npc manager) {
                return manager.getConquerableHall().isInSiege();
            }

            @Override
            String nameOf(Npc manager) {
                return manager.getConquerableHall().getName();
            }
        },
        FORTRESS {
            @Override
            int ownerOf(Npc manager) {
                final Clan owner = manager.getFort().getOwnerClan();
                return owner == null ? NOBODY : owner.getId();
            }

            @Override
            boolean isUnderSiege(Npc manager) {
                return manager.getFort().getZone().isActive();
            }

            @Override
            String nameOf(Npc manager) {
                return manager.getFort().getName();
            }
        };

        private static final int NOBODY = 0;

        /** @return the id of a clan */
        abstract int ownerOf(Npc manager);

        abstract boolean isUnderSiege(Npc manager);

        abstract String nameOf(Npc manager);

        boolean isLord(Player player, Npc manager) {
            return player.isClanLeader() && (player.getClanId() == ownerOf(manager));
        }
    }

    @Override
    public void register(ScriptRegistration on) {
        serve(on, Residence.CASTLE, "wyvernmanager-03.html", MANAGERS_OF_CASTLES);
        serve(on, Residence.CLAN_HALL, "wyvernmanager-03b.html", MANAGERS_OF_CLAN_HALLS);
        serve(on, Residence.FORTRESS, "wyvernmanager-03b.html", MANAGERS_OF_FORTRESSES);
    }

    private void serve(ScriptRegistration on, Residence residence, String help, int[] managers) {
        on.npc(managers)
                .firstTalk(talk -> welcome(residence, talk.player(), talk.npc(), talk::open))
                .link("Return", click -> welcome(residence, click.player(), click.npc(), click::open))
                .link("Help", click -> click.open(help, TERMS))
                .link("RideWyvern", click -> ride(residence, click));
    }

    private void welcome(
            Residence residence, Player player, Npc manager, BiConsumer<String, Map<String, String>> open) {
        if (!residence.isLord(player, manager)) {
            open.accept("wyvernmanager-02.html", TERMS);
        } else if (isForbiddenByDusk(residence)) {
            open.accept(DUSK_HOLDS_THE_SEAL, TERMS);
        } else {
            open.accept(
                    "wyvernmanager-01.html",
                    Map.of(
                            "residence_name",
                            residence.nameOf(manager),
                            "wyvern_fee",
                            String.valueOf(WYVERN_FEE),
                            "strider_level",
                            String.valueOf(STRIDER_LEVEL)));
        }
    }

    private void ride(Residence residence, Click click) {
        if (isForbiddenBySiege(residence, click.player(), click.npc())) {
            click.player().tell(ScriptText.WYVERN_NOT_IN_SIEGE);
        } else if (isForbiddenByDusk(residence)) {
            click.open(DUSK_HOLDS_THE_SEAL, TERMS);
        } else {
            exchangeTheStrider(residence, click);
        }
    }

    /** Only the lord of a castle flies during a siege, not that of a fortress or a clan hall. */
    private static boolean isForbiddenBySiege(Residence residence, Player player, Npc manager) {
        return !GameSettings.MOUNT.get().wyvern().always()
                && !GameSettings.MOUNT.get().wyvern().inSieges()
                && player.isClanLeader()
                && (SiegeSides.takesPartHere(player) || residence.isUnderSiege(manager))
                && ((residence != Residence.CASTLE) || !residence.isLord(player, manager));
    }

    private boolean isForbiddenByDusk(Residence residence) {
        return !GameSettings.MOUNT.get().wyvern().always()
                && (residence == Residence.CASTLE)
                && sevenSigns.isSealValidationPeriod()
                && (sevenSigns.getSealOwner(SevenSigns.SEAL_STRIFE) == SevenSigns.CABAL_DUSK);
    }

    private void exchangeTheStrider(Residence residence, Click click) {
        final Player player = click.player();
        if (!STRIDERS.contains(Mounts.npcIdOf(player)) || (Mounts.levelOf(player) < STRIDER_LEVEL)) {
            if (Mounts.typeOf(player) != MountType.STRIDER) {
                player.tell(MessageKey.YOU_MAY_ONLY_RIDE_A_WYVERN_WHILE_YOU_RE_RIDING_A_STRIDER);
            }
            click.open("wyvernmanager-05.html", TERMS);
        } else if (!residence.isLord(player, click.npc()) || (items.count(player, CRYSTAL_B_GRADE) < WYVERN_FEE)) {
            click.open("wyvernmanager-06.html", TERMS);
        } else {
            Mounts.dismount(player);
            // Who is transformed or cannot lay down the weapon gets no wyvern, and does not pay.
            if (Mounts.mount(player, WYVERN, true)) {
                items.take(player, CRYSTAL_B_GRADE, WYVERN_FEE);
                click.open("wyvernmanager-04.html");
            }
        }
    }
}
