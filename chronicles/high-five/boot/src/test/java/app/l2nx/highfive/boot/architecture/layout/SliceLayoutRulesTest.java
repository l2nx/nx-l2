/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.layout;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

class SliceLayoutRulesTest {
    // Outside app.l2nx.highfive: HighFiveApplication scans it, and the fixture beans would join its context.
    private static final String FIXTURE = "app.l2nx.architecture.fixture.";
    private static final String WELLFORMED = FIXTURE + "wellformed";
    private static final String BROKEN = FIXTURE + "broken";

    private static final Map<String, Function<SliceLayoutRules, ArchRule>> RULES = Map.ofEntries(
            Map.entry("subpackages", SliceLayoutRules::subpackages),
            Map.entry("handlers", SliceLayoutRules::handlers),
            Map.entry("handlerConstructors", SliceLayoutRules::handlerConstructors),
            Map.entry("commands", SliceLayoutRules::commands),
            Map.entry("commandPackages", SliceLayoutRules::commandPackages),
            Map.entry("viewEvents", SliceLayoutRules::viewEvents),
            Map.entry("ports", SliceLayoutRules::ports),
            Map.entry("repositories", SliceLayoutRules::repositories),
            Map.entry("noImplOrGateway", SliceLayoutRules::noImplOrGateway),
            Map.entry("slicesWithoutNetwork", SliceLayoutRules::slicesWithoutNetwork),
            Map.entry("networkUsesSliceApi", SliceLayoutRules::networkUsesSliceApi),
            Map.entry("legacyUsesSliceApi", SliceLayoutRules::legacyUsesSliceApi));

    /** The class of the broken fixture that each rule is there to find. */
    private static final Map<String, String> BROKEN_CLASSES = Map.ofEntries(
            Map.entry("subpackages", "login.util.Strings"),
            Map.entry("handlers", "login.command.BanHandler"),
            Map.entry("handlerConstructors", "login.command.BanHandler"),
            Map.entry("commands", "login.command.Kick"),
            Map.entry("commandPackages", "login.command.KickReasons"),
            Map.entry("viewEvents", "login.AccountShown"),
            Map.entry("ports", "login.AccountPort"),
            Map.entry("repositories", "login.system.AccountRepository"),
            Map.entry("noImplOrGateway", "login.model.AccountImpl"),
            Map.entry("slicesWithoutNetwork", "login.model.AccountImpl"),
            Map.entry("networkUsesSliceApi", "network.AccountAdapter"),
            Map.entry("legacyUsesSliceApi", "network.AccountAdapter"));

    static Set<String> rules() {
        return RULES.keySet();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rules")
    void rule_shouldPass_whenTheSliceFollowsTheLayout(String rule) {
        final JavaClasses classes = new ClassFileImporter().importPackages(WELLFORMED);

        final ArchRule actual = RULES.get(rule).apply(new SliceLayoutRules(WELLFORMED, List.of("login")));

        assertThat(actual.evaluate(classes).hasViolation()).isFalse();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rules")
    void rule_shouldReport_whenTheSliceBreaksTheLayout(String rule) {
        final JavaClasses classes = new ClassFileImporter().importPackages(BROKEN);

        final ArchRule actual = RULES.get(rule).apply(new SliceLayoutRules(BROKEN, List.of("login")));

        assertThat(actual.evaluate(classes).getFailureReport().getDetails())
                .anyMatch(violation ->
                        violation.matches(".*\\b" + Pattern.quote(BROKEN + "." + BROKEN_CLASSES.get(rule)) + "\\b.*"));
    }

    @Test
    void legacyNetworkFacades_shouldOnlyShrink() {
        assertThat(SliceLayoutRules.LEGACY_NETWORK_FACADES).hasSizeLessThanOrEqualTo(2);
    }

    @Test
    void packages_shouldBeNamedOnce() {
        assertThat(Stream.concat(SliceLayoutRules.MIGRATED.stream(), SliceLayoutRules.OUTSIDE_SLICES.stream()))
                .doesNotHaveDuplicates();
    }

    @ParameterizedTest(name = "{1}")
    @CsvSource({"network;wire, false", "network, true"})
    void everyPackageIsNamed_shouldReport_whenAPackageIsNeitherASliceNorListed(String outside, boolean expected) {
        final JavaClasses classes = new ClassFileImporter().importPackages(WELLFORMED);

        final ArchRule actual =
                new SliceLayoutRules(WELLFORMED, List.of("login")).everyPackageIsNamed(List.of(outside.split(";")));

        assertThat(actual.evaluate(classes).hasViolation()).isEqualTo(expected);
    }

    @Test
    void consumersUseSliceApi_shouldPass_whenAnotherRootUsesTheSliceApi() {
        final JavaClasses classes = new ClassFileImporter().importPackages(WELLFORMED);

        final ArchRule actual =
                new SliceLayoutRules(WELLFORMED, List.of("login")).consumersUseSliceApi(WELLFORMED + ".network");

        assertThat(actual.evaluate(classes).hasViolation()).isFalse();
    }

    @Test
    void consumersUseSliceApi_shouldReport_whenAnotherRootReachesSliceInternals() {
        final JavaClasses classes = new ClassFileImporter().importPackages(BROKEN);

        final ArchRule actual =
                new SliceLayoutRules(BROKEN, List.of("login")).consumersUseSliceApi(BROKEN + ".network");

        assertThat(actual.evaluate(classes).hasViolation()).isTrue();
    }
}
