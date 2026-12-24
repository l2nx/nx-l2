/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.subclass;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.data.xml.ClassListData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.holders.player.ClassInfoHolder;
import app.l2nx.highfive.entity.actor.instance.VillageMaster;
import app.l2nx.highfive.entity.actor.transform.Transform;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.mechanics.olympiad.OlympiadManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.playerclass.Subclass;
import app.l2nx.highfive.util.PacketLimit;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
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
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SubclassDialogTest {
    private static final int PALADIN = PlayerClass.PALADIN.getId();

    private final Player player = mock(Player.class, RETURNS_DEEP_STUBS);
    private final VillageMaster trainer = mock(VillageMaster.class);
    private final OlympiadManager olympiad = mock(OlympiadManager.class);
    private MockedStatic<HtmCache> pages;
    private MockedStatic<OlympiadManager> olympiads;
    private MockedStatic<Subclasses> subclasses;
    private MockedStatic<SubclassRules> rules;
    private MockedStatic<ClassListData> classNames;

    /** A knight by a subclass at the first place, who waits for an Olympiad game. */
    @BeforeEach
    void playerFacesTheTrainer() {
        when(player.getTransformation()).thenReturn(null);
        when(player.isInventoryUnder90(true)).thenReturn(true);
        when(player.getClient().getFloodProtectors().admits(PacketLimit.SUBCLASS))
                .thenReturn(true);
        WorldLoopExtension.runInPass(
                () -> PlayerClasses.put(player, new Subclass(PlayerClass.KNIGHT.getId(), 0, 0, (byte) 40, 1)));
        when(player.getRace()).thenReturn(Race.HUMAN);
        when(trainer.getObjectId()).thenReturn(7);
        when(trainer.checkVillageMaster(any())).thenReturn(true);
        when(trainer.getSubClassMenu(any())).thenCallRealMethod();
        when(trainer.getSubClassFail()).thenCallRealMethod();
        when(olympiad.isRegisteredInComp(player)).thenReturn(true);

        final HtmCache cache = mock(HtmCache.class);
        when(cache.getHtm(any(), anyString()))
                .thenAnswer(call -> Files.readString(Path.of(call.<String>getArgument(1))));
        pages = mockStatic(HtmCache.class);
        pages.when(HtmCache::getInstance).thenReturn(cache);
        olympiads = mockStatic(OlympiadManager.class);
        olympiads.when(OlympiadManager::getInstance).thenReturn(olympiad);
        subclasses = mockStatic(Subclasses.class);
        rules = mockStatic(SubclassRules.class);
        final ClassListData names = mock(ClassListData.class);
        when(names.getClass(anyInt())).thenAnswer(call -> {
            final PlayerClass playerClass = PlayerClass.getPlayerClass(call.getArgument(0));
            return new ClassInfoHolder(playerClass, playerClass.name());
        });
        classNames = mockStatic(ClassListData.class);
        classNames.when(ClassListData::getInstance).thenReturn(names);
    }

    @AfterEach
    void release() {
        pages.close();
        olympiads.close();
        subclasses.close();
        rules.close();
        classNames.close();
    }

    private void click(String command) {
        WorldLoopExtension.runInPass(() -> SubclassDialog.answer(trainer, player, command));
    }

    // The player has no subclasses to list in this state, which leads to the page that says so.
    @ParameterizedTest
    @ValueSource(strings = {"Subclass 0", "Subclass 2", "Subclass 3"})
    void looking_shouldKeepThePlayerInTheOlympiadQueue(String command) {
        click(command);

        verify(player).showHtml(any());
        verify(olympiad, never()).unRegisterNoble(any());
    }

    @Test
    void change_shouldTakeThePlayerOffTheOlympiadQueue() {
        subclasses.when(() -> Subclasses.change(player, 1)).thenReturn(true);

        click("Subclass 5 1");

        verify(olympiad).unRegisterNoble(player);
        verify(player).tell(MessageKey.YOU_HAVE_SUCCESSFULLY_SWITCHED_TO_YOUR_SUBCLASS);
    }

    @Test
    void change_shouldSayNothing_whenItIsRefused() {
        click("Subclass 5 1");

        subclasses.verify(() -> Subclasses.change(player, 1));
        verify(olympiad, never()).unRegisterNoble(any());
        verify(player, never()).tell(any(MessageKey.class));
    }

    @Nested
    class Refusals {
        @Test
        void answer_shouldRefuse_whileASkillIsCast() {
            when(player.isCastingNow()).thenReturn(true);

            click("Subclass 4 5");

            verify(player).tell(MessageKey.SUBCLASSES_MAY_NOT_BE_CREATED_OR_CHANGED_WHILE_A_SKILL_IS_IN_USE);
            nothingHasChanged();
        }

        @Test
        void answer_shouldRefuse_whenTheBagIsAlmostFull() {
            when(player.isInventoryUnder90(true)).thenReturn(false);

            click("Subclass 4 5");

            verify(player)
                    .tell(
                            MessageKey
                                    .A_SUB_CLASS_CANNOT_BE_CREATED_OR_CHANGED_BECAUSE_YOU_HAVE_EXCEEDED_YOUR_INVENTORY_LIMIT);
            nothingHasChanged();
        }

        @Test
        void answer_shouldRefuse_whenThePlayerCarriesTooMuch() {
            when(player.getWeightPenalty()).thenReturn(2);

            click("Subclass 4 5");

            verify(player)
                    .tell(MessageKey.A_SUB_CLASS_CANNOT_BE_CREATED_OR_CHANGED_WHILE_YOU_ARE_OVER_YOUR_WEIGHT_LIMIT);
            nothingHasChanged();
        }

        @Test
        void answer_shouldRefuse_whenThePlayerIsTransformed() {
            when(player.getTransformation()).thenReturn(mock(Transform.class));

            click("Subclass 4 5");

            assertThat(shown()).isEqualTo(page("SubClass_NoTransformed"));
            nothingHasChanged();
        }

        @Test
        void answer_shouldRefuse_whenThePlayerHasAServitor() {
            when(player.hasSummon()).thenReturn(true);

            click("Subclass 4 5");

            assertThat(shown()).isEqualTo(page("SubClass_NoSummon"));
            nothingHasChanged();
        }

        /** The numbers come from the client. */
        @ParameterizedTest
        @ValueSource(
                strings = {
                    "Subclass 9",
                    "Subclass -1",
                    "Subclass 5 7",
                    "Subclass 5 99999999999",
                    "Subclass 6 7",
                    "Subclass x"
                })
        void answer_shouldChangeNothing_whenTheChoiceDoesNotExist(String command) {
            click(command);

            nothingHasChanged();
        }

        @ParameterizedTest
        @ValueSource(strings = {"Subclass 4 5", "Subclass 5 1", "Subclass 7 1 5"})
        void answer_shouldChangeNothing_whenTheClicksComeTooFast(String command) {
            when(player.getClient().getFloodProtectors().admits(PacketLimit.SUBCLASS))
                    .thenReturn(false);
            rules.when(() -> SubclassRules.mayAdd(player, trainer)).thenReturn(true);
            rules.when(() -> SubclassRules.isAvailable(player, trainer, PALADIN))
                    .thenReturn(true);

            click(command);

            nothingHasChanged();
        }

        private void nothingHasChanged() {
            subclasses.verifyNoInteractions();
            verify(olympiad, never()).unRegisterNoble(any());
        }
    }

    @Nested
    class Lists {
        @Test
        void toAdd_shouldOfferWhatTheTrainerTeaches() {
            rules.when(() -> SubclassRules.hasRoom(player)).thenReturn(true);
            rules.when(() -> SubclassRules.available(player, trainer)).thenReturn(EnumSet.of(PlayerClass.PALADIN));

            click("Subclass 1");

            assertThat(shown())
                    .contains("<a action=\"bypass npc_7_Subclass 4 5\" msg=\"1268;PALADIN\">PALADIN</a><br>")
                    .doesNotContain("%");
        }

        @Test
        void toAdd_shouldRefuse_whenThePlayerHasNoRoomForAnother() {
            click("Subclass 1");

            assertThat(shown()).isEqualTo(page("SubClass_Fail"));
        }

        @ParameterizedTest
        @CsvSource({
            "ELF, SubClass_Fail_Elves",
            "DARK_ELF, SubClass_Fail_Elves",
            "KAMAEL, SubClass_Fail_Kamael",
            "HUMAN,"
        })
        void toAdd_shouldSayWhy_whenNothingIsLeft(Race race, String page) {
            rules.when(() -> SubclassRules.hasRoom(player)).thenReturn(true);
            when(player.getRace()).thenReturn(race);

            click("Subclass 1");

            if (page == null) {
                verify(player).tell(ServerText.NO_SUBCLASSES);
                verify(player, never()).showHtml(any());
            } else {
                assertThat(shown()).isEqualTo(page(page));
            }
        }

        @Test
        void toChange_shouldOfferTheBaseClassAndTheSubclasses_ofThisTrainer() {
            hasTheSubclasses(PlayerClass.PALADIN, PlayerClass.BISHOP);
            when(trainer.checkVillageMaster(PlayerClass.BISHOP)).thenReturn(false);

            click("Subclass 2");

            assertThat(shown())
                    .contains("npc_7_Subclass 5 0\">KNIGHT<", "npc_7_Subclass 5 1\">PALADIN<")
                    .doesNotContain("BISHOP", "%");
        }

        @Test
        void toChange_shouldSaySo_whenTheTrainerTeachesNoneOfThem() {
            hasTheSubclasses(PlayerClass.PALADIN);
            when(trainer.checkVillageMaster(any())).thenReturn(false);

            click("Subclass 2");

            assertThat(shown()).isEqualTo(page("SubClass_ChangeNotFound"));
        }

        @Test
        void toReplace_shouldLeaveOutThePlacesWithoutASubclass() {
            hasTheSubclasses(PlayerClass.PALADIN);

            click("Subclass 3");

            assertThat(shown())
                    .contains("npc_7_Subclass 6 1\">PALADIN<")
                    .doesNotContain("Subclass 6 2", "Subclass 6 3", "%");
        }

        /** More than the game has, by a setting of the server. */
        @Test
        void toReplace_shouldListAllOfMoreThanThree() {
            hasTheSubclasses(PlayerClass.PALADIN, PlayerClass.BISHOP, PlayerClass.GLADIATOR, PlayerClass.HAWKEYE);

            click("Subclass 3");

            assertThat(shown())
                    .contains("npc_7_Subclass 6 1\">PALADIN<", "npc_7_Subclass 6 4\">HAWKEYE<")
                    .doesNotContain("%");
        }

        @ParameterizedTest(name = "at the place {0}: {1}")
        @CsvSource({"1, SubClass_ModifyChoice1", "4, SubClass_ModifyChoice"})
        void replacements_shouldOfferWhatMayComeInItsPlace(int classIndex, String page) {
            hasTheSubclasses(PlayerClass.PALADIN, PlayerClass.BISHOP, PlayerClass.GLADIATOR, PlayerClass.HAWKEYE);
            rules.when(() -> SubclassRules.available(player, trainer)).thenReturn(EnumSet.of(PlayerClass.WARLORD));
            final String link =
                    "<a action=\"bypass npc_7_Subclass 7 " + classIndex + " 3\" msg=\"1445;\">WARLORD</a><br>";

            click("Subclass 6 " + classIndex);

            assertThat(shown()).isEqualTo(page(page).replace("%list%", link));
        }

        @Test
        void replacements_shouldSaySo_whenThereAreNone() {
            click("Subclass 6 1");

            verify(player).tell(ServerText.NO_SUBCLASSES);
            verify(player, never()).showHtml(any());
        }
    }

    @Nested
    class Add {
        @ParameterizedTest(name = "allowed {0}, taught here {1}, done {2}")
        @CsvSource({"true, true, true", "false, true, true", "true, false, true", "true, true, false"})
        void add_shouldTellWhatCameOfIt(boolean allowed, boolean taught, boolean done) {
            rules.when(() -> SubclassRules.mayAdd(player, trainer)).thenReturn(allowed);
            rules.when(() -> SubclassRules.isAvailable(player, trainer, PALADIN))
                    .thenReturn(taught);
            subclasses.when(() -> Subclasses.add(player, PALADIN)).thenReturn(done);
            final boolean added = allowed && taught && done;

            click("Subclass 4 5");

            subclasses.verify(() -> Subclasses.add(player, PALADIN), times(allowed && taught ? 1 : 0));
            assertThat(shown()).isEqualTo(page(added ? "SubClass_AddOk" : "SubClass_Fail"));
            verify(player, times(added ? 1 : 0)).tell(MessageKey.THE_NEW_SUBCLASS_HAS_BEEN_ADDED);
            verify(olympiad, times(added ? 1 : 0)).unRegisterNoble(player);
        }
    }

    @Nested
    class Replace {
        @Test
        void replace_shouldPutTheNewClassInThePlaceOfTheOld() {
            rules.when(() -> SubclassRules.isAvailable(player, trainer, PALADIN))
                    .thenReturn(true);
            subclasses.when(() -> Subclasses.replace(player, 1, PALADIN)).thenReturn(true);

            click("Subclass 7 1 5");

            assertThat(shown()).isEqualTo(page("SubClass_ModifyOk"));
            verify(player).tell(MessageKey.THE_NEW_SUBCLASS_HAS_BEEN_ADDED);
            verify(olympiad).unRegisterNoble(player);
        }

        @Test
        void replace_shouldSaySo_whenItIsRefused() {
            rules.when(() -> SubclassRules.isAvailable(player, trainer, PALADIN))
                    .thenReturn(true);

            click("Subclass 7 1 5");

            verify(player).tell(ServerText.SUBCLASS_NOT_ADDED);
            verify(olympiad, never()).unRegisterNoble(any());
        }

        /** The class comes from the client. */
        @Test
        void replace_shouldChangeNothing_whenTheTrainerDoesNotOfferTheClass() {
            click("Subclass 7 1 5");

            subclasses.verifyNoInteractions();
        }
    }

    @Nested
    class Change {
        @Test
        void change_shouldSaySo_whenTheClassIsPlayedAlready() {
            click("Subclass 5 0");

            assertThat(shown()).isEqualTo(page("SubClass_Current"));
            subclasses.verifyNoInteractions();
        }

        @Test
        void change_shouldLeadBackToTheBaseClass() {
            WorldLoopExtension.runInPass(() -> PlayerClasses.setIndex(player, 1));
            subclasses.when(() -> Subclasses.change(player, 0)).thenReturn(true);

            click("Subclass 5 0");

            verify(player).tell(MessageKey.YOU_HAVE_SUCCESSFULLY_SWITCHED_TO_YOUR_SUBCLASS);
        }

        @Test
        void change_shouldNotHappen_atATrainerOfOtherClasses() {
            when(trainer.checkVillageMaster(any())).thenReturn(false);

            click("Subclass 5 1");

            subclasses.verifyNoInteractions();
        }
    }

    private void hasTheSubclasses(PlayerClass... classes) {
        WorldLoopExtension.runInPass(() -> {
            PlayerClasses.setBase(player, PlayerClass.KNIGHT.getId());
            for (int i = 0; i < classes.length; i++) {
                PlayerClasses.put(player, new Subclass(classes[i].getId(), 0, 0, (byte) 40, i + 1));
            }
        });
    }

    private String shown() {
        final ArgumentCaptor<HtmlDialog> page = ArgumentCaptor.forClass(HtmlDialog.class);
        verify(player).showHtml(page.capture());
        return WorldLoopExtension.callInPass(() -> page.getValue().shown().html());
    }

    /** As the trainer of the test shows it. */
    private static String page(String name) {
        try {
            return Files.readString(Path.of("data/html/villagemaster/" + name + ".htm"))
                    .replace("%objectId%", "7");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
