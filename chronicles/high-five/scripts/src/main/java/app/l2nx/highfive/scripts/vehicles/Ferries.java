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
package app.l2nx.highfive.scripts.vehicles;

import static app.l2nx.highfive.vehicle.FerryDock.GIRAN;
import static app.l2nx.highfive.vehicle.FerryDock.GLUDIN;
import static app.l2nx.highfive.vehicle.FerryDock.INNADRIL;
import static app.l2nx.highfive.vehicle.FerryDock.PRIMEVAL_ISLE;
import static app.l2nx.highfive.vehicle.FerryDock.RUNE;
import static app.l2nx.highfive.vehicle.FerryDock.TALKING_ISLAND;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.vehicles.FerryLine.Bell;
import app.l2nx.highfive.vehicle.BoatManager;
import app.l2nx.highfive.vehicle.FerryDock;
import app.l2nx.highfive.vehicle.TimetableStep;
import app.l2nx.highfive.vehicle.VehiclePathPoint;
import app.l2nx.highfive.vehicle.Voyages;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * @author DS
 */
@RequiredArgsConstructor
public final class Ferries implements Script {
    private static final Duration BEFORE_THE_FIRST_STEP = Duration.ofMinutes(3);

    // 919 s.
    private static final VehiclePathPoint[] TALKING_ISLAND_TO_GLUDIN = {
        new VehiclePathPoint(-121385, 261660, -3610, 180, 800),
        new VehiclePathPoint(-127694, 253312, -3610, 200, 800),
        new VehiclePathPoint(-129274, 237060, -3610, 250, 800),
        new VehiclePathPoint(-114688, 139040, -3610, 200, 800),
        new VehiclePathPoint(-109663, 135704, -3610, 180, 800),
        new VehiclePathPoint(-102151, 135704, -3610, 180, 800),
        new VehiclePathPoint(-96686, 140595, -3610, 180, 800),
        new VehiclePathPoint(-95686, 147718, -3610, 180, 800),
        new VehiclePathPoint(-95686, 148718, -3610, 180, 800),
        new VehiclePathPoint(-95686, 149718, -3610, 150, 800)
    };

    // 780 s.
    private static final VehiclePathPoint[] GLUDIN_TO_TALKING_ISLAND = {
        new VehiclePathPoint(-95686, 155514, -3610, 180, 800),
        new VehiclePathPoint(-95686, 185514, -3610, 250, 800),
        new VehiclePathPoint(-60136, 238816, -3610, 200, 800),
        new VehiclePathPoint(-60520, 259609, -3610, 180, 1800),
        new VehiclePathPoint(-65344, 261460, -3610, 180, 1800),
        new VehiclePathPoint(-83344, 261560, -3610, 180, 1800),
        new VehiclePathPoint(-88344, 261660, -3610, 180, 1800),
        new VehiclePathPoint(-92344, 261660, -3610, 150, 1800),
        new VehiclePathPoint(-94242, 261659, -3610, 150, 1800)
    };

    // 868 s.
    private static final VehiclePathPoint[] GIRAN_TO_TALKING_ISLAND = {
        new VehiclePathPoint(51914, 189023, -3610, 150, 800),
        new VehiclePathPoint(60567, 189789, -3610, 150, 800),
        new VehiclePathPoint(63732, 197457, -3610, 200, 800),
        new VehiclePathPoint(63732, 219946, -3610, 250, 800),
        new VehiclePathPoint(62008, 222240, -3610, 250, 1200),
        new VehiclePathPoint(56115, 226791, -3610, 250, 1200),
        new VehiclePathPoint(40384, 226432, -3610, 300, 800),
        new VehiclePathPoint(37760, 226432, -3610, 300, 800),
        new VehiclePathPoint(27153, 226791, -3610, 300, 800),
        new VehiclePathPoint(12672, 227535, -3610, 300, 800),
        new VehiclePathPoint(-1808, 228280, -3610, 300, 800),
        new VehiclePathPoint(-22165, 230542, -3610, 300, 800),
        new VehiclePathPoint(-42523, 235205, -3610, 300, 800),
        new VehiclePathPoint(-68451, 259560, -3610, 250, 800),
        new VehiclePathPoint(-70848, 261696, -3610, 200, 800),
        new VehiclePathPoint(-83344, 261610, -3610, 200, 800),
        new VehiclePathPoint(-88344, 261660, -3610, 180, 800),
        new VehiclePathPoint(-92344, 261660, -3610, 180, 800),
        new VehiclePathPoint(-94242, 261659, -3610, 150, 800)
    };

