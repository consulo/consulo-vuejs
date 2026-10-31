// Copyright 2000-2022 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs;

import consulo.virtualFileSystem.VirtualFile;
import org.jetbrains.vuejs.util.JsonLite;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * The class component library of a directory (JetBrains: {@code getVueClassComponentLibrary} /
 * {@code getVueClassComponentDecoratorName}, the {@code vue-class-component-library} context of its web-types): a
 * dependency of the nearest {@code package.json}.
 */
public final class VueClassComponentLibraries {
    public static final String VUE_CLASS_COMPONENT = "vue-class-component";
    private static final List<String> LIBRARIES = List.of(VUE_CLASS_COMPONENT, "vue-property-decorator", "vue-facing-decorator");
    private static final String COMPONENT_DEC = "Component";
    private static final String OPTIONS_DEC = "Options";

    private VueClassComponentLibraries() {
    }

    @Nullable
    public static String getLibrary(@Nullable VirtualFile directory) {
        Map<?, ?> packageJson = findPackageJson(directory);
        if (packageJson == null) {
            return null;
        }
        for (String library : LIBRARIES) {
            for (String dependencies : List.of("dependencies", "devDependencies")) {
                if (packageJson.get(dependencies) instanceof Map<?, ?> map && map.containsKey(library)) {
                    return library;
                }
            }
        }
        return null;
    }

    /**
     * {@code Options} for {@code vue-class-component} 8+ (Vue 3), else {@code Component}.
     */
    public static String getDecoratorName(@Nullable VirtualFile directory) {
        String version = getInstalledVersion(directory, VUE_CLASS_COMPONENT);
        if (version == null) {
            return COMPONENT_DEC;
        }
        String digits = version.replaceFirst("^[^0-9]*", "");
        int dot = digits.indexOf('.');
        try {
            return Integer.parseInt(dot >= 0 ? digits.substring(0, dot) : digits) >= 8 ? OPTIONS_DEC : COMPONENT_DEC;
        }
        catch (NumberFormatException e) {
            return COMPONENT_DEC;
        }
    }

    /**
     * The version of the installed package, or the range of the dependency.
     */
    @Nullable
    private static String getInstalledVersion(@Nullable VirtualFile directory, String name) {
        for (VirtualFile current = directory; current != null; current = current.getParent()) {
            VirtualFile installed = current.findFileByRelativePath("node_modules/" + name + "/package.json");
            if (installed != null && parse(installed) instanceof Map<?, ?> json && json.get("version") instanceof String version) {
                return version;
            }
            VirtualFile packageJson = current.findChild("package.json");
            if (packageJson != null && parse(packageJson) instanceof Map<?, ?> json) {
                for (String dependencies : List.of("dependencies", "devDependencies")) {
                    if (json.get(dependencies) instanceof Map<?, ?> map && map.get(name) instanceof String range) {
                        return range;
                    }
                }
                return null;
            }
        }
        return null;
    }

    @Nullable
    private static Map<?, ?> findPackageJson(@Nullable VirtualFile directory) {
        for (VirtualFile current = directory; current != null; current = current.getParent()) {
            VirtualFile packageJson = current.findChild("package.json");
            if (packageJson != null) {
                return parse(packageJson) instanceof Map<?, ?> json ? json : null;
            }
        }
        return null;
    }

    @Nullable
    private static Object parse(VirtualFile file) {
        try {
            return JsonLite.parse(new String(file.contentsToByteArray(), StandardCharsets.UTF_8));
        }
        catch (IOException e) {
            return null;
        }
    }
}
