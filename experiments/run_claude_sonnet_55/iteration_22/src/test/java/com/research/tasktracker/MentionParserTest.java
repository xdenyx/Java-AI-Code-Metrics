package com.research.tasktracker;

import com.research.tasktracker.service.MentionParser;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MentionParserTest {

    @Test
    void findsDistinctMentionsInOrder() {
        assertEquals(Arrays.asList("alice", "bob_1"),
                MentionParser.parse("hi @alice and @bob_1, again @alice!"));
    }

    @Test
    void nullAndEmptyYieldNothing() {
        assertTrue(MentionParser.parse(null).isEmpty());
        assertTrue(MentionParser.parse("").isEmpty());
        assertTrue(MentionParser.parse("no mentions here").isEmpty());
    }

    @Test
    void emailsAndTooShortNamesAreNotMentions() {
        assertTrue(MentionParser.parse("mail me at joe@example.com").isEmpty());
        assertTrue(MentionParser.parse("@ab is too short").isEmpty());
        assertTrue(MentionParser.parse("@@double").isEmpty());
    }

    @Test
    void mentionAtStartAndAfterPunctuation() {
        assertEquals(Arrays.asList("carol", "dave"), MentionParser.parse("@carol (@dave)"));
    }
}
