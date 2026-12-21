/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.mechanics.variables;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.util.StatSet;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Named values on the world loop.
 * <p>
 * The values sit in a private {@link StatSet} instead of this class extending it: static data shares
 * {@code StatSet}, so its public methods cannot carry the ownership check.
 */
@SingleWriter
public abstract class Variables {
    // Insertion order, so the rows of a save come in the same order on every run.
    private final StatSet values = new StatSet(LinkedHashMap::new);

    public boolean getBoolean(String name) {
        WorldPartition.assertOwner();
        return values.getBoolean(name);
    }

    public boolean getBoolean(String name, boolean defaultValue) {
        WorldPartition.assertOwner();
        return values.getBoolean(name, defaultValue);
    }

    public int getInt(String name) {
        WorldPartition.assertOwner();
        return values.getInt(name);
    }

    public int getInt(String name, int defaultValue) {
        WorldPartition.assertOwner();
        return values.getInt(name, defaultValue);
    }

    public long getLong(String name) {
        WorldPartition.assertOwner();
        return values.getLong(name);
    }

    public long getLong(String name, long defaultValue) {
        WorldPartition.assertOwner();
        return values.getLong(name, defaultValue);
    }

    public String getString(String name) {
        WorldPartition.assertOwner();
        return values.getString(name);
    }

    public String getString(String name, String defaultValue) {
        WorldPartition.assertOwner();
        return values.getString(name, defaultValue);
    }

    public byte[] getByteArray(String name, String splitOn) {
        WorldPartition.assertOwner();
        return values.getByteArray(name, splitOn);
    }

    public List<Integer> getIntegerList(String name) {
        WorldPartition.assertOwner();
        return values.getIntegerList(name);
    }

    public void set(String name, boolean value) {
        WorldPartition.assertOwner();
        put(name, value);
    }

    public void set(String name, byte value) {
        WorldPartition.assertOwner();
        put(name, value);
    }

    public void set(String name, short value) {
        WorldPartition.assertOwner();
        put(name, value);
    }

    public void set(String name, int value) {
        WorldPartition.assertOwner();
        put(name, value);
    }

    public void set(String name, long value) {
        WorldPartition.assertOwner();
        put(name, value);
    }

    public void set(String name, float value) {
        WorldPartition.assertOwner();
        put(name, value);
    }

    public void set(String name, double value) {
        WorldPartition.assertOwner();
        put(name, value);
    }

    public void set(String name, String value) {
        WorldPartition.assertOwner();
        put(name, value);
    }

    public void set(String name, Enum<?> value) {
        WorldPartition.assertOwner();
        put(name, value);
    }

    public void set(String name, Object value) {
        WorldPartition.assertOwner();
        put(name, value);
    }

    /** Stores comma separated values, the form {@link #getIntegerList} reads; an empty list removes the variable. */
    public void setIntegerList(String name, List<Integer> list) {
        WorldPartition.assertOwner();
        if (name == null) {
            return;
        }

        if ((list == null) || list.isEmpty()) {
            delete(name);
            return;
        }

        put(name, list.stream().map(String::valueOf).collect(Collectors.joining(",")));
    }

    public boolean hasVariable(String name) {
        WorldPartition.assertOwner();
        return values.contains(name);
    }

    public void remove(String name) {
        WorldPartition.assertOwner();
        delete(name);
    }

    protected void put(String name, Object value) {
        values.set(name, value);
    }

    protected void delete(String name) {
        values.getSet().remove(name);
    }

    /** A {@code null} value leaves the variable unset. */
    protected void load(String name, String value) {
        values.set(name, value);
    }

    /** @return a read-only view of all values */
    protected Map<String, Object> allValues() {
        return Collections.unmodifiableMap(values.getSet());
    }

    /** @return the stored form of the value; an empty value is stored as none */
    protected static String contentOf(Object value) {
        final String content = String.valueOf(value);
        return content.isEmpty() ? null : content;
    }
}
