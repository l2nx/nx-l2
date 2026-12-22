/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.data.xml.ExperienceData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.network.protocol.p557.P557Adapter;
import app.l2nx.highfive.network.protocol.p557.mapper.P557Mappers;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

@AnalyzeClasses(
        packages = {"app.l2nx.highfive", "app.l2nx.engine"},
        importOptions = ImportOption.DoNotIncludeTests.class)
class P557AdapterCompletenessTest {
    /** Events that wait for the delivery of their slice; the list only shrinks. */
    private static final Set<String> PENDING = Set.of(
            "CameraMoved",
            "EarthquakeFelt",
            "GestureShown",
            "MailArrived",
            "MailDone",
            "MailRefused",
            "MailSent",
            "MailStateChanged",
            "MailableItems",
            "RadarChanged",
            "ReceivedMailList",
            "ReceivedMailOpened",
            "ScreenLineShown",
            "SentMailList",
            "SentMailOpened",
            "BookmarksShown",
            "FishFought",
            "FishHooked",
            "HennasShown",
            "InventoryChanged",
            "InventoryShown",
            "LineCast",
            "LineReeledIn",
            "MusicPlayed",
            "NevitBlessingShown",
            "NevitHuntShown",
            "NevitPointsShown",
            "RecommendationsShown",
            "SevenSignsSkyShown",
            "SoundPlayed",
            "TutorialClosed",
            "VitalityShown");

    @ArchTest
    static void everyViewEvent_shouldHaveAMapperOrBePending(JavaClasses classes) {
        final Set<String> mapped =
                adapter().mappedEvents().stream().map(Class::getSimpleName).collect(Collectors.toSet());
        final Set<String> unmapped = concrete(classes, ViewEvent.class).stream()
                .map(JavaClass::getSimpleName)
                .filter(event -> !mapped.contains(event))
                .collect(Collectors.toSet());

        assertThat(unmapped).isEqualTo(PENDING);
    }

    private static P557Adapter adapter() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.register(ExperienceData.class, SkillData.class, P557Adapter.class);
            context.scan(P557Mappers.class.getPackageName());
            context.refresh();
            return context.getBean(P557Adapter.class);
        }
    }

    private static Set<JavaClass> concrete(JavaClasses classes, Class<?> marker) {
        return classes.stream()
                .filter(type -> type.isAssignableTo(marker))
                .filter(type -> !type.isInterface() && !type.getModifiers().contains(JavaModifier.ABSTRACT))
                .collect(Collectors.toSet());
    }
}
