/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.ClassListData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.holders.player.ClassInfoHolder;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.managers.AuditLog;
import app.l2nx.highfive.mechanics.skill.LearnedSkills;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.shortcut.Shortcuts;
import app.l2nx.highfive.skill.model.TakenCertificates;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.SKILL_CHECK")
class CertificateCheckTest {
    private static final int EMERGENT_SKILL = 631;
    private static final int MASTER_SKILL = 637;
    private static final int EMERGENT_BOOK = 10280;
    private static final int MASTER_BOOK = 10612;
    private static final int CLASS_SKILL = 3;
    private static final Certificate FIRST = new Certificate(65, 1);
    private static final Certificate SECOND = new Certificate(65, 2);

    private final List<String> found = new ArrayList<>();
    private final CertificateCheck check = new CertificateCheck();
    private final ChangedSetting<SkillCheckSettings> configured = ChangedSetting.of(GameSettings.SKILL_CHECK);
    private HeldItems items;
    private MockedStatic<AuditLog> audit;
    private MockedStatic<ClassListData> classNames;
    private Player player;

    @BeforeEach
    void loadACharacterWithoutCertificates() {
        items = new HeldItems();
        player = WorldLoopExtension.callInPass(() -> items.player(80, 100, 1_000_000));
        when(player.toString()).thenReturn("Gustav");
        audit = mockStatic(AuditLog.class);
        audit.when(() -> AuditLog.found(any(), any())).thenAnswer(call -> found.add(call.getArgument(1)));
        final ClassListData names = mock(ClassListData.class);
        final ClassInfoHolder duelist = new ClassInfoHolder(PlayerClass.DUELIST, "Duelist");
        when(names.getClass(anyInt())).thenReturn(duelist);
        classNames = mockStatic(ClassListData.class);
        classNames.when(ClassListData::getInstance).thenReturn(names);
        WorldLoopExtension.runInPass(() -> {
            LearnedSkills.load(player, Map.of());
            Shortcuts.load(player, Map.of());
            TakenCertificates.KEY.attach(player, TakenCertificates.NONE);
        });
    }

    @AfterEach
    void release() {
        classNames.close();
        audit.close();
        items.close();
        configured.close();
    }

    @Nested
    class Configured {
        @Test
        void entered_shouldCheckNothing_whenOff() {
            configured.to("enabled=false");
            learn(EMERGENT_SKILL, 1);

            enter();

            assertThat(found).isEmpty();
            assertThat(learned()).containsOnlyKeys(EMERGENT_SKILL);
        }

        @Test
        void entered_shouldCheckAGameMaster_onlyWhenTold() {
            when(player.isGM()).thenReturn(true);
            learn(EMERGENT_SKILL, 1);

            enter();

            assertThat(found).isEmpty();

            configured.to("game-masters=true");
            enter();

            assertThat(found).hasSize(1);
        }

        @ParameterizedTest(name = "class index {0}")
        @CsvSource({"0", "1"})
        void entered_shouldOnlyReport_whenNothingIsTakenAway(int classIndex) {
            configured.to("takes-away=false");
            play(classIndex);
            learn(EMERGENT_SKILL, 1);

            enter();

            assertThat(found).hasSize(1);
            assertThat(learned()).containsOnlyKeys(EMERGENT_SKILL);
        }
    }

    @Test
    void entered_shouldCheckACharacterRestoredOffline_onlyWhenItsPlayerEnters() {
        when(player.isInOfflineMode()).thenReturn(true);
        learn(EMERGENT_SKILL, 1);

        enter();

        assertThat(found).isEmpty();
        assertThat(learned()).containsOnlyKeys(EMERGENT_SKILL);

        when(player.isInOfflineMode()).thenReturn(false);
        enter();

        assertThat(found).hasSize(1);
        assertThat(learned()).isEmpty();
    }

    @Nested
    class SubclassInPlay {
        @Test
        void entered_shouldTakeEachSkillOfACertificate() {
            play(1);
            learn(EMERGENT_SKILL, 1);
            learn(CLASS_SKILL, 9);
            teach(FIRST, EMERGENT_SKILL);

            enter();

            assertThat(found).containsExactly("Gustav has cert skill on subclass :Skill 631(631/1), class:Duelist");
            assertThat(learned()).containsOnlyKeys(CLASS_SKILL);
        }
    }

    @Nested
    class MainClassInPlay {
        @ParameterizedTest(name = "{0}")
        @CsvSource({
            "65, 631 632 633 634, 10280",
            "70, 631 632 633 634, 10280",
            "75, 637 638 639 640 641 642 643 644 645 646 647 648 650 651 652 653 654 655 799 800 801 802 803 804 1489"
                    + " 1490 1491, 10612 10281 10282 10283 10284 10285 10286 10287",
            "80, 656 657 658 659 660 661 662, 10288 10289 10290 10291 10292 10293 10294"
        })
        void entered_shouldFindNothing_whenTheRecordAgrees(int level, String skills, String books) {
            int classIndex = 0;
            for (String skill : skills.split(" ")) {
                learn(Integer.parseInt(skill), 1);
                teach(new Certificate(level, ++classIndex), Integer.parseInt(skill));
            }
            for (String book : books.split(" ")) {
                take(new Certificate(level, ++classIndex), hold(Integer.parseInt(book), 1));
            }

            enter();

            assertThat(found).isEmpty();
            assertThat(learned()).hasSize(skills.split(" ").length);
        }