    // 1398 s.
    private static final VehiclePathPoint[] TALKING_ISLAND_TO_GIRAN = {
        new VehiclePathPoint(-113925, 261660, -3610, 150, 800),
        new VehiclePathPoint(-126107, 249116, -3610, 180, 800),
        new VehiclePathPoint(-126107, 234499, -3610, 180, 800),
        new VehiclePathPoint(-126107, 219882, -3610, 180, 800),
        new VehiclePathPoint(-109414, 204914, -3610, 180, 800),
        new VehiclePathPoint(-92807, 204914, -3610, 180, 800),
        new VehiclePathPoint(-80425, 216450, -3610, 250, 800),
        new VehiclePathPoint(-68043, 227987, -3610, 250, 800),
        new VehiclePathPoint(-63744, 231168, -3610, 250, 800),
        new VehiclePathPoint(-60844, 231369, -3610, 250, 1800),
        new VehiclePathPoint(-44915, 231369, -3610, 200, 800),
        new VehiclePathPoint(-28986, 231369, -3610, 200, 800),
        new VehiclePathPoint(8233, 207624, -3610, 200, 800),
        new VehiclePathPoint(21470, 201503, -3610, 180, 800),
        new VehiclePathPoint(40058, 195383, -3610, 180, 800),
        new VehiclePathPoint(43022, 193793, -3610, 150, 800),
        new VehiclePathPoint(45986, 192203, -3610, 150, 800),
        new VehiclePathPoint(48950, 190613, -3610, 150, 800)
    };

    // 1151 s.
    private static final VehiclePathPoint[] GLUDIN_TO_RUNE = {
        new VehiclePathPoint(-95686, 155514, -3610, 150, 800),
        new VehiclePathPoint(-98112, 159040, -3610, 150, 800),
        new VehiclePathPoint(-104192, 160608, -3610, 200, 1800),
        new VehiclePathPoint(-109952, 159616, -3610, 250, 1800),
        new VehiclePathPoint(-112768, 154784, -3610, 290, 1800),
        new VehiclePathPoint(-114688, 139040, -3610, 290, 1800),
        new VehiclePathPoint(-115232, 134368, -3610, 290, 1800),
        new VehiclePathPoint(-113888, 121696, -3610, 290, 1800),
        new VehiclePathPoint(-107808, 104928, -3610, 290, 1800),
        new VehiclePathPoint(-97152, 75520, -3610, 290, 800),
        new VehiclePathPoint(-85536, 67264, -3610, 290, 1800),
        new VehiclePathPoint(-64640, 55840, -3610, 290, 1800),
        new VehiclePathPoint(-60096, 44672, -3610, 290, 1800),
        new VehiclePathPoint(-52672, 37440, -3610, 290, 1800),
        new VehiclePathPoint(-46144, 33184, -3610, 290, 1800),
        new VehiclePathPoint(-36096, 24928, -3610, 290, 1800),
        new VehiclePathPoint(-33792, 8448, -3610, 290, 1800),
        new VehiclePathPoint(-23776, 3424, -3610, 290, 1000),
        new VehiclePathPoint(-12000, -1760, -3610, 290, 1000),
        new VehiclePathPoint(672, 480, -3610, 290, 1800),
        new VehiclePathPoint(15488, 200, -3610, 290, 1000),
        new VehiclePathPoint(24736, 164, -3610, 290, 1000),
        new VehiclePathPoint(32192, -1156, -3610, 290, 1000),
        new VehiclePathPoint(39200, -8032, -3610, 270, 1000),
        new VehiclePathPoint(44320, -25152, -3610, 270, 1000),
        new VehiclePathPoint(40576, -31616, -3610, 250, 800),
        new VehiclePathPoint(36819, -35315, -3610, 220, 800)
    };

