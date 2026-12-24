/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.geo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.templates.DoorTemplate;
import app.l2nx.highfive.util.StatSet;
import java.io.File;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.NodeList;

class ClosedDoorTest {
    // A castle wall: 700 thick, its middle at x 1,350, 2,000 long.
    private static final int[] CORNERS_X = {1_000, 1_700, 1_700, 1_000};
    private static final int[] CORNERS_Y = {1_000, 1_000, 3_000, 3_000};

    private final Door wall = mock(Door.class);

    @BeforeEach
    void closedWall() {
        when(wall.getX(anyInt())).thenAnswer(call -> CORNERS_X[call.<Integer>getArgument(0)]);
        when(wall.getY(anyInt())).thenAnswer(call -> CORNERS_Y[call.<Integer>getArgument(0)]);
        when(wall.getX()).thenReturn(1_350);
        when(wall.getY()).thenReturn(2_000);
        when(wall.getZMin()).thenReturn(-100);
        when(wall.getZMax()).thenReturn(500);
        when(wall.checkCollision()).thenReturn(true);
    }

    private boolean isBarred(int fromX, int fromY, int toX, int toY) {
        return ClosedDoor.barsTheWay(wall, new GeoPoint(fromX, fromY, 0), new GeoPoint(toX, toY, 0), 0);
    }

    private DoorTemplate closed(String name) throws Exception {
        final DoorTemplate template = template(name);
        when(wall.getX()).thenReturn(template.getX());
        when(wall.getY()).thenReturn(template.getY());
        when(wall.getDepthSide()).thenReturn(template.getDepthSide());
        when(wall.getX(anyInt())).thenAnswer(call -> template.getNodeX()[call.<Integer>getArgument(0)]);
        when(wall.getY(anyInt())).thenAnswer(call -> template.getNodeY()[call.<Integer>getArgument(0)]);

        return template;
    }

    private DoorTemplate template(String name) throws Exception {
        final NodeList all = DocumentBuilderFactory.newInstance()
                .newDocumentBuilder()
                .parse(new File("data/Doors.xml"))
                .getElementsByTagName("door");
        for (int i = 0; i < all.getLength(); i++) {
            final NamedNodeMap attributes = all.item(i).getAttributes();
            if (name.equals(attributes.getNamedItem("name").getNodeValue())) {
                final StatSet set = new StatSet();
                for (int j = 0; j < attributes.getLength(); j++) {
                    set.set(attributes.item(j).getNodeName(), attributes.item(j).getNodeValue());
                }
                return new DoorTemplate(set);
            }
        }
        throw new AssertionError("no door " + name);
    }

    @Nested
    class BarsTheWay {
        @ParameterizedTest(name = "{0}: {1},{2} to {3},{4}")
        @CsvSource({
            "from outside into the wall, 900, 2000, 1100, 2000, true",
            "from outside through the wall, 900, 2000, 1800, 2000, true",
            "past the end of the wall, 900, 900, 1800, 900, false",
            "back out of the wall on its own side, 1300, 2000, 900, 2000, false",
            "back out at a slant, 1300, 2000, 800, 3500, false",
            "a step within its own half, 1300, 2000, 1340, 2000, false",
            "a step across the middle, 1300, 2000, 1360, 2000, true",
            "out on the other side, 1300, 2000, 1800, 2000, true",
            "the same from the other half, 1400, 2000, 900, 2000, true",
            "back out of the other half, 1400, 2000, 1800, 2000, false"
        })
        void barsTheWay_shouldLetOutOfAWall_butNotThroughIt(
                String way, int fromX, int fromY, int toX, int toY, boolean barred) {
            assertThat(isBarred(fromX, fromY, toX, toY)).as(way).isEqualTo(barred);
        }

        /** Of these walls the depth is about the width, so the shape says little about the way through. */
        @ParameterizedTest(name = "{0}")
        @CsvSource({
            "schutt_castle_wall_001, 1, 0",
            "schutt_castle_wall_002, 1, 0",
            "godad_castle_wall_001, 1, 0",
            "godad_castle_wall_002, 1, 0",
            "rune_castle_wall_003, -0.37, 0.93"
        })
        void barsTheWay_shouldKnowTheWayThroughAWall(String name, double x, double y) throws Exception {
            final DoorTemplate template = closed(name);

            for (int side : new int[] {-1, 1}) {
                final int fromX = template.getX() + (int) (side * 75 * x);
                final int fromY = template.getY() + (int) (side * 75 * y);
                assertThat(isBarred(fromX, fromY, fromX + (int) (side * 900 * x), fromY + (int) (side * 900 * y)))
                        .as("back out")
                        .isFalse();
                assertThat(isBarred(fromX, fromY, fromX - (int) (side * 900 * x), fromY - (int) (side * 900 * y)))
                        .as("through")
                        .isTrue();
            }
        }

