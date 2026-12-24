/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.playerclass;

import app.l2nx.highfive.data.xml.ClassListData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.playerclass.model.ClassSet;
import app.l2nx.highfive.repository.character.model.CharacterSubclass;
import java.util.ArrayList;
import java.util.List;

/**
 * The classes of a character: everybody reads them here. Only the slice {@code subclass} changes them, since a change is
 * more than the class: skills, shortcuts and stats go with it.
 */
public final class PlayerClasses {
    private PlayerClasses() {}

    public static PlayedClasses of(Player player) {
        return classes(player);
    }

    public static String nameInPlay(Player player) {
        return ClassListData.getInstance().getClass(classes(player).getActive()).className();
    }

    /** The subclasses as they are stored. */
    public static List<CharacterSubclass> rows(Player player) {
        final List<Subclass> subclasses = classes(player).getAll();
        final List<CharacterSubclass> rows = new ArrayList<>(subclasses.size());
        for (Subclass subclass : subclasses) {
            rows.add(CharacterSubclass.builder()
                    .id(new CharacterSubclass.Key(player.getCharacterId(), subclass.getClassIndex()))
                    .classId(subclass.getId())
                    .exp(subclass.getExp())
                    .sp(subclass.getSp())
                    .level(subclass.getLevel())
                    .build());
        }
        return rows;
    }

    public static void setBase(Player player, int classId) {
        classes(player).setBase(classId);
    }

    /** The class in play is another one, still at the same index. */
    public static void setActive(Player player, int classId) {
        classes(player).setActive(classId);
    }

    public static void setIndex(Player player, int classIndex) {
        classes(player).setIndex(classIndex);
    }

    /** Between the two no other change begins. */
    public static void setChanging(Player player, boolean changing) {
        classes(player).setChanging(changing);
    }

    /** At the index it names, in the place of the one that is there. */
    public static void put(Player player, Subclass subclass) {
        classes(player).put(subclass);
    }

    public static void remove(Player player, int classIndex) {
        classes(player).remove(classIndex);
    }

    private static ClassSet classes(Player player) {
        final ClassSet present = ClassSet.KEY.get(player);
        if (present != null) {
            return present;
        }
        final ClassSet classes = new ClassSet();
        ClassSet.KEY.attach(player, classes);
        return classes;
    }
}
