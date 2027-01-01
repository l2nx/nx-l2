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
package app.l2nx.highfive.subclass;

import app.l2nx.highfive.data.xml.ClassListData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.instance.VillageMaster;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.mechanics.olympiad.OlympiadManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.playerclass.Subclass;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.util.PacketLimit;
import java.util.Collection;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;

/** The pages of a village master about subclasses, and what a click on them does. */
@Slf4j
public final class SubclassDialog {
    private static final String PAGES = "data/html/villagemaster/";

    private SubclassDialog() {}

    /** @param command {@code Subclass}, the number of the choice and up to two more, from the client */
    public static void answer(VillageMaster trainer, Player player, String command) {
        WorldPartition.assertOwner();
        if (player.isCastingNow() || player.isAllSkillsDisabled()) {
            player.tell(MessageKey.SUBCLASSES_MAY_NOT_BE_CREATED_OR_CHANGED_WHILE_A_SKILL_IS_IN_USE);
            return;
        }
        if (Shapes.of(player) != null) {
            show(trainer, player, page(trainer, player, "SubClass_NoTransformed.htm"));
            return;
        }
        if (player.hasSummon()) {
            show(trainer, player, page(trainer, player, "SubClass_NoSummon.htm"));
            return;
        }
        if (!player.isInventoryUnder90(true)) {
            player.tell(
                    MessageKey.A_SUB_CLASS_CANNOT_BE_CREATED_OR_CHANGED_BECAUSE_YOU_HAVE_EXCEEDED_YOUR_INVENTORY_LIMIT);
            return;
        }
        if (player.getWeightPenalty() >= 2) {
            player.tell(MessageKey.A_SUB_CLASS_CANNOT_BE_CREATED_OR_CHANGED_WHILE_YOU_ARE_OVER_YOUR_WEIGHT_LIMIT);
            return;
        }

        final int[] numbers = numbersOf(command);
        final HtmlDialog answer = switch (numbers[0]) {
            case 0 -> file(trainer, player, trainer.getSubClassMenu(player.getRace()));
            case 1 -> toAdd(trainer, player);
            case 2 -> toChange(trainer, player);
            case 3 -> toReplace(trainer, player);
            case 4 -> add(trainer, player, numbers[1]);
            case 5 -> change(trainer, player, numbers[1]);
            case 6 -> replacements(trainer, player, numbers[1]);
            case 7 -> replace(trainer, player, numbers[1], numbers[2]);
            default -> null;
        };
        if (answer != null) {
            show(trainer, player, answer);
        }
    }

    /** Three of them; what is missing or no number is 0. */
    private static int[] numbersOf(String command) {
        final int[] numbers = new int[3];
        final String[] parts = command.trim().split(" +");
        try {
            for (int i = 1; i < Math.min(parts.length, numbers.length + 1); i++) {
                numbers[i - 1] = Integer.parseInt(parts[i]);
            }
        } catch (NumberFormatException e) {
            log.warn("Wrong numbers in the command {}", command);
        }
        return numbers;
    }

    private static HtmlDialog page(VillageMaster trainer, Player player, String name) {
        return file(trainer, player, PAGES + name);
    }

    private static HtmlDialog file(VillageMaster trainer, Player player, String path) {
        final HtmlDialog page = new HtmlDialog(trainer.getObjectId());
        page.setFile(player, path);
        return page;
    }

    private static void show(VillageMaster trainer, Player player, HtmlDialog page) {
        page.replace("%objectId%", String.valueOf(trainer.getObjectId()));
        player.showHtml(page);
    }

    private static String nameOf(int classId) {
        return ClassListData.getInstance().getClass(classId).className();
    }

    private static String links(Collection<PlayerClass> classes, Function<PlayerClass, String> action) {
        return classes.stream()
                .map(playerClass -> "<a action=\"bypass npc_%objectId%_Subclass " + action.apply(playerClass) + "\">"
                        + nameOf(playerClass.getId()) + "</a><br>")
                .collect(Collectors.joining());
    }

    private static String link(int choice, int classIndex, int classId) {
        return "<a action=\"bypass -h npc_%objectId%_Subclass " + choice + " " + classIndex + "\">" + nameOf(classId)
                + "</a><br>";
    }

    private static HtmlDialog toAdd(VillageMaster trainer, Player player) {
        if (!SubclassRules.hasRoom(player)) {
            return file(trainer, player, trainer.getSubClassFail());
        }
        final Set<PlayerClass> available = SubclassRules.available(player, trainer);
        if (!available.isEmpty()) {
            final HtmlDialog page = page(trainer, player, "SubClass_Add.htm");
            page.replace(
                    "%list%",
                    links(
                            available,
                            playerClass ->
                                    "4 " + playerClass.getId() + "\" msg=\"1268;" + nameOf(playerClass.getId())));
            return page;
        }
        return switch (player.getRace()) {
            case ELF, DARK_ELF -> page(trainer, player, "SubClass_Fail_Elves.htm");
            case KAMAEL -> page(trainer, player, "SubClass_Fail_Kamael.htm");
            default -> {
                // TODO: Retail message
                player.tell(ServerText.NO_SUBCLASSES);
                yield null;
            }
        };
    }

