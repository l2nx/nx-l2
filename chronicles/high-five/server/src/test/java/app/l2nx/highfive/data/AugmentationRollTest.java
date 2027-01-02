/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.augmentation.LifeStone;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.data.xml.OptionData;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.BodyPart;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.AugmentationSettings;
import app.l2nx.highfive.mechanics.options.Options;
import java.io.File;
import java.util.Set;
import java.util.random.RandomGenerator;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPath;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;
import org.w3c.dom.Document;
import org.w3c.dom.NodeList;

/** The second option of a weapon, by the grade of the life stone; the first one goes by the table alone. */
@ExtendWith(ClockBridgeExtension.class)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock("GameSettings.AUGMENTATION")
@ResourceLock("ServerConfig")
class AugmentationRollTest {
    private static final int ROLLS = 100;
    private static final int FIRST_BASE_STAT = 16_341;
    private static final int LAST_BASE_STAT = 16_344;

    private final ChangedSetting<AugmentationSettings> settings = ChangedSetting.of(GameSettings.AUGMENTATION);
    private MockedStatic<OptionData> bridge;
    private File datapackRoot;

    @BeforeEach
    void readTheDatapack() {
        datapackRoot = ServerConfig.DATAPACK_ROOT;
        ServerConfig.DATAPACK_ROOT = new File(".");
        final OptionData options = mock(OptionData.class);
        when(options.getOptions(anyInt())).thenReturn(mock(Options.class));
        bridge = mockStatic(OptionData.class);
        bridge.when(OptionData::getInstance).thenReturn(options);
    }

    @AfterEach
    void restore() {
        bridge.close();
        settings.close();
        ServerConfig.DATAPACK_ROOT = datapackRoot;
    }

    @ParameterizedTest(name = "{0}, life stone {1}: the options of {2} percent")
    @CsvSource({
        "warrior, 8723, 55", "warrior, 8733, 35", "warrior, 8743, 7", "warrior, 8753, 3",
        "mage, 8723, 55", "mage, 8733, 35", "mage, 8743, 7", "mage, 8753, 3"
    })
    void generateRandomAugmentation_shouldTakeTheColorOfTheGrade(String weapon, int stone, int category)
            throws Exception {
        settings.to(
                "colors.no-grade=100,0,0,0",
                "colors.mid-grade=0,100,0,0",
                "colors.high-grade=0,0,100,0",
                "colors.top-grade=0,0,0,100");

        final Set<Integer> actual = secondOptions(weapon.equals("mage"), stone);

        assertThat(actual).isNotEmpty().isSubsetOf(options(weapon, stone, category));
    }

    @ParameterizedTest(name = "life stone {1}, no skill for the {0} grade")
    @CsvSource({"no, 8723", "mid, 8733", "high, 8743", "top, 8753"})
    void generateRandomAugmentation_shouldTakeTheChanceOfTheGrade_withoutTheTable(String grade, int stone) {
        settings.to("weapons-by-table=false", "own.base-stat=100", "own.skill.%s-grade=0".formatted(grade));
        assertThat(secondOptions(false, stone)).allMatch(AugmentationRollTest::isBaseStat);

        settings.to("weapons-by-table=false", "own.base-stat=100", "own.skill.%s-grade=100".formatted(grade));
        assertThat(secondOptions(false, stone)).isNotEmpty().noneMatch(AugmentationRollTest::isBaseStat);
    }

    /** The color shows in the options: another one begins with the roll that the chance no longer covers. */
    @ParameterizedTest(name = "with a skill in {0} percent, the color changes at {1}")
    @CsvSource({"0, 40", "100, 5", "100, 10"})
    void generateRandomAugmentation_shouldTakeTheColorByItsChance_withoutTheTable(int skillPercent, int border) {
        settings.to("weapons-by-table=false", "own.base-stat=0", "own.skill.no-grade=" + skillPercent);

        assertThat(secondOptionAt(border)).isNotEqualTo(secondOptionAt(border - 1));
    }

    /** Every other number drawn is the lowest. */
    private static int secondOptionAt(int roll) {
        final RandomGenerator dice = mock(RandomGenerator.class);
        when(dice.nextInt(100)).thenReturn(roll);
        when(dice.nextInt(anyInt(), anyInt())).thenAnswer(call -> call.getArgument(0));
        final Item weapon = mock(Item.class);
        try (MockedStatic<ClockBridge> clock = mockStatic(ClockBridge.class)) {
            clock.when(ClockBridge::random).thenReturn(dice);
            return new AugmentationData()
                            .generateRandomAugmentation(LifeStone.of(8_723), BodyPart.R_HAND, 8_723, weapon)
                            .getAugmentationId()
                    >>> 16;
        }
    }

    private static boolean isBaseStat(int option) {
        return (option >= FIRST_BASE_STAT) && (option <= LAST_BASE_STAT);
    }

    private static Set<Integer> secondOptions(boolean magic, int stone) {
        final ItemTemplate template = mock(ItemTemplate.class);
        when(template.isMagicWeapon()).thenReturn(magic);
        final Item weapon = mock(Item.class);
        when(weapon.getTemplate()).thenReturn(template);
        final AugmentationData data = new AugmentationData();
        return IntStream.range(0, ROLLS)
                .mapToObj(_ -> data.generateRandomAugmentation(LifeStone.of(stone), BodyPart.R_HAND, stone, weapon))
                .map(rolled -> rolled.getAugmentationId() >>> 16)
                .collect(Collectors.toSet());
    }

    private static Set<Integer> options(String weapon, int stone, int category) throws Exception {
        final Document table = DocumentBuilderFactory.newInstance()
                .newDocumentBuilder()
                .parse(new File("data/stats/augmentation/retailchances.xml"));
        final XPath path = XPathFactory.newInstance().newXPath();
        final NodeList ids = (NodeList) path.evaluate(
                "/list/weapon[@type='%s']/stone[@id='%d']/variation[@id='2']/category[@probability='%d']/augment/@id"
                        .formatted(weapon, stone, category),
                table,
                XPathConstants.NODESET);
        return IntStream.range(0, ids.getLength())
                .mapToObj(i -> Integer.valueOf(ids.item(i).getNodeValue()))
                .collect(Collectors.toSet());
    }
}
