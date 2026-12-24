/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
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
