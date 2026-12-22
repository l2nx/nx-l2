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
import app.l2nx.highfive.entity.actor.instance.Door;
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
                        set.set(
                                attributes.item(j).getNodeName(),
                                attributes.item(j).getNodeValue());
                    }
                    return new DoorTemplate(set);
                }
            }
            throw new AssertionError("no door " + name);
        }

        @Test
        void barsTheWay_shouldLetThrough_whenTheDoorIsOpen() {
            when(wall.isOpen()).thenReturn(true);

            assertThat(isBarred(900, 2_000, 1_800, 2_000)).isFalse();
            assertThat(isBarred(1_300, 2_000, 1_800, 2_000)).isFalse();
        }
    }
}
