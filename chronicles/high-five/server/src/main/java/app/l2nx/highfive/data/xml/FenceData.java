/*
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
package app.l2nx.highfive.data.xml;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldRegion;
import app.l2nx.highfive.entity.actor.enums.creature.FenceState;
import app.l2nx.highfive.entity.actor.instance.Fence;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.util.StatSet;
import java.awt.geom.Rectangle2D;
import java.io.File;
import java.util.HashMap;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.w3c.dom.Document;
import org.w3c.dom.Node;

/**
 * @author HorridoJoho, BazookaRpm
 */
@Slf4j
@SingleWriter
public class FenceData implements IXmlReader {

    private static final int MAX_Z_DIFF = 100;
    private static final double LINE = 0.01;

    private final Map<Integer, Fence> fences = new HashMap<>();

    protected FenceData() {
        load();
    }

    @Override
    public void load() {
        WorldPartition.assertOwner();
        parseDatapackFile("data/FenceData.xml");
        log.info("Loaded {} fences.", fences.size());
    }

    @Override
    public void parseDocument(Document document, File file) {
        WorldPartition.assertOwner();
        forEach(document, "list", listNode -> forEach(listNode, "fence", this::spawnFence));
    }

    public Map<Integer, Fence> getFences() {
        WorldPartition.assertOwner();
        return Map.copyOf(fences);
    }

    public int getLoadedElementsCount() {
        WorldPartition.assertOwner();
        return fences.size();
    }

    private void spawnFence(Node fenceNode) {
        final StatSet set = new StatSet(parseAttributes(fenceNode));
        spawnFence(
                set.getInt("x"),
                set.getInt("y"),
                set.getInt("z"),
                set.getString("name"),
                set.getInt("width"),
                set.getInt("length"),
                set.getInt("height"),
                0,
                set.getEnum("state", FenceState.class, FenceState.CLOSED));
    }

    public Fence spawnFence(int x, int y, int z, int width, int length, int height, int instanceId, FenceState state) {
        WorldPartition.assertOwner();
        return spawnFence(x, y, z, null, width, length, height, instanceId, state);
    }

    public Fence spawnFence(
            int x, int y, int z, String name, int width, int length, int height, int instanceId, FenceState state) {
        WorldPartition.assertOwner();
        final Fence fence = new Fence(x, y, name, width, length, height, state);
        if (instanceId > 0) {
            fence.setInstanceId(instanceId);
        }

        fence.spawnMe(x, y, z);
        addFence(fence);

        return fence;
    }

    private void addFence(Fence fence) {
        fences.put(fence.getObjectId(), fence);
    }

    public void removeFence(Fence fence) {
        WorldPartition.assertOwner();
        fences.remove(fence.getObjectId());
    }

    public Fence getFence(int objectId) {
        WorldPartition.assertOwner();
        return fences.get(objectId);
    }

    public boolean checkIfFenceBetween(int x, int y, int z, int tx, int ty, int tz, int instanceId) {
        WorldPartition.assertOwner();
        final WorldRegion region = World.findRegion(x, y, z);
        return (region != null) && region.anyFence(fence -> blocks(fence, x, y, z, tx, ty, instanceId));
    }

    private static boolean blocks(Fence fence, int x, int y, int z, int tx, int ty, int instanceId) {
        if (!fence.getState().isGeodataEnabled()
                || (fence.getInstanceId() != instanceId)
                || (Math.abs(z - fence.getZ()) >= MAX_Z_DIFF)) {
            return false;
        }

        final Rectangle2D inside = insideOf(fence);
        return inside.intersectsLine(x, y, tx, ty) && !(inside.contains(x, y) && inside.contains(tx, ty));
    }

    /** Without the sides, so that whoever stands at one may walk along it and away. A fence may be a mere line. */
    private static Rectangle2D insideOf(Fence fence) {
        final double width = Math.max(fence.getXMax() - fence.getXMin() - 1, LINE);
        final double length = Math.max(fence.getYMax() - fence.getYMin() - 1, LINE);
        return new Rectangle2D.Double(
                (fence.getXMin() + fence.getXMax() - width) / 2,
                (fence.getYMin() + fence.getYMax() - length) / 2,
                width,
                length);
    }

    public static FenceData getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final FenceData INSTANCE = new FenceData();
    }
}