    private static HtmlDialog toChange(VillageMaster trainer, Player player) {
        if (PlayerClasses.of(player).getAll().isEmpty()) {
            return page(trainer, player, "SubClass_ChangeNo.htm");
        }
        final StringBuilder list = new StringBuilder();
        if (trainer.isMasterOf(
                PlayerClass.getPlayerClass(PlayerClasses.of(player).getBase()))) {
            list.append(link(5, 0, PlayerClasses.of(player).getBase()));
        }
        for (Subclass subclass : PlayerClasses.of(player).getAll()) {
            if (trainer.isMasterOf(subclass.getPlayerClass())) {
                list.append(link(5, subclass.getClassIndex(), subclass.getId()));
            }
        }
        if (list.isEmpty()) {
            return page(trainer, player, "SubClass_ChangeNotFound.htm");
        }
        final HtmlDialog page = page(trainer, player, "SubClass_Change.htm");
        page.replace("%list%", list.toString());
        return page;
    }

    private static HtmlDialog toReplace(VillageMaster trainer, Player player) {
        if (PlayerClasses.of(player).getAll().isEmpty()) {
            return page(trainer, player, "SubClass_ModifyEmpty.htm");
        }
        if (PlayerClasses.of(player).getAll().size() > 3) {
            final StringBuilder list = new StringBuilder();
            int number = 1;
            for (Subclass subclass : PlayerClasses.of(player).getAll()) {
                list.append("Sub-class ")
                        .append(number++)
                        .append("<br>")
                        .append(link(6, subclass.getClassIndex(), subclass.getId()));
            }
            final HtmlDialog page = page(trainer, player, "SubClass_ModifyCustom.htm");
            page.replace("%list%", list.toString());
            return page;
        }
        final HtmlDialog page = page(trainer, player, "SubClass_Modify.htm");
        for (int classIndex = 1; classIndex <= 3; classIndex++) {
            final String name = "%sub" + classIndex + "%";
            if (PlayerClasses.of(player).has(classIndex)) {
                page.replace(
                        name, nameOf(PlayerClasses.of(player).get(classIndex).getId()));
            } else {
                page.replace(
                        "<a action=\"bypass npc_%objectId%_Subclass 6 " + classIndex + "\">" + name + "</a><br>", "");
            }
        }
        return page;
    }

    private static boolean comesTooSoon(Player player) {
        if (player.getClient().getFloodProtectors().admits(PacketLimit.SUBCLASS)) {
            return false;
        }
        player.tell(ServerText.DOING_THAT_TOO_FAST);
        return true;
    }

    private static HtmlDialog add(VillageMaster trainer, Player player, int classId) {
        if (comesTooSoon(player)) {
            return null;
        }
        if (!SubclassRules.mayAdd(player, trainer) || !SubclassRules.isAvailable(player, trainer, classId)) {
            return file(trainer, player, trainer.getSubClassFail());
        }
        if (!Subclasses.add(player, classId)) {
            return file(trainer, player, trainer.getSubClassFail());
        }
        leaveTheOlympiadQueue(player);
        player.tell(MessageKey.THE_NEW_SUBCLASS_HAS_BEEN_ADDED);
        return page(trainer, player, "SubClass_AddOk.htm");
    }

    private static HtmlDialog change(VillageMaster trainer, Player player, int classIndex) {
        if (comesTooSoon(player)) {
            return null;
        }
        if (PlayerClasses.of(player).getIndex() == classIndex) {
            return page(trainer, player, "SubClass_Current.htm");
        }
        if ((classIndex != 0) && !PlayerClasses.of(player).has(classIndex)) {
            return null;
        }
        final PlayerClass next = classIndex == 0
                ? PlayerClass.getPlayerClass(PlayerClasses.of(player).getBase())
                : PlayerClasses.of(player).get(classIndex).getPlayerClass();
        if (trainer.isMasterOf(next) && Subclasses.change(player, classIndex)) {
            leaveTheOlympiadQueue(player);
            player.tell(MessageKey.YOU_HAVE_SUCCESSFULLY_SWITCHED_TO_YOUR_SUBCLASS);
        }
        return null;
    }

    private static HtmlDialog replacements(VillageMaster trainer, Player player, int classIndex) {
        if (!PlayerClasses.of(player).has(classIndex)) {
            return null;
        }
        final Set<PlayerClass> available = SubclassRules.available(player, trainer);
        if (available.isEmpty()) {
            // TODO: Retail message
            player.tell(ServerText.NO_SUBCLASSES);
            return null;
        }
        final HtmlDialog page = page(
                trainer,
                player,
                classIndex <= 3 ? "SubClass_ModifyChoice" + classIndex + ".htm" : "SubClass_ModifyChoice.htm");
        page.replace(
                "%list%",
                links(available, playerClass -> "7 " + classIndex + " " + playerClass.getId() + "\" msg=\"1445;"));
        return page;
    }

    private static HtmlDialog replace(VillageMaster trainer, Player player, int classIndex, int classId) {
        if (comesTooSoon(player)) {
            return null;
        }
        if (!SubclassRules.isAvailable(player, trainer, classId)) {
            return replacements(trainer, player, classIndex);
        }
        if (!Subclasses.replace(player, classIndex, classId)) {
            player.tell(ServerText.SUBCLASS_NOT_ADDED);
            return null;
        }
        leaveTheOlympiadQueue(player);
        player.tell(MessageKey.THE_NEW_SUBCLASS_HAS_BEEN_ADDED);
        final HtmlDialog page = page(trainer, player, "SubClass_ModifyOk.htm");
        page.replace("%name%", nameOf(classId));
        return page;
    }

    // A match waits for the class that was registered.
    private static void leaveTheOlympiadQueue(Player player) {
        if (OlympiadManager.getInstance().isRegisteredInComp(player)) {
            OlympiadManager.getInstance().unRegisterNoble(player);
        }
    }
}