        /** Its place is at the end where the other leaf begins, so half of the leaf was no door from inside. */
        @ParameterizedTest(name = "{0} units along the leaf")
        @ValueSource(ints = {10, 65, 120})
        void barsTheWay_shouldBarTheWholeLeafOfAGate(int along) throws Exception {
            final DoorTemplate leaf = closed("gludio_castle_outter_001");
            final int x = leaf.getX() + along;
            final int y = leaf.getY();

            assertThat(isBarred(x, y - 4, x, y + 200)).as("through").isTrue();
            assertThat(isBarred(x, y - 4, x, y - 200)).as("back out").isFalse();
        }

        @Test
        void barsTheWay_shouldLetThrough_whenTheDoorIsOpen() {
            when(wall.isOpen()).thenReturn(true);

            assertThat(isBarred(900, 2_000, 1_800, 2_000)).isFalse();
            assertThat(isBarred(1_300, 2_000, 1_800, 2_000)).isFalse();
        }
    }

    @Nested
    class PlaceBefore {
        /** The place of the wall is in its middle, 350 behind each face. */
        @ParameterizedTest(name = "from {0},{1} with a reach of {2}: {3},{4}")
        @CsvSource({
            "500, 2000, 400, 955, 2000",
            "2200, 2000, 400, 1745, 2000",
            "500, 3500, 400, 980, 2138",
            "500, 2900, 1300, 500, 2900"
        })
        void placeBefore_shouldBeTheFirstOnItsOwnSide_withinReach(int fromX, int fromY, int reach, int x, int y) {
            assertThat(ClosedDoor.placeBefore(wall, new GeoPoint(fromX, fromY, 7), reach))
                    .isEqualTo(new GeoPoint(x, y, 7));
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource({
            "too short a reach, 500, 2000, 355",
            "beside the wall, 1350, 500, 400",
            "in the wall, 1100, 2000, 400"
        })
        void placeBefore_shouldBeNone(String why, int fromX, int fromY, int reach) {
            assertThat(ClosedDoor.placeBefore(wall, new GeoPoint(fromX, fromY, 0), reach))
                    .as(why)
                    .isNull();
        }

        @Test
        void placeBefore_shouldBeNone_whenTheDoorIsOpen() {
            when(wall.isOpen()).thenReturn(true);

            assertThat(ClosedDoor.placeBefore(wall, new GeoPoint(500, 2_000, 0), 400))
                    .isNull();
        }

        /** Of these the first has no depth, the second leaves 16 between its face and the end of the reach. */
        @ParameterizedTest(name = "{0}")
        @CsvSource({"gludio_castle_small_001, 69", "fortress_1820_001, 69"})
        void placeBefore_shouldBeOutsideTheBox_howeverThinOrThickItIs(String name, int reach) throws Exception {
            final DoorTemplate template = closed(name);
            for (int angle = 15; angle < 360; angle += 30) {
                final GeoPoint from = new GeoPoint(
                        template.getX() + (int) (600 * Math.cos(Math.toRadians(angle))),
                        template.getY() + (int) (600 * Math.sin(Math.toRadians(angle))),
                        0);

                final GeoPoint place = ClosedDoor.placeBefore(wall, from, reach);

                assertThat(place).as("from %d degrees", angle).isNotNull();
                assertThat(ClosedDoor.crossesFaces(wall, from, place, 0, 1))
                        .as("from %d degrees", angle)
                        .isFalse();
                assertThat(Math.hypot((double) place.x() - template.getX(), (double) place.y() - template.getY()))
                        .isLessThan(reach);
            }
        }

        /** Its place is at the outer end, where the hinge is. */
        @ParameterizedTest(name = "from {0} beside its place")
        @ValueSource(ints = {-600, 0, 120, 600})
        void placeBefore_shouldBeBeforeTheLeafOfAGate(int aside) throws Exception {
            final DoorTemplate leaf = closed("gludio_castle_outter_001");
            final int reach = 69;

            final GeoPoint place =
                    ClosedDoor.placeBefore(wall, new GeoPoint(leaf.getX() + aside, leaf.getY() + 600, 0), reach);

            assertThat(place.y() - leaf.getY()).isBetween(7, reach);
            assertThat(Math.hypot((double) place.x() - leaf.getX(), (double) place.y() - leaf.getY()))
                    .isLessThan(reach);
        }
    }
}
