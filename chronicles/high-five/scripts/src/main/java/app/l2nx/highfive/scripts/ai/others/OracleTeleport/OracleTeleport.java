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
package app.l2nx.highfive.scripts.ai.others.OracleTeleport;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.quest.QuestLog;
import app.l2nx.highfive.script.CharacterValue;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.sevensigns.SealedDungeon;
import app.l2nx.highfive.sevensigns.SealedDungeon.Answer;
import app.l2nx.highfive.sevensigns.SevenSignsDungeon;
import app.l2nx.highfive.world.movement.Movements;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;

/**
 * @author Charus
 */
@RequiredArgsConstructor
public final class OracleTeleport implements Script {
    private static final int[] FESTIVAL_GUIDES = {31127, 31128, 31129, 31130, 31131, 31137, 31138, 31139, 31140, 31141};
    private static final int[] RIFT_POSTS = {31488, 31489, 31490, 31491, 31492, 31493};

    private static final List<WayBack> PRIESTS_OF_DAWN = List.of(
            outside(31078, new Location(-80555, 150337, -3040)),
            outside(31079, new Location(-13953, 121404, -2984)),
            outside(31080, new Location(16354, 142820, -2696)),
            outside(31081, new Location(83369, 149253, -3400)),
            outside(31082, new Location(111386, 220858, -3544)),
            outside(31083, new Location(83106, 53965, -1488)),
            outside(31084, new Location(146983, 26595, -2200)),
            outside(31692, new Location(148256, -55454, -2779)),
            outside(31694, new Location(45664, -50318, -800)),
            outside(31997, new Location(86795, -143078, -1341)),
            outside(31168, new Location(115136, 74717, -2608)));
    private static final List<WayBack> PRIESTS_OF_DUSK = List.of(
            outside(31085, new Location(-82368, 151568, -3120)),
            outside(31086, new Location(-14748, 123995, -3112)),
            outside(31087, new Location(18482, 144576, -3056)),
            outside(31088, new Location(81623, 148556, -3464)),
            outside(31089, new Location(112486, 220123, -3592)),
            outside(31090, new Location(82819, 54607, -1520)),
            outside(31091, new Location(147570, 28877, -2264)),
            outside(31693, new Location(149888, -56574, -2979)),
            outside(31695, new Location(44528, -48370, -800)),
            outside(31998, new Location(85129, -142103, -1542)),
            outside(31169, new Location(116642, 77510, -2688)));
    private static final List<WayBack> GATE_KEEPERS = List.of(
            necropolis(31494, new Location(-41572, 209731, -5087)),
            catacomb(31495, new Location(-52872, -250283, -7908)),
            necropolis(31496, new Location(45256, 123906, -5411)),
            catacomb(31497, new Location(46192, 170290, -4981)),
            necropolis(31498, new Location(111273, 174015, -5437)),
            catacomb(31499, new Location(-20604, -250789, -8165)),
            necropolis(31500, new Location(-21726, 77385, -5171)),
            catacomb(31501, new Location(140405, 79679, -5427)),
            necropolis(31502, new Location(-52366, 79097, -4741)),
            necropolis(31503, new Location(118311, 132797, -4829)),
            necropolis(31504, new Location(172185, -17602, -4901)),
            necropolis(31505, new Location(83000, 209213, -5439)),
            catacomb(31506, new Location(-19500, 13508, -4901)),
            catacomb(31507, new Location(12525, -248496, -9580)));
    private static final List<WayBack> ZIGGURATS = List.of(
            outside(31095, new Location(-41561, 209225, -5087)),
            outside(31096, new Location(45242, 124466, -5413)),
            outside(31097, new Location(110711, 174010, -5439)),
            outside(31098, new Location(-22341, 77375, -5173)),
            outside(31099, new Location(-52889, 79098, -4741)),
            outside(31100, new Location(117760, 132794, -4831)),
            outside(31101, new Location(171792, -17609, -4901)),
            outside(31102, new Location(82564, 209207, -5439)),
            necropolis(31103, new Location(-41565, 210048, -5085)),
            necropolis(31104, new Location(45278, 123608, -5411)),
            necropolis(31105, new Location(111510, 174013, -5437)),
            necropolis(31106, new Location(-21489, 77372, -5171)),
            necropolis(31107, new Location(-52016, 79103, -4739)),
            necropolis(31108, new Location(118557, 132804, -4829)),
            necropolis(31109, new Location(172570, -17605, -4899)),
            necropolis(31110, new Location(83347, 209215, -5437)),
            outside(31114, new Location(42495, 143944, -5381)),
            outside(31115, new Location(45666, 170300, -4981)),
            outside(31116, new Location(77138, 78389, -5125)),
            outside(31117, new Location(139903, 79674, -5429)),
            outside(31118, new Location(-20021, 13499, -4901)),
            outside(31119, new Location(113418, 84535, -6541)),
            catacomb(31120, new Location(-52940, -250272, -7907)),
            catacomb(31121, new Location(46499, 170301, -4979)),
            catacomb(31122, new Location(-20280, -250785, -8163)),
            catacomb(31123, new Location(140673, 79680, -5437)),
            catacomb(31124, new Location(-19182, 13503, -4899)),
            catacomb(31125, new Location(12837, -248483, -9579)));
    private static final List<WayBack> WAYS_BACK = Stream.of(PRIESTS_OF_DAWN, PRIESTS_OF_DUSK, GATE_KEEPERS, ZIGGURATS)
            .flatMap(List::stream)
            .toList();
    private static final List<WayBack> WAYS_OUTSIDE =
            WAYS_BACK.stream().filter(way -> !way.inside()).toList();
    private static final Map<Integer, WayBack> WAY_BACK_OF =
            WAYS_BACK.stream().collect(Collectors.toUnmodifiableMap(WayBack::npcId, Function.identity()));

