/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.geo;

import app.l2nx.engine.geo.classic.geodata.Geodata;
import app.l2nx.highfive.partition.BackgroundTasks;
import app.l2nx.highfive.partition.WorldPartition;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import lombok.extern.slf4j.Slf4j;

/**
 * Writes geodata tiles with their edits, off the world loop: a tile is a megabyte and more. Nothing is copied for it, since
 * an edit puts another tile in the place of the old one.
 */
@Slf4j
public final class TileSaves {
    private TileSaves() {}

    public record Place(int x, int y) {}

    /** @param told a line for each tile and one for all of them, on the world loop */
    public static void save(Geodata geodata, List<Place> tiles, Path folder, Consumer<String> told) {
        WorldPartition.assertOwner();
        BackgroundTasks.execute(() -> {
            try {
                Files.createDirectories(folder);
            } catch (IOException e) {
                log.warn("Could not create the folder {}", folder, e);
                WorldPartition.offer(() -> told.accept("Could not create output directory."));
                return;
            }

            int saved = 0;
            for (Place tile : tiles) {
                final String fileName = Geodata.fileName(tile.x(), tile.y());
                try {
                    geodata.saveTile(tile.x(), tile.y(), folder.resolve(fileName));
                    saved++;
                    WorldPartition.offer(
                            () -> told.accept("Saved region " + tile.x() + "_" + tile.y() + " at " + fileName));
                } catch (IOException e) {
                    log.warn("Could not save geodata tile {}", fileName, e);
                    WorldPartition.offer(() -> told.accept("Could not save region " + tile.x() + "_" + tile.y()));
                }
            }

            final int count = saved;
            WorldPartition.offer(() -> told.accept("Saved " + count + " of " + tiles.size() + " regions."));
        });
    }
}
