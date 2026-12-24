/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.geo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import app.l2nx.engine.geo.classic.geodata.Geodata;
import app.l2nx.highfive.partition.BackgroundTasksExtension;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith({WorldLoopExtension.class, BackgroundTasksExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock(BackgroundTasksExtension.LOCK)
class TileSavesTest {
    private static final List<TileSaves.Place> TILES =
            List.of(new TileSaves.Place(19, 21), new TileSaves.Place(20, 21));

    @TempDir
    private Path folder;

    private final Geodata geodata = mock(Geodata.class);
    private final List<String> told = new ArrayList<>();

    @Test
    void save_shouldWriteNothingOnTheLoop_andTellOnItWhenAllIsWritten() throws IOException {
        save();
        verifyNoInteractions(geodata);

        BackgroundTasksExtension.runPending();
        verify(geodata).saveTile(19, 21, folder.resolve(Geodata.fileName(19, 21)));
        verify(geodata).saveTile(20, 21, folder.resolve(Geodata.fileName(20, 21)));
        assertThat(told).as("the game master is told in a pass").isEmpty();

        WorldLoopExtension.passAfter(Duration.ZERO);
        assertThat(told).hasSize(3).last().isEqualTo("Saved 2 of 2 regions.");
    }

    @Test
    void save_shouldGoOnWithTheOthers_whenOneCannotBeWritten() throws IOException {
        doThrow(new IOException("disk full")).when(geodata).saveTile(eq(19), anyInt(), any());

        save();
        BackgroundTasksExtension.runPending();
        WorldLoopExtension.passAfter(Duration.ZERO);

        assertThat(told)
                .containsExactly(
                        "Could not save region 19_21",
                        "Saved region 20_21 at " + Geodata.fileName(20, 21),
                        "Saved 1 of 2 regions.");
    }

    @Test
    void save_shouldSayThatThereIsNoFolder_andWriteNothing() throws IOException {
        Files.writeString(folder.resolve("taken"), "a file, not a folder");
        folder = folder.resolve("taken");

        save();
        BackgroundTasksExtension.runPending();
        WorldLoopExtension.passAfter(Duration.ZERO);

        assertThat(told).containsExactly("Could not create output directory.");
        verifyNoInteractions(geodata);
    }

    private void save() {
        WorldLoopExtension.runInPass(() -> TileSaves.save(geodata, TILES, folder, told::add));
    }
}