    // 967 s.
    private static final VehiclePathPoint[] RUNE_TO_GLUDIN = {
        new VehiclePathPoint(32750, -39300, -3610, 150, 800),
        new VehiclePathPoint(27440, -39328, -3610, 180, 1000),
        new VehiclePathPoint(21456, -34272, -3610, 200, 1000),
        new VehiclePathPoint(6608, -29520, -3610, 250, 800),
        new VehiclePathPoint(4160, -27828, -3610, 270, 800),
        new VehiclePathPoint(2432, -25472, -3610, 270, 1000),
        new VehiclePathPoint(-8000, -16272, -3610, 220, 1000),
        new VehiclePathPoint(-18976, -9760, -3610, 290, 800),
        new VehiclePathPoint(-23776, 3408, -3610, 290, 800),
        new VehiclePathPoint(-33792, 8432, -3610, 290, 800),
        new VehiclePathPoint(-36096, 24912, -3610, 290, 800),
        new VehiclePathPoint(-46144, 33184, -3610, 290, 800),
        new VehiclePathPoint(-52688, 37440, -3610, 290, 800),
        new VehiclePathPoint(-60096, 44672, -3610, 290, 800),
        new VehiclePathPoint(-64640, 55840, -3610, 290, 800),
        new VehiclePathPoint(-85552, 67248, -3610, 290, 800),
        new VehiclePathPoint(-97168, 85264, -3610, 290, 800),
        new VehiclePathPoint(-107824, 104912, -3610, 290, 800),
        new VehiclePathPoint(-102151, 135704, -3610, 290, 800),
        new VehiclePathPoint(-96686, 140595, -3610, 290, 800),
        new VehiclePathPoint(-95686, 147717, -3610, 250, 800),
        new VehiclePathPoint(-95686, 148218, -3610, 200, 800)
    };

    // 239 s.
    private static final VehiclePathPoint[] RUNE_TO_PRIMEVAL_ISLE = {
        new VehiclePathPoint(32750, -39300, -3610, 180, 800),
        new VehiclePathPoint(27440, -39328, -3610, 250, 1000),
        new VehiclePathPoint(19616, -39360, -3610, 270, 1000),
        new VehiclePathPoint(3840, -38528, -3610, 270, 1000),
        new VehiclePathPoint(1664, -37120, -3610, 270, 1000),
        new VehiclePathPoint(896, -34560, -3610, 180, 1800),
        new VehiclePathPoint(832, -31104, -3610, 180, 180),
        new VehiclePathPoint(2240, -29132, -3610, 150, 1800),
        new VehiclePathPoint(4160, -27828, -3610, 150, 1800),
        new VehiclePathPoint(5888, -27279, -3610, 150, 1800),
        new VehiclePathPoint(7000, -27279, -3610, 150, 1800),
        new VehiclePathPoint(10342, -27279, -3610, 150, 1800)
    };

    // 221 s.
    private static final VehiclePathPoint[] PRIMEVAL_ISLE_TO_RUNE = {
        new VehiclePathPoint(15528, -27279, -3610, 180, 800),
        new VehiclePathPoint(22304, -29664, -3610, 290, 800),
        new VehiclePathPoint(33824, -26880, -3610, 290, 800),
        new VehiclePathPoint(38848, -21792, -3610, 240, 1200),
        new VehiclePathPoint(43424, -22080, -3610, 180, 1800),
        new VehiclePathPoint(44320, -25152, -3610, 180, 1800),
        new VehiclePathPoint(40576, -31616, -3610, 250, 800),
        new VehiclePathPoint(36819, -35315, -3610, 220, 800)
    };

    // 1867 s.
    private static final VehiclePathPoint[] AROUND_INNADRIL = {
        new VehiclePathPoint(105129, 226240, -3610, 150, 800),
        new VehiclePathPoint(90604, 238797, -3610, 150, 800),
        new VehiclePathPoint(74853, 237943, -3610, 150, 800),
        new VehiclePathPoint(68207, 235399, -3610, 150, 800),
        new VehiclePathPoint(63226, 230487, -3610, 150, 800),
        new VehiclePathPoint(61843, 224797, -3610, 150, 800),
        new VehiclePathPoint(61822, 203066, -3610, 150, 800),
        new VehiclePathPoint(59051, 197685, -3610, 150, 800),
        new VehiclePathPoint(54048, 195298, -3610, 150, 800),
        new VehiclePathPoint(41609, 195687, -3610, 150, 800),
        new VehiclePathPoint(35821, 200284, -3610, 150, 800),
        new VehiclePathPoint(35567, 205265, -3610, 150, 800),
        new VehiclePathPoint(35617, 222471, -3610, 150, 800),
        new VehiclePathPoint(37932, 226588, -3610, 150, 800),
        new VehiclePathPoint(42932, 229394, -3610, 150, 800),
        new VehiclePathPoint(74324, 245231, -3610, 150, 800),
        new VehiclePathPoint(81872, 250314, -3610, 150, 800),
        new VehiclePathPoint(101692, 249882, -3610, 150, 800),
        new VehiclePathPoint(107907, 256073, -3610, 150, 800),
        new VehiclePathPoint(112317, 257133, -3610, 150, 800),
        new VehiclePathPoint(126273, 255313, -3610, 150, 800),
        new VehiclePathPoint(128067, 250961, -3610, 150, 800),
        new VehiclePathPoint(128520, 238249, -3610, 150, 800),
        new VehiclePathPoint(126428, 235072, -3610, 150, 800),
        new VehiclePathPoint(121843, 234656, -3610, 150, 800),
        new VehiclePathPoint(120096, 234268, -3610, 150, 800),
        new VehiclePathPoint(118572, 233046, -3610, 150, 800),
        new VehiclePathPoint(117671, 228951, -3610, 150, 800),
        new VehiclePathPoint(115936, 226540, -3610, 150, 800),
        new VehiclePathPoint(113628, 226240, -3610, 150, 800),
        new VehiclePathPoint(111300, 226240, -3610, 150, 800),
        new VehiclePathPoint(111264, 226240, -3610, 150, 800)
    };

