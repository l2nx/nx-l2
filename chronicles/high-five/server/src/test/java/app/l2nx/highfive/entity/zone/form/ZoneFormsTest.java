/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.zone.form;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.highfive.entity.zone.ZoneForm;
import java.io.StringReader;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;

class ZoneFormsTest {
    private static final String CORNERS = "<node X='0' Y='0'/><node X='100' Y='100'/>";

    @ParameterizedTest(name = "{0}")
    @CsvSource(
            delimiter = '|',
            value = {
                "shape='Cuboid'            | <node X='0' Y='0'/><node X='100' Y='100'/>",
                "shape='NPoly'             | <node X='0' Y='0'/><node X='0' Y='100'/><node X='100' Y='100'/>",
                "                          | <node x='0' y='0'/><node x='0' y='100'/><node x='100' y='100'/>",
                "shape='Cylinder' rad='90' | <node X='0' Y='100'/>"
            })
    void read_shouldMakeTheShape(String shape, String points) throws Exception {
        final ZoneForm form = ZoneForms.read(zone(shape == null ? "" : shape, points));

        assertThat(form.isInsideZone(20, 80, 0)).isTrue();
        assertThat(form.isInsideZone(20, 80, 60)).isFalse();
        assertThat(form.isInsideZone(500, 80, 0)).isFalse();
    }

    @ParameterizedTest(name = "{0}: {2}")
    @CsvSource(
            delimiter = '|',
            value = {
                "shape='Cuboid'            | <node X='0' Y='0'/>  | two points, not 1",
                "shape='NPoly'             |                      | three points or more, not 0",
                "shape='Cylinder' rad='90' |                      | one point, not 0",
                "shape='Cylinder' rad='0'  | <node X='0' Y='0'/>  | above 0, not 0",
                "shape='Cylinder'          | <node X='0' Y='0'/>  | rad is missing",
                "shape='Cuboid'            | <node X='0'/>        | Y is missing",
                "shape='Ball'              | <node X='0' Y='0'/>  | no shape Ball"
            })
    void read_shouldRefuse_whatMakesNoShape(String shape, String points, String mistake) throws Exception {
        final Node zone = zone(shape, points == null ? "" : points);

        assertThatThrownBy(() -> ZoneForms.read(zone)).hasMessageContaining(mistake);
    }

    @Test
    void read_shouldRefuse_whenTheHeightIsMissing() throws Exception {
        final Node zone = parse("<zone shape='Cuboid'>" + CORNERS + "</zone>");

        assertThatThrownBy(() -> ZoneForms.read(zone)).hasMessage("minZ is missing");
    }

    private static Node zone(String shape, String points) throws Exception {
        return parse("<zone minZ='-50' maxZ='50' " + shape + ">" + points + "</zone>");
    }

    private static Node parse(String xml) throws Exception {
        return DocumentBuilderFactory.newInstance()
                .newDocumentBuilder()
                .parse(new InputSource(new StringReader(xml)))
                .getDocumentElement();
    }
}
