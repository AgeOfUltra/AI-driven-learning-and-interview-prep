package com.ai.assistant.learning.assistant.service.fileService;

import com.ai.assistant.learning.assistant.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Turns a markdown file into: front matter (title, tags, difficulty, slug) + sections split at H1-H3.
 * Headings inside fenced code blocks are ignored, so "# comment" lines in bash/terraform
 * examples never create fake sections. H4 and deeper stay inside their parent section.
 */
@Component
public class MarkdownParser {

    public record ParsedSection(String heading, int level, String contentMd, int sortOrder) {}

    public record ParsedTopic(String title, String slug, List<String> tags, String difficulty,
                              String bodyMd, List<ParsedSection> sections) {}

    private static final Pattern HEADING = Pattern.compile("^ {0,3}(#{1,3})\\s+(.+?)(?:\\s+#+)?\\s*$");
    private static final Pattern FENCE = Pattern.compile("^ {0,3}(`{3,}|~{3,})(.*)$");
    private static final Pattern KEY = Pattern.compile("^([A-Za-z_][A-Za-z0-9_-]*)\\s*:\\s*(.*)$");
    private static final Pattern LIST_ITEM = Pattern.compile("^\\s*-\\s+(.*)$");
    private static final Set<String> DIFFICULTIES = Set.of("beginner", "intermediate", "advanced");

    public ParsedTopic parse(String filename, String raw) {
        String text = raw.replace("\r\n", "\n").replace('\r', '\n');
        if (text.startsWith("\uFEFF")) text = text.substring(1);

        List<String> lines = Arrays.asList(text.split("\n", -1));
        Map<String, List<String>> meta = Map.of();
        int bodyStart = 0;
        if (!lines.isEmpty() && lines.get(0).trim().equals("---")) {
            for (int i = 1; i < lines.size(); i++) {
                String l = lines.get(i).trim();
                if (l.equals("---") || l.equals("...")) {
                    meta = parseFrontMatter(lines.subList(1, i));
                    bodyStart = i + 1;
                    break;
                }
            }
        }
        List<String> body = lines.subList(bodyStart, lines.size());
        String bodyMd = String.join("\n", body).trim();
        if (bodyMd.isBlank()) throw bad("The file has no content after the front matter");

        List<ParsedSection> sections = split(body);

        String title = first(meta, "title");
        if (title == null) {
            title = sections.stream().filter(s -> s.level() == 1).map(ParsedSection::heading).findFirst()
                    .orElseGet(() -> titleFromFilename(filename));
        }
        title = title.trim();
        if (title.isEmpty() || title.length() > 200) throw bad("Title must be 1-200 characters");

        String slug = slugify(first(meta, "slug") != null ? first(meta, "slug") : title);
        if (slug.isEmpty()) throw bad("Could not build a URL slug from the title");

        String difficulty = first(meta, "difficulty");
        if (difficulty != null) {
            difficulty = difficulty.toLowerCase(Locale.ROOT);
            if (!DIFFICULTIES.contains(difficulty))
                throw bad("difficulty must be beginner, intermediate or advanced");
        }

        List<String> tags = meta.getOrDefault("tags", List.of()).stream()
                .map(String::trim).filter(s -> !s.isEmpty()).distinct().toList();
        if (tags.size() > 10) throw bad("At most 10 tags are allowed");
        for (String t : tags)
            if (t.length() > 40 || t.contains(",")) throw bad("Each tag must be under 40 characters and contain no commas");

        return new ParsedTopic(title, slug, tags, difficulty, bodyMd, sections);
    }

    // ---------- sections ----------
    private List<ParsedSection> split(List<String> body) {
        List<ParsedSection> out = new ArrayList<>();
        String heading = null;
        int level = 0;
        StringBuilder buf = new StringBuilder();

        boolean inFence = false;
        char fenceChar = 0;
        int fenceLen = 0;

        for (String line : body) {
            Matcher f = FENCE.matcher(line);
            if (f.matches()) {
                String marker = f.group(1), info = f.group(2);
                if (!inFence) {
                    boolean inlineCode = marker.charAt(0) == '`' && info.contains("`");
                    if (!inlineCode) { inFence = true; fenceChar = marker.charAt(0); fenceLen = marker.length(); }
                } else if (marker.charAt(0) == fenceChar && marker.length() >= fenceLen && info.isBlank()) {
                    inFence = false;
                }
            } else if (!inFence) {
                Matcher h = HEADING.matcher(line);
                if (h.matches()) {
                    flush(out, heading, level, buf);
                    heading = h.group(2).trim();
                    level = h.group(1).length();
                    buf.setLength(0);
                    continue;
                }
            }
            buf.append(line).append('\n');
        }
        flush(out, heading, level, buf);
        return out;
    }

    private void flush(List<ParsedSection> out, String heading, int level, StringBuilder buf) {
        String content = buf.toString().trim();
        if (heading == null) {                       // text before the first heading
            if (content.isEmpty()) return;
            heading = "Introduction";
        }
        if (heading.length() > 300) heading = heading.substring(0, 300);
        out.add(new ParsedSection(heading, level, content, out.size()));
    }

    // ---------- front matter ----------
    private Map<String, List<String>> parseFrontMatter(List<String> lines) {
        Map<String, List<String>> meta = new HashMap<>();
        String currentKey = null;
        for (String line : lines) {
            if (line.isBlank() || line.trim().startsWith("#")) continue;
            Matcher k = KEY.matcher(line);
            if (k.matches() && !line.startsWith(" ") && !line.startsWith("\t")) {
                currentKey = k.group(1).toLowerCase(Locale.ROOT);
                String v = k.group(2).trim();
                List<String> values = new ArrayList<>();
                if (v.startsWith("[") && v.endsWith("]")) {
                    for (String part : v.substring(1, v.length() - 1).split(",")) values.add(unquote(part));
                } else if (!v.isEmpty()) {
                    values.add(unquote(v));
                }
                meta.put(currentKey, values);
                continue;
            }
            Matcher li = LIST_ITEM.matcher(line);
            if (li.matches() && currentKey != null) meta.get(currentKey).add(unquote(li.group(1)));
        }
        return meta;
    }

    private static String first(Map<String, List<String>> meta, String key) {
        List<String> v = meta.get(key);
        return v == null || v.isEmpty() || v.get(0).isBlank() ? null : v.get(0).trim();
    }

    private static String unquote(String s) {
        s = s.trim();
        if (s.length() >= 2 && ((s.startsWith("\"") && s.endsWith("\"")) || (s.startsWith("'") && s.endsWith("'"))))
            return s.substring(1, s.length() - 1).trim();
        return s;
    }

    // ---------- helpers ----------
    static String titleFromFilename(String filename) {
        String name = filename == null ? "" : filename.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).replaceAll("(?i)\\.(md|markdown)$", "");
        name = name.replaceAll("[-_]+", " ").trim();
        return name.isEmpty() ? "Untitled" : Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }

    static String slugify(String s) {
        String n = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        n = n.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
        if (n.length() > 100) n = n.substring(0, 100).replaceAll("-+$", "");
        return n;
    }

    private static ApiException bad(String msg) {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_MARKDOWN", msg);
    }
}