    private final BoatManager boats;

    @Override
    public void register(ScriptRegistration on) {
        on.whenLoaded(() -> {
            if (boats.areSwitchedOn()) {
                talkingIslandGludin();
                giranTalkingIsland();
                gludinRune();
                runePrimevalIsle();
                aroundInnadril();
            }
        });
    }

    Vehicle talkingIslandGludin() {
        final FerryLine line = new FerryLine(boats, TALKING_ISLAND, GLUDIN, Bell.ON_THE_FERRY);
        return sail(
                TALKING_ISLAND,
                32768,
                List.of(
                        line.announce(MessageKey.THE_FERRY_WILL_LEAVE_FOR_GLUDIN_HARBOR_IN_FIVE_MINUTES)
                                .thenAfter(Duration.ofMinutes(4)),
                        line.announce(
                                        MessageKey.THE_FERRY_WILL_LEAVE_FOR_GLUDIN_HARBOR_IN_ONE_MINUTE,
                                        MessageKey.THOSE_WISHING_TO_RIDE_THE_FERRY_SHOULD_MAKE_HASTE_TO_GET_ON)
                                .thenAfter(Duration.ofSeconds(40)),
                        line.announce(MessageKey.THE_FERRY_WILL_BE_LEAVING_SOON_FOR_GLUDIN_HARBOR)
                                .thenAfter(Duration.ofSeconds(20)),
                        line.depart(
                                        TALKING_ISLAND,
                                        1074,
                                        TALKING_ISLAND_TO_GLUDIN,
                                        MessageKey.THE_FERRY_IS_LEAVING_FOR_GLUDIN_HARBOR)
                                .thenAfter(Duration.ofMinutes(5)),
                        line.announce(
                                        MessageKey
                                                .THE_FERRY_FROM_TALKING_ISLAND_WILL_ARRIVE_AT_GLUDIN_HARBOR_IN_APPROXIMATELY_10_MINUTES)
                                .thenAfter(Duration.ofMinutes(5)),
                        line.announce(
                                        MessageKey
                                                .THE_FERRY_FROM_TALKING_ISLAND_WILL_BE_ARRIVING_AT_GLUDIN_HARBOR_IN_APPROXIMATELY_5_MINUTES)
                                .thenAfter(Duration.ofMinutes(4)),
                        line.announce(
                                MessageKey
                                        .THE_FERRY_FROM_TALKING_ISLAND_WILL_BE_ARRIVING_AT_GLUDIN_HARBOR_IN_APPROXIMATELY_1_MINUTE),
                        line.comeIn(
                                GLUDIN,
                                150,
                                800,
                                MessageKey.THE_FERRY_FROM_TALKING_ISLAND_TO_GLUDIN_HARBOR_HAS_BEEN_DELAYED),
                        line.arrive(
                                        GLUDIN,
                                        MessageKey.THE_FERRY_HAS_ARRIVED_AT_GLUDIN_HARBOR,
                                        MessageKey
                                                .THE_FERRY_WILL_LEAVE_FOR_TALKING_ISLAND_HARBOR_AFTER_ANCHORING_FOR_TEN_MINUTES)
                                .thenAfter(Duration.ofMinutes(5)),
                        line.announce(MessageKey.THE_FERRY_WILL_LEAVE_FOR_TALKING_ISLAND_HARBOR_IN_FIVE_MINUTES)
                                .thenAfter(Duration.ofMinutes(4)),
                        line.announce(
                                        MessageKey.THE_FERRY_WILL_LEAVE_FOR_TALKING_ISLAND_HARBOR_IN_ONE_MINUTE,
                                        MessageKey.THOSE_WISHING_TO_RIDE_THE_FERRY_SHOULD_MAKE_HASTE_TO_GET_ON)
                                .thenAfter(Duration.ofSeconds(40)),
                        line.announce(MessageKey.THE_FERRY_WILL_BE_LEAVING_SOON_FOR_TALKING_ISLAND_HARBOR)
                                .thenAfter(Duration.ofSeconds(20)),
                        line.depart(
                                        GLUDIN,
                                        1075,
                                        GLUDIN_TO_TALKING_ISLAND,
                                        MessageKey.THE_FERRY_IS_LEAVING_FOR_TALKING_ISLAND_HARBOR)
                                .thenAfter(Duration.ofSeconds(150)),
                        line.announce(
                                        MessageKey
                                                .THE_FERRY_FROM_GLUDIN_HARBOR_WILL_BE_ARRIVING_AT_TALKING_ISLAND_IN_APPROXIMATELY_10_MINUTES)
                                .thenAfter(Duration.ofMinutes(5)),
                        line.announce(
                                        MessageKey
                                                .THE_FERRY_FROM_GLUDIN_HARBOR_WILL_BE_ARRIVING_AT_TALKING_ISLAND_IN_APPROXIMATELY_5_MINUTES)
                                .thenAfter(Duration.ofMinutes(4)),
                        line.announce(
                                MessageKey
                                        .THE_FERRY_FROM_GLUDIN_HARBOR_WILL_BE_ARRIVING_AT_TALKING_ISLAND_IN_APPROXIMATELY_1_MINUTE),
                        line.comeIn(
                                TALKING_ISLAND,
                                150,
                                1800,
                                MessageKey.THE_FERRY_FROM_GLUDIN_HARBOR_TO_TALKING_ISLAND_HAS_BEEN_DELAYED),
                        line.arrive(
                                        TALKING_ISLAND,
                                        MessageKey.THE_FERRY_HAS_ARRIVED_AT_TALKING_ISLAND_HARBOR,
                                        MessageKey
                                                .THE_FERRY_WILL_LEAVE_FOR_GLUDIN_HARBOR_AFTER_ANCHORING_FOR_TEN_MINUTES)
                                .thenAfter(Duration.ofMinutes(5))));
    }

