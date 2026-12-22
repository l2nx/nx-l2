/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.network.protocol.p557.mapper.OutboundMapper;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.core.ResolvableType;

@AnalyzeClasses(
        packages = {"app.l2nx.highfive", "app.l2nx.engine"},
        importOptions = ImportOption.DoNotIncludeTests.class)
class P557AdapterCompletenessTest {
    /** Events that wait for the delivery of their slice; the list only shrinks. */
    private static final Set<String> PENDING = Set.of(
            "MailArrived",
            "MailDone",
            "MailRefused",
            "MailSent",
            "MailStateChanged",
            "MailableItems",
            "ReceivedMailList",
            "ReceivedMailOpened",
            "SentMailList",
            "SentMailOpened",
            "BookmarksShown",
            "FishFought",
            "FishHooked",
            "HennasShown",
            "LineCast",
            "LineReeledIn",
            "MusicPlayed",
            "NevitBlessingShown",
            "NevitHuntShown",
            "NevitPointsShown",
            "RecommendationsShown",
            "SevenSignsSkyShown",
            "TutorialClosed",
            "VitalityShown");

    @ArchTest
    static void everyViewEvent_shouldHaveAMapperOrBePending(JavaClasses classes) {
        final Set<String> mapped = concrete(classes, OutboundMapper.class).stream()
                .map(mapper -> ResolvableType.forClass(mapper.reflect())
                        .as(OutboundMapper.class)
                        .resolveGeneric(0)
                        .getSimpleName())
                .collect(Collectors.toSet());
        final Set<String> unmapped = concrete(classes, ViewEvent.class).stream()
                .map(JavaClass::getSimpleName)
                .filter(event -> !mapped.contains(event))
                .collect(Collectors.toSet());

        assertThat(unmapped).isEqualTo(PENDING);
    }

    private static Set<JavaClass> concrete(JavaClasses classes, Class<?> marker) {
        return classes.stream()
                .filter(type -> type.isAssignableTo(marker))
                .filter(type -> !type.isInterface() && !type.getModifiers().contains(JavaModifier.ABSTRACT))
                .collect(Collectors.toSet());
    }
}
