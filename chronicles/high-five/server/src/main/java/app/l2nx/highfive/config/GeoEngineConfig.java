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
package app.l2nx.highfive.config;

import app.l2nx.engine.geo.classic.ClassicGeoSettings;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;

/**
 * This class loads all the geo engine related configurations.
 * @author Mobius
 */
public class GeoEngineConfig {
    // File
    private static final String GEOENGINE_CONFIG_FILE = "./config/GeoEngine.ini";

    // Constants
    public static Path GEODATA_PATH;
    public static Path PATHNODE_PATH;
    public static Path GEOEDIT_PATH;
    /** Read once, when the world loads its geodata: a reload of the config does not reach the running engine. */
    public static ClassicGeoSettings CLASSIC_GEO_SETTINGS;

    public static void load() {
        final ConfigReader config = new ConfigReader(GEOENGINE_CONFIG_FILE);
        GEODATA_PATH =
                Paths.get(ServerConfig.DATAPACK_ROOT.getPath() + "/" + config.getString("GeoDataPath", "geodata"));
        PATHNODE_PATH =
                Paths.get(ServerConfig.DATAPACK_ROOT.getPath() + "/" + config.getString("PathnodePath", "pathnode"));
        GEOEDIT_PATH = Paths.get(ServerConfig.DATAPACK_ROOT.getPath() + "/" + config.getString("GeoEditPath", "saves"));
        CLASSIC_GEO_SETTINGS = ClassicGeoSettings.builder()
                .pathfinding(config.getInt("PathFinding", 0) > 0)
                .pathBufferSizes(pathBufferSizes(
                        config.getString("PathFindBuffers", "100x6;128x6;192x6;256x4;320x4;384x4;500x2")))
                .lowWeight(config.getFloat("LowWeight", 0.5f))
                .mediumWeight(config.getFloat("MediumWeight", 2))
                .highWeight(config.getFloat("HighWeight", 3))
                .diagonalWeight(config.getFloat("DiagonalWeight", 0.707f))
                .advancedDiagonalStrategy(config.getBoolean("AdvancedDiagonalStrategy", true))
                .maxPostfilterPasses(config.getInt("MaxPostfilterPasses", 3))
                .build();
    }

    // The number of buffers after the "x" means nothing: one loop searches one path at a time.
    private static List<Integer> pathBufferSizes(String buffers) {
        return Arrays.stream(buffers.split(";"))
                .map(buffer -> Integer.valueOf(buffer.split("x")[0].trim()))
                .toList();
    }
}
