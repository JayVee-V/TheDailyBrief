package org.morningbrief.app;

import android.text.Html;
import android.util.Xml;

import org.xmlpull.v1.XmlPullParser;

import java.io.ByteArrayInputStream;
import java.net.URL;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class FeedReader {
    private FeedReader() {}

    private static final Pattern IMG = Pattern.compile("<img[^>]+src\\s*=\\s*['\"]([^'\"]+)", Pattern.CASE_INSENSITIVE);

    static List<Story> read(SourceConfig source) throws Exception {
        Net.Response response = Net.getResponse(source.feedUrl, 1_600_000);
        return parse(source, response.bytes, response.url);
    }

    static List<Story> parse(SourceConfig source, byte[] bytes, URL feedUrl) throws Exception {
        XmlPullParser p = Xml.newPullParser();
        p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true);
        p.setInput(new ByteArrayInputStream(bytes), null);

        List<Story> out = new ArrayList<>();
        Draft d = null;
        int entryDepth = 0;
        List<URL> bases = new ArrayList<>();
        bases.add(feedUrl);
        String textTag = "";
        int event = p.getEventType();
        while (event != XmlPullParser.END_DOCUMENT) {
            String name = p.getName() == null ? "" : p.getName();
            String prefix = p.getPrefix() == null ? "" : p.getPrefix();

            if (event == XmlPullParser.START_TAG) {
                URL parentBase = bases.get(bases.size() - 1);
                String declaredBase = p.getAttributeValue("http://www.w3.org/XML/1998/namespace", "base");
                URL base = declaredBase == null ? parentBase : resolve(parentBase, declaredBase);
                if (base == null) base = parentBase;
                bases.add(base);
                if (d == null && ("item".equalsIgnoreCase(name) || "entry".equalsIgnoreCase(name))) {
                    d = new Draft();
                    entryDepth = p.getDepth();
                    d.entryNamespace = p.getNamespace();
                } else if (d != null) {
                    boolean media = "media".equalsIgnoreCase(prefix)
                            || p.getNamespace().contains("search.yahoo.com/mrss");
                    if (p.getDepth() == entryDepth + 1) {
                        textTag = media ? "" : name.toLowerCase(Locale.US);
                        if ("title".equals(textTag) && (!d.title.isEmpty()
                                || !p.getNamespace().equals(d.entryNamespace))) textTag = "";
                    }
                    if ("link".equalsIgnoreCase(name) && p.getDepth() == entryDepth + 1) {
                        String href = attr(p, "href");
                        String rel = attr(p, "rel");
                        if (!href.isEmpty() && (rel.isEmpty() || "alternate".equalsIgnoreCase(rel))) {
                            URL article = resolve(base, href);
                            if (article != null && d.url.isEmpty()) d.url = article.toString();
                        } else if (href.isEmpty() && rel.isEmpty()) {
                            d.rssLink = new StringBuilder();
                        }
                    }
                    if ("enclosure".equalsIgnoreCase(name)) {
                        String type = attr(p, "type");
                        String url = attr(p, "url");
                        if (type.toLowerCase(Locale.US).startsWith("image/") && !url.trim().isEmpty()) d.offer(base, url, 2);
                    }
                    if ((media && ("content".equalsIgnoreCase(name) || "thumbnail".equalsIgnoreCase(name)))
                            || "thumbnail".equalsIgnoreCase(name)) {
                        String url = attr(p, "url");
                        String medium = attr(p,"medium"), type = attr(p,"type");
                        if ((medium.isEmpty() || medium.equalsIgnoreCase("image"))
                                && (type.isEmpty() || type.startsWith("image/")))
                            d.offer(base, url, name.equalsIgnoreCase("thumbnail") ? 1 : 3);
                    }
                }
            } else if (event == XmlPullParser.TEXT && d != null) {
                String txt = p.getText() == null ? "" : p.getText();
                switch (textTag) {
                    case "title" -> d.title += txt;
                    case "link" -> { if (d.rssLink != null) d.rssLink.append(txt); }
                    case "description", "summary", "content", "encoded" -> d.summary += txt;
                    case "pubdate", "published" -> d.date += txt;
                    case "updated" -> d.updated += txt;
                    case "date" -> d.dcDate += txt;
                    case "source" -> d.sourceText += txt;
                }
            } else if (event == XmlPullParser.END_TAG) {
                if (d != null && p.getDepth() == entryDepth + 1 && "link".equalsIgnoreCase(name)
                        && d.rssLink != null) {
                    URL article = resolve(bases.get(bases.size() - 1), d.rssLink.toString());
                    if (article != null && d.url.isEmpty()) d.url = article.toString();
                    d.rssLink = null;
                }
                if (d != null && p.getDepth() == entryDepth) {
                    Story s = d.toStory(source);
                    if (s != null && googleSourceMatches(source, d.sourceText)) out.add(s);
                    d = null;
                }
                if (p.getDepth() <= entryDepth + 1) textTag = "";
                bases.remove(bases.size() - 1);
            }
            event = p.next();
        }
        return out;
    }

    private static URL resolve(URL base, String value) {
        if (value.trim().isEmpty()) return null;
        try {
            URL resolved = new URL(base, value.trim());
            if ("https".equals(resolved.getProtocol()) || "http".equals(resolved.getProtocol())) return resolved;
        } catch (java.net.MalformedURLException ignored) {}
        return null;
    }

    private static boolean googleSourceMatches(SourceConfig source, String actual) {
        if (source.mode == null || !source.mode.contains("google")) return true;
        String expected = source.name.replace(" (via Google News)", "").trim().toLowerCase(Locale.US);
        String got = actual == null ? "" : actual.trim().toLowerCase(Locale.US);
        return got.trim().isEmpty() || got.equals(expected) || got.contains(expected) || expected.contains(got);
    }

    private static String attr(XmlPullParser p, String name) {
        for (int i = 0; i < p.getAttributeCount(); i++) {
            if (name.equalsIgnoreCase(p.getAttributeName(i))) return p.getAttributeValue(i);
        }
        return "";
    }

    static String plain(String html) {
        if (html == null || html.trim().isEmpty()) return "";
        try {
            return Html.fromHtml(html, Html.FROM_HTML_MODE_LEGACY).toString().replaceAll("\\s+", " ").trim();
        } catch (Exception e) {
            return html.replaceAll("<[^>]+>", " ").replaceAll("\\s+", " ").trim();
        }
    }

    static long parseDate(String raw) {
        if (raw == null || raw.trim().isEmpty()) return 0L;
        String s = raw.trim();
        try { return ZonedDateTime.parse(s, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli(); }
        catch (DateTimeParseException ignored) {}
        try { return Instant.parse(s).toEpochMilli(); }
        catch (DateTimeParseException ignored) {}
        DateTimeFormatter[] formats = {
                DateTimeFormatter.ofPattern("EEE, dd MMM yyyy HH:mm:ss Z", Locale.US),
                DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US),
                DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US)
        };
        for (DateTimeFormatter f : formats) {
            try { return ZonedDateTime.parse(s, f).toInstant().toEpochMilli(); }
            catch (Exception ignored) {}
        }
        return 0L;
    }

    private static final class Draft {
        String title = "";
        String url = "";
        String summary = "";
        String image = "";
        String date = "", updated = "", dcDate = "", entryNamespace = "";
        int imageRank;

        void offer(URL base, String raw, int rank) {
            URL candidate = resolve(base, raw);
            if (candidate != null && rank > imageRank) {
                image = candidate.toString();
                imageRank = rank;
            }
        }
        String sourceText = "";
        StringBuilder rssLink;

        Story toStory(SourceConfig source) {
            String cleanTitle = plain(title);
            String cleanUrl = url.trim();
            // Photo-only Tumblr posts can have a permalink but no title.
            if ("comic".equals(source.mode) && cleanTitle.trim().isEmpty()) cleanTitle=source.name;
            if (cleanTitle.trim().isEmpty() || cleanUrl.trim().isEmpty()) return null;
            Story s = new Story();
            s.source = source.cleanName();
            s.sourceMode = source.mode;
            s.title = cleanTitle;
            s.url = cleanUrl;
            s.summary = plain(summary);
            s.imageUrl = image;
            if (s.imageUrl.trim().isEmpty()) {
                Matcher m = IMG.matcher(summary == null ? "" : summary);
                if (m.find()) try {
                    URL embedded = resolve(new URL(cleanUrl), m.group(1).replace("&amp;", "&"));
                    if (embedded != null) s.imageUrl = embedded.toString();
                } catch (java.net.MalformedURLException ignored) {}
            }
            s.publishedEpoch = parseDate(date);
            if (s.publishedEpoch == 0) s.publishedEpoch = parseDate(dcDate);
            if (s.publishedEpoch == 0) s.publishedEpoch = parseDate(updated);
            return s;
        }
    }
}
