package com.research.tasktracker.service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MentionParser {

    private static final Pattern MENTION = Pattern.compile("(?<![A-Za-z0-9_@])@([A-Za-z0-9_]{3,50})");

    private MentionParser() {
    }

    /**
     * Returns the distinct @usernames found in the text, in order of first appearance.
     */
    public static List<String> parse(String text) {
        Set<String> found = new LinkedHashSet<>();
        if (text != null) {
            Matcher m = MENTION.matcher(text);
            while (m.find()) {
                found.add(m.group(1));
            }
        }
        return new ArrayList<>(found);
    }
}
