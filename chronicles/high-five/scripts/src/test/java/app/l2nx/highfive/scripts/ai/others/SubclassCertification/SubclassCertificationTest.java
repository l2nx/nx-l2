/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others.SubclassCertification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.VillageMaster;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.skill.Certificate;
import app.l2nx.highfive.skill.CertificateProof;
import app.l2nx.highfive.skill.Certificates;
import app.l2nx.highfive.skill.model.TakenCertificates;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SubclassCertificationTest {
    private static final int VILLAGE_MASTER = 30026;
    private static final int EMERGENT_CERTIFICATE = 10280;

    private ScriptPlay play;
    private Player player;
    private VillageMaster master;

    @BeforeEach
    void aPlayerOfLevel65() {
        play = new ScriptPlay(new SubclassCertification());
        player = play.player();
        when(player.getLevel()).thenReturn(65);
        final Npc known = play.npc(VILLAGE_MASTER);
        master = mock(VillageMaster.class);
        when(master.getId()).thenReturn(VILLAGE_MASTER);
        final NpcTemplate template = known.getTemplate();
        when(master.getTemplate()).thenReturn(template);
        when(master.isMasterOf(any())).thenReturn(true);
    }

    @AfterEach
    void closePlay() {
        play.close();
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 0})
    void lvl65Emergent_shouldGiveABookAndNoteIt_onceToASubclassAndNeverToTheMainClass(int classIndex) {
        final UUID bookId = UUID.randomUUID();
        final Item book = mock(Item.class);
        when(book.getPersistentId()).thenReturn(bookId);
        when(player.getInventory()
                        .addItem(eq(ItemProcessType.QUEST), eq(EMERGENT_CERTIFICATE), anyLong(), any(), any()))
                .thenReturn(book);
        WorldLoopExtension.runInPass(() -> {
            PlayerClasses.setIndex(player, classIndex);
            TakenCertificates.KEY.attach(player, TakenCertificates.NONE);
        });

        play.click(player, master, "lvl65Emergent");
        play.click(player, master, "lvl65Emergent");

        assertThat(WorldLoopExtension.callInPass(() -> Certificates.of(player)))
                .isEqualTo(
                        classIndex == 0 ? Map.of() : Map.of(new Certificate(65, 1), new CertificateProof.Book(bookId)));
        verify(player.getInventory(), times(classIndex)).addItem(any(), anyInt(), anyLong(), any(), any());
    }

    @ParameterizedTest(name = "level {0}, the master serves the class: {1}")
    @CsvSource({"65, false", "64, true"})
    void lvl65Emergent_shouldGiveNothing_whenThePageIsOlderThanTheClass(int level, boolean served) {
        when(player.getLevel()).thenReturn(level);
        when(master.isMasterOf(any())).thenReturn(served);
        WorldLoopExtension.runInPass(() -> {
            PlayerClasses.setIndex(player, 1);
            TakenCertificates.KEY.attach(player, TakenCertificates.NONE);
        });

        play.click(player, master, "lvl65Emergent");

        verify(player.getInventory(), never()).addItem(any(), anyInt(), anyLong(), any(), any());
    }
}
