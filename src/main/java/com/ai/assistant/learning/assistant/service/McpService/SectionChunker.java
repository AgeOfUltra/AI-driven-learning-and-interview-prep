package com.ai.assistant.learning.assistant.service.McpService;

import java.util.ArrayList;
import java.util.List;

/**
 * Splits one section's markdown into chunks small enough for the embedding model.
 * Paragraphs stay together, fenced code blocks are never cut in the middle of a block
 * unless a single block is larger than maxChars.
 */
public final class SectionChunker {
    private SectionChunker() {}

    public static List<String> chunk(String text, int maxChars) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (String block : blocks(text)) {
            for (String piece : hardSplit(block, maxChars)) {
                if (cur.length() > 0 && cur.length() + 2 + piece.length() > maxChars) {
                    out.add(cur.toString().trim());
                    cur.setLength(0);
                }
                if (cur.length() > 0) cur.append("\n\n");
                cur.append(piece);
            }
        }
        if (!cur.toString().isBlank()) out.add(cur.toString().trim());
        return out;
    }

    /** Paragraphs separated by blank lines; blank lines inside ``` fences do not split. */
    private static List<String> blocks(String text) {
        List<String> blocks = new ArrayList<>();
        StringBuilder b = new StringBuilder();
        boolean inFence = false;
        for (String line : text.replace("\r\n", "\n").split("\n", -1)) {
            String t = line.stripLeading();
            if (t.startsWith("```") || t.startsWith("~~~")) inFence = !inFence;
            if (line.isBlank() && !inFence) {
                if (b.length() > 0) { blocks.add(b.toString().stripTrailing()); b.setLength(0); }
            } else {
                b.append(line).append('\n');
            }
        }
        if (b.length() > 0) blocks.add(b.toString().stripTrailing());
        return blocks;
    }

    private static List<String> hardSplit(String block, int max) {
        if (block.length() <= max) return List.of(block);
        List<String> parts = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (String line : block.split("\n", -1)) {
            while (line.length() > max) {                       // one very long line
                if (cur.length() > 0) { parts.add(cur.toString().stripTrailing()); cur.setLength(0); }
                parts.add(line.substring(0, max));
                line = line.substring(max);
            }
            if (cur.length() > 0 && cur.length() + 1 + line.length() > max) {
                parts.add(cur.toString().stripTrailing());
                cur.setLength(0);
            }
            cur.append(line).append('\n');
        }
        if (cur.length() > 0) parts.add(cur.toString().stripTrailing());
        return parts;
    }
}