    Vehicle giranTalkingIsland() {
        final FerryLine line = new FerryLine(boats, GIRAN, TALKING_ISLAND, Bell.ON_THE_FERRY);
        return sail(
                GIRAN,
                60800,
                List.of(
                        line.announce(MessageKey.THE_FERRY_WILL_LEAVE_FOR_TALKING_ISLAND_HARBOR_IN_FIVE_MINUTES)
                                .thenAfter(Duration.ofMinutes(4)),
                        line.announce(MessageKey.THE_FERRY_WILL_LEAVE_FOR_TALKING_ISLAND_HARBOR_IN_ONE_MINUTE)
                                .thenAfter(Duration.ofSeconds(40)),
                        line.announce(MessageKey.THE_FERRY_WILL_BE_LEAVING_SOON_FOR_TALKING_ISLAND_HARBOR)
                                .thenAfter(Duration.ofSeconds(20)),
                        line.depart(
                                        GIRAN,
                                        3946,
                                        GIRAN_TO_TALKING_ISLAND,
                                        MessageKey.THE_FERRY_IS_LEAVING_FOR_TALKING_ISLAND_HARBOR,
                                        MessageKey
                                                .THE_FERRY_FROM_GIRAN_HARBOR_WILL_BE_ARRIVING_AT_TALKING_ISLAND_IN_APPROXIMATELY_15_MINUTES)
                                .thenAfter(Duration.ofSeconds(250)),
                        line.announce(
                                        MessageKey
                                                .THE_FERRY_FROM_GIRAN_HARBOR_WILL_BE_ARRIVING_AT_TALKING_ISLAND_IN_APPROXIMATELY_10_MINUTES)
                                .thenAfter(Duration.ofMinutes(5)),
                        line.announce(
                                        MessageKey
                                                .THE_FERRY_FROM_GIRAN_HARBOR_WILL_BE_ARRIVING_AT_TALKING_ISLAND_IN_APPROXIMATELY_5_MINUTES)
                                .thenAfter(Duration.ofMinutes(4)),
                        line.announce(
                                MessageKey
                                        .THE_FERRY_FROM_GIRAN_HARBOR_WILL_BE_ARRIVING_AT_TALKING_ISLAND_IN_APPROXIMATELY_1_MINUTE),
                        line.comeIn(
                                TALKING_ISLAND,
                                150,
                                800,
                                MessageKey.THE_FERRY_FROM_GIRAN_HARBOR_TO_TALKING_ISLAND_HAS_BEEN_DELAYED),
                        line.arrive(
                                        TALKING_ISLAND,
                                        MessageKey.THE_FERRY_HAS_ARRIVED_AT_TALKING_ISLAND_HARBOR,
                                        MessageKey
                                                .THE_FERRY_WILL_LEAVE_FOR_GIRAN_HARBOR_AFTER_ANCHORING_FOR_TEN_MINUTES)
                                .thenAfter(Duration.ofMinutes(5)),
                        line.announce(MessageKey.THE_FERRY_WILL_LEAVE_FOR_GIRAN_HARBOR_IN_FIVE_MINUTES)
                                .thenAfter(Duration.ofMinutes(4)),
                        line.announce(MessageKey.THE_FERRY_WILL_LEAVE_FOR_GIRAN_HARBOR_IN_ONE_MINUTE)
                                .thenAfter(Duration.ofSeconds(40)),
                        line.announce(MessageKey.THE_FERRY_WILL_BE_LEAVING_SOON_FOR_GIRAN_HARBOR)
                                .thenAfter(Duration.ofSeconds(20)),
                        line.depart(
                                        TALKING_ISLAND,
                                        3945,
                                        TALKING_ISLAND_TO_GIRAN,
                                        MessageKey.THE_FERRY_IS_LEAVING_FOR_GIRAN_HARBOR)
                                .thenAfter(Duration.ofSeconds(200)),
                        line.announce(
                                        MessageKey
                                                .THE_FERRY_FROM_TALKING_ISLAND_WILL_BE_ARRIVING_AT_GIRAN_HARBOR_IN_APPROXIMATELY_20_MINUTES)
                                .thenAfter(Duration.ofMinutes(5)),
                        line.announce(
                                        MessageKey
                                                .THE_FERRY_FROM_TALKING_ISLAND_WILL_BE_ARRIVING_AT_GIRAN_HARBOR_IN_APPROXIMATELY_15_MINUTES)
                                .thenAfter(Duration.ofMinutes(5)),
                        line.announce(
                                        MessageKey
                                                .THE_FERRY_FROM_TALKING_ISLAND_WILL_BE_ARRIVING_AT_GIRAN_HARBOR_IN_APPROXIMATELY_10_MINUTES)
                                .thenAfter(Duration.ofMinutes(5)),
                        line.announce(
                                        MessageKey
                                                .THE_FERRY_FROM_TALKING_ISLAND_WILL_BE_ARRIVING_AT_GIRAN_HARBOR_IN_APPROXIMATELY_5_MINUTES)
                                .thenAfter(Duration.ofMinutes(4)),
                        line.announce(
                                MessageKey
                                        .THE_FERRY_FROM_TALKING_ISLAND_WILL_BE_ARRIVING_AT_GIRAN_HARBOR_IN_APPROXIMATELY_1_MINUTE),
                        line.arrive(
                                        GIRAN,
                                        MessageKey.THE_FERRY_HAS_ARRIVED_AT_GIRAN_HARBOR,
                                        MessageKey
                                                .THE_FERRY_WILL_LEAVE_FOR_TALKING_ISLAND_HARBOR_AFTER_ANCHORING_FOR_TEN_MINUTES)
                                .thenAfter(Duration.ofMinutes(5))));
    }

