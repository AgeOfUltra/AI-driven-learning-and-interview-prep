package com.ai.assistant.learning.assistant.dto;

import java.util.List;

/** One server-sent event. type = notice | sources | token | done | error. */
public record ChatEvent(String type, String text, List<SourceRef> sources) {
    public static ChatEvent notice(String t) { return new ChatEvent("notice", t, null); }
    public static ChatEvent sources(List<SourceRef> s) { return new ChatEvent("sources", null, s); }
    public static ChatEvent token(String t) { return new ChatEvent("token", t, null); }
    public static ChatEvent done() { return new ChatEvent("done", null, null); }
    public static ChatEvent error(String t) { return new ChatEvent("error", t, null); }
}
