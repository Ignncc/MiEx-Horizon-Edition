package nl.bramstout.mcworldexporter.horizon;

import java.io.IOException;
import java.util.*;
import java.util.regex.Pattern;

/** Small TOML reader for top-level metadata only. Never interprets code or follows external layers. */
record HmodManifest(String id, String name, String version, String api, Set<String> namespaces) {
    private static final Pattern RESERVED = Pattern.compile("minecraft|horizon|c|con|prn|aux|nul|(?:com|lpt)[1-9]");

    static HmodManifest parse(String source) throws IOException {
        var fields = new HashMap<String,String>();
        var spaces = new TreeSet<String>();
        var in = new Header(source);
        while (in.more()) {
            if (in.at('[')) break; // All remaining fields belong to tables.
            int start = in.i;
            while ((in.i < source.length() && Character.isLetterOrDigit(source.charAt(in.i)))
                    || in.at('_') || in.at('-')) in.i++;
            String key = source.substring(start, in.i);
            in.space();
            if (key.isEmpty() || !in.at('=')) throw bad("expected a top-level key");
            in.i++;
            in.space();
            if (Set.of("id","name","version","api","namespaces").contains(key)) {
                if (fields.containsKey(key)) throw bad("duplicate " + key);
                if ("namespaces".equals(key)) {
                    in.take('[');
                    while (in.more() && !in.at(']')) {
                        String ns = in.string();
                        if (!ns.matches("[a-z0-9_.-]{1,64}") || RESERVED.matcher(ns).matches()
                                || !spaces.add(ns)) throw bad("invalid or repeated namespace " + ns);
                        in.more();
                        if (in.at(']')) break;
                        in.take(',');
                    }
                    in.take(']');
                    fields.put(key,"");
                } else {
                    String value = in.string();
                    if (value.isBlank() || value.length() > 256 || value.chars().anyMatch(Character::isISOControl))
                        throw bad("invalid " + key);
                    fields.put(key, value);
                }
                in.space();
                if (in.i < source.length() && !in.at('#') && !in.at('\n') && !in.at('\r'))
                    throw bad("unexpected text after " + key);
            } else in.skipValue();
        }
        for (var key : List.of("id", "name", "version", "api"))
            if (!fields.containsKey(key)) throw bad("missing " + key);
        String id = fields.get("id");
        if (!id.matches("[a-z0-9_]{1,64}") || RESERVED.matcher(id).matches() || !spaces.add(id))
            throw bad("invalid or repeated id " + id);
        return new HmodManifest(id, fields.get("name"), fields.get("version"), fields.get("api"),
                                Collections.unmodifiableSet(spaces));
    }

    private static IOException bad(String msg) { return new IOException("horizon-mod.toml: " + msg); }

    private static final class Header {
        final String s;
        int i;
        Header(String s) { this.s = s; }
        boolean at(char c) { return i < s.length() && s.charAt(i) == c; }
        void take(char c) throws IOException {
            if (!at(c)) throw bad("expected " + c);
            i++;
        }
        void space() { while (at(' ') || at('\t')) i++; }
        void comment() { while (i < s.length() && !at('\n')) i++; }
        boolean more() {
            while (i < s.length()) {
                if (at('#')) comment();
                else if (Character.isWhitespace(s.charAt(i))) i++;
                else return true;
            }
            return false;
        }
        String string() throws IOException {
            if (!at('"') && !at('\'')) throw bad("expected quoted text");
            char q = s.charAt(i++);
            boolean triple = at(q) && i+1 < s.length() && s.charAt(i+1) == q;
            if (triple) i+=2;
            var value = new StringBuilder();
            while (i < s.length()) {
                char c = s.charAt(i++);
                if (c == q) {
                    if (!triple) return value.toString();
                    if (at(q) && i+1 < s.length() && s.charAt(i+1) == q) {
                        i+=2; return value.toString();
                    }
                }
                if (!triple && (c == '\n' || c == '\r')) throw bad("newline in string");
                if (q == '"' && c == '\\') {
                    if (i >= s.length()) throw bad("incomplete escape");
                    char e = s.charAt(i++);
                    if (e == 'u' || e == 'U') {
                        int end = i + (e == 'u' ? 4 : 8);
                        if (end > s.length()) throw bad("incomplete Unicode escape");
                        try { value.appendCodePoint(Integer.parseInt(s.substring(i, end),16)); }
                        catch (IllegalArgumentException ex) { throw bad("invalid Unicode escape"); }
                        i = end; continue;
                    }
                    c = switch (e) {
                        case '"', '\\' -> e;
                        case 'n' -> '\n'; case 'r' -> '\r'; case 't' -> '\t';
                        case 'b' -> '\b'; case 'f' -> '\f';
                        default -> throw bad("unsupported escape");
                    };
                }
                value.append(c);
            }
            throw bad("unterminated string");
        }
        void skipValue() throws IOException {
            int depth = 0;
            while (i < s.length()) {
                if (at('"') || at('\'')) { string(); continue; }
                if (at('#')) { comment(); continue; }
                if (at('\n') && depth == 0) break;
                if (at('[') || at('{')) depth++;
                if (at(']') || at('}')) depth--;
                if (depth < 0) throw bad("unbalanced field");
                i++;
            }
            if (depth != 0) throw bad("unfinished field");
        }
    }
}