    Vehicle gludinRune() {
        final FerryLine line = new FerryLine(boats, GLUDIN, RUNE, Bell.ON_THE_FERRY);
        return sail(
                GLUDIN,
                16723,
                List.of(
                        line.announce(MessageKey.DEPARTURE_FOR_RUNE_HARBOR_WILL_TAKE_PLACE_IN_FIVE_MINUTES)
                                .thenAfter(Duration.ofMinutes(4)),
                        line.announce(MessageKey.DEPARTURE_FOR_RUNE_HARBOR_WILL_TAKE_PLACE_IN_ONE_MINUTE)
                                .thenAfter(Duration.ofSeconds(40)),
                        line.announce(MessageKey.MAKE_HASTE_WE_WILL_BE_DEPARTING_FOR_GLUDIN_HARBOR_SHORTLY_2)
                                .thenAfter(Duration.ofSeconds(20)),
                        line.depart(
                                        GLUDIN,
                                        7905,
                                        GLUDIN_TO_RUNE,
                                        MessageKey.WE_ARE_NOW_DEPARTING_FOR_GLUDIN_HARBOR_HOLD_ON_AND_ENJOY_THE_RIDE)
                                .thenAfter(Duration.ofSeconds(250)),
                        line.announce(
                                        MessageKey
                                                .THE_FERRY_FROM_GLUDIN_HARBOR_WILL_BE_ARRIVING_AT_RUNE_HARBOR_IN_APPROXIMATELY_15_MINUTES)
                                .thenAfter(Duration.ofMinutes(5)),
                        line.announce(
                                        MessageKey
                                                .THE_FERRY_FROM_GLUDIN_HARBOR_WILL_BE_ARRIVING_AT_RUNE_HARBOR_IN_APPROXIMATELY_10_MINUTES)
                                .thenAfter(Duration.ofMinutes(5)),
                        line.announce(
                                        MessageKey
                                                .THE_FERRY_FROM_GLUDIN_HARBOR_WILL_BE_ARRIVING_AT_RUNE_HARBOR_IN_APPROXIMATELY_5_MINUTES)
                                .thenAfter(Duration.ofMinutes(4)),
                        line.announce(
                                MessageKey
                                        .THE_FERRY_FROM_GLUDIN_HARBOR_WILL_BE_ARRIVING_AT_RUNE_HARBOR_IN_APPROXIMATELY_1_MINUTE),
                        line.comeIn(
                                RUNE,
                                200,
                                800,
                                MessageKey.THE_FERRY_FROM_GLUDIN_HARBOR_TO_RUNE_HARBOR_HAS_BEEN_DELAYED),
                        line.arrive(
                                        RUNE,
                                        MessageKey.WELCOME_TO_RUNE_HARBOR,
                                        MessageKey
                                                .THE_FERRY_WILL_LEAVE_FOR_GLUDIN_HARBOR_AFTER_ANCHORING_FOR_TEN_MINUTES)
                                .thenAfter(Duration.ofMinutes(5)),
                        line.announce(MessageKey.DEPARTURE_FOR_GLUDIN_HARBOR_WILL_TAKE_PLACE_IN_FIVE_MINUTES)
                                .thenAfter(Duration.ofMinutes(4)),
                        line.announce(MessageKey.DEPARTURE_FOR_GLUDIN_HARBOR_WILL_TAKE_PLACE_IN_ONE_MINUTE)
                                .thenAfter(Duration.ofSeconds(40)),
                        line.announce(MessageKey.MAKE_HASTE_WE_WILL_BE_DEPARTING_FOR_GLUDIN_HARBOR_SHORTLY)
                                .thenAfter(Duration.ofSeconds(20)),
                        line.depart(
                                        RUNE,
                                        7904,
                                        RUNE_TO_GLUDIN,
                                        MessageKey.WE_ARE_NOW_DEPARTING_FOR_GLUDIN_HARBOR_HOLD_ON_AND_ENJOY_THE_RIDE)
                                .thenAfter(Duration.ofMinutes(1)),
                        line.announce(
                                        MessageKey
                                                .THE_FERRY_FROM_RUNE_HARBOR_WILL_BE_ARRIVING_AT_GLUDIN_HARBOR_IN_APPROXIMATELY_15_MINUTES)
                                .thenAfter(Duration.ofMinutes(5)),
                        line.announce(
                                        MessageKey
                                                .THE_FERRY_FROM_RUNE_HARBOR_WILL_BE_ARRIVING_AT_GLUDIN_HARBOR_IN_APPROXIMATELY_10_MINUTES)
                                .thenAfter(Duration.ofMinutes(5)),
                        line.announce(
                                        MessageKey
                                                .THE_FERRY_FROM_RUNE_HARBOR_WILL_BE_ARRIVING_AT_GLUDIN_HARBOR_IN_APPROXIMATELY_5_MINUTES)
                                .thenAfter(Duration.ofMinutes(4)),
                        line.announce(
                                MessageKey
                                        .THE_FERRY_FROM_RUNE_HARBOR_WILL_BE_ARRIVING_AT_GLUDIN_HARBOR_IN_APPROXIMATELY_1_MINUTE),
                        line.comeIn(
                                GLUDIN,
                                150,
                                800,
                                MessageKey.THE_FERRY_FROM_RUNE_HARBOR_TO_GLUDIN_HARBOR_HAS_BEEN_DELAYED),
                        line.arrive(
                                        GLUDIN,
                                        MessageKey.THE_FERRY_HAS_ARRIVED_AT_GLUDIN_HARBOR,
                                        MessageKey
                                                .DEPARTURE_FOR_RUNE_HARBOR_WILL_TAKE_PLACE_AFTER_ANCHORING_FOR_TEN_MINUTES)
                                .thenAfter(Duration.ofMinutes(5))));
    }

