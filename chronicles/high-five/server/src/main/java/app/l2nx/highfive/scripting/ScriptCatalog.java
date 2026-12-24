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
package app.l2nx.highfive.scripting;

import app.l2nx.highfive.script.Script;
import io.github.classgraph.ClassGraph;
import io.github.classgraph.ClassInfo;
import io.github.classgraph.MethodInfo;
import io.github.classgraph.ScanResult;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.Builder;

/**
 * Finds the compiled scripts under a root package: top-level classes with {@code public static void main(String[])}
 * or implementing {@link Script}. Names are relative to the package ({@code quests.QuestMasterHandler}).
 */
public class ScriptCatalog {
    private final String rootPackage;
    private final Map<String, Set<String>> exclusions;
    /** {@code null} until somebody asks. */
    private Found found;

    @Builder(toBuilder = true)
    private record Found(List<String> old, List<String> ofTheNewApi) {}

    /**
     * @param exclusions {@code config/Scripts.xml}: an excluded folder or file name mapped to the names re-included under it
     */
    public ScriptCatalog(String rootPackage, Map<String, Set<String>> exclusions) {
        this.rootPackage = rootPackage;
        this.exclusions = exclusions;
    }

    /** The scripts that build on {@code Quest}, each started by its main method. */
    public List<String> scripts() {
        return found().old();
    }

    /** The classes that implement {@link Script}. */
    public List<String> newScripts() {
        return found().ofTheNewApi();
    }

    private Found found() {
        if (found == null) {
            found = scan();
        }
        return found;
    }

    private Found scan() {
        final List<String> old = new ArrayList<>();
        final List<String> ofTheNewApi = new ArrayList<>();
        try (ScanResult scan = new ClassGraph()
                .enableClasspath()
                .enableClassInfo()
                .enableMethodInfo()
                .acceptPackages(rootPackage)
                .scan()) {
            for (ClassInfo classInfo : scan.getAllClasses()) {
                final String script = classInfo.getName().substring(rootPackage.length() + 1);
                if (classInfo.isNestedClass() || isExcluded(script)) {
                    continue;
                }

                if (hasMain(classInfo)) {
                    old.add(script);
                } else if (implementsScript(classInfo)) {
                    ofTheNewApi.add(script);
                }
            }
        }

        Collections.sort(old);
        Collections.sort(ofTheNewApi);
        return Found.builder().old(old).ofTheNewApi(ofTheNewApi).build();
    }

    /**
     * Applies {@code Scripts.xml} as Mobius did to the file path: package segments are folders, the simple name plus {@code .java} is the file.
     * @return {@code true} if an excluded folder or file covers the script and no {@code include} under it names a later part
     */
    public boolean isExcluded(String script) {
        final List<String> parts = new ArrayList<>(Arrays.asList(script.split("\\.")));
        parts.set(parts.size() - 1, parts.get(parts.size() - 1) + ".java");
        for (int i = 0; i < parts.size(); i++) {
            final Set<String> includes = exclusions.get(parts.get(i));
            if (includes != null) {
                for (int j = i + 1; j < parts.size(); j++) {
                    if (includes.contains(parts.get(j))) {
                        return false;
                    }
                }

                return true;
            }
        }

        return false;
    }

    /**
     * @param className a fully qualified class name; a class outside the root package keeps its whole package
     * @return the {@code /}-separated folder relative to the root package; where the script keeps its HTML under {@code data/scripts}
     */
    public String folderOf(String className) {
        final String relative =
                className.startsWith(rootPackage + ".") ? className.substring(rootPackage.length() + 1) : className;
        final int lastDot = relative.lastIndexOf('.');
        return lastDot < 0 ? "" : relative.substring(0, lastDot).replace('.', '/');
    }

    private static boolean implementsScript(ClassInfo classInfo) {
        return !classInfo.isAbstract() && classInfo.implementsInterface(Script.class);
    }

    private static boolean hasMain(ClassInfo classInfo) {
        for (MethodInfo method : classInfo.getDeclaredMethodInfo("main")) {
            if (method.isPublic()
                    && method.isStatic()
                    && (method.getParameterInfo().size() == 1)
                    && "java.lang.String[]"
                            .equals(method.getParameterInfo()
                                    .get(0)
                                    .getTypeDescriptor()
                                    .toString())) {
                return true;
            }
        }

        return false;
    }
}