    private static final Location ORACLE_OF_DAWN = new Location(-80157, 111344, -4901);
    private static final Location ORACLE_OF_DUSK = new Location(-81261, 86531, -5157);
    private static final Location RIFT = new Location(-114755, -179466, -6752);

    private static final int DIMENSIONAL_FRAGMENT = 7079;
    private static final int MIN_LEVEL = 20;
    private static final int MOST_QUESTS_AT_A_GATE_KEEPER = 23;
    private static final int MOST_QUESTS_AT_A_ZIGGURAT = 40;
    private static final String NO_ADENA = "ziggurat_noadena.htm";
    private static final SoundPlayed ACCEPTED = new SoundPlayed("ItemSound.quest_accept");

    private static final CharacterValue CAME_FROM = CharacterValue.named("OracleTeleport", "gatekeeper");

    @Builder(toBuilder = true)
    private record WayBack(
            int npcId, Location place, @Nullable SealedDungeon dungeon) {
        boolean inside() {
            return dungeon != null;
        }
    }

    private final Items items;
    private final Movements movements;
    private final SevenSigns sevenSigns;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(idsOf(PRIESTS_OF_DAWN)).talk(talk -> leadToTheOracle(talk, ORACLE_OF_DAWN));
        on.npc(idsOf(PRIESTS_OF_DUSK)).talk(talk -> leadToTheOracle(talk, ORACLE_OF_DUSK));
        on.npc(FESTIVAL_GUIDES)
                .link("Dimensional", this::leadFromTheOracleToTheRift)
                .link("Return", this::leadBack);
        on.npc(RIFT_POSTS).link("Return", this::leadBackFromTheRift).link("Festival", this::leadToTheFestival);
        on.npc(idsOf(GATE_KEEPERS))
                .talk(this::askForHelp)
                .link("5.htm", this::leadToTheRift)
                .link("6.htm", this::tellOfTheFragments);
        on.npc(idsOf(ZIGGURATS)).talk(this::nameThePrice).link("zigurratDimensional", this::leadToTheRiftForAdena);
    }

    private static WayBack necropolis(int npcId, Location place) {
        return outside(npcId, place).toBuilder()
                .dungeon(SealedDungeon.NECROPOLIS)
                .build();
    }

    private static WayBack catacomb(int npcId, Location place) {
        return outside(npcId, place).toBuilder().dungeon(SealedDungeon.CATACOMB).build();
    }

    private static WayBack outside(int npcId, Location place) {
        return WayBack.builder().npcId(npcId).place(place).build();
    }

    private static int[] idsOf(List<WayBack> npcs) {
        return npcs.stream().mapToInt(WayBack::npcId).toArray();
    }

    private void leadToTheOracle(Talk talk, Location oracle) {
        final Player player = talk.player();
        CAME_FROM.set(player, talk.npc().getId());
        player.tell(ACCEPTED);
        teleportToTheOracle(player, oracle);
    }

    private void leadToTheFestival(Click click) {
        final Player player = click.player();
        final long cameFrom = CAME_FROM.of(player);
        if (isAmong(PRIESTS_OF_DAWN, cameFrom)) {
            teleportToTheOracle(player, ORACLE_OF_DAWN);
        } else if (isAmong(PRIESTS_OF_DUSK, cameFrom)) {
            teleportToTheOracle(player, ORACLE_OF_DUSK);
        } else {
            click.open("oracle1.htm");
        }
    }

    private static boolean isAmong(List<WayBack> npcs, long npcId) {
        return npcs.stream().anyMatch(npc -> npc.npcId() == npcId);
    }

    private void teleportToTheOracle(Player player, Location oracle) {
        movements.teleport(player, oracle, 0);
        SevenSignsDungeon.setInside(player, true);
    }

    private void leadFromTheOracleToTheRift(Click click) {
        movements.teleport(click.player(), RIFT, 0);
        click.open("oracle.htm");
    }

    private void askForHelp(Talk talk) {
        if (mayAskAGateKeeper(talk.player(), talk::open)) {
            forget(talk.player());
            talk.open("4.htm");
        }
    }

    private boolean mayAskAGateKeeper(Player player, Consumer<String> open) {
        if (player.getLevel() < MIN_LEVEL) {
            forget(player);
            open.accept("1.htm");
        } else if (QuestLog.startedBy(player).size() > MOST_QUESTS_AT_A_GATE_KEEPER) {
            forget(player);
            open.accept("1a.htm");
        } else if (!items.has(player, DIMENSIONAL_FRAGMENT)) {
            open.accept("3.htm");
        } else {
            return true;
        }
        return false;
    }

    private void leadToTheRift(Click click) {
        if (!mayAskAGateKeeper(click.player(), click::open)) {
            return;
        }
        CAME_FROM.set(click.player(), click.npc().getId());
        movements.teleport(click.player(), RIFT, 0);
        click.open("5a.htm");
    }

    private void tellOfTheFragments(Click click) {
        forget(click.player());
        click.open("6.htm");
    }

    private void nameThePrice(Talk talk) {
        if (mayUseAZiggurat(talk.player(), talk::open)) {
            talk.open("ziggurat.htm");
        }
    }

    private boolean mayUseAZiggurat(Player player, Consumer<String> open) {
        if (player.getLevel() < MIN_LEVEL) {
            open.accept("ziggurat_lowlevel.htm");
        } else if (QuestLog.startedBy(player).size() > MOST_QUESTS_AT_A_ZIGGURAT) {
            player.tell(MessageKey.YOU_HAVE_TOO_MANY_ONGOING_QUESTS);
        } else if (!items.has(player, DIMENSIONAL_FRAGMENT)) {
            open.accept("ziggurat_nofrag.htm");
        } else if (player.getAdena() < priceAt(player.getLevel())) {
            open.accept(NO_ADENA);
        } else {
            return true;
        }
        forget(player);
        return false;
    }

    private void leadToTheRiftForAdena(Click click) {
        final Player player = click.player();
        if (!mayUseAZiggurat(player, click::open)) {
            return;
        }
        if (!items.take(player, Inventory.ADENA_ID, priceAt(player.getLevel()))) {
            forget(player);
            click.open(NO_ADENA);
            return;
        }
        CAME_FROM.set(player, click.npc().getId());
        player.tell(ACCEPTED);
        movements.teleport(player, RIFT, 0);
        click.open("ziggurat_rift.htm");
    }

    /** @param level at least {@link #MIN_LEVEL} */
    private static int priceAt(int level) {
        return switch (level / 10) {
            case 2 -> 2_000;
            case 3 -> 4_500;
            case 4 -> 8_000;
            case 5 -> 12_500;
            case 6 -> 18_000;
            default -> 24_500;
        };
    }

    private void leadBackFromTheRift(Click click) {
        if (leadBack(click)) {
            click.open("rift_back.htm");
        }
    }

    /** @return whether the player is back where they came from, and not at a place drawn by lot */
    private boolean leadBack(Click click) {
        final Player player = click.player();
        final WayBack cameFrom = WAY_BACK_OF.get((int) CAME_FROM.of(player));
        forget(player);
        if ((cameFrom != null) && mayStandAt(player, cameFrom)) {
            sendBack(player, cameFrom);
            return true;
        }
        sendBack(player, WAYS_OUTSIDE.get(ClockBridge.random().nextInt(WAYS_OUTSIDE.size())));
        click.open("rift_back_unknown.htm");
        return false;
    }

    /** Inside by the rule of the gate, as if the player came through it now. */
    private boolean mayStandAt(Player player, WayBack way) {
        return !way.inside() || (way.dungeon().ask(sevenSigns, player) == Answer.COME_IN);
    }

    private void sendBack(Player player, WayBack way) {
        movements.teleport(player, way.place(), 0);
        SevenSignsDungeon.setInside(player, way.inside());
    }

    private static void forget(Player player) {
        CAME_FROM.set(player, 0);
    }
}
