package io.github.muehmar.archmap.gradle;

import java.io.Serializable;
import java.util.List;

/** A group as task input. */
record GroupInput(String id, String label, Integer tier, String summary, List<String> modules)
    implements Serializable {}
