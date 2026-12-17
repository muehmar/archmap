package io.github.muehmar.archmap.gradle;

import java.io.Serializable;
import java.util.List;

/** The settings of a module as task input. */
record SettingsInput(String id, String status, String rootPackage, List<String> tags)
    implements Serializable {}
