/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.xml.EnchantSkillGroupsData;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.handler.EffectHandler;
import app.l2nx.highfive.mechanics.effects.AbstractEffect;
import app.l2nx.highfive.mechanics.skill.EffectScope;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.io.File;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.w3c.dom.Document;
import org.xml.sax.InputSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class DocumentSkillTest {
    private static final int STEPS_OF_GROUP_1 = 30;
    private static final int STEPS_OF_GROUP_5 = 15;
    private static final int STEPS_OF_GROUP_6 = 15;

    @BeforeEach
    void registerTheEffect() {
        WorldLoopExtension.runInPass(() -> EffectHandler.getInstance().registerHandler(Noted.class));
    }

    @AfterEach
    void removeTheEffect() {
        WorldLoopExtension.runInPass(() -> EffectHandler.getInstance().removeHandler(Noted.class));
    }

    /** An effect that keeps what the reader has given it. */
    public static class Noted extends AbstractEffect {
        private final String note;

        public Noted(StatSet set, StatSet params) {
            super(set, params);
            note = params.getString("note");
        }
    }

    @Nested
    class WithoutRoutes {
        @ParameterizedTest(name = "level {0}")
        @CsvSource({"1, 10, 40, first, 20", "2, 20, 60, second, 40"})
        void parse_shouldGiveEachLevelItsOwnValues(
                int level, double power, int castRange, String note, int requiredLevel) {
            final List<Skill> skills = parse("""
                <skill id="1" name="Plain" levels="2">
                    <table name="#power">10 20</table>
                    <table name="#note">first second</table>
                    <table name="#level">20 40</table>
                    <operateType>A1</operateType>
                    <set name="power" val="#power" />
                    <castRange levelValues="40 60" />
                    <reuseDelay>3000</reuseDelay>
                    <conditions msg="Too young."><player level="#level" /></conditions>
                    <effects><effect name="Noted"><note>#note</note></effect></effects>
                </skill>
                """);

            assertThat(skills).extracting(Skill::getLevel).containsExactly(1, 2);
            final Skill actual = skills.get(level - 1);
            assertThat(actual.getPower()).isEqualTo(power);
            assertThat(actual.getCastRange()).isEqualTo(castRange);
            assertThat(actual.getReuseDelay()).isEqualTo(3000);
            assertThat(notes(actual)).isEqualTo(Map.of(EffectScope.GENERAL, List.of(note)));
            assertThat(requiredLevel(actual)).isEqualTo(requiredLevel);
        }

        @Test
        void parse_shouldMakeTheEffectsPassive_whenTheSkillIs() {
            final List<Skill> skills = parse("""
                <skill id="1" name="Passive" levels="1">
                    <operateType>P</operateType>
                    <effects><effect name="Noted"><note>passive</note></effect></effects>
                </skill>
                """);

            assertThat(notes(skills.getFirst())).isEqualTo(Map.of(EffectScope.PASSIVE, List.of("passive")));
        }

        @Test
        void parse_shouldNameTheSkill_whenItCannotBeRead() {
            assertThatThrownBy(() -> parse("""
                    <skill id="7" name="Broken" levels="1"><table name="power">10</table></skill>
                    """))
                    .hasMessageContaining("the skill 7:")
                    .hasMessageContaining("Table name must start with #");
        }
    }

    @Nested
    class WithRoutes {
        // A number of a step is the route in thousands, what it is for in hundreds, and the step.
        private static final String ENCHANTED = """
            <skill id="2" name="Enchanted" levels="2" enchantGroup1="5" enchantGroup4="1" enchantGroup8="6">
                <table name="#power">10 20</table>
                <table name="#power1">%s</table>
                <table name="#power4">%s</table>
                <table name="#power8">%s</table>
                <table name="#reuseDelay">3000 2000</table>
                <table name="#note">first second</table>
                <table name="#note4">%s</table>
                <table name="#level">20 40</table>
                <table name="#level4">%s</table>
                <operateType>A1</operateType>
                <power>#power</power>
                <castRange levelValues="40 60" subLevel1Values="%s" subLevel4Values="%s" subLevel8Values="%s" />
                <set name="reuseDelay" val="#reuseDelay" />
                <magicLevel>#level</magicLevel>
                <enchant1 name="power">#power1</enchant1>
                <enchant4 name="power">#power4</enchant4>
                <enchant8 name="power">#power8</enchant8>
                <conditions msg="Too young."><player level="#level" /></conditions>
                <enchant4conditions msg="Too young."><player level="#level4" /></enchant4conditions>
                <effects><effect name="Noted"><note>#note</note></effect></effects>
                <selfEffects><effect name="Noted"><note>#note</note></effect></selfEffects>
                <enchant4effects><effect name="Noted"><note>#note4</note></effect></enchant4effects>
            </skill>
            """.formatted(
                        steps(1000, STEPS_OF_GROUP_5),
                        steps(4000, STEPS_OF_GROUP_1),
                        steps(8000, STEPS_OF_GROUP_6),
                        steps(4200, STEPS_OF_GROUP_1),
                        steps(50, STEPS_OF_GROUP_1),
                        steps(1100, STEPS_OF_GROUP_5),
                        steps(4100, STEPS_OF_GROUP_1),
                        steps(8100, STEPS_OF_GROUP_6));

        @Test
        void parse_shouldPutTheRoutesBehindTheLevels_inTheirOrder() {
            final List<Integer> expected = new ArrayList<>(List.of(1, 2));
            IntStream.rangeClosed(101, 100 + STEPS_OF_GROUP_5).forEach(expected::add);
            IntStream.rangeClosed(401, 400 + STEPS_OF_GROUP_1).forEach(expected::add);
            IntStream.rangeClosed(801, 800 + STEPS_OF_GROUP_6).forEach(expected::add);

            assertThat(parse(ENCHANTED)).extracting(Skill::getLevel).isEqualTo(expected);
        }

        @ParameterizedTest(name = "level {0}")
        @CsvSource({
            "101, 1001, 1101",
            "115, 1015, 1115",
            "401, 4001, 4101",
            "430, 4030, 4130",
            "801, 8001, 8101",
            "815, 8015, 8115"
        })
        void parse_shouldTakeTheNumbersOfTheStep_andTheOthersFromTheLastLevel(int level, double power, int castRange) {
            final Skill actual = level(level, parse(ENCHANTED));

            assertThat(actual.getPower()).isEqualTo(power);
            assertThat(actual.getCastRange()).isEqualTo(castRange);
            assertThat(actual.getReuseDelay()).isEqualTo(2000);
            assertThat(actual.getMagicLevel()).isEqualTo(40);
        }

        @ParameterizedTest(name = "level {0}")
        @CsvSource({
            "101, second, 40",
            "115, second, 40",
            "401, 4201, 51",
            "430, 4230, 80",
            "801, second, 40",
            "815, second, 40"
        })
        void parse_shouldTakeConditionsAndEffectsFromTheLastLevel_whenTheRouteNamesNone(
                int level, String note, int requiredLevel) {
            final Skill actual = level(level, parse(ENCHANTED));

            assertThat(notes(actual))
                    .isEqualTo(Map.of(EffectScope.GENERAL, List.of(note), EffectScope.SELF, List.of("second")));
            assertThat(requiredLevel(actual)).isEqualTo(requiredLevel);
        }

        @ParameterizedTest(name = "route {0}")
        @ValueSource(ints = {1, 2, 3, 4, 5, 6, 7, 8})
        void parse_shouldTakeTheStartEffectsFromTheLastLevel_whateverElseTheRouteNames(int route) {
            final List<Skill> skills = parse("""
                <skill id="3" name="Start" levels="1" enchantGroup%1$d="5">
                    <operateType>A1</operateType>
                    <startEffects><effect name="Noted"><note>start</note></effect></startEffects>
                    <enchant%1$dchannelingEffects><effect name="Noted"><note>channeling</note></effect></enchant%1$dchannelingEffects>
                </skill>
                """.formatted(route));

            assertThat(notes(level((route * 100) + 1, skills)))
                    .isEqualTo(
                            Map.of(EffectScope.START, List.of("start"), EffectScope.CHANNELING, List.of("channeling")));
        }

        @ParameterizedTest(name = "level {0}")
        @CsvSource({"1, level", "101, route"})
        void parse_shouldPutEachKindOfEffectsIntoItsScope(int level, String note) {
            final List<Skill> skills =
                    parse("""
                <skill id="4" name="All" levels="1" enchantGroup1="5">
                    <operateType>A1</operateType>
                    %s
                    %s
                </skill>
                """.formatted(effectsOfEachKind("", "level"), effectsOfEachKind("enchant1", "route")));

            assertThat(notes(level(level, skills)))
                    .isEqualTo(Map.of(
                            EffectScope.GENERAL, List.of(note + " effects"),
                            EffectScope.START, List.of(note + " startEffects"),
                            EffectScope.CHANNELING, List.of(note + " channelingEffects"),
                            EffectScope.PVE, List.of(note + " pveEffects"),
                            EffectScope.PVP, List.of(note + " pvpEffects"),
                            EffectScope.END, List.of(note + " endEffects"),
                            EffectScope.SELF, List.of(note + " selfEffects")));
        }

        private static String steps(int before, int count) {
            return IntStream.rangeClosed(1, count)
                    .mapToObj(step -> String.valueOf(before + step))
                    .collect(Collectors.joining(" "));
        }

        private static String effectsOfEachKind(String prefix, String note) {
            return List.of(
                            "effects",
                            "startEffects",
                            "channelingEffects",
                            "pveEffects",
                            "pvpEffects",
                            "endEffects",
                            "selfEffects")
                    .stream()
                    .map(kind -> "<%1$s%2$s><effect name=\"Noted\"><note>%3$s %2$s</note></effect></%1$s%2$s>"
                            .formatted(prefix, kind, note))
                    .collect(Collectors.joining());
        }
    }

    private static Skill level(int level, List<Skill> skills) {
        return skills.stream()
                .filter(skill -> skill.getLevel() == level)
                .findFirst()
                .orElseThrow();
    }

    private static Map<EffectScope, List<String>> notes(Skill skill) {
        final Map<EffectScope, List<String>> notes = new EnumMap<>(EffectScope.class);
        for (EffectScope scope : EffectScope.values()) {
            final List<AbstractEffect> effects = skill.getEffects(scope);
            if (effects != null) {
                notes.put(
                        scope,
                        effects.stream().map(effect -> ((Noted) effect).note).toList());
            }
        }

        return notes;
    }

    /** The lowest level at which the conditions of the skill let a character cast it. */
    private static int requiredLevel(Skill skill) {
        final Creature caster = mock(Creature.class);
        return IntStream.rangeClosed(1, 99)
                .filter(level -> {
                    when(caster.getLevel()).thenReturn(level);
                    return WorldLoopExtension.callInPass(() -> skill.checkCondition(caster, null, false));
                })
                .findFirst()
                .orElseThrow();
    }

    private static List<Skill> parse(String skills) {
        final DocumentSkill reader = new DocumentSkill(new File("skills.xml"));
        final Document document = document("<list>" + skills + "</list>");
        // Parsing a skill records its enchant routes, which have a place only while the routes are loaded.
        WorldLoopExtension.runInPass(
                () -> EnchantSkillGroupsData.getInstance().loadRoutes(() -> reader.parse(document)));
        return reader.getSkills();
    }

    // Not checked against the schema, which does not know the values by level in an attribute.
    private static Document document(String text) {
        try {
            return DocumentBuilderFactory.newInstance()
                    .newDocumentBuilder()
                    .parse(new InputSource(new StringReader(text)));
        } catch (Exception e) {
            throw new IllegalArgumentException(text, e);
        }
    }
}