        @Test
        void entered_shouldCountTheCertificatesOfOneSkillAndOfOneStackOfBooks() {
            learn(EMERGENT_SKILL, 2);
            teach(FIRST, EMERGENT_SKILL);
            teach(SECOND, EMERGENT_SKILL);
            final Item books = hold(EMERGENT_BOOK, 2);
            take(new Certificate(70, 1), books);
            take(new Certificate(70, 2), books);

            enter();

            assertThat(found).isEmpty();
        }

        @Test
        void entered_shouldReportACertificate_whoseSkillIsNotThere() {
            teach(FIRST, EMERGENT_SKILL);

            enter();

            assertThat(found)
                    .containsExactly(
                            "Invalid Certificate[level=65, classIndex=1] with Taught[skillId=631] - skill not found");
        }

        @Test
        void entered_shouldReportACertificate_whoseSkillIsOfAnotherLevel() {
            learn(MASTER_SKILL, 1);
            teach(FIRST, MASTER_SKILL);

            enter();

            assertThat(found)
                    .containsExactly("Invalid Certificate[level=65, classIndex=1] with Taught[skillId=637]"
                            + " - skill does not match certificate level");
            assertThat(learned()).containsOnlyKeys(MASTER_SKILL);
        }

        @Test
        void entered_shouldReportACertificate_whoseVeryBookIsNotInTheBag() {
            final UUID lost = UUID.randomUUID();
            certify(FIRST, new CertificateProof.Book(lost));

            enter();

            assertThat(found)
                    .containsExactly("Invalid Certificate[level=65, classIndex=1] with Book[itemId=" + lost
                            + "] - item not found");
        }

        @Test
        void entered_shouldReportACertificate_whoseBookIsOfAnotherLevel() {
            final Item book = hold(MASTER_BOOK, 1);
            take(FIRST, book);

            enter();

            assertThat(found)
                    .containsExactly("Invalid Certificate[level=65, classIndex=1] with Book[itemId="
                            + WorldLoopExtension.callInPass(book::getPersistentId)
                            + "] - item found but does not match certificate level");
        }

        @Test
        void entered_shouldTakeASkill_withoutACertificate() {
            learn(EMERGENT_SKILL, 2);
            learn(CLASS_SKILL, 9);

            enter();

            assertThat(found).containsExactly("Gustav has invalid cert skill :Skill 631(631/2)");
            assertThat(learned()).containsOnlyKeys(CLASS_SKILL);
        }

        @Test
        void entered_shouldTakeASkill_aboveTheNumberOfItsCertificates() {
            learn(EMERGENT_SKILL, 2);
            teach(FIRST, EMERGENT_SKILL);

            enter();

            assertThat(found).containsExactly("Gustav has invalid cert skill :Skill 631(631/2), level too high");
            assertThat(learned()).isEmpty();
        }

        @Test
        void entered_shouldLeaveASkill_belowTheNumberOfItsCertificates() {
            learn(EMERGENT_SKILL, 1);
            teach(FIRST, EMERGENT_SKILL);
            teach(SECOND, EMERGENT_SKILL);

            enter();

            assertThat(found).containsExactly("Invalid cert skill :Skill 631(631/1), level too low");
            assertThat(learned()).containsOnlyKeys(EMERGENT_SKILL);
        }

        @ParameterizedTest(name = "{0} in the bag, {1} on record")
        @CsvSource({"1, 0", "2, 1", "1, 2"})
        void entered_shouldReportBooks_whenTheirNumberIsNotTheRecorded(int held, int recorded) {
            final Item books = hold(EMERGENT_BOOK, held);
            for (int classIndex = 1; classIndex <= recorded; classIndex++) {
                take(new Certificate(65, classIndex), books);
            }

            enter();

            assertThat(found)
                    .containsExactly("Invalid cert item without variable or with wrong count:"
                            + WorldLoopExtension.callInPass(books::getObjectId));
        }
    }

    private void enter() {
        WorldLoopExtension.runInPass(() -> check.entered(player));
    }

    private void play(int classIndex) {
        WorldLoopExtension.runInPass(() -> PlayerClasses.setIndex(player, classIndex));
    }

    private void learn(int skillId, int level) {
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(skillId);
        when(skill.getLevel()).thenReturn(level);
        when(skill.getName()).thenReturn("Skill " + skillId);
        WorldLoopExtension.runInPass(() -> LearnedSkills.learn(player, skill));
    }

    private Map<Integer, Integer> learned() {
        return WorldLoopExtension.callInPass(() ->
                Map.copyOf(LearnedSkills.levels(player, PlayerClasses.of(player).getIndex())));
    }

    private Item hold(int itemId, int count) {
        return WorldLoopExtension.callInPass(
                () -> items.hold(player.getInventory(), items.template(itemId, "is_stackable", true), count));
    }

    private void teach(Certificate certificate, int skillId) {
        certify(certificate, new CertificateProof.Taught(skillId));
    }

    private void take(Certificate certificate, Item book) {
        WorldLoopExtension.runInPass(() -> Certificates.take(player, certificate, book));
    }

    private void certify(Certificate certificate, CertificateProof proof) {
        WorldLoopExtension.runInPass(() -> TakenCertificates.KEY.attach(
                player, TakenCertificates.KEY.require(player).with(certificate, proof)));
    }
}