    Vehicle runePrimevalIsle() {
        final FerryLine line = new FerryLine(boats, RUNE, PRIMEVAL_ISLE, Bell.AT_THE_DOCKS);
        return sail(
                RUNE,
                40785,
                List.of(
                        line.depart(
                                RUNE,
                                8925,
                                RUNE_TO_PRIMEVAL_ISLE,
                                MessageKey.THE_FERRY_IS_NOW_DEPARTING_RUNE_HARBOR_FOR_PRIMEVAL_ISLE),
                        line.arrive(
                                        PRIMEVAL_ISLE,
                                        MessageKey.THE_FERRY_HAS_ARRIVED_AT_PRIMEVAL_ISLE,
                                        MessageKey
                                                .THE_FERRY_WILL_LEAVE_FOR_RUNE_HARBOR_AFTER_ANCHORING_FOR_THREE_MINUTES)
                                .thenAfter(Duration.ofMinutes(3)),
                        line.depart(
                                PRIMEVAL_ISLE,
                                8924,
                                PRIMEVAL_ISLE_TO_RUNE,
                                MessageKey.THE_FERRY_IS_NOW_DEPARTING_PRIMEVAL_ISLE_FOR_RUNE_HARBOR),
                        line.comeIn(
                                RUNE,
                                220,
                                800,
                                MessageKey.THE_FERRY_FROM_PRIMEVAL_ISLE_TO_RUNE_HARBOR_HAS_BEEN_DELAYED),
                        line.arrive(
                                        RUNE,
                                        MessageKey.WELCOME_TO_RUNE_HARBOR,
                                        MessageKey
                                                .THE_FERRY_WILL_LEAVE_FOR_PRIMEVAL_ISLE_AFTER_ANCHORING_FOR_THREE_MINUTES)
                                .thenAfter(Duration.ofMinutes(3))));
    }

