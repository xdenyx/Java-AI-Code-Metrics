package com.research.tasktracker.util;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MentionParserTest {

    @Test
    void findsSingleMention() {
        assertEquals(List.of("john"), MentionParser.extractMentions("Hey @john please review"));
    }

    @Test
    void findsMultipleMentions() {
        assertEquals(List.of("john", "jane"), MentionParser.extractMentions("@john and @jane"));
    }

    @Test
    void deduplicatesMentions() {
        assertEquals(List.of("john"), MentionParser.extractMentions("@john @john @john"));
    }

    @Test
    void returnsEmptyForNull() {
        assertTrue(MentionParser.extractMentions(null).isEmpty());
    }

    @Test
    void returnsEmptyForBlank() {
        assertTrue(MentionParser.extractMentions("").isEmpty());
        assertTrue(MentionParser.extractMentions("   ").isEmpty());
    }

    @Test
    void ignoresEmailAddresses() {
        assertTrue(MentionParser.extractMentions("contact foo@bar.com").isEmpty());
    }

    @Test
    void allowsUnderscoreAndDigits() {
        assertEquals(List.of("user_1", "user2"), MentionParser.extractMentions("@user_1 @user2"));
    }

    @Test
    void returnsEmptyWhenNoMentions() {
        assertTrue(MentionParser.extractMentions("plain comment").isEmpty());
    }
}