    Vehicle aroundInnadril() {
        final FerryLine line = new FerryLine(boats, INNADRIL, INNADRIL, Bell.AT_THE_DOCKS);
        return sail(
                INNADRIL,
                32768,
                List.of(
                        line.announce(MessageKey.THE_INNADRIL_PLEASURE_BOAT_WILL_LEAVE_IN_FIVE_MINUTES)
                                .thenAfter(Duration.ofMinutes(4)),
                        line.announce(MessageKey.THE_INNADRIL_PLEASURE_BOAT_WILL_LEAVE_IN_ONE_MINUTE)
                                .thenAfter(Duration.ofSeconds(40)),
                        line.announce(MessageKey.THE_INNADRIL_PLEASURE_BOAT_WILL_BE_LEAVING_SOON)
                                .thenAfter(Duration.ofSeconds(20)),
                        line.depart(INNADRIL, 0, AROUND_INNADRIL, MessageKey.THE_INNADRIL_PLEASURE_BOAT_IS_LEAVING)
                                .thenAfter(Duration.ofSeconds(650)),
                        line.announce(MessageKey.THE_INNADRIL_PLEASURE_BOAT_WILL_ARRIVE_IN_APPROXIMATELY_20_MINUTES)
                                .thenAfter(Duration.ofMinutes(5)),
                        line.announce(MessageKey.THE_INNADRIL_PLEASURE_BOAT_WILL_ARRIVE_IN_APPROXIMATELY_15_MINUTES)
                                .thenAfter(Duration.ofMinutes(5)),
                        line.announce(MessageKey.THE_INNADRIL_PLEASURE_BOAT_WILL_ARRIVE_IN_APPROXIMATELY_10_MINUTES)
                                .thenAfter(Duration.ofMinutes(5)),
                        line.announce(MessageKey.THE_INNADRIL_PLEASURE_BOAT_WILL_ARRIVE_IN_APPROXIMATELY_5_MINUTES)
                                .thenAfter(Duration.ofMinutes(4)),
                        line.announce(MessageKey.THE_INNADRIL_PLEASURE_BOAT_WILL_ARRIVE_IN_APPROXIMATELY_1_MINUTE),
                        line.arrive(
                                        INNADRIL,
                                        MessageKey
                                                .THE_INNADRIL_PLEASURE_BOAT_HAS_ARRIVED_IT_WILL_ANCHOR_FOR_TEN_MINUTES)
                                .thenAfter(Duration.ofMinutes(5))));
    }

    private Vehicle sail(FerryDock from, int heading, List<TimetableStep> steps) {
        final Location berth = from.getBerth();
        final Vehicle ferry = boats.getNewBoat(berth.getX(), berth.getY(), berth.getZ(), heading);
        boats.holdDock(ferry, from);
        Voyages.keepTimetable(ferry, steps, BEFORE_THE_FIRST_STEP);
        return ferry;
    }
}
